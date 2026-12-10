package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.model.AppLanguage
import com.example.model.AppStrings
import com.example.model.PingPalettes
import com.example.model.PingTheme
import com.example.model.UserAccount
import com.example.ui.components.CyberCard
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.UserAvatar
import com.example.ui.theme.DarkInkOnAccent
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalPingPalette
import com.example.ui.theme.OnlineGreen
import com.example.update.AppUpdateCheckState
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileDrawerModal(
    strings: AppStrings,
    account: UserAccount,
    selectedTheme: PingTheme,
    soundEnabled: Boolean,
    notificationsEnabled: Boolean,
    batteryUnrestricted: Boolean,
    currentLanguage: AppLanguage,
    appUpdateCheckState: AppUpdateCheckState,
    onDismiss: () -> Unit,
    onCopyHandle: () -> Unit,
    onAvatarPicked: (Uri) -> Unit,
    onRemoveAvatar: () -> Unit,
    onSelectStatusVibe: (String) -> Unit,
    onSelectTheme: (PingTheme) -> Unit,
    onToggleSound: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onCheckOrOpenUpdate: () -> Unit,
    onOpenDeveloperWhatsApp: () -> Unit,
    onDeveloperWhatsAppCopied: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleDiscoverable: () -> Unit,
    onToggleShowOnline: () -> Unit,
    onSignOutAndSwitch: () -> Unit
) {
    val palette = LocalPingPalette.current
    val clipboardManager = LocalClipboardManager.current
    val haptics = LocalHapticFeedback.current
    val ownHandle = account.handle ?: "User"

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAvatarPicked(uri)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = palette.bgElevated,
                border = BorderStroke(1.dp, palette.borderStrong),
                shadowElevation = 24.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 700.dp)
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.drawerTitle,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.inkPrimary
                        )
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .testTag("close_profile_drawer_button")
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

                    // Locked Nickname Card + Avatar Controls
                    CyberCard(
                        isGlowing = true,
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .testTag("drawer_avatar_picker")
                                        .size(58.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        }
                                ) {
                                    UserAvatar(
                                        handleOrName = ownHandle,
                                        avatarPath = account.avatarPath,
                                        size = 56.dp,
                                        useAccentFill = false,
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .border(
                                                2.dp,
                                                Brush.linearGradient(listOf(palette.accent, palette.accentSecondary)),
                                                CircleShape
                                            )
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(Brush.linearGradient(listOf(palette.accent, palette.accentSecondary)))
                                            .border(2.dp, palette.bgDeep, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CameraAlt,
                                            contentDescription = strings.drawerChangePhotoBtn,
                                            tint = DarkInkOnAccent,
                                            modifier = Modifier.size(11.dp)
                                        )
                                    }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "@$ownHandle",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = palette.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = account.email,
                                        fontSize = 11.sp,
                                        color = palette.inkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Surface(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    clipboardManager.setText(AnnotatedString("@$ownHandle"))
                                    onCopyHandle()
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = palette.accentSoft,
                                border = BorderStroke(1.dp, palette.borderStrong),
                                modifier = Modifier.testTag("drawer_copy_id_button")
                            ) {
                                Text(
                                    text = strings.copyIdAction,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = palette.accent,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(11.dp),
                                color = Color.Black.copy(alpha = 0.42f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                                modifier = Modifier
                                    .testTag("drawer_change_photo_button")
                                    .weight(1f)
                            ) {
                                Text(
                                    text = strings.drawerChangePhotoBtn,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.accent,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            val hasCustomLocalAvatar = !account.avatarPath.isNullOrBlank() &&
                                !account.avatarPath.startsWith("http", ignoreCase = true)
                            if (hasCustomLocalAvatar) {
                                Surface(
                                    onClick = onRemoveAvatar,
                                    shape = RoundedCornerShape(11.dp),
                                    color = ErrorRose.copy(alpha = 0.15f),
                                    border = BorderStroke(1.dp, ErrorRose.copy(alpha = 0.35f)),
                                    modifier = Modifier.testTag("drawer_remove_photo_button")
                                ) {
                                    Text(
                                        text = strings.drawerRemoveBtn,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ErrorRose,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Status Vibe Selector
                    CyberCard(
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(13.dp)
                    ) {
                        Text(
                            text = strings.statusVibeTitle,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            strings.statusVibePresets.forEachIndexed { idx, preset ->
                                val selected = account.statusVibe == preset
                                Surface(
                                    onClick = { onSelectStatusVibe(preset) },
                                    shape = CircleShape,
                                    color = if (selected) palette.accentSoft else Color.Black.copy(alpha = 0.4f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) palette.borderStrong else Color.White.copy(alpha = 0.12f)
                                    ),
                                    modifier = Modifier.testTag("status_vibe_chip_$idx")
                                ) {
                                    Text(
                                        text = preset,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) palette.accent else Color(0xFFCBD5E1),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    // 4 Colour Themes Switcher
                    CyberCard(
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(13.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.themeSectionTitle,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = strings.themeSectionSub,
                                    fontSize = 11.sp,
                                    color = palette.inkMuted
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = palette.accentSoft,
                                border = BorderStroke(1.dp, palette.borderStrong)
                            ) {
                                Text(
                                    text = strings.themeDisplayName(selectedTheme),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = palette.accent,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        val themes = PingTheme.entries
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            themes.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    pair.forEach { themeItem ->
                                        val isActive = selectedTheme == themeItem
                                        val itemPalette = PingPalettes.forTheme(themeItem)
                                        Surface(
                                            onClick = { onSelectTheme(themeItem) },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isActive) palette.accentSoft else Color.Black.copy(alpha = 0.42f),
                                            border = BorderStroke(
                                                1.dp,
                                                if (isActive) palette.borderStrong else Color.White.copy(alpha = 0.12f)
                                            ),
                                            modifier = Modifier
                                                .testTag("theme_option_${themeItem.key}")
                                                .weight(1f)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(16.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            Brush.linearGradient(
                                                                listOf(itemPalette.swatchStart, itemPalette.swatchEnd)
                                                            )
                                                        )
                                                )
                                                Text(
                                                    text = strings.themeDisplayName(themeItem),
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isActive) palette.accent else Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Sound Effects Toggle
                    SettingToggleCard(
                        title = strings.privSoundTitle,
                        subtitle = strings.privSoundSub,
                        isOn = soundEnabled,
                        onLabel = strings.onLabel,
                        offLabel = strings.offLabel,
                        onToggle = onToggleSound,
                        testTag = "drawer_sound_toggle"
                    )

                    // Phone Notifications Status / Enable Card
                    SettingToggleCard(
                        title = strings.privNotifTitle,
                        subtitle = strings.privNotifSub,
                        isOn = notificationsEnabled,
                        onLabel = strings.notifAllowedLabel,
                        offLabel = strings.notifEnableAction,
                        onToggle = onRequestNotifications,
                        testTag = "drawer_notif_toggle"
                    )

                    // Background & Battery Unrestricted Card (for screen-off / closed-app reliability)
                    SettingToggleCard(
                        title = strings.privBatteryTitle,
                        subtitle = strings.privBatterySub,
                        isOn = batteryUnrestricted,
                        onLabel = strings.batteryUnrestrictedLabel,
                        offLabel = strings.batteryOptimizeAction,
                        onToggle = onOpenBatterySettings,
                        testTag = "drawer_battery_toggle"
                    )

                    // Language Switcher
                    CyberCard(
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(13.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.privLangTitle,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = strings.privLangSub,
                                    fontSize = 11.sp,
                                    color = palette.inkMuted
                                )
                            }
                            LanguageTogglePill(
                                currentLanguage = currentLanguage,
                                onSelectLanguage = onSelectLanguage,
                                testTagPrefix = "drawer_lang"
                            )
                        }
                    }

                    // Discoverable in Search Toggle
                    SettingToggleCard(
                        title = strings.privDiscoverTitle,
                        subtitle = strings.privDiscoverSub,
                        isOn = account.discoverable,
                        onLabel = strings.onLabel,
                        offLabel = strings.offLabel,
                        onToggle = onToggleDiscoverable,
                        testTag = "drawer_discover_toggle"
                    )

                    // Show Online Status Toggle
                    SettingToggleCard(
                        title = strings.privOnlineTitle,
                        subtitle = strings.privOnlineSub,
                        isOn = account.showOnline,
                        onLabel = strings.onLabel,
                        offLabel = strings.offLabel,
                        onToggle = onToggleShowOnline,
                        testTag = "drawer_online_toggle"
                    )

                    // Developer Option (WhatsApp Contact Card)
                    CyberCard(
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("drawer_developer_option_card"),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = strings.devOptionTitle,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = palette.inkPrimary
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = OnlineGreen.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, OnlineGreen.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = "WhatsApp",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = OnlineGreen,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Text(
                                text = "${strings.devWhatsappText} ${strings.devWhatsappUrl}",
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = Color(0xFFCBD5E1)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    onClick = onOpenDeveloperWhatsApp,
                                    shape = RoundedCornerShape(11.dp),
                                    color = OnlineGreen.copy(alpha = 0.18f),
                                    border = BorderStroke(1.dp, OnlineGreen.copy(alpha = 0.50f)),
                                    modifier = Modifier
                                        .testTag("drawer_developer_whatsapp_open_btn")
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = strings.devWhatsappOpenBtn,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = OnlineGreen,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                        )
                                    }
                                }

                                Surface(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        clipboardManager.setText(
                                            AnnotatedString("${strings.devWhatsappText} ${strings.devWhatsappUrl}")
                                        )
                                        onDeveloperWhatsAppCopied()
                                    },
                                    shape = RoundedCornerShape(11.dp),
                                    color = palette.accentSoft,
                                    border = BorderStroke(1.dp, palette.borderStrong),
                                    modifier = Modifier
                                        .testTag("drawer_developer_whatsapp_copy_btn")
                                        .heightIn(min = 48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = strings.copyAction,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = palette.accent,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // App Updates Card (No URL/link input shown; checks GitHub update.json & downloads APK in-app)
                    CyberCard(
                        isGlowing = appUpdateCheckState is AppUpdateCheckState.Available ||
                            appUpdateCheckState is AppUpdateCheckState.ReadyToInstall,
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(13.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("drawer_app_update_card"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(palette.accentSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SystemUpdate,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = strings.updateSectionTitle,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.inkPrimary
                                    )
                                    val subText = when (appUpdateCheckState) {
                                        is AppUpdateCheckState.Checking -> strings.updateCheckingLabel
                                        is AppUpdateCheckState.Available -> "${strings.updateAvailableBadgePrefix}${appUpdateCheckState.info.versionName}"
                                        is AppUpdateCheckState.Downloading -> {
                                            val pct = (appUpdateCheckState.progress * 100f).roundToInt().coerceIn(0, 100)
                                            "${strings.updateDownloadingLabel} ($pct%)"
                                        }
                                        is AppUpdateCheckState.ReadyToInstall -> "${strings.updateInstallNowBtn} (v${appUpdateCheckState.info.versionName})"
                                        is AppUpdateCheckState.UpToDate -> strings.updateUpToDateLabel
                                        is AppUpdateCheckState.Error -> appUpdateCheckState.message
                                        AppUpdateCheckState.Idle -> "${strings.updateCurrentVersionPrefix}${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
                                    }
                                    val subColor = when (appUpdateCheckState) {
                                        is AppUpdateCheckState.Available,
                                        is AppUpdateCheckState.ReadyToInstall -> OnlineGreen
                                        is AppUpdateCheckState.Error -> ErrorRose
                                        else -> palette.inkMuted
                                    }
                                    Text(
                                        text = subText,
                                        fontSize = 11.sp,
                                        color = subColor,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            val isBusyChecking = appUpdateCheckState is AppUpdateCheckState.Checking
                            val isHighlightAction = appUpdateCheckState is AppUpdateCheckState.Available ||
                                appUpdateCheckState is AppUpdateCheckState.ReadyToInstall ||
                                appUpdateCheckState is AppUpdateCheckState.Downloading

                            Surface(
                                onClick = { if (!isBusyChecking) onCheckOrOpenUpdate() },
                                shape = RoundedCornerShape(11.dp),
                                color = if (isHighlightAction) palette.accent else palette.accentSoft,
                                border = if (isHighlightAction) null else BorderStroke(1.dp, palette.borderStrong),
                                modifier = Modifier
                                    .testTag("drawer_check_update_button")
                                    .heightIn(min = 42.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    if (isBusyChecking) {
                                        CircularProgressIndicator(
                                            color = palette.accent,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    } else {
                                        val actionLabel = when (appUpdateCheckState) {
                                            is AppUpdateCheckState.Available -> strings.updateNowBtn
                                            is AppUpdateCheckState.Downloading -> "${(appUpdateCheckState.progress * 100f).roundToInt()}%"
                                            is AppUpdateCheckState.ReadyToInstall -> strings.updateInstallNowBtn
                                            else -> strings.updateCheckBtn
                                        }
                                        Text(
                                            text = actionLabel,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isHighlightAction) DarkInkOnAccent else palette.accent
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.1f))

                    // Switch / Sign Out Account
                    Text(
                        text = strings.switchAccountHint,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = palette.inkMuted
                    )

                    Surface(
                        onClick = onSignOutAndSwitch,
                        shape = RoundedCornerShape(15.dp),
                        color = ErrorRose.copy(alpha = 0.15f),
                        border = BorderStroke(1.dp, ErrorRose.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .testTag("sign_out_switch_button")
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = strings.btnSignOutLabel,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = ErrorRose,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingToggleCard(
    title: String,
    subtitle: String,
    isOn: Boolean,
    onLabel: String,
    offLabel: String,
    onToggle: () -> Unit,
    testTag: String
) {
    val palette = LocalPingPalette.current
    CyberCard(
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(13.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.inkPrimary
                )
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = palette.inkMuted
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .testTag(testTag)
                    .clip(RoundedCornerShape(11.dp))
                    .then(
                        if (isOn) {
                            Modifier.background(
                                Brush.linearGradient(listOf(palette.accent, palette.accentSecondary))
                            )
                        } else {
                            Modifier.background(Color.White.copy(alpha = 0.10f))
                        }
                    )
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isOn) onLabel else offLabel,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isOn) DarkInkOnAccent else Color(0xFFCBD5E1)
                )
            }
        }
    }
}
