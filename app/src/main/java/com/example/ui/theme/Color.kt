package com.example.ui.theme

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import com.example.R
import com.example.data.preferences.AppThemePalette

// Default Liquid Sunset Glass Foundation (used as baseline fallback tokens)
val SunsetBaseDark = Color(0xFF100714)
val SunsetSurfaceDark = Color(0xFF170B1D)
val SunsetContainerLow = Color(0xFF1E1025)
val SunsetContainer = Color(0xFF26142E)
val SunsetContainerHigh = Color(0xFF311A3B)
val SunsetContainerHighest = Color(0xFF3E224A)

// Living Mesh Orbs — Coral, Rose, Amber, Twilight Orchid
val MeshCoral = Color(0xFFFF6B6B)
val MeshRose = Color(0xFFF43F8E)
val MeshAmber = Color(0xFFFFB04F)
val MeshOrchid = Color(0xFFA855F7)

// Primary Brand Accents (Liquid Coral-Amber)
val SunsetCoral = Color(0xFFFF7A5C)
val SunsetOnPrimary = Color(0xFF280B04)
val SunsetPrimaryContainer = Color(0xFF471A26)
val SunsetOnPrimaryContainer = Color(0xFFFFD8CC)

// Secondary Accent (Warm Liquid Amber)
val SunsetAmber = Color(0xFFFFB65C)
val SunsetOnSecondary = Color(0xFF2A1602)
val SunsetSecondaryContainer = Color(0xFF432710)
val SunsetOnSecondaryContainer = Color(0xFFFFE5C2)

// Tertiary Accent (Rose-Orchid Gemini Spark)
val SunsetRoseAi = Color(0xFFF472B6)
val SunsetOnTertiary = Color(0xFF2B071C)
val SunsetTertiaryContainer = Color(0xFF3E1635)
val SunsetOnTertiaryContainer = Color(0xFFFFD6EE)

// High-Contrast Crisp Ink on Frosted Dark Glass
val SunsetTextPrimary = Color(0xFFFFF8F5)
val SunsetTextSecondary = Color(0xFFD6BFD0)
val SunsetTextMuted = Color(0xFF9F869A)

// Glass Borders & Rim Highlights
val GlassBorderTop = Color(0x57FFFFFF)
val GlassBorderBottom = Color(0x12FFFFFF)
val GlassSurfaceTint = Color(0x1CFFF1F5)
val GlassSurfaceStrong = Color(0x28FFF1F5)
val GlassOutline = Color(0x38FFD6E5)
val GlassOutlineSubtle = Color(0x20FFD6E5)

// Status Colors
val SunsetError = Color(0xFFFF758F)
val SunsetErrorContainer = Color(0xFF4A1224)
val SunsetOnErrorContainer = Color(0xFFFFD6DF)

// Compatibility aliases used across components
val AmberPrimary = SunsetAmber
val TealSecondary = SunsetCoral
val AuroraTertiary = SunsetRoseAi

// Reader Surface Palettes (3 Bespoke Glass & Paper Modes)
// 1. Dark Glass (Base palette derived dynamically from active AppThemeSpec)
val SunsetReaderBg = Color(0xFF100714)
val SunsetReaderDeck = Color(0xD81D0F24)
val SunsetReaderInk = Color(0xFFFFF6F2)
val SunsetReaderSpoken = Color(0xFFB39AB0)
val SunsetReaderPill = Color(0x45FF7A5C)
val SunsetReaderPillAccent = Color(0xFFFFB04F)
val SunsetReaderActiveWord = Color(0xFFFFF1D6)

// 2. Frosted Pearl (Airy Daylight Glass with soft rose-peach aura)
val PearlReaderBg = Color(0xFFFDF6F2)
val PearlReaderDeck = Color(0xE8FFF8F5)
val PearlReaderInk = Color(0xFF231320)
val PearlReaderSpoken = Color(0xFF8C7284)
val PearlReaderPill = Color(0x2EF43F8E)
val PearlReaderPillAccent = Color(0xFFF43F8E)
val PearlReaderActiveWord = Color(0xFF9D174D)

// 3. Warm Parchment (Candlelight Amber Folio)
val ParchmentReaderBg = Color(0xFFF8EEDC)
val ParchmentReaderDeck = Color(0xEBFAEDDA)
val ParchmentReaderInk = Color(0xFF2E1E12)
val ParchmentReaderSpoken = Color(0xFF8B705A)
val ParchmentReaderPill = Color(0x36EA580C)
val ParchmentReaderPillAccent = Color(0xFFEA580C)
val ParchmentReaderActiveWord = Color(0xFF9A3412)

@Immutable
data class AppThemeSpec(
    val palette: AppThemePalette,
    val isDark: Boolean,
    val baseDark: Color,
    val surfaceDark: Color,
    val containerLow: Color,
    val container: Color,
    val containerHigh: Color,
    val containerHighest: Color,
    val glassCardTint: Color,
    val glassElevatedTint: Color,
    val glassNavTint: Color,
    val glassMiniPlayerTint: Color,
    val glassChromeTint: Color,
    val glassPillTint: Color,
    val sheetBg: Color,
    val dialogBg: Color,
    val meshOrb1: Color,
    val meshOrb2: Color,
    val meshOrb3: Color,
    val meshOrb4: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiary: Color,
    val onTertiary: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val innerSurface: Color,
    val innerBorder: Color,
    val dividerColor: Color,
    val meshIntensity: Float
)

fun appThemeSpecFor(
    palette: AppThemePalette,
    isDark: Boolean = true
): AppThemeSpec = if (isDark) darkThemeSpecFor(palette) else lightThemeSpecFor(palette)

private fun darkThemeSpecFor(palette: AppThemePalette): AppThemeSpec = when (palette) {
    AppThemePalette.LIQUID_SUNSET -> AppThemeSpec(
        palette = palette,
        isDark = true,
        baseDark = Color(0xFF100714),
        surfaceDark = Color(0xFF170B1D),
        containerLow = Color(0xFF1E1025),
        container = Color(0xFF26142E),
        containerHigh = Color(0xFF311A3B),
        containerHighest = Color(0xFF3E224A),
        glassCardTint = Color(0xFF23102D),
        glassElevatedTint = Color(0xFF281234),
        glassNavTint = Color(0xFF1D0C26),
        glassMiniPlayerTint = Color(0xFF261132),
        glassChromeTint = Color(0xFF220E2D),
        glassPillTint = Color(0xFF30143A),
        sheetBg = Color(0xF21D0E26),
        dialogBg = Color(0xF5210F2B),
        meshOrb1 = Color(0xFFFF6B6B),
        meshOrb2 = Color(0xFFF43F8E),
        meshOrb3 = Color(0xFFFFB04F),
        meshOrb4 = Color(0xFFA855F7),
        primary = Color(0xFFFF7A5C),
        onPrimary = Color(0xFF280B04),
        primaryContainer = Color(0xFF471A26),
        onPrimaryContainer = Color(0xFFFFD8CC),
        secondary = Color(0xFFFFB65C),
        onSecondary = Color(0xFF2A1602),
        secondaryContainer = Color(0xFF432710),
        onSecondaryContainer = Color(0xFFFFE5C2),
        tertiary = Color(0xFFF472B6),
        onTertiary = Color(0xFF2B071C),
        tertiaryContainer = Color(0xFF3E1635),
        onTertiaryContainer = Color(0xFFFFD6EE),
        textPrimary = Color(0xFFFFF8F5),
        textSecondary = Color(0xFFD6BFD0),
        innerSurface = Color(0x12FFFFFF),
        innerBorder = Color(0x21FFFFFF),
        dividerColor = Color(0x1AFFFFFF),
        meshIntensity = 1.0f
    )

    AppThemePalette.AURORA_MINT -> AppThemeSpec(
        palette = palette,
        isDark = true,
        baseDark = Color(0xFF051317),
        surfaceDark = Color(0xFF091B21),
        containerLow = Color(0xFF0D232A),
        container = Color(0xFF122D35),
        containerHigh = Color(0xFF193B45),
        containerHighest = Color(0xFF224B57),
        glassCardTint = Color(0xFF0C232A),
        glassElevatedTint = Color(0xFF102B33),
        glassNavTint = Color(0xFF081C22),
        glassMiniPlayerTint = Color(0xFF0E2730),
        glassChromeTint = Color(0xFF0A2027),
        glassPillTint = Color(0xFF13333C),
        sheetBg = Color(0xF20A1E24),
        dialogBg = Color(0xF50C2229),
        meshOrb1 = Color(0xFF2DD4BF),
        meshOrb2 = Color(0xFF38BDF8),
        meshOrb3 = Color(0xFF34D399),
        meshOrb4 = Color(0xFF6366F1),
        primary = Color(0xFF2DD4BF),
        onPrimary = Color(0xFF022621),
        primaryContainer = Color(0xFF0F3D37),
        onPrimaryContainer = Color(0xFFC4FFF5),
        secondary = Color(0xFF38BDF8),
        onSecondary = Color(0xFF042233),
        secondaryContainer = Color(0xFF10374D),
        onSecondaryContainer = Color(0xFFCDEEFF),
        tertiary = Color(0xFF818CF8),
        onTertiary = Color(0xFF10133D),
        tertiaryContainer = Color(0xFF22275C),
        onTertiaryContainer = Color(0xFFE0E4FF),
        textPrimary = Color(0xFFF4FCFD),
        textSecondary = Color(0xFFBDD6D9),
        innerSurface = Color(0x12FFFFFF),
        innerBorder = Color(0x21FFFFFF),
        dividerColor = Color(0x1AFFFFFF),
        meshIntensity = 1.0f
    )

    AppThemePalette.MIDNIGHT_OCEAN -> AppThemeSpec(
        palette = palette,
        isDark = true,
        baseDark = Color(0xFF060C1C),
        surfaceDark = Color(0xFF0B142B),
        containerLow = Color(0xFF101B38),
        container = Color(0xFF152345),
        containerHigh = Color(0xFF1C2E59),
        containerHighest = Color(0xFF253C70),
        glassCardTint = Color(0xFF0F1B38),
        glassElevatedTint = Color(0xFF132245),
        glassNavTint = Color(0xFF0A142B),
        glassMiniPlayerTint = Color(0xFF111F40),
        glassChromeTint = Color(0xFF0C1833),
        glassPillTint = Color(0xFF172852),
        sheetBg = Color(0xF20B152E),
        dialogBg = Color(0xF50E1936),
        meshOrb1 = Color(0xFF38BDF8),
        meshOrb2 = Color(0xFF3B82F6),
        meshOrb3 = Color(0xFF22D3EE),
        meshOrb4 = Color(0xFF8B5CF6),
        primary = Color(0xFF38BDF8),
        onPrimary = Color(0xFF042033),
        primaryContainer = Color(0xFF103554),
        onPrimaryContainer = Color(0xFFCCEFFF),
        secondary = Color(0xFF67E8F9),
        onSecondary = Color(0xFF03262B),
        secondaryContainer = Color(0xFF0E3C47),
        onSecondaryContainer = Color(0xFFD1FAFF),
        tertiary = Color(0xFFA78BFA),
        onTertiary = Color(0xFF1D0D3D),
        tertiaryContainer = Color(0xFF301E5E),
        onTertiaryContainer = Color(0xFFEBE3FF),
        textPrimary = Color(0xFFF5F8FF),
        textSecondary = Color(0xFFC2CEE8),
        innerSurface = Color(0x12FFFFFF),
        innerBorder = Color(0x21FFFFFF),
        dividerColor = Color(0x1AFFFFFF),
        meshIntensity = 1.0f
    )

    AppThemePalette.VELVET_ORCHID -> AppThemeSpec(
        palette = palette,
        isDark = true,
        baseDark = Color(0xFF11071E),
        surfaceDark = Color(0xFF190B2B),
        containerLow = Color(0xFF211038),
        container = Color(0xFF2A1545),
        containerHigh = Color(0xFF361C57),
        containerHighest = Color(0xFF45266E),
        glassCardTint = Color(0xFF22103A),
        glassElevatedTint = Color(0xFF291445),
        glassNavTint = Color(0xFF1A0B2E),
        glassMiniPlayerTint = Color(0xFF25123F),
        glassChromeTint = Color(0xFF1E0D36),
        glassPillTint = Color(0xFF321854),
        sheetBg = Color(0xF21B0C30),
        dialogBg = Color(0xF5200F38),
        meshOrb1 = Color(0xFFC084FC),
        meshOrb2 = Color(0xFFEC4899),
        meshOrb3 = Color(0xFFFB7185),
        meshOrb4 = Color(0xFF7C3AED),
        primary = Color(0xFFC084FC),
        onPrimary = Color(0xFF23063D),
        primaryContainer = Color(0xFF3B155E),
        onPrimaryContainer = Color(0xFFF0DBFF),
        secondary = Color(0xFFF472B6),
        onSecondary = Color(0xFF360621),
        secondaryContainer = Color(0xFF521337),
        onSecondaryContainer = Color(0xFFFFD9EE),
        tertiary = Color(0xFFFDA4AF),
        onTertiary = Color(0xFF380911),
        tertiaryContainer = Color(0xFF571622),
        onTertiaryContainer = Color(0xFFFFDCE0),
        textPrimary = Color(0xFFFAF5FF),
        textSecondary = Color(0xFFD6C2E6),
        innerSurface = Color(0x12FFFFFF),
        innerBorder = Color(0x21FFFFFF),
        dividerColor = Color(0x1AFFFFFF),
        meshIntensity = 1.0f
    )

    AppThemePalette.GOLDEN_AMBER -> AppThemeSpec(
        palette = palette,
        isDark = true,
        baseDark = Color(0xFF140C05),
        surfaceDark = Color(0xFF1D1208),
        containerLow = Color(0xFF26180C),
        container = Color(0xFF301F10),
        containerHigh = Color(0xFF3D2815),
        containerHighest = Color(0xFF4D331B),
        glassCardTint = Color(0xFF28180C),
        glassElevatedTint = Color(0xFF301D0E),
        glassNavTint = Color(0xFF1F1309),
        glassMiniPlayerTint = Color(0xFF2B1A0D),
        glassChromeTint = Color(0xFF24150A),
        glassPillTint = Color(0xFF382210),
        sheetBg = Color(0xF2211409),
        dialogBg = Color(0xF526170B),
        meshOrb1 = Color(0xFFF59E0B),
        meshOrb2 = Color(0xFFEA580C),
        meshOrb3 = Color(0xFFFCD34D),
        meshOrb4 = Color(0xFFE11D48),
        primary = Color(0xFFFBBF24),
        onPrimary = Color(0xFF2E1B00),
        primaryContainer = Color(0xFF4D3107),
        onPrimaryContainer = Color(0xFFFFEBC2),
        secondary = Color(0xFFFB923C),
        onSecondary = Color(0xFF301302),
        secondaryContainer = Color(0xFF4F2409),
        onSecondaryContainer = Color(0xFFFFDEC7),
        tertiary = Color(0xFFFB7185),
        onTertiary = Color(0xFF33060E),
        tertiaryContainer = Color(0xFF52121E),
        onTertiaryContainer = Color(0xFFFFD9DF),
        textPrimary = Color(0xFFFFFAF2),
        textSecondary = Color(0xFFE0CCB8),
        innerSurface = Color(0x12FFFFFF),
        innerBorder = Color(0x21FFFFFF),
        dividerColor = Color(0x1AFFFFFF),
        meshIntensity = 1.0f
    )
}

private fun lightThemeSpecFor(palette: AppThemePalette): AppThemeSpec = when (palette) {
    AppThemePalette.LIQUID_SUNSET -> AppThemeSpec(
        palette = palette,
        isDark = false,
        baseDark = Color(0xFFFFF4EF),
        surfaceDark = Color(0xFFFFFAF7),
        containerLow = Color(0xFFFFF2EC),
        container = Color(0xFFFEEAE1),
        containerHigh = Color(0xFFFCDFD4),
        containerHighest = Color(0xFFF8D2C4),
        glassCardTint = Color(0xFFFFF9F6),
        glassElevatedTint = Color(0xFFFFFCFA),
        glassNavTint = Color(0xFFFFF8F4),
        glassMiniPlayerTint = Color(0xFFFFFAF7),
        glassChromeTint = Color(0xFFFFF9F6),
        glassPillTint = Color(0xFFFFFAF7),
        sheetBg = Color(0xFAFFF6F2),
        dialogBg = Color(0xFCFFF8F5),
        meshOrb1 = Color(0xFFFF8F7A),
        meshOrb2 = Color(0xFFF472B6),
        meshOrb3 = Color(0xFFFFC371),
        meshOrb4 = Color(0xFFC084FC),
        primary = Color(0xFFD94A2E),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFFDDD3),
        onPrimaryContainer = Color(0xFF471207),
        secondary = Color(0xFFC26408),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFFFE5C7),
        onSecondaryContainer = Color(0xFF3D1E00),
        tertiary = Color(0xFFBE185D),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFFD9EA),
        onTertiaryContainer = Color(0xFF450620),
        textPrimary = Color(0xFF23111F),
        textSecondary = Color(0xFF614459),
        innerSurface = Color(0x0C23111F),
        innerBorder = Color(0x1D23111F),
        dividerColor = Color(0x1A23111F),
        meshIntensity = 0.56f
    )

    AppThemePalette.AURORA_MINT -> AppThemeSpec(
        palette = palette,
        isDark = false,
        baseDark = Color(0xFFEDF9F7),
        surfaceDark = Color(0xFFF6FCFB),
        containerLow = Color(0xFFECF8F6),
        container = Color(0xFFE0F2EF),
        containerHigh = Color(0xFFD2ECE8),
        containerHighest = Color(0xFFC2E4DF),
        glassCardTint = Color(0xFFF7FDFC),
        glassElevatedTint = Color(0xFFFBFEFE),
        glassNavTint = Color(0xFFF5FCFB),
        glassMiniPlayerTint = Color(0xFFF8FDFC),
        glassChromeTint = Color(0xFFF7FDFC),
        glassPillTint = Color(0xFFF8FDFC),
        sheetBg = Color(0xFAF2FAF9),
        dialogBg = Color(0xFCF5FCFB),
        meshOrb1 = Color(0xFF5EEAD4),
        meshOrb2 = Color(0xFF7DD3FC),
        meshOrb3 = Color(0xFF6EE7B7),
        meshOrb4 = Color(0xFFA5B4FC),
        primary = Color(0xFF0D8275),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFCCFBF1),
        onPrimaryContainer = Color(0xFF04302B),
        secondary = Color(0xFF0277B5),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFD5EFFF),
        onSecondaryContainer = Color(0xFF052B42),
        tertiary = Color(0xFF4F46E5),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFE2E5FF),
        onTertiaryContainer = Color(0xFF191552),
        textPrimary = Color(0xFF0B2228),
        textSecondary = Color(0xFF3E5E66),
        innerSurface = Color(0x0B0B2228),
        innerBorder = Color(0x1C0B2228),
        dividerColor = Color(0x180B2228),
        meshIntensity = 0.56f
    )

    AppThemePalette.MIDNIGHT_OCEAN -> AppThemeSpec(
        palette = palette,
        isDark = false,
        baseDark = Color(0xFFEEF4FF),
        surfaceDark = Color(0xFFF7FAFF),
        containerLow = Color(0xFFEEF4FF),
        container = Color(0xFFE2ECFF),
        containerHigh = Color(0xFFD4E3FF),
        containerHighest = Color(0xFFC4D7FC),
        glassCardTint = Color(0xFFF8FAFF),
        glassElevatedTint = Color(0xFFFCFDFF),
        glassNavTint = Color(0xFFF5F9FF),
        glassMiniPlayerTint = Color(0xFFF8FAFF),
        glassChromeTint = Color(0xFFF8FAFF),
        glassPillTint = Color(0xFFF8FAFF),
        sheetBg = Color(0xFAF2F6FF),
        dialogBg = Color(0xFCF6F9FF),
        meshOrb1 = Color(0xFF7DD3FC),
        meshOrb2 = Color(0xFF60A5FA),
        meshOrb3 = Color(0xFF67E8F9),
        meshOrb4 = Color(0xFFA78BFA),
        primary = Color(0xFF0369A1),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFD3EFFF),
        onPrimaryContainer = Color(0xFF04273D),
        secondary = Color(0xFF0E7490),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFD2F5FF),
        onSecondaryContainer = Color(0xFF052D38),
        tertiary = Color(0xFF6D28D9),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFEDE4FF),
        onTertiaryContainer = Color(0xFF280C54),
        textPrimary = Color(0xFF0D1B36),
        textSecondary = Color(0xFF425478),
        innerSurface = Color(0x0B0D1B36),
        innerBorder = Color(0x1C0D1B36),
        dividerColor = Color(0x180D1B36),
        meshIntensity = 0.56f
    )

    AppThemePalette.VELVET_ORCHID -> AppThemeSpec(
        palette = palette,
        isDark = false,
        baseDark = Color(0xFFF7F0FF),
        surfaceDark = Color(0xFFFCF8FF),
        containerLow = Color(0xFFF6EEFF),
        container = Color(0xFFEDE0FC),
        containerHigh = Color(0xFFE3D0FA),
        containerHighest = Color(0xFFD6BCF7),
        glassCardTint = Color(0xFFFCF8FF),
        glassElevatedTint = Color(0xFFFEFCFF),
        glassNavTint = Color(0xFFFAF5FF),
        glassMiniPlayerTint = Color(0xFFFCF8FF),
        glassChromeTint = Color(0xFFFCF8FF),
        glassPillTint = Color(0xFFFCF8FF),
        sheetBg = Color(0xFAF8F2FF),
        dialogBg = Color(0xFCFAF6FF),
        meshOrb1 = Color(0xFFD8B4FE),
        meshOrb2 = Color(0xFFF472B6),
        meshOrb3 = Color(0xFFFDA4AF),
        meshOrb4 = Color(0xFFA78BFA),
        primary = Color(0xFF7E22CE),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFF1E0FF),
        onPrimaryContainer = Color(0xFF330857),
        secondary = Color(0xFFBE185D),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFFFDAE9),
        onSecondaryContainer = Color(0xFF470620),
        tertiary = Color(0xFFC81E4C),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFFDCE4),
        onTertiaryContainer = Color(0xFF4A071A),
        textPrimary = Color(0xFF210E36),
        textSecondary = Color(0xFF5A4273),
        innerSurface = Color(0x0B210E36),
        innerBorder = Color(0x1C210E36),
        dividerColor = Color(0x18210E36),
        meshIntensity = 0.56f
    )

    AppThemePalette.GOLDEN_AMBER -> AppThemeSpec(
        palette = palette,
        isDark = false,
        baseDark = Color(0xFFFFF7EA),
        surfaceDark = Color(0xFFFFFCF5),
        containerLow = Color(0xFFFFF5E6),
        container = Color(0xFFFAEAD4),
        containerHigh = Color(0xFFF4DEC0),
        containerHighest = Color(0xFFECD0AA),
        glassCardTint = Color(0xFFFFFCF6),
        glassElevatedTint = Color(0xFFFFFEFA),
        glassNavTint = Color(0xFFFFFAF0),
        glassMiniPlayerTint = Color(0xFFFFFCF6),
        glassChromeTint = Color(0xFFFFFCF6),
        glassPillTint = Color(0xFFFFFCF6),
        sheetBg = Color(0xFAFFF8EC),
        dialogBg = Color(0xFCFFFAF2),
        meshOrb1 = Color(0xFFFCD34D),
        meshOrb2 = Color(0xFFFB923C),
        meshOrb3 = Color(0xFFFDE68A),
        meshOrb4 = Color(0xFFFB7185),
        primary = Color(0xFFB45309),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFFE8C2),
        onPrimaryContainer = Color(0xFF3B1900),
        secondary = Color(0xFFC2410C),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFFFDFCE),
        onSecondaryContainer = Color(0xFF421200),
        tertiary = Color(0xFFBE123C),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFFD9E1),
        onTertiaryContainer = Color(0xFF450414),
        textPrimary = Color(0xFF281809),
        textSecondary = Color(0xFF694F35),
        innerSurface = Color(0x0C281809),
        innerBorder = Color(0x1D281809),
        dividerColor = Color(0x1A281809),
        meshIntensity = 0.56f
    )
}

data class CoverPalette(
    val name: String,
    @param:StringRes val nameRes: Int,
    val primaryHex: Long,
    val secondaryHex: Long
) {
    val primaryColor: Color get() = Color(primaryHex)
    val secondaryColor: Color get() = Color(secondaryHex)
}

val AtelierCoverPalettes = listOf(
    CoverPalette("Coral Dusk", R.string.cover_palette_coral_dusk, 0xFFFF6B6BL, 0xFF3E1636L),
    CoverPalette("Velvet Rose", R.string.cover_palette_velvet_rose, 0xFFF43F8EL, 0xFF2E1033L),
    CoverPalette("Liquid Amber", R.string.cover_palette_liquid_amber, 0xFFFFB04FL, 0xFF3D1C22L),
    CoverPalette("Twilight Orchid", R.string.cover_palette_twilight_orchid, 0xFFA855F7L, 0xFF1F123BL),
    CoverPalette("Peach Horizon", R.string.cover_palette_peach_horizon, 0xFFFB923CL, 0xFF471929L),
    CoverPalette("Aurora Lagoon", R.string.cover_palette_aurora_lagoon, 0xFF38BDF8L, 0xFF1A1438L)
)

fun parseHexColor(hex: Long, fallback: Color = SunsetCoral): Color {
    return if (hex == 0L) fallback else Color(hex)
}

fun normalizeHexColorOrNull(raw: String?): String? {
    val cleaned = raw?.trim()?.removePrefix("#")?.uppercase() ?: return null
    if (cleaned.length != 6 && cleaned.length != 8) return null
    if (!cleaned.all { it in '0'..'9' || it in 'A'..'F' }) return null
    val rgb = if (cleaned.length == 8) cleaned.substring(2) else cleaned
    return "#$rgb"
}

fun parseHexColorOrNull(hex: String?): Color? {
    val normalized = normalizeHexColorOrNull(hex) ?: return null
    val rgb = normalized.removePrefix("#").toLongOrNull(16) ?: return null
    return Color(0xFF000000L or rgb)
}

fun colorToHexString(color: Color): String {
    val argb = color.toArgb()
    val rgb = argb and 0x00FFFFFF
    return String.format("#%06X", rgb)
}

fun deriveAutoContrastInk(accent: Color, isDarkReader: Boolean): Color {
    return if (isDarkReader) {
        lerp(accent, Color.White, 0.84f)
    } else {
        lerp(accent, Color(0xFF141018), 0.56f)
    }
}
