package com.example.network

import android.util.Log
import com.example.data.local.SyncedWordEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private const val TAG = "GeminiAiService"

enum class TranscriptionStage {
    PREPARING,
    UPLOADING,
    TRANSCRIBING,
    SAVING
}

data class TranscriptionResult(
    val suggestedTitle: String,
    val words: List<SyncedWordEntity>,
    val computedDurationMs: Long
)

data class PdfAiExtractionResult(
    val suggestedTitle: String,
    val extractedText: String
)

class GeminiTranscriptionClient {

    companion object {
        private const val MODEL_NAME = "gemini-3.8-flash"
        private const val MAX_INLINE_BYTES = 19L * 1024L * 1024L
        private const val REQUEST_TIMEOUT_MS = 60_000L
    }

    private val transcriptionSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "suggestedTitle" to Schema.string(description = "A concise, clean title for the recording"),
                "paragraphs" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "words" to Schema.array(
                                items = Schema.obj(
                                    properties = mapOf(
                                        "word" to Schema.string(description = "Single spoken word including attached punctuation"),
                                        "startMs" to Schema.integer(description = "Start time in integer milliseconds"),
                                        "endMs" to Schema.integer(description = "End time in integer milliseconds")
                                    )
                                ),
                                description = "Ordered spoken words in this paragraph"
                            )
                        )
                    ),
                    description = "Natural readable paragraphs of synced words"
                )
            )
        )
    }

    private val pdfSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "suggestedTitle" to Schema.string(description = "Title of the document"),
                "paragraphs" to Schema.array(
                    items = Schema.string(description = "Clean paragraph text in natural reading order"),
                    description = "Extracted paragraphs from all pages"
                )
            )
        )
    }

    private val transcriptionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.1f
                responseMimeType = "application/json"
                responseSchema = transcriptionSchema
            }
        )
    }

    private val pdfExtractionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.1f
                responseMimeType = "application/json"
                responseSchema = pdfSchema
            }
        )
    }

    private val companionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.5f
            }
        )
    }

    suspend fun transcribeAndSyncAudio(
        audioFile: File,
        mimeType: String,
        providedText: String?,
        durationMs: Long,
        onStage: (TranscriptionStage) -> Unit
    ): Result<TranscriptionResult> = withContext(Dispatchers.IO) {
        if (!audioFile.exists() || audioFile.length() == 0L) {
            return@withContext Result.failure(
                IllegalStateException("Selected audio file could not be read.")
            )
        }
        if (audioFile.length() > MAX_INLINE_BYTES) {
            return@withContext Result.failure(
                IllegalStateException("Audio file exceeds the 19 MB inline limit. Please trim or compress to a shorter clip.")
            )
        }

        try {
            onStage(TranscriptionStage.PREPARING)
            val audioBytes = audioFile.readBytes()
            val prompt = buildPrompt(providedText, durationMs)

            onStage(TranscriptionStage.TRANSCRIBING)
            val response = withTimeout(REQUEST_TIMEOUT_MS) {
                transcriptionModel.generateContent(
                    content {
                        inlineData(audioBytes, mimeType)
                        text(prompt)
                    }
                )
            }

            val rawJson = response.text?.trim()
                ?: throw IllegalStateException("Gemini returned an empty transcription response.")

            Result.success(parseTranscriptionJson(rawJson, providedText, durationMs))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Audio transcription timed out", e)
            Result.failure(
                IllegalStateException("Gemini transcription timed out after 60 seconds. Try a shorter audio clip.")
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI audio transcription failed", e)
            Result.failure(
                IllegalStateException(e.localizedMessage ?: "Gemini transcription failed.")
            )
        }
    }

    suspend fun extractTextFromPdf(
        pdfFile: File,
        onStage: (TranscriptionStage) -> Unit
    ): Result<PdfAiExtractionResult> = withContext(Dispatchers.IO) {
        if (!pdfFile.exists() || pdfFile.length() == 0L) {
            return@withContext Result.failure(
                IllegalStateException("Selected PDF file could not be read.")
            )
        }
        if (pdfFile.length() > MAX_INLINE_BYTES) {
            return@withContext Result.failure(
                IllegalStateException("PDF file exceeds the 19 MB inline limit for Gemini Vision OCR.")
            )
        }

        try {
            onStage(TranscriptionStage.PREPARING)
            val pdfBytes = pdfFile.readBytes()

            onStage(TranscriptionStage.TRANSCRIBING)
            val response = withTimeout(REQUEST_TIMEOUT_MS) {
                pdfExtractionModel.generateContent(
                    content {
                        inlineData(pdfBytes, "application/pdf")
                        text(
                            "Extract all readable book or document text from every page of this PDF in natural reading order, preserving paragraphs cleanly. Omit running page numbers or decorative headers and footers."
                        )
                    }
                )
            }

            val rawJson = response.text?.trim()
                ?: throw IllegalStateException("Gemini returned an empty PDF extraction response.")

            val parsed = JSONObject(rawJson)
            val title = parsed.optString("suggestedTitle", "").trim()
            val pArr = parsed.optJSONArray("paragraphs") ?: JSONArray()
            val paragraphs = (0 until pArr.length())
                .map { pArr.optString(it, "").trim() }
                .filter { it.isNotEmpty() }

            if (paragraphs.isEmpty()) {
                throw IllegalStateException("No readable text could be extracted from this PDF.")
            }

            Result.success(
                PdfAiExtractionResult(
                    suggestedTitle = title,
                    extractedText = paragraphs.joinToString("\n\n")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "PDF extraction timed out", e)
            Result.failure(
                IllegalStateException("PDF OCR timed out after 60 seconds. Please try a smaller PDF.")
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI PDF OCR failed", e)
            Result.failure(
                IllegalStateException(e.localizedMessage ?: "Gemini could not extract text from this PDF.")
            )
        }
    }

    fun streamReadingInsight(prompt: String): Flow<String> {
        return companionModel.generateContentStream(prompt).mapNotNull { chunk ->
            chunk.text
        }
    }

    private fun buildPrompt(providedText: String?, durationMs: Long): String {
        val durationHint = if (durationMs > 0L) {
            "The total audio duration is approximately $durationMs milliseconds."
        } else {
            "Estimate accurate timestamps in milliseconds from the audio waveform."
        }

        return if (providedText.isNullOrBlank()) {
            """
            Listen carefully to the entire audio recording and transcribe every spoken word accurately.
            $durationHint
            Group the transcript into natural readable paragraphs.
            For EVERY word in each paragraph, provide precise startMs and endMs timestamps in integer milliseconds matching when that word is spoken in the audio.
            Preserve natural punctuation attached to each word (for example, "hello," or "world.").
            Ensure timestamps are strictly non-decreasing across words and fit within the audio duration.
            Also propose a concise, clean title for this audio in suggestedTitle.
            """.trimIndent()
        } else {
            """
            You are performing word-level forced alignment between the provided audio recording and the exact user transcript below.
            $durationHint
            Preserve the user's exact words and paragraph breaks as faithfully as possible, and align every single word with accurate startMs and endMs integer timestamps in milliseconds corresponding to when it is spoken in the audio.
            Ensure timestamps are strictly non-decreasing and span the spoken portion of the audio accurately.

            USER TRANSCRIPT:
            $providedText
            """.trimIndent()
        }
    }

    private fun parseTranscriptionJson(
        rawJson: String,
        providedText: String?,
        durationMs: Long
    ): TranscriptionResult {
        val parsed = JSONObject(rawJson)
        val suggestedTitle = parsed.optString("suggestedTitle", "").trim()
        val paragraphsArray = parsed.optJSONArray("paragraphs")
            ?: throw IllegalStateException("Transcription JSON missing paragraphs array.")

        val rawWords = mutableListOf<SyncedWordEntity>()
        var runningIndex = 0

        for (p in 0 until paragraphsArray.length()) {
            val pObj = paragraphsArray.optJSONObject(p) ?: continue
            val wordsArr = pObj.optJSONArray("words") ?: continue
            for (w in 0 until wordsArr.length()) {
                val wObj = wordsArr.optJSONObject(w) ?: continue
                val wordText = wObj.optString("word", "").trim()
                if (wordText.isEmpty()) continue
                val startMs = wObj.optLong("startMs", 0L).coerceAtLeast(0L)
                val endMs = wObj.optLong("endMs", startMs + 250L).coerceAtLeast(startMs + 60L)
                rawWords.add(
                    SyncedWordEntity(
                        bookId = 0L,
                        wordIndex = runningIndex++,
                        paragraphIndex = p,
                        text = wordText,
                        startMs = startMs,
                        endMs = endMs
                    )
                )
            }
        }

        if (rawWords.isEmpty()) {
            if (!providedText.isNullOrBlank()) {
                val fallback = distributeTextAcrossDuration(providedText, durationMs)
                return TranscriptionResult(
                    suggestedTitle = suggestedTitle,
                    words = fallback,
                    computedDurationMs = durationMs.coerceAtLeast(fallback.lastOrNull()?.endMs ?: 0L)
                )
            }
            throw IllegalStateException("No spoken words were detected in the audio file.")
        }

        val sanitized = sanitizeTimestamps(rawWords, durationMs)
        val finalDuration = maxOf(durationMs, sanitized.lastOrNull()?.endMs ?: 0L)
        return TranscriptionResult(
            suggestedTitle = suggestedTitle,
            words = sanitized,
            computedDurationMs = finalDuration
        )
    }

    private fun sanitizeTimestamps(
        words: List<SyncedWordEntity>,
        audioDurationMs: Long
    ): List<SyncedWordEntity> {
        if (words.isEmpty()) return emptyList()
        val maxEnd = words.maxOf { it.endMs }
        val scale = if (audioDurationMs > 0L && maxEnd > audioDurationMs * 1.15) {
            audioDurationMs.toDouble() / maxEnd.toDouble()
        } else {
            1.0
        }

        var prevStart = 0L
        return words.mapIndexed { idx, w ->
            var s = (w.startMs * scale).toLong().coerceAtLeast(prevStart)
            var e = (w.endMs * scale).toLong().coerceAtLeast(s + 80L)
            if (audioDurationMs > 0L) {
                s = s.coerceAtMost((audioDurationMs - 60L).coerceAtLeast(0L))
                e = e.coerceAtMost(audioDurationMs).coerceAtLeast(s + 40L)
            }
            prevStart = s
            w.copy(wordIndex = idx, startMs = s, endMs = e)
        }
    }

    private fun distributeTextAcrossDuration(
        text: String,
        durationMs: Long
    ): List<SyncedWordEntity> {
        val paragraphs = text.split(Regex("\\n\\s*\\n")).map { it.trim() }.filter { it.isNotEmpty() }
        val pairs = mutableListOf<Pair<Int, String>>()
        paragraphs.forEachIndexed { pIdx, p ->
            p.split(Regex("\\s+")).filter { it.isNotEmpty() }.forEach { token ->
                pairs.add(pIdx to token)
            }
        }
        if (pairs.isEmpty()) return emptyList()
        val totalMs = if (durationMs > 0L) durationMs else pairs.size * 340L
        val totalWeight = pairs.sumOf { (_, token) -> token.length.coerceAtLeast(2) }.toDouble()
        var cursor = 0.0
        return pairs.mapIndexed { idx, (pIdx, token) ->
            val weight = token.length.coerceAtLeast(2) / totalWeight
            val start = cursor.toLong()
            cursor += weight * totalMs
            val end = cursor.toLong().coerceAtLeast(start + 80L)
            SyncedWordEntity(
                bookId = 0L,
                wordIndex = idx,
                paragraphIndex = pIdx,
                text = token,
                startMs = start,
                endMs = end
            )
        }
    }
}
