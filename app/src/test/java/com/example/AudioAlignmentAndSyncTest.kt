package com.example

import com.example.data.local.SyncedWordEntity
import com.example.data.local.TextWordTokenizer
import com.example.data.preferences.GeminiModelOption
import com.example.network.GeminiTranscriptionClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioAlignmentAndSyncTest {

    private val client = GeminiTranscriptionClient()

    @Test
    fun alignWordsFromAnchors_preservesExactUserTextPunctuationAndParagraphsWhenAnchorsSparse() {
        val rawUserText = "Hello, world!\n\nسلام دنیا؛ کدنس؟"
        val exactWords = TextWordTokenizer.tokenizePlainText(rawUserText)
        assertEquals(5, exactWords.size)

        // Gemini returns only a subset of indices out-of-order; exact words and paragraphs must stay 100% untouched.
        val result = client.alignWordsFromAnchors(
            suggestedTitle = "Bilingual Greeting",
            timingsByIndex = mapOf(
                4 to (2200L to 2700L),
                1 to (500L to 950L)
            ),
            exactWords = exactWords,
            durationMs = 3000L
        )

        assertEquals("Bilingual Greeting", result.suggestedTitle)
        assertEquals(exactWords.size, result.words.size)
        exactWords.forEachIndexed { idx, expected ->
            val actual = result.words[idx]
            assertEquals(idx, actual.wordIndex)
            assertEquals(expected.paragraphIndex, actual.paragraphIndex)
            assertEquals(expected.text, actual.text)
        }
        assertEquals(500L, result.words[1].startMs)
        assertEquals(2200L, result.words[4].startMs)
        for (i in 0 until result.words.lastIndex) {
            assertTrue(
                "Expected strictly increasing startMs at index $i",
                result.words[i].startMs < result.words[i + 1].startMs
            )
            assertTrue(
                "Expected non-overlapping endMs at index $i",
                result.words[i].endMs <= result.words[i + 1].startMs
            )
        }
    }

    @Test
    fun alignWordsFromAnchors_fallsBackCleanlyWhenAlignmentsEmpty() {
        val exactWords = TextWordTokenizer.tokenizePlainText("One, two.\nThree!")
        val result = client.alignWordsFromAnchors(
            suggestedTitle = "",
            timingsByIndex = emptyMap(),
            exactWords = exactWords,
            durationMs = 2400L
        )

        assertEquals(listOf("One,", "two.", "Three!"), result.words.map { it.text })
        assertEquals(listOf(0, 0, 1), result.words.map { it.paragraphIndex })
        assertEquals(2400L, result.computedDurationMs)
        for (i in 0 until result.words.lastIndex) {
            assertTrue(result.words[i].startMs < result.words[i + 1].startMs)
        }
    }

    @Test
    fun sanitizeTimestamps_enforcesStrictlyIncreasingStartAndNonOverlappingSpans() {
        val raw = listOf(
            SyncedWordEntity(bookId = 0L, wordIndex = 0, paragraphIndex = 0, text = "Alpha", startMs = 100L, endMs = 600L),
            SyncedWordEntity(bookId = 0L, wordIndex = 1, paragraphIndex = 0, text = "Beta", startMs = 100L, endMs = 500L),
            SyncedWordEntity(bookId = 0L, wordIndex = 2, paragraphIndex = 0, text = "Gamma", startMs = 450L, endMs = 900L)
        )

        val sanitized = client.sanitizeTimestamps(raw, audioDurationMs = 1000L)

        assertEquals(3, sanitized.size)
        assertEquals(100L, sanitized[0].startMs)
        assertTrue(sanitized[1].startMs > sanitized[0].startMs)
        assertTrue(sanitized[2].startMs > sanitized[1].startMs)
        assertTrue(sanitized[0].endMs <= sanitized[1].startMs)
        assertTrue(sanitized[1].endMs <= sanitized[2].startMs)
    }

    @Test
    fun geminiModelOption_defaultsToGemini25FlashAndMapsAllKeys() {
        assertEquals(GeminiModelOption.GEMINI_2_5_FLASH, GeminiModelOption.fromKey(null))
        assertEquals(GeminiModelOption.GEMINI_2_5_FLASH, GeminiModelOption.fromKey("unknown_key"))
        GeminiModelOption.entries.forEach { option ->
            assertEquals(option, GeminiModelOption.fromKey(option.storageKey))
        }
    }
}
