package com.example

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.example.data.preferences.AppLanguage
import com.example.ui.components.formatDurationMs
import com.example.ui.components.formatFileSize
import com.example.ui.components.formatLineSpacing
import com.example.ui.components.formatPlaybackSpeed
import com.example.ui.components.formatSecondsCountdown
import com.example.util.UiText
import com.example.util.resolve
import com.example.util.withAppLocale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `english and persian string resources resolve accurately`() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val enContext = baseContext.withAppLocale(AppLanguage.ENGLISH)
        val faContext = baseContext.withAppLocale(AppLanguage.PERSIAN)

        assertEquals("Cadence", enContext.getString(R.string.app_name))
        assertEquals("کدنس", faContext.getString(R.string.app_name))

        val errorUiText = UiText.Res(R.string.gemini_error_http, listOf(429))
        assertTrue(errorUiText.resolve(enContext, Locale.US).contains("429"))
        assertTrue(errorUiText.resolve(faContext, Locale.forLanguageTag("fa")).contains("۴۲۹"))

        val bookmarkSaved = UiText.Res(R.string.reader_snackbar_bookmark_saved)
        assertEquals("Bookmark saved", bookmarkSaved.resolve(enContext, Locale.US))
        assertEquals("نشانک ذخیره شد", bookmarkSaved.resolve(faContext, Locale.forLanguageTag("fa")))
    }

    @Test
    fun `every english string resource has a non-empty persian translation`() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val enContext = baseContext.withAppLocale(AppLanguage.ENGLISH)
        val faContext = baseContext.withAppLocale(AppLanguage.PERSIAN)

        val stringFields = R.string::class.java.fields
        assertTrue(stringFields.isNotEmpty())
        for (field in stringFields) {
            val resId = field.getInt(null)
            val enText = enContext.getString(resId)
            val faText = faContext.getString(resId)
            assertFalse("Missing English text for ${field.name}", enText.isBlank())
            assertFalse("Missing Persian text for ${field.name}", faText.isBlank())
        }
    }

    @Test
    fun `formatters adapt numerals and units for persian locale`() {
        val faLocale = Locale.forLanguageTag("fa")
        assertEquals("1:05", formatDurationMs(65_000L, Locale.US))
        assertEquals("۱:۰۵", formatDurationMs(65_000L, faLocale))

        assertEquals("0:45", formatSecondsCountdown(45, Locale.US))
        assertEquals("۰:۴۵", formatSecondsCountdown(45, faLocale))

        assertEquals("1.5x", formatPlaybackSpeed(1.5f, Locale.US))
        assertTrue(formatPlaybackSpeed(1.5f, faLocale).contains("×"))

        assertEquals("1.65x", formatLineSpacing(1.65f, Locale.US))
        assertTrue(formatLineSpacing(1.65f, faLocale).contains("×"))

        assertEquals("5 KB", formatFileSize(5120L, isPersian = false, locale = Locale.US))
        assertEquals("۵ کیلوبایت", formatFileSize(5120L, isPersian = true, locale = faLocale))
    }

    @Test
    fun `persian configuration sets rtl layout direction`() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val faContext = baseContext.withAppLocale(AppLanguage.PERSIAN)
        assertEquals(
            android.view.View.LAYOUT_DIRECTION_RTL,
            faContext.resources.configuration.layoutDirection
        )
        assertEquals(Configuration.ORIENTATION_PORTRAIT, faContext.resources.configuration.orientation.let {
            if (it == Configuration.ORIENTATION_UNDEFINED) Configuration.ORIENTATION_PORTRAIT else it
        })
    }

    @Test
    fun `gemini transcribe interactions body targets gemini-3_5-transcribe with timestamps and speaker diarization`() {
        val client = com.example.network.GeminiTranscriptionClient()
        val audioPart = org.json.JSONObject().apply {
            put("type", "audio")
            put("data", "AAAA")
            put("mime_type", "audio/wav")
        }
        val body = client.buildInteractionsTranscriptionBody(
            audioPart = audioPart,
            hints = com.example.network.TranscriptionHints(
                languageHint = com.example.network.TranscriptionLanguageHint.PERSIAN,
                customGlossary = "Cadence, فردوسی"
            )
        )

        assertEquals("gemini-3.5-transcribe", body.getString("model"))
        val txConfig = body.getJSONObject("generation_config").getJSONObject("transcription_config")
        val mode = txConfig.getJSONObject("mode")
        assertEquals("verbatim", mode.getString("type"))
        assertEquals("word", mode.getJSONArray("timestamp_granularities").getString(0))
        assertEquals("speaker", mode.getString("diarization_mode"))
        assertEquals("fa-IR", txConfig.getJSONArray("language_codes").getString(0))
        assertEquals(
            listOf("Cadence", "فردوسی"),
            listOf(
                txConfig.getJSONArray("custom_vocabulary").getString(0),
                txConfig.getJSONArray("custom_vocabulary").getString(1)
            )
        )
    }

    @Test
    fun `gemini transcribe interactions response extracts word timestamps speaker labels and breaks turns`() {
        val client = com.example.network.GeminiTranscriptionClient()
        val rawJson = """
            {
              "outputs": [
                {
                  "type": "text",
                  "text": "Welcome cadence. How are you?",
                  "annotations": [
                    {"word_info": {"text": "Welcome", "start_offset": "0.150s", "end_offset": "0.520s", "speaker": "spk:0"}},
                    {"word_info": {"text": "cadence.", "start_offset": "540ms", "end_offset": "980ms", "speaker": "spk:0"}},
                    {"word_info": {"text": "How", "start_offset": 1.25, "end_offset": 1.50, "speaker": "spk:1"}},
                    {"word_info": {"text": "are", "start_offset": "1.520s", "end_offset": "1.700s", "speaker": "spk:1"}},
                    {"word_info": {"text": "you?", "start_offset": "1.720s", "end_offset": "2.050s", "speaker": "spk:1"}}
                  ]
                }
              ]
            }
        """.trimIndent()

        val parsed = client.parseInteractionsTranscriptionJson(
            rawJson = rawJson,
            chunkDurationMs = 3_000L,
            hints = com.example.network.TranscriptionHints(customGlossary = "Cadence"),
            allowEmpty = false
        )

        assertEquals(listOf("Welcome", "Cadence.", "How", "are", "you?"), parsed.words.map { it.text })
        assertEquals(
            listOf("Speaker 1", "Speaker 1", "Speaker 2", "Speaker 2", "Speaker 2"),
            parsed.words.map { it.speakerLabel }
        )
        assertEquals(listOf(0, 0, 1, 1, 1), parsed.words.map { it.paragraphIndex })
        assertEquals(150L, parsed.words[0].startMs)
        assertEquals(1_250L, parsed.words[2].startMs)
    }

    @Test
    fun `gemini tts response parser decodes raw pcm into playable wav`() {
        val client = com.example.network.GeminiTranscriptionClient()
        val rawPcm = ByteArray(1200) { (it and 0x1F).toByte() }
        val base64Pcm = android.util.Base64.encodeToString(rawPcm, android.util.Base64.NO_WRAP)
        val rawJson = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "inlineData": {
                          "mimeType": "audio/L16;rate=24000",
                          "data": "$base64Pcm"
                        }
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val wav = client.parseGeminiTtsAudioResponse(rawJson)
        assertEquals(44 + rawPcm.size, wav.size)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
    }

    @Test
    fun `alignWordsFromJson calibrates single request alignment to speech profile`() {
        val client = com.example.network.GeminiTranscriptionClient()
        val exactWords = com.example.data.local.TextWordTokenizer.tokenizePlainText(
            "Opening phrase continues smoothly until finale."
        )
        val rawJson = """
            {
              "suggestedTitle": "Single Request Sync",
              "alignments": [
                {"index": 0, "startMs": 1200, "endMs": 1700},
                {"index": 2, "startMs": 4200, "endMs": 4800},
                {"index": 5, "startMs": 9500, "endMs": 10000}
              ]
            }
        """.trimIndent()
        val profile = com.example.network.ChunkSpeechProfile(
            speechStartMs = 1_000L,
            speechEndMs = 8_000L,
            voicedIntervals = listOf(com.example.network.SpeechInterval(1_000L, 8_000L)),
            silenceGaps = listOf(
                com.example.network.SpeechInterval(0L, 1_000L),
                com.example.network.SpeechInterval(8_000L, 10_000L)
            )
        )

        val result = client.alignWordsFromJson(
            rawJson = rawJson,
            exactWords = exactWords,
            durationMs = 10_000L,
            speechProfile = profile
        )

        assertEquals("Single Request Sync", result.suggestedTitle)
        assertEquals(exactWords.size, result.words.size)
        assertTrue(result.words.last().endMs <= 8_200L)
        for (i in 0 until result.words.lastIndex) {
            assertTrue(result.words[i].startMs < result.words[i + 1].startMs)
            assertTrue(result.words[i].endMs <= result.words[i + 1].startMs)
        }
    }

    @Test
    fun `gemini transcribe parser extracts word_timestamp annotations inside steps without duplicating outputs`() {
        val client = com.example.network.GeminiTranscriptionClient()
        val rawJson = """
            {
              "status": "completed",
              "output_text": "Hello world. How are you?",
              "outputs": [
                {
                  "type": "text",
                  "text": "Hello world. How are you?"
                }
              ],
              "steps": [
                {
                  "content": [
                    {
                      "role": "model",
                      "parts": [{"text": "Hello world. How are you?"}],
                      "annotations": [
                        {"type": "word_timestamp", "text": "Hello", "start_offset": "0s", "end_offset": "0.45s", "speaker_label": "Speaker 1"},
                        {"type": "word_timestamp", "text": "world.", "start_offset": "0.50s", "end_offset": "0.95s", "speaker_label": "Speaker 1"},
                        {"type": "word_timestamp", "text": "How", "start_offset": "00:01.200", "end_offset": "00:01.550", "speaker_tag": "spk_1"},
                        {"type": "word_timestamp", "text": "are", "start_offset": "1.60s", "end_offset": "1.80s", "speaker_tag": "spk_1"},
                        {"type": "word_timestamp", "text": "you?", "start_offset": "1.85s", "end_offset": "2.25s", "speaker_tag": "spk_1"}
                      ]
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val parsed = client.parseInteractionsTranscriptionJson(
            rawJson = rawJson,
            chunkDurationMs = 3_000L,
            allowEmpty = false
        )

        assertEquals(listOf("Hello", "world.", "How", "are", "you?"), parsed.words.map { it.text })
        assertEquals(
            listOf("Speaker 1", "Speaker 1", "Speaker 2", "Speaker 2", "Speaker 2"),
            parsed.words.map { it.speakerLabel }
        )
        assertEquals(1_200L, parsed.words[2].startMs)
    }

    @Test
    fun `gemini transcribe parser supports segments with ms fields and inherited speaker_id`() {
        val client = com.example.network.GeminiTranscriptionClient()
        val rawJson = """
            {
              "segments": [
                {
                  "speaker_id": "0",
                  "words": [
                    {"word": "First", "startMs": 100, "endMs": 420},
                    {"word": "line.", "startMs": 440, "endMs": 860}
                  ]
                },
                {
                  "speaker_id": "1",
                  "words": [
                    {"word": "Second", "startMs": 1200, "endMs": 1650},
                    {"word": "voice.", "startMs": 1680, "endMs": 2150}
                  ]
                }
              ]
            }
        """.trimIndent()

        val parsed = client.parseInteractionsTranscriptionJson(
            rawJson = rawJson,
            chunkDurationMs = 3_000L,
            allowEmpty = false
        )

        assertEquals(listOf("First", "line.", "Second", "voice."), parsed.words.map { it.text })
        assertEquals(listOf("Speaker 1", "Speaker 1", "Speaker 2", "Speaker 2"), parsed.words.map { it.speakerLabel })
        assertEquals(100L, parsed.words[0].startMs)
        assertEquals(1_200L, parsed.words[2].startMs)
    }

    @Test
    fun `normalizeAudioMimeType normalizes non-standard android audio mimes`() {
        val client = com.example.network.GeminiTranscriptionClient()
        assertEquals("audio/wav", client.normalizeAudioMimeType("audio/x-wav"))
        assertEquals("audio/mp4", client.normalizeAudioMimeType("audio/x-m4a"))
        assertEquals("audio/mp4", client.normalizeAudioMimeType("audio/mp4a-latm"))
        assertEquals("audio/ogg", client.normalizeAudioMimeType("audio/ogg; codecs=opus"))
        assertEquals("audio/mpeg", client.normalizeAudioMimeType("audio/mp3"))
        assertEquals("audio/mp4", client.normalizeAudioMimeType("application/octet-stream", java.io.File("voice.m4a")))
    }
}


