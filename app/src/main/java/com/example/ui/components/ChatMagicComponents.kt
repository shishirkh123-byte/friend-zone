package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppStrings
import com.example.model.ChatMessage
import com.example.model.ReplyDraft
import com.example.model.SmartReplyUiState
import com.example.ui.theme.DarkInkOnAccent
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalPingPalette

val CHAT_REACTION_EMOJIS = listOf("💙", "❤️", "😂", "🔥", "🎧", "✨")

@Composable
fun QuotedReplyPreview(
    senderHandle: String,
    previewText: String,
    isOnAccentBubble: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalPingPalette.current
    val containerColor = if (isOnAccentBubble) {
        Color.Black.copy(alpha = 0.20f)
    } else {
        palette.accent.copy(alpha = 0.14f)
    }
    val barColor = if (isOnAccentBubble) Color.White else palette.accent
    val handleColor = if (isOnAccentBubble) Color.White else palette.accent
    val textColor = if (isOnAccentBubble) Color.White.copy(alpha = 0.90f) else palette.inkPrimary.copy(alpha = 0.88f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(containerColor)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .heightIn(min = 24.dp)
                .clip(CircleShape)
                .background(barColor)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "@$senderHandle",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                color = handleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = previewText,
                fontSize = 11.sp,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ReplyDraftBanner(
    strings: AppStrings,
    replyDraft: ReplyDraft?,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPingPalette.current
    AnimatedVisibility(
        visible = replyDraft != null,
        enter = fadeIn(tween(180)) + expandVertically(tween(180)),
        exit = fadeOut(tween(160)) + shrinkVertically(tween(160)),
        modifier = modifier
    ) {
        replyDraft?.let { draft ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.accentSoft,
                border = BorderStroke(1.dp, palette.borderStrong),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reply_draft_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Reply,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${strings.replyingToPrefix}${draft.senderHandle}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = draft.previewText,
                            fontSize = 11.5.sp,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onClear,
                        modifier = Modifier
                            .testTag("clear_reply_button")
                            .size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cancel reply",
                            tint = palette.inkPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EditingMessageBanner(
    strings: AppStrings,
    editingMessage: ChatMessage?,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPingPalette.current
    AnimatedVisibility(
        visible = editingMessage != null,
        enter = fadeIn(tween(180)) + expandVertically(tween(180)),
        exit = fadeOut(tween(160)) + shrinkVertically(tween(160)),
        modifier = modifier
    ) {
        editingMessage?.let { msg ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.accentSoft,
                border = BorderStroke(1.dp, palette.borderStrong),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editing_message_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.editingMsgTitle,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = msg.text,
                            fontSize = 11.5.sp,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .testTag("cancel_edit_button")
                            .size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cancel edit",
                            tint = palette.inkPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MagicSparksTray(
    visible: Boolean,
    strings: AppStrings,
    smartReplyState: SmartReplyUiState,
    onRequestSmartReplies: () -> Unit,
    onSelectSuggestionText: (String) -> Unit,
    onSelectSpark: (emoji: String, text: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPingPalette.current
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(200)) + expandVertically(tween(200)),
        exit = fadeOut(tween(160)) + shrinkVertically(tween(160)),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.bgElevated.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, palette.borderStrong),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Real-time Gemini Smart Words & Context Replies Section
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = strings.aiSuggestionsTitle,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.7.sp,
                            color = palette.accent
                        )
                    }

                    Surface(
                        onClick = onRequestSmartReplies,
                        shape = CircleShape,
                        color = palette.accentSoft,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier
                            .testTag("ai_refresh_button")
                            .heightIn(min = 32.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = strings.aiRefreshBtn,
                                tint = palette.accent,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = strings.aiRefreshBtn,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.accent
                            )
                        }
                    }
                }

                when (smartReplyState) {
                    SmartReplyUiState.Idle -> {
                        Surface(
                            onClick = onRequestSmartReplies,
                            shape = RoundedCornerShape(12.dp),
                            color = palette.accent,
                            modifier = Modifier
                                .testTag("ai_generate_button")
                                .fillMaxWidth()
                                .heightIn(min = 42.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = DarkInkOnAccent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = strings.aiGenerateBtn,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = DarkInkOnAccent
                                )
                            }
                        }
                    }

                    SmartReplyUiState.Loading -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = palette.accent
                            )
                            Text(
                                text = strings.aiGeneratingLabel,
                                fontSize = 11.5.sp,
                                color = palette.inkMuted
                            )
                        }
                    }

                    is SmartReplyUiState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ErrorRose.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, ErrorRose.copy(alpha = 0.40f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = smartReplyState.message,
                                    fontSize = 11.sp,
                                    color = ErrorRose,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    onClick = onRequestSmartReplies,
                                    shape = RoundedCornerShape(8.dp),
                                    color = ErrorRose.copy(alpha = 0.22f)
                                ) {
                                    Text(
                                        text = strings.aiRetryBtn,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }

                    is SmartReplyUiState.Success -> {
                        val s = smartReplyState.suggestions
                        if (s.topicHint.isNotBlank()) {
                            Text(
                                text = s.topicHint,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (s.words.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                s.words.forEachIndexed { idx, word ->
                                    Surface(
                                        onClick = { onSelectSuggestionText(word) },
                                        shape = CircleShape,
                                        color = palette.accentSoft,
                                        border = BorderStroke(1.dp, palette.borderStrong),
                                        modifier = Modifier.testTag("ai_word_chip_$idx")
                                    ) {
                                        Text(
                                            text = word,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = palette.accent,
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                        if (s.replies.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                s.replies.forEachIndexed { idx, reply ->
                                    Surface(
                                        onClick = { onSelectSuggestionText(reply) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = palette.bgDeep.copy(alpha = 0.72f),
                                        border = BorderStroke(1.dp, palette.borderSubtle),
                                        modifier = Modifier.testTag("ai_reply_chip_$idx")
                                    ) {
                                        Text(
                                            text = reply,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.inkPrimary,
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.45f))

                Text(
                    text = strings.magicSparksTitle,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp,
                    color = palette.inkMuted
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    strings.magicSparks.forEachIndexed { idx, (emoji, fullText) ->
                        Surface(
                            onClick = { onSelectSpark(emoji, fullText) },
                            shape = RoundedCornerShape(14.dp),
                            color = palette.accentSoft,
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier
                                .testTag("magic_spark_item_$idx")
                                .heightIn(min = 44.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(text = emoji, fontSize = 15.sp)
                                Text(
                                    text = fullText.removePrefix(emoji).trim(),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.inkPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MagicSparkMessageCard(
    message: ChatMessage,
    ownHandle: String,
    ownAvatarPath: String?,
    peerHandle: String,
    peerAvatarPath: String?,
    onTapOrLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPingPalette.current
    val isMe = message.isMine

    val pulse = rememberInfiniteTransition(label = "magic_card_pulse")
    val glowScale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.035f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "magic_scale"
    )

    Row(
        modifier = modifier.widthIn(max = 315.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!isMe) {
            UserAvatar(
                handleOrName = peerHandle,
                avatarPath = peerAvatarPath,
                size = 24.dp,
                useAccentFill = false
            )
        }

        Box(
            modifier = Modifier
                .weight(1f, fill = false)
                .graphicsLayer {
                    scaleX = glowScale
                    scaleY = glowScale
                }
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            palette.accent.copy(alpha = 0.34f),
                            palette.accentSecondary.copy(alpha = 0.28f),
                            palette.bgElevated.copy(alpha = 0.92f)
                        )
                    )
                )
                .border(
                    width = 1.3.dp,
                    brush = Brush.linearGradient(listOf(palette.accent, palette.accentSecondary)),
                    shape = RoundedCornerShape(20.dp)
                )
                .clickable(onClick = onTapOrLongPress)
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!message.replyToText.isNullOrBlank()) {
                    QuotedReplyPreview(
                        senderHandle = message.replyToHandle ?: peerHandle,
                        previewText = message.replyToText,
                        isOnAccentBubble = false
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(palette.accentSoft)
                            .border(1.dp, palette.borderStrong, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Text(
                        text = message.text,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.inkPrimary,
                        modifier = Modifier.widthIn(max = 210.dp)
                    )
                }
            }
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
}

@Composable
fun MessageReactionBar(
    visible: Boolean,
    strings: AppStrings,
    ownReaction: String?,
    canEdit: Boolean = false,
    canDelete: Boolean = false,
    onSelectEmoji: (String) -> Unit,
    onReply: () -> Unit,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalPingPalette.current
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(160)) + expandVertically(tween(160)),
        exit = fadeOut(tween(140)) + shrinkVertically(tween(140)),
        modifier = modifier
    ) {
        Surface(
            shape = CircleShape,
            color = palette.bgElevated.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, palette.borderStrong),
            shadowElevation = 8.dp,
            modifier = Modifier.padding(top = 4.dp)
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CHAT_REACTION_EMOJIS.forEach { emoji ->
                    val selected = ownReaction == emoji
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (selected) palette.accentSoft else Color.Transparent)
                            .clickable { onSelectEmoji(emoji) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = emoji, fontSize = 16.sp)
                    }
                }

                Spacer(modifier = Modifier.width(2.dp))

                Surface(
                    onClick = onReply,
                    shape = CircleShape,
                    color = palette.accentSoft,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier.heightIn(min = 32.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Reply,
                            contentDescription = strings.replyAction,
                            tint = palette.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = strings.replyAction,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.accent
                        )
                    }
                }

                if (canEdit && onEdit != null) {
                    Surface(
                        onClick = onEdit,
                        shape = CircleShape,
                        color = palette.accentSoft,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier
                            .testTag("message_edit_action")
                            .heightIn(min = 32.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = strings.editAction,
                                tint = palette.accent,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = strings.editAction,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.accent
                            )
                        }
                    }
                }

                if (canDelete && onDelete != null) {
                    Surface(
                        onClick = onDelete,
                        shape = CircleShape,
                        color = ErrorRose.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, ErrorRose.copy(alpha = 0.42f)),
                        modifier = Modifier
                            .testTag("message_delete_action")
                            .heightIn(min = 32.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = strings.deleteAction,
                                tint = ErrorRose,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = strings.deleteAction,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = ErrorRose
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MessageReactionsRow(
    reactions: Map<String, String>,
    ownUid: String,
    onToggleOwnReaction: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (reactions.isEmpty()) return
    val palette = LocalPingPalette.current
    val grouped = reactions.entries.groupBy { it.value }

    Row(
        modifier = modifier.padding(top = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        grouped.forEach { (emoji, entries) ->
            val isMine = reactions[ownUid] == emoji
            Surface(
                onClick = { onToggleOwnReaction(emoji) },
                shape = CircleShape,
                color = if (isMine) palette.accentSoft else palette.bgElevated.copy(alpha = 0.90f),
                border = BorderStroke(
                    1.dp,
                    if (isMine) palette.borderStrong else palette.borderSubtle
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(text = emoji, fontSize = 12.sp)
                    if (entries.size > 1) {
                        Text(
                            text = "${entries.size}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.accent
                        )
                    }
                }
            }
        }
    }
}
