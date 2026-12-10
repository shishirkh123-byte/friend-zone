package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.data.MediaTransferStore
import com.example.model.AppStrings
import com.example.ui.theme.DarkInkOnAccent
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalPingPalette
import com.example.ui.theme.OnlineGreen
import com.example.update.AppUpdateCheckState
import kotlin.math.roundToInt

@Composable
fun AppUpdateDialog(
    strings: AppStrings,
    updateState: AppUpdateCheckState,
    onStartDownload: () -> Unit,
    onInstallNow: () -> Unit,
    onRetryCheck: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalPingPalette.current
    val remoteInfo = when (updateState) {
        is AppUpdateCheckState.Available -> updateState.info
        is AppUpdateCheckState.Downloading -> updateState.info
        is AppUpdateCheckState.ReadyToInstall -> updateState.info
        is AppUpdateCheckState.Error -> updateState.info
        else -> null
    }
    val canDismiss = (remoteInfo?.forceUpdate != true) && (updateState !is AppUpdateCheckState.Downloading)

    Dialog(
        onDismissRequest = { if (canDismiss) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = canDismiss,
            dismissOnClickOutside = canDismiss
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = palette.bgElevated,
                border = BorderStroke(1.dp, palette.borderStrong),
                shadowElevation = 24.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_update_dialog")
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(
                                        Brush.linearGradient(listOf(palette.accent, palette.accentSecondary))
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = DarkInkOnAccent,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.updateDialogTitle,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = palette.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (remoteInfo != null) {
                                        "v${BuildConfig.VERSION_NAME} → v${remoteInfo.versionName}"
                                    } else {
                                        "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
                                    },
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.accent
                                )
                            }
                        }

                        if (canDismiss) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .testTag("close_update_dialog_button")
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.08f))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close",
                                    tint = Color(0xFFCBD5E1),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    // Release Notes / Status Details
                    if (remoteInfo != null) {
                        CyberCard(
                            cornerRadius = 16.dp,
                            contentPadding = PaddingValues(13.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 180.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = strings.updateWhatsNewLabel,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.6.sp,
                                    color = palette.accent
                                )
                                Text(
                                    text = remoteInfo.releaseNotes.ifBlank { strings.updateDefaultNotes },
                                    fontSize = 12.5.sp,
                                    lineHeight = 18.sp,
                                    color = palette.inkPrimary
                                )
                            }
                        }
                    }

                    when (updateState) {
                        is AppUpdateCheckState.Checking -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    color = palette.accent,
                                    strokeWidth = 2.4.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = strings.updateCheckingLabel,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.inkMuted
                                )
                            }
                        }

                        is AppUpdateCheckState.Downloading -> {
                            CyberCard(
                                isGlowing = true,
                                cornerRadius = 16.dp,
                                contentPadding = PaddingValues(13.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = strings.updateDownloadingLabel,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.inkPrimary
                                        )
                                        val pct = (updateState.progress * 100f).roundToInt().coerceIn(0, 100)
                                        Text(
                                            text = if (updateState.totalBytes > 0L) "$pct%" else MediaTransferStore.formatByteSize(updateState.downloadedBytes),
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = palette.accent
                                        )
                                    }

                                    if (updateState.totalBytes > 0L) {
                                        LinearProgressIndicator(
                                            progress = { updateState.progress.coerceIn(0f, 1f) },
                                            color = palette.accent,
                                            trackColor = Color.White.copy(alpha = 0.12f),
                                            strokeCap = StrokeCap.Round,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(7.dp)
                                                .clip(CircleShape)
                                        )
                                        Text(
                                            text = "${MediaTransferStore.formatByteSize(updateState.downloadedBytes)} / ${MediaTransferStore.formatByteSize(updateState.totalBytes)}",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 10.5.sp,
                                            color = palette.inkMuted
                                        )
                                    } else {
                                        LinearProgressIndicator(
                                            color = palette.accent,
                                            trackColor = Color.White.copy(alpha = 0.12f),
                                            strokeCap = StrokeCap.Round,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(7.dp)
                                                .clip(CircleShape)
                                        )
                                    }
                                }
                            }
                        }

                        is AppUpdateCheckState.ReadyToInstall -> {
                            AnimatedVisibility(visible = updateState.needsInstallPermission) {
                                CyberCard(
                                    cornerRadius = 14.dp,
                                    contentPadding = PaddingValues(11.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Security,
                                            contentDescription = null,
                                            tint = palette.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = strings.updatePermissionHint,
                                            fontSize = 11.5.sp,
                                            lineHeight = 16.sp,
                                            color = palette.inkPrimary
                                        )
                                    }
                                }
                            }

                            Surface(
                                onClick = onInstallNow,
                                shape = RoundedCornerShape(14.dp),
                                color = OnlineGreen,
                                modifier = Modifier
                                    .testTag("update_install_apk_button")
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.InstallMobile,
                                        contentDescription = null,
                                        tint = DarkInkOnAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (updateState.needsInstallPermission) {
                                            strings.updateAllowAndInstallBtn
                                        } else {
                                            strings.updateInstallNowBtn
                                        },
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = DarkInkOnAccent
                                    )
                                }
                            }
                        }

                        is AppUpdateCheckState.Available -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (canDismiss) {
                                    Surface(
                                        onClick = onDismiss,
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color.White.copy(alpha = 0.08f),
                                        border = BorderStroke(1.dp, palette.borderSubtle),
                                        modifier = Modifier
                                            .testTag("update_later_button")
                                            .weight(0.42f)
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = strings.updateLaterBtn,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.inkMuted
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    onClick = onStartDownload,
                                    shape = RoundedCornerShape(14.dp),
                                    color = palette.accent,
                                    modifier = Modifier
                                        .testTag("update_download_now_button")
                                        .weight(if (canDismiss) 0.58f else 1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Download,
                                            contentDescription = null,
                                            tint = DarkInkOnAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(7.dp))
                                        Text(
                                            text = strings.updateNowBtn,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = DarkInkOnAccent
                                        )
                                    }
                                }
                            }
                        }

                        is AppUpdateCheckState.Error -> {
                            Text(
                                text = updateState.message,
                                fontSize = 12.sp,
                                color = ErrorRose,
                                lineHeight = 16.sp
                            )
                            Surface(
                                onClick = {
                                    if (updateState.info != null) onStartDownload() else onRetryCheck()
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = palette.accent,
                                modifier = Modifier
                                    .testTag("update_retry_button")
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        tint = DarkInkOnAccent,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(7.dp))
                                    Text(
                                        text = strings.aiRetryBtn,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = DarkInkOnAccent
                                    )
                                }
                            }
                        }

                        is AppUpdateCheckState.UpToDate -> {
                            Text(
                                text = strings.updateUpToDateLabel,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = OnlineGreen
                            )
                        }

                        AppUpdateCheckState.Idle -> Unit
                    }
                }
            }
        }
    }
}
