package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.AppLanguage
import com.example.ui.theme.DarkInkOnAccent
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalPingPalette
import com.example.ui.theme.OnlineGreen
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private data class StarSeed(
    val xFraction: Float,
    val yFraction: Float,
    val radiusDp: Float,
    val phaseRad: Float
)

private val AMBIENT_STARS = listOf(
    StarSeed(0.14f, 0.16f, 1.5f, 0.2f),
    StarSeed(0.84f, 0.11f, 1.8f, 1.1f),
    StarSeed(0.62f, 0.24f, 1.2f, 2.3f),
    StarSeed(0.28f, 0.42f, 1.4f, 3.0f),
    StarSeed(0.91f, 0.46f, 1.6f, 4.1f),
    StarSeed(0.11f, 0.68f, 1.3f, 5.2f),
    StarSeed(0.74f, 0.74f, 1.7f, 1.8f),
    StarSeed(0.45f, 0.88f, 1.4f, 3.7f),
    StarSeed(0.88f, 0.85f, 1.2f, 0.6f)
)

@Composable
fun AmbientCyberBackground(modifier: Modifier = Modifier) {
    val palette = LocalPingPalette.current
    val infinite = rememberInfiniteTransition(label = "magic_aurora_bg")

    val driftPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aurora_drift"
    )
    val beamShift by infinite.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 11000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aurora_beam"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(palette.bgRadialTop, palette.bgDeep, palette.bgRadialBottom),
                center = Offset(
                    size.width * (0.24f + 0.08f * sin(driftPhase)),
                    size.height * (0.14f + 0.05f * cos(driftPhase))
                ),
                radius = size.maxDimension * 1.15f
            )
        )

        // Sweeping Sky Blue aurora ribbon across the canvas
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    palette.accent.copy(alpha = 0.08f),
                    palette.accentSecondary.copy(alpha = 0.07f),
                    Color.Transparent
                ),
                start = Offset(size.width * (beamShift - 0.35f), 0f),
                end = Offset(size.width * (beamShift + 0.35f), size.height)
            )
        )

        // Subtle starlight mesh grid
        val step = 40.dp.toPx()
        var x = 0f
        while (x <= size.width) {
            drawLine(
                color = palette.gridLine,
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = 1f
            )
            x += step
        }
        var y = 0f
        while (y <= size.height) {
            drawLine(
                color = palette.gridLine,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1f
            )
            y += step
        }

        // Orbiting primary Sky Blue aurora nebula
        val orb1Center = Offset(
            size.width * (0.16f + 0.14f * cos(driftPhase)),
            size.height * (0.14f + 0.07f * sin(driftPhase))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette.glowColor.copy(alpha = 0.56f), Color.Transparent),
                center = orb1Center,
                radius = size.minDimension * 0.62f
            ),
            center = orb1Center,
            radius = size.minDimension * 0.62f
        )

        // Orbiting secondary Magic Blue nebula
        val orb2Center = Offset(
            size.width * (0.86f - 0.12f * cos(driftPhase + 1.2f)),
            size.height * (0.86f - 0.08f * sin(driftPhase + 0.8f))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette.glowSecondary.copy(alpha = 0.50f), Color.Transparent),
                center = orb2Center,
                radius = size.minDimension * 0.66f
            ),
            center = orb2Center,
            radius = size.minDimension * 0.66f
        )

        // Twinkling micro-starlight particles
        AMBIENT_STARS.forEach { star ->
            val twinkle = 0.35f + 0.65f * ((sin(driftPhase * 2f + star.phaseRad) + 1f) * 0.5f)
            val center = Offset(size.width * star.xFraction, size.height * star.yFraction)
            drawCircle(
                color = palette.inkPrimary.copy(alpha = twinkle * 0.45f),
                radius = star.radiusDp.dp.toPx(),
                center = center
            )
            drawCircle(
                color = palette.accent.copy(alpha = twinkle * 0.18f),
                radius = (star.radiusDp * 2.6f).dp.toPx(),
                center = center
            )
        }
    }
}

@Composable
fun CyberCard(
    modifier: Modifier = Modifier,
    isGlowing: Boolean = false,
    cornerRadius: Dp = 20.dp,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalPingPalette.current
    val shape = RoundedCornerShape(cornerRadius)
    val borderBrush = if (isGlowing) {
        Brush.linearGradient(
            listOf(
                palette.accent.copy(alpha = 0.72f),
                palette.accentSecondary.copy(alpha = 0.36f),
                palette.accent.copy(alpha = 0.65f)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                palette.borderSubtle.copy(alpha = 0.55f),
                Color.White.copy(alpha = 0.10f)
            )
        )
    }

    val clickModifier = if (onClick != null) {
        Modifier.clip(shape).clickable(onClick = onClick)
    } else {
        Modifier.clip(shape)
    }

    Box(
        modifier = modifier
            .then(clickModifier)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(palette.cardGradTop, palette.cardGradBottom)
                ),
                shape = shape
            )
            .border(width = 1.dp, brush = borderBrush, shape = shape)
    ) {
        // Frosted top specular reflection streak
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(1.5.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            palette.accent.copy(alpha = if (isGlowing) 0.55f else 0.25f),
                            Color.Transparent
                        )
                    )
                )
        )
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun AccentGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    cornerRadius: Dp = 16.dp,
    leadingContent: (@Composable () -> Unit)? = null
) {
    val palette = LocalPingPalette.current
    val shape = RoundedCornerShape(cornerRadius)
    val alpha = if (enabled) 1f else 0.42f
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.97f else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "btn_scale"
    )

    val sheenTransition = rememberInfiniteTransition(label = "btn_sheen")
    val sheenOffset by sheenTransition.animateFloat(
        initialValue = -0.4f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sheen_pos"
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(
                        palette.accent.copy(alpha = alpha),
                        palette.accentSecondary.copy(alpha = alpha)
                    )
                )
            )
            .then(
                if (enabled) {
                    Modifier.background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.22f),
                                Color.Transparent
                            ),
                            startX = (sheenOffset - 0.35f) * 600f,
                            endX = (sheenOffset + 0.35f) * 600f
                        )
                    )
                } else {
                    Modifier
                }
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = androidx.compose.foundation.LocalIndication.current,
                onClick = onClick
            )
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (leadingContent != null) {
                leadingContent()
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                color = DarkInkOnAccent.copy(alpha = if (enabled) 1f else 0.72f),
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp
            )
        }
    }
}

private data class FloatingSparkSpec(
    val xFraction: Float,
    val swayAmplitude: Float,
    val speedFactor: Float,
    val delayFraction: Float,
    val fontSizeSp: Float,
    val useSparkleChar: Boolean
)

private val BURST_SPECS = listOf(
    FloatingSparkSpec(0.16f, 24f, 1.0f, 0.00f, 22f, false),
    FloatingSparkSpec(0.32f, -20f, 1.12f, 0.06f, 18f, true),
    FloatingSparkSpec(0.48f, 28f, 0.94f, 0.02f, 26f, false),
    FloatingSparkSpec(0.65f, -24f, 1.08f, 0.08f, 20f, true),
    FloatingSparkSpec(0.82f, 22f, 0.98f, 0.04f, 24f, false),
    FloatingSparkSpec(0.24f, -18f, 1.18f, 0.14f, 17f, true),
    FloatingSparkSpec(0.56f, 18f, 1.04f, 0.12f, 21f, false),
    FloatingSparkSpec(0.74f, -26f, 0.92f, 0.16f, 19f, true)
)

@Composable
fun MagicFloatingParticlesOverlay(
    trigger: Int,
    emoji: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalPingPalette.current
    val animProgress = remember { Animatable(1f) }
    var activeEmoji by remember { mutableStateOf(emoji) }

    LaunchedEffect(trigger) {
        if (trigger > 0) {
            activeEmoji = emoji.ifBlank { "✨" }
            animProgress.snapTo(0f)
            animProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1550, easing = FastOutSlowInEasing)
            )
        }
    }

    val globalP = animProgress.value
    if (globalP >= 0.99f || trigger <= 0) return

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        Canvas(modifier = Modifier.fillMaxSize()) {
            BURST_SPECS.forEachIndexed { idx, spec ->
                val localP = ((globalP - spec.delayFraction) / (1f - spec.delayFraction)).coerceIn(0f, 1f)
                if (localP > 0f && localP < 1f) {
                    val x = widthPx * spec.xFraction + sin(localP * 6f + idx) * spec.swayAmplitude
                    val y = heightPx * (0.86f - localP * 0.62f * spec.speedFactor)
                    val alpha = if (localP < 0.2f) localP / 0.2f else 1f - ((localP - 0.2f) / 0.8f)
                    drawCircle(
                        color = (if (idx % 2 == 0) palette.accent else palette.accentSecondary)
                            .copy(alpha = alpha * 0.35f),
                        radius = (14f + idx % 3 * 4f).dp.toPx(),
                        center = Offset(x, y)
                    )
                }
            }
        }

        BURST_SPECS.forEachIndexed { idx, spec ->
            val localP = ((globalP - spec.delayFraction) / (1f - spec.delayFraction)).coerceIn(0f, 1f)
            if (localP > 0f && localP < 1f) {
                val x = (widthPx * spec.xFraction + sin(localP * 6f + idx) * spec.swayAmplitude).roundToInt()
                val y = (heightPx * (0.86f - localP * 0.62f * spec.speedFactor)).roundToInt()
                val alpha = if (localP < 0.15f) localP / 0.15f else 1f - ((localP - 0.15f) / 0.85f)
                val glyph = if (spec.useSparkleChar) "✦" else activeEmoji

                Text(
                    text = glyph,
                    fontSize = spec.fontSizeSp.sp,
                    color = if (spec.useSparkleChar) palette.accent else Color.White,
                    modifier = Modifier
                        .offset { IntOffset(x, y) }
                        .graphicsLayer {
                            this.alpha = alpha.coerceIn(0f, 1f)
                            val scale = 0.8f + 0.4f * sin(localP * PI.toFloat())
                            scaleX = scale
                            scaleY = scale
                        }
                )
            }
        }
    }
}

@Composable
fun UserAvatar(
    handleOrName: String,
    avatarPath: String?,
    size: Dp,
    modifier: Modifier = Modifier,
    showStatusDot: Boolean = false,
    isOnline: Boolean = true,
    pulseWhenOnline: Boolean = true,
    useAccentFill: Boolean = true,
    badgeOverlay: (@Composable BoxScope.() -> Unit)? = null
) {
    val palette = LocalPingPalette.current
    val initial = handleOrName.trim().removePrefix("@").firstOrNull()?.uppercase() ?: "U"
    val isRemoteUrl = remember(avatarPath) {
        avatarPath?.startsWith("http://", ignoreCase = true) == true ||
            avatarPath?.startsWith("https://", ignoreCase = true) == true
    }
    val fileModel = remember(avatarPath, isRemoteUrl) {
        if (isRemoteUrl) null else avatarPath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
    }
    val imageModel: Any? = if (isRemoteUrl) avatarPath else fileModel

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .then(
                    if (useAccentFill) {
                        Modifier.background(
                            Brush.linearGradient(listOf(palette.accent, palette.accentSecondary))
                        )
                    } else {
                        Modifier
                            .background(palette.accent.copy(alpha = 0.10f))
                            .border(1.dp, palette.borderSubtle, CircleShape)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (imageModel != null) {
                AsyncImage(
                    model = imageModel,
                    contentDescription = "$handleOrName avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = initial,
                    fontFamily = if (useAccentFill) InterFontFamily else JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = (size.value * 0.38f).sp,
                    color = if (useAccentFill) DarkInkOnAccent else palette.accent
                )
            }
        }

        if (showStatusDot) {
            val dotSize = (size * 0.32f).coerceIn(10.dp, 14.dp)
            Box(
                modifier = Modifier.align(Alignment.BottomEnd),
                contentAlignment = Alignment.Center
            ) {
                if (isOnline && pulseWhenOnline) {
                    val pulseTransition = rememberInfiniteTransition(label = "online_dot_pulse")
                    val pulseScale by pulseTransition.animateFloat(
                        initialValue = 1f,
                        targetValue = 1.75f,
                        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Restart),
                        label = "pulse_scale"
                    )
                    val pulseAlpha by pulseTransition.animateFloat(
                        initialValue = 0.65f,
                        targetValue = 0f,
                        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Restart),
                        label = "pulse_alpha"
                    )
                    Box(
                        modifier = Modifier
                            .size(dotSize)
                            .graphicsLayer {
                                scaleX = pulseScale
                                scaleY = pulseScale
                                alpha = pulseAlpha
                            }
                            .clip(CircleShape)
                            .background(OnlineGreen)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(dotSize)
                        .clip(CircleShape)
                        .background(if (isOnline) OnlineGreen else Color(0xFF64748B))
                        .border(2.dp, palette.bgDeep, CircleShape)
                )
            }
        }

        if (badgeOverlay != null) {
            badgeOverlay()
        }
    }
}

@Composable
fun LanguageTogglePill(
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalPingPalette.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.42f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(AppLanguage.EN to "EN", AppLanguage.BN to "বাংলা").forEach { (lang, label) ->
            val selected = currentLanguage == lang
            Box(
                modifier = Modifier
                    .testTag("${testTagPrefix}_${lang.code}")
                    .clip(RoundedCornerShape(9.dp))
                    .then(
                        if (selected) {
                            Modifier.background(
                                Brush.linearGradient(listOf(palette.accent, palette.accentSecondary))
                            )
                        } else {
                            Modifier
                        }
                    )
                    .clickable { onSelectLanguage(lang) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) DarkInkOnAccent else Color(0xFFCBD5E1)
                )
            }
        }
    }
}

@Composable
fun GoogleColorLogo(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(20.dp)) {
        val strokeWidth = size.minDimension * 0.22f
        val inset = strokeWidth / 2f
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        val topLeft = Offset(inset, inset)

        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -140f,
            sweepAngle = 95f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 140f,
            sweepAngle = 80f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 45f,
            sweepAngle = 95f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -10f,
            sweepAngle = 60f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.50f, size.height * 0.50f),
            end = Offset(size.width - inset * 0.5f, size.height * 0.50f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Butt
        )
    }
}

@Composable
fun SonarPingButton(
    label: String,
    waveTrigger: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPingPalette.current
    val waveProgress = remember { Animatable(1f) }

    LaunchedEffect(waveTrigger) {
        if (waveTrigger > 0) {
            waveProgress.snapTo(0f)
            waveProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing)
            )
        }
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        if (waveProgress.value < 0.99f) {
            Canvas(modifier = Modifier.size(92.dp)) {
                val p1 = waveProgress.value
                val p2 = ((waveProgress.value - 0.18f) / 0.82f).coerceIn(0f, 1f)
                val maxR = size.minDimension * 0.48f
                if (p1 > 0f) {
                    drawCircle(
                        color = palette.accent.copy(alpha = (1f - p1) * 0.85f),
                        radius = 12.dp.toPx() + (maxR * p1),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
                if (p2 > 0f && p2 < 0.99f) {
                    drawCircle(
                        color = palette.accentSecondary.copy(alpha = (1f - p2) * 0.7f),
                        radius = 10.dp.toPx() + (maxR * p2),
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
            }
        }

        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(14.dp),
            color = palette.accentSoft,
            border = BorderStroke(1.dp, palette.borderStrong),
            modifier = Modifier
                .testTag("sonar_ping_button")
                .heightIn(min = 42.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Canvas(modifier = Modifier.size(16.dp)) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    drawCircle(color = palette.accent, radius = 2.5.dp.toPx(), center = c)
                    drawCircle(
                        color = palette.accent.copy(alpha = 0.75f),
                        radius = 5.5.dp.toPx(),
                        center = c,
                        style = Stroke(width = 1.4.dp.toPx())
                    )
                    drawArc(
                        color = palette.accent.copy(alpha = 0.45f),
                        startAngle = -55f,
                        sweepAngle = 110f,
                        useCenter = false,
                        style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = palette.accent.copy(alpha = 0.45f),
                        startAngle = 125f,
                        sweepAngle = 110f,
                        useCenter = false,
                        style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                Text(
                    text = label,
                    color = palette.accent,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun ToastBanner(
    message: String?,
    modifier: Modifier = Modifier
) {
    val palette = LocalPingPalette.current
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = fadeIn(tween(180)) + slideInVertically { it / 2 },
        exit = fadeOut(tween(180)) + slideOutVertically { it / 2 },
        modifier = modifier
    ) {
        Surface(
            shape = CircleShape,
            color = Color(0xFF05070D).copy(alpha = 0.94f),
            border = BorderStroke(1.dp, palette.borderStrong),
            shadowElevation = 12.dp
        ) {
            Text(
                text = message.orEmpty(),
                color = palette.accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
            )
        }
    }
}

@Composable
fun BrandHandleGlyph(
    modifier: Modifier = Modifier,
    color: Color
) {
    Canvas(modifier = modifier.size(38.dp)) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val stroke = 2.6.dp.toPx()
        drawCircle(
            color = color,
            radius = size.minDimension * 0.16f,
            center = c,
            style = Stroke(width = stroke)
        )
        val rOuter = size.minDimension * 0.39f
        drawArc(
            color = color,
            startAngle = 38f,
            sweepAngle = 315f,
            useCenter = false,
            topLeft = Offset(c.x - rOuter, c.y - rOuter),
            size = Size(rOuter * 2, rOuter * 2),
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        val tail = Path().apply {
            moveTo(c.x + size.minDimension * 0.16f, c.y - size.minDimension * 0.14f)
            lineTo(c.x + size.minDimension * 0.16f, c.y + size.minDimension * 0.12f)
            quadraticTo(
                c.x + size.minDimension * 0.18f,
                c.y + size.minDimension * 0.25f,
                c.x + size.minDimension * 0.32f,
                c.y + size.minDimension * 0.18f
            )
        }
        drawPath(tail, color = color, style = Stroke(width = stroke, cap = StrokeCap.Round))
    }
}
