package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.MediaTransferStore
import com.example.model.AppStrings
import com.example.model.ChatMessage
import com.example.ui.theme.DarkInkOnAccent
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalPingPalette
import java.io.File

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhotoMessageBubble(
    strings: AppStrings,
    message: ChatMessage,
    ownHandle: String,
    ownAvatarPath: String?,
    peerHandle: String,
    peerAvatarPath: String?,
    cachedFilePath: String?,
    isDownloading: Boolean,
    onEnsureCached: () -> Unit,
    onDownloadOriginal: () -> Unit,
    onToggleActions: (() -> Unit)? = null,
    footerContent: (@Composable ColumnScope.() -> Unit)? = null
) {
    val palette = LocalPingPalette.current
    val isMe = message.isMine
    var showFullPreview by remember { mutableStateOf(false) }

    val cachedFile = remember(cachedFilePath) {
        cachedFilePath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
    }

    LaunchedEffect(message.id, cachedFile) {
        if (cachedFile == null && !isDownloading) {
            onEnsureCached()
        }
    }

    val bubbleShape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = if (isMe) 18.dp else 4.dp,
        bottomEnd = if (isMe) 4.dp else 18.dp
    )

    val sizeLabel = MediaTransferStore.formatByteSize(message.mediaByteSize)
    val resolutionLabel = if (message.mediaWidth > 0 && message.mediaHeight > 0) {
        "${message.mediaWidth} × ${message.mediaHeight}"
    } else {
        null
    }
    val metaSummary = listOfNotNull(sizeLabel, resolutionLabel).joinToString(" • ")

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMe) Alignment.End else Alignment.Start
    ) {
        Row(
            modifier = Modifier.widthIn(max = 310.dp),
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

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .widthIn(min = 215.dp, max = 264.dp)
                    .clip(bubbleShape)
                    .background(
                        Brush.linearGradient(
                            if (isMe) {
                                listOf(
                                    palette.cardGradTop.copy(alpha = 0.96f),
                                    palette.accent.copy(alpha = 0.22f)
                                )
                            } else {
                                listOf(palette.cardGradTop, palette.cardGradBottom)
                            }
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = if (isMe) palette.borderStrong else palette.borderSubtle,
                        shape = bubbleShape
                    )
                    .then(
                        if (onToggleActions != null) {
                            Modifier.combinedClickable(
                                onClick = onToggleActions,
                                onLongClick = onToggleActions
                            )
                        } else {
                            Modifier
                        }
                    )
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Original Quality Badge Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        shape = CircleShape,
                        color = palette.accentSoft,
                        border = BorderStroke(1.dp, palette.borderStrong)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = strings.originalQualityBadge,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = palette.accent
                            )
                        }
                    }

                    Text(
                        text = metaSummary,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Image Frame (Zero Compression)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 148.dp, max = 240.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable(enabled = cachedFile != null || !isDownloading) {
                            if (cachedFile != null) {
                                showFullPreview = true
                            } else {
                                onEnsureCached()
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (cachedFile != null) {
                        AsyncImage(
                            model = cachedFile,
                            contentDescription = message.mediaFileName ?: strings.originalQualityBadge,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 148.dp, max = 240.dp)
                        )
                    } else {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isDownloading) {
                                CircularProgressIndicator(
                                    color = palette.accent,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(26.dp)
                                )
                                Text(
                                    text = strings.downloadingOriginalLabel,
                                    fontSize = 11.sp,
                                    color = palette.inkMuted
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Photo,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = message.mediaFileName ?: "Photo",
                                    fontSize = 11.sp,
                                    color = palette.inkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Filename
                Text(
                    text = message.mediaFileName ?: message.text,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                // Download Original Button (minimum 48dp touch height for accessibility)
                Surface(
                    onClick = onDownloadOriginal,
                    enabled = !isDownloading,
                    shape = RoundedCornerShape(12.dp),
                    color = palette.accent,
                    modifier = Modifier
                        .testTag("download_original_${message.id}")
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (isDownloading) {
                            CircularProgressIndicator(
                                color = DarkInkOnAccent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.downloadingOriginalLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = DarkInkOnAccent
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = strings.downloadOriginalBtn,
                                tint = DarkInkOnAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.downloadOriginalBtn,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = DarkInkOnAccent
                            )
                        }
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

        Text(
            text = message.timeLabel,
            fontSize = 10.sp,
            color = palette.inkMuted.copy(alpha = 0.72f),
            modifier = Modifier.padding(horizontal = 32.dp, vertical = 3.dp)
        )

        if (footerContent != null) {
            footerContent()
        }
    }

    if (showFullPreview && cachedFile != null) {
        Dialog(
            onDismissRequest = { showFullPreview = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.95f))
                    .padding(16.dp)
            ) {
                AsyncImage(
                    model = cachedFile,
                    contentDescription = message.mediaFileName ?: strings.originalQualityBadge,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 56.dp)
                )

                // Top Header inside preview
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = message.mediaFileName ?: "Original Photo",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${strings.originalQualityBadge} • $metaSummary",
                            color = palette.accent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Surface(
                        onClick = { showFullPreview = false },
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close preview",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                // Bottom Download Original CTA inside preview
                AccentGradientButton(
                    text = strings.downloadOriginalBtn,
                    onClick = onDownloadOriginal,
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = DarkInkOnAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                )
            }
        }
    }
}
