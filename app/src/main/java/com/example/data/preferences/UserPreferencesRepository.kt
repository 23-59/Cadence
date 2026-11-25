package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.cadenceDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cadence_preferences"
)

enum class AppThemePalette(val storageKey: String, val displayName: String, val subtitle: String) {
    LIQUID_SUNSET("liquid_sunset", "Liquid Sunset", "Coral, velvet rose & warm amber"),
    AURORA_MINT("aurora_mint", "Aurora Mint", "Emerald teal, cyan mist & indigo"),
    MIDNIGHT_OCEAN("midnight_ocean", "Midnight Ocean", "Electric cobalt, cerulean & violet"),
    VELVET_ORCHID("velvet_orchid", "Velvet Orchid", "Royal violet, magenta & rose gold"),
    GOLDEN_AMBER("golden_amber", "Golden Amber", "Warm honey, copper & crimson");

    companion object {
        fun fromKey(key: String?): AppThemePalette =
            entries.firstOrNull { it.storageKey == key } ?: LIQUID_SUNSET
    }
}

enum class AppLanguage(val storageKey: String, val languageTag: String?) {
    SYSTEM("system", null),
    ENGLISH("en", "en"),
    PERSIAN("fa", "fa");

    companion object {
        fun fromKey(key: String?): AppLanguage =
            entries.firstOrNull { it.storageKey == key } ?: SYSTEM
    }
}

enum class AppAppearanceMode(val storageKey: String) {
    DARK("dark"),
    LIGHT("light"),
    SYSTEM("system");

    companion object {
        fun fromKey(key: String?): AppAppearanceMode =
            entries.firstOrNull { it.storageKey == key } ?: DARK
    }
}

enum class ReaderThemeMode(val storageKey: String) {
    DEEP_NIGHT("deep_night"),
    VIBRANT_LIGHT("vibrant_light"),
    WARM_PAPER("warm_paper");

    companion object {
        fun fromKey(key: String?): ReaderThemeMode =
            entries.firstOrNull { it.storageKey == key } ?: DEEP_NIGHT
    }
}

enum class ReaderFontStyle(val storageKey: String) {
    SERIF("serif"),
    SANS("sans");

    companion object {
        fun fromKey(key: String?): ReaderFontStyle =
            entries.firstOrNull { it.storageKey == key } ?: SERIF
    }
}

enum class ReaderHighlightTheme(val storageKey: String) {
    THEME_SYNCED("theme_synced"),
    SOLAR_AMBER("solar_amber"),
    AURORA_CYAN("aurora_cyan"),
    ROSE_QUARTZ("rose_quartz"),
    EMERALD_MINT("emerald_mint"),
    VIOLET_PULSE("violet_pulse"),
    CUSTOM("custom");

    companion object {
        fun fromKey(key: String?): ReaderHighlightTheme =
            entries.firstOrNull { it.storageKey == key } ?: THEME_SYNCED
    }
}

enum class ReaderHighlightStyle(val storageKey: String) {
    GLASS_PILL("glass_pill"),
    SOFT_MARKER("soft_marker"),
    GLOW_UNDERLINE("glow_underline"),
    ACCENT_INK("accent_ink");

    companion object {
        fun fromKey(key: String?): ReaderHighlightStyle =
            entries.firstOrNull { it.storageKey == key } ?: GLASS_PILL
    }
}

data class UserPreferences(
    val appThemePalette: AppThemePalette = AppThemePalette.LIQUID_SUNSET,
    val appAppearanceMode: AppAppearanceMode = AppAppearanceMode.DARK,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val themeMode: ReaderThemeMode = ReaderThemeMode.DEEP_NIGHT,
    val fontStyle: ReaderFontStyle = ReaderFontStyle.SERIF,
    val highlightTheme: ReaderHighlightTheme = ReaderHighlightTheme.THEME_SYNCED,
    val highlightStyle: ReaderHighlightStyle = ReaderHighlightStyle.GLASS_PILL,
    val customHighlightColorHex: String = DEFAULT_CUSTOM_HIGHLIGHT_HEX,
    val customHighlightTextColorHex: String? = null,
    val fontSizeSp: Float = 20f,
    val lineHeightMultiplier: Float = 1.65f,
    val playbackSpeed: Float = 1.0f,
    val autoScrollEnabled: Boolean = true
) {
    companion object {
        const val DEFAULT_CUSTOM_HIGHLIGHT_HEX = "#FFB648"
    }
}

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val APP_THEME_PALETTE = stringPreferencesKey("app_theme_palette")
        val APP_APPEARANCE_MODE = stringPreferencesKey("app_appearance_mode")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FONT_STYLE = stringPreferencesKey("font_style")
        val HIGHLIGHT_THEME = stringPreferencesKey("highlight_theme")
        val HIGHLIGHT_STYLE = stringPreferencesKey("highlight_style")
        val CUSTOM_HIGHLIGHT_COLOR_HEX = stringPreferencesKey("custom_highlight_color_hex")
        val CUSTOM_HIGHLIGHT_TEXT_COLOR_HEX = stringPreferencesKey("custom_highlight_text_color_hex")
        val FONT_SIZE_SP = floatPreferencesKey("font_size_sp")
        val LINE_HEIGHT = floatPreferencesKey("line_height_multiplier")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val AUTO_SCROLL = booleanPreferencesKey("auto_scroll_enabled")
        val DEMO_INTRO_SEEDED = booleanPreferencesKey("demo_intro_seeded")
    }

    val preferencesFlow: Flow<UserPreferences> = context.cadenceDataStore.data.map { prefs ->
        UserPreferences(
            appThemePalette = AppThemePalette.fromKey(prefs[Keys.APP_THEME_PALETTE]),
            appAppearanceMode = AppAppearanceMode.fromKey(prefs[Keys.APP_APPEARANCE_MODE]),
            appLanguage = AppLanguage.fromKey(prefs[Keys.APP_LANGUAGE]),
            themeMode = ReaderThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            fontStyle = ReaderFontStyle.fromKey(prefs[Keys.FONT_STYLE]),
            highlightTheme = ReaderHighlightTheme.fromKey(prefs[Keys.HIGHLIGHT_THEME]),
            highlightStyle = ReaderHighlightStyle.fromKey(prefs[Keys.HIGHLIGHT_STYLE]),
            customHighlightColorHex = prefs[Keys.CUSTOM_HIGHLIGHT_COLOR_HEX]
                ?.takeIf { it.isNotBlank() }
                ?: UserPreferences.DEFAULT_CUSTOM_HIGHLIGHT_HEX,
            customHighlightTextColorHex = prefs[Keys.CUSTOM_HIGHLIGHT_TEXT_COLOR_HEX]
                ?.takeIf { it.isNotBlank() },
            fontSizeSp = (prefs[Keys.FONT_SIZE_SP] ?: 20f).coerceIn(16f, 28f),
            lineHeightMultiplier = (prefs[Keys.LINE_HEIGHT] ?: 1.65f).coerceIn(1.3f, 2.0f),
            playbackSpeed = (prefs[Keys.PLAYBACK_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
            autoScrollEnabled = prefs[Keys.AUTO_SCROLL] ?: true
        )
    }

    suspend fun isDemoIntroSeeded(): Boolean =
        context.cadenceDataStore.data.first()[Keys.DEMO_INTRO_SEEDED] == true

    suspend fun markDemoIntroSeeded() {
        context.cadenceDataStore.edit { it[Keys.DEMO_INTRO_SEEDED] = true }
    }

    suspend fun setAppThemePalette(palette: AppThemePalette) {
        context.cadenceDataStore.edit { it[Keys.APP_THEME_PALETTE] = palette.storageKey }
    }

    suspend fun setAppAppearanceMode(mode: AppAppearanceMode) {
        context.cadenceDataStore.edit { it[Keys.APP_APPEARANCE_MODE] = mode.storageKey }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.cadenceDataStore.edit { it[Keys.APP_LANGUAGE] = language.storageKey }
    }

    suspend fun setThemeMode(mode: ReaderThemeMode) {
        context.cadenceDataStore.edit { it[Keys.THEME_MODE] = mode.storageKey }
    }

    suspend fun setFontStyle(style: ReaderFontStyle) {
        context.cadenceDataStore.edit { it[Keys.FONT_STYLE] = style.storageKey }
    }

    suspend fun setHighlightTheme(theme: ReaderHighlightTheme) {
        context.cadenceDataStore.edit { it[Keys.HIGHLIGHT_THEME] = theme.storageKey }
    }

    suspend fun setHighlightStyle(style: ReaderHighlightStyle) {
        context.cadenceDataStore.edit { it[Keys.HIGHLIGHT_STYLE] = style.storageKey }
    }

    suspend fun setCustomHighlightColorHex(hex: String, activateCustomTheme: Boolean = true) {
        val cleaned = hex.trim()
        if (cleaned.isEmpty()) return
        context.cadenceDataStore.edit {
            it[Keys.CUSTOM_HIGHLIGHT_COLOR_HEX] = cleaned
            if (activateCustomTheme) {
                it[Keys.HIGHLIGHT_THEME] = ReaderHighlightTheme.CUSTOM.storageKey
            }
        }
    }

    suspend fun setCustomHighlightTextColorHex(hex: String?, activateCustomTheme: Boolean = true) {
        val cleaned = hex?.trim()?.takeIf { it.isNotEmpty() }
        context.cadenceDataStore.edit {
            if (cleaned == null) {
                it.remove(Keys.CUSTOM_HIGHLIGHT_TEXT_COLOR_HEX)
            } else {
                it[Keys.CUSTOM_HIGHLIGHT_TEXT_COLOR_HEX] = cleaned
            }
            if (activateCustomTheme) {
                it[Keys.HIGHLIGHT_THEME] = ReaderHighlightTheme.CUSTOM.storageKey
            }
        }
    }

    suspend fun setFontSizeSp(sizeSp: Float) {
        context.cadenceDataStore.edit { it[Keys.FONT_SIZE_SP] = sizeSp.coerceIn(16f, 28f) }
    }

    suspend fun setLineHeightMultiplier(multiplier: Float) {
        context.cadenceDataStore.edit { it[Keys.LINE_HEIGHT] = multiplier.coerceIn(1.3f, 2.0f) }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.cadenceDataStore.edit { it[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setAutoScrollEnabled(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.AUTO_SCROLL] = enabled }
    }
}
