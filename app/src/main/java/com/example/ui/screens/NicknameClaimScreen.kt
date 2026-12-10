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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppStrings
import com.example.model.NicknameAvailability
import com.example.ui.components.AccentGradientButton
import com.example.ui.components.CyberCard
import com.example.ui.components.UserAvatar
import com.example.ui.theme.DarkInkOnAccent
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalPingPalette
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.WarningAmber

@Composable
fun NicknameClaimScreen(
    strings: AppStrings,
    userEmail: String,
    claimInput: String,
    claimAvatarPath: String?,
    availability: NicknameAvailability,
    isClaimingHandle: Boolean,
    onBackToGateway: () -> Unit,
    onNicknameChange: (String) -> Unit,
    onApplySuggestion: () -> Unit,
    onAvatarPicked: (Uri) -> Unit,
    onRemoveAvatar: () -> Unit,
    onConfirmClaim: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPingPalette.current
    val haptics = LocalHapticFeedback.current

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAvatarPicked(uri)
        }
    }

    val isReadyToClaim = availability is NicknameAvailability.Available && !isClaimingHandle
    val hasCustomLocalAvatar = !claimAvatarPath.isNullOrBlank() &&
        !claimAvatarPath.startsWith("http", ignoreCase = true)

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top Bar: Sign Out + Email Badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onBackToGateway,
                shape = RoundedCornerShape(12.dp),
                color = palette.cardGradTop,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier.testTag("claim_back_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = strings.claimBackBtn,
                        tint = Color(0xFFCBD5E1),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = strings.claimBackBtn,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFCBD5E1)
                    )
                }
            }

            if (userEmail.isNotBlank()) {
                Surface(
                    shape = CircleShape,
                    color = palette.accentSoft,
                    border = BorderStroke(1.dp, palette.borderStrong),
                    modifier = Modifier.padding(start = 8.dp)
                ) {
                    Text(
                        text = userEmail,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Middle Identity Lock Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    shape = CircleShape,
                    color = palette.accentSoft,
                    border = BorderStroke(1.dp, palette.borderStrong)
                ) {
                    Text(
                        text = strings.claimStepBadge,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp,
                        color = palette.accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = strings.claimTitle,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.inkPrimary
                )
                Text(
                    text = strings.claimSubtitle,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    color = Color(0xFFCBD5E1).copy(alpha = 0.85f)
                )
            }

            CyberCard(
                isGlowing = true,
                cornerRadius = 24.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                // Circular Photo Uploader Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .testTag("claim_avatar_picker")
                            .size(66.dp)
                            .clip(CircleShape)
                            .clickable {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                    ) {
                        UserAvatar(
                            handleOrName = claimInput.ifBlank { userEmail.ifBlank { "U" } },
                            avatarPath = claimAvatarPath,
                            size = 64.dp,
                            useAccentFill = false,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .border(
                                    width = 2.dp,
                                    brush = Brush.linearGradient(listOf(palette.accent, palette.accentSecondary)),
                                    shape = CircleShape
                                )
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(palette.accent, palette.accentSecondary)))
                                .border(2.dp, palette.bgDeep, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = strings.claimPhotoTitle,
                                tint = DarkInkOnAccent,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.claimPhotoTitle,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = strings.claimPhotoSub,
                            fontSize = 11.sp,
                            color = palette.inkMuted
                        )
                        if (hasCustomLocalAvatar) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = strings.claimRemovePhoto,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = ErrorRose,
                                modifier = Modifier
                                    .testTag("claim_remove_photo_button")
                                    .clickable(onClick = onRemoveAvatar)
                                    .padding(vertical = 2.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                Spacer(modifier = Modifier.height(14.dp))

                // Nickname Input
                Text(
                    text = strings.claimInputLabel,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFCBD5E1)
                )
                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = claimInput,
                    onValueChange = onNicknameChange,
                    singleLine = true,
                    prefix = {
                        Text(
                            text = "@",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = palette.accent
                        )
                    },
                    placeholder = {
                        Text(
                            text = strings.claimPlaceholder,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 15.sp,
                            color = Color(0xFF64748B)
                        )
                    },
                    trailingIcon = {
                        when (availability) {
                            is NicknameAvailability.Available -> Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Available",
                                tint = OnlineGreen
                            )
                            is NicknameAvailability.Taken, is NicknameAvailability.Error -> Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Unavailable",
                                tint = ErrorRose
                            )
                            is NicknameAvailability.Checking -> CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = palette.accent
                            )
                            is NicknameAvailability.TooShort -> Text(
                                text = "…",
                                fontWeight = FontWeight.ExtraBold,
                                color = WarningAmber
                            )
                            NicknameAvailability.Empty -> Unit
                        }
                    },
                    textStyle = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = Color.White
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (isReadyToClaim) onConfirmClaim() }),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = when (availability) {
                            is NicknameAvailability.Available -> OnlineGreen
                            is NicknameAvailability.Taken, is NicknameAvailability.Error -> ErrorRose
                            else -> palette.accent
                        },
                        unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                        focusedContainerColor = Color.Black.copy(alpha = 0.48f),
                        unfocusedContainerColor = Color.Black.copy(alpha = 0.48f)
                    ),
                    modifier = Modifier
                        .testTag("nickname_claim_input")
                        .fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Real-time Availability Feedback Box
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black.copy(alpha = 0.4f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val feedbackText = when (availability) {
                            NicknameAvailability.Empty -> strings.claimPromptEmpty
                            NicknameAvailability.TooShort -> strings.claimPromptTooShort
                            is NicknameAvailability.Checking -> strings.claimPromptChecking
                            is NicknameAvailability.Taken -> "@${availability.handle} ${strings.claimTakenSuffix}"
                            is NicknameAvailability.Available -> "✓ @${availability.handle} ${strings.claimAvailableSuffix}"
                            is NicknameAvailability.Error -> availability.message
                        }
                        val feedbackColor = when (availability) {
                            NicknameAvailability.Empty -> palette.inkMuted
                            NicknameAvailability.TooShort -> WarningAmber
                            is NicknameAvailability.Checking -> palette.accent
                            is NicknameAvailability.Taken, is NicknameAvailability.Error -> ErrorRose
                            is NicknameAvailability.Available -> OnlineGreen
                        }

                        Text(
                            text = feedbackText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = feedbackColor,
                            modifier = Modifier.weight(1f)
                        )

                        if (availability is NicknameAvailability.Taken) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                onClick = onApplySuggestion,
                                shape = RoundedCornerShape(9.dp),
                                color = palette.accentSoft,
                                border = BorderStroke(1.dp, palette.borderStrong),
                                modifier = Modifier.testTag("apply_suggestion_button")
                            ) {
                                Text(
                                    text = "${strings.claimUsePrefix}${availability.suggestion}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.accent,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = strings.claimRuleHint,
                    fontSize = 11.sp,
                    color = palette.inkMuted
                )
            }
        }

        AccentGradientButton(
            text = if (isClaimingHandle) strings.confirmClaimLoading else strings.confirmClaimLabel,
            enabled = isReadyToClaim,
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onConfirmClaim()
            },
            modifier = Modifier
                .testTag("confirm_claim_button")
                .fillMaxWidth()
        )
    }
}
