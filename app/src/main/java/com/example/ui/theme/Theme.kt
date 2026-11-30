package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.AppThemePalette
import com.example.data.preferences.ReaderHighlightStyle
import com.example.data.preferences.ReaderHighlightTheme
import com.example.data.preferences.ReaderThemeMode
import com.example.data.preferences.UserPreferences
import java.util.Locale

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.SYSTEM }

val LocalAppThemeSpec = staticCompositionLocalOf {
    appThemeSpecFor(AppThemePalette.LIQUID_SUNSET, isDark = true)
}

val LocalIsDarkTheme = staticCompositionLocalOf { true }

val LocalIsPersianLocale = staticCompositionLocalOf { false }

val LocalActiveLocale = staticCompositionLocalOf<Locale> { Locale.US }

private fun buildDarkColorScheme(spec: AppThemeSpec) = darkColorScheme(
    primary = spec.primary,
    onPrimary = spec.onPrimary,
    primaryContainer = spec.primaryContainer,
    onPrimaryContainer = spec.onPrimaryContainer,
    secondary = spec.secondary,
    onSecondary = spec.onSecondary,
    secondaryContainer = spec.secondaryContainer,
    onSecondaryContainer = spec.onSecondaryContainer,
    tertiary = spec.tertiary,
    onTertiary = spec.onTertiary,
    tertiaryContainer = spec.tertiaryContainer,
    onTertiaryContainer = spec.onTertiaryContainer,
    background = spec.baseDark,
    onBackground = spec.textPrimary,
    surface = spec.surfaceDark,
    onSurface = spec.textPrimary,
    surfaceVariant = spec.container,
    onSurfaceVariant = spec.textSecondary,
    surfaceContainerLowest = spec.baseDark,
    surfaceContainerLow = spec.containerLow,
    surfaceContainer = spec.container,
    surfaceContainerHigh = spec.containerHigh,
    surfaceContainerHighest = spec.containerHighest,
    outline = GlassOutline,
    outlineVariant = GlassOutlineSubtle,
    error = SunsetError,
    onError = Color(0xFF3D0614),
    errorContainer = SunsetErrorContainer,
    onErrorContainer = SunsetOnErrorContainer
)

private fun buildLightColorScheme(spec: AppThemeSpec) = lightColorScheme(
    primary = spec.primary,
    onPrimary = spec.onPrimary,
    primaryContainer = spec.primaryContainer,
    onPrimaryContainer = spec.onPrimaryContainer,
    secondary = spec.secondary,
    onSecondary = spec.onSecondary,
    secondaryContainer = spec.secondaryContainer,
    onSecondaryContainer = spec.onSecondaryContainer,
    tertiary = spec.tertiary,
    onTertiary = spec.onTertiary,
    tertiaryContainer = spec.tertiaryContainer,
    onTertiaryContainer = spec.onTertiaryContainer,
    background = spec.baseDark,
    onBackground = spec.textPrimary,
    surface = spec.surfaceDark,
    onSurface = spec.textPrimary,
    surfaceVariant = spec.container,
    onSurfaceVariant = spec.textSecondary,
    surfaceContainerLowest = spec.baseDark,
    surfaceContainerLow = spec.containerLow,
    surfaceContainer = spec.container,
    surfaceContainerHigh = spec.containerHigh,
    surfaceContainerHighest = spec.containerHighest,
    outline = spec.innerBorder,
    outlineVariant = spec.dividerColor,
    error = Color(0xFFC81E3A),
    onError = Color.White,
    errorContainer = Color(0xFFFFE4E8),
    onErrorContainer = Color(0xFF590717)
)

private val CadenceShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

data class HighlightPaletteTokens(
    val pillFill: Color,
    val pillAccent: Color,
    val activeWordInk: Color,
    val selectionFill: Color,
    val selectionBorder: Color,
    val selectionText: Color,
    val savedFill: Color
)

fun resolveHighlightPaletteTokens(
    highlightTheme: ReaderHighlightTheme,
    isDarkReader: Boolean,
    themeSpec: AppThemeSpec,
    highlightStyle: ReaderHighlightStyle = ReaderHighlightStyle.GLASS_PILL,
    customHighlightColorHex: String = UserPreferences.DEFAULT_CUSTOM_HIGHLIGHT_HEX,
    customHighlightTextColorHex: String? = null
): HighlightPaletteTokens {
    val darkSpec = if (themeSpec.isDark) themeSpec else appThemeSpecFor(themeSpec.palette, isDark = true)
    val lightSpec = if (!themeSpec.isDark) themeSpec else appThemeSpecFor(themeSpec.palette, isDark = false)

    val hasExplicitCustomText = highlightTheme == ReaderHighlightTheme.CUSTOM &&
        parseHexColorOrNull(customHighlightTextColorHex) != null

    val (accent, activeText) = when (highlightTheme) {
        ReaderHighlightTheme.THEME_SYNCED -> if (isDarkReader) {
            darkSpec.secondary to SunsetReaderActiveWord
        } else {
            lightSpec.primary to lightSpec.primary
        }

        ReaderHighlightTheme.SOLAR_AMBER -> if (isDarkReader) {
            Color(0xFFFFB648) to Color(0xFFFFF4D6)
        } else {
            Color(0xFFD97706) to Color(0xFF78350F)
        }

        ReaderHighlightTheme.AURORA_CYAN -> if (isDarkReader) {
            Color(0xFF38BDF8) to Color(0xFFE6F9FF)
        } else {
            Color(0xFF0284C7) to Color(0xFF0C4A6E)
        }

        ReaderHighlightTheme.ROSE_QUARTZ -> if (isDarkReader) {
            Color(0xFFF472B6) to Color(0xFFFFE8F4)
        } else {
            Color(0xFFDB2777) to Color(0xFF831843)
        }

        ReaderHighlightTheme.EMERALD_MINT -> if (isDarkReader) {
            Color(0xFF2DD4BF) to Color(0xFFE0FFF9)
        } else {
            Color(0xFF059669) to Color(0xFF064E3B)
        }

        ReaderHighlightTheme.VIOLET_PULSE -> if (isDarkReader) {
            Color(0xFFC084FC) to Color(0xFFF3E8FF)
        } else {
            Color(0xFF7C3AED) to Color(0xFF4C1D95)
        }

        ReaderHighlightTheme.CUSTOM -> {
            val customAccent = parseHexColorOrNull(customHighlightColorHex) ?: Color(0xFFFFB648)
            val customInk = parseHexColorOrNull(customHighlightTextColorHex)
                ?: deriveAutoContrastInk(customAccent, isDarkReader)
            customAccent to customInk
        }
    }

    val fillAlpha = when (highlightStyle) {
        ReaderHighlightStyle.SOLID_CAPSULE -> 0.92f
        ReaderHighlightStyle.SOFT_MARKER -> if (isDarkReader) 0.34f else 0.24f
        ReaderHighlightStyle.HALO_GLOW -> if (isDarkReader) 0.42f else 0.30f
        ReaderHighlightStyle.OUTLINE_FRAME,
        ReaderHighlightStyle.ACCENT_INK -> 0f
        else -> if (isDarkReader) 0.26f else 0.17f
    }

    val baseFillColor = if (highlightTheme == ReaderHighlightTheme.THEME_SYNCED && isDarkReader) {
        darkSpec.primary
    } else {
        accent
    }

    val activeInk = when {
        hasExplicitCustomText -> activeText
        highlightStyle == ReaderHighlightStyle.SOLID_CAPSULE -> {
            if (baseFillColor.luminance() > 0.50f) Color(0xFF141018) else Color(0xFFFCFBFF)
        }
        highlightStyle == ReaderHighlightStyle.ACCENT_INK ||
            highlightStyle == ReaderHighlightStyle.GLOW_UNDERLINE ||
            highlightStyle == ReaderHighlightStyle.WAVE_UNDERLINE ||
            highlightStyle == ReaderHighlightStyle.OUTLINE_FRAME -> accent
        else -> activeText
    }

    return HighlightPaletteTokens(
        pillFill = baseFillColor.copy(alpha = fillAlpha),
        pillAccent = accent,
        activeWordInk = activeInk,
        selectionFill = accent.copy(alpha = if (isDarkReader) 0.32f else 0.22f),
        selectionBorder = accent.copy(alpha = if (isDarkReader) 0.85f else 0.72f),
        selectionText = activeText,
        savedFill = accent.copy(alpha = if (isDarkReader) 0.16f else 0.12f)
    )
}

fun highlightThemeSwatchColors(
    highlightTheme: ReaderHighlightTheme,
    isDark: Boolean,
    themeSpec: AppThemeSpec,
    customHighlightColorHex: String = UserPreferences.DEFAULT_CUSTOM_HIGHLIGHT_HEX,
    customHighlightTextColorHex: String? = null
): Pair<Color, Color> {
    val tokens = resolveHighlightPaletteTokens(
        highlightTheme = highlightTheme,
        isDarkReader = isDark,
        themeSpec = themeSpec,
        customHighlightColorHex = customHighlightColorHex,
        customHighlightTextColorHex = customHighlightTextColorHex
    )
    return tokens.pillAccent to tokens.activeWordInk
}

data class ReaderVisualColors(
    val background: Color,
    val proseColor: Color,
    val spokenProseColor: Color,
    val activePillColor: Color,
    val activePillAccent: Color,
    val activeWordColor: Color,
    val selectionFillColor: Color,
    val selectionBorderColor: Color,
    val selectionTextColor: Color,
    val savedHighlightFillColor: Color,
    val highlightTheme: ReaderHighlightTheme,
    val highlightStyle: ReaderHighlightStyle,
    val highlightCornerRadiusDp: Float,
    val activeWordScale: Float,
    val deckBackground: Color,
    val deckBorder: Color,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val aiAccent: Color,
    val meshIntensity: Float,
    val isDark: Boolean
)

fun readerVisualColorsFor(
    mode: ReaderThemeMode,
    themeSpec: AppThemeSpec = appThemeSpecFor(AppThemePalette.LIQUID_SUNSET, isDark = true),
    highlightTheme: ReaderHighlightTheme = ReaderHighlightTheme.THEME_SYNCED,
    highlightStyle: ReaderHighlightStyle = ReaderHighlightStyle.GLASS_PILL,
    highlightCornerRadiusDp: Float = UserPreferences.DEFAULT_HIGHLIGHT_CORNER_RADIUS_DP,
    activeWordScale: Float = UserPreferences.DEFAULT_ACTIVE_WORD_SCALE,
    customHighlightColorHex: String = UserPreferences.DEFAULT_CUSTOM_HIGHLIGHT_HEX,
    customHighlightTextColorHex: String? = null
): ReaderVisualColors {
    val darkSpec = if (themeSpec.isDark) themeSpec else appThemeSpecFor(themeSpec.palette, isDark = true)
    val lightSpec = if (!themeSpec.isDark) themeSpec else appThemeSpecFor(themeSpec.palette, isDark = false)
    val isDarkSurface = mode == ReaderThemeMode.DEEP_NIGHT
    val highlightTokens = resolveHighlightPaletteTokens(
        highlightTheme = highlightTheme,
        isDarkReader = isDarkSurface,
        themeSpec = themeSpec,
        highlightStyle = highlightStyle,
        customHighlightColorHex = customHighlightColorHex,
        customHighlightTextColorHex = customHighlightTextColorHex
    )

    return when (mode) {
        ReaderThemeMode.DEEP_NIGHT -> ReaderVisualColors(
            background = darkSpec.baseDark,
            proseColor = SunsetReaderInk,
            spokenProseColor = darkSpec.textSecondary.copy(alpha = 0.72f),
            activePillColor = highlightTokens.pillFill,
            activePillAccent = highlightTokens.pillAccent,
            activeWordColor = highlightTokens.activeWordInk,
            selectionFillColor = highlightTokens.selectionFill,
            selectionBorderColor = highlightTokens.selectionBorder,
            selectionTextColor = highlightTokens.selectionText,
            savedHighlightFillColor = highlightTokens.savedFill,
            highlightTheme = highlightTheme,
            highlightStyle = highlightStyle,
            highlightCornerRadiusDp = highlightCornerRadiusDp,
            activeWordScale = activeWordScale,
            deckBackground = darkSpec.glassChromeTint.copy(alpha = 0.85f),
            deckBorder = GlassBorderTop,
            primaryAccent = darkSpec.primary,
            secondaryAccent = darkSpec.secondary,
            aiAccent = darkSpec.tertiary,
            meshIntensity = 0.56f,
            isDark = true
        )
        ReaderThemeMode.VIBRANT_LIGHT -> ReaderVisualColors(
            background = PearlReaderBg,
            proseColor = PearlReaderInk,
            spokenProseColor = PearlReaderSpoken,
            activePillColor = highlightTokens.pillFill,
            activePillAccent = highlightTokens.pillAccent,
            activeWordColor = highlightTokens.activeWordInk,
            selectionFillColor = highlightTokens.selectionFill,
            selectionBorderColor = highlightTokens.selectionBorder,
            selectionTextColor = highlightTokens.selectionText,
            savedHighlightFillColor = highlightTokens.savedFill,
            highlightTheme = highlightTheme,
            highlightStyle = highlightStyle,
            highlightCornerRadiusDp = highlightCornerRadiusDp,
            activeWordScale = activeWordScale,
            deckBackground = PearlReaderDeck,
            deckBorder = Color(0x38F43F8E),
            primaryAccent = lightSpec.primary,
            secondaryAccent = lightSpec.secondary,
            aiAccent = lightSpec.tertiary,
            meshIntensity = 0.22f,
            isDark = false
        )
        ReaderThemeMode.WARM_PAPER -> ReaderVisualColors(
            background = ParchmentReaderBg,
            proseColor = ParchmentReaderInk,
            spokenProseColor = ParchmentReaderSpoken,
            activePillColor = highlightTokens.pillFill,
            activePillAccent = highlightTokens.pillAccent,
            activeWordColor = highlightTokens.activeWordInk,
            selectionFillColor = highlightTokens.selectionFill,
            selectionBorderColor = highlightTokens.selectionBorder,
            selectionTextColor = highlightTokens.selectionText,
            savedHighlightFillColor = highlightTokens.savedFill,
            highlightTheme = highlightTheme,
            highlightStyle = highlightStyle,
            highlightCornerRadiusDp = highlightCornerRadiusDp,
            activeWordScale = activeWordScale,
            deckBackground = ParchmentReaderDeck,
            deckBorder = Color(0x38EA580C),
            primaryAccent = Color(0xFFEA580C),
            secondaryAccent = Color(0xFFD97706),
            aiAccent = Color(0xFF9D174D),
            meshIntensity = 0.18f,
            isDark = false
        )
    }
}

@Composable
fun CadenceTheme(
    themePalette: AppThemePalette = AppThemePalette.LIQUID_SUNSET,
    isDark: Boolean = true,
    isPersian: Boolean = false,
    content: @Composable () -> Unit
) {
    val themeSpec = appThemeSpecFor(themePalette, isDark = isDark)
    CompositionLocalProvider(
        LocalAppThemeSpec provides themeSpec,
        LocalIsDarkTheme provides isDark,
        LocalIsPersianLocale provides isPersian
    ) {
        MaterialTheme(
            colorScheme = if (isDark) buildDarkColorScheme(themeSpec) else buildLightColorScheme(themeSpec),
            typography = if (isPersian) PersianCadenceTypography else CadenceTypography,
            shapes = CadenceShapes,
            content = content
        )
    }
}
