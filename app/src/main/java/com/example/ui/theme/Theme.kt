package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.model.PingPalettes
import com.example.model.PingTheme

val LocalPingPalette = staticCompositionLocalOf { PingPalettes.CyanPulse }

@Composable
fun PingHandleTheme(
    selectedTheme: PingTheme = PingTheme.CYAN,
    content: @Composable () -> Unit
) {
    val target = PingPalettes.forTheme(selectedTheme)
    val animSpec = tween<Color>(durationMillis = 360)

    val bgDeep by animateColorAsState(target.bgDeep, animSpec, label = "bgDeep")
    val bgElevated by animateColorAsState(target.bgElevated, animSpec, label = "bgElevated")
    val bgRadialTop by animateColorAsState(target.bgRadialTop, animSpec, label = "bgRadialTop")
    val bgRadialBottom by animateColorAsState(target.bgRadialBottom, animSpec, label = "bgRadialBottom")
    val shellGradTop by animateColorAsState(target.shellGradTop, animSpec, label = "shellGradTop")
    val shellGradBottom by animateColorAsState(target.shellGradBottom, animSpec, label = "shellGradBottom")
    val cardGradTop by animateColorAsState(target.cardGradTop, animSpec, label = "cardGradTop")
    val cardGradBottom by animateColorAsState(target.cardGradBottom, animSpec, label = "cardGradBottom")
    val accent by animateColorAsState(target.accent, animSpec, label = "accent")
    val accentSecondary by animateColorAsState(target.accentSecondary, animSpec, label = "accentSecondary")
    val accentSoft by animateColorAsState(target.accentSoft, animSpec, label = "accentSoft")
    val borderSubtle by animateColorAsState(target.borderSubtle, animSpec, label = "borderSubtle")
    val borderStrong by animateColorAsState(target.borderStrong, animSpec, label = "borderStrong")
    val glowColor by animateColorAsState(target.glowColor, animSpec, label = "glowColor")
    val glowSecondary by animateColorAsState(target.glowSecondary, animSpec, label = "glowSecondary")
    val gridLine by animateColorAsState(target.gridLine, animSpec, label = "gridLine")
    val inkPrimary by animateColorAsState(target.inkPrimary, animSpec, label = "inkPrimary")
    val inkMuted by animateColorAsState(target.inkMuted, animSpec, label = "inkMuted")

    val animatedPalette = target.copy(
        bgDeep = bgDeep,
        bgElevated = bgElevated,
        bgRadialTop = bgRadialTop,
        bgRadialBottom = bgRadialBottom,
        shellGradTop = shellGradTop,
        shellGradBottom = shellGradBottom,
        cardGradTop = cardGradTop,
        cardGradBottom = cardGradBottom,
        accent = accent,
        accentSecondary = accentSecondary,
        accentSoft = accentSoft,
        borderSubtle = borderSubtle,
        borderStrong = borderStrong,
        glowColor = glowColor,
        glowSecondary = glowSecondary,
        gridLine = gridLine,
        inkPrimary = inkPrimary,
        inkMuted = inkMuted
    )

    val colorScheme = darkColorScheme(
        primary = animatedPalette.accent,
        onPrimary = DarkInkOnAccent,
        secondary = animatedPalette.accentSecondary,
        onSecondary = DarkInkOnAccent,
        background = animatedPalette.bgDeep,
        onBackground = animatedPalette.inkPrimary,
        surface = animatedPalette.bgElevated,
        onSurface = animatedPalette.inkPrimary,
        surfaceVariant = animatedPalette.cardGradTop,
        onSurfaceVariant = animatedPalette.inkMuted,
        outline = animatedPalette.borderSubtle,
        error = ErrorRose,
        onError = Color.White
    )

    CompositionLocalProvider(LocalPingPalette provides animatedPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
