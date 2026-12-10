package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppStrings
import com.example.model.ChatMessage
import com.example.model.CoListeningPlayerUiState
import com.example.model.DirectoryUser
import com.example.model.MediaUploadProgress
import com.example.model.ReplyDraft
import com.example.model.SmartReplyUiState
import com.example.model.StoryRoom
import com.example.model.UserAccount
import com.example.model.VideoSyncState
import com.example.ui.components.AccentGradientButton
import com.example.ui.components.CoListeningPlayerBar
import com.example.ui.components.CoListeningSetupDialog
import com.example.ui.components.EditingMessageBanner
import com.example.ui.components.MagicFloatingParticlesOverlay
import com.example.ui.components.MagicSparkMessageCard
import com.example.ui.components.MagicSparksTray
import com.example.ui.components.MediaUploadProgressBanner
import com.example.ui.components.MessageReactionBar
import com.example.ui.components.MessageReactionsRow
import com.example.ui.components.NightPondStoryCanvas
import com.example.ui.components.QuotedReplyPreview
import com.example.ui.components.ReplyDraftBanner
import com.example.ui.components.UserAvatar
import com.example.ui.components.YouTubeSetupDialog
import com.example.ui.components.YouTubeWatchTogetherBar
import com.example.ui.theme.DarkInkOnAccent
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalPingPalette
import com.example.ui.theme.OnlineGreen

@Composable
fun StoryRoomScreen(
    strings: AppStrings,
    ownAccount: UserAccount,
    room: StoryRoom,
    messages: List<ChatMessage>,
    connectedUsers: List<DirectoryUser>,
    mediaUploadProgress: MediaUploadProgress?,
    coListeningState: CoListeningPlayerUiState,
    videoSyncState: VideoSyncState?,
    videoResyncTrigger: Int,
    calibratedNowMsProvider: () -> Long,
    replyDraft: ReplyDraft?,
    editingMessage: ChatMessage?,
    smartReplyState: SmartReplyUiState,
    magicBurstTrigger: Int,
    magicBurstEmoji: String,
    onBack: () -> Unit,
    onCopyRoomCode: () -> Unit,
    onInvitePeer: (DirectoryUser) -> Unit,
    onInviteHandle: (String) -> Unit,
    onLeaveOrDeleteRoom: () -> Unit,
    onSendMessage: (String) -> Unit,
    onSendQuickChip: (String, Boolean) -> Unit,
    onSendMagicSpark: (String, String) -> Unit,
    onSetReplyDraft: (ChatMessage) -> Unit,
    onClearReplyDraft: () -> Unit,
    onStartEditMessage: (ChatMessage) -> Unit,
    onCancelEditMessage: () -> Unit,
    onSubmitEditMessage: (String) -> Unit,
    onDeleteMessage: (ChatMessage) -> Unit,
    onRequestSmartReplies: () -> Unit,
    onToggleReaction: (ChatMessage, String) -> Unit,
    onShareAudioFromDevice: (Uri) -> Unit,
    onShareAudioFromUrl: (String, String) -> Boolean,
    onToggleCoListeningPlayPause: () -> Unit,
    onSeekCoListening: (Double) -> Unit,
    onResyncCoListening: () -> Unit,
    onClearCoListeningTrack: () -> Unit,
    onShareYoutubeVideo: (String, String) -> Boolean,
    onUpdateYoutubePlayback: (Boolean, Double, Double) -> Unit,
    onResyncYoutube: () -> Unit,
    onClearYoutubeVideo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPingPalette.current
    val clipboard = LocalClipboardManager.current
    val haptics = LocalHapticFeedback.current

    var messageDraft by remember { mutableStateOf("") }
    var menuExpanded by remember { mutableStateOf(false) }
    var showInviteDialog by remember { mutableStateOf(false) }
    var showCoListenDialog by remember { mutableStateOf(false) }
    var showYoutubeDialog by remember { mutableStateOf(false) }
    var showMagicSparksTray by remember { mutableStateOf(false) }
    var showNightScene by remember { mutableStateOf(false) }
    var selectedMessageIdForActions by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()
    val isHost = room.hostUid == ownAccount.uid
    val membersByUid = remember(room.members) { room.members.associateBy { it.uid } }

    val hasAnyStoryMedia = (coListeningState.syncState?.hasActiveTrack == true) ||
        (videoSyncState?.hasActiveVideo == true)
    val isAnyStoryPlaying = (coListeningState.syncState?.isPlaying == true) ||
        (videoSyncState?.isPlaying == true)
    val isImmersiveMediaView = hasAnyStoryMedia && showNightScene

    LaunchedEffect(
        isAnyStoryPlaying,
        coListeningState.syncState?.trackId,
        videoSyncState?.videoId
    ) {
        if (isAnyStoryPlaying && hasAnyStoryMedia) {
            showNightScene = true
        }
    }

    LaunchedEffect(hasAnyStoryMedia) {
        if (!hasAnyStoryMedia) {
            showNightScene = false
        }
    }

    BackHandler(enabled = isImmersiveMediaView) {
        showNightScene = false
    }

    LaunchedEffect(editingMessage?.id) {
        if (editingMessage != null) {
            messageDraft = editingMessage.text
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onShareAudioFromDevice(uri)
        }
    }

    fun submitDraft() {
        val text = messageDraft.trim()
        if (text.isNotEmpty()) {
            messageDraft = ""
            showMagicSparksTray = false
            if (editingMessage != null) {
                onSubmitEditMessage(text)
            } else {
                onSendMessage(text)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
    ) {
        // Full-screen animated wallpaper behind player in immersive media mode
        if (isImmersiveMediaView) {
            NightPondStoryCanvas(
                strings = strings,
                isPlaying = isAnyStoryPlaying,
                showBackButton = false,
                onBackToChat = { showNightScene = false },
                modifier = Modifier.fillMaxSize()
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {
            if (!isImmersiveMediaView) {
                // Frosted Top Bar (hidden during immersive music/video playback)
                Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                palette.shellGradTop.copy(alpha = 0.90f),
                                palette.bgDeep.copy(alpha = 0.68f)
                            )
                        )
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = onBack,
                        shape = RoundedCornerShape(12.dp),
                        color = palette.cardGradTop,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier
                            .testTag("story_room_back_button")
                            .size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = strings.backToChatBtn,
                                tint = palette.inkPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.accentSoft)
                            .border(1.dp, palette.borderStrong, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = room.title,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                onClick = {
                                    clipboard.setText(AnnotatedString(room.roomCode))
                                    onCopyRoomCode()
                                },
                                shape = CircleShape,
                                color = palette.accentSoft,
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                modifier = Modifier.testTag("story_room_copy_code_chip")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "#${room.roomCode}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = palette.accent
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = strings.copyAction,
                                        tint = palette.accent,
                                        modifier = Modifier.size(10.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${room.members.size}/${StoryRoom.MAX_LISTENERS}",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.inkMuted
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    val hasActiveCoListen = coListeningState.syncState?.hasActiveTrack == true
                    Surface(
                        onClick = { showCoListenDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        color = if (hasActiveCoListen) palette.accentSoft else palette.cardGradTop,
                        border = BorderStroke(
                            1.dp,
                            if (hasActiveCoListen) palette.borderStrong else palette.borderSubtle
                        ),
                        modifier = Modifier
                            .testTag("room_co_listen_button")
                            .size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Headphones,
                                contentDescription = strings.coListenTooltip,
                                tint = if (hasActiveCoListen) palette.accent else palette.inkPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    val hasActiveYoutube = videoSyncState?.hasActiveVideo == true
                    Surface(
                        onClick = { showYoutubeDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        color = if (hasActiveYoutube) Color(0xFFEF4444).copy(alpha = 0.22f) else palette.cardGradTop,
                        border = BorderStroke(
                            1.dp,
                            if (hasActiveYoutube) Color(0xFFF87171).copy(alpha = 0.72f) else palette.borderSubtle
                        ),
                        modifier = Modifier
                            .testTag("room_youtube_button")
                            .size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.SmartDisplay,
                                contentDescription = strings.watchTogetherTooltip,
                                tint = if (hasActiveYoutube) Color(0xFFF87171) else palette.inkPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Surface(
                        onClick = { showInviteDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        color = palette.cardGradTop,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier
                            .testTag("room_invite_button")
                            .size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.PersonAdd,
                                contentDescription = strings.inviteFriendBtn,
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Box {
                        Surface(
                            onClick = { menuExpanded = true },
                            shape = RoundedCornerShape(12.dp),
                            color = palette.cardGradTop,
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier
                                .testTag("room_more_button")
                                .size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "More room options",
                                    tint = palette.inkPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            modifier = Modifier.background(palette.bgElevated)
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (isHost) strings.deleteRoomAction else strings.leaveRoomAction,
                                        color = ErrorRose,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (isHost) Icons.Rounded.DeleteOutline else Icons.AutoMirrored.Rounded.ExitToApp,
                                        contentDescription = null,
                                        tint = ErrorRose
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onLeaveOrDeleteRoom()
                                }
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.35f))

            // Horizontal Participant Strip (up to 8 listeners with real-time online dots)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.bgDeep.copy(alpha = 0.48f))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                room.members.forEach { member ->
                    Surface(
                        shape = CircleShape,
                        color = palette.cardGradTop,
                        border = BorderStroke(
                            1.dp,
                            if (member.online) palette.borderStrong else palette.borderSubtle
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 5.dp, end = 9.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            UserAvatar(
                                handleOrName = member.handle,
                                avatarPath = member.avatarPath,
                                size = 22.dp,
                                showStatusDot = true,
                                isOnline = member.online
                            )
                            Text(
                                text = "@${member.handle}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (member.online) palette.inkPrimary else palette.inkMuted,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            }

            // Synced Group Audio Player
            AnimatedVisibility(visible = coListeningState.syncState?.hasActiveTrack == true) {
                CoListeningPlayerBar(
                    strings = strings,
                    state = coListeningState,
                    onTogglePlayPause = onToggleCoListeningPlayPause,
                    onSeekFinished = onSeekCoListening,
                    onResync = onResyncCoListening,
                    onChangeTrack = { showCoListenDialog = true },
                    onClearTrack = onClearCoListeningTrack,
                    minimalOverlayMode = isImmersiveMediaView
                )
            }

            // Synced Group YouTube Watch Together Player
            AnimatedVisibility(visible = videoSyncState?.hasActiveVideo == true) {
                videoSyncState?.let { activeVideo ->
                    key(activeVideo.videoId) {
                        YouTubeWatchTogetherBar(
                            strings = strings,
                            sync = activeVideo,
                            resyncTrigger = videoResyncTrigger,
                            calibratedNowMsProvider = calibratedNowMsProvider,
                            onUpdatePlayback = onUpdateYoutubePlayback,
                            onResync = onResyncYoutube,
                            onChangeVideo = { showYoutubeDialog = true },
                            onClearVideo = onClearYoutubeVideo,
                            minimalOverlayMode = isImmersiveMediaView
                        )
                    }
                }
            }

            // Open animated Night Pond wallpaper space below player (only single Back button)
            if (isImmersiveMediaView) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    Surface(
                        onClick = { showNightScene = false },
                        shape = CircleShape,
                        color = palette.bgElevated.copy(alpha = 0.82f),
                        border = BorderStroke(1.dp, palette.borderStrong),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(14.dp)
                            .testTag("story_scene_back_button")
                            .size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = strings.backToChatBtn,
                                tint = palette.accent,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
            } else {
                if (hasAnyStoryMedia) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Surface(
                            onClick = { showNightScene = true },
                            shape = CircleShape,
                            color = palette.accentSoft,
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier.testTag("room_show_night_scene_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NightsStay,
                                    contentDescription = strings.showSceneBtn,
                                    tint = palette.accent,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = strings.showSceneBtn,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.accent
                                )
                            }
                        }
                    }
                }

                // Group Story Room Live Chat Feed
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (messages.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = strings.storyRoomEmptyChatHint,
                                    fontSize = 12.5.sp,
                                    color = palette.inkMuted,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        items(messages, key = { it.id }) { msg ->
                            val isActionsVisible = selectedMessageIdForActions == msg.id
                            val senderProfile = membersByUid[msg.senderUid]
                            StoryRoomMessageItem(
                                strings = strings,
                                ownUid = ownAccount.uid,
                                isRoomHost = isHost,
                                message = msg,
                                ownHandle = ownAccount.handle ?: "You",
                                ownAvatarPath = ownAccount.avatarPath,
                                senderAvatarPath = senderProfile?.avatarPath,
                                showActionsBar = isActionsVisible,
                                onToggleActions = {
                                    selectedMessageIdForActions = if (isActionsVisible) null else msg.id
                                },
                                onSelectReaction = { emoji ->
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    selectedMessageIdForActions = null
                                    onToggleReaction(msg, emoji)
                                },
                                onReply = {
                                    selectedMessageIdForActions = null
                                    onSetReplyDraft(msg)
                                },
                                onEdit = {
                                    selectedMessageIdForActions = null
                                    onStartEditMessage(msg)
                                },
                                onDelete = {
                                    selectedMessageIdForActions = null
                                    onDeleteMessage(msg)
                                }
                            )
                        }
                    }
                }

                // Bottom Frosted Dock
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    palette.bgDeep.copy(alpha = 0.72f),
                                    palette.shellGradBottom.copy(alpha = 0.94f)
                                )
                            )
                        )
                        .border(BorderStroke(1.dp, palette.borderSubtle.copy(alpha = 0.45f)))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnimatedVisibility(visible = mediaUploadProgress != null) {
                        mediaUploadProgress?.let { progress ->
                            MediaUploadProgressBanner(
                                strings = strings,
                                uploadProgress = progress
                            )
                        }
                    }

                    EditingMessageBanner(
                        strings = strings,
                        editingMessage = editingMessage,
                        onCancel = {
                            messageDraft = ""
                            onCancelEditMessage()
                        }
                    )

                    ReplyDraftBanner(
                        strings = strings,
                        replyDraft = replyDraft,
                        onClear = onClearReplyDraft
                    )

                    MagicSparksTray(
                        visible = showMagicSparksTray,
                        strings = strings,
                        smartReplyState = smartReplyState,
                        onRequestSmartReplies = onRequestSmartReplies,
                        onSelectSuggestionText = { suggestion ->
                            messageDraft = if (messageDraft.isBlank()) suggestion else "${messageDraft.trimEnd()} $suggestion"
                        },
                        onSelectSpark = { emoji, text ->
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            showMagicSparksTray = false
                            onSendMagicSpark(emoji, text)
                        }
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        strings.quickChips.forEachIndexed { index, (chipText, isPing) ->
                            Surface(
                                onClick = {
                                    if (isPing) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSendQuickChip(chipText, isPing)
                                },
                                shape = CircleShape,
                                color = palette.cardGradTop,
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                modifier = Modifier.testTag("room_quick_chip_$index")
                            ) {
                                Text(
                                    text = chipText,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.inkPrimary,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            onClick = {
                                val nextOpen = !showMagicSparksTray
                                showMagicSparksTray = nextOpen
                                if (nextOpen && smartReplyState is SmartReplyUiState.Idle) {
                                    onRequestSmartReplies()
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (showMagicSparksTray) palette.accentSoft else palette.cardGradTop,
                            border = BorderStroke(
                                1.dp,
                                if (showMagicSparksTray) palette.accent else palette.borderSubtle
                            ),
                            modifier = Modifier
                                .testTag("magic_sparks_button")
                                .size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = strings.magicSparksTooltip,
                                    tint = palette.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        OutlinedTextField(
                            value = messageDraft,
                            onValueChange = { messageDraft = it },
                            placeholder = {
                                Text(
                                    text = strings.msgPlaceholder,
                                    fontSize = 12.5.sp,
                                    color = palette.inkMuted.copy(alpha = 0.65f)
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { submitDraft() }),
                            textStyle = TextStyle(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.inkPrimary
                            ),
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.accent,
                                unfocusedBorderColor = palette.borderSubtle,
                                focusedContainerColor = palette.bgDeep.copy(alpha = 0.68f),
                                unfocusedContainerColor = palette.bgDeep.copy(alpha = 0.56f)
                            ),
                            modifier = Modifier
                                .testTag("room_message_input")
                                .weight(1f)
                        )

                        AccentGradientButton(
                            text = strings.btnSendLabel,
                            onClick = { submitDraft() },
                            cornerRadius = 16.dp,
                            leadingContent = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = strings.btnSendLabel,
                                    tint = DarkInkOnAccent,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            modifier = Modifier.testTag("room_send_message_button")
                        )
                    }
                }
            }
        }

        MagicFloatingParticlesOverlay(
            trigger = magicBurstTrigger,
            emoji = magicBurstEmoji,
            modifier = Modifier.fillMaxSize()
        )
    }

    if (showInviteDialog) {
        InviteFriendToRoomDialog(
            strings = strings,
            room = room,
            connectedUsers = connectedUsers,
            onDismiss = { showInviteDialog = false },
            onInvitePeer = { peer ->
                onInvitePeer(peer)
            },
            onInviteHandle = { handle ->
                onInviteHandle(handle)
            }
        )
    }

    if (showCoListenDialog) {
        CoListeningSetupDialog(
            strings = strings,
            onDismiss = { showCoListenDialog = false },
            onPickDeviceAudio = {
                audioPickerLauncher.launch(arrayOf("audio/*", "application/ogg"))
            },
            onShareStreamUrl = onShareAudioFromUrl
        )
    }

    if (showYoutubeDialog) {
        YouTubeSetupDialog(
            strings = strings,
            onDismiss = { showYoutubeDialog = false },
            onShareYoutubeUrl = onShareYoutubeVideo
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StoryRoomMessageItem(
    strings: AppStrings,
    ownUid: String,
    isRoomHost: Boolean,
    message: ChatMessage,
    ownHandle: String,
    ownAvatarPath: String?,
    senderAvatarPath: String?,
    showActionsBar: Boolean,
    onToggleActions: () -> Unit,
    onSelectReaction: (String) -> Unit,
    onReply: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalPingPalette.current
    val isMe = message.isMine
    val canEditMsg = isMe && (message.type == "text" || message.type == "magic")
    val canDeleteMsg = isMe || isRoomHost

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMe) Alignment.End else Alignment.Start
    ) {
        if (!isMe && message.type != "ping") {
            Text(
                text = "@${message.senderHandle}",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                color = palette.accent,
                modifier = Modifier.padding(start = 34.dp, bottom = 3.dp)
            )
        }

        when (message.type) {
            "ping" -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.accentSoft,
                    border = BorderStroke(1.dp, palette.borderStrong),
                    shadowElevation = 4.dp,
                    modifier = Modifier.combinedClickable(
                        onClick = onToggleActions,
                        onLongClick = onToggleActions
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sensors,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "@${message.senderHandle}: ${message.text}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.accent,
                            modifier = Modifier.widthIn(max = 220.dp)
                        )
                        Text(
                            text = message.timeLabel,
                            fontSize = 10.sp,
                            color = palette.accent.copy(alpha = 0.78f)
                        )
                    }
                }
            }

            "magic" -> {
                MagicSparkMessageCard(
                    message = message,
                    ownHandle = ownHandle,
                    ownAvatarPath = ownAvatarPath,
                    peerHandle = message.senderHandle,
                    peerAvatarPath = senderAvatarPath,
                    onTapOrLongPress = onToggleActions
                )
                Text(
                    text = if (message.edited) "${message.timeLabel} • ${strings.editedLabel}" else message.timeLabel,
                    fontSize = 10.sp,
                    color = palette.inkMuted.copy(alpha = 0.75f),
                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 3.dp)
                )
            }

            else -> {
                Row(
                    modifier = Modifier.widthIn(max = 310.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!isMe) {
                        UserAvatar(
                            handleOrName = message.senderHandle,
                            avatarPath = senderAvatarPath,
                            size = 24.dp,
                            useAccentFill = false
                        )
                    }

                    val bubbleShape = RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (isMe) 18.dp else 4.dp,
                        bottomEnd = if (isMe) 4.dp else 18.dp
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(bubbleShape)
                            .then(
                                if (isMe) {
                                    Modifier.background(
                                        Brush.linearGradient(listOf(palette.accent, palette.accentSecondary))
                                    )
                                } else {
                                    Modifier
                                        .background(
                                            Brush.linearGradient(listOf(palette.cardGradTop, palette.cardGradBottom))
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = palette.borderSubtle,
                                            shape = bubbleShape
                                        )
                                }
                            )
                            .combinedClickable(
                                onClick = onToggleActions,
                                onLongClick = onToggleActions
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!message.replyToText.isNullOrBlank()) {
                            QuotedReplyPreview(
                                senderHandle = message.replyToHandle ?: message.senderHandle,
                                previewText = message.replyToText,
                                isOnAccentBubble = isMe
                            )
                        }

                        Text(
                            text = message.text,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            fontWeight = if (isMe) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isMe) DarkInkOnAccent else palette.inkPrimary
                        )
                    }

                    if (isMe) {
                        UserAvatar(
                            handleOrName = ownHandle,
                            avatarPath = ownAvatarPath,
                            size = 24.dp,
                            useAccentFill = false
                        )
                    }
                }

                Text(
                    text = if (message.edited) "${message.timeLabel} • ${strings.editedLabel}" else message.timeLabel,
                    fontSize = 10.sp,
                    color = palette.inkMuted.copy(alpha = 0.72f),
                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 3.dp)
                )
            }
        }

        MessageReactionsRow(
            reactions = message.reactions,
            ownUid = ownUid,
            onToggleOwnReaction = onSelectReaction,
            modifier = Modifier.padding(horizontal = 32.dp)
        )

        MessageReactionBar(
            visible = showActionsBar,
            strings = strings,
            ownReaction = message.reactions[ownUid],
            canEdit = canEditMsg,
            canDelete = canDeleteMsg,
            onSelectEmoji = onSelectReaction,
            onReply = onReply,
            onEdit = onEdit,
            onDelete = onDelete,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
    }
}

@Composable
private fun InviteFriendToRoomDialog(
    strings: AppStrings,
    room: StoryRoom,
    connectedUsers: List<DirectoryUser>,
    onDismiss: () -> Unit,
    onInvitePeer: (DirectoryUser) -> Unit,
    onInviteHandle: (String) -> Unit
) {
    val palette = LocalPingPalette.current
    var handleInput by remember { mutableStateOf("") }
    val invitableFriends = remember(connectedUsers, room.memberUids) {
        connectedUsers.filter { it.uid !in room.memberUids }
    }
    val roomIsFull = room.memberUids.size >= StoryRoom.MAX_LISTENERS

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.bgElevated,
        title = {
            Text(
                text = strings.inviteFriendTitle,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = palette.inkPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${strings.roomCodeLabel}: #${room.roomCode} (${room.members.size}/${StoryRoom.MAX_LISTENERS})",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.accent
                )

                if (roomIsFull) {
                    Text(
                        text = strings.storyRoomFullError,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ErrorRose
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = handleInput,
                            onValueChange = { handleInput = it },
                            placeholder = {
                                Text(
                                    text = strings.inviteByHandlePlaceholder,
                                    fontSize = 12.sp,
                                    color = palette.inkMuted
                                )
                            },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 13.sp, color = palette.inkPrimary),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.accent,
                                unfocusedBorderColor = palette.borderSubtle,
                                focusedContainerColor = palette.bgDeep,
                                unfocusedContainerColor = palette.bgDeep
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("invite_handle_input")
                        )
                        Surface(
                            onClick = {
                                val clean = handleInput.trim()
                                if (clean.length >= 3) {
                                    onInviteHandle(clean)
                                    handleInput = ""
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = palette.accent,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("invite_handle_send_btn")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            ) {
                                Text(
                                    text = strings.inviteSendBtn,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = DarkInkOnAccent
                                )
                            }
                        }
                    }

                    if (invitableFriends.isNotEmpty()) {
                        Text(
                            text = strings.inviteFromContactsLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.inkMuted
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            invitableFriends.take(6).forEach { friend ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = palette.cardGradTop,
                                    border = BorderStroke(1.dp, palette.borderSubtle),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onInvitePeer(friend) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            UserAvatar(
                                                handleOrName = friend.handle,
                                                avatarPath = friend.avatarPath,
                                                size = 30.dp,
                                                showStatusDot = true,
                                                isOnline = friend.online
                                            )
                                            Column {
                                                Text(
                                                    text = "@${friend.handle}",
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = palette.inkPrimary
                                                )
                                                Text(
                                                    text = if (friend.online) strings.onlineLabel else strings.awayLabel,
                                                    fontSize = 10.sp,
                                                    color = if (friend.online) OnlineGreen else palette.inkMuted
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "+ ${strings.inviteSendBtn}",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = palette.accent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = strings.hideSceneBtn,
                    fontWeight = FontWeight.Bold,
                    color = palette.accent
                )
            }
        }
    )
}
