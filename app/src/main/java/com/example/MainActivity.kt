package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.configureAppCheck
import com.example.data.findActivity
import com.example.model.AppLayer
import com.example.model.Localization
import com.example.notifications.PingNotificationHelper
import com.example.notifications.PingServiceController
import com.example.ui.components.AmbientCyberBackground
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.ToastBanner
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.GatewayScreen
import com.example.ui.screens.HubScreen
import com.example.ui.screens.NicknameClaimScreen
import com.example.ui.screens.ProfileDrawerModal
import com.example.ui.screens.StoryRoomScreen
import com.example.ui.theme.LocalPingPalette
import com.example.ui.theme.PingHandleTheme
import com.example.update.AppUpdateScheduler
import com.example.viewmodel.PingHandleViewModel

class MainActivity : ComponentActivity() {
    private val mainViewModel: PingHandleViewModel by viewModels()
    private var pendingDeepLinkPeer by mutableStateOf<Pair<String, String>?>(null)
    private var pendingOpenAppUpdate by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        captureDeepLink(intent)
        setContent {
            PingHandleApp(
                viewModel = mainViewModel,
                pendingDeepLinkPeer = pendingDeepLinkPeer,
                onDeepLinkConsumed = { pendingDeepLinkPeer = null },
                pendingOpenAppUpdate = pendingOpenAppUpdate,
                onAppUpdateDeepLinkConsumed = { pendingOpenAppUpdate = false }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureDeepLink(intent)
    }

    private fun captureDeepLink(intent: Intent?) {
        if (intent?.getBooleanExtra(PingNotificationHelper.EXTRA_OPEN_APP_UPDATE, false) == true) {
            pendingOpenAppUpdate = true
        }
        val peerUid = intent?.getStringExtra(PingNotificationHelper.EXTRA_PEER_UID) ?: return
        val peerHandle = intent.getStringExtra(PingNotificationHelper.EXTRA_PEER_HANDLE).orEmpty()
        pendingDeepLinkPeer = peerUid to peerHandle
    }
}

@Composable
fun PingHandleApp(
    viewModel: PingHandleViewModel = viewModel(),
    pendingDeepLinkPeer: Pair<String, String>? = null,
    onDeepLinkConsumed: () -> Unit = {},
    pendingOpenAppUpdate: Boolean = false,
    onAppUpdateDeepLinkConsumed: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val appUpdateState by viewModel.appUpdateState.collectAsStateWithLifecycle()
    val strings = Localization.get(state.language)
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    fun checkNotificationsGranted(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED &&
                NotificationManagerCompat.from(context).areNotificationsEnabled()
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    var notificationsEnabled by remember { mutableStateOf(checkNotificationsGranted()) }
    var batteryUnrestricted by remember {
        mutableStateOf(PingServiceController.isBatteryUnrestricted(context))
    }
    var askedNotificationThisSession by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        notificationsEnabled = checkNotificationsGranted()
        if (notificationsEnabled) {
            viewModel.ensureLiveMessagingService()
        }
    }

    // Track foreground/background state & re-check OS notification + battery permission on resume
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    viewModel.setAppInForeground(true)
                    notificationsEnabled = checkNotificationsGranted()
                    batteryUnrestricted = PingServiceController.isBatteryUnrestricted(context)
                    viewModel.ensureLiveMessagingService()
                    viewModel.resyncCoListening()
                    viewModel.resyncYoutubePlayback()
                }
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.resyncCoListening()
                    viewModel.resyncYoutubePlayback()
                    viewModel.onAppResumedForUpdates()
                }
                Lifecycle.Event.ON_STOP -> {
                    viewModel.setAppInForeground(false)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Ensure background GitHub update check WorkManager runs on EVERY phone regardless of login state
    LaunchedEffect(Unit) {
        AppUpdateScheduler.ensurePeriodicUpdateCheck(context)
    }

    // Request POST_NOTIFICATIONS runtime permission on Android 13+ for update & message alerts, and ensure background live service starts once in Hub
    LaunchedEffect(state.activeLayer, state.currentAuthUid, state.isInitialized, notificationsEnabled) {
        if (state.activeLayer == AppLayer.HUB ||
            state.activeLayer == AppLayer.CHAT ||
            state.activeLayer == AppLayer.STORY_ROOM
        ) {
            viewModel.ensureLiveMessagingService()
        }
        if (state.isInitialized &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !notificationsEnabled &&
            !askedNotificationThisSession
        ) {
            askedNotificationThisSession = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Handle tapping an app update notification to jump straight into the in-app auto-downloader
    LaunchedEffect(pendingOpenAppUpdate) {
        if (pendingOpenAppUpdate) {
            viewModel.openUpdateFromNotification()
            onAppUpdateDeepLinkConsumed()
        }
    }

    // Handle tapping a message/Ping notification to jump directly into that peer's chat
    LaunchedEffect(pendingDeepLinkPeer, state.isInitialized, state.currentAccount?.handle) {
        val target = pendingDeepLinkPeer
        if (target != null && state.isInitialized && !state.currentAccount?.handle.isNullOrBlank()) {
            viewModel.openChatFromNotification(target.first, target.second)
            onDeepLinkConsumed()
        }
    }

    BackHandler(
        enabled = state.showProfileDrawerModal ||
            state.activeLayer == AppLayer.CHAT ||
            state.activeLayer == AppLayer.STORY_ROOM ||
            state.activeLayer == AppLayer.CLAIM
    ) {
        viewModel.handleSystemBack()
    }

    PingHandleTheme(selectedTheme = state.theme) {
        val palette = LocalPingPalette.current
        Box(modifier = Modifier.fillMaxSize()) {
            AmbientCyberBackground()

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 520.dp)
                            .fillMaxSize()
                    ) {
                        if (!state.isInitialized) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = palette.accent,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        } else {
                            key(state.currentAuthUid) {
                                AnimatedContent(
                                    targetState = state.activeLayer,
                                    transitionSpec = {
                                        (slideInHorizontally(tween(240)) { it / 8 } + fadeIn(tween(240)))
                                            .togetherWith(slideOutHorizontally(tween(180)) { -it / 10 } + fadeOut(tween(180)))
                                    },
                                    label = "layer_transition"
                                ) { layer ->
                                    when (layer) {
                                        AppLayer.GATEWAY -> {
                                            GatewayScreen(
                                                strings = strings,
                                                currentLanguage = state.language,
                                                isSigningIn = state.isSigningIn,
                                                onSelectLanguage = viewModel::setLanguage,
                                                onContinueWithGoogle = {
                                                    val activityCtx = context.findActivity() ?: context
                                                    viewModel.launchGoogleSignIn(activityCtx)
                                                }
                                            )
                                        }

                                        AppLayer.CLAIM -> {
                                            val acct = state.currentAccount
                                            if (acct != null) {
                                                NicknameClaimScreen(
                                                    strings = strings,
                                                    userEmail = acct.email,
                                                    claimInput = state.claimInput,
                                                    claimAvatarPath = state.claimAvatarPath,
                                                    availability = state.nicknameAvailability,
                                                    isClaimingHandle = state.isClaimingHandle,
                                                    onBackToGateway = viewModel::backToGateway,
                                                    onNicknameChange = viewModel::updateClaimInput,
                                                    onApplySuggestion = viewModel::applySuggestedNickname,
                                                    onAvatarPicked = viewModel::onClaimAvatarPicked,
                                                    onRemoveAvatar = viewModel::removeClaimAvatar,
                                                    onConfirmClaim = viewModel::confirmClaimNickname
                                                )
                                            }
                                        }

                                        AppLayer.HUB -> {
                                            val acct = state.currentAccount
                                            if (acct != null) {
                                                HubScreen(
                                                    strings = strings,
                                                    account = acct,
                                                    searchQuery = state.searchQuery,
                                                    isSearchingNetwork = state.isSearchingNetwork,
                                                    onlineOnlyFilter = state.onlineOnlyFilter,
                                                    searchResults = state.searchResults,
                                                    connectedUsers = state.connectedUsers,
                                                    storyRooms = state.storyRooms,
                                                    onSearchQueryChange = viewModel::updateSearchQuery,
                                                    onClearSearch = viewModel::clearSearchQuery,
                                                    onSelectOnlineFilter = viewModel::setOnlineOnlyFilter,
                                                    onConnectUser = viewModel::connectAndOpenChat,
                                                    onOpenChat = viewModel::openChat,
                                                    onCreateStoryRoom = viewModel::createStoryRoom,
                                                    onJoinStoryRoomByCode = viewModel::joinStoryRoomByCode,
                                                    onOpenStoryRoom = { room -> viewModel.openStoryRoom(room.id) },
                                                    onOpenSettings = viewModel::openProfileDrawer,
                                                    onHandleCopied = viewModel::copyOwnHandleNotification,
                                                    hasPendingUpdate = appUpdateState.hasPendingUpdate
                                                )
                                            }
                                        }

                                        AppLayer.CHAT -> {
                                            val acct = state.currentAccount
                                            val peer = state.activeChatPeer
                                            if (acct != null && peer != null) {
                                                ChatScreen(
                                                    strings = strings,
                                                    ownAccount = acct,
                                                    peer = peer,
                                                    messages = state.activeChatMessages,
                                                    mediaUploadProgress = state.mediaUploadProgress,
                                                    downloadingPhotoIds = state.downloadingPhotoIds,
                                                    cachedPhotoPaths = state.cachedPhotoPaths,
                                                    coListeningState = state.coListeningState,
                                                    videoSyncState = state.videoSyncState,
                                                    videoResyncTrigger = state.videoResyncTrigger,
                                                    calibratedNowMsProvider = { viewModel.getCalibratedNowMs() },
                                                    replyDraft = state.replyDraft,
                                                    editingMessage = state.editingMessage,
                                                    smartReplyState = state.smartReplyState,
                                                    sonarWaveTrigger = state.sonarWaveTrigger,
                                                    magicBurstTrigger = state.magicBurstTrigger,
                                                    magicBurstEmoji = state.magicBurstEmoji,
                                                    onBack = viewModel::closeChat,
                                                    onSendMessage = { text -> viewModel.sendChatMessage(text) },
                                                    onSendQuickChip = { chipText, isPing ->
                                                        viewModel.sendChatMessage(chipText, isPingChip = isPing)
                                                    },
                                                    onSendMagicSpark = viewModel::sendMagicSpark,
                                                    onSetReplyDraft = viewModel::setReplyDraft,
                                                    onClearReplyDraft = viewModel::clearReplyDraft,
                                                    onStartEditMessage = viewModel::startEditMessage,
                                                    onCancelEditMessage = viewModel::cancelEditMessage,
                                                    onSubmitEditMessage = viewModel::submitMessageEdit,
                                                    onDeleteMessage = viewModel::deleteMessage,
                                                    onRequestSmartReplies = viewModel::requestGeminiSmartReplies,
                                                    onToggleReaction = viewModel::toggleMessageReaction,
                                                    onTriggerSonarPing = viewModel::triggerSonarPing,
                                                    onSendOriginalPhoto = viewModel::sendOriginalPhoto,
                                                    onEnsurePhotoCached = { msg -> viewModel.ensurePhotoCached(msg) },
                                                    onDownloadOriginalPhoto = viewModel::downloadOriginalPhotoToDevice,
                                                    onShareAudioFromDevice = viewModel::shareAudioFromDevice,
                                                    onShareAudioFromUrl = viewModel::shareAudioFromUrl,
                                                    onToggleCoListeningPlayPause = viewModel::toggleCoListeningPlayPause,
                                                    onSeekCoListening = viewModel::seekCoListening,
                                                    onResyncCoListening = viewModel::resyncCoListening,
                                                    onClearCoListeningTrack = viewModel::clearCoListeningTrack,
                                                    onShareYoutubeVideo = viewModel::shareYoutubeVideo,
                                                    onUpdateYoutubePlayback = viewModel::updateYoutubePlayback,
                                                    onResyncYoutube = viewModel::resyncYoutubePlayback,
                                                    onClearYoutubeVideo = viewModel::clearYoutubeVideo,
                                                    onClearChat = viewModel::clearActiveChat,
                                                    onDisconnectContact = viewModel::disconnectActiveContact
                                                )
                                            }
                                        }

                                        AppLayer.STORY_ROOM -> {
                                            val acct = state.currentAccount
                                            val room = state.activeStoryRoom
                                            if (acct != null && room != null) {
                                                StoryRoomScreen(
                                                    strings = strings,
                                                    ownAccount = acct,
                                                    room = room,
                                                    messages = state.activeStoryRoomMessages,
                                                    connectedUsers = state.connectedUsers,
                                                    mediaUploadProgress = state.mediaUploadProgress,
                                                    coListeningState = state.coListeningState,
                                                    videoSyncState = state.videoSyncState,
                                                    videoResyncTrigger = state.videoResyncTrigger,
                                                    calibratedNowMsProvider = { viewModel.getCalibratedNowMs() },
                                                    replyDraft = state.replyDraft,
                                                    editingMessage = state.editingMessage,
                                                    smartReplyState = state.smartReplyState,
                                                    magicBurstTrigger = state.magicBurstTrigger,
                                                    magicBurstEmoji = state.magicBurstEmoji,
                                                    onBack = viewModel::closeStoryRoom,
                                                    onCopyRoomCode = {
                                                        viewModel.showToast(strings.copyRoomCodeToast)
                                                    },
                                                    onInvitePeer = viewModel::invitePeerToStoryRoom,
                                                    onInviteHandle = viewModel::inviteHandleToStoryRoom,
                                                    onLeaveOrDeleteRoom = viewModel::leaveOrDeleteActiveStoryRoom,
                                                    onSendMessage = { text -> viewModel.sendStoryRoomMessage(text) },
                                                    onSendQuickChip = { chipText, isPing ->
                                                        viewModel.sendStoryRoomMessage(chipText, isPingChip = isPing)
                                                    },
                                                    onSendMagicSpark = viewModel::sendStoryRoomMagicSpark,
                                                    onSetReplyDraft = viewModel::setReplyDraft,
                                                    onClearReplyDraft = viewModel::clearReplyDraft,
                                                    onStartEditMessage = viewModel::startEditMessage,
                                                    onCancelEditMessage = viewModel::cancelEditMessage,
                                                    onSubmitEditMessage = viewModel::submitMessageEdit,
                                                    onDeleteMessage = viewModel::deleteMessage,
                                                    onRequestSmartReplies = viewModel::requestGeminiSmartReplies,
                                                    onToggleReaction = viewModel::toggleStoryRoomReaction,
                                                    onShareAudioFromDevice = viewModel::shareAudioFromDevice,
                                                    onShareAudioFromUrl = viewModel::shareAudioFromUrl,
                                                    onToggleCoListeningPlayPause = viewModel::toggleCoListeningPlayPause,
                                                    onSeekCoListening = viewModel::seekCoListening,
                                                    onResyncCoListening = viewModel::resyncCoListening,
                                                    onClearCoListeningTrack = viewModel::clearCoListeningTrack,
                                                    onShareYoutubeVideo = viewModel::shareYoutubeVideo,
                                                    onUpdateYoutubePlayback = viewModel::updateYoutubePlayback,
                                                    onResyncYoutube = viewModel::resyncYoutubePlayback,
                                                    onClearYoutubeVideo = viewModel::clearYoutubeVideo
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    ToastBanner(
                        message = state.toastMessage,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 26.dp)
                    )
                }
            }

            val currentAccount = state.currentAccount
            if (state.showProfileDrawerModal && currentAccount != null) {
                ProfileDrawerModal(
                    strings = strings,
                    account = currentAccount,
                    selectedTheme = state.theme,
                    soundEnabled = state.soundEnabled,
                    notificationsEnabled = notificationsEnabled,
                    batteryUnrestricted = batteryUnrestricted,
                    currentLanguage = state.language,
                    appUpdateCheckState = appUpdateState.checkState,
                    onDismiss = viewModel::closeProfileDrawer,
                    onCopyHandle = viewModel::copyOwnHandleNotification,
                    onAvatarPicked = viewModel::onDrawerAvatarPicked,
                    onRemoveAvatar = viewModel::removeDrawerAvatar,
                    onSelectStatusVibe = viewModel::updateStatusVibe,
                    onSelectTheme = viewModel::setTheme,
                    onToggleSound = viewModel::toggleSound,
                    onRequestNotifications = {
                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationsEnabled) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            runCatching { context.startActivity(intent) }
                        }
                    },
                    onOpenBatterySettings = {
                        PingServiceController.openBatteryOptimizationSettings(context)
                    },
                    onCheckOrOpenUpdate = {
                        viewModel.closeProfileDrawer()
                        viewModel.openUpdateDialogOrCheck()
                    },
                    onOpenDeveloperWhatsApp = {
                        val waIntent = Intent(Intent.ACTION_VIEW, Uri.parse(strings.devWhatsappUrl)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { context.startActivity(waIntent) }
                            .onFailure { viewModel.showToast("Could not open WhatsApp link.") }
                    },
                    onDeveloperWhatsAppCopied = {
                        viewModel.showToast(strings.devWhatsappCopiedToast)
                    },
                    onSelectLanguage = viewModel::setLanguage,
                    onToggleDiscoverable = viewModel::toggleDiscoverable,
                    onToggleShowOnline = viewModel::toggleShowOnline,
                    onSignOutAndSwitch = viewModel::signOutAndSwitchAccount
                )
            }

            if (appUpdateState.showUpdateDialog) {
                AppUpdateDialog(
                    strings = strings,
                    updateState = appUpdateState.checkState,
                    onStartDownload = viewModel::startInAppApkDownload,
                    onInstallNow = viewModel::installReadyApkOrRequestPermission,
                    onRetryCheck = { viewModel.checkForAppUpdate(userInitiated = true, openDialogIfAvailable = true) },
                    onDismiss = viewModel::dismissUpdateDialog
                )
            }
        }
    }
}
