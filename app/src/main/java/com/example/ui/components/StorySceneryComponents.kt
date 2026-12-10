package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppStrings
import com.example.ui.theme.DarkInkOnAccent
import com.example.ui.theme.LocalPingPalette
import com.example.ui.theme.OnlineGreen
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class StarSpec(val xFrac: Float, val yFrac: Float, val radius: Float, val phase: Float)
private data class LeafSpec(val seedX: Float, val seedY: Float, val speed: Float, val drift: Float, val size: Float)
private data class FireflySpec(val xFrac: Float, val yFrac: Float, val radius: Float, val phase: Float)

/**
 * Full-area cold night canteen-bench, lush swaying trees, rustling leaves, blue blossoms,
 * and shimmering pond live animated scenery shown during Story / Co-Listening / YouTube playback.
 * Clean pure scenery with zero text overlays—only a single Back button at the top side.
 */
@Composable
fun NightPondStoryCanvas(
    strings: AppStrings,
    isPlaying: Boolean,
    showBackButton: Boolean,
    onBackToChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPingPalette.current
    var timeSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying) {
        var lastMs = 0L
        while (true) {
            withFrameMillis { frameMs ->
                if (lastMs != 0L) {
                    val dt = ((frameMs - lastMs).coerceIn(0L, 64L)) / 1000f
                    timeSec += dt * (if (isPlaying) 1.0f else 0.30f)
                }
                lastMs = frameMs
            }
        }
    }

    val stars = remember {
        List(44) { i ->
            StarSpec(
                xFrac = ((i * 37 + 13) % 97) / 100f,
                yFrac = ((i * 23 + 7) % 48) / 100f,
                radius = if (i % 5 == 0) 2.5f else 1.35f,
                phase = i * 0.65f
            )
        }
    }
    val leaves = remember {
        List(22) { i ->
            LeafSpec(
                seedX = ((i * 41 + 9) % 100) / 100f,
                seedY = ((i * 29 + 5) % 100) / 100f,
                speed = 0.055f + (i % 4) * 0.018f,
                drift = 0.7f + (i % 3) * 0.35f,
                size = 3.5f + (i % 3) * 1.2f
            )
        }
    }
    val fireflies = remember {
        List(18) { i ->
            FireflySpec(
                xFrac = 0.06f + ((i * 19 + 11) % 88) / 100f,
                yFrac = 0.36f + ((i * 17 + 3) % 48) / 100f,
                radius = 2.2f + (i % 3) * 0.9f,
                phase = i * 0.85f
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF030816))
            .testTag("night_pond_story_canvas")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val waterY = h * 0.60f

            // 1. Deep Cold Night Sky Gradient
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF020612),
                        Color(0xFF07132B),
                        palette.bgElevated.copy(alpha = 0.94f),
                        Color(0xFF0B2040)
                    ),
                    startY = 0f,
                    endY = waterY
                ),
                size = Size(w, waterY + 8f)
            )

            // 2. Cold Mist Horizon Glow
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        palette.accent.copy(alpha = if (isPlaying) 0.18f else 0.09f)
                    ),
                    startY = waterY - h * 0.24f,
                    endY = waterY
                ),
                topLeft = Offset(0f, waterY - h * 0.24f),
                size = Size(w, h * 0.24f)
            )

            // 3. Twinkling Stars
            stars.forEach { st ->
                val alpha = (0.30f + 0.62f * ((sin(timeSec * 1.9f + st.phase) + 1f) * 0.5f))
                    .coerceIn(0.15f, 0.96f)
                drawCircle(
                    color = Color(0xFFE0F2FE).copy(alpha = alpha),
                    radius = st.radius,
                    center = Offset(st.xFrac * w, st.yFrac * h)
                )
            }

            // 4. Crescent Moon + Cold Halo
            val moonCenter = Offset(w * 0.24f, h * 0.19f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.accent.copy(alpha = 0.30f),
                        Color(0xFFBAE6FD).copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = moonCenter,
                    radius = (h * 0.26f).coerceAtLeast(40f)
                ),
                radius = (h * 0.26f).coerceAtLeast(40f),
                center = moonCenter
            )
            drawCircle(
                color = Color(0xFFE0F2FE),
                radius = 18.dp.toPx(),
                center = moonCenter
            )
            drawCircle(
                color = Color(0xFF061126),
                radius = 15.dp.toPx(),
                center = Offset(moonCenter.x + 6.5.dp.toPx(), moonCenter.y - 3.dp.toPx())
            )

            // 5. Shimmering Midnight Pond
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF061832),
                        Color(0xFF0A264D),
                        Color(0xFF030B1A)
                    ),
                    startY = waterY,
                    endY = h
                ),
                topLeft = Offset(0f, waterY),
                size = Size(w, h - waterY)
            )

            // Moonlight shimmer streaks reflecting on pond water
            for (row in 0..10) {
                val ry = waterY + 10.dp.toPx() + row * 12.dp.toPx()
                if (ry < h - 6f) {
                    val sway = sin(timeSec * 2.3f + row * 0.85f) * 8.dp.toPx()
                    val halfW = (34.dp.toPx() - row * 2.2.dp.toPx()).coerceAtLeast(10f)
                    drawLine(
                        color = Color(0xFF7DD3FC).copy(alpha = (0.30f - row * 0.022f).coerceAtLeast(0.05f)),
                        start = Offset(moonCenter.x + w * 0.12f - halfW + sway, ry),
                        end = Offset(moonCenter.x + w * 0.12f + halfW + sway, ry),
                        strokeWidth = 2.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Expanding concentric pond ripples
            for (ring in 0..3) {
                val progress = ((timeSec * 0.36f + ring * 0.25f) % 1f)
                val rx = w * 0.65f
                val ry = waterY + h * 0.18f
                val radX = 16f + progress * 92f
                val radY = radX * 0.28f
                drawOval(
                    color = palette.accent.copy(alpha = (1f - progress) * 0.44f),
                    topLeft = Offset(rx - radX, ry - radY),
                    size = Size(radX * 2f, radY * 2f),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }

            // Glowing blue water lilies / blossoms (Nil Ful) floating on pond
            val bloomPositions = listOf(
                0.52f to 0.72f,
                0.70f to 0.82f,
                0.86f to 0.74f,
                0.62f to 0.90f
            )
            bloomPositions.forEachIndexed { idx, (bx, by) ->
                val bob = sin(timeSec * 1.7f + idx * 1.4f) * 2.5.dp.toPx()
                val cx = w * bx
                val cy = h * by + bob
                drawOval(
                    color = Color(0xFF0F3B3E),
                    topLeft = Offset(cx - 12.dp.toPx(), cy - 2.5.dp.toPx()),
                    size = Size(24.dp.toPx(), 7.dp.toPx())
                )
                val glowAlpha = 0.55f + 0.35f * sin(timeSec * 2.2f + idx)
                drawCircle(
                    color = palette.accent.copy(alpha = glowAlpha.coerceIn(0.25f, 0.92f)),
                    radius = 5.dp.toPx(),
                    center = Offset(cx, cy - 2.5.dp.toPx())
                )
                drawCircle(
                    color = Color(0xFFE0F2FE).copy(alpha = 0.90f),
                    radius = 2.3.dp.toPx(),
                    center = Offset(cx, cy - 3.dp.toPx())
                )
            }

            // 6. Cold Night Wind Ribbons drifting over the trees & pond
            for (g in 0..3) {
                val progress = ((timeSec * 0.30f + g * 0.27f) % 1.30f) - 0.15f
                val gx = progress * w
                val gy = h * (0.24f + g * 0.11f)
                val windPath = Path().apply {
                    moveTo(gx - 68.dp.toPx(), gy)
                    cubicTo(
                        gx - 22.dp.toPx(), gy - 10.dp.toPx(),
                        gx + 18.dp.toPx(), gy + 9.dp.toPx(),
                        gx + 68.dp.toPx(), gy - 4.dp.toPx()
                    )
                }
                drawPath(
                    path = windPath,
                    color = Color(0xFFBAE6FD).copy(alpha = if (isPlaying) 0.21f else 0.09f),
                    style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // 7. Pond Bank + Lush Swaying Trees on Left & Right
            val bankPath = Path().apply {
                moveTo(0f, waterY - 10.dp.toPx())
                quadraticTo(w * 0.29f, waterY - 14.dp.toPx(), w * 0.52f, waterY + 10.dp.toPx())
                lineTo(w * 0.46f, h)
                lineTo(0f, h)
                close()
            }
            drawPath(bankPath, color = Color(0xFF0A1424))

            drawSwayingTree(
                baseX = w * 0.06f,
                baseY = waterY - 6.dp.toPx(),
                trunkHeight = h * 0.34f,
                crownRadius = 34.dp.toPx(),
                swayOffset = sin(timeSec * 2.1f) * 7.dp.toPx(),
                foliageColor = Color(0xFF0C223B),
                highlightColor = palette.accent.copy(alpha = 0.25f)
            )
            drawSwayingTree(
                baseX = w * 0.18f,
                baseY = waterY - 11.dp.toPx(),
                trunkHeight = h * 0.27f,
                crownRadius = 27.dp.toPx(),
                swayOffset = sin(timeSec * 2.4f + 0.8f) * 6.dp.toPx(),
                foliageColor = Color(0xFF091B30),
                highlightColor = palette.accentSecondary.copy(alpha = 0.22f)
            )
            drawSwayingTree(
                baseX = w * 0.34f,
                baseY = waterY - 8.dp.toPx(),
                trunkHeight = h * 0.22f,
                crownRadius = 22.dp.toPx(),
                swayOffset = sin(timeSec * 2.3f + 1.4f) * 5.dp.toPx(),
                foliageColor = Color(0xFF0D2542),
                highlightColor = palette.accent.copy(alpha = 0.18f)
            )
            drawSwayingTree(
                baseX = w * 0.91f,
                baseY = waterY + 4.dp.toPx(),
                trunkHeight = h * 0.32f,
                crownRadius = 31.dp.toPx(),
                swayOffset = sin(timeSec * 2.0f + 1.7f) * 6.5.dp.toPx(),
                foliageColor = Color(0xFF0B2038),
                highlightColor = palette.accent.copy(alpha = 0.22f)
            )

            // 8. Cement Canteen-Style Benches, Cement Table & Stools overlooking the Pond
            drawCementCanteenSeats(
                originX = w * 0.12f,
                groundY = h * 0.85f,
                rimAccent = palette.accent
            )

            // 9. Rustling Wind-Blown Falling Leaves
            leaves.forEach { leaf ->
                val cycle = (timeSec * leaf.speed + leaf.seedY) % 1f
                val lx = ((leaf.seedX + cycle * 0.45f + sin(timeSec * 2.3f + leaf.drift) * 0.035f) % 1f) * w
                val ly = (cycle * 0.94f) * h
                drawOval(
                    color = Color(0xFF38BDF8).copy(alpha = 0.46f),
                    topLeft = Offset(lx, ly),
                    size = Size(leaf.size * 1.75f, leaf.size)
                )
            }

            // 10. Cold Blue Fireflies drifting around trees & pond
            fireflies.forEach { ff ->
                val dx = sin(timeSec * 1.4f + ff.phase) * 8.dp.toPx()
                val dy = cos(timeSec * 1.1f + ff.phase) * 6.dp.toPx()
                val glow = (0.35f + 0.65f * ((sin(timeSec * 3.1f + ff.phase) + 1f) * 0.5f))
                val center = Offset(ff.xFrac * w + dx, ff.yFrac * h + dy)
                drawCircle(
                    color = palette.accent.copy(alpha = glow * 0.30f),
                    radius = ff.radius * 3.2f,
                    center = center
                )
                drawCircle(
                    color = Color(0xFFE0F2FE).copy(alpha = glow),
                    radius = ff.radius * 0.90f,
                    center = center
                )
            }
        }

        // ONLY a single clean Back button at the top side (no other text or badges on animation)
        if (showBackButton) {
            Surface(
                onClick = onBackToChat,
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
    }
}

private fun DrawScope.drawSwayingTree(
    baseX: Float,
    baseY: Float,
    trunkHeight: Float,
    crownRadius: Float,
    swayOffset: Float,
    foliageColor: Color,
    highlightColor: Color
) {
    val topX = baseX + swayOffset * 0.45f
    val topY = baseY - trunkHeight
    drawLine(
        color = Color(0xFF151C2B),
        start = Offset(baseX, baseY + 5.dp.toPx()),
        end = Offset(topX, topY),
        strokeWidth = 6.dp.toPx(),
        cap = StrokeCap.Round
    )
    val c1 = Offset(topX + swayOffset * 0.7f, topY - crownRadius * 0.25f)
    val c2 = Offset(topX - crownRadius * 0.58f + swayOffset * 0.9f, topY + crownRadius * 0.15f)
    val c3 = Offset(topX + crownRadius * 0.58f + swayOffset, topY + crownRadius * 0.12f)

    drawCircle(color = foliageColor, radius = crownRadius, center = c1)
    drawCircle(color = foliageColor, radius = crownRadius * 0.78f, center = c2)
    drawCircle(color = foliageColor, radius = crownRadius * 0.76f, center = c3)
    drawCircle(
        color = highlightColor,
        radius = crownRadius * 0.55f,
        center = Offset(c1.x + 5.dp.toPx(), c1.y - 4.dp.toPx())
    )
}

private fun DrawScope.drawCementCanteenSeats(
    originX: Float,
    groundY: Float,
    rimAccent: Color
) {
    val concreteDark = Color(0xFF334155)
    val concreteLight = Color(0xFF64748B)
    val concreteSlab = Color(0xFF475569)

    // Cement Bench
    val benchW = 64.dp.toPx()
    val benchH = 8.dp.toPx()
    val benchTop = groundY - 24.dp.toPx()
    drawRect(
        color = concreteDark,
        topLeft = Offset(originX + 9.dp.toPx(), benchTop + benchH),
        size = Size(7.dp.toPx(), 16.dp.toPx())
    )
    drawRect(
        color = concreteDark,
        topLeft = Offset(originX + benchW - 16.dp.toPx(), benchTop + benchH),
        size = Size(7.dp.toPx(), 16.dp.toPx())
    )
    drawRoundRect(
        color = concreteSlab,
        topLeft = Offset(originX, benchTop),
        size = Size(benchW, benchH),
        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
    )
    drawLine(
        color = rimAccent.copy(alpha = 0.35f),
        start = Offset(originX + 2f, benchTop + 1f),
        end = Offset(originX + benchW - 2f, benchTop + 1f),
        strokeWidth = 1.2.dp.toPx()
    )

    // Canteen Cement Table + Stool beside Bench
    val tableX = originX + benchW + 12.dp.toPx()
    val tableW = 40.dp.toPx()
    val tableTop = groundY - 28.dp.toPx()
    drawRect(
        color = concreteDark,
        topLeft = Offset(tableX + tableW * 0.42f, tableTop + 7.dp.toPx()),
        size = Size(7.dp.toPx(), 21.dp.toPx())
    )
    drawRoundRect(
        color = concreteLight.copy(alpha = 0.85f),
        topLeft = Offset(tableX, tableTop),
        size = Size(tableW, 7.dp.toPx()),
        cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx())
    )

    val stoolX = tableX + tableW + 10.dp.toPx()
    val stoolTop = groundY - 15.dp.toPx()
    drawRect(
        color = concreteDark,
        topLeft = Offset(stoolX + 6.dp.toPx(), stoolTop + 5.dp.toPx()),
        size = Size(6.dp.toPx(), 10.dp.toPx())
    )
    drawRoundRect(
        color = concreteSlab,
        topLeft = Offset(stoolX, stoolTop),
        size = Size(18.dp.toPx(), 6.dp.toPx()),
        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
    )
}

/**
 * Full-page live theme-matched aurora, orbital light particles, and sonar wave background
 * spanning the entire Hub first page behind all content (distinct from NightPondStoryCanvas).
 */
@Composable
fun HubFullPageLiveBackground(modifier: Modifier = Modifier) {
    val palette = LocalPingPalette.current
    var phaseSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var lastMs = 0L
        while (true) {
            withFrameMillis { ms ->
                if (lastMs != 0L) {
                    phaseSec += ((ms - lastMs).coerceIn(0L, 64L)) / 1000f
                }
                lastMs = ms
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Ambient sweeping aurora glow clouds across upper, middle, and lower Hub canvas
        for (i in 0..2) {
            val driftX = w * (0.25f + i * 0.25f + 0.14f * sin(phaseSec * (0.45f + i * 0.12f) + i))
            val driftY = h * (0.18f + i * 0.32f + 0.07f * cos(phaseSec * (0.40f + i * 0.10f) + i * 1.5f))
            val radius = (w * 0.65f).coerceAtLeast(180f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (if (i % 2 == 0) palette.accent else palette.accentSecondary).copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    center = Offset(driftX, driftY),
                    radius = radius
                ),
                radius = radius,
                center = Offset(driftX, driftY)
            )
        }

        // Flowing Silk Aurora Ribbons spanning the entire screen height
        for (waveIdx in 0..5) {
            val path = Path()
            val baseY = h * (0.12f + waveIdx * 0.155f)
            val amp = (14f + (waveIdx % 3) * 6f).dp.toPx()
            val freq = 1.9f + (waveIdx % 3) * 0.6f
            val speed = 0.85f + waveIdx * 0.18f
            path.moveTo(0f, baseY)
            val steps = 32
            for (i in 0..steps) {
                val frac = i / steps.toFloat()
                val x = frac * w
                val y = baseY + sin(frac * freq * PI.toFloat() + phaseSec * speed + waveIdx * 1.1f) * amp
                path.lineTo(x, y)
            }
            drawPath(
                path = path,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        palette.accent.copy(alpha = 0.05f),
                        palette.accent.copy(alpha = 0.22f - (waveIdx % 3) * 0.04f),
                        palette.accentSecondary.copy(alpha = 0.20f - (waveIdx % 3) * 0.04f),
                        palette.accentSecondary.copy(alpha = 0.05f)
                    )
                ),
                style = Stroke(width = (2.4f - (waveIdx % 3) * 0.4f).dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // Gentle concentric sonar rings pulsing in lower & upper sky
        listOf(Offset(w * 0.82f, h * 0.28f), Offset(w * 0.22f, h * 0.74f)).forEachIndexed { idx, center ->
            val p = ((phaseSec * 0.34f + idx * 0.5f) % 1f)
            drawCircle(
                color = palette.accent.copy(alpha = (1f - p) * 0.20f),
                radius = 18.dp.toPx() + p * 78.dp.toPx(),
                center = center,
                style = Stroke(width = 1.4.dp.toPx())
            )
        }

        // Drifting glowing bokeh particles distributed across the entire Hub screen
        for (orb in 0..15) {
            val angle = phaseSec * (0.45f + (orb % 4) * 0.14f) + orb * 0.9f
            val ox = w * (((orb * 29 + 11) % 92 + 4) / 100f) + cos(angle) * 16.dp.toPx()
            val oy = h * (((orb * 37 + 7) % 92 + 4) / 100f) + sin(angle) * 14.dp.toPx()
            val rad = (2.2f + (orb % 3) * 1.3f).dp.toPx()
            val c = if (orb % 2 == 0) palette.accent else palette.accentSecondary
            drawCircle(
                color = c.copy(alpha = 0.22f),
                radius = rad * 2.2f,
                center = Offset(ox, oy)
            )
            drawCircle(
                color = Color(0xFFE0F2FE).copy(alpha = 0.45f),
                radius = rad * 0.75f,
                center = Offset(ox, oy)
            )
        }
    }
}

/**
 * Group Story Room launcher card (4-8 listeners outside 1:1 chat), letting the full-page
 * Hub animation breathe seamlessly underneath.
 */
@Composable
fun HubLiveAuroraBanner(
    strings: AppStrings,
    activeRoomsCount: Int,
    onCreateStoryRoom: () -> Unit,
    onJoinStoryRoom: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPingPalette.current

    CyberCard(
        isGlowing = true,
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("hub_live_aurora_card")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.accentSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = strings.storyRoomCardTitle,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = palette.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = CircleShape,
                                color = palette.accentSoft,
                                border = BorderStroke(1.dp, palette.borderStrong)
                            ) {
                                Text(
                                    text = strings.storyRoomCardBadge,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = palette.accent,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = strings.storyRoomCardSub,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = palette.inkMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (activeRoomsCount > 0) {
                    Surface(
                        shape = CircleShape,
                        color = OnlineGreen.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, OnlineGreen.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = OnlineGreen,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = "$activeRoomsCount",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = OnlineGreen
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = onCreateStoryRoom,
                    shape = RoundedCornerShape(14.dp),
                    color = palette.accent,
                    modifier = Modifier
                        .testTag("create_story_room_button")
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = DarkInkOnAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.size(5.dp))
                        Text(
                            text = strings.createStoryRoomBtn,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = DarkInkOnAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    onClick = onJoinStoryRoom,
                    shape = RoundedCornerShape(14.dp),
                    color = palette.bgDeep.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, palette.borderStrong),
                    modifier = Modifier
                        .testTag("join_story_room_button")
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.size(5.dp))
                        Text(
                            text = strings.joinStoryRoomBtn,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
