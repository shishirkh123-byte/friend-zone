package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.CoListeningPlayerController
import com.example.audio.SoundEffectsPlayer
import com.example.data.AvatarStorage
import com.example.data.FirestoreChatDoc
import com.example.data.FirestoreContactDoc
import com.example.data.FirestoreErrorHandler
import com.example.data.FirestoreStoryRoomDoc
import com.example.data.FirestoreUserDoc
import com.example.data.GeminiAssistantService
import com.example.data.GoogleAuthManager
import com.example.data.GoogleSignInResult
import com.example.data.MediaTransferStore
import com.example.data.PingHandleRepository
import com.example.data.UserPreferencesDataStore
import com.example.data.UserPrefsSnapshot
import com.example.model.AppLanguage
import com.example.model.AppLayer
import com.example.model.AudioSyncState
import com.example.model.AuthUser
import com.example.model.ChatMessage
import com.example.model.CoListeningPlayerUiState
import com.example.model.DirectoryUser
import com.example.model.Localization
import com.example.model.MediaUploadProgress
import com.example.model.NicknameAvailability
import com.example.model.PingTheme
import com.example.model.ReplyDraft
import com.example.model.SmartReplyUiState
import com.example.model.StoryRoom
import com.example.model.UserAccount
import com.example.model.VideoSyncState
import com.example.model.YouTubeUrlParser
import com.example.notifications.PingNotificationCoordinator
import com.example.notifications.PingNotificationHelper
import com.example.notifications.PingServiceController
import com.example.BuildConfig
import com.example.update.AppUpdateCheckState
import com.example.update.AppUpdateRepository
import com.example.update.AppUpdateScheduler
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

data class PingHandleUiState(
    val isInitialized: Boolean = false,
    val currentAuthUid: String? = null,
    val isSigningIn: Boolean = false,
    val isClaimingHandle: Boolean = false,
    val isSearchingNetwork: Boolean = false,
    val language: AppLanguage = AppLanguage.EN,
    val theme: PingTheme = PingTheme.CYAN,
    val soundEnabled: Boolean = true,
    val currentAccount: UserAccount? = null,
    val activeLayer: AppLayer = AppLayer.GATEWAY,
    val showProfileDrawerModal: Boolean = false,
    val claimInput: String = "",
    val claimAvatarPath: String? = null,
    val nicknameAvailability: NicknameAvailability = NicknameAvailability.Empty,
    val searchQuery: String = "",
    val onlineOnlyFilter: Boolean = false,
    val searchResults: List<DirectoryUser> = emptyList(),
    val connectedUsers: List<DirectoryUser> = emptyList(),
    val storyRooms: List<StoryRoom> = emptyList(),
    val activeChatPeer: DirectoryUser? = null,
    val activeChatMessages: List<ChatMessage> = emptyList(),
    val activeStoryRoom: StoryRoom? = null,
    val activeStoryRoomMessages: List<ChatMessage> = emptyList(),
    val mediaUploadProgress: MediaUploadProgress? = null,
    val downloadingPhotoIds: Set<String> = emptySet(),
    val cachedPhotoPaths: Map<String, String> = emptyMap(),
    val coListeningState: CoListeningPlayerUiState = CoListeningPlayerUiState(),
    val videoSyncState: VideoSyncState? = null,
    val videoResyncTrigger: Int = 0,
    val replyDraft: ReplyDraft? = null,
    val editingMessage: ChatMessage? = null,
    val smartReplyState: SmartReplyUiState = SmartReplyUiState.Idle,
    val sonarWaveTrigger: Int = 0,
    val magicBurstTrigger: Int = 0,
    val magicBurstEmoji: String = "✨",
    val toastMessage: String? = null,
    val toastTrigger: Int = 0
)

data class AppUpdateUiState(
    val checkState: AppUpdateCheckState = AppUpdateCheckState.Idle,
    val showUpdateDialog: Boolean = false,
    val waitingForInstallPermission: Boolean = false
) {
    val hasPendingUpdate: Boolean
        get() = checkState is AppUpdateCheckState.Available ||
            checkState is AppUpdateCheckState.Downloading ||
            checkState is AppUpdateCheckState.ReadyToInstall
}

private data class TransientUiState(
    val isSigningIn: Boolean = false,
    val isClaimingHandle: Boolean = false,
    val isSearchingNetwork: Boolean = false,
    val showProfileDrawerModal: Boolean = false,
    val claimInput: String = "",
    val claimAvatarPath: String? = null,
    val nicknameAvailability: NicknameAvailability = NicknameAvailability.Empty,
    val searchQuery: String = "",
    val exactSearchMatch: DirectoryUser? = null,
    val onlineOnlyFilter: Boolean = false,
    val activeChatPeerSnapshot: DirectoryUser? = null,
    val activeStoryRoomId: String? = null,
    val extraPeerProfiles: Map<String, DirectoryUser> = emptyMap(),
    val mediaUploadProgress: MediaUploadProgress? = null,
    val downloadingPhotoIds: Set<String> = emptySet(),
    val cachedPhotoPaths: Map<String, String> = emptyMap(),
    val videoResyncTrigger: Int = 0,
    val replyDraft: ReplyDraft? = null,
    val editingMessage: ChatMessage? = null,
    val smartReplyState: SmartReplyUiState = SmartReplyUiState.Idle,
    val sonarWaveTrigger: Int = 0,
    val magicBurstTrigger: Int = 0,
    val magicBurstEmoji: String = "✨",
    val toastMessage: String? = null,
    val toastTrigger: Int = 0
)

private data class AuthUserBundle(
    val authUser: AuthUser?,
    val ownDoc: FirestoreUserDoc?,
    val userDocLoaded: Boolean
)

private data class NetworkDataBundle(
    val observedPeers: Map<String, FirestoreUserDoc>,
    val contacts: List<FirestoreContactDoc>,
    val chats: List<FirestoreChatDoc>,
    val storyRooms: List<FirestoreStoryRoomDoc>,
    val presenceTick: Long
)

private data class ActiveAudioTarget(
    val sourceCollection: String,
    val docId: String,
    val sync: AudioSyncState?
)

@OptIn(ExperimentalCoroutinesApi::class)
class PingHandleViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsDataStore = UserPreferencesDataStore(application)
    private val avatarStorage = AvatarStorage(application)
    private val authManager = GoogleAuthManager(application)
    private val repository = PingHandleRepository(
        context = application,
        prefs = prefsDataStore,
        avatarStorage = avatarStorage
    )
    private val geminiAssistant = GeminiAssistantService()
    private val soundPlayer = SoundEffectsPlayer()
    private val notificationHelper = PingNotificationHelper(application)
    private val appUpdateRepository = AppUpdateRepository(application)
    private val mediaTransferStore = MediaTransferStore(application)
    private val coListeningPlayer = CoListeningPlayerController(
        context = application,
        mediaTransferStore = mediaTransferStore,
        calibratedNowMsProvider = { repository.getCalibratedNowMs() },
        onTrackPlaybackEnded = { endedSync -> handleCoListeningTrackEnded(endedSync) }
    )

    private val _appUpdateState = MutableStateFlow(AppUpdateUiState())
    val appUpdateState: StateFlow<AppUpdateUiState> = _appUpdateState

    private val transientState = MutableStateFlow(TransientUiState())
    private var toastJob: Job? = null
    private var availabilityCheckJob: Job? = null
    private var exactSearchJob: Job? = null
    private var presenceHeartbeatJob: Job? = null
    private var smartReplyJob: Job? = null
    private var updateCheckJob: Job? = null
    private var apkDownloadJob: Job? = null
    private var lastObservedChatId: String? = null
    private var lastObservedMessageIds: Set<String> = emptySet()
    private var lastObservedRoomId: String? = null
    private var lastObservedRoomMsgIds: Set<String> = emptySet()

    @Volatile
    private var isAppInForeground: Boolean = true

    private val presenceTickFlow = flow {
        var tick = 0L
        while (true) {
            emit(tick++)
            delay(15_000L)
        }
    }

    private val authUserFlow = authManager.authStateFlow
        .onEach { user ->
            if (user != null) {
                viewModelScope.launch {
                    repository.ensureUserDocument(user)
                    repository.calibrateServerClock(user.uid)
                    if (isAppInForeground) {
                        startPresenceHeartbeat(user.uid)
                    }
                }
            } else {
                stopPresenceHeartbeat()
                repository.clearSessionCaches()
                lastObservedChatId = null
                lastObservedMessageIds = emptySet()
                lastObservedRoomId = null
                lastObservedRoomMsgIds = emptySet()
                PingNotificationCoordinator.clearForSignOut(getApplication())
                PingServiceController.stopLiveService(getApplication())
            }
        }

    private val ownDocFlow = authUserFlow
        .map { it?.uid }
        .distinctUntilChanged()
        .flatMapLatest { uid ->
            if (uid == null) {
                flowOf(null to true)
            } else {
                repository.observeOwnUserDoc(uid)
                    .map { doc -> doc to true }
                    .catch { e ->
                        if (e is CancellationException) throw e
                        val fs = e as? FirebaseFirestoreException ?: e.cause as? FirebaseFirestoreException
                        if (fs != null) {
                            showToast(FirestoreErrorHandler.userFacingMessage(fs, "Failed to load profile."))
                        }
                        emit(null to true)
                    }
            }
        }

    private val authBundleFlow = combine(authUserFlow, ownDocFlow) { authUser, (doc, loaded) ->
        AuthUserBundle(authUser = authUser, ownDoc = doc, userDocLoaded = loaded)
    }

    private val contactsFlow = authUserFlow
        .map { it?.uid }
        .distinctUntilChanged()
        .flatMapLatest { uid ->
            if (uid == null) {
                flowOf(emptyList())
            } else {
                repository.observeContacts(uid).catch { e ->
                    if (e is CancellationException) throw e
                    emit(emptyList())
                }
            }
        }

    private val chatsFlow = authUserFlow
        .map { it?.uid }
        .distinctUntilChanged()
        .flatMapLatest { uid ->
            if (uid == null) {
                flowOf(emptyList())
            } else {
                repository.observeUserChats(uid)
                    .onEach { chats ->
                        handleIncomingChatNotifications(uid, chats)
                    }
                    .catch { e ->
                        if (e is CancellationException) throw e
                        emit(emptyList())
                    }
            }
        }

    private val storyRoomsFlow = authUserFlow
        .map { it?.uid }
        .distinctUntilChanged()
        .flatMapLatest { uid ->
            if (uid == null) {
                flowOf(emptyList())
            } else {
                repository.observeUserStoryRooms(uid).catch { e ->
                    if (e is CancellationException) throw e
                    emit(emptyList())
                }
            }
        }

    // Observe real-time presence strictly for already-connected contacts, chats, and Story Room members
    private val observedPeerUidsFlow = combine(
        authUserFlow.map { it?.uid }.distinctUntilChanged(),
        contactsFlow,
        chatsFlow,
        storyRoomsFlow,
        transientState.map {
            setOfNotNull(it.activeChatPeerSnapshot?.uid, it.exactSearchMatch?.uid)
        }.distinctUntilChanged()
    ) { myUid, contacts, chats, rooms, extraUids ->
        if (myUid == null) {
            emptySet()
        } else {
            buildSet {
                contacts.forEach { if (it.peerUid.isNotBlank() && it.peerUid != myUid) add(it.peerUid) }
                chats.forEach { c -> c.memberUids.forEach { if (it != myUid) add(it) } }
                rooms.forEach { r -> r.memberUids.forEach { if (it != myUid) add(it) } }
                extraUids.forEach { if (it != myUid) add(it) }
            }
        }
    }.distinctUntilChanged()

    private val observedPeersMapFlow = observedPeerUidsFlow
        .flatMapLatest { uids ->
            repository.observeUsersByUids(uids).catch { e ->
                if (e is CancellationException) throw e
                emit(emptyMap())
            }
        }

    private val networkBundleFlow = combine(
        observedPeersMapFlow,
        contactsFlow,
        chatsFlow,
        storyRoomsFlow,
        presenceTickFlow
    ) { observedPeers, contacts, chats, rooms, tick ->
        NetworkDataBundle(
            observedPeers = observedPeers,
            contacts = contacts,
            chats = chats,
            storyRooms = rooms,
            presenceTick = tick
        )
    }

    private val activeMessagesFlow = combine(
        authUserFlow.map { it?.uid }.distinctUntilChanged(),
        transientState.map { it.activeChatPeerSnapshot?.uid }.distinctUntilChanged()
    ) { myUid, peerUid ->
        if (myUid != null && peerUid != null) {
            myUid to repository.sortedChatId(myUid, peerUid)
        } else {
            null
        }
    }.flatMapLatest { pair ->
        if (pair == null) {
            lastObservedChatId = null
            lastObservedMessageIds = emptySet()
            flowOf(emptyList())
        } else {
            val (myUid, chatId) = pair
            repository.observeChatMessages(chatId, myUid)
                .onEach { messages ->
                    handleIncomingMessageEffects(chatId, messages)
                    prefetchChatPhotos(chatId, messages)
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    val fs = e as? FirebaseFirestoreException ?: e.cause as? FirebaseFirestoreException
                    if (fs != null) {
                        showToast(FirestoreErrorHandler.userFacingMessage(fs, "Could not sync messages."))
                    }
                    emit(emptyList())
                }
        }
    }

    private val activeStoryRoomMessagesFlow = combine(
        authUserFlow.map { it?.uid }.distinctUntilChanged(),
        transientState.map { it.activeStoryRoomId }.distinctUntilChanged()
    ) { myUid, roomId ->
        if (myUid != null && !roomId.isNullOrBlank()) myUid to roomId else null
    }.flatMapLatest { pair ->
        if (pair == null) {
            lastObservedRoomId = null
            lastObservedRoomMsgIds = emptySet()
            flowOf(emptyList())
        } else {
            val (myUid, roomId) = pair
            repository.observeStoryRoomMessages(roomId, myUid)
                .onEach { messages ->
                    handleIncomingStoryRoomEffects(roomId, messages)
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(emptyList())
                }
        }
    }

    private val activeAudioTargetFlow = combine(
        authUserFlow.map { it?.uid }.distinctUntilChanged(),
        transientState.map { it.activeChatPeerSnapshot?.uid to it.activeStoryRoomId }.distinctUntilChanged(),
        chatsFlow,
        storyRoomsFlow
    ) { myUid, (peerUid, roomId), chats, rooms ->
        when {
            myUid == null -> null
            !roomId.isNullOrBlank() -> {
                val room = rooms.firstOrNull { it.id == roomId }
                if (room != null) ActiveAudioTarget("storyRooms", room.id, room.audioSync) else null
            }
            peerUid != null -> {
                val chatId = repository.sortedChatId(myUid, peerUid)
                val sync = chats.firstOrNull { it.id == chatId }?.audioSync
                ActiveAudioTarget("chats", chatId, sync)
            }
            else -> null
        }
    }.distinctUntilChanged()

    init {
        appUpdateRepository.cleanupObsoleteDownloads()
        AppUpdateScheduler.ensurePeriodicUpdateCheck(getApplication())
        checkForAppUpdate(userInitiated = false, openDialogIfAvailable = true)

        viewModelScope.launch {
            activeAudioTargetFlow.collect { target ->
                if (target == null) {
                    coListeningPlayer.unloadTrack()
                } else {
                    coListeningPlayer.applyRemoteSync(
                        chatId = target.docId,
                        sync = target.sync,
                        sourceCollection = target.sourceCollection
                    )
                }
            }
        }
    }

    // Eagerly kept alive in viewModelScope so incoming chat notifications fire even while backgrounded!
    val uiState: StateFlow<PingHandleUiState> = combine(
        repository.prefsFlow,
        authBundleFlow,
        networkBundleFlow,
        combine(activeMessagesFlow, activeStoryRoomMessagesFlow) { chatMsgs, roomMsgs ->
            chatMsgs to roomMsgs
        },
        combine(transientState, coListeningPlayer.uiState) { transient, coListen ->
            transient to coListen
        }
    ) { prefs: UserPrefsSnapshot,
        authBundle: AuthUserBundle,
        networkBundle: NetworkDataBundle,
        messagesPair: Pair<List<ChatMessage>, List<ChatMessage>>,
        transientPair: Pair<TransientUiState, CoListeningPlayerUiState> ->

        val activeMessages = messagesPair.first
        val activeRoomMessages = messagesPair.second
        val transient = transientPair.first
        val coListeningState = transientPair.second

        val authUser = authBundle.authUser
        val localAvatarPath = authUser?.uid?.let { prefs.localAvatarsByUid[it] }
        val currentAccount = authUser?.let {
            repository.mapToUserAccount(
                authUser = it,
                userDoc = authBundle.ownDoc,
                localAvatarPath = localAvatarPath
            )
        }

        val isInitialized = authUser == null || authBundle.userDocLoaded
        val myUid = authUser?.uid

        val nowCalibrated = repository.getCalibratedNowMs()
        val observedDirByUid = networkBundle.observedPeers.mapValues { (_, doc) ->
            with(repository) { doc.toDirectoryUser(calibratedNowMs = nowCalibrated) }
        }
        val directoryByUid = transient.extraPeerProfiles + observedDirByUid

        val chatsByPeerUid = mutableMapOf<String, FirestoreChatDoc>()
        networkBundle.chats.forEach { chat ->
            val peerUid = chat.memberUids.firstOrNull { it != myUid } ?: return@forEach
            chatsByPeerUid[peerUid] = chat
        }

        val allConnectedUids = (networkBundle.contacts.map { it.peerUid } + chatsByPeerUid.keys).distinct()
        val connectedUsers = allConnectedUids.mapNotNull { peerUid ->
            if (peerUid == myUid) return@mapNotNull null
            val liveDir = directoryByUid[peerUid]
            val contact = networkBundle.contacts.firstOrNull { it.peerUid == peerUid }
            val chat = chatsByPeerUid[peerUid]
            val handleFromChat = chat?.memberHandles?.get(peerUid)
            val resolvedHandle = liveDir?.handle
                ?: contact?.peerHandle?.takeIf { it.isNotBlank() }
                ?: handleFromChat?.takeIf { it.isNotBlank() }
                ?: "User"
            val resolvedName = liveDir?.displayName
                ?: contact?.peerDisplayName?.takeIf { it.isNotBlank() }
                ?: resolvedHandle
            val lastMsg = chat?.lastMessage?.takeIf { it.isNotBlank() }

            DirectoryUser(
                uid = peerUid,
                handle = resolvedHandle,
                displayName = resolvedName,
                online = liveDir?.online ?: false,
                discoverable = liveDir?.discoverable ?: true,
                vibe = liveDir?.vibe ?: "Offline",
                avatarPath = liveDir?.avatarPath,
                lastMessagePreview = lastMsg ?: liveDir?.vibe ?: "Tap to start chatting"
            )
        }.sortedByDescending { peer ->
            chatsByPeerUid[peer.uid]?.updatedAt?.toDate()?.time ?: 0L
        }

        // Strict search-only discovery: new accounts see zero users until they search @nickname
        val cleanQuery = transient.searchQuery.trim().removePrefix("@").lowercase()
        val connectedMatches = if (cleanQuery.isEmpty()) {
            emptyList()
        } else {
            connectedUsers.filter { user ->
                user.handle.lowercase().contains(cleanQuery) ||
                    user.displayName.lowercase().contains(cleanQuery)
            }
        }
        val exactMatch = transient.exactSearchMatch?.let { match ->
            observedDirByUid[match.uid] ?: match
        }
        val searchResults = if (cleanQuery.isEmpty()) {
            emptyList()
        } else if (exactMatch != null &&
            exactMatch.handle.lowercase().contains(cleanQuery) &&
            connectedMatches.none { it.uid == exactMatch.uid }
        ) {
            listOf(exactMatch) + connectedMatches
        } else {
            connectedMatches
        }

        val storyRooms = networkBundle.storyRooms.map { roomDoc ->
            val members = roomDoc.memberUids.map { uid ->
                if (uid == myUid && currentAccount != null) {
                    DirectoryUser(
                        uid = myUid,
                        handle = currentAccount.handle ?: roomDoc.memberHandles[uid] ?: "You",
                        displayName = currentAccount.displayName,
                        online = currentAccount.showOnline,
                        discoverable = currentAccount.discoverable,
                        vibe = currentAccount.statusVibe,
                        avatarPath = currentAccount.avatarPath
                    )
                } else {
                    val livePeer = directoryByUid[uid]
                    DirectoryUser(
                        uid = uid,
                        handle = livePeer?.handle ?: roomDoc.memberHandles[uid] ?: "Listener",
                        displayName = livePeer?.displayName ?: roomDoc.memberHandles[uid] ?: "Listener",
                        online = livePeer?.online ?: false,
                        discoverable = livePeer?.discoverable ?: true,
                        vibe = livePeer?.vibe ?: "Offline",
                        avatarPath = livePeer?.avatarPath
                    )
                }
            }
            StoryRoom(
                id = roomDoc.id,
                roomCode = roomDoc.roomCode,
                title = roomDoc.title,
                hostUid = roomDoc.hostUid,
                hostHandle = roomDoc.hostHandle,
                memberUids = roomDoc.memberUids,
                memberHandles = roomDoc.memberHandles,
                members = members,
                audioSync = roomDoc.audioSync,
                videoSync = roomDoc.videoSync,
                updatedAtMs = roomDoc.updatedAt?.toDate()?.time ?: 0L
            )
        }.sortedByDescending { it.updatedAtMs }

        val activeStoryRoom = transient.activeStoryRoomId?.let { targetId ->
            storyRooms.firstOrNull { it.id == targetId }
        }

        val activePeerSnapshot = transient.activeChatPeerSnapshot
        val resolvedActivePeer = if (activeStoryRoom == null) {
            activePeerSnapshot?.let { snap ->
                connectedUsers.firstOrNull { it.uid == snap.uid }
                    ?: directoryByUid[snap.uid]
                    ?: snap
            }
        } else {
            null
        }

        val activeLayer = when {
            currentAccount == null -> AppLayer.GATEWAY
            currentAccount.handle.isNullOrBlank() -> AppLayer.CLAIM
            activeStoryRoom != null -> AppLayer.STORY_ROOM
            resolvedActivePeer != null -> AppLayer.CHAT
            else -> AppLayer.HUB
        }

        val activeVideoSync = when {
            activeStoryRoom != null -> activeStoryRoom.videoSync
            myUid != null && resolvedActivePeer != null -> {
                val activeChatId = repository.sortedChatId(myUid, resolvedActivePeer.uid)
                networkBundle.chats.firstOrNull { it.id == activeChatId }?.videoSync
            }
            else -> null
        }

        PingHandleUiState(
            isInitialized = isInitialized,
            currentAuthUid = myUid,
            isSigningIn = transient.isSigningIn,
            isClaimingHandle = transient.isClaimingHandle,
            isSearchingNetwork = transient.isSearchingNetwork,
            language = prefs.language,
            theme = prefs.theme,
            soundEnabled = prefs.soundEnabled,
            currentAccount = currentAccount,
            activeLayer = activeLayer,
            showProfileDrawerModal = transient.showProfileDrawerModal,
            claimInput = transient.claimInput,
            claimAvatarPath = transient.claimAvatarPath ?: currentAccount?.avatarPath,
            nicknameAvailability = transient.nicknameAvailability,
            searchQuery = transient.searchQuery,
            onlineOnlyFilter = transient.onlineOnlyFilter,
            searchResults = searchResults,
            connectedUsers = connectedUsers,
            storyRooms = storyRooms,
            activeChatPeer = resolvedActivePeer,
            activeChatMessages = activeMessages,
            activeStoryRoom = activeStoryRoom,
            activeStoryRoomMessages = activeRoomMessages,
            mediaUploadProgress = transient.mediaUploadProgress,
            downloadingPhotoIds = transient.downloadingPhotoIds,
            cachedPhotoPaths = transient.cachedPhotoPaths,
            coListeningState = coListeningState,
            videoSyncState = activeVideoSync,
            videoResyncTrigger = transient.videoResyncTrigger,
            replyDraft = transient.replyDraft,
            editingMessage = transient.editingMessage,
            smartReplyState = transient.smartReplyState,
            sonarWaveTrigger = transient.sonarWaveTrigger,
            magicBurstTrigger = transient.magicBurstTrigger,
            magicBurstEmoji = transient.magicBurstEmoji,
            toastMessage = transient.toastMessage,
            toastTrigger = transient.toastTrigger
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = PingHandleUiState()
    )

    private fun startPresenceHeartbeat(uid: String) {
        presenceHeartbeatJob?.cancel()
        presenceHeartbeatJob = viewModelScope.launch {
            while (isActive && isAppInForeground) {
                repository.setPresenceActive(uid, true)
                delay(25_000L)
            }
        }
    }

    private fun stopPresenceHeartbeat() {
        presenceHeartbeatJob?.cancel()
        presenceHeartbeatJob = null
    }

    fun setAppInForeground(inForeground: Boolean) {
        isAppInForeground = inForeground
        PingNotificationCoordinator.setForegroundState(
            inForeground = inForeground,
            activePeerUid = transientState.value.activeChatPeerSnapshot?.uid
        )
        val uid = authManager.currentUser()?.uid
        if (inForeground) {
            if (!uid.isNullOrBlank()) {
                startPresenceHeartbeat(uid)
            }
            uiState.value.activeChatPeer?.let { peer ->
                notificationHelper.cancelNotificationForPeer(peer.uid)
            }
        } else {
            stopPresenceHeartbeat()
            if (!uid.isNullOrBlank()) {
                viewModelScope.launch {
                    repository.setPresenceActive(uid, false)
                }
            }
        }
    }

    fun ensureLiveMessagingService() {
        val account = uiState.value.currentAccount
        if (account != null && !account.handle.isNullOrBlank()) {
            PingServiceController.startLiveService(getApplication())
        }
    }

    private fun handleIncomingChatNotifications(myUid: String, chats: List<FirestoreChatDoc>) {
        PingNotificationCoordinator.processChats(
            context = getApplication(),
            myUid = myUid,
            chats = chats,
            onForegroundNotificationFired = { isPing ->
                if (isPing) {
                    soundPlayer.playSonarPing(uiState.value.soundEnabled)
                } else {
                    soundPlayer.playMessageChime(uiState.value.soundEnabled, isIncoming = true)
                }
            }
        )
    }

    private fun handleIncomingMessageEffects(chatId: String, messages: List<ChatMessage>) {
        val currentIds = messages.map { it.id }.toSet()
        if (lastObservedChatId != chatId) {
            lastObservedChatId = chatId
            lastObservedMessageIds = currentIds
            return
        }
        val newIncoming = messages.filter { it.id !in lastObservedMessageIds && !it.isMine }
        lastObservedMessageIds = currentIds
        if (newIncoming.isNotEmpty() && isAppInForeground) {
            val hasPing = newIncoming.any { it.type == "ping" }
            val latestMagic = newIncoming.lastOrNull { it.type == "magic" }
            if (latestMagic != null) {
                val sparkEmoji = extractLeadingSparkEmoji(latestMagic.text)
                transientState.update {
                    it.copy(
                        magicBurstTrigger = it.magicBurstTrigger + 1,
                        magicBurstEmoji = sparkEmoji
                    )
                }
            }
            if (hasPing) {
                transientState.update { it.copy(sonarWaveTrigger = it.sonarWaveTrigger + 1) }
                soundPlayer.playSonarPing(uiState.value.soundEnabled)
            } else {
                soundPlayer.playMessageChime(uiState.value.soundEnabled, isIncoming = true)
            }
        }
    }

    private fun handleIncomingStoryRoomEffects(roomId: String, messages: List<ChatMessage>) {
        val currentIds = messages.map { it.id }.toSet()
        if (lastObservedRoomId != roomId) {
            lastObservedRoomId = roomId
            lastObservedRoomMsgIds = currentIds
            return
        }
        val newIncoming = messages.filter { it.id !in lastObservedRoomMsgIds && !it.isMine }
        lastObservedRoomMsgIds = currentIds
        if (newIncoming.isNotEmpty() && isAppInForeground) {
            val hasPing = newIncoming.any { it.type == "ping" }
            val latestMagic = newIncoming.lastOrNull { it.type == "magic" }
            if (latestMagic != null) {
                val sparkEmoji = extractLeadingSparkEmoji(latestMagic.text)
                transientState.update {
                    it.copy(
                        magicBurstTrigger = it.magicBurstTrigger + 1,
                        magicBurstEmoji = sparkEmoji
                    )
                }
            }
            if (hasPing) {
                transientState.update { it.copy(sonarWaveTrigger = it.sonarWaveTrigger + 1) }
                soundPlayer.playSonarPing(uiState.value.soundEnabled)
            } else {
                soundPlayer.playMessageChime(uiState.value.soundEnabled, isIncoming = true)
            }
        }
    }

    private fun extractLeadingSparkEmoji(text: String): String {
        val trimmed = text.trim()
        val token = trimmed.substringBefore(' ').trim()
        return if (token.isNotEmpty() && token.length <= 6 && !token.first().isLetterOrDigit()) {
            token
        } else {
            "✨"
        }
    }

    private fun appStrings() = Localization.get(uiState.value.language)

    fun showToast(message: String) {
        toastJob?.cancel()
        transientState.update {
            it.copy(toastMessage = message, toastTrigger = it.toastTrigger + 1)
        }
        toastJob = viewModelScope.launch {
            delay(2600L)
            transientState.update { it.copy(toastMessage = null) }
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            repository.setLanguage(language)
        }
    }

    fun setTheme(theme: PingTheme) {
        viewModelScope.launch {
            repository.setTheme(theme)
            soundPlayer.playMessageChime(uiState.value.soundEnabled, isIncoming = false)
            val s = Localization.get(uiState.value.language)
            val themeName = s.themeDisplayName(theme)
            showToast("${s.toastThemeSwitchedPrefix}$themeName${s.toastThemeSwitchedSuffix}")
        }
    }

    fun toggleSound() {
        val next = !uiState.value.soundEnabled
        viewModelScope.launch {
            repository.setSoundEnabled(next)
            if (next) {
                soundPlayer.playMessageChime(enabled = true, isIncoming = false)
            }
        }
    }

    fun launchGoogleSignIn(activityContext: Context) {
        if (transientState.value.isSigningIn) return
        viewModelScope.launch {
            transientState.update { it.copy(isSigningIn = true) }
            when (val result = authManager.signInWithGoogle(activityContext)) {
                is GoogleSignInResult.Success -> {
                    repository.ensureUserDocument(result.user)
                    transientState.update {
                        it.copy(
                            isSigningIn = false,
                            claimInput = "",
                            claimAvatarPath = null,
                            nicknameAvailability = NicknameAvailability.Empty,
                            searchQuery = "",
                            exactSearchMatch = null,
                            onlineOnlyFilter = false,
                            activeChatPeerSnapshot = null,
                            activeStoryRoomId = null,
                            extraPeerProfiles = emptyMap(),
                            replyDraft = null,
                            editingMessage = null,
                            smartReplyState = SmartReplyUiState.Idle
                        )
                    }
                    soundPlayer.playMessageChime(uiState.value.soundEnabled, isIncoming = false)
                }
                GoogleSignInResult.Cancelled -> {
                    transientState.update { it.copy(isSigningIn = false) }
                }
                is GoogleSignInResult.Failure -> {
                    transientState.update { it.copy(isSigningIn = false) }
                    showToast(result.message)
                }
            }
        }
    }

    fun backToGateway() {
        val pendingPath = transientState.value.claimAvatarPath
        val uid = authManager.currentUser()?.uid
        viewModelScope.launch {
            stopPresenceHeartbeat()
            if (!uid.isNullOrBlank()) {
                repository.setPresenceActive(uid, false)
            }
            repository.deleteTempAvatar(pendingPath)
            authManager.signOut()
            transientState.update {
                it.copy(
                    claimInput = "",
                    claimAvatarPath = null,
                    nicknameAvailability = NicknameAvailability.Empty,
                    activeChatPeerSnapshot = null,
                    activeStoryRoomId = null,
                    extraPeerProfiles = emptyMap(),
                    editingMessage = null,
                    smartReplyState = SmartReplyUiState.Idle
                )
            }
        }
    }

    fun updateClaimInput(raw: String) {
        val sanitized = repository.sanitizeNickname(raw)
        availabilityCheckJob?.cancel()

        val immediateState = when {
            sanitized.isEmpty() -> NicknameAvailability.Empty
            sanitized.length < 3 -> NicknameAvailability.TooShort
            else -> NicknameAvailability.Checking(sanitized)
        }
        transientState.update {
            it.copy(
                claimInput = sanitized,
                nicknameAvailability = immediateState
            )
        }

        if (sanitized.length >= 3) {
            val ownUid = uiState.value.currentAuthUid
            availabilityCheckJob = viewModelScope.launch {
                delay(280L)
                val result = repository.checkNicknameAvailabilityOnline(sanitized, ownUid)
                if (transientState.value.claimInput == sanitized) {
                    transientState.update { it.copy(nicknameAvailability = result) }
                }
            }
        }
    }

    fun applySuggestedNickname() {
        val availability = uiState.value.nicknameAvailability
        if (availability is NicknameAvailability.Taken) {
            updateClaimInput(availability.suggestion)
        }
    }

    fun onClaimAvatarPicked(uri: Uri) {
        val uid = uiState.value.currentAuthUid ?: "pending"
        val oldTemp = transientState.value.claimAvatarPath
        viewModelScope.launch {
            val savedPath = repository.savePickedAvatar(uri, "claim_$uid")
            if (savedPath != null) {
                repository.deleteTempAvatar(oldTemp)
                transientState.update { it.copy(claimAvatarPath = savedPath) }
                soundPlayer.playMessageChime(uiState.value.soundEnabled, isIncoming = false)
                showToast(appStrings().toastPhotoUpdated)
            }
        }
    }

    fun removeClaimAvatar() {
        val oldPath = transientState.value.claimAvatarPath
        transientState.update { it.copy(claimAvatarPath = null) }
        viewModelScope.launch {
            repository.deleteTempAvatar(oldPath)
            showToast(appStrings().toastPhotoRemoved)
        }
    }

    fun confirmClaimNickname() {
        val authUser = authManager.currentUser() ?: return
        val availability = uiState.value.nicknameAvailability
        if (availability !is NicknameAvailability.Available) return
        if (transientState.value.isClaimingHandle) return

        viewModelScope.launch {
            transientState.update { it.copy(isClaimingHandle = true) }
            val result = repository.claimNickname(
                authUser = authUser,
                rawNickname = availability.handle,
                pendingAvatarPath = transientState.value.claimAvatarPath
            )
            result.onSuccess { claimed ->
                transientState.update {
                    it.copy(
                        isClaimingHandle = false,
                        claimInput = "",
                        claimAvatarPath = null,
                        nicknameAvailability = NicknameAvailability.Empty
                    )
                }
                soundPlayer.playSonarPing(uiState.value.soundEnabled)
                showToast("@$claimed${appStrings().toastClaimedSuffix}")
            }.onFailure { err ->
                transientState.update { it.copy(isClaimingHandle = false) }
                showToast(FirestoreErrorHandler.userFacingMessage(err, "Could not lock nickname."))
                updateClaimInput(availability.handle)
            }
        }
    }

    fun updateSearchQuery(query: String) {
        exactSearchJob?.cancel()
        val clean = repository.sanitizeNickname(query)
        transientState.update {
            it.copy(
                searchQuery = query,
                exactSearchMatch = null,
                isSearchingNetwork = clean.length >= 3
            )
        }

        val ownUid = uiState.value.currentAuthUid ?: return
        if (clean.length >= 3) {
            exactSearchJob = viewModelScope.launch {
                delay(200L)
                val exactUser = repository.searchExactHandle(clean, excludeUid = ownUid)
                transientState.update { state ->
                    if (repository.sanitizeNickname(state.searchQuery).equals(clean, ignoreCase = true)) {
                        val updatedExtras = if (exactUser != null) {
                            state.extraPeerProfiles + (exactUser.uid to exactUser)
                        } else {
                            state.extraPeerProfiles
                        }
                        state.copy(
                            isSearchingNetwork = false,
                            exactSearchMatch = exactUser,
                            extraPeerProfiles = updatedExtras
                        )
                    } else {
                        state.copy(isSearchingNetwork = false)
                    }
                }
            }
        }
    }

    fun clearSearchQuery() {
        exactSearchJob?.cancel()
        transientState.update {
            it.copy(searchQuery = "", exactSearchMatch = null, isSearchingNetwork = false)
        }
    }

    fun setOnlineOnlyFilter(onlineOnly: Boolean) {
        transientState.update { it.copy(onlineOnlyFilter = onlineOnly) }
    }

    fun connectAndOpenChat(peer: DirectoryUser) {
        val authUser = authManager.currentUser() ?: return
        val ownHandle = uiState.value.currentAccount?.handle ?: return
        viewModelScope.launch {
            val res = repository.connectPeerAndEnsureChat(authUser, ownHandle, peer)
            res.onSuccess {
                soundPlayer.playMessageChime(uiState.value.soundEnabled, isIncoming = false)
                val s = appStrings()
                showToast("${s.toastConnectedPrefix}${peer.handle}${s.toastConnectedSuffix}")
                openChat(peer)
            }.onFailure { err ->
                showToast(FirestoreErrorHandler.userFacingMessage(err, "Could not connect."))
            }
        }
    }

    fun openChat(peer: DirectoryUser) {
        val authUser = authManager.currentUser() ?: return
        val ownHandle = uiState.value.currentAccount?.handle ?: return
        notificationHelper.cancelNotificationForPeer(peer.uid)
        PingNotificationCoordinator.updateActiveChatPeer(peer.uid)
        smartReplyJob?.cancel()
        transientState.update {
            it.copy(
                showProfileDrawerModal = false,
                activeStoryRoomId = null,
                activeChatPeerSnapshot = peer,
                replyDraft = null,
                editingMessage = null,
                smartReplyState = SmartReplyUiState.Idle,
                extraPeerProfiles = it.extraPeerProfiles + (peer.uid to peer)
            )
        }
        viewModelScope.launch {
            repository.calibrateServerClock(authUser.uid)
            repository.connectPeerAndEnsureChat(authUser, ownHandle, peer)
            repository.fetchUserByUid(peer.uid)?.let { fresh ->
                transientState.update { state ->
                    state.copy(
                        extraPeerProfiles = state.extraPeerProfiles + (fresh.uid to fresh)
                    )
                }
            }
        }
    }

    fun openChatFromNotification(peerUid: String, peerHandle: String) {
        if (peerUid.isBlank()) return
        val currentState = uiState.value
        if (currentState.currentAccount?.handle.isNullOrBlank()) return
        val existingPeer = currentState.connectedUsers.firstOrNull { it.uid == peerUid }
            ?: DirectoryUser(
                uid = peerUid,
                handle = peerHandle.ifBlank { "Friend" },
                displayName = peerHandle.ifBlank { "Friend" },
                online = false,
                discoverable = true,
                vibe = "Connected Handle",
                avatarPath = null
            )
        openChat(existingPeer)
    }

    fun closeChat() {
        PingNotificationCoordinator.updateActiveChatPeer(null)
        smartReplyJob?.cancel()
        transientState.update {
            it.copy(
                activeChatPeerSnapshot = null,
                replyDraft = null,
                editingMessage = null,
                smartReplyState = SmartReplyUiState.Idle
            )
        }
    }

    fun clearActiveChat() {
        val ownUid = uiState.value.currentAuthUid ?: return
        val peer = uiState.value.activeChatPeer ?: return
        val chatId = repository.sortedChatId(ownUid, peer.uid)
        val mediaIds = uiState.value.activeChatMessages.mapNotNull { it.mediaId }
        transientState.update { it.copy(replyDraft = null, editingMessage = null) }
        viewModelScope.launch {
            mediaTransferStore.clearCachedMediaForChat(mediaIds)
            repository.clearChatHistory(chatId)
                .onSuccess { showToast(appStrings().toastChatCleared) }
                .onFailure { err ->
                    showToast(FirestoreErrorHandler.userFacingMessage(err, "Could not clear chat."))
                }
        }
    }

    fun disconnectActiveContact() {
        val ownUid = uiState.value.currentAuthUid ?: return
        val peer = uiState.value.activeChatPeer ?: return
        viewModelScope.launch {
            repository.removeContact(ownUid, peer.uid)
                .onSuccess {
                    PingNotificationCoordinator.updateActiveChatPeer(null)
                    coListeningPlayer.unloadTrack()
                    transientState.update {
                        it.copy(
                            activeChatPeerSnapshot = null,
                            replyDraft = null,
                            editingMessage = null,
                            smartReplyState = SmartReplyUiState.Idle
                        )
                    }
                    showToast(appStrings().toastContactRemoved)
                }
                .onFailure { err ->
                    showToast(FirestoreErrorHandler.userFacingMessage(err, "Could not disconnect."))
                }
        }
    }

    fun setReplyDraft(message: ChatMessage?) {
        if (message == null) {
            clearReplyDraft()
            return
        }
        val preview = when (message.type) {
            "photo" -> "📷 ${message.mediaFileName ?: "Original Photo"}"
            else -> message.text
        }.trim().take(240)
        if (preview.isEmpty()) return

        transientState.update {
            it.copy(
                editingMessage = null,
                replyDraft = ReplyDraft(
                    messageId = message.id,
                    senderHandle = message.senderHandle,
                    previewText = preview
                )
            )
        }
    }

    fun clearReplyDraft() {
        transientState.update { it.copy(replyDraft = null) }
    }

    fun startEditMessage(message: ChatMessage) {
        if (!message.isMine || (message.type != "text" && message.type != "magic")) return
        transientState.update {
            it.copy(
                replyDraft = null,
                editingMessage = message
            )
        }
    }

    fun cancelEditMessage() {
        transientState.update { it.copy(editingMessage = null) }
    }

    fun submitMessageEdit(rawNewText: String) {
        val target = transientState.value.editingMessage ?: return
        val cleanText = rawNewText.trim().take(1000)
        if (cleanText.isEmpty()) return
        val authUser = authManager.currentUser() ?: return
        val activeRoom = uiState.value.activeStoryRoom
        val peer = uiState.value.activeChatPeer

        transientState.update { it.copy(editingMessage = null) }

        viewModelScope.launch {
            val result = when {
                activeRoom != null -> repository.editStoryRoomMessage(activeRoom.id, target.id, cleanText)
                peer != null -> {
                    val chatId = repository.sortedChatId(authUser.uid, peer.uid)
                    repository.editChatMessage(chatId, target.id, cleanText)
                }
                else -> return@launch
            }
            result.onSuccess {
                soundPlayer.playMessageChime(uiState.value.soundEnabled, isIncoming = false)
                showToast(appStrings().toastMsgEdited)
            }.onFailure { err ->
                showToast(FirestoreErrorHandler.userFacingMessage(err, "Could not edit message."))
            }
        }
    }

    fun deleteMessage(message: ChatMessage) {
        val authUser = authManager.currentUser() ?: return
        val activeRoom = uiState.value.activeStoryRoom
        val peer = uiState.value.activeChatPeer
        if (!message.isMine && activeRoom?.hostUid != authUser.uid) return

        if (transientState.value.editingMessage?.id == message.id) {
            transientState.update { it.copy(editingMessage = null) }
        }

        viewModelScope.launch {
            val result = when {
                activeRoom != null -> repository.deleteStoryRoomMessage(activeRoom.id, message.id)
                peer != null -> {
                    val chatId = repository.sortedChatId(authUser.uid, peer.uid)
                    repository.deleteChatMessage(chatId, message.id)
                }
                else -> return@launch
            }
            result.onSuccess {
                showToast(appStrings().toastMsgDeleted)
            }.onFailure { err ->
                showToast(FirestoreErrorHandler.userFacingMessage(err, "Could not delete message."))
            }
        }
    }

    fun requestGeminiSmartReplies() {
        val state = uiState.value
        val activeRoom = state.activeStoryRoom
        val peer = state.activeChatPeer
        val recentMsgs = if (activeRoom != null) state.activeStoryRoomMessages else state.activeChatMessages
        val title = activeRoom?.title ?: peer?.let { "@${it.handle}" } ?: return
        val mediaTitle = state.coListeningState.syncState?.takeIf { it.hasActiveTrack }?.trackTitle
            ?: state.videoSyncState?.takeIf { it.hasActiveVideo }?.videoTitle

        smartReplyJob?.cancel()
        transientState.update { it.copy(smartReplyState = SmartReplyUiState.Loading) }

        smartReplyJob = viewModelScope.launch {
            val result = geminiAssistant.generateSuggestions(
                recentMessages = recentMsgs,
                peerOrRoomTitle = title,
                activeMediaTitle = mediaTitle,
                preferredLanguage = state.language
            )
            transientState.update { current ->
                current.copy(
                    smartReplyState = result.fold(
                        onSuccess = { SmartReplyUiState.Success(it) },
                        onFailure = { err -> SmartReplyUiState.Error(err.message ?: "Gemini AI error.") }
                    )
                )
            }
        }
    }

    fun sendChatMessage(rawText: String, isPingChip: Boolean = false) {
        val text = rawText.trim()
        val authUser = authManager.currentUser() ?: return
        val ownHandle = uiState.value.currentAccount?.handle ?: return
        val peer = uiState.value.activeChatPeer ?: return
        if (text.isEmpty()) return

        val reply = transientState.value.replyDraft
        if (reply != null) {
            transientState.update { it.copy(replyDraft = null) }
        }

        sendRealtimeMessage(
            authUser = authUser,
            ownHandle = ownHandle,
            peer = peer,
            type = if (isPingChip) "ping" else "text",
            text = text,
            isPing = isPingChip,
            replyTo = reply
        )
    }

    fun sendMagicSpark(emoji: String, sparkMessage: String) {
        val cleanText = sparkMessage.trim()
        val authUser = authManager.currentUser() ?: return
        val ownHandle = uiState.value.currentAccount?.handle ?: return
        val peer = uiState.value.activeChatPeer ?: return
        if (cleanText.isEmpty()) return

        val reply = transientState.value.replyDraft
        transientState.update {
            it.copy(
                replyDraft = null,
                magicBurstTrigger = it.magicBurstTrigger + 1,
                magicBurstEmoji = emoji.ifBlank { "✨" }
            )
        }

        sendRealtimeMessage(
            authUser = authUser,
            ownHandle = ownHandle,
            peer = peer,
            type = "magic",
            text = cleanText,
            isPing = false,
            replyTo = reply
        )
    }

    fun toggleMessageReaction(message: ChatMessage, emoji: String) {
        val authUser = authManager.currentUser() ?: return
        val peer = uiState.value.activeChatPeer ?: return
        val currentOwnReaction = message.reactions[authUser.uid]
        val nextReaction = if (currentOwnReaction == emoji) null else emoji

        if (nextReaction != null) {
            transientState.update {
                it.copy(
                    magicBurstTrigger = it.magicBurstTrigger + 1,
                    magicBurstEmoji = nextReaction
                )
            }
            soundPlayer.playMessageChime(uiState.value.soundEnabled, isIncoming = false)
        }

        viewModelScope.launch {
            repository.toggleMessageReaction(
                authUser = authUser,
                peerUid = peer.uid,
                messageId = message.id,
                emoji = nextReaction
            ).onFailure { err ->
                showToast(FirestoreErrorHandler.userFacingMessage(err, "Could not update reaction."))
            }
        }
    }

    fun triggerSonarPing() {
        val authUser = authManager.currentUser() ?: return
        val ownHandle = uiState.value.currentAccount?.handle ?: return
        val peer = uiState.value.activeChatPeer ?: return
        val s = appStrings()
        val pingText = "@$ownHandle ${s.sonarPingSentConnector} @${peer.handle}"

        transientState.update { it.copy(sonarWaveTrigger = it.sonarWaveTrigger + 1) }

        sendRealtimeMessage(
            authUser = authUser,
            ownHandle = ownHandle,
            peer = peer,
            type = "ping",
            text = pingText,
            isPing = true,
            replyTo = null
        )
    }

    private fun sendRealtimeMessage(
        authUser: AuthUser,
        ownHandle: String,
        peer: DirectoryUser,
        type: String,
        text: String,
        isPing: Boolean,
        replyTo: ReplyDraft?
    ) {
        if (isPing) {
            soundPlayer.playSonarPing(uiState.value.soundEnabled)
        } else {
            soundPlayer.playMessageChime(uiState.value.soundEnabled, isIncoming = false)
        }

        viewModelScope.launch {
            val res = repository.sendMessage(
                authUser = authUser,
                ownHandle = ownHandle,
                peer = peer,
                type = type,
                text = text,
                replyTo = replyTo
            )
            res.onFailure { err ->
                showToast(FirestoreErrorHandler.userFacingMessage(err, "Message could not be sent."))
            }
        }
    }

    private fun prefetchChatPhotos(chatId: String, messages: List<ChatMessage>) {
        val photoMsgs = messages.filter { it.type == "photo" && !it.mediaId.isNullOrBlank() }
        if (photoMsgs.isEmpty()) return

        photoMsgs.forEach { msg ->
            val mediaId = msg.mediaId ?: return@forEach
            val existingCached = transientState.value.cachedPhotoPaths[mediaId]
            if (existingCached != null && File(existingCached).exists()) return@forEach

            val readyFile = mediaTransferStore.getCachedMediaFileIfReady(
                mediaId = mediaId,
                fileName = msg.mediaFileName ?: "photo.jpg",
                expectedByteSize = msg.mediaByteSize
            )
            if (readyFile != null) {
                transientState.update { state ->
                    state.copy(cachedPhotoPaths = state.cachedPhotoPaths + (mediaId to readyFile.absolutePath))
                }
            } else {
                ensurePhotoCached(msg, explicitChatId = chatId)
            }
        }
    }

    fun ensurePhotoCached(message: ChatMessage, explicitChatId: String? = null) {
        if (message.type != "photo") return
        val mediaId = message.mediaId ?: return
        val existingPath = transientState.value.cachedPhotoPaths[mediaId]
        if (existingPath != null && File(existingPath).exists()) return

        val chatId = explicitChatId ?: run {
            val ownUid = uiState.value.currentAuthUid ?: return
            val peerUid = uiState.value.activeChatPeer?.uid ?: return
            repository.sortedChatId(ownUid, peerUid)
        }

        if (message.id in transientState.value.downloadingPhotoIds) return
        transientState.update {
            it.copy(downloadingPhotoIds = it.downloadingPhotoIds + message.id)
        }

        viewModelScope.launch {
            try {
                val file = mediaTransferStore.ensureCachedMediaFile(
                    chatId = chatId,
                    mediaId = mediaId,
                    fileName = message.mediaFileName ?: "photo.jpg",
                    expectedByteSize = message.mediaByteSize
                )
                if (file != null) {
                    transientState.update { state ->
                        state.copy(cachedPhotoPaths = state.cachedPhotoPaths + (mediaId to file.absolutePath))
                    }
                }
            } finally {
                transientState.update { state ->
                    state.copy(downloadingPhotoIds = state.downloadingPhotoIds - message.id)
                }
            }
        }
    }

    fun sendOriginalPhoto(uri: Uri) {
        val authUser = authManager.currentUser() ?: return
        val ownHandle = uiState.value.currentAccount?.handle ?: return
        val peer = uiState.value.activeChatPeer ?: return
        if (transientState.value.mediaUploadProgress != null) return

        viewModelScope.launch {
            try {
                val staged = mediaTransferStore.stageOriginalImage(uri)
                if (staged == null) {
                    showToast(appStrings().photoPickErrorToast)
                    return@launch
                }
                transientState.update {
                    it.copy(
                        cachedPhotoPaths = it.cachedPhotoPaths + (staged.mediaId to staged.localFile.absolutePath),
                        mediaUploadProgress = MediaUploadProgress(
                            kind = "photo",
                            fileName = staged.fileName,
                            totalBytes = staged.byteSize,
                            uploadedBytes = 0L,
                            progress = 0f
                        )
                    )
                }
                val res = repository.sendPhotoMessage(
                    authUser = authUser,
                    ownHandle = ownHandle,
                    peer = peer,
                    staged = staged,
                    mediaTransferStore = mediaTransferStore,
                    onProgress = { uploaded, total ->
                        val ratio = if (total > 0L) (uploaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 1f
                        transientState.update { state ->
                            state.copy(
                                mediaUploadProgress = MediaUploadProgress(
                                    kind = "photo",
                                    fileName = staged.fileName,
                                    totalBytes = total,
                                    uploadedBytes = uploaded,
                                    progress = ratio
                                )
                            )
                        }
                    }
                )
                res.onSuccess {
                    soundPlayer.playMessageChime(uiState.value.soundEnabled, isIncoming = false)
                }.onFailure { err ->
                    showToast(FirestoreErrorHandler.userFacingMessage(err, "Photo could not be sent."))
                }
            } finally {
                transientState.update { it.copy(mediaUploadProgress = null) }
            }
        }
    }

    fun downloadOriginalPhotoToDevice(message: ChatMessage) {
        val ownUid = uiState.value.currentAuthUid ?: return
        val peer = uiState.value.activeChatPeer ?: return
        val mediaId = message.mediaId ?: return
        val chatId = repository.sortedChatId(ownUid, peer.uid)
        if (message.id in transientState.value.downloadingPhotoIds) return

        transientState.update {
            it.copy(downloadingPhotoIds = it.downloadingPhotoIds + message.id)
        }
        viewModelScope.launch {
            try {
                val res = mediaTransferStore.saveOriginalPhotoToDevice(
                    chatId = chatId,
                    mediaId = mediaId,
                    fileName = message.mediaFileName ?: "photo.jpg",
                    mimeType = message.mediaMimeType,
                    expectedByteSize = message.mediaByteSize
                )
                res.onSuccess { savedLocation ->
                    soundPlayer.playMessageChime(uiState.value.soundEnabled, isIncoming = false)
                    showToast("${appStrings().photoSavedToastPrefix}$savedLocation")
                }.onFailure {
                    showToast(appStrings().photoDownloadErrorToast)
                }
            } finally {
                transientState.update { state ->
                    state.copy(downloadingPhotoIds = state.downloadingPhotoIds - message.id)
                }
            }
        }
    }

    // ==================== Co-Listening Audio (Shared across 1:1 Chat & Story Room) ====================

    fun shareAudioFromDevice(uri: Uri) {
        val authUser = authManager.currentUser() ?: return
        val ownHandle = uiState.value.currentAccount?.handle ?: return
        val activeRoom = uiState.value.activeStoryRoom
        val peer = uiState.value.activeChatPeer
        if (activeRoom == null && peer == null) return
        if (transientState.value.mediaUploadProgress != null) return

        viewModelScope.launch {
            try {
                val staged = mediaTransferStore.stageAudioFile(uri)
                if (staged == null) {
                    showToast(appStrings().audioPickErrorToast)
                    return@launch
                }
                transientState.update {
                    it.copy(
                        mediaUploadProgress = MediaUploadProgress(
                            kind = "audio",
                            fileName = staged.fileName,
                            totalBytes = staged.byteSize,
                            uploadedBytes = 0L,
                            progress = 0f
                        )
                    )
                }

                val onProg: (Long, Long) -> Unit = { uploaded, total ->
                    val ratio = if (total > 0L) (uploaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 1f
                    transientState.update { state ->
                        state.copy(
                            mediaUploadProgress = MediaUploadProgress(
                                kind = "audio",
                                fileName = staged.fileName,
                                totalBytes = total,
                                uploadedBytes = uploaded,
                                progress = ratio
                            )
                        )
                    }
                }

                val res = if (activeRoom != null) {
                    repository.uploadStoryRoomAudioAndPublish(
                        roomId = activeRoom.id,
                        authUser = authUser,
                        ownHandle = ownHandle,
                        staged = staged,
                        mediaTransferStore = mediaTransferStore,
                        onProgress = onProg
                    )
                } else {
                    repository.uploadSharedAudioAndPublish(
                        authUser = authUser,
                        ownHandle = ownHandle,
                        peer = peer!!,
                        staged = staged,
                        mediaTransferStore = mediaTransferStore,
                        onProgress = onProg
                    )
                }

                res.onSuccess { syncState ->
                    val targetCol = if (activeRoom != null) "storyRooms" else "chats"
                    val targetId = activeRoom?.id ?: repository.sortedChatId(authUser.uid, peer!!.uid)
                    coListeningPlayer.applyRemoteSync(
                        chatId = targetId,
                        sync = syncState,
                        forceResync = true,
                        sourceCollection = targetCol
                    )
                    soundPlayer.playMessageChime(uiState.value.soundEnabled, isIncoming = false)
                }.onFailure { err ->
                    showToast(FirestoreErrorHandler.userFacingMessage(err, appStrings().audioPickErrorToast))
                }
            } finally {
                transientState.update { it.copy(mediaUploadProgress = null) }
            }
        }
    }

    fun shareAudioFromUrl(rawUrl: String, customTitle: String): Boolean {
        val trimmedUrl = rawUrl.trim()
        val parsed = runCatching { Uri.parse(trimmedUrl) }.getOrNull()
        val isHttpUrl = parsed != null &&
            (parsed.scheme.equals("http", ignoreCase = true) || parsed.scheme.equals("https", ignoreCase = true)) &&
            !parsed.host.isNullOrBlank()
        if (!isHttpUrl) return false

        val authUser = authManager.currentUser() ?: return false
        val ownHandle = uiState.value.currentAccount?.handle ?: return false
        val activeRoom = uiState.value.activeStoryRoom
        val peer = uiState.value.activeChatPeer
        if (activeRoom == null && peer == null) return false

        val derivedTitle = customTitle.trim().ifBlank {
            parsed?.lastPathSegment?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
                ?: parsed?.host
                ?: "Shared Audio"
        }.take(160)

        val syncState = AudioSyncState(
            trackId = "url_${repository.getCalibratedNowMs()}_${UUID.randomUUID().toString().take(6)}",
            trackTitle = derivedTitle,
            audioUrl = trimmedUrl.take(1950),
            mediaId = "",
            fileName = "",
            byteSize = 0L,
            durationSec = 0.0,
            isPlaying = false,
            currentTimeSec = 0.0,
            updatedAtMs = repository.getCalibratedNowMs(),
            controlledBy = ownHandle.take(32),
            sharedBy = ownHandle.take(32)
        )

        val targetCol = if (activeRoom != null) "storyRooms" else "chats"
        val targetId = activeRoom?.id ?: repository.sortedChatId(authUser.uid, peer!!.uid)
        coListeningPlayer.applyRemoteSync(
            chatId = targetId,
            sync = syncState,
            forceResync = true,
            sourceCollection = targetCol
        )

        viewModelScope.launch {
            val res = if (activeRoom != null) {
                repository.updateStoryRoomAudioSync(activeRoom.id, syncState)
            } else {
                repository.updateChatAudioSync(authUser, ownHandle, peer!!, syncState)
            }
            res.onSuccess {
                soundPlayer.playMessageChime(uiState.value.soundEnabled, isIncoming = false)
            }.onFailure { err ->
                showToast(FirestoreErrorHandler.userFacingMessage(err, "Could not share audio URL."))
            }
        }
        return true
    }

    fun toggleCoListeningPlayPause() {
        val currentSync = uiState.value.coListeningState.syncState ?: return
        val authUser = authManager.currentUser() ?: return
        val ownHandle = uiState.value.currentAccount?.handle ?: return
        val activeRoom = uiState.value.activeStoryRoom
        val peer = uiState.value.activeChatPeer
        if (activeRoom == null && peer == null) return

        val dur = coListeningPlayer.getResolvedDurationSeconds()
        val currentPos = coListeningPlayer.getCurrentPlaybackSeconds().let { pos ->
            if (dur > 0.0) pos.coerceIn(0.0, dur) else maxOf(0.0, pos)
        }
        val nextSync = currentSync.copy(
            isPlaying = !currentSync.isPlaying,
            currentTimeSec = currentPos,
            durationSec = maxOf(currentSync.durationSec, dur),
            updatedAtMs = repository.getCalibratedNowMs(),
            serverUpdatedAtMs = 0L,
            controlledBy = ownHandle.take(32)
        )
        val targetCol = if (activeRoom != null) "storyRooms" else "chats"
        val targetId = activeRoom?.id ?: repository.sortedChatId(authUser.uid, peer!!.uid)
        coListeningPlayer.applyRemoteSync(targetId, nextSync, forceResync = false, sourceCollection = targetCol)

        viewModelScope.launch {
            val res = if (activeRoom != null) {
                repository.updateStoryRoomAudioSync(activeRoom.id, nextSync)
            } else {
                repository.updateChatAudioSync(authUser, ownHandle, peer!!, nextSync)
            }
            res.onFailure { err ->
                showToast(FirestoreErrorHandler.userFacingMessage(err, "Could not update playback state."))
            }
        }
    }

    fun seekCoListening(targetSec: Double) {
        val currentSync = uiState.value.coListeningState.syncState ?: return
        val authUser = authManager.currentUser() ?: return
        val ownHandle = uiState.value.currentAccount?.handle ?: return
        val activeRoom = uiState.value.activeStoryRoom
        val peer = uiState.value.activeChatPeer
        if (activeRoom == null && peer == null) return

        val dur = coListeningPlayer.getResolvedDurationSeconds()
        val clamped = if (dur > 0.0) targetSec.coerceIn(0.0, dur) else maxOf(0.0, targetSec)
        coListeningPlayer.seekLocallyImmediate(clamped)

        val nextSync = currentSync.copy(
            currentTimeSec = clamped,
            durationSec = maxOf(currentSync.durationSec, dur),
            updatedAtMs = repository.getCalibratedNowMs(),
            serverUpdatedAtMs = 0L,
            controlledBy = ownHandle.take(32)
        )
        val targetCol = if (activeRoom != null) "storyRooms" else "chats"
        val targetId = activeRoom?.id ?: repository.sortedChatId(authUser.uid, peer!!.uid)
        coListeningPlayer.applyRemoteSync(targetId, nextSync, forceResync = true, sourceCollection = targetCol)

        viewModelScope.launch {
            val res = if (activeRoom != null) {
                repository.updateStoryRoomAudioSync(activeRoom.id, nextSync)
            } else {
                repository.updateChatAudioSync(authUser, ownHandle, peer!!, nextSync)
            }
            res.onFailure { err ->
                showToast(FirestoreErrorHandler.userFacingMessage(err, "Could not sync seek position."))
            }
        }
    }

    fun resyncCoListening() {
        coListeningPlayer.resyncNow()
    }

    fun clearCoListeningTrack() {
        val authUser = authManager.currentUser() ?: return
        val ownHandle = uiState.value.currentAccount?.handle ?: return
        val activeRoom = uiState.value.activeStoryRoom
        val peer = uiState.value.activeChatPeer
        if (activeRoom == null && peer == null) return

        coListeningPlayer.unloadTrack()
        viewModelScope.launch {
            val res = if (activeRoom != null) {
                repository.updateStoryRoomAudioSync(activeRoom.id, null)
            } else {
                repository.updateChatAudioSync(authUser, ownHandle, peer!!, null)
            }
            res.onFailure { err ->
                showToast(FirestoreErrorHandler.userFacingMessage(err, "Could not clear track."))
            }
        }
    }

    private fun handleCoListeningTrackEnded(endedSync: AudioSyncState) {
        val authUser = authManager.currentUser() ?: return
        val ownHandle = uiState.value.currentAccount?.handle ?: return
        val activeRoom = uiState.value.activeStoryRoom
        val peer = uiState.value.activeChatPeer
        if (activeRoom == null && peer == null) return

        val resetSync = endedSync.copy(
            isPlaying = false,
            currentTimeSec = 0.0,
            updatedAtMs = repository.getCalibratedNowMs(),
            serverUpdatedAtMs = 0L,
            controlledBy = ownHandle.take(32)
        )
        val targetCol = if (activeRoom != null) "storyRooms" else "chats"
        val targetId = activeRoom?.id ?: repository.sortedChatId(authUser.uid, peer!!.uid)
        coListeningPlayer.applyRemoteSync(targetId, resetSync, forceResync = true, sourceCollection = targetCol)

        viewModelScope.launch {
            if (activeRoom != null) {
                repository.updateStoryRoomAudioSync(activeRoom.id, resetSync)
            } else {
                repository.updateChatAudioSync(authUser, ownHandle, peer!!, resetSync)
            }
        }
    }

    fun getCalibratedNowMs(): Long = repository.getCalibratedNowMs()

    fun shareYoutubeVideo(rawUrl: String, customTitle: String): Boolean {
        val videoId = YouTubeUrlParser.extractVideoId(rawUrl) ?: return false
        val authUser = authManager.currentUser() ?: return false
        val ownHandle = uiState.value.currentAccount?.handle ?: return false
        val activeRoom = uiState.value.activeStoryRoom
        val peer = uiState.value.activeChatPeer
        if (activeRoom == null && peer == null) return false

        val cleanTitle = customTitle.trim().ifBlank { "YouTube • $videoId" }.take(160)
        val canonicalUrl = YouTubeUrlParser.canonicalWatchUrl(videoId)
        val syncState = VideoSyncState(
            videoId = videoId,
            videoUrl = canonicalUrl,
            videoTitle = cleanTitle,
            durationSec = 0.0,
            isPlaying = true,
            currentTimeSec = 0.0,
            updatedAtMs = repository.getCalibratedNowMs(),
            serverUpdatedAtMs = 0L,
            controlledBy = ownHandle.take(32),
            sharedBy = ownHandle.take(32)
        )

        viewModelScope.launch {
            val res = if (activeRoom != null) {
                repository.updateStoryRoomVideoSync(activeRoom.id, syncState)
            } else {
                repository.updateChatVideoSync(authUser, ownHandle, peer!!, syncState)
            }
            res.onSuccess {
                soundPlayer.playMessageChime(uiState.value.soundEnabled, isIncoming = false)
            }.onFailure { err ->
                showToast(FirestoreErrorHandler.userFacingMessage(err, "Could not share YouTube video."))
            }
        }
        return true
    }

    fun updateYoutubePlayback(isPlaying: Boolean, positionSec: Double, durationSec: Double) {
        val currentSync = uiState.value.videoSyncState ?: return
        if (!currentSync.hasActiveVideo) return
        val authUser = authManager.currentUser() ?: return
        val ownHandle = uiState.value.currentAccount?.handle ?: return
        val activeRoom = uiState.value.activeStoryRoom
        val peer = uiState.value.activeChatPeer
        if (activeRoom == null && peer == null) return

        val effDur = maxOf(currentSync.durationSec, durationSec.coerceAtLeast(0.0))
        val clampedPos = if (effDur > 0.0) {
            positionSec.coerceIn(0.0, effDur)
        } else {
            maxOf(0.0, positionSec)
        }

        val nextSync = currentSync.copy(
            isPlaying = isPlaying,
            currentTimeSec = clampedPos,
            durationSec = effDur,
            updatedAtMs = repository.getCalibratedNowMs(),
            serverUpdatedAtMs = 0L,
            controlledBy = ownHandle.take(32)
        )

        viewModelScope.launch {
            val res = if (activeRoom != null) {
                repository.updateStoryRoomVideoSync(activeRoom.id, nextSync)
            } else {
                repository.updateChatVideoSync(authUser, ownHandle, peer!!, nextSync)
            }
            res.onFailure { err ->
                showToast(FirestoreErrorHandler.userFacingMessage(err, "Could not sync YouTube playback."))
            }
        }
    }

    fun resyncYoutubePlayback() {
        transientState.update { it.copy(videoResyncTrigger = it.videoResyncTrigger + 1) }
    }

    fun clearYoutubeVideo() {
        val authUser = authManager.currentUser() ?: return
        val ownHandle = uiState.value.currentAccount?.handle ?: return
        val activeRoom = uiState.value.activeStoryRoom
        val peer = uiState.value.activeChatPeer
        if (activeRoom == null && peer == null) return

        viewModelScope.launch {
            val res = if (activeRoom != null) {
                repository.updateStoryRoomVideoSync(activeRoom.id, null)
            } else {
                repository.updateChatVideoSync(authUser, ownHandle, peer!!, null)
            }
            res.onFailure { err ->
                showToast(FirestoreErrorHandler.userFacingMessage(err, "Could not clear video."))
            }
        }
    }

    // ==================== Group Story Room Actions (Outside 1:1 Chat) ====================

    fun createStoryRoom(title: String, initialPeers: List<DirectoryUser>) {
        val authUser = authManager.currentUser() ?: return
        val ownHandle = uiState.value.currentAccount?.handle ?: return
        viewModelScope.launch {
            repository.createStoryRoom(authUser, ownHandle, title, initialPeers)
                .onSuccess { created ->
                    soundPlayer.playSonarPing(uiState.value.soundEnabled)
                    showToast("${appStrings().toastRoomCreatedPrefix}${created.roomCode}")
                    openStoryRoom(created.id)
                }
                .onFailure { err ->
                    showToast(FirestoreErrorHandler.userFacingMessage(err, "Could not create room."))
                }
        }
    }

    fun joinStoryRoomByCode(rawCode: String) {
        val authUser = authManager.currentUser() ?: return
        val ownHandle = uiState.value.currentAccount?.handle ?: return
        viewModelScope.launch {
            repository.joinStoryRoomByCode(authUser, ownHandle, rawCode)
                .onSuccess { joined ->
                    soundPlayer.playMessageChime(uiState.value.soundEnabled, isIncoming = false)
                    showToast("${appStrings().toastRoomJoinedPrefix}${joined.title}")
                    openStoryRoom(joined.id)
                }
                .onFailure { err ->
                    val s = appStrings()
                    val msg = when {
                        err.message == "ROOM_FULL" -> s.storyRoomFullError
                        err.message == "ROOM_NOT_FOUND" -> s.storyRoomNotFoundError
                        else -> FirestoreErrorHandler.userFacingMessage(err, s.storyRoomNotFoundError)
                    }
                    showToast(msg)
                }
        }
    }

    fun openStoryRoom(roomId: String) {
        smartReplyJob?.cancel()
        PingNotificationCoordinator.updateActiveChatPeer(null)
        transientState.update {
            it.copy(
                showProfileDrawerModal = false,
                activeChatPeerSnapshot = null,
                activeStoryRoomId = roomId,
                replyDraft = null,
                editingMessage = null,
                smartReplyState = SmartReplyUiState.Idle
            )
        }
        viewModelScope.launch {
            authManager.currentUser()?.uid?.let { uid ->
                repository.calibrateServerClock(uid)
            }
        }
    }

    fun closeStoryRoom() {
        smartReplyJob?.cancel()
        transientState.update {
            it.copy(
                activeStoryRoomId = null,
                replyDraft = null,
                editingMessage = null,
                smartReplyState = SmartReplyUiState.Idle
            )
        }
    }

    fun invitePeerToStoryRoom(peer: DirectoryUser) {
        val room = uiState.value.activeStoryRoom ?: return
        viewModelScope.launch {
            repository.invitePeerToStoryRoom(room.id, peer)
                .onSuccess {
                    soundPlayer.playMessageChime(uiState.value.soundEnabled, isIncoming = false)
                    showToast("${appStrings().toastRoomInvitedPrefix}${peer.handle}")
                }
                .onFailure { err ->
                    val msg = if (err.message == "ROOM_FULL") appStrings().storyRoomFullError
                    else FirestoreErrorHandler.userFacingMessage(err, "Could not invite friend.")
                    showToast(msg)
                }
        }
    }

    fun inviteHandleToStoryRoom(rawHandle: String) {
        val authUser = authManager.currentUser() ?: return
        val room = uiState.value.activeStoryRoom ?: return
        val clean = repository.sanitizeNickname(rawHandle)
        if (clean.length < 3) return

        viewModelScope.launch {
            val found = uiState.value.connectedUsers.firstOrNull {
                it.handle.equals(clean, ignoreCase = true)
            } ?: repository.searchExactHandle(clean, excludeUid = authUser.uid)

            if (found == null) {
                showToast("${appStrings().noSearchMatchPrefix}$clean")
                return@launch
            }
            invitePeerToStoryRoom(found)
        }
    }

    fun leaveOrDeleteActiveStoryRoom() {
        val authUser = authManager.currentUser() ?: return
        val room = uiState.value.activeStoryRoom ?: return
        val isHost = room.hostUid == authUser.uid

        coListeningPlayer.unloadTrack()
        transientState.update {
            it.copy(
                activeStoryRoomId = null,
                replyDraft = null,
                editingMessage = null,
                smartReplyState = SmartReplyUiState.Idle
            )
        }

        viewModelScope.launch {
            if (isHost) {
                repository.deleteStoryRoom(room.id, room.roomCode)
                    .onSuccess { showToast(appStrings().toastRoomDeleted) }
                    .onFailure { err ->
                        showToast(FirestoreErrorHandler.userFacingMessage(err, "Could not delete room."))
                    }
            } else {
                repository.leaveStoryRoom(room.id, authUser.uid)
                    .onSuccess { showToast(appStrings().toastRoomLeft) }
                    .onFailure { err ->
                        showToast(FirestoreErrorHandler.userFacingMessage(err, "Could not leave room."))
                    }
            }
        }
    }

    fun sendStoryRoomMessage(rawText: String, isPingChip: Boolean = false) {
        val text = rawText.trim()
        val authUser = authManager.currentUser() ?: return
        val ownHandle = uiState.value.currentAccount?.handle ?: return
        val room = uiState.value.activeStoryRoom ?: return
        if (text.isEmpty()) return

        val reply = transientState.value.replyDraft
        if (reply != null) {
            transientState.update { it.copy(replyDraft = null) }
        }
        val type = if (isPingChip) "ping" else "text"
        if (isPingChip) {
            soundPlayer.playSonarPing(uiState.value.soundEnabled)
        } else {
            soundPlayer.playMessageChime(uiState.value.soundEnabled, isIncoming = false)
        }

        viewModelScope.launch {
            repository.sendStoryRoomMessage(room.id, authUser, ownHandle, type, text, reply)
                .onFailure { err ->
                    showToast(FirestoreErrorHandler.userFacingMessage(err, "Message could not be sent."))
                }
        }
    }

    fun sendStoryRoomMagicSpark(emoji: String, sparkMessage: String) {
        val cleanText = sparkMessage.trim()
        val authUser = authManager.currentUser() ?: return
        val ownHandle = uiState.value.currentAccount?.handle ?: return
        val room = uiState.value.activeStoryRoom ?: return
        if (cleanText.isEmpty()) return

        val reply = transientState.value.replyDraft
        transientState.update {
            it.copy(
                replyDraft = null,
                magicBurstTrigger = it.magicBurstTrigger + 1,
                magicBurstEmoji = emoji.ifBlank { "✨" }
            )
        }
        soundPlayer.playMessageChime(uiState.value.soundEnabled, isIncoming = false)

        viewModelScope.launch {
            repository.sendStoryRoomMessage(room.id, authUser, ownHandle, "magic", cleanText, reply)
                .onFailure { err ->
                    showToast(FirestoreErrorHandler.userFacingMessage(err, "Magic spark could not be sent."))
                }
        }
    }

    fun toggleStoryRoomReaction(message: ChatMessage, emoji: String) {
        val authUser = authManager.currentUser() ?: return
        val room = uiState.value.activeStoryRoom ?: return
        val currentOwn = message.reactions[authUser.uid]
        val nextReaction = if (currentOwn == emoji) null else emoji

        if (nextReaction != null) {
            transientState.update {
                it.copy(
                    magicBurstTrigger = it.magicBurstTrigger + 1,
                    magicBurstEmoji = nextReaction
                )
            }
            soundPlayer.playMessageChime(uiState.value.soundEnabled, isIncoming = false)
        }

        viewModelScope.launch {
            repository.toggleStoryRoomReaction(room.id, authUser, message.id, nextReaction)
                .onFailure { err ->
                    showToast(FirestoreErrorHandler.userFacingMessage(err, "Could not update reaction."))
                }
        }
    }

    fun openProfileDrawer() {
        transientState.update { it.copy(showProfileDrawerModal = true) }
    }

    fun closeProfileDrawer() {
        transientState.update { it.copy(showProfileDrawerModal = false) }
    }

    fun onDrawerAvatarPicked(uri: Uri) {
        val account = uiState.value.currentAccount ?: return
        viewModelScope.launch {
            val savedPath = repository.savePickedAvatar(uri, "acct_${account.uid}")
            if (savedPath != null) {
                repository.setLocalAvatarForUser(account.uid, savedPath, account.avatarPath)
                soundPlayer.playMessageChime(uiState.value.soundEnabled, isIncoming = false)
                showToast(appStrings().toastPhotoUpdated)
            }
        }
    }

    fun removeDrawerAvatar() {
        val account = uiState.value.currentAccount ?: return
        viewModelScope.launch {
            repository.setLocalAvatarForUser(account.uid, null, account.avatarPath)
            showToast(appStrings().toastPhotoRemoved)
        }
    }

    fun updateStatusVibe(vibe: String) {
        val uid = uiState.value.currentAuthUid ?: return
        viewModelScope.launch {
            repository.updateStatusVibe(uid, vibe)
                .onSuccess {
                    soundPlayer.playMessageChime(uiState.value.soundEnabled, isIncoming = false)
                    showToast(appStrings().toastVibeUpdated)
                }
                .onFailure { err ->
                    showToast(FirestoreErrorHandler.userFacingMessage(err, "Could not update status."))
                }
        }
    }

    fun toggleDiscoverable() {
        val account = uiState.value.currentAccount ?: return
        viewModelScope.launch {
            repository.togglePrivacy(account.uid, discoverable = !account.discoverable)
                .onSuccess {
                    soundPlayer.playMessageChime(uiState.value.soundEnabled, isIncoming = false)
                }
                .onFailure { err ->
                    showToast(FirestoreErrorHandler.userFacingMessage(err, "Could not update privacy."))
                }
        }
    }

    fun toggleShowOnline() {
        val account = uiState.value.currentAccount ?: return
        viewModelScope.launch {
            repository.togglePrivacy(account.uid, showOnline = !account.showOnline)
                .onSuccess {
                    soundPlayer.playMessageChime(uiState.value.soundEnabled, isIncoming = false)
                }
                .onFailure { err ->
                    showToast(FirestoreErrorHandler.userFacingMessage(err, "Could not update status."))
                }
        }
    }

    fun copyOwnHandleNotification() {
        soundPlayer.playMessageChime(uiState.value.soundEnabled, isIncoming = false)
        showToast(appStrings().toastCopied)
    }

    fun signOutAndSwitchAccount() {
        val uid = authManager.currentUser()?.uid
        viewModelScope.launch {
            stopPresenceHeartbeat()
            if (!uid.isNullOrBlank()) {
                repository.setPresenceActive(uid, false)
            }
            authManager.signOut()
            transientState.update {
                it.copy(
                    showProfileDrawerModal = false,
                    activeChatPeerSnapshot = null,
                    activeStoryRoomId = null,
                    extraPeerProfiles = emptyMap(),
                    replyDraft = null,
                    editingMessage = null,
                    smartReplyState = SmartReplyUiState.Idle,
                    searchQuery = "",
                    exactSearchMatch = null,
                    onlineOnlyFilter = false,
                    claimInput = "",
                    claimAvatarPath = null,
                    nicknameAvailability = NicknameAvailability.Empty
                )
            }
        }
    }

    fun handleSystemBack(): Boolean {
        val s = uiState.value
        return when {
            s.showProfileDrawerModal -> {
                closeProfileDrawer()
                true
            }
            s.activeLayer == AppLayer.STORY_ROOM -> {
                closeStoryRoom()
                true
            }
            s.activeLayer == AppLayer.CHAT -> {
                closeChat()
                true
            }
            s.activeLayer == AppLayer.CLAIM -> {
                backToGateway()
                true
            }
            else -> false
        }
    }

    // ==================== GitHub Auto-Update & In-App APK Download ====================

    fun checkForAppUpdate(
        userInitiated: Boolean,
        openDialogIfAvailable: Boolean = true
    ) {
        val current = _appUpdateState.value.checkState
        if (current is AppUpdateCheckState.Checking || current is AppUpdateCheckState.Downloading) {
            if (userInitiated && current is AppUpdateCheckState.Downloading) {
                _appUpdateState.update { it.copy(showUpdateDialog = true) }
            }
            return
        }

        updateCheckJob?.cancel()
        if (userInitiated) {
            _appUpdateState.update { it.copy(checkState = AppUpdateCheckState.Checking) }
        }

        updateCheckJob = viewModelScope.launch {
            val result = appUpdateRepository.checkForUpdate()
            result.onSuccess { remoteInfo ->
                if (remoteInfo == null) {
                    _appUpdateState.update {
                        it.copy(
                            checkState = AppUpdateCheckState.UpToDate(
                                versionName = BuildConfig.VERSION_NAME,
                                versionCode = BuildConfig.VERSION_CODE
                            )
                        )
                    }
                    if (userInitiated) {
                        showToast(appStrings().updateUpToDateToast)
                    }
                } else {
                    val existingApk = appUpdateRepository.getExistingDownloadedApk(remoteInfo)
                    val nextState = if (existingApk != null) {
                        AppUpdateCheckState.ReadyToInstall(
                            info = remoteInfo,
                            apkFilePath = existingApk.absolutePath,
                            needsInstallPermission = !appUpdateRepository.canRequestPackageInstalls()
                        )
                    } else {
                        AppUpdateCheckState.Available(remoteInfo)
                    }
                    _appUpdateState.update {
                        it.copy(
                            checkState = nextState,
                            showUpdateDialog = openDialogIfAvailable || it.showUpdateDialog
                        )
                    }
                    if (!isAppInForeground && !appUpdateRepository.hasAlreadyNotifiedVersion(remoteInfo.uniqueVersionKey)) {
                        val s = appStrings()
                        val body = remoteInfo.releaseNotes.ifBlank { s.updateNotificationFallbackBody }
                        notificationHelper.showAppUpdateNotification(
                            versionName = remoteInfo.versionName,
                            releaseNotes = body,
                            title = "${s.updateNotificationTitlePrefix}${remoteInfo.versionName}"
                        )
                        appUpdateRepository.markVersionNotified(remoteInfo.uniqueVersionKey)
                    }
                }
            }.onFailure { err ->
                if (userInitiated) {
                    val msg = err.message ?: "Could not check for updates."
                    _appUpdateState.update { it.copy(checkState = AppUpdateCheckState.Error(msg)) }
                    showToast(msg)
                }
            }
        }
    }

    fun openUpdateDialogOrCheck() {
        val st = _appUpdateState.value.checkState
        when (st) {
            is AppUpdateCheckState.Available,
            is AppUpdateCheckState.Downloading,
            is AppUpdateCheckState.ReadyToInstall -> {
                _appUpdateState.update { it.copy(showUpdateDialog = true) }
            }
            else -> {
                checkForAppUpdate(userInitiated = true, openDialogIfAvailable = true)
            }
        }
    }

    fun openUpdateFromNotification() {
        notificationHelper.cancelAppUpdateNotification()
        val st = _appUpdateState.value.checkState
        when (st) {
            is AppUpdateCheckState.Available,
            is AppUpdateCheckState.Downloading,
            is AppUpdateCheckState.ReadyToInstall -> {
                _appUpdateState.update { it.copy(showUpdateDialog = true) }
            }
            else -> {
                _appUpdateState.update { it.copy(showUpdateDialog = true) }
                checkForAppUpdate(userInitiated = true, openDialogIfAvailable = true)
            }
        }
    }

    fun dismissUpdateDialog() {
        val current = _appUpdateState.value.checkState
        if (current is AppUpdateCheckState.Downloading) return
        val force = (current as? AppUpdateCheckState.Available)?.info?.forceUpdate == true ||
            (current as? AppUpdateCheckState.ReadyToInstall)?.info?.forceUpdate == true
        if (force) return
        _appUpdateState.update { it.copy(showUpdateDialog = false) }
    }

    fun startInAppApkDownload() {
        val st = _appUpdateState.value.checkState
        val remoteInfo = when (st) {
            is AppUpdateCheckState.Available -> st.info
            is AppUpdateCheckState.Error -> st.info
            is AppUpdateCheckState.ReadyToInstall -> {
                installReadyApkOrRequestPermission()
                return
            }
            else -> null
        } ?: return

        apkDownloadJob?.cancel()
        notificationHelper.cancelAppUpdateNotification()
        _appUpdateState.update {
            it.copy(
                showUpdateDialog = true,
                checkState = AppUpdateCheckState.Downloading(
                    info = remoteInfo,
                    downloadedBytes = 0L,
                    totalBytes = 0L,
                    progress = 0f
                )
            )
        }

        apkDownloadJob = viewModelScope.launch {
            appUpdateRepository.downloadApk(remoteInfo)
                .catch { err ->
                    val msg = err.message ?: "APK download failed."
                    _appUpdateState.update {
                        it.copy(checkState = AppUpdateCheckState.Error(msg, info = remoteInfo))
                    }
                    showToast(msg)
                }
                .collect { prog ->
                    val completedPath = prog.completedFilePath
                    if (completedPath != null) {
                        val canInstall = appUpdateRepository.canRequestPackageInstalls()
                        _appUpdateState.update {
                            it.copy(
                                checkState = AppUpdateCheckState.ReadyToInstall(
                                    info = remoteInfo,
                                    apkFilePath = completedPath,
                                    needsInstallPermission = !canInstall
                                )
                            )
                        }
                        if (canInstall) {
                            appUpdateRepository.launchApkInstaller(completedPath)
                        }
                    } else {
                        _appUpdateState.update {
                            it.copy(
                                checkState = AppUpdateCheckState.Downloading(
                                    info = remoteInfo,
                                    downloadedBytes = prog.downloadedBytes,
                                    totalBytes = prog.totalBytes,
                                    progress = prog.progress
                                )
                            )
                        }
                    }
                }
        }
    }

    fun installReadyApkOrRequestPermission() {
        val ready = _appUpdateState.value.checkState as? AppUpdateCheckState.ReadyToInstall ?: return
        if (appUpdateRepository.canRequestPackageInstalls()) {
            _appUpdateState.update {
                it.copy(
                    waitingForInstallPermission = false,
                    checkState = ready.copy(needsInstallPermission = false)
                )
            }
            appUpdateRepository.launchApkInstaller(ready.apkFilePath)
        } else {
            _appUpdateState.update {
                it.copy(
                    waitingForInstallPermission = true,
                    checkState = ready.copy(needsInstallPermission = true)
                )
            }
            appUpdateRepository.openUnknownAppSourcesSettings()
        }
    }

    fun onAppResumedForUpdates() {
        AppUpdateScheduler.ensurePeriodicUpdateCheck(getApplication())
        val state = _appUpdateState.value
        val ready = state.checkState as? AppUpdateCheckState.ReadyToInstall
        if (ready != null && state.waitingForInstallPermission && appUpdateRepository.canRequestPackageInstalls()) {
            _appUpdateState.update {
                it.copy(
                    waitingForInstallPermission = false,
                    checkState = ready.copy(needsInstallPermission = false)
                )
            }
            appUpdateRepository.launchApkInstaller(ready.apkFilePath)
            return
        }

        val elapsedMs = System.currentTimeMillis() - appUpdateRepository.getLastCheckTimeMs()
        if (elapsedMs > 15 * 60_000L && state.checkState !is AppUpdateCheckState.Downloading) {
            checkForAppUpdate(userInitiated = false, openDialogIfAvailable = true)
        }
    }

    override fun onCleared() {
        stopPresenceHeartbeat()
        coListeningPlayer.release()
        super.onCleared()
    }
}
