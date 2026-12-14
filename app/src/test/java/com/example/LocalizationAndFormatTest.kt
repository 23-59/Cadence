package com.example

import com.example.data.preferences.AppLanguage
import com.example.data.preferences.ReaderHighlightStyle
import com.example.ui.components.formatDurationMs
import com.example.ui.components.formatFileSize
import com.example.ui.components.formatInsightDuration
import com.example.ui.components.formatLineSpacing
import com.example.ui.components.formatLocalizedNumber
import com.example.ui.components.formatPlaybackSpeed
import com.example.ui.components.formatSecondsCountdown
import com.example.ui.components.formatSyncOffsetSeconds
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

        assertEquals("0.0s", formatSyncOffsetSeconds(0L, Locale.US))
        assertEquals("+0.5s", formatSyncOffsetSeconds(500L, Locale.US))
        assertEquals("-1.2s", formatSyncOffsetSeconds(-1200L, Locale.US))
        val faOffset = formatSyncOffsetSeconds(500L, faLocale)
        assertTrue(faOffset.contains("+"))
        assertTrue(faOffset.contains("۰"))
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
        val highlightStyleKeys = listOf(
            "highlight_style_pill",
            "highlight_style_marker",
            "highlight_style_solid",
            "highlight_style_outline",
            "highlight_style_underline",
            "highlight_style_wave",
            "highlight_style_halo",
            "highlight_style_ink",
            "highlight_corner_radius_title",
            "highlight_corner_radius_dp",
            "highlight_active_word_size_title"
        )
        highlightStyleKeys.forEach { key ->
            val value = faEntries[key].orEmpty()
            assertTrue("Expected Persian characters in '$key': $value", persianRegex.containsMatchIn(value))
        }

        val audioSyncKeys = listOf(
            "audio_sync_button_label",
            "audio_sync_button_cd",
            "audio_sync_sheet_title",
            "audio_sync_sheet_subtitle",
            "audio_sync_current_source_title",
            "audio_sync_current_source_meta",
            "audio_sync_new_file_selected",
            "audio_sync_pick_new_file",
            "audio_sync_use_current",
            "audio_sync_resync_title",
            "audio_sync_resync_new_title",
            "audio_sync_resync_desc",
            "audio_sync_retranscribe_title",
            "audio_sync_retranscribe_new_title",
            "audio_sync_retranscribe_desc",
            "audio_sync_retranscribe_confirm_prompt",
            "audio_sync_retranscribe_confirm_cta",
            "reader_audio_sync_missing_file",
            "reader_snackbar_audio_retranscribed"
        )
        audioSyncKeys.forEach { key ->
            val value = faEntries[key].orEmpty()
            assertTrue("Expected Persian characters in '$key': $value", persianRegex.containsMatchIn(value))
        }

        val accuracyAndEditKeys = listOf(
            "import_status_auditing",
            "import_status_auditing_progress",
            "accuracy_hints_title",
            "accuracy_hints_subtitle",
            "accuracy_hints_language_label",
            "accuracy_lang_auto",
            "accuracy_lang_english",
            "accuracy_lang_persian",
            "accuracy_lang_bilingual",
            "accuracy_hints_glossary_label",
            "accuracy_hints_glossary_placeholder",
            "accuracy_hints_glossary_helper",
            "popover_edit",
            "popover_edit_title",
            "popover_edit_placeholder",
            "popover_edit_play_clip",
            "popover_edit_stop_clip",
            "popover_edit_save",
            "reader_snackbar_words_updated"
        )
        accuracyAndEditKeys.forEach { key ->
            val value = faEntries[key].orEmpty()
            assertTrue("Expected Persian characters in '$key': $value", persianRegex.containsMatchIn(value))
        }

        val backgroundTranscriptionKeys = listOf(
            "notification_channel_progress_name",
            "notification_channel_progress_desc",
            "notification_channel_complete_name",
            "notification_channel_complete_desc",
            "notification_transcription_default_title",
            "notification_sync_default_title",
            "notification_transcription_starting",
            "notification_transcription_cancel",
            "notification_transcription_ready_title",
            "notification_transcription_ready_body",
            "notification_sync_ready_title",
            "notification_sync_ready_body",
            "notification_transcription_failed_title",
            "import_background_hint",
            "import_cancel_transcription",
            "library_active_transcription_title",
            "import_error_transcription_already_running",
            "import_error_transcription_cancelled",
            "notification_progress_eta_finish",
            "notification_progress_eta_finish_with_left",
            "notification_eta_under_minute",
            "notification_eta_minutes",
            "notification_eta_hours_minutes"
        )
        backgroundTranscriptionKeys.forEach { key ->
            val value = faEntries[key].orEmpty()
            assertTrue("Expected Persian characters in '$key': $value", persianRegex.containsMatchIn(value))
        }

        val syncOffsetKeys = listOf(
            "sync_offset_button_label",
            "sync_offset_button_value",
            "sync_offset_button_cd",
            "sync_offset_bar_title",
            "sync_offset_behind_hint",
            "sync_offset_ahead_hint",
            "sync_offset_synced_hint",
            "sync_offset_reset",
            "sync_offset_step_minus_half",
            "sync_offset_step_minus_tenth",
            "sync_offset_step_plus_tenth",
            "sync_offset_step_plus_half",
            "sync_offset_decrease_cd",
            "sync_offset_increase_cd",
            "sync_offset_slider_cd",
            "audio_sync_offset_card_title",
            "audio_sync_offset_card_desc"
        )
        syncOffsetKeys.forEach { key ->
            val value = faEntries[key].orEmpty()
            assertTrue("Expected Persian characters in '$key': $value", persianRegex.containsMatchIn(value))
        }

        val geminiTtsSpeakerAndRoutingKeys = listOf(
            "speech_mode_section_title",
            "speech_mode_gemini_ai",
            "speech_mode_system",
            "speech_gemini_active_badge",
            "speech_gemini_style_title",
            "speech_gemini_style_natural",
            "speech_gemini_style_calm",
            "speech_gemini_style_expressive",
            "speech_gemini_style_study",
            "speech_gemini_voices_title",
            "speech_gemini_voice_warm",
            "speech_gemini_voice_crisp",
            "speech_gemini_key_required_title",
            "speech_gemini_key_required_body",
            "speech_gemini_open_ai_settings",
            "speech_gemini_buffering",
            "gemini_error_tts_failed",
            "speaker_default_label",
            "speaker_rename_title",
            "speaker_rename_placeholder",
            "speaker_rename_save",
            "speaker_badge_cd",
            "speaker_renamed_snackbar",
            "ai_pipeline_section_title",
            "ai_pipeline_transcribe_title",
            "ai_pipeline_transcribe_desc",
            "ai_pipeline_tts_title",
            "ai_pipeline_tts_desc",
            "ai_pipeline_companion_title",
            "ai_pipeline_companion_desc",
            "library_gemini_ready_meta_simple",
            "import_gemini_badge_auto",
            "ai_companion_model_picker_cd",
            "ai_companion_model_picker_title",
            "ai_companion_model_picker_subtitle"
        )
        geminiTtsSpeakerAndRoutingKeys.forEach { key ->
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

    @Test
    fun geminiTtsStyleOption_fromKey_roundTripsAllStyles() {
        assertEquals(4, com.example.data.preferences.GeminiTtsStyleOption.entries.size)
        com.example.data.preferences.GeminiTtsStyleOption.entries.forEach { style ->
            assertEquals(style, com.example.data.preferences.GeminiTtsStyleOption.fromKey(style.storageKey))
        }
        assertEquals(
            com.example.data.preferences.GeminiTtsStyleOption.NATURAL,
            com.example.data.preferences.GeminiTtsStyleOption.fromKey("unknown_style")
        )
    }

    @Test
    fun highlightStyle_fromKey_roundTripsAllEightStyles() {
        assertEquals(8, ReaderHighlightStyle.entries.size)
        ReaderHighlightStyle.entries.forEach { style ->
            assertEquals(style, ReaderHighlightStyle.fromKey(style.storageKey))
        }
        assertEquals(ReaderHighlightStyle.GLASS_PILL, ReaderHighlightStyle.fromKey("unknown_style"))
    }

    @Test
    fun bookEntity_isTtsDisabled_onlyWhenAlignedOrTranscribed() {
        val base = com.example.data.local.BookEntity(title = "Test", author = "Author")
        assertTrue(base.copy(sourceType = com.example.data.local.BookSourceType.AI_TRANSCRIBED).isTtsDisabled)
        assertTrue(base.copy(sourceType = com.example.data.local.BookSourceType.TEXT_AUDIO_SYNC).isTtsDisabled)
        assertFalse(base.copy(sourceType = com.example.data.local.BookSourceType.TEXT_ONLY).isTtsDisabled)
        assertFalse(base.copy(sourceType = com.example.data.local.BookSourceType.STARTER).isTtsDisabled)
        assertFalse(base.copy(sourceType = com.example.data.local.BookSourceType.DEMO_GUIDE).isTtsDisabled)
    }

    @Test
    fun snapToNarrationTempoPreset_snapsToNearestTemplate() {
        assertEquals(0.5f, com.example.data.preferences.snapToNarrationTempoPreset(0.4f), 0.001f)
        assertEquals(1.0f, com.example.data.preferences.snapToNarrationTempoPreset(1.1f), 0.001f)
        assertEquals(1.25f, com.example.data.preferences.snapToNarrationTempoPreset(1.2f), 0.001f)
        assertEquals(1.5f, com.example.data.preferences.snapToNarrationTempoPreset(1.5f), 0.001f)
        assertEquals(2.0f, com.example.data.preferences.snapToNarrationTempoPreset(2.4f), 0.001f)
    }

    @Test
    fun computeTightVerticalBounds_wrapsTextTightlyAcrossLineHeights() {
        val fontSizePx = 20f

        // Large lineHeight (2.0x = 40px): highlight height should stay tight around ~1.14 * fontSize (22.8px)
        val (topTall, bottomTall) = com.example.ui.components.computeTightVerticalBounds(
            lineTop = 0f,
            lineBottom = 40f,
            baseline = 26f,
            fontSizePx = fontSizePx
        )
        assertEquals(26f - 20f * 0.86f, topTall, 0.01f)
        assertEquals(26f + 20f * 0.28f, bottomTall, 0.01f)
        assertTrue((bottomTall - topTall) < 24f)

        // Compact lineHeight (1.3x = 26px): bounds stay clamped within [lineTop, lineBottom]
        val (topCompact, bottomCompact) = com.example.ui.components.computeTightVerticalBounds(
            lineTop = 10f,
            lineBottom = 36f,
            baseline = 31f,
            fontSizePx = fontSizePx
        )
        assertTrue(topCompact >= 10f)
        assertTrue(bottomCompact <= 36f)
        assertTrue(bottomCompact > topCompact)
    }

    @Test
    fun clampHighlightCornerRadiusDp_clampsToSupportedRange() {
        assertEquals(0f, com.example.data.preferences.clampHighlightCornerRadiusDp(-4f), 0.001f)
        assertEquals(6f, com.example.data.preferences.clampHighlightCornerRadiusDp(6f), 0.001f)
        assertEquals(16f, com.example.data.preferences.clampHighlightCornerRadiusDp(28f), 0.001f)
    }

    @Test
    fun clampActiveWordScale_snapsAndClampsToSupportedRange() {
        assertEquals(1.0f, com.example.data.preferences.clampActiveWordScale(0.8f), 0.001f)
        assertEquals(1.15f, com.example.data.preferences.clampActiveWordScale(1.16f), 0.001f)
        assertEquals(1.25f, com.example.data.preferences.clampActiveWordScale(1.24f), 0.001f)
        assertEquals(1.4f, com.example.data.preferences.clampActiveWordScale(1.8f), 0.001f)
    }

    @Test
    fun isSameLineRect_distinguishesSameLineFromLineWrap() {
        assertTrue(
            com.example.ui.components.isSameLineRect(
                prevTop = 10f,
                prevBottom = 34f,
                nextTop = 12f,
                nextBottom = 36f
            )
        )
        assertFalse(
            com.example.ui.components.isSameLineRect(
                prevTop = 10f,
                prevBottom = 34f,
                nextTop = 44f,
                nextBottom = 68f
            )
        )
    }

    @Test
    fun decidePillTransition_selectsExpectedTransitionKind() {
        val lineOneFirst = androidx.compose.ui.geometry.Rect(10f, 10f, 70f, 34f)
        val lineOneSecond = androidx.compose.ui.geometry.Rect(78f, 10f, 140f, 34f)
        val lineTwoFirst = androidx.compose.ui.geometry.Rect(10f, 44f, 65f, 68f)

        assertEquals(
            com.example.ui.components.PillTransitionKind.FIRST_PLACEMENT,
            com.example.ui.components.decidePillTransition(
                hasPlacedPill = false,
                currentAlpha = 1f,
                currentRect = lineOneFirst,
                targetRect = lineOneSecond
            )
        )
        assertEquals(
            com.example.ui.components.PillTransitionKind.FIRST_PLACEMENT,
            com.example.ui.components.decidePillTransition(
                hasPlacedPill = true,
                currentAlpha = 0f,
                currentRect = lineOneFirst,
                targetRect = lineOneSecond
            )
        )
        assertEquals(
            com.example.ui.components.PillTransitionKind.SAME_LINE_GLIDE,
            com.example.ui.components.decidePillTransition(
                hasPlacedPill = true,
                currentAlpha = 1f,
                currentRect = lineOneFirst,
                targetRect = lineOneSecond
            )
        )
        assertEquals(
            com.example.ui.components.PillTransitionKind.LINE_WRAP,
            com.example.ui.components.decidePillTransition(
                hasPlacedPill = true,
                currentAlpha = 1f,
                currentRect = lineOneSecond,
                targetRect = lineTwoFirst
            )
        )
        assertEquals(
            com.example.ui.components.PillTransitionKind.FIRST_PLACEMENT,
            com.example.ui.components.decidePillTransition(
                hasPlacedPill = true,
                currentAlpha = 1f,
                currentRect = androidx.compose.ui.geometry.Rect.Zero,
                targetRect = lineOneFirst
            )
        )
    }

    @Test
    fun activePillEntryAlpha_keepsSolidCapsuleHighContrast() {
        val solidEntry = com.example.ui.components.activePillEntryAlpha(ReaderHighlightStyle.SOLID_CAPSULE)
        val glassEntry = com.example.ui.components.activePillEntryAlpha(ReaderHighlightStyle.GLASS_PILL)
        assertTrue(solidEntry >= 0.75f && solidEntry <= 1f)
        assertTrue(glassEntry > 0f && glassEntry < solidEntry)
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
