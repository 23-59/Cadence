package com.example

import com.example.data.preferences.AppLanguage
import com.example.ui.components.formatDurationMs
import com.example.ui.components.formatFileSize
import com.example.ui.components.formatInsightDuration
import com.example.ui.components.formatLineSpacing
import com.example.ui.components.formatLocalizedNumber
import com.example.ui.components.formatPlaybackSpeed
import com.example.ui.components.formatSecondsCountdown
import com.example.ui.components.formatWordCount
import com.example.util.resolveLocale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

class LocalizationAndFormatTest {

    @Test
    fun formatters_adaptNumeralsAndUnitsForPersianLocale() {
        val faLocale = Locale.forLanguageTag("fa")
        assertEquals("1:05", formatDurationMs(65_000L, Locale.US))
        assertEquals("۱:۰۵", formatDurationMs(65_000L, faLocale))

        assertEquals("0:45", formatSecondsCountdown(45, Locale.US))
        assertEquals("۰:۴۵", formatSecondsCountdown(45, faLocale))

        assertEquals("1.5x", formatPlaybackSpeed(1.5f, Locale.US))
        val faSpeed = formatPlaybackSpeed(1.5f, faLocale)
        assertTrue(faSpeed.contains("×"))
        assertTrue(faSpeed.contains("۱"))

        assertEquals("1.65x", formatLineSpacing(1.65f, Locale.US))
        val faSpacing = formatLineSpacing(1.65f, faLocale)
        assertTrue(faSpacing.contains("×"))
        assertTrue(faSpacing.contains("۱"))

        assertEquals("5 KB", formatFileSize(5120L, isPersian = false, locale = Locale.US))
        assertEquals("۵ کیلوبایت", formatFileSize(5120L, isPersian = true, locale = faLocale))

        assertEquals("2m 5s", formatInsightDuration(125_000L, isPersian = false, locale = Locale.US))
        assertEquals("۲د ۵ث", formatInsightDuration(125_000L, isPersian = true, locale = faLocale))

        assertEquals("1,250", formatWordCount(1250, Locale.US))
        assertTrue(formatLocalizedNumber(42, faLocale).contains("۴۲"))
    }

    @Test
    fun appLanguage_resolveLocale_returnsExpectedLanguageCodes() {
        assertEquals("en", AppLanguage.ENGLISH.resolveLocale(null).language)
        assertEquals("fa", AppLanguage.PERSIAN.resolveLocale(null).language)
    }

    @Test
    fun stringsXml_hasCompleteEnglishToPersianParityWithoutDuplicatesOrEmptyValues() {
        val enFile = resolveResourceFile("src/main/res/values/strings.xml")
        val faFile = resolveResourceFile("src/main/res/values-fa/strings.xml")

        val enEntries = parseStringEntries(enFile)
        val faEntries = parseStringEntries(faFile)

        assertTrue("Expected >400 English strings", enEntries.size > 400)
        assertEquals("Missing Persian translations", enEntries.keys - faEntries.keys, emptySet<String>())
        assertEquals("Unexpected extra Persian keys", faEntries.keys - enEntries.keys, emptySet<String>())

        val emptyFa = faEntries.filterValues { it.isBlank() }.keys
        assertTrue("Found blank Persian translations: $emptyFa", emptyFa.isEmpty())
        assertEquals("Cadence", enEntries["app_name"])
        assertEquals("کدنس", faEntries["app_name"])

        val atmosphereAndApiKeys = listOf(
            "theme_picker_title",
            "theme_picker_subtitle",
            "appearance_section_title",
            "appearance_mode_dark",
            "appearance_mode_light",
            "appearance_mode_system",
            "palette_liquid_sunset_name",
            "palette_aurora_mint_name",
            "palette_midnight_ocean_name",
            "palette_velvet_orchid_name",
            "palette_golden_amber_name",
            "ai_settings_overline",
            "ai_settings_title",
            "ai_settings_subtitle",
            "ai_api_key_label",
            "ai_api_key_save",
            "ai_api_key_paste",
            "ai_api_key_clear_action",
            "ai_api_key_configure_cta",
            "ai_test_connection",
            "ai_model_section_title",
            "ai_model_flash_2_5_name",
            "ai_model_flash_2_5_short",
            "ai_model_flash_2_5_tier",
            "ai_model_flash_2_5_desc",
            "ai_model_flash_lite_2_5_name",
            "ai_model_flash_lite_2_5_short",
            "ai_model_flash_lite_2_5_tier",
            "ai_model_flash_lite_2_5_desc",
            "ai_model_pro_2_5_name",
            "ai_model_pro_2_5_short",
            "ai_model_pro_2_5_tier",
            "ai_model_pro_2_5_desc",
            "ai_model_flash_2_0_name",
            "ai_model_flash_2_0_short",
            "ai_model_flash_2_0_tier",
            "ai_model_flash_2_0_desc",
            "ai_model_hydrogen_name",
            "ai_model_flash_lite_name",
            "gemini_error_high_demand",
            "library_gemini_setup_desc",
            "library_gemini_connect_title",
            "library_gemini_connect_hint",
            "library_gemini_key_placeholder"
        )
        val forbiddenEnglishTokens = listOf(
            "API",
            "OCR",
            "Atmosphere",
            "Gemini 4 Hydrogen",
            "Flash-Lite",
            "Gemini 2.5",
            "Gemini 2.0",
            "high demand"
        )
        val persianRegex = Regex("[\\u0600-\\u06FF]")
        atmosphereAndApiKeys.forEach { key ->
            val value = faEntries[key].orEmpty()
            assertTrue("Expected Persian characters in '$key': $value", persianRegex.containsMatchIn(value))
            forbiddenEnglishTokens.forEach { token ->
                assertFalse(
                    "Found untranslated token '$token' in Persian '$key': $value",
                    value.contains(token, ignoreCase = true)
                )
            }
        }
    }

    private fun resolveResourceFile(relativePath: String): File {
        val direct = File(relativePath)
        if (direct.exists()) return direct
        val fromRoot = File("app", relativePath)
        if (fromRoot.exists()) return fromRoot
        error("Could not locate $relativePath from ${File(".").absolutePath}")
    }

    private fun parseStringEntries(file: File): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val map = LinkedHashMap<String, String>()
        for (i in 0 until nodes.length) {
            val node = nodes.item(i)
            val name = node.attributes?.getNamedItem("name")?.nodeValue ?: continue
            assertFalse("Duplicate string key '$name' in ${file.path}", map.containsKey(name))
            map[name] = node.textContent.orEmpty()
        }
        return map
    }
}
