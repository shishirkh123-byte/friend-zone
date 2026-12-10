package com.example.model

import androidx.compose.ui.graphics.Color

enum class PingTheme(val key: String) {
    CYAN("cyan"),
    CRIMSON("crimson"),
    EMERALD("emerald"),
    VIOLET("violet");

    companion object {
        fun fromKey(key: String?): PingTheme =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: CYAN
    }
}

data class PingThemePalette(
    val theme: PingTheme,
    val bgDeep: Color,
    val bgElevated: Color,
    val bgRadialTop: Color,
    val bgRadialBottom: Color,
    val shellGradTop: Color,
    val shellGradBottom: Color,
    val cardGradTop: Color,
    val cardGradBottom: Color,
    val accent: Color,
    val accentSecondary: Color,
    val accentSoft: Color,
    val borderSubtle: Color,
    val borderStrong: Color,
    val glowColor: Color,
    val glowSecondary: Color,
    val gridLine: Color,
    val inkPrimary: Color,
    val inkMuted: Color,
    val swatchStart: Color,
    val swatchEnd: Color
)

object PingPalettes {
    // Default signature theme: Magic Sky Blue Aurora
    val CyanPulse = PingThemePalette(
        theme = PingTheme.CYAN,
        bgDeep = Color(0xFF040B1C),
        bgElevated = Color(0xFF0A1936),
        bgRadialTop = Color(0xFF0F2D63),
        bgRadialBottom = Color(0xFF020612),
        shellGradTop = Color(0xE80D224A),
        shellGradBottom = Color(0xF5040B1C),
        cardGradTop = Color(0xB8132F63),
        cardGradBottom = Color(0xCC091838),
        accent = Color(0xFF38BDF8),
        accentSecondary = Color(0xFF3B82F6),
        accentSoft = Color(0x3038BDF8),
        borderSubtle = Color(0x477DD3FC),
        borderStrong = Color(0x9938BDF8),
        glowColor = Color(0x6138BDF8),
        glowSecondary = Color(0x523B82F6),
        gridLine = Color(0x0E7DD3FC),
        inkPrimary = Color(0xFFF0F9FF),
        inkMuted = Color(0xFF93C5FD),
        swatchStart = Color(0xFF38BDF8),
        swatchEnd = Color(0xFF2563EB)
    )

    // Royal Cobalt & Electric Indigo-Blue
    val VioletPrism = PingThemePalette(
        theme = PingTheme.VIOLET,
        bgDeep = Color(0xFF070A1F),
        bgElevated = Color(0xFF0F153B),
        bgRadialTop = Color(0xFF1D2466),
        bgRadialBottom = Color(0xFF040614),
        shellGradTop = Color(0xE8131A45),
        shellGradBottom = Color(0xF5070A1F),
        cardGradTop = Color(0xB81D2761),
        cardGradBottom = Color(0xCC0C1233),
        accent = Color(0xFF60A5FA),
        accentSecondary = Color(0xFF8B5CF6),
        accentSoft = Color(0x3060A5FA),
        borderSubtle = Color(0x4793C5FD),
        borderStrong = Color(0x9960A5FA),
        glowColor = Color(0x5E60A5FA),
        glowSecondary = Color(0x4F8B5CF6),
        gridLine = Color(0x0E93C5FD),
        inkPrimary = Color(0xFFF5F7FF),
        inkMuted = Color(0xFFA5B4FC),
        swatchStart = Color(0xFF60A5FA),
        swatchEnd = Color(0xFF8B5CF6)
    )

    // Aqua Glacier (Cyan-Sky Northern Lights)
    val EmeraldSignal = PingThemePalette(
        theme = PingTheme.EMERALD,
        bgDeep = Color(0xFF04141A),
        bgElevated = Color(0xFF08232D),
        bgRadialTop = Color(0xFF0D3B4A),
        bgRadialBottom = Color(0xFF020B0F),
        shellGradTop = Color(0xE8092936),
        shellGradBottom = Color(0xF504141A),
        cardGradTop = Color(0xB80E3847),
        cardGradBottom = Color(0xCC061C24),
        accent = Color(0xFF2DD4BF),
        accentSecondary = Color(0xFF38BDF8),
        accentSoft = Color(0x2E2DD4BF),
        borderSubtle = Color(0x455EEAD4),
        borderStrong = Color(0x942DD4BF),
        glowColor = Color(0x572DD4BF),
        glowSecondary = Color(0x4738BDF8),
        gridLine = Color(0x0D5EEAD4),
        inkPrimary = Color(0xFFF0FDFA),
        inkMuted = Color(0xFF99F6E4),
        swatchStart = Color(0xFF2DD4BF),
        swatchEnd = Color(0xFF38BDF8)
    )

    // Rose Aurora (Evening Twilight Pink-Amber)
    val CrimsonEmber = PingThemePalette(
        theme = PingTheme.CRIMSON,
        bgDeep = Color(0xFF140814),
        bgElevated = Color(0xFF230E22),
        bgRadialTop = Color(0xFF3D1333),
        bgRadialBottom = Color(0xFF0B040B),
        shellGradTop = Color(0xE8281026),
        shellGradBottom = Color(0xF5140814),
        cardGradTop = Color(0xBA3B1536),
        cardGradBottom = Color(0xCF1D0A1B),
        accent = Color(0xFFFB7185),
        accentSecondary = Color(0xFFC084FC),
        accentSoft = Color(0x2EFB7185),
        borderSubtle = Color(0x45FDA4AF),
        borderStrong = Color(0x8FFB7185),
        glowColor = Color(0x52FB7185),
        glowSecondary = Color(0x42C084FC),
        gridLine = Color(0x0CFDA4AF),
        inkPrimary = Color(0xFFFFF1F2),
        inkMuted = Color(0xFFFBCFE8),
        swatchStart = Color(0xFFFB7185),
        swatchEnd = Color(0xFFC084FC)
    )

    fun forTheme(theme: PingTheme): PingThemePalette = when (theme) {
        PingTheme.CYAN -> CyanPulse
        PingTheme.CRIMSON -> CrimsonEmber
        PingTheme.EMERALD -> EmeraldSignal
        PingTheme.VIOLET -> VioletPrism
    }
}
