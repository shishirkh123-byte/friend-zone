package com.example.ui.components

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.MediaTransferStore
import com.example.model.AppStrings
import com.example.model.CoListeningPlayerUiState
import com.example.model.MediaUploadProgress
import com.example.ui.theme.DarkInkOnAccent
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalPingPalette
import com.example.ui.theme.OnlineGreen

@Composable
fun MediaUploadProgressBanner(
    strings: AppStrings,
    uploadProgress: MediaUploadProgress,
    modifier: Modifier = Modifier
) {
    val palette = LocalPingPalette.current
    val pct = (uploadProgress.progress * 100f).toInt().coerceIn(0, 100)
    val label = if (uploadProgress.kind == "audio") {
        strings.uploadingAudioLabel
    } else {
        strings.uploadingPhotoLabel
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.cardGradTop,
        border = BorderStroke(1.dp, palette.borderStrong),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$label • ${uploadProgress.fileName}",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${MediaTransferStore.formatByteSize(uploadProgress.uploadedBytes)} / ${MediaTransferStore.formatByteSize(uploadProgress.totalBytes)} ($pct%)",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.accent
                )
            }
            LinearProgressIndicator(
                progress = { uploadProgress.progress.coerceIn(0f, 1f) },
                color = palette.accent,
                trackColor = Color.White.copy(alpha = 0.12f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape)
            )
        }
    }
}

@Composable
fun CoListeningPlayerBar(
    strings: AppStrings,
    state: CoListeningPlayerUiState,
    onTogglePlayPause: () -> Unit,
    onSeekFinished: (Double) -> Unit,
    onResync: () -> Unit,
    onChangeTrack: () -> Unit,
    onClearTrack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sync = state.syncState ?: return
    if (!sync.hasActiveTrack) return

    val palette = LocalPingPalette.current
    val totalDurationSec = state.resolvedDurationSec.coerceAtLeast(0.0)
    val effectivePosSec = state.localPositionSec.coerceIn(0.0, if (totalDurationSec > 0.0) totalDurationSec else Double.MAX_VALUE)

    var isScrubbing by remember(sync.trackId) { mutableStateOf(false) }
    var scrubPositionSec by remember(sync.trackId) { mutableFloatStateOf(effectivePosSec.toFloat()) }

    LaunchedEffect(effectivePosSec, isScrubbing) {
        if (!isScrubbing) {
            scrubPositionSec = effectivePosSec.toFloat()
        }
    }

    val statusText = when {
        state.isBuffering -> strings.bufferingLabel
        sync.isPlaying -> "${strings.syncedWithPrefix}${sync.controlledBy} • ${strings.playingLabel}"
        else -> "${strings.syncedWithPrefix}${sync.controlledBy} • ${strings.pausedLabel}"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.44f))
            .border(BorderStroke(1.dp, palette.borderSubtle))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header Row: Track title + Shared by + Sync badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.accentSoft)
                    .border(1.dp, palette.borderStrong, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Headphones,
                    contentDescription = strings.listenTogetherTitle,
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = sync.trackTitle.ifBlank { strings.listenTogetherTitle },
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

            // Re-Sync Pill
            Surface(
                onClick = onResync,
                shape = CircleShape,
                color = palette.cardGradTop,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier
                    .testTag("co_listen_resync")
                    .heightIn(min = 36.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = strings.resyncBtn,
                        tint = palette.accent,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = strings.resyncBtn,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary
                    )
                }
            }
        }

        // Download progress for shared device audio chunks
        val dlProgress = state.downloadProgress
        if (dlProgress != null) {
            LinearProgressIndicator(
                progress = { dlProgress.coerceIn(0f, 1f) },
                color = palette.accent,
                trackColor = Color.White.copy(alpha = 0.12f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
            )
        }

        // Friendly Non-Blocking Error Banner
        if (!state.errorMessage.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ErrorRose.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, ErrorRose.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = ErrorRose,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = state.errorMessage,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFFFE4E6),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Playback Controls + Scrubber Slider
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                onClick = onTogglePlayPause,
                shape = CircleShape,
                color = palette.accent,
                modifier = Modifier
                    .testTag("co_listen_play_pause")
                    .size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (state.isBuffering && !state.isLocalPrepared) {
                        CircularProgressIndicator(
                            color = DarkInkOnAccent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (sync.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (sync.isPlaying) strings.pausedLabel else strings.playingLabel,
                            tint = DarkInkOnAccent,
                            modifier = Modifier.size(24.dp)
                        )
                    }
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
                        onSeekFinished(target)
                    },
                    enabled = totalDurationSec > 0.0,
                    valueRange = 0f..maxSlider,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accent,
                        activeTrackColor = palette.accent,
                        inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                    ),
                    modifier = Modifier
                        .testTag("co_listen_slider")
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
                                .testTag("co_listen_change")
                                .clickable(onClick = onChangeTrack)
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                        Text(
                            text = strings.clearTrackBtn,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = ErrorRose,
                            modifier = Modifier
                                .testTag("co_listen_clear")
                                .clickable(onClick = onClearTrack)
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CoListeningSetupDialog(
    strings: AppStrings,
    onDismiss: () -> Unit,
    onPickDeviceAudio: () -> Unit,
    onShareStreamUrl: (url: String, title: String) -> Boolean
) {
    val palette = LocalPingPalette.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = file, 1 = url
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
                            imageVector = Icons.Rounded.Headphones,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = strings.listenSetupTitle,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.inkPrimary
                        )
                    }

                    Surface(
                        onClick = onDismiss,
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.08f),
                        modifier = Modifier.size(40.dp)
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
                    text = strings.listenSetupSub,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = palette.inkMuted
                )

                // Source Mode Toggle Tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black.copy(alpha = 0.42f))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        0 to strings.tabUploadAudio,
                        1 to strings.tabAudioUrl
                    ).forEach { (idx, label) ->
                        val active = selectedTab == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .then(
                                    if (active) {
                                        Modifier.background(
                                            Brush.linearGradient(listOf(palette.accent, palette.accentSecondary))
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { selectedTab = idx }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (active) DarkInkOnAccent else palette.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (selectedTab == 0) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = strings.audioFormatsHint,
                            fontSize = 11.5.sp,
                            color = palette.inkMuted
                        )
                        AccentGradientButton(
                            text = strings.pickAudioFileBtn,
                            onClick = {
                                onDismiss()
                                onPickDeviceAudio()
                            },
                            leadingContent = {
                                Icon(
                                    imageVector = Icons.Rounded.AudioFile,
                                    contentDescription = null,
                                    tint = DarkInkOnAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier
                                .testTag("pick_audio_file_button")
                                .fillMaxWidth()
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = {
                                urlInput = it
                                showUrlError = false
                            },
                            label = {
                                Text(
                                    text = "Audio URL",
                                    fontSize = 11.5.sp,
                                    color = palette.inkMuted
                                )
                            },
                            placeholder = {
                                Text(
                                    text = strings.audioUrlPlaceholder,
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
                                .testTag("audio_url_input")
                                .fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = titleInput,
                            onValueChange = { titleInput = it },
                            placeholder = {
                                Text(
                                    text = strings.audioTitlePlaceholder,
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
                                .testTag("audio_title_input")
                                .fillMaxWidth()
                        )

                        if (showUrlError) {
                            Text(
                                text = strings.invalidAudioUrlError,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ErrorRose
                            )
                        }

                        AccentGradientButton(
                            text = strings.startCoListeningBtn,
                            onClick = {
                                val trimmed = urlInput.trim()
                                val parsed = runCatching { Uri.parse(trimmed) }.getOrNull()
                                val valid = parsed != null &&
                                    (parsed.scheme.equals("http", ignoreCase = true) ||
                                        parsed.scheme.equals("https", ignoreCase = true)) &&
                                    !parsed.host.isNullOrBlank()
                                if (!valid) {
                                    showUrlError = true
                                } else {
                                    val started = onShareStreamUrl(trimmed, titleInput)
                                    if (started) {
                                        onDismiss()
                                    } else {
                                        showUrlError = true
                                    }
                                }
                            },
                            leadingContent = {
                                Icon(
                                    imageVector = Icons.Rounded.Link,
                                    contentDescription = null,
                                    tint = DarkInkOnAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier
                                .testTag("start_url_colisten_button")
                                .fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}
