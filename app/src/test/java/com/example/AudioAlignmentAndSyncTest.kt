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

    @Test
    fun mergeChunkTranscripts_offsetsTimestampsMergesSentencesAndSkipsSilentChunks() {
        val segment0 = com.example.network.ChunkTranscriptSegment(
            suggestedTitle = "Long Lecture",
            words = listOf(
                SyncedWordEntity(bookId = 0L, wordIndex = 0, paragraphIndex = 0, text = "Welcome", startMs = 200L, endMs = 700L),
                SyncedWordEntity(bookId = 0L, wordIndex = 1, paragraphIndex = 0, text = "back", startMs = 750L, endMs = 1100L) // no terminal punctuation -> continues into next chunk
            ),
            chunkStartMs = 0L,
            chunkDurationMs = 120_000L
        )
        val silentSegment = com.example.network.ChunkTranscriptSegment(
            suggestedTitle = "",
            words = emptyList(),
            chunkStartMs = 120_000L,
            chunkDurationMs = 120_000L
        )
        val segment2 = com.example.network.ChunkTranscriptSegment(
            suggestedTitle = "Ignored Later Title",
            words = listOf(
                SyncedWordEntity(bookId = 0L, wordIndex = 0, paragraphIndex = 0, text = "everyone.", startMs = 400L, endMs = 950L), // joins paragraph 0
                SyncedWordEntity(bookId = 0L, wordIndex = 1, paragraphIndex = 1, text = "Next", startMs = 1_400L, endMs = 1_900L),   // paragraph 1
                SyncedWordEntity(bookId = 0L, wordIndex = 2, paragraphIndex = 1, text = "chapter!", startMs = 1_950L, endMs = 2_500L)
            ),
            chunkStartMs = 240_000L,
            chunkDurationMs = 120_000L
        )

        val merged = client.mergeChunkTranscripts(
            segments = listOf(segment0, silentSegment, segment2),
            totalDurationMs = 1_500_000L // 25 minutes
        )

        assertEquals("Long Lecture", merged.suggestedTitle)
        assertEquals(1_500_000L, merged.computedDurationMs)
        assertEquals(listOf("Welcome", "back", "everyone.", "Next", "chapter!"), merged.words.map { it.text })
        assertEquals(listOf(0, 0, 0, 1, 1), merged.words.map { it.paragraphIndex })
        assertEquals(listOf(0, 1, 2, 3, 4), merged.words.map { it.wordIndex })
        assertEquals(200L, merged.words[0].startMs)
        assertEquals(240_400L, merged.words[2].startMs)
        assertEquals(241_400L, merged.words[3].startMs)
        for (i in 0 until merged.words.lastIndex) {
            assertTrue(merged.words[i].startMs < merged.words[i + 1].startMs)
            assertTrue(merged.words[i].endMs <= merged.words[i + 1].startMs)
        }
    }

    @Test
    fun splitWavChunkInHalf_splitsWavFileCleanlyWithValidHeaders() {
        val tempDir = java.nio.file.Files.createTempDirectory("wav_split_test").toFile()
        try {
            val wavFile = java.io.File(tempDir, "sample.wav")
            val sampleRate = 16_000
            val totalSeconds = 14
            val totalSamples = sampleRate * totalSeconds
            val dataBytes = totalSamples * 2
            val header = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray(Charsets.US_ASCII))
                putInt(36 + dataBytes)
                put("WAVE".toByteArray(Charsets.US_ASCII))
                put("fmt ".toByteArray(Charsets.US_ASCII))
                putInt(16)
                putShort(1.toShort())
                putShort(1.toShort())
                putInt(sampleRate)
                putInt(sampleRate * 2)
                putShort(2.toShort())
                putShort(16.toShort())
                put("data".toByteArray(Charsets.US_ASCII))
                putInt(dataBytes)
            }.array()
            wavFile.outputStream().use { out ->
                out.write(header)
                val pcm = ByteArray(dataBytes)
                out.write(pcm)
            }

            val chunk = com.example.network.AudioChunk(
                file = wavFile,
                mimeType = "audio/wav",
                startMs = 120_000L,
                durationMs = 14_000L,
                isTemporary = true
            )
            val halves = com.example.network.AudioChunker.splitWavChunkInHalf(chunk, tempDir)
            assertTrue(halves != null && halves.size == 2)
            val first = halves!![0]
            val second = halves[1]
            assertEquals(120_000L, first.startMs)
            assertEquals(120_000L + first.durationMs, second.startMs)
            assertEquals(14_000L, first.durationMs + second.durationMs)
            assertTrue(first.file.length() > 44L)
            assertTrue(second.file.length() > 44L)
            val sumDataBytes = (first.file.length() - 44L) + (second.file.length() - 44L)
            assertEquals(dataBytes.toLong(), sumDataBytes)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun transcriptionHints_normalizedGlossaryTermsSplitsTrimsDeduplicatesAndCaps() {
        val hints = com.example.network.TranscriptionHints(
            languageHint = com.example.network.TranscriptionLanguageHint.BILINGUAL_EN_FA,
            customGlossary = "  Cadence, فردوسی ، شاهنامه\nCadence ; حافظ؛  TensorFlow ,  ,   "
        )

        val terms = hints.normalizedGlossaryTerms()
        assertEquals(listOf("Cadence", "فردوسی", "شاهنامه", "حافظ", "TensorFlow"), terms)
    }

    @Test
    fun mergeChunkTranscripts_deduplicatesOverlapHeadAcrossEnglishAndPersianSeamVariants() {
        val segment0 = com.example.network.ChunkTranscriptSegment(
            suggestedTitle = "Bilingual Talk",
            words = listOf(
                SyncedWordEntity(bookId = 0L, wordIndex = 0, paragraphIndex = 0, text = "Hello", startMs = 100L, endMs = 500L),
                SyncedWordEntity(bookId = 0L, wordIndex = 1, paragraphIndex = 0, text = "کتاب", startMs = 116_000L, endMs = 116_600L),
                SyncedWordEntity(bookId = 0L, wordIndex = 2, paragraphIndex = 0, text = "می‌خوانیم", startMs = 116_650L, endMs = 117_300L),
                SyncedWordEntity(bookId = 0L, wordIndex = 3, paragraphIndex = 0, text = "today", startMs = 117_350L, endMs = 118_000L)
            ),
            chunkStartMs = 0L,
            chunkDurationMs = 120_000L,
            overlapLeadingMs = 0L
        )
        // Next chunk starts 5s earlier (115_000ms), using Arabic ك/ي and missing ZWNJ at the seam
        val segment1 = com.example.network.ChunkTranscriptSegment(
            suggestedTitle = "",
            words = listOf(
                SyncedWordEntity(bookId = 0L, wordIndex = 0, paragraphIndex = 0, text = "كتاب", startMs = 1_000L, endMs = 1_600L),
                SyncedWordEntity(bookId = 0L, wordIndex = 1, paragraphIndex = 0, text = "میخوانيم", startMs = 1_650L, endMs = 2_300L),
                SyncedWordEntity(bookId = 0L, wordIndex = 2, paragraphIndex = 0, text = "today,", startMs = 2_350L, endMs = 3_000L),
                SyncedWordEntity(bookId = 0L, wordIndex = 3, paragraphIndex = 0, text = "friends!", startMs = 5_200L, endMs = 5_900L)
            ),
            chunkStartMs = 115_000L,
            chunkDurationMs = 60_000L,
            overlapLeadingMs = 5_000L
        )

        val merged = client.mergeChunkTranscripts(
            segments = listOf(segment0, segment1),
            totalDurationMs = 175_000L
        )

        assertEquals(
            listOf("Hello", "کتاب", "می‌خوانیم", "today", "friends!"),
            merged.words.map { it.text }
        )
        assertEquals(listOf(0, 0, 0, 0, 0), merged.words.map { it.paragraphIndex })
        assertEquals(120_200L, merged.words.last().startMs)
    }

    @Test
    fun mergeChunkTranscripts_fallsBackToTimestampOverlapWhenSeamWordingDiffers() {
        val segment0 = com.example.network.ChunkTranscriptSegment(
            suggestedTitle = "Interview",
            words = listOf(
                SyncedWordEntity(bookId = 0L, wordIndex = 0, paragraphIndex = 0, text = "First", startMs = 10_000L, endMs = 10_400L),
                SyncedWordEntity(bookId = 0L, wordIndex = 1, paragraphIndex = 0, text = "half.", startMs = 18_500L, endMs = 19_200L)
            ),
            chunkStartMs = 0L,
            chunkDurationMs = 20_000L,
            overlapLeadingMs = 0L
        )
        val segment1 = com.example.network.ChunkTranscriptSegment(
            suggestedTitle = "",
            words = listOf(
                // Spans 15_500..18_900 absolute (inside previous chunk end 19_200 and overlapLeadingMs 5_000) -> dropped
                SyncedWordEntity(bookId = 0L, wordIndex = 0, paragraphIndex = 0, text = "Completely", startMs = 500L, endMs = 1_200L),
                SyncedWordEntity(bookId = 0L, wordIndex = 1, paragraphIndex = 0, text = "different", startMs = 3_100L, endMs = 3_900L),
                // Starts at 20_100ms absolute (> overlapLeadingMs 5_000) -> preserved
                SyncedWordEntity(bookId = 0L, wordIndex = 2, paragraphIndex = 1, text = "Second", startMs = 5_100L, endMs = 5_600L)
            ),
            chunkStartMs = 15_000L,
            chunkDurationMs = 20_000L,
            overlapLeadingMs = 5_000L
        )

        val merged = client.mergeChunkTranscripts(
            segments = listOf(segment0, segment1),
            totalDurationMs = 35_000L
        )

        assertEquals(listOf("First", "half.", "Second"), merged.words.map { it.text })
    }

    @Test
    fun splitWavChunkInHalf_withOverlapPrependsOverlapToSecondHalf() {
        val tempDir = java.nio.file.Files.createTempDirectory("wav_overlap_split_test").toFile()
        try {
            val wavFile = java.io.File(tempDir, "sample24k.wav")
            val sampleRate = 24_000
            val totalSeconds = 20
            val totalSamples = sampleRate * totalSeconds
            val dataBytes = totalSamples * 2
            val header = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray(Charsets.US_ASCII))
                putInt(36 + dataBytes)
                put("WAVE".toByteArray(Charsets.US_ASCII))
                put("fmt ".toByteArray(Charsets.US_ASCII))
                putInt(16)
                putShort(1.toShort())
                putShort(1.toShort())
                putInt(sampleRate)
                putInt(sampleRate * 2)
                putShort(2.toShort())
                putShort(16.toShort())
                put("data".toByteArray(Charsets.US_ASCII))
                putInt(dataBytes)
            }.array()
            wavFile.outputStream().use { out ->
                out.write(header)
                out.write(ByteArray(dataBytes))
            }

            val chunk = com.example.network.AudioChunk(
                file = wavFile,
                mimeType = "audio/wav",
                startMs = 60_000L,
                durationMs = 20_000L,
                isTemporary = true,
                overlapLeadingMs = 3_000L
            )
            val halves = com.example.network.AudioChunker.splitWavChunkInHalf(chunk, tempDir, overlapMs = 2_000L)
            assertTrue(halves != null && halves.size == 2)
            val first = halves!![0]
            val second = halves[1]

            assertEquals(60_000L, first.startMs)
            assertEquals(3_000L, first.overlapLeadingMs)
            assertEquals(10_000L, first.durationMs)

            assertEquals(68_000L, second.startMs)
            assertEquals(2_000L, second.overlapLeadingMs)
            assertEquals(12_000L, second.durationMs)
            assertEquals(44L + (sampleRate * 12L * 2L), second.file.length())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun wordEditHelper_applyEditedRangePreservesIdsAndTimingsWhenCountMatchesAndDistributesWhenChanged() {
        val original = listOf(
            SyncedWordEntity(id = 10L, bookId = 7L, wordIndex = 0, paragraphIndex = 0, text = "Dr.", startMs = 100L, endMs = 400L),
            SyncedWordEntity(id = 11L, bookId = 7L, wordIndex = 1, paragraphIndex = 0, text = "Ferdosi", startMs = 420L, endMs = 900L),
            SyncedWordEntity(id = 12L, bookId = 7L, wordIndex = 2, paragraphIndex = 0, text = "wrote", startMs = 950L, endMs = 1300L),
            SyncedWordEntity(id = 13L, bookId = 7L, wordIndex = 3, paragraphIndex = 1, text = "poetry.", startMs = 1500L, endMs = 2100L)
        )

        // Same word count keeps exact IDs and timestamps
        val sameCount = com.example.data.local.WordEditHelper.applyEditedRange(
            allWords = original,
            startWordIndex = 1,
            endWordIndex = 1,
            editedText = "Ferdowsi"
        )!!
        assertEquals(listOf("Dr.", "Ferdowsi", "wrote", "poetry."), sameCount.map { it.text })
        assertEquals(11L, sameCount[1].id)
        assertEquals(420L, sameCount[1].startMs)
        assertEquals(900L, sameCount[1].endMs)

        // Expanding 1 word into 2 words distributes timestamps monotonically and re-indexes remaining words
        val expanded = com.example.data.local.WordEditHelper.applyEditedRange(
            allWords = original,
            startWordIndex = 1,
            endWordIndex = 1,
            editedText = "Abolqasem Ferdowsi"
        )!!
        assertEquals(listOf("Dr.", "Abolqasem", "Ferdowsi", "wrote", "poetry."), expanded.map { it.text })
        assertEquals(listOf(0, 1, 2, 3, 4), expanded.map { it.wordIndex })
        assertEquals(10L, expanded[0].id)
        assertEquals(12L, expanded[3].id)
        assertEquals(13L, expanded[4].id)
        assertEquals(420L, expanded[1].startMs)
        assertEquals(900L, expanded[2].endMs)
        assertTrue(expanded[1].endMs <= expanded[2].startMs)
        assertEquals(950L, expanded[3].startMs)
    }

    @Test
    fun transcriptionEtaEstimator_estimatesInitialBaselineAndObservedPaceAndProgressFraction() {
        // Initial baseline for 25-minute audio before chunks start
        val initialRem = com.example.service.TranscriptionEtaEstimator.estimateRemainingMs(
            stage = com.example.network.TranscriptionStage.PREPARING,
            completedChunks = 0,
            totalChunks = 0,
            isRetranscribeMode = true,
            audioDurationMs = 1_500_000L,
            elapsedSinceProcessingStartMs = 0L
        )
        assertEquals(240_000L, initialRem)

        // Observed pace during 2-pass transcribe+audit across 10 chunks: 2 completed chunks = 4 passes in 40_000ms => 10_000ms/pass.
        // While auditing chunk index 2 (completedChunks = 2, stage = AUDITING -> 5 passes done, 15 passes left -> ~151_500ms).
        val observedRem = com.example.service.TranscriptionEtaEstimator.estimateRemainingMs(
            stage = com.example.network.TranscriptionStage.AUDITING,
            completedChunks = 2,
            totalChunks = 10,
            isRetranscribeMode = true,
            audioDurationMs = 1_500_000L,
            elapsedSinceProcessingStartMs = 40_000L
        )
        assertTrue(observedRem != null && observedRem in 120_000L..160_000L)

        // Saving stage returns null ETA
        assertEquals(
            null,
            com.example.service.TranscriptionEtaEstimator.estimateRemainingMs(
                stage = com.example.network.TranscriptionStage.SAVING,
                completedChunks = 10,
                totalChunks = 10,
                isRetranscribeMode = true,
                audioDurationMs = 1_500_000L,
                elapsedSinceProcessingStartMs = 200_000L
            )
        )

        // Progress fraction accounts for 2 passes per chunk when retranscribing vs 1 pass when syncing
        val twoPassAuditingChunk2 = com.example.service.TranscriptionEtaEstimator.computeProgressFraction(
            stage = com.example.network.TranscriptionStage.AUDITING,
            completedChunks = 2,
            totalChunks = 10,
            isRetranscribeMode = true
        )!!
        assertEquals(0.25f, twoPassAuditingChunk2, 0.001f)

        val onePassSyncChunk2 = com.example.service.TranscriptionEtaEstimator.computeProgressFraction(
            stage = com.example.network.TranscriptionStage.TRANSCRIBING,
            completedChunks = 2,
            totalChunks = 10,
            isRetranscribeMode = false
        )!!
        assertEquals(0.20f, onePassSyncChunk2, 0.001f)
    }

    @Test
    fun acousticTimestampCalibrator_warpsLaggedWordsBackToAcousticSpeechEndAndOutOfSilence() {
        val profile = com.example.network.ChunkSpeechProfile(
            speechStartMs = 800L,
            speechEndMs = 24_000L,
            voicedIntervals = listOf(
                com.example.network.SpeechInterval(800L, 11_000L),
                com.example.network.SpeechInterval(13_000L, 24_000L)
            ),
            silenceGaps = listOf(
                com.example.network.SpeechInterval(11_000L, 13_000L)
            )
        )

        // Simulate 16 words starting synced at 850ms but progressively lagging until 31_200ms
        val drifted = (0 until 16).map { idx ->
            val start = 850L + idx * 1_900L
            SyncedWordEntity(
                bookId = 0L,
                wordIndex = idx,
                paragraphIndex = 0,
                text = "word$idx",
                startMs = start,
                endMs = start + 1_400L
            )
        }

        val calibrated = com.example.network.AcousticTimestampCalibrator.calibrateChunkWords(
            words = drifted,
            chunkDurationMs = 32_000L,
            profile = profile
        )

        assertEquals(16, calibrated.size)
        // Last word must be pulled back onto actual speechEndMs (<= 24_000ms) rather than lagging at 30_750ms
        assertTrue(calibrated.last().endMs <= 24_000L)
        assertTrue(calibrated.first().startMs in 700L..1_100L)
        for (i in 0 until calibrated.lastIndex) {
            assertTrue(calibrated[i].startMs < calibrated[i + 1].startMs)
            assertTrue(calibrated[i].endMs <= calibrated[i + 1].startMs)
        }
    }

    @Test
    fun alignWordsFromAnchors_denseUnalignedGapDoesNotShiftDownstreamAnchorForward() {
        val tokens = (0 until 35).map { idx ->
            SyncedWordEntity(
                bookId = 0L,
                wordIndex = idx,
                paragraphIndex = 0,
                text = "w$idx",
                startMs = 0L,
                endMs = 0L
            )
        }
        val result = client.alignWordsFromAnchors(
            suggestedTitle = "Fast Speech",
            timingsByIndex = mapOf(
                0 to (100L to 250L),
                31 to (2_000L to 2_250L),
                34 to (3_500L to 3_800L)
            ),
            exactWords = tokens,
            durationMs = 4_000L
        )

        // Downstream anchors must remain pinned at their real audio timestamps despite 30 dense unaligned words before index 31
        assertEquals(2_000L, result.words[31].startMs)
        assertEquals(3_500L, result.words[34].startMs)
        for (i in 0 until result.words.lastIndex) {
            assertTrue(result.words[i].startMs < result.words[i + 1].startMs)
            assertTrue(result.words[i].endMs <= result.words[i + 1].startMs)
        }
    }

    @Test
    fun wordSequenceAligner_alignsEnglishAndPersianVariantsMonotonically() {
        val targetSlice = listOf(
            SyncedWordEntity(bookId = 1L, wordIndex = 10, paragraphIndex = 1, text = "Hello,", startMs = 0L, endMs = 0L),
            SyncedWordEntity(bookId = 1L, wordIndex = 11, paragraphIndex = 1, text = "world!", startMs = 0L, endMs = 0L),
            SyncedWordEntity(bookId = 1L, wordIndex = 12, paragraphIndex = 1, text = "کتاب", startMs = 0L, endMs = 0L),
            SyncedWordEntity(bookId = 1L, wordIndex = 13, paragraphIndex = 1, text = "می‌خوانیم", startMs = 0L, endMs = 0L),
            SyncedWordEntity(bookId = 1L, wordIndex = 14, paragraphIndex = 1, text = "today.", startMs = 0L, endMs = 0L),
            SyncedWordEntity(bookId = 1L, wordIndex = 15, paragraphIndex = 2, text = "Later", startMs = 0L, endMs = 0L)
        )
        val spoken = listOf(
            SyncedWordEntity(bookId = 0L, wordIndex = 0, paragraphIndex = 0, text = "hello", startMs = 200L, endMs = 600L),
            SyncedWordEntity(bookId = 0L, wordIndex = 1, paragraphIndex = 0, text = "world", startMs = 650L, endMs = 1_050L),
            SyncedWordEntity(bookId = 0L, wordIndex = 2, paragraphIndex = 0, text = "كتاب", startMs = 1_200L, endMs = 1_700L),
            SyncedWordEntity(bookId = 0L, wordIndex = 3, paragraphIndex = 0, text = "میخوانيم", startMs = 1_750L, endMs = 2_400L),
            SyncedWordEntity(bookId = 0L, wordIndex = 4, paragraphIndex = 0, text = "today", startMs = 2_450L, endMs = 2_900L)
        )

        val aligned = com.example.network.WordSequenceAligner.alignTranscriptToTargetWords(
            spokenWords = spoken,
            targetWords = targetSlice,
            chunkStartMs = 30_000L
        )

        assertEquals(setOf(10, 11, 12, 13, 14), aligned.keys)
        assertEquals(30_200L to 30_600L, aligned[10])
        assertEquals(31_750L to 32_400L, aligned[13])
        assertEquals(32_450L to 32_900L, aligned[14])
    }

    @Test
    fun audioSyncEngine_findWordIndexForPositionAppliesAndClampsLiveSyncOffset() {
        val words = listOf(
            SyncedWordEntity(bookId = 1L, wordIndex = 0, paragraphIndex = 0, text = "One", startMs = 0L, endMs = 1_000L),
            SyncedWordEntity(bookId = 1L, wordIndex = 1, paragraphIndex = 0, text = "Two", startMs = 1_000L, endMs = 2_000L),
            SyncedWordEntity(bookId = 1L, wordIndex = 2, paragraphIndex = 0, text = "Three", startMs = 2_000L, endMs = 3_000L),
            SyncedWordEntity(bookId = 1L, wordIndex = 3, paragraphIndex = 0, text = "Four", startMs = 3_000L, endMs = 4_000L)
        )

        assertEquals(1, com.example.audio.AudioSyncEngine.findWordIndexForPosition(words, 1_500L, syncOffsetMs = 0L))
        // Positive offset advances highlight when highlighting lags behind audio
        assertEquals(2, com.example.audio.AudioSyncEngine.findWordIndexForPosition(words, 1_500L, syncOffsetMs = 1_200L))
        // Negative offset delays highlight when highlighting is ahead of audio
        assertEquals(0, com.example.audio.AudioSyncEngine.findWordIndexForPosition(words, 1_500L, syncOffsetMs = -1_000L))

        assertEquals(
            com.example.audio.AudioSyncEngine.MIN_SYNC_OFFSET_MS,
            com.example.audio.AudioSyncEngine.clampSyncOffsetMs(-25_000L)
        )
        assertEquals(
            com.example.audio.AudioSyncEngine.MAX_SYNC_OFFSET_MS,
            com.example.audio.AudioSyncEngine.clampSyncOffsetMs(25_000L)
        )
    }

    @Test
    fun mergeChunkTranscripts_reconcilesSpeakerIdsAcrossOverlapSeam() {
        val seg0 = com.example.network.ChunkTranscriptSegment(
            suggestedTitle = "Podcast",
            words = listOf(
                SyncedWordEntity(bookId = 0L, wordIndex = 0, paragraphIndex = 0, text = "Hello", startMs = 100L, endMs = 450L, speakerLabel = "Speaker 1"),
                SyncedWordEntity(bookId = 0L, wordIndex = 1, paragraphIndex = 0, text = "again", startMs = 17_000L, endMs = 17_400L, speakerLabel = "Speaker 2"),
                SyncedWordEntity(bookId = 0L, wordIndex = 2, paragraphIndex = 0, text = "everyone.", startMs = 17_450L, endMs = 18_100L, speakerLabel = "Speaker 2")
            ),
            chunkStartMs = 0L,
            chunkDurationMs = 20_000L,
            overlapLeadingMs = 0L
        )
        // Chunk 1 starts at 15_000ms overlap; local diarizer restarts numbering at Speaker 1 for the same voice that ended seg0 as Speaker 2
        val seg1 = com.example.network.ChunkTranscriptSegment(
            suggestedTitle = "",
            words = listOf(
                SyncedWordEntity(bookId = 0L, wordIndex = 0, paragraphIndex = 0, text = "again", startMs = 2_000L, endMs = 2_400L, speakerLabel = "Speaker 1"),
                SyncedWordEntity(bookId = 0L, wordIndex = 1, paragraphIndex = 0, text = "everyone.", startMs = 2_450L, endMs = 3_100L, speakerLabel = "Speaker 1"),
                SyncedWordEntity(bookId = 0L, wordIndex = 2, paragraphIndex = 0, text = "Today", startMs = 5_200L, endMs = 5_600L, speakerLabel = "Speaker 1")
            ),
            chunkStartMs = 15_000L,
            chunkDurationMs = 20_000L,
            overlapLeadingMs = 5_000L
        )

        val merged = client.mergeChunkTranscripts(
            segments = listOf(seg0, seg1),
            totalDurationMs = 35_000L
        )

        assertEquals(listOf("Hello", "again", "everyone.", "Today"), merged.words.map { it.text })
        assertEquals(listOf("Speaker 1", "Speaker 2", "Speaker 2", "Speaker 2"), merged.words.map { it.speakerLabel })
    }

    @Test
    fun ensureWavFormatBytes_wrapsRawPcmWithValidRiffHeaderAndLeavesWavIntact() {
        val rawPcm = ByteArray(48_000) { (it and 0x3F).toByte() } // 1s at 24kHz 16-bit mono
        val wav = client.ensureWavFormatBytes(rawPcm, "audio/L16;rate=24000")

        assertEquals(44 + rawPcm.size, wav.size)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
        assertEquals("data", String(wav, 36, 4, Charsets.US_ASCII))

        // Already-wrapped WAV is returned unchanged
        val untouched = client.ensureWavFormatBytes(wav, "audio/wav")
        assertTrue(untouched === wav)
    }

    @Test
    fun geminiTtsEngine_planChunksBreaksOnSpeakerAndComputeTimingsMatchesWavDuration() {
        val words = listOf(
            SyncedWordEntity(bookId = 1L, wordIndex = 0, paragraphIndex = 0, text = "Hello", startMs = 0L, endMs = 0L, speakerLabel = "Speaker 1"),
            SyncedWordEntity(bookId = 1L, wordIndex = 1, paragraphIndex = 0, text = "world.", startMs = 0L, endMs = 0L, speakerLabel = "Speaker 1"),
            SyncedWordEntity(bookId = 1L, wordIndex = 2, paragraphIndex = 1, text = "Hi", startMs = 0L, endMs = 0L, speakerLabel = "Speaker 2"),
            SyncedWordEntity(bookId = 1L, wordIndex = 3, paragraphIndex = 1, text = "back!", startMs = 0L, endMs = 0L, speakerLabel = "Speaker 2")
        )

        val planned = com.example.audio.GeminiTtsEngine.planChunks(words)
        assertEquals(2, planned.size)
        assertEquals("Hello world.", planned[0].text)
        assertEquals("Hi back!", planned[1].text)

        val pcmSamples = ByteArray(24_000 * 2 * 2) // 2 seconds at 24kHz 16-bit mono
        val wavBytes = client.ensureWavFormatBytes(pcmSamples, "audio/L16;rate=24000")
        val (spans, durationMs) = com.example.audio.GeminiTtsEngine.computeChunkWordTimingsFromWavBytes(
            chunkWords = planned[0].words,
            wavBytes = wavBytes
        )
        assertEquals(2, spans.size)
        assertEquals(2_000L, durationMs)
        assertTrue(spans[0].first < spans[1].first)
        assertTrue(spans[1].last <= 2_000L)
    }

    @Test
    fun wordEditHelper_preservesSpeakerLabelOnEditedWords() {
        val original = listOf(
            SyncedWordEntity(id = 1L, bookId = 9L, wordIndex = 0, paragraphIndex = 0, text = "Heelo", startMs = 100L, endMs = 450L, speakerLabel = "Host")
        )
        val edited = com.example.data.local.WordEditHelper.applyEditedRange(
            allWords = original,
            startWordIndex = 0,
            endWordIndex = 0,
            editedText = "Hello there"
        )!!
        assertEquals(listOf("Host", "Host"), edited.map { it.speakerLabel })
    }

    @Test
    fun geminiPipelineModels_routesSyncAndPdfToLatestFlashLite() {
        assertEquals(
            "gemini-3.5-flash-lite",
            com.example.data.preferences.GeminiPipelineModels.LATEST_FLASH_LITE
        )
        assertEquals(
            GeminiModelOption.FLASH_LITE.modelId,
            com.example.data.preferences.GeminiPipelineModels.LATEST_FLASH_LITE
        )
        assertEquals(
            "gemini-3.5-transcribe",
            com.example.data.preferences.GeminiPipelineModels.TRANSCRIBE_PRIMARY
        )
    }

    @Test
    fun acousticTimestampCalibrator_buildsSpeechProfileAndCalibratesSparseTimings() {
        // 4 seconds (160 frames x 25ms): 1s quiet, 2s loud speech, 1s quiet
        val frames = (0 until 160).map { idx ->
            if (idx in 40 until 120) 2_800.0 else 45.0
        }
        val profile = com.example.network.AcousticTimestampCalibrator.buildSpeechProfileFromFrameRms(
            frameRmsValues = frames,
            frameDurationMs = 25L,
            chunkDurationMs = 4_000L
        )
        assertTrue(profile != null)
        val nonNullProfile = profile!!
        assertEquals(1_000L, nonNullProfile.speechStartMs)
        assertEquals(3_000L, nonNullProfile.speechEndMs)

        // Sparse timestamps drifting past speechEndMs get pulled back inside voiced window
        val rawSparse = mapOf(
            0 to (1_050L to 1_300L),
            3 to (2_400L to 2_800L),
            6 to (3_700L to 3_950L)
        )
        val calibrated = com.example.network.AcousticTimestampCalibrator.calibrateSparseTimings(
            timings = rawSparse,
            chunkDurationMs = 4_000L,
            profile = nonNullProfile
        )
        assertEquals(3, calibrated.size)
        assertTrue(calibrated[6]!!.second <= 3_100L)
        assertTrue(calibrated[0]!!.first < calibrated[3]!!.first)
        assertTrue(calibrated[3]!!.first < calibrated[6]!!.first)
    }
}

