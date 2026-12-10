package com.example.audio

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import com.example.data.MediaTransferStore
import com.example.model.AudioSyncState
import com.example.model.CoListeningPlayerUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

class CoListeningPlayerController(
    context: Context,
    private val mediaTransferStore: MediaTransferStore,
    private val calibratedNowMsProvider: () -> Long,
    private val onTrackPlaybackEnded: (AudioSyncState) -> Unit
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _uiState = MutableStateFlow(CoListeningPlayerUiState())
    val uiState: StateFlow<CoListeningPlayerUiState> = _uiState.asStateFlow()

    private var player: ExoPlayer? = null
    private var loadedSourceKey: String = ""
    private var lastAppliedTrackId: String = ""
    private var lastAppliedSignature: String = ""
    private var currentChatId: String = ""
    private var currentSourceCollection: String = "chats"
    private var latestSync: AudioSyncState? = null
    private var pendingForceSyncOnReady: Boolean = false
    private var lastEndedNotifiedKey: String = ""

    private var downloadJob: Job? = null
    private var tickerJob: Job? = null

    @Volatile
    private var isRemoteSyncing: Boolean = false

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            val exo = player ?: return
            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    _uiState.update { it.copy(isBuffering = true) }
                }
                Player.STATE_READY -> {
                    val durSec = if (exo.duration != C.TIME_UNSET && exo.duration > 0L) {
                        exo.duration / 1000.0
                    } else {
                        _uiState.value.resolvedDurationSec
                    }
                    _uiState.update {
                        it.copy(
                            isBuffering = false,
                            isLocalPrepared = true,
                            resolvedDurationSec = durSec,
                            errorMessage = null
                        )
                    }
                    if (pendingForceSyncOnReady) {
                        pendingForceSyncOnReady = false
                        latestSync?.let { alignPlayerToSync(it, forceSeek = true) }
                    }
                }
                Player.STATE_ENDED -> {
                    val sync = latestSync
                    runCatching {
                        isRemoteSyncing = true
                        exo.setPlaybackSpeed(1.0f)
                        exo.pause()
                        exo.seekTo(0L)
                    }.also {
                        isRemoteSyncing = false
                    }
                    _uiState.update {
                        it.copy(
                            isBuffering = false,
                            localPositionSec = 0.0
                        )
                    }
                    if (sync != null && sync.isPlaying) {
                        val endKey = "${sync.trackId}:${sync.updatedAtMs}"
                        if (lastEndedNotifiedKey != endKey) {
                            lastEndedNotifiedKey = endKey
                            onTrackPlaybackEnded(sync)
                        }
                    }
                }
                Player.STATE_IDLE -> {
                    _uiState.update { it.copy(isBuffering = false) }
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            isRemoteSyncing = false
            pendingForceSyncOnReady = false
            _uiState.update {
                it.copy(
                    isBuffering = false,
                    errorMessage = error.localizedMessage?.takeIf { msg -> msg.isNotBlank() }
                        ?: "Unable to play this audio source."
                )
            }
        }
    }

    private fun ensurePlayer(): ExoPlayer {
        val existing = player
        if (existing != null) return existing
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        return ExoPlayer.Builder(appContext)
            .setAudioAttributes(audioAttrs, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
            .also { exo ->
                exo.setSeekParameters(SeekParameters.EXACT)
                exo.addListener(playerListener)
                player = exo
                startPositionTicker()
            }
    }

    private fun computeExpectedTargetMs(sync: AudioSyncState): Double {
        val nowMs = calibratedNowMsProvider()
        val refTimeMs = if (sync.serverUpdatedAtMs > 0L) sync.serverUpdatedAtMs else sync.updatedAtMs
        val elapsedMs = if (sync.isPlaying && refTimeMs > 0L) {
            maxOf(0.0, (nowMs - refTimeMs).toDouble())
        } else {
            0.0
        }
        val effectiveDurationMs = getResolvedDurationSeconds() * 1000.0
        val rawTargetMs = (sync.currentTimeSec * 1000.0) + elapsedMs
        return if (effectiveDurationMs > 0.0) {
            rawTargetMs.coerceIn(0.0, effectiveDurationMs)
        } else {
            maxOf(0.0, rawTargetMs)
        }
    }

    private fun startPositionTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                val exo = player
                val sync = latestSync
                if (exo != null && sync != null && sync.hasActiveTrack) {
                    val localPosMs = exo.currentPosition.coerceAtLeast(0L)
                    val posSec = localPosMs / 1000.0
                    val durSec = if (exo.duration != C.TIME_UNSET && exo.duration > 0L) {
                        exo.duration / 1000.0
                    } else {
                        maxOf(sync.durationSec, _uiState.value.resolvedDurationSec)
                    }
                    _uiState.update {
                        it.copy(
                            localPositionSec = posSec,
                            resolvedDurationSec = durSec
                        )
                    }

                    // Continuous Phase-Locked Loop (PLL) drift correction locks both phones tightly
                    if (sync.isPlaying &&
                        exo.isPlaying &&
                        _uiState.value.isLocalPrepared &&
                        !isRemoteSyncing &&
                        !pendingForceSyncOnReady
                    ) {
                        val expectedMs = computeExpectedTargetMs(sync)
                        val driftMs = expectedMs - localPosMs.toDouble()
                        val absDrift = abs(driftMs)
                        when {
                            absDrift > 400.0 -> {
                                runCatching {
                                    isRemoteSyncing = true
                                    exo.setPlaybackSpeed(1.0f)
                                    exo.seekTo(expectedMs.toLong())
                                }.also {
                                    isRemoteSyncing = false
                                }
                            }
                            absDrift > 8.0 -> {
                                val desiredSpeed = (1.0f + ((driftMs / 1000.0).toFloat() * 0.75f))
                                    .coerceIn(0.92f, 1.08f)
                                if (abs(exo.playbackParameters.speed - desiredSpeed) > 0.002f) {
                                    runCatching { exo.setPlaybackSpeed(desiredSpeed) }
                                }
                            }
                            else -> {
                                if (abs(exo.playbackParameters.speed - 1.0f) > 0.001f) {
                                    runCatching { exo.setPlaybackSpeed(1.0f) }
                                }
                            }
                        }
                    } else if (abs(exo.playbackParameters.speed - 1.0f) > 0.001f) {
                        runCatching { exo.setPlaybackSpeed(1.0f) }
                    }
                }
                delay(120L)
            }
        }
    }

    fun applyRemoteSync(
        chatId: String,
        sync: AudioSyncState?,
        forceResync: Boolean = false,
        sourceCollection: String = "chats"
    ) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { applyRemoteSync(chatId, sync, forceResync, sourceCollection) }
            return
        }

        currentChatId = chatId
        currentSourceCollection = sourceCollection
        latestSync = sync

        if (sync == null || !sync.hasActiveTrack) {
            unloadTrack()
            return
        }

        val signature = "${sourceCollection}|${chatId}|${sync.trackId}|${sync.audioUrl}|${sync.mediaId}|${sync.isPlaying}|${sync.currentTimeSec}|${sync.updatedAtMs}|${sync.serverUpdatedAtMs}"
        if (!forceResync && signature == lastAppliedSignature && loadedSourceKey.isNotEmpty()) {
            _uiState.update { it.copy(syncState = sync) }
            return
        }
        lastAppliedSignature = signature

        val initialDur = maxOf(sync.durationSec, _uiState.value.resolvedDurationSec)
        _uiState.update {
            it.copy(
                syncState = sync,
                resolvedDurationSec = if (sync.trackId != lastAppliedTrackId) sync.durationSec else initialDur,
                errorMessage = null
            )
        }

        val sourceKey = if (sync.mediaId.isNotBlank()) {
            "media:${sourceCollection}:${chatId}:${sync.mediaId}"
        } else {
            "url:${sync.audioUrl}"
        }

        if (sourceKey != loadedSourceKey || sync.trackId != lastAppliedTrackId) {
            lastAppliedTrackId = sync.trackId
            loadedSourceKey = sourceKey
            prepareTrackSource(chatId, sourceCollection, sync)
        } else {
            alignPlayerToSync(sync, forceSeek = forceResync)
        }
    }

    fun resyncNow() {
        val sync = latestSync ?: return
        if (!sync.hasActiveTrack) return
        applyRemoteSync(currentChatId, sync, forceResync = true, sourceCollection = currentSourceCollection)
    }

    fun getCurrentPlaybackSeconds(): Double {
        val exo = player ?: return latestSync?.currentTimeSec ?: 0.0
        return (exo.currentPosition.coerceAtLeast(0L)) / 1000.0
    }

    fun getResolvedDurationSeconds(): Double {
        val exo = player
        val exoDur = if (exo != null && exo.duration != C.TIME_UNSET && exo.duration > 0L) {
            exo.duration / 1000.0
        } else {
            0.0
        }
        return maxOf(exoDur, latestSync?.durationSec ?: 0.0, _uiState.value.resolvedDurationSec)
    }

    fun seekLocallyImmediate(targetSec: Double) {
        val exo = player ?: return
        runCatching {
            isRemoteSyncing = true
            exo.setPlaybackSpeed(1.0f)
            exo.seekTo((targetSec.coerceAtLeast(0.0) * 1000.0).toLong())
            _uiState.update { it.copy(localPositionSec = targetSec.coerceAtLeast(0.0)) }
        }.also {
            isRemoteSyncing = false
        }
    }

    private fun prepareTrackSource(chatId: String, sourceCollection: String, sync: AudioSyncState) {
        downloadJob?.cancel()
        val exo = ensurePlayer()
        runCatching {
            isRemoteSyncing = true
            exo.setPlaybackSpeed(1.0f)
            exo.stop()
            exo.clearMediaItems()
        }.also {
            isRemoteSyncing = false
        }

        pendingForceSyncOnReady = true

        if (sync.mediaId.isNotBlank()) {
            val cached = mediaTransferStore.getCachedMediaFileIfReady(
                mediaId = sync.mediaId,
                fileName = sync.fileName.ifBlank { "audio.mp3" },
                expectedByteSize = sync.byteSize
            )
            if (cached != null) {
                loadMediaUri(exo, Uri.fromFile(cached), sync)
            } else {
                _uiState.update {
                    it.copy(
                        isBuffering = true,
                        isLocalPrepared = false,
                        downloadProgress = 0f,
                        errorMessage = null
                    )
                }
                downloadJob = scope.launch {
                    val file = mediaTransferStore.ensureCachedMediaFile(
                        chatId = chatId,
                        mediaId = sync.mediaId,
                        fileName = sync.fileName.ifBlank { "audio.mp3" },
                        expectedByteSize = sync.byteSize,
                        parentCollection = sourceCollection,
                        onProgress = { prog ->
                            _uiState.update { it.copy(downloadProgress = prog) }
                        }
                    )
                    if (file != null && latestSync?.trackId == sync.trackId) {
                        _uiState.update { it.copy(downloadProgress = null) }
                        loadMediaUri(exo, Uri.fromFile(file), latestSync ?: sync)
                    } else if (latestSync?.trackId == sync.trackId) {
                        _uiState.update {
                            it.copy(
                                isBuffering = false,
                                downloadProgress = null,
                                errorMessage = "Could not download shared audio track."
                            )
                        }
                    }
                }
            }
        } else if (sync.audioUrl.isNotBlank()) {
            val uri = runCatching { Uri.parse(sync.audioUrl) }.getOrNull()
            if (uri == null || (uri.scheme != "http" && uri.scheme != "https")) {
                _uiState.update {
                    it.copy(
                        isBuffering = false,
                        isLocalPrepared = false,
                        errorMessage = "Invalid streaming audio URL."
                    )
                }
                return
            }
            loadMediaUri(exo, uri, sync)
        }
    }

    private fun loadMediaUri(exo: ExoPlayer, uri: Uri, sync: AudioSyncState) {
        _uiState.update {
            it.copy(
                isBuffering = true,
                isLocalPrepared = false,
                downloadProgress = null,
                errorMessage = null
            )
        }
        runCatching {
            isRemoteSyncing = true
            exo.setPlaybackSpeed(1.0f)
            exo.setMediaItem(MediaItem.fromUri(uri))
            exo.prepare()
        }.onFailure { err ->
            isRemoteSyncing = false
            _uiState.update {
                it.copy(
                    isBuffering = false,
                    errorMessage = err.localizedMessage ?: "Failed to load audio track."
                )
            }
            return
        }.also {
            isRemoteSyncing = false
        }
        alignPlayerToSync(sync, forceSeek = true)
    }

    private fun alignPlayerToSync(sync: AudioSyncState, forceSeek: Boolean) {
        val exo = player ?: return
        if (isRemoteSyncing) return
        isRemoteSyncing = true
        try {
            val targetMs = computeExpectedTargetMs(sync)
            val targetSec = targetMs / 1000.0
            val localMs = exo.currentPosition.coerceAtLeast(0L).toDouble()
            val driftMs = abs(localMs - targetMs)

            // Tight seek threshold: 15ms when forced or paused; 400ms hard seek when playing (PLL closes 8..400ms smoothly)
            val hardSeekThresholdMs = if (forceSeek || !sync.isPlaying) 15.0 else 400.0
            if (driftMs > hardSeekThresholdMs) {
                exo.setPlaybackSpeed(1.0f)
                exo.seekTo(targetMs.toLong())
                _uiState.update { it.copy(localPositionSec = targetSec) }
            }

            if (sync.isPlaying) {
                if (!exo.isPlaying) {
                    exo.play()
                }
            } else {
                exo.setPlaybackSpeed(1.0f)
                if (exo.isPlaying) {
                    exo.pause()
                }
            }
        } catch (t: Throwable) {
            _uiState.update {
                it.copy(errorMessage = t.localizedMessage ?: "Playback sync failed.")
            }
        } finally {
            isRemoteSyncing = false
        }
    }

    fun unloadTrack() {
        downloadJob?.cancel()
        loadedSourceKey = ""
        lastAppliedTrackId = ""
        lastAppliedSignature = ""
        pendingForceSyncOnReady = false
        lastEndedNotifiedKey = ""
        runCatching {
            isRemoteSyncing = true
            player?.setPlaybackSpeed(1.0f)
            player?.stop()
            player?.clearMediaItems()
        }.also {
            isRemoteSyncing = false
        }
        _uiState.value = CoListeningPlayerUiState()
    }

    fun release() {
        unloadTrack()
        tickerJob?.cancel()
        runCatching {
            player?.removeListener(playerListener)
            player?.release()
        }
        player = null
        scope.cancel()
    }
}
