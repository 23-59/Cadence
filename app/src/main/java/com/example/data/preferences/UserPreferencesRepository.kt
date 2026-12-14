package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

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
    SOLID_CAPSULE("solid_capsule"),
    OUTLINE_FRAME("outline_frame"),
    GLOW_UNDERLINE("glow_underline"),
    WAVE_UNDERLINE("wave_underline"),
    HALO_GLOW("halo_glow"),
    ACCENT_INK("accent_ink");

    companion object {
        fun fromKey(key: String?): ReaderHighlightStyle =
            entries.firstOrNull { it.storageKey == key } ?: GLASS_PILL
    }
}

enum class GeminiModelOption(
    val storageKey: String,
    val modelId: String
) {
    GEMINI_2_5_FLASH("flash_2_5", "gemini-2.5-flash"),
    GEMINI_2_5_FLASH_LITE("flash_lite_2_5", "gemini-2.5-flash-lite"),
    GEMINI_2_5_PRO("pro_2_5", "gemini-2.5-pro"),
    GEMINI_2_0_FLASH("flash_2_0", "gemini-2.0-flash"),
    HYDROGEN("hydrogen", "gemini-4-hydrogen"),
    FLASH_LITE("flash_lite", "gemini-3.5-flash-lite");

    companion object {
        fun fromKey(key: String?): GeminiModelOption =
            entries.firstOrNull { it.storageKey == key } ?: GEMINI_2_5_FLASH
    }
}

object GeminiPipelineModels {
    const val TRANSCRIBE_PRIMARY = "gemini-3.5-transcribe"
    const val TRANSCRIBE_SECONDARY = "gemini-transcribe-1"
    const val FLASH_TTS = "gemini-3.8-flash-tts"
    val LATEST_FLASH_LITE: String = GeminiModelOption.FLASH_LITE.modelId
}

enum class GeminiTtsStyleOption(
    val storageKey: String,
    val promptCue: String
) {
    NATURAL("natural", ""),
    CALM("calm", "Speak calmly, softly, and steadily at a soothing audiobook pace: "),
    EXPRESSIVE("expressive", "Speak expressively with rich storytelling warmth and clarity: "),
    STUDY("study", "Speak crisply and clearly with deliberate pacing for study: ");

    companion object {
        fun fromKey(key: String?): GeminiTtsStyleOption =
            entries.firstOrNull { it.storageKey == key } ?: NATURAL
    }
}

data class GeminiTtsVoicePreset(
    val voiceName: String,
    val isWarmTone: Boolean
)

val GeminiFlashTtsVoices: List<GeminiTtsVoicePreset> = listOf(
    GeminiTtsVoicePreset("Kore", isWarmTone = false),
    GeminiTtsVoicePreset("Puck", isWarmTone = true),
    GeminiTtsVoicePreset("Aoede", isWarmTone = true),
    GeminiTtsVoicePreset("Charon", isWarmTone = false),
    GeminiTtsVoicePreset("Fenrir", isWarmTone = true),
    GeminiTtsVoicePreset("Zephyr", isWarmTone = false),
    GeminiTtsVoicePreset("Leda", isWarmTone = true),
    GeminiTtsVoicePreset("Orus", isWarmTone = false),
    GeminiTtsVoicePreset("Sulafat", isWarmTone = true),
    GeminiTtsVoicePreset("Achird", isWarmTone = true)
)

enum class CadenceHapticMode(val storageKey: String) {
    WORD_BY_WORD("word_by_word"),
    PHRASE_BEATS("phrase_beats"),
    OFF("off");

    companion object {
        fun fromKey(key: String?): CadenceHapticMode =
            entries.firstOrNull { it.storageKey == key } ?: WORD_BY_WORD
    }
}

data class CustomVoiceProfile(
    val id: String,
    val name: String,
    val enginePackage: String = "",
    val baseVoiceName: String = "",
    val pitch: Float = 1.0f,
    val speedMultiplier: Float = 1.0f
)

data class UserPreferences(
    val appThemePalette: AppThemePalette = AppThemePalette.LIQUID_SUNSET,
    val appAppearanceMode: AppAppearanceMode = AppAppearanceMode.DARK,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val themeMode: ReaderThemeMode = ReaderThemeMode.DEEP_NIGHT,
    val highlightTheme: ReaderHighlightTheme = ReaderHighlightTheme.THEME_SYNCED,
    val highlightStyle: ReaderHighlightStyle = ReaderHighlightStyle.GLASS_PILL,
    val highlightCornerRadiusDp: Float = DEFAULT_HIGHLIGHT_CORNER_RADIUS_DP,
    val activeWordScale: Float = DEFAULT_ACTIVE_WORD_SCALE,
    val customHighlightColorHex: String = DEFAULT_CUSTOM_HIGHLIGHT_HEX,
    val customHighlightTextColorHex: String? = null,
    val fontSizeSp: Float = 20f,
    val lineHeightMultiplier: Float = 1.65f,
    val playbackSpeed: Float = 1.0f,
    val autoScrollEnabled: Boolean = true,
    val cadenceHapticMode: CadenceHapticMode = CadenceHapticMode.WORD_BY_WORD,
    val insightsFirstTrackedAtMs: Long = 0L,
    val geminiApiKey: String = "",
    val geminiModel: GeminiModelOption = GeminiModelOption.GEMINI_2_5_FLASH,
    val useGeminiTts: Boolean = false,
    val geminiTtsVoiceName: String = DEFAULT_GEMINI_TTS_VOICE,
    val geminiTtsStyle: GeminiTtsStyleOption = GeminiTtsStyleOption.NATURAL,
    val ttsEnginePackage: String = "",
    val ttsVoiceName: String = "",
    val ttsPitch: Float = 1.0f,
    val activeCustomVoiceId: String? = null,
    val customVoices: List<CustomVoiceProfile> = emptyList(),
    val hasCompletedOnboarding: Boolean = false
) {
    val activeCustomVoice: CustomVoiceProfile?
        get() = activeCustomVoiceId?.let { id -> customVoices.firstOrNull { it.id == id } }

    companion object {
        const val DEFAULT_CUSTOM_HIGHLIGHT_HEX = "#FFB648"
        const val DEFAULT_HIGHLIGHT_CORNER_RADIUS_DP = 6f
        const val MIN_HIGHLIGHT_CORNER_RADIUS_DP = 0f
        const val MAX_HIGHLIGHT_CORNER_RADIUS_DP = 16f
        const val DEFAULT_ACTIVE_WORD_SCALE = 1.15f
        const val MIN_ACTIVE_WORD_SCALE = 1.0f
        const val MAX_ACTIVE_WORD_SCALE = 1.4f
        const val INSIGHTS_UNLOCK_DELAY_MS = 24L * 60L * 60L * 1000L
        const val DEFAULT_GEMINI_TTS_VOICE = "Kore"
    }
}

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val APP_THEME_PALETTE = stringPreferencesKey("app_theme_palette")
        val APP_APPEARANCE_MODE = stringPreferencesKey("app_appearance_mode")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val HIGHLIGHT_THEME = stringPreferencesKey("highlight_theme")
        val HIGHLIGHT_STYLE = stringPreferencesKey("highlight_style")
        val HIGHLIGHT_CORNER_RADIUS_DP = floatPreferencesKey("highlight_corner_radius_dp")
        val ACTIVE_WORD_SCALE = floatPreferencesKey("active_word_scale")
        val CUSTOM_HIGHLIGHT_COLOR_HEX = stringPreferencesKey("custom_highlight_color_hex")
        val CUSTOM_HIGHLIGHT_TEXT_COLOR_HEX = stringPreferencesKey("custom_highlight_text_color_hex")
        val FONT_SIZE_SP = floatPreferencesKey("font_size_sp")
        val LINE_HEIGHT = floatPreferencesKey("line_height_multiplier")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val AUTO_SCROLL = booleanPreferencesKey("auto_scroll_enabled")
        val CADENCE_HAPTIC_MODE = stringPreferencesKey("cadence_haptic_mode")
        val DEMO_INTRO_SEEDED = booleanPreferencesKey("demo_intro_seeded")
        val INSIGHTS_FIRST_TRACKED_AT_MS = longPreferencesKey("insights_first_tracked_at_ms")
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
        val USE_GEMINI_TTS = booleanPreferencesKey("use_gemini_tts")
        val GEMINI_TTS_VOICE_NAME = stringPreferencesKey("gemini_tts_voice_name")
        val GEMINI_TTS_STYLE = stringPreferencesKey("gemini_tts_style")
        val TTS_ENGINE_PACKAGE = stringPreferencesKey("tts_engine_package")
        val TTS_VOICE_NAME = stringPreferencesKey("tts_voice_name")
        val TTS_PITCH = floatPreferencesKey("tts_pitch")
        val ACTIVE_CUSTOM_VOICE_ID = stringPreferencesKey("active_custom_voice_id")
        val CUSTOM_VOICES_JSON = stringPreferencesKey("custom_voices_json")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }

    val preferencesFlow: Flow<UserPreferences> = context.cadenceDataStore.data.map { prefs ->
        val customVoices = parseCustomVoices(prefs[Keys.CUSTOM_VOICES_JSON])
        val activeCustomId = prefs[Keys.ACTIVE_CUSTOM_VOICE_ID]?.takeIf { id ->
            id.isNotBlank() && customVoices.any { it.id == id }
        }
        val rawGeminiVoice = prefs[Keys.GEMINI_TTS_VOICE_NAME]?.trim().orEmpty()
        val resolvedGeminiVoice = if (GeminiFlashTtsVoices.any { it.voiceName == rawGeminiVoice }) {
            rawGeminiVoice
        } else {
            UserPreferences.DEFAULT_GEMINI_TTS_VOICE
        }
        UserPreferences(
            appThemePalette = AppThemePalette.fromKey(prefs[Keys.APP_THEME_PALETTE]),
            appAppearanceMode = AppAppearanceMode.fromKey(prefs[Keys.APP_APPEARANCE_MODE]),
            appLanguage = AppLanguage.fromKey(prefs[Keys.APP_LANGUAGE]),
            themeMode = ReaderThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            highlightTheme = ReaderHighlightTheme.fromKey(prefs[Keys.HIGHLIGHT_THEME]),
            highlightStyle = ReaderHighlightStyle.fromKey(prefs[Keys.HIGHLIGHT_STYLE]),
            highlightCornerRadiusDp = (prefs[Keys.HIGHLIGHT_CORNER_RADIUS_DP]
                ?: UserPreferences.DEFAULT_HIGHLIGHT_CORNER_RADIUS_DP)
                .coerceIn(
                    UserPreferences.MIN_HIGHLIGHT_CORNER_RADIUS_DP,
                    UserPreferences.MAX_HIGHLIGHT_CORNER_RADIUS_DP
                ),
            activeWordScale = clampActiveWordScale(
                prefs[Keys.ACTIVE_WORD_SCALE] ?: UserPreferences.DEFAULT_ACTIVE_WORD_SCALE
            ),
            customHighlightColorHex = prefs[Keys.CUSTOM_HIGHLIGHT_COLOR_HEX]
                ?.takeIf { it.isNotBlank() }
                ?: UserPreferences.DEFAULT_CUSTOM_HIGHLIGHT_HEX,
            customHighlightTextColorHex = prefs[Keys.CUSTOM_HIGHLIGHT_TEXT_COLOR_HEX]
                ?.takeIf { it.isNotBlank() },
            fontSizeSp = (prefs[Keys.FONT_SIZE_SP] ?: 20f).coerceIn(16f, 28f),
            lineHeightMultiplier = (prefs[Keys.LINE_HEIGHT] ?: 1.65f).coerceIn(1.3f, 2.0f),
            playbackSpeed = snapToNarrationTempoPreset(prefs[Keys.PLAYBACK_SPEED] ?: 1.0f),
            autoScrollEnabled = prefs[Keys.AUTO_SCROLL] ?: true,
            cadenceHapticMode = CadenceHapticMode.fromKey(prefs[Keys.CADENCE_HAPTIC_MODE]),
            insightsFirstTrackedAtMs = prefs[Keys.INSIGHTS_FIRST_TRACKED_AT_MS] ?: 0L,
            geminiApiKey = prefs[Keys.GEMINI_API_KEY]?.trim().orEmpty(),
            geminiModel = GeminiModelOption.fromKey(prefs[Keys.GEMINI_MODEL]),
            useGeminiTts = prefs[Keys.USE_GEMINI_TTS] ?: false,
            geminiTtsVoiceName = resolvedGeminiVoice,
            geminiTtsStyle = GeminiTtsStyleOption.fromKey(prefs[Keys.GEMINI_TTS_STYLE]),
            ttsEnginePackage = prefs[Keys.TTS_ENGINE_PACKAGE]?.trim().orEmpty(),
            ttsVoiceName = prefs[Keys.TTS_VOICE_NAME]?.trim().orEmpty(),
            ttsPitch = (prefs[Keys.TTS_PITCH] ?: 1.0f).coerceIn(0.6f, 1.6f),
            activeCustomVoiceId = activeCustomId,
            customVoices = customVoices,
            hasCompletedOnboarding = prefs[Keys.ONBOARDING_COMPLETED] ?: false
        )
    }

    suspend fun ensureInsightsTrackingStartRecorded(nowMs: Long = System.currentTimeMillis()): Long {
        var resolved = 0L
        context.cadenceDataStore.edit { prefs ->
            val existing = prefs[Keys.INSIGHTS_FIRST_TRACKED_AT_MS] ?: 0L
            if (existing > 0L) {
                resolved = existing
            } else {
                prefs[Keys.INSIGHTS_FIRST_TRACKED_AT_MS] = nowMs
                resolved = nowMs
            }
        }
        return resolved
    }

    suspend fun isDemoIntroSeeded(): Boolean =
        context.cadenceDataStore.data.first()[Keys.DEMO_INTRO_SEEDED] == true

    suspend fun markDemoIntroSeeded() {
        context.cadenceDataStore.edit { it[Keys.DEMO_INTRO_SEEDED] = true }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.cadenceDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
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

    suspend fun setHighlightTheme(theme: ReaderHighlightTheme) {
        context.cadenceDataStore.edit { it[Keys.HIGHLIGHT_THEME] = theme.storageKey }
    }

    suspend fun setHighlightStyle(style: ReaderHighlightStyle) {
        context.cadenceDataStore.edit { it[Keys.HIGHLIGHT_STYLE] = style.storageKey }
    }

    suspend fun setHighlightCornerRadiusDp(radiusDp: Float) {
        val clamped = clampHighlightCornerRadiusDp(radiusDp)
        context.cadenceDataStore.edit { it[Keys.HIGHLIGHT_CORNER_RADIUS_DP] = clamped }
    }

    suspend fun setActiveWordScale(scale: Float) {
        val clamped = clampActiveWordScale(scale)
        context.cadenceDataStore.edit { it[Keys.ACTIVE_WORD_SCALE] = clamped }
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
        context.cadenceDataStore.edit { it[Keys.PLAYBACK_SPEED] = snapToNarrationTempoPreset(speed) }
    }

    suspend fun setAutoScrollEnabled(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.AUTO_SCROLL] = enabled }
    }

    suspend fun setCadenceHapticMode(mode: CadenceHapticMode) {
        context.cadenceDataStore.edit { it[Keys.CADENCE_HAPTIC_MODE] = mode.storageKey }
    }

    suspend fun setGeminiApiKey(apiKey: String) {
        val cleaned = apiKey.trim()
        context.cadenceDataStore.edit {
            if (cleaned.isEmpty()) {
                it.remove(Keys.GEMINI_API_KEY)
            } else {
                it[Keys.GEMINI_API_KEY] = cleaned
            }
        }
    }

    suspend fun setGeminiModel(model: GeminiModelOption) {
        context.cadenceDataStore.edit { it[Keys.GEMINI_MODEL] = model.storageKey }
    }

    suspend fun setUseGeminiTts(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.USE_GEMINI_TTS] = enabled }
    }

    suspend fun setGeminiTtsVoiceName(voiceName: String) {
        val cleaned = voiceName.trim()
        val resolved = if (GeminiFlashTtsVoices.any { it.voiceName == cleaned }) {
            cleaned
        } else {
            UserPreferences.DEFAULT_GEMINI_TTS_VOICE
        }
        context.cadenceDataStore.edit {
            it[Keys.GEMINI_TTS_VOICE_NAME] = resolved
            it[Keys.USE_GEMINI_TTS] = true
        }
    }

    suspend fun setGeminiTtsStyle(style: GeminiTtsStyleOption) {
        context.cadenceDataStore.edit {
            it[Keys.GEMINI_TTS_STYLE] = style.storageKey
            it[Keys.USE_GEMINI_TTS] = true
        }
    }

    suspend fun setTtsEnginePackage(enginePackage: String) {
        val cleaned = enginePackage.trim()
        context.cadenceDataStore.edit {
            val prevEngine = it[Keys.TTS_ENGINE_PACKAGE]?.trim().orEmpty()
            it[Keys.TTS_ENGINE_PACKAGE] = cleaned
            if (prevEngine != cleaned) {
                it.remove(Keys.TTS_VOICE_NAME)
            }
            it.remove(Keys.ACTIVE_CUSTOM_VOICE_ID)
        }
    }

    suspend fun selectSystemVoice(voiceName: String, enginePackage: String? = null) {
        context.cadenceDataStore.edit {
            if (enginePackage != null) {
                it[Keys.TTS_ENGINE_PACKAGE] = enginePackage.trim()
            }
            val cleaned = voiceName.trim()
            if (cleaned.isEmpty()) {
                it.remove(Keys.TTS_VOICE_NAME)
            } else {
                it[Keys.TTS_VOICE_NAME] = cleaned
            }
            it.remove(Keys.ACTIVE_CUSTOM_VOICE_ID)
        }
    }

    suspend fun setTtsPitch(pitch: Float) {
        context.cadenceDataStore.edit { it[Keys.TTS_PITCH] = pitch.coerceIn(0.6f, 1.6f) }
    }

    suspend fun selectCustomVoice(customVoiceId: String) {
        context.cadenceDataStore.edit {
            it[Keys.ACTIVE_CUSTOM_VOICE_ID] = customVoiceId
        }
    }

    suspend fun upsertCustomVoice(profile: CustomVoiceProfile, selectAfterSave: Boolean = true) {
        val cleanedName = profile.name.trim()
        if (cleanedName.isEmpty()) return
        val normalized = profile.copy(
            name = cleanedName,
            pitch = profile.pitch.coerceIn(0.6f, 1.6f),
            speedMultiplier = profile.speedMultiplier.coerceIn(0.7f, 1.4f)
        )
        context.cadenceDataStore.edit { prefs ->
            val current = parseCustomVoices(prefs[Keys.CUSTOM_VOICES_JSON]).toMutableList()
            val idx = current.indexOfFirst { it.id == normalized.id }
            if (idx >= 0) {
                current[idx] = normalized
            } else {
                current.add(normalized)
            }
            prefs[Keys.CUSTOM_VOICES_JSON] = encodeCustomVoices(current)
            if (selectAfterSave) {
                prefs[Keys.ACTIVE_CUSTOM_VOICE_ID] = normalized.id
            }
        }
    }

    suspend fun deleteCustomVoice(customVoiceId: String) {
        context.cadenceDataStore.edit { prefs ->
            val updated = parseCustomVoices(prefs[Keys.CUSTOM_VOICES_JSON])
                .filterNot { it.id == customVoiceId }
            prefs[Keys.CUSTOM_VOICES_JSON] = encodeCustomVoices(updated)
            if (prefs[Keys.ACTIVE_CUSTOM_VOICE_ID] == customVoiceId) {
                prefs.remove(Keys.ACTIVE_CUSTOM_VOICE_ID)
            }
        }
    }

    private fun parseCustomVoices(raw: String?): List<CustomVoiceProfile> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val name = obj.optString("name").trim()
                    if (id.isNotEmpty() && name.isNotEmpty()) {
                        add(
                            CustomVoiceProfile(
                                id = id,
                                name = name,
                                enginePackage = obj.optString("enginePackage").trim(),
                                baseVoiceName = obj.optString("baseVoiceName").trim(),
                                pitch = obj.optDouble("pitch", 1.0).toFloat().coerceIn(0.6f, 1.6f),
                                speedMultiplier = obj.optDouble("speedMultiplier", 1.0)
                                    .toFloat()
                                    .coerceIn(0.7f, 1.4f)
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeCustomVoices(voices: List<CustomVoiceProfile>): String {
        val array = JSONArray()
        voices.forEach { voice ->
            array.put(
                JSONObject().apply {
                    put("id", voice.id)
                    put("name", voice.name)
                    put("enginePackage", voice.enginePackage)
                    put("baseVoiceName", voice.baseVoiceName)
                    put("pitch", voice.pitch.toDouble())
                    put("speedMultiplier", voice.speedMultiplier.toDouble())
                }
            )
        }
        return array.toString()
    }
}

val NarrationTempoPresets = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)

fun snapToNarrationTempoPreset(speed: Float): Float {
    val clamped = speed.coerceIn(0.5f, 2.0f)
    return NarrationTempoPresets.minByOrNull { kotlin.math.abs(it - clamped) } ?: 1.0f
}

fun clampHighlightCornerRadiusDp(radiusDp: Float): Float =
    radiusDp.coerceIn(
        UserPreferences.MIN_HIGHLIGHT_CORNER_RADIUS_DP,
        UserPreferences.MAX_HIGHLIGHT_CORNER_RADIUS_DP
    )

fun clampActiveWordScale(scale: Float): Float {
    val clamped = scale.coerceIn(
        UserPreferences.MIN_ACTIVE_WORD_SCALE,
        UserPreferences.MAX_ACTIVE_WORD_SCALE
    )
    val snapped = kotlin.math.round(clamped * 20f) / 20f
    return snapped.coerceIn(
        UserPreferences.MIN_ACTIVE_WORD_SCALE,
        UserPreferences.MAX_ACTIVE_WORD_SCALE
    )
}

