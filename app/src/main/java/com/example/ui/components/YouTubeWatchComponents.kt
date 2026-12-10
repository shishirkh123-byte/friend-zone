package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import com.example.data.MediaTransferStore
import com.example.model.AppStrings
import com.example.model.VideoSyncState
import com.example.model.YouTubeUrlParser
import com.example.ui.theme.DarkInkOnAccent
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalPingPalette
import com.example.ui.theme.OnlineGreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.abs

private val STRICT_YT_ID = Regex("^[a-zA-Z0-9_-]{11}$")

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeWatchTogetherBar(
    strings: AppStrings,
    sync: VideoSyncState,
    resyncTrigger: Int,
    calibratedNowMsProvider: () -> Long,
    onUpdatePlayback: (isPlaying: Boolean, positionSec: Double, durationSec: Double) -> Unit,
    onResync: () -> Unit,
    onChangeVideo: () -> Unit,
    onClearVideo: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!sync.hasActiveVideo) return
    val safeVideoId = sync.videoId.takeIf { it.matches(STRICT_YT_ID) } ?: return

    val palette = LocalPingPalette.current
    val context = LocalContext.current
    val embedBaseUrl = remember(context.packageName) {
        "https://${context.packageName.replace(Regex("[^a-zA-Z0-9.-]"), "")}"
    }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    var isExpandedHeight by remember(safeVideoId) { mutableStateOf(false) }
    var playerReady by remember(safeVideoId) { mutableStateOf(false) }
    var localPosSec by remember(safeVideoId) { mutableDoubleStateOf(sync.currentTimeSec) }
    var resolvedDurationSec by remember(safeVideoId) { mutableDoubleStateOf(sync.durationSec) }
    var currentYtState by remember(safeVideoId) { mutableIntStateOf(-1) }
    var embedErrorCode by remember(safeVideoId) { mutableIntStateOf(0) }
    var ignoreJsEventsUntilMs by remember(safeVideoId) { mutableLongStateOf(0L) }
    var lastHardSeekAtMs by remember(safeVideoId) { mutableLongStateOf(0L) }
    var lastAppliedCommandKey by remember(safeVideoId) { mutableStateOf("") }
    var lastHandledResyncTrigger by remember(safeVideoId) { mutableIntStateOf(resyncTrigger) }
    var isScrubbing by remember(safeVideoId) { mutableStateOf(false) }
    var scrubPositionSec by remember(safeVideoId) { mutableFloatStateOf(sync.currentTimeSec.toFloat()) }
    var webViewRef by remember(safeVideoId) { mutableStateOf<WebView?>(null) }

    var lastRemoteSyncStamp by remember(safeVideoId) { mutableLongStateOf(0L) }
    var lastRemoteSeekPosSec by remember(safeVideoId) { mutableDoubleStateOf(-1.0) }

    val latestSyncState = rememberUpdatedState(sync)
    val latestOnUpdatePlayback = rememberUpdatedState(onUpdatePlayback)
    val latestStrings = rememberUpdatedState(strings)

    fun computeExpectedTargetSec(s: VideoSyncState): Double {
        val nowMs = calibratedNowMsProvider()
        val refMs = if (s.serverUpdatedAtMs > 0L) s.serverUpdatedAtMs else s.updatedAtMs
        val elapsedSec = if (s.isPlaying && refMs > 0L) {
            maxOf(0.0, (nowMs - refMs) / 1000.0)
        } else {
            0.0
        }
        val rawTarget = s.currentTimeSec + elapsedSec
        val effDur = maxOf(s.durationSec, resolvedDurationSec)
        return if (effDur > 0.0) rawTarget.coerceIn(0.0, effDur) else maxOf(0.0, rawTarget)
    }

    LaunchedEffect(localPosSec, isScrubbing) {
        if (!isScrubbing) {
            scrubPositionSec = localPosSec.toFloat()
        }
    }

    val bridge = remember(safeVideoId) {
        object {
            @JavascriptInterface
            fun onPlayerReady() {
                mainHandler.post {
                    playerReady = true
                    embedErrorCode = 0
                    val s = latestSyncState.value
                    val target = computeExpectedTargetSec(s)
                    val shouldSeekInitial = target > 0.75 || !s.isPlaying
                    ignoreJsEventsUntilMs = System.currentTimeMillis() + 1500L
                    if (shouldSeekInitial) {
                        lastHardSeekAtMs = System.currentTimeMillis()
                    }
                    lastAppliedCommandKey = "${s.isPlaying}|${s.currentTimeSec}|${s.updatedAtMs}|${s.controlledBy}"
                    lastRemoteSyncStamp = s.updatedAtMs
                    lastRemoteSeekPosSec = s.currentTimeSec
                    webViewRef?.evaluateJavascript(
                        "window.pingYtSync && window.pingYtSync($target, ${s.isPlaying}, $shouldSeekInitial);",
                        null
                    )
                }
            }

            @JavascriptInterface
            fun onPlayerState(stateInt: Int, currentSec: Double, durationSec: Double) {
                mainHandler.post {
                    currentYtState = stateInt
                    if (durationSec.isFinite() && durationSec > 0.0) {
                        resolvedDurationSec = durationSec
                    }
                    if (!isScrubbing && currentSec.isFinite() && currentSec >= 0.0) {
                        localPosSec = currentSec
                    }
                    if (System.currentTimeMillis() < ignoreJsEventsUntilMs) return@post

                    val s = latestSyncState.value
                    val effDur = maxOf(durationSec, s.durationSec)
                    val expectedTarget = computeExpectedTargetSec(s)
                    when (stateInt) {
                        1 -> { // PLAYING or resumed after seek inside native YouTube timeline
                            val seekJumped = currentSec.isFinite() && abs(currentSec - expectedTarget) > 1.35
                            if (!s.isPlaying || seekJumped) {
                                latestOnUpdatePlayback.value(true, currentSec.coerceAtLeast(0.0), effDur)
                            }
                        }
                        2 -> { // PAUSED (debounced in JS so seek buffering doesn't trigger false pause)
                            if (s.isPlaying) {
                                latestOnUpdatePlayback.value(false, currentSec.coerceAtLeast(0.0), effDur)
                            }
                        }
                        0 -> { // ENDED
                            if (s.isPlaying) {
                                latestOnUpdatePlayback.value(false, 0.0, effDur)
                            }
                        }
                    }
                }
            }

            @JavascriptInterface
            fun onUserSeek(currentSec: Double, durationSec: Double, isPlayingNow: Boolean) {
                mainHandler.post {
                    if (durationSec.isFinite() && durationSec > 0.0) {
                        resolvedDurationSec = durationSec
                    }
                    if (!isScrubbing && currentSec.isFinite() && currentSec >= 0.0) {
                        localPosSec = currentSec
                    }
                    if (System.currentTimeMillis() < ignoreJsEventsUntilMs) return@post
                    val s = latestSyncState.value
                    val effDur = maxOf(durationSec, s.durationSec)
                    lastHardSeekAtMs = System.currentTimeMillis()
                    ignoreJsEventsUntilMs = System.currentTimeMillis() + 900L
                    latestOnUpdatePlayback.value(
                        if (isPlayingNow) true else s.isPlaying,
                        currentSec.coerceAtLeast(0.0),
                        effDur
                    )
                }
            }

            @JavascriptInterface
            fun onTimeUpdate(currentSec: Double, durationSec: Double, stateInt: Int) {
                mainHandler.post {
                    currentYtState = stateInt
                    if (durationSec.isFinite() && durationSec > 0.0) {
                        resolvedDurationSec = durationSec
                    }
                    if (!isScrubbing && currentSec.isFinite() && currentSec >= 0.0) {
                        localPosSec = currentSec
                    }
                }
            }

            @JavascriptInterface
            fun onPlayerError(code: Int) {
                mainHandler.post {
                    embedErrorCode = if (code != 0) code else 150
                }
            }
        }
    }

    // Apply incoming remote sync updates cleanly (never double-seek on serverTimestamp resolution)
    LaunchedEffect(
        safeVideoId,
        sync.isPlaying,
        sync.currentTimeSec,
        sync.updatedAtMs,
        sync.serverUpdatedAtMs,
        resyncTrigger,
        playerReady
    ) {
        if (!playerReady) return@LaunchedEffect
        val webView = webViewRef ?: return@LaunchedEffect
        val isManualResync = resyncTrigger != lastHandledResyncTrigger
        val commandKey = "${sync.isPlaying}|${sync.currentTimeSec}|${sync.updatedAtMs}|${sync.controlledBy}"

        if (!isManualResync && commandKey == lastAppliedCommandKey) {
            return@LaunchedEffect
        }
        val remotePositionChanged = (sync.updatedAtMs != lastRemoteSyncStamp) ||
            (lastRemoteSeekPosSec < 0.0) ||
            abs(sync.currentTimeSec - lastRemoteSeekPosSec) > 0.5
        lastHandledResyncTrigger = resyncTrigger
        lastAppliedCommandKey = commandKey
        lastRemoteSyncStamp = sync.updatedAtMs
        lastRemoteSeekPosSec = sync.currentTimeSec

        val targetSec = computeExpectedTargetSec(sync)
        val driftSec = abs(localPosSec - targetSec)
        val forceSeek = isManualResync ||
            (remotePositionChanged && driftSec > 0.75) ||
            (!sync.isPlaying && driftSec > 0.30) ||
            driftSec > 0.85
        if (forceSeek) {
            localPosSec = targetSec
            lastHardSeekAtMs = System.currentTimeMillis()
        }
        ignoreJsEventsUntilMs = System.currentTimeMillis() + 1500L
        webView.evaluateJavascript(
            "window.pingYtSync && window.pingYtSync($targetSec, ${sync.isPlaying}, $forceSeek);",
            null
        )
    }

    // Drift watchdog: keeps both phones locked tightly during playback even after buffering
    LaunchedEffect(safeVideoId, sync.isPlaying, playerReady) {
        if (!playerReady || !sync.isPlaying) return@LaunchedEffect
        while (isActive) {
            delay(3000L)
            val s = latestSyncState.value
            val now = System.currentTimeMillis()
            if (!s.isPlaying || isScrubbing || currentYtState != 1) continue
            if (now - lastHardSeekAtMs < 5_000L) continue
            val expectedSec = computeExpectedTargetSec(s)
            if (abs(localPosSec - expectedSec) > 1.5) {
                lastHardSeekAtMs = now
                ignoreJsEventsUntilMs = now + 1500L
                webViewRef?.evaluateJavascript(
                    "window.pingYtSync && window.pingYtSync($expectedSec, true, true);",
                    null
                )
            }
        }
    }

    DisposableEffect(safeVideoId) {
        onDispose {
            webViewRef?.let { wv ->
                runCatching {
                    wv.removeJavascriptInterface("PingYouTubeBridge")
                    wv.stopLoading()
                    wv.loadUrl("about:blank")
                    wv.destroy()
                }
            }
            webViewRef = null
        }
    }

    val totalDurationSec = maxOf(sync.durationSec, resolvedDurationSec).coerceAtLeast(0.0)
    val effectivePosSec = localPosSec.coerceIn(
        0.0,
        if (totalDurationSec > 0.0) totalDurationSec else Double.MAX_VALUE
    )
    val statusText = if (sync.isPlaying) {
        "${strings.syncedWithPrefix}${sync.controlledBy} • ${strings.playingLabel}"
    } else {
        "${strings.syncedWithPrefix}${sync.controlledBy} • ${strings.pausedLabel}"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF071124).copy(alpha = 0.88f))
            .border(BorderStroke(1.dp, palette.borderStrong))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header Row: YouTube badge + title + Expand + Re-Sync
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFFEF4444).copy(alpha = 0.22f))
                    .border(1.dp, Color(0xFFEF4444).copy(alpha = 0.65f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SmartDisplay,
                    contentDescription = strings.watchTogetherTitle,
                    tint = Color(0xFFF87171),
                    modifier = Modifier.size(19.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = sync.videoTitle.ifBlank { strings.watchTogetherTitle },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${strings.sharedByPrefix}${sync.sharedBy.ifBlank { sync.controlledBy }} • $statusText",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (sync.isPlaying) OnlineGreen else palette.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Expand / Collapse Video Viewport
            Surface(
                onClick = { isExpandedHeight = !isExpandedHeight },
                shape = CircleShape,
                color = palette.cardGradTop,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier
                    .testTag("youtube_expand_button")
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(10.dp)) {
                    Icon(
                        imageVector = if (isExpandedHeight) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                        contentDescription = "Toggle size",
                        tint = palette.inkPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Manual Re-Sync Pill
            Surface(
                onClick = onResync,
                shape = CircleShape,
                color = palette.cardGradTop,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier
                    .testTag("youtube_resync")
                    .heightIn(min = 48.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = strings.resyncBtn,
                        tint = palette.accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = strings.resyncBtn,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary
                    )
                }
            }
        }

        // Inline YouTube IFrame Player Viewport
        val playerHeight = if (isExpandedHeight) 280.dp else 192.dp
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(playerHeight)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black)
                .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
        ) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setBackgroundColor(android.graphics.Color.BLACK)
                        val wv = this
                        CookieManager.getInstance().apply {
                            setAcceptCookie(true)
                            setAcceptThirdPartyCookies(wv, true)
                        }
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            mediaPlaybackRequiresUserGesture = false
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            setSupportMultipleWindows(false)
                            cacheMode = WebSettings.LOAD_DEFAULT
                        }
                        webChromeClient = WebChromeClient()
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val target = request?.url ?: return false
                                val host = target.host.orEmpty().lowercase()
                                if (host.contains("youtube.com") ||
                                    host.contains("youtube-nocookie.com") ||
                                    host.contains("ytimg.com") ||
                                    host.contains("googlevideo.com") ||
                                    host.contains("google.com") ||
                                    host.contains("googleapis.com")
                                ) {
                                    return false
                                }
                                runCatching {
                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, target).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    })
                                }
                                return true
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                if (request?.isForMainFrame == true) {
                                    embedErrorCode = error?.errorCode ?: -1
                                }
                            }
                        }
                        addJavascriptInterface(bridge, "PingYouTubeBridge")
                        webViewRef = this
                        loadDataWithBaseURL(
                            embedBaseUrl,
                            buildYouTubeIframeHtml(safeVideoId, embedBaseUrl),
                            "text/html",
                            "utf-8",
                            null
                        )
                    }
                },
                update = { wv ->
                    webViewRef = wv
                },
                modifier = Modifier.fillMaxSize()
            )

            if (embedErrorCode != 0) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF071124).copy(alpha = 0.94f))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = ErrorRose,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "${latestStrings.value.youtubeEmbedErrorMsg} ($embedErrorCode)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFFFE4E6),
                            textAlign = TextAlign.Center
                        )
                        Surface(
                            onClick = {
                                val watchUri = Uri.parse(
                                    sync.videoUrl.ifBlank { YouTubeUrlParser.canonicalWatchUrl(safeVideoId) }
                                )
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, watchUri).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    })
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = palette.accentSoft,
                            border = BorderStroke(1.dp, palette.borderStrong),
                            modifier = Modifier
                                .testTag("open_in_youtube_button")
                                .heightIn(min = 48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.OpenInNew,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = strings.openInYoutubeBtn,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.inkPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Synced Playback Controls + Scrubber Slider
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                onClick = {
                    val nextPlaying = !sync.isPlaying
                    ignoreJsEventsUntilMs = System.currentTimeMillis() + 1800L
                    webViewRef?.evaluateJavascript(
                        "window.pingYtSync && window.pingYtSync($effectivePosSec, $nextPlaying, false);",
                        null
                    )
                    onUpdatePlayback(nextPlaying, effectivePosSec, totalDurationSec)
                },
                shape = CircleShape,
                color = palette.accent,
                modifier = Modifier
                    .testTag("youtube_play_pause")
                    .size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (sync.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (sync.isPlaying) strings.pausedLabel else strings.playingLabel,
                        tint = DarkInkOnAccent,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                val maxSlider = totalDurationSec.toFloat().coerceAtLeast(1f)
                val displayPosSec = if (isScrubbing) scrubPositionSec.toDouble() else effectivePosSec
                Slider(
                    value = scrubPositionSec.coerceIn(0f, maxSlider),
                    onValueChange = { nextVal ->
                        isScrubbing = true
                        scrubPositionSec = nextVal
                    },
                    onValueChangeFinished = {
                        val target = scrubPositionSec.toDouble()
                        isScrubbing = false
                        localPosSec = target
                        lastHardSeekAtMs = System.currentTimeMillis()
                        ignoreJsEventsUntilMs = System.currentTimeMillis() + 1500L
                        webViewRef?.evaluateJavascript(
                            "window.pingYtSync && window.pingYtSync($target, ${sync.isPlaying}, true);",
                            null
                        )
                        onUpdatePlayback(sync.isPlaying, target, totalDurationSec)
                    },
                    enabled = totalDurationSec > 0.0,
                    valueRange = 0f..maxSlider,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accent,
                        activeTrackColor = Color(0xFFF87171),
                        inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                    ),
                    modifier = Modifier
                        .testTag("youtube_slider")
                        .fillMaxWidth()
                        .height(28.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${MediaTransferStore.formatDuration(displayPosSec)} / ${MediaTransferStore.formatDuration(totalDurationSec)}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkMuted
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = strings.changeTrackBtn,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.accent,
                            modifier = Modifier
                                .testTag("youtube_change")
                                .clickable(onClick = onChangeVideo)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                        Text(
                            text = strings.clearTrackBtn,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = ErrorRose,
                            modifier = Modifier
                                .testTag("youtube_clear")
                                .clickable(onClick = onClearVideo)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun YouTubeSetupDialog(
    strings: AppStrings,
    onDismiss: () -> Unit,
    onShareYoutubeUrl: (url: String, title: String) -> Boolean
) {
    val palette = LocalPingPalette.current
    var urlInput by remember { mutableStateOf("") }
    var titleInput by remember { mutableStateOf("") }
    var showUrlError by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = palette.bgElevated,
            border = BorderStroke(1.dp, palette.borderStrong),
            shadowElevation = 16.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SmartDisplay,
                            contentDescription = null,
                            tint = Color(0xFFF87171),
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = strings.watchSetupTitle,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.inkPrimary
                        )
                    }

                    Surface(
                        onClick = onDismiss,
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.08f),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = palette.inkMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Text(
                    text = strings.watchSetupSub,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = palette.inkMuted
                )

                OutlinedTextField(
                    value = urlInput,
                    onValueChange = {
                        urlInput = it
                        showUrlError = false
                    },
                    label = {
                        Text(
                            text = "YouTube Link",
                            fontSize = 11.5.sp,
                            color = palette.inkMuted
                        )
                    },
                    placeholder = {
                        Text(
                            text = strings.youtubeUrlPlaceholder,
                            fontSize = 12.sp,
                            color = Color(0xFF64748B)
                        )
                    },
                    singleLine = true,
                    textStyle = TextStyle(
                        fontSize = 12.5.sp,
                        color = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                        focusedContainerColor = Color.Black.copy(alpha = 0.45f),
                        unfocusedContainerColor = Color.Black.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .testTag("youtube_url_input")
                        .fillMaxWidth()
                )

                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    placeholder = {
                        Text(
                            text = strings.youtubeTitlePlaceholder,
                            fontSize = 12.sp,
                            color = Color(0xFF64748B)
                        )
                    },
                    singleLine = true,
                    textStyle = TextStyle(
                        fontSize = 12.5.sp,
                        color = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                        focusedContainerColor = Color.Black.copy(alpha = 0.45f),
                        unfocusedContainerColor = Color.Black.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .testTag("youtube_title_input")
                        .fillMaxWidth()
                )

                if (showUrlError) {
                    Text(
                        text = strings.invalidYoutubeUrlError,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ErrorRose
                    )
                }

                AccentGradientButton(
                    text = strings.startWatchTogetherBtn,
                    onClick = {
                        val validId = YouTubeUrlParser.extractVideoId(urlInput)
                        if (validId == null) {
                            showUrlError = true
                        } else {
                            val started = onShareYoutubeUrl(urlInput.trim(), titleInput)
                            if (started) {
                                onDismiss()
                            } else {
                                showUrlError = true
                            }
                        }
                    },
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Rounded.SmartDisplay,
                            contentDescription = null,
                            tint = DarkInkOnAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier
                        .testTag("start_youtube_watch_button")
                        .fillMaxWidth()
                )
            }
        }
    }
}

private fun buildYouTubeIframeHtml(videoId: String, embedOrigin: String): String {
    val encodedOrigin = Uri.encode(embedOrigin)
    val iframeSrc =
        "https://www.youtube.com/embed/$videoId?enablejsapi=1&playsinline=1&rel=0&modestbranding=1&fs=0&origin=$encodedOrigin"
    return """
<!DOCTYPE html>
<html>
<head>
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
<style>
  html, body { margin: 0; padding: 0; width: 100%; height: 100%; background: #000; overflow: hidden; }
  #player { width: 100%; height: 100%; border: 0; display: block; }
</style>
</head>
<body>
<iframe
  id="player"
  src="$iframeSrc"
  frameborder="0"
  referrerpolicy="strict-origin-when-cross-origin"
  allow="autoplay; encrypted-media; picture-in-picture"
  allowfullscreen>
</iframe>
<script>
  var tag = document.createElement('script');
  tag.src = 'https://www.youtube.com/iframe_api';
  var firstScriptTag = document.getElementsByTagName('script')[0];
  firstScriptTag.parentNode.insertBefore(tag, firstScriptTag);

  var player = null;
  var isReady = false;
  var remoteGuardUntil = 0;
  var pauseReportTimer = null;
  var lastPolledSec = -1;
  var lastPollWallMs = 0;
  var pendingSeekTarget = null;
  var pendingSeekUntil = 0;

  function clearPauseTimer() {
    if (pauseReportTimer !== null) {
      clearTimeout(pauseReportTimer);
      pauseReportTimer = null;
    }
  }

  function onYouTubeIframeAPIReady() {
    player = new YT.Player('player', {
      events: {
        onReady: function() {
          isReady = true;
          if (window.PingYouTubeBridge) {
            window.PingYouTubeBridge.onPlayerReady();
          }
          setInterval(function() {
            if (!isReady || !player || !player.getCurrentTime) return;
            var now = Date.now();
            var cur = Number(player.getCurrentTime()) || 0;
            var dur = Number(player.getDuration()) || 0;
            var st = player.getPlayerState ? Number(player.getPlayerState()) : -1;

            // Detect manual scrub/skip inside YouTube's built-in timeline (playing or paused)
            if (lastPolledSec >= 0 && lastPollWallMs > 0 && now >= remoteGuardUntil && st !== 3 && st !== -1) {
              var dtSec = (now - lastPollWallMs) / 1000.0;
              var expectedLocal = lastPolledSec + (st === 1 ? dtSec : 0);
              if (Math.abs(cur - expectedLocal) > 1.35 && cur >= 0) {
                lastPolledSec = cur;
                lastPollWallMs = now;
                remoteGuardUntil = now + 900;
                if (window.PingYouTubeBridge && window.PingYouTubeBridge.onUserSeek) {
                  window.PingYouTubeBridge.onUserSeek(cur, dur, st === 1 || st === 3);
                }
                return;
              }
            }

            lastPolledSec = cur;
            lastPollWallMs = now;
            if (window.PingYouTubeBridge) {
              window.PingYouTubeBridge.onTimeUpdate(cur, dur, st);
            }
          }, 250);
        },
        onStateChange: function(event) {
          if (!isReady || !player) return;
          var now = Date.now();
          var st = Number(event.data);
          var cur = Number(player.getCurrentTime ? player.getCurrentTime() : 0) || 0;
          var dur = Number(player.getDuration ? player.getDuration() : 0) || 0;

          // Enforce pending seek if YouTube started from unstarted (-1) or cued (5) back at 0:00
          if (st === 1 && pendingSeekTarget !== null && now < pendingSeekUntil) {
            var target = pendingSeekTarget;
            pendingSeekTarget = null;
            if (Math.abs(cur - target) > 1.2) {
              remoteGuardUntil = now + 1500;
              try { player.seekTo(Math.max(0, target), true); } catch (e) {}
              lastPolledSec = target;
              lastPollWallMs = now;
              return;
            }
          }

          if (now < remoteGuardUntil) {
            lastPolledSec = cur;
            lastPollWallMs = now;
            return;
          }

          if (st === 1) {
            clearPauseTimer();
            lastPolledSec = cur;
            lastPollWallMs = now;
            if (window.PingYouTubeBridge) {
              window.PingYouTubeBridge.onPlayerState(1, cur, dur);
            }
          } else if (st === 3) {
            // Buffering (e.g. resolution change / seeking) - cancel transient pause
            clearPauseTimer();
          } else if (st === 2) {
            clearPauseTimer();
            pauseReportTimer = setTimeout(function() {
              pauseReportTimer = null;
              if (!isReady || !player || Date.now() < remoteGuardUntil) return;
              var nowSt = player.getPlayerState ? Number(player.getPlayerState()) : -1;
              if (nowSt === 2 && window.PingYouTubeBridge) {
                var pCur = Number(player.getCurrentTime ? player.getCurrentTime() : 0) || 0;
                var pDur = Number(player.getDuration ? player.getDuration() : 0) || 0;
                lastPolledSec = pCur;
                lastPollWallMs = Date.now();
                window.PingYouTubeBridge.onPlayerState(2, pCur, pDur);
              }
            }, 480);
          } else if (st === 0) {
            clearPauseTimer();
            if (window.PingYouTubeBridge) {
              window.PingYouTubeBridge.onPlayerState(0, cur, dur);
            }
          }
        },
        onError: function(event) {
          clearPauseTimer();
          if (window.PingYouTubeBridge) {
            window.PingYouTubeBridge.onPlayerError(Number(event.data) || 150);
          }
        }
      }
    });
  }

  window.pingYtSync = function(targetSec, shouldPlay, forceSeek) {
    if (!isReady || !player) return;
    clearPauseTimer();
    var now = Date.now();
    var numericTarget = Math.max(0, Number(targetSec) || 0);
    remoteGuardUntil = now + 1500;
    try {
      var cur = Number(player.getCurrentTime ? player.getCurrentTime() : 0) || 0;
      if (forceSeek || Math.abs(cur - numericTarget) > 0.75) {
        pendingSeekTarget = numericTarget;
        pendingSeekUntil = now + 2600;
        player.seekTo(numericTarget, true);
        lastPolledSec = numericTarget;
        lastPollWallMs = now;
      }
      var st = player.getPlayerState ? player.getPlayerState() : -1;
      if (shouldPlay) {
        if (st !== 1 && st !== 3) {
          player.playVideo();
        }
      } else {
        if (st === 1 || st === 3) {
          player.pauseVideo();
        }
      }
    } catch (e) {}
  };
</script>
</body>
</html>
    """.trimIndent()
}
