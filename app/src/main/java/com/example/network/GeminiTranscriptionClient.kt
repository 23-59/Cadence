package com.example.network

import android.util.Base64
import android.util.Log
import com.example.R
import com.example.data.local.SyncedWordEntity
import com.example.data.local.TextWordTokenizer
import com.example.data.preferences.GeminiModelOption
import com.example.util.LocalizedAppException
import com.example.util.UiText
import com.example.util.toUiText
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "GeminiAiService"

enum class TranscriptionStage {
    PREPARING,
    UPLOADING,
    TRANSCRIBING,
    AUDITING,
    SAVING
}

enum class TranscriptionLanguageHint(val storageKey: String, val promptDirective: String) {
    AUTO(
        storageKey = "auto",
        promptDirective = "Detect the spoken language(s) naturally and transcribe strictly in the exact language(s) spoken (e.g., English in Latin script, Persian in standard Persian script) without translating."
    ),
    ENGLISH(
        storageKey = "en",
        promptDirective = "The primary spoken language is English. Transcribe verbatim using standard English spelling and punctuation; preserve any brief non-English phrases verbatim."
    ),
    PERSIAN(
        storageKey = "fa",
        promptDirective = "The primary spoken language is Persian (فارسی). Transcribe verbatim in standard Persian script using Persian letters (ی and ک) and natural half-spaces/ZWNJ (نیم‌فاصله, e.g., می‌رود, کتاب‌ها, نمی‌دانم); never romanize or translate. Preserve occasional English names or technical loanwords accurately."
    ),
    BILINGUAL_EN_FA(
        storageKey = "en_fa",
        promptDirective = "The audio mixes English and Persian (فارسی). Transcribe English words in Latin script and Persian words in standard Persian script (ی/ک and natural نیم‌فاصله) verbatim at the exact moment spoken without translating."
    );

    companion object {
        fun fromKey(key: String?): TranscriptionLanguageHint =
            entries.firstOrNull { it.storageKey == key } ?: AUTO
    }
}

data class TranscriptionHints(
    val languageHint: TranscriptionLanguageHint = TranscriptionLanguageHint.AUTO,
    val customGlossary: String = ""
) {
    fun normalizedGlossaryTerms(): List<String> = customGlossary
        .split(',', '،', ';', '؛', '\n', '\r')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .take(40)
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

data class GeminiConnectionTestResult(
    val model: GeminiModelOption,
    val latencyMs: Long
)

sealed interface GeminiConnectionTestState {
    data object Idle : GeminiConnectionTestState
    data object Testing : GeminiConnectionTestState
    data class Success(val model: GeminiModelOption, val latencyMs: Long) : GeminiConnectionTestState
    data class Failure(val message: UiText) : GeminiConnectionTestState
}

class GeminiApiKeyMissingException : IllegalStateException(
    "Gemini API key is not set. Add your personal API key in AI Settings."
)

internal data class ChunkTranscriptSegment(
    val suggestedTitle: String,
    val words: List<SyncedWordEntity>,
    val chunkStartMs: Long,
    val chunkDurationMs: Long,
    val overlapLeadingMs: Long = 0L
)

private data class GenerateContentPayload(
    val text: String,
    val finishReason: String
)

private class MaxTokensTruncatedException : RuntimeException("Gemini response reached MAX_TOKENS limit.")

private class GeminiHttpException(
    val statusCode: Int,
    val rawErrorMessage: String,
    val uiText: UiText
) : RuntimeException("Gemini API error (HTTP $statusCode): $rawErrorMessage")

class GeminiTranscriptionClient {

    companion object {
        private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
        private const val FILES_UPLOAD_URL = "https://generativelanguage.googleapis.com/upload/v1beta/files"
        private const val FILES_BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
        private const val MAX_INLINE_BYTES = 19L * 1024L * 1024L
        private const val SINGLE_CHUNK_FAST_PATH_MS = 32_000L
        private const val CHUNK_REQUEST_TIMEOUT_MS = 180_000L
        private const val FILES_API_REQUEST_TIMEOUT_MS = 300_000L
        private const val PDF_REQUEST_TIMEOUT_MS = 120_000L
        private const val CONNECTION_TEST_TIMEOUT_MS = 15_000L
        private const val MAX_CHUNK_RETRIES = 3
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .readTimeout(65, TimeUnit.SECONDS)
            .callTimeout(70, TimeUnit.SECONDS)
            .build()
    }

    private val longRunningHttpClient: OkHttpClient by lazy {
        httpClient.newBuilder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(180, TimeUnit.SECONDS)
            .readTimeout(240, TimeUnit.SECONDS)
            .callTimeout(270, TimeUnit.SECONDS)
            .build()
    }

    private fun buildTranscriptionSchemaJson(): JSONObject = JSONObject().apply {
        put("type", "OBJECT")
        put(
            "properties",
            JSONObject().apply {
                put(
                    "suggestedTitle",
                    JSONObject().apply {
                        put("type", "STRING")
                        put("description", "A concise, clean title for the recording")
                    }
                )
                put(
                    "paragraphs",
                    JSONObject().apply {
                        put("type", "ARRAY")
                        put("description", "Natural readable paragraphs of synced words")
                        put(
                            "items",
                            JSONObject().apply {
                                put("type", "OBJECT")
                                put(
                                    "properties",
                                    JSONObject().apply {
                                        put(
                                            "words",
                                            JSONObject().apply {
                                                put("type", "ARRAY")
                                                put("description", "Ordered spoken words in this paragraph")
                                                put(
                                                    "items",
                                                    JSONObject().apply {
                                                        put("type", "OBJECT")
                                                        put(
                                                            "properties",
                                                            JSONObject().apply {
                                                                put(
                                                                    "word",
                                                                    JSONObject().apply {
                                                                        put("type", "STRING")
                                                                        put("description", "Single spoken word including attached punctuation")
                                                                    }
                                                                )
                                                                put(
                                                                    "startMs",
                                                                    JSONObject().apply {
                                                                        put("type", "INTEGER")
                                                                        put("description", "Start time in integer milliseconds")
                                                                    }
                                                                )
                                                                put(
                                                                    "endMs",
                                                                    JSONObject().apply {
                                                                        put("type", "INTEGER")
                                                                        put("description", "End time in integer milliseconds")
                                                                    }
                                                                )
                                                            }
                                                        )
                                                        put("required", JSONArray(listOf("word", "startMs", "endMs")))
                                                    }
                                                )
                                            }
                                        )
                                    }
                                )
                                put("required", JSONArray(listOf("words")))
                            }
                        )
                    }
                )
            }
        )
        put("required", JSONArray(listOf("suggestedTitle", "paragraphs")))
    }

    private fun buildDraftSchemaJson(): JSONObject = JSONObject().apply {
        put("type", "OBJECT")
        put(
            "properties",
            JSONObject().apply {
                put(
                    "suggestedTitle",
                    JSONObject().apply {
                        put("type", "STRING")
                        put("description", "A concise, clean title for the recording")
                    }
                )
                put(
                    "transcript",
                    JSONObject().apply {
                        put("type", "STRING")
                        put("description", "Exact verbatim spoken transcript grouped into natural paragraphs separated by blank lines")
                    }
                )
            }
        )
        put("required", JSONArray(listOf("suggestedTitle", "transcript")))
    }

    private fun buildAlignmentSchemaJson(): JSONObject = JSONObject().apply {
        put("type", "OBJECT")
        put(
            "properties",
            JSONObject().apply {
                put(
                    "suggestedTitle",
                    JSONObject().apply {
                        put("type", "STRING")
                        put("description", "A concise title derived from the recording")
                    }
                )
                put(
                    "alignments",
                    JSONObject().apply {
                        put("type", "ARRAY")
                        put("description", "Word timing entries keyed by exact token index")
                        put(
                            "items",
                            JSONObject().apply {
                                put("type", "OBJECT")
                                put(
                                    "properties",
                                    JSONObject().apply {
                                        put(
                                            "index",
                                            JSONObject().apply {
                                                put("type", "INTEGER")
                                                put("description", "Exact zero-based word index from the prompt")
                                            }
                                        )
                                        put(
                                            "startMs",
                                            JSONObject().apply {
                                                put("type", "INTEGER")
                                                put("description", "Start time in integer milliseconds")
                                            }
                                        )
                                        put(
                                            "endMs",
                                            JSONObject().apply {
                                                put("type", "INTEGER")
                                                put("description", "End time in integer milliseconds")
                                            }
                                        )
                                    }
                                )
                                put("required", JSONArray(listOf("index", "startMs", "endMs")))
                            }
                        )
                    }
                )
            }
        )
        put("required", JSONArray(listOf("suggestedTitle", "alignments")))
    }

    private fun buildPdfSchemaJson(): JSONObject = JSONObject().apply {
        put("type", "OBJECT")
        put(
            "properties",
            JSONObject().apply {
                put(
                    "suggestedTitle",
                    JSONObject().apply {
                        put("type", "STRING")
                        put("description", "Title of the document")
                    }
                )
                put(
                    "paragraphs",
                    JSONObject().apply {
                        put("type", "ARRAY")
                        put("description", "Extracted paragraphs from all pages")
                        put(
                            "items",
                            JSONObject().apply {
                                put("type", "STRING")
                                put("description", "Clean paragraph text in natural reading order")
                            }
                        )
                    }
                )
            }
        )
        put("required", JSONArray(listOf("suggestedTitle", "paragraphs")))
    }

    suspend fun testConnection(
        apiKey: String,
        model: GeminiModelOption
    ): Result<GeminiConnectionTestResult> = withContext(Dispatchers.IO) {
        val cleanedKey = apiKey.trim()
        if (cleanedKey.isEmpty()) {
            return@withContext Result.failure(GeminiApiKeyMissingException())
        }

        val startMs = System.currentTimeMillis()
        try {
            val bodyJson = JSONObject().apply {
                put(
                    "contents",
                    JSONArray().put(
                        JSONObject().put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", "Reply with OK"))
                        )
                    )
                )
                put(
                    "generationConfig",
                    JSONObject().apply {
                        put("temperature", 0.0)
                        put("maxOutputTokens", 256)
                    }
                )
            }

            val request = Request.Builder()
                .url("$BASE_URL/${model.modelId}:generateContent")
                .header("x-goog-api-key", cleanedKey)
                .post(bodyJson.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()

            withTimeout(CONNECTION_TEST_TIMEOUT_MS) {
                executeTestGenerateContent(request)
            }
            val elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            Result.success(GeminiConnectionTestResult(model = model, latencyMs = elapsedMs))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini connection test timed out", e)
            Result.failure(
                LocalizedAppException(
                    UiText.Res(R.string.gemini_error_test_timeout),
                    "Connection test timed out after 15 seconds. Check your network and try again."
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            Log.e(TAG, "Network error during Gemini connection test", e)
            Result.failure(
                LocalizedAppException(
                    e.toUiText(R.string.gemini_error_network),
                    e.localizedMessage ?: "Network error while contacting Gemini API."
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Gemini connection test failed", e)
            Result.failure(
                LocalizedAppException(
                    e.toUiText(R.string.gemini_error_test_failed),
                    e.localizedMessage ?: "Gemini API key verification failed."
                )
            )
        }
    }

    suspend fun transcribeAndSyncAudio(
        audioFile: File,
        mimeType: String,
        providedText: String?,
        durationMs: Long,
        apiKey: String,
        model: GeminiModelOption,
        hints: TranscriptionHints = TranscriptionHints(),
        onStage: (TranscriptionStage) -> Unit,
        onProgress: (completedChunks: Int, totalChunks: Int) -> Unit = { _, _ -> },
        cacheDir: File? = null
    ): Result<TranscriptionResult> = withContext(Dispatchers.IO) {
        val cleanedKey = apiKey.trim()
        if (cleanedKey.isEmpty()) {
            return@withContext Result.failure(GeminiApiKeyMissingException())
        }
        if (!audioFile.exists() || audioFile.length() == 0L) {
            return@withContext Result.failure(
                LocalizedAppException(
                    UiText.Res(R.string.gemini_error_audio_unreadable),
                    "Selected audio file could not be read."
                )
            )
        }

        val workingCacheDir = (cacheDir ?: audioFile.parentFile ?: File(System.getProperty("java.io.tmpdir") ?: "."))
            .apply { mkdirs() }
        cleanupStaleChunkDirectories(workingCacheDir)

        try {
            onStage(TranscriptionStage.PREPARING)
            val exactWords = providedText?.trim()?.takeIf { it.isNotEmpty() }?.let { raw ->
                TextWordTokenizer.tokenizePlainText(raw).also { tokens ->
                    if (tokens.isEmpty()) {
                        throw LocalizedAppException(
                            UiText.Res(R.string.import_error_no_readable_words),
                            "Please enter or extract some text first."
                        )
                    }
                }
            }

            // Only bypass local 24 kHz WAV chunking when aligning user-provided text on a short inline clip.
            // Custom audio transcription always runs through AudioChunker + two-pass verbatim audit.
            val canUseSingleClipFastPath =
                exactWords != null &&
                    durationMs in 1L..SINGLE_CHUNK_FAST_PATH_MS &&
                    audioFile.length() <= MAX_INLINE_BYTES

            if (canUseSingleClipFastPath) {
                try {
                    val singleResult = processSingleInlineAudio(
                        audioFile = audioFile,
                        mimeType = mimeType,
                        exactWords = exactWords,
                        durationMs = durationMs,
                        apiKey = cleanedKey,
                        model = model,
                        hints = hints,
                        onStage = onStage
                    )
                    return@withContext Result.success(singleResult)
                } catch (_: MaxTokensTruncatedException) {
                    Log.w(TAG, "Fast path hit MAX_TOKENS; falling back to chunked processing")
                }
            }

            var chunkPlan: ChunkedAudioPlan? = null
            try {
                chunkPlan = AudioChunker.chunkToWav(
                    audioFile = audioFile,
                    cacheParentDir = workingCacheDir
                )
                val plan = chunkPlan
                val effectiveDurationMs = maxOf(durationMs, plan.totalDurationMs)
                val result = if (exactWords != null) {
                    alignChunkedAudio(
                        chunks = plan.chunks,
                        tempDir = plan.tempDir ?: workingCacheDir,
                        exactWords = exactWords,
                        totalDurationMs = effectiveDurationMs,
                        apiKey = cleanedKey,
                        model = model,
                        onStage = onStage,
                        onProgress = onProgress
                    )
                } else {
                    transcribeChunkedAudio(
                        chunks = plan.chunks,
                        tempDir = plan.tempDir ?: workingCacheDir,
                        totalDurationMs = effectiveDurationMs,
                        apiKey = cleanedKey,
                        model = model,
                        hints = hints,
                        onStage = onStage,
                        onProgress = onProgress
                    )
                }
                return@withContext Result.success(result)
            } catch (e: CancellationException) {
                throw e
            } catch (chunkErr: Exception) {
                // Only fall back to single-shot inline / Files API if chunking itself failed
                // before any Gemini API call failed with an actionable API error.
                if (chunkPlan != null || chunkErr is LocalizedAppException) {
                    throw chunkErr
                }
                Log.w(TAG, "On-device audio chunking failed; falling back to direct/Files API upload", chunkErr)
                val fallbackResult = if (audioFile.length() <= MAX_INLINE_BYTES) {
                    processSingleInlineAudio(
                        audioFile = audioFile,
                        mimeType = mimeType,
                        exactWords = exactWords,
                        durationMs = durationMs,
                        apiKey = cleanedKey,
                        model = model,
                        hints = hints,
                        onStage = onStage
                    )
                } else {
                    processViaGeminiFilesApi(
                        audioFile = audioFile,
                        mimeType = mimeType,
                        exactWords = exactWords,
                        durationMs = durationMs,
                        apiKey = cleanedKey,
                        model = model,
                        hints = hints,
                        onStage = onStage
                    )
                }
                return@withContext Result.success(fallbackResult)
            } finally {
                chunkPlan?.cleanup()
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Audio transcription timed out", e)
            Result.failure(
                LocalizedAppException(
                    UiText.Res(R.string.gemini_error_transcription_timeout),
                    "Gemini transcription timed out. Check your connection or try another model in AI Settings."
                )
            )
        } catch (e: SocketTimeoutException) {
            Log.e(TAG, "Audio transcription socket timed out", e)
            Result.failure(
                LocalizedAppException(
                    UiText.Res(R.string.gemini_error_transcription_timeout),
                    "Gemini transcription timed out. Check your connection or try another model in AI Settings."
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: GeminiHttpException) {
            Log.e(TAG, "Gemini HTTP error during audio transcription", e)
            Result.failure(
                LocalizedAppException(
                    e.uiText,
                    e.message ?: "Gemini transcription failed."
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Gemini REST audio transcription failed", e)
            Result.failure(
                LocalizedAppException(
                    e.toUiText(R.string.gemini_error_transcription_failed),
                    e.localizedMessage ?: "Gemini transcription failed."
                )
            )
        }
    }

    private suspend fun processSingleInlineAudio(
        audioFile: File,
        mimeType: String,
        exactWords: List<SyncedWordEntity>?,
        durationMs: Long,
        apiKey: String,
        model: GeminiModelOption,
        hints: TranscriptionHints,
        onStage: (TranscriptionStage) -> Unit
    ): TranscriptionResult {
        val audioBytes = audioFile.readBytes()
        val base64Audio = Base64.encodeToString(audioBytes, Base64.NO_WRAP)

        if (exactWords != null) {
            val prompt = buildIndexedAlignmentPrompt(exactWords, durationMs)
            val bodyJson = buildInlineMediaRequestJson(
                mimeType = mimeType,
                base64Data = base64Audio,
                prompt = prompt,
                schema = buildAlignmentSchemaJson(),
                temperature = 0.0,
                model = model,
                highAccuracyThinking = true
            )
            onStage(TranscriptionStage.UPLOADING)
            onStage(TranscriptionStage.TRANSCRIBING)
            val payload = executeGenerateContentWithRetry(
                model = model,
                apiKey = apiKey,
                bodyJson = bodyJson,
                timeoutMs = CHUNK_REQUEST_TIMEOUT_MS
            )
            if (payload.finishReason == "MAX_TOKENS") {
                throw MaxTokensTruncatedException()
            }
            return alignWordsFromJson(stripJsonFence(payload.text), exactWords, durationMs)
        }

        // Two-pass verbatim transcription + audio audit for inline fallback
        onStage(TranscriptionStage.UPLOADING)
        onStage(TranscriptionStage.TRANSCRIBING)
        val draftPrompt = buildVerbatimDraftPrompt(
            durationMs = durationMs,
            previousContext = null,
            isChunk = false,
            hints = hints
        )
        val draftBody = buildInlineMediaRequestJson(
            mimeType = mimeType,
            base64Data = base64Audio,
            prompt = draftPrompt,
            schema = buildDraftSchemaJson(),
            temperature = 0.0,
            model = model,
            highAccuracyThinking = true
        )
        val draftPayload = executeGenerateContentWithRetry(
            model = model,
            apiKey = apiKey,
            bodyJson = draftBody,
            timeoutMs = CHUNK_REQUEST_TIMEOUT_MS
        )
        if (draftPayload.finishReason == "MAX_TOKENS") {
            throw MaxTokensTruncatedException()
        }
        val draftParsed = parseDraftJson(stripJsonFence(draftPayload.text))

        onStage(TranscriptionStage.AUDITING)
        val auditPrompt = buildAudioAuditPrompt(
            durationMs = durationMs,
            draftTranscript = draftParsed.transcript,
            previousContext = null,
            isChunk = false,
            hints = hints
        )
        val auditBody = buildInlineMediaRequestJson(
            mimeType = mimeType,
            base64Data = base64Audio,
            prompt = auditPrompt,
            schema = buildTranscriptionSchemaJson(),
            temperature = 0.0,
            model = model,
            highAccuracyThinking = true
        )
        val auditPayload = executeGenerateContentWithRetry(
            model = model,
            apiKey = apiKey,
            bodyJson = auditBody,
            timeoutMs = CHUNK_REQUEST_TIMEOUT_MS
        )
        if (auditPayload.finishReason == "MAX_TOKENS") {
            throw MaxTokensTruncatedException()
        }
        return parseTranscriptionJson(stripJsonFence(auditPayload.text), durationMs)
    }

    private suspend fun processViaGeminiFilesApi(
        audioFile: File,
        mimeType: String,
        exactWords: List<SyncedWordEntity>?,
        durationMs: Long,
        apiKey: String,
        model: GeminiModelOption,
        hints: TranscriptionHints,
        onStage: (TranscriptionStage) -> Unit
    ): TranscriptionResult {
        onStage(TranscriptionStage.UPLOADING)
        val uploaded = uploadFileToGeminiFilesApi(
            file = audioFile,
            mimeType = mimeType,
            apiKey = apiKey
        )
        try {
            awaitGeminiFileActive(
                fileName = uploaded.name,
                apiKey = apiKey
            )
            onStage(TranscriptionStage.TRANSCRIBING)

            if (exactWords != null) {
                val prompt = buildIndexedAlignmentPrompt(exactWords, durationMs)
                val bodyJson = buildFileUriMediaRequestJson(
                    uploaded = uploaded,
                    prompt = prompt,
                    schema = buildAlignmentSchemaJson(),
                    temperature = 0.0,
                    model = model,
                    highAccuracyThinking = false
                )
                val payload = executeGenerateContentWithRetry(
                    model = model,
                    apiKey = apiKey,
                    bodyJson = bodyJson,
                    timeoutMs = FILES_API_REQUEST_TIMEOUT_MS
                )
                return alignWordsFromJson(stripJsonFence(payload.text), exactWords, durationMs)
            }

            val draftBody = buildFileUriMediaRequestJson(
                uploaded = uploaded,
                prompt = buildVerbatimDraftPrompt(
                    durationMs = durationMs,
                    previousContext = null,
                    isChunk = false,
                    hints = hints
                ),
                schema = buildDraftSchemaJson(),
                temperature = 0.0,
                model = model,
                highAccuracyThinking = true
            )
            val draftPayload = executeGenerateContentWithRetry(
                model = model,
                apiKey = apiKey,
                bodyJson = draftBody,
                timeoutMs = FILES_API_REQUEST_TIMEOUT_MS
            )
            val draftParsed = parseDraftJson(stripJsonFence(draftPayload.text))

            onStage(TranscriptionStage.AUDITING)
            val auditBody = buildFileUriMediaRequestJson(
                uploaded = uploaded,
                prompt = buildAudioAuditPrompt(
                    durationMs = durationMs,
                    draftTranscript = draftParsed.transcript,
                    previousContext = null,
                    isChunk = false,
                    hints = hints
                ),
                schema = buildTranscriptionSchemaJson(),
                temperature = 0.0,
                model = model,
                highAccuracyThinking = true
            )
            val auditPayload = executeGenerateContentWithRetry(
                model = model,
                apiKey = apiKey,
                bodyJson = auditBody,
                timeoutMs = FILES_API_REQUEST_TIMEOUT_MS
            )
            return parseTranscriptionJson(stripJsonFence(auditPayload.text), durationMs)
        } finally {
            deleteGeminiFileQuietly(uploaded.name, apiKey)
        }
    }

    private suspend fun transcribeChunkedAudio(
        chunks: List<AudioChunk>,
        tempDir: File,
        totalDurationMs: Long,
        apiKey: String,
        model: GeminiModelOption,
        hints: TranscriptionHints,
        onStage: (TranscriptionStage) -> Unit,
        onProgress: (Int, Int) -> Unit
    ): TranscriptionResult {
        onStage(TranscriptionStage.UPLOADING)
        onStage(TranscriptionStage.TRANSCRIBING)
        onProgress(0, chunks.size)

        val collectedSegments = mutableListOf<ChunkTranscriptSegment>()
        var previousContext: String? = null

        for (index in chunks.indices) {
            coroutineContext.ensureActive()
            val chunk = chunks[index]
            onStage(TranscriptionStage.TRANSCRIBING)
            val chunkSegments = transcribeChunkWithAdaptiveSplit(
                chunk = chunk,
                tempDir = tempDir,
                previousContext = previousContext,
                isMultiChunk = chunks.size > 1,
                apiKey = apiKey,
                model = model,
                hints = hints,
                onStage = onStage,
                splitDepth = 0
            )
            collectedSegments.addAll(chunkSegments)
            val recentWords = chunkSegments.flatMap { it.words }.takeLast(18)
            if (recentWords.isNotEmpty()) {
                previousContext = recentWords.joinToString(" ") { it.text }
            }
            onProgress(index + 1, chunks.size)
        }

        return mergeChunkTranscripts(collectedSegments, totalDurationMs)
    }

    private suspend fun transcribeChunkWithAdaptiveSplit(
        chunk: AudioChunk,
        tempDir: File,
        previousContext: String?,
        isMultiChunk: Boolean,
        apiKey: String,
        model: GeminiModelOption,
        hints: TranscriptionHints,
        onStage: (TranscriptionStage) -> Unit,
        splitDepth: Int
    ): List<ChunkTranscriptSegment> {
        coroutineContext.ensureActive()
        val audioBytes = chunk.file.readBytes()
        val base64Audio = Base64.encodeToString(audioBytes, Base64.NO_WRAP)

        suspend fun splitAndRecurse(): List<ChunkTranscriptSegment>? {
            if (splitDepth >= 2 || chunk.durationMs < 14_000L) return null
            val halves = AudioChunker.splitWavChunkInHalf(
                chunk = chunk,
                outputDir = tempDir,
                overlapMs = 2_000L
            )
            if (halves.isNullOrEmpty()) return null
            Log.w(TAG, "Splitting chunk at ${chunk.startMs}ms into ${halves.size} halves (depth=$splitDepth)")
            return try {
                val out = mutableListOf<ChunkTranscriptSegment>()
                var rollingContext = previousContext
                halves.forEach { half ->
                    onStage(TranscriptionStage.TRANSCRIBING)
                    val halfSegs = transcribeChunkWithAdaptiveSplit(
                        chunk = half,
                        tempDir = tempDir,
                        previousContext = rollingContext,
                        isMultiChunk = true,
                        apiKey = apiKey,
                        model = model,
                        hints = hints,
                        onStage = onStage,
                        splitDepth = splitDepth + 1
                    )
                    out.addAll(halfSegs)
                    val tailWords = halfSegs.flatMap { it.words }.takeLast(18)
                    if (tailWords.isNotEmpty()) {
                        rollingContext = tailWords.joinToString(" ") { it.text }
                    }
                }
                out
            } finally {
                halves.forEach { runCatching { it.file.delete() } }
            }
        }

        // Pass 1: Verbatim Draft (thinking enabled, temperature = 0.0)
        onStage(TranscriptionStage.TRANSCRIBING)
        val draftPrompt = buildVerbatimDraftPrompt(
            durationMs = chunk.durationMs,
            previousContext = previousContext,
            isChunk = isMultiChunk,
            hints = hints
        )
        val draftBody = buildInlineMediaRequestJson(
            mimeType = chunk.mimeType,
            base64Data = base64Audio,
            prompt = draftPrompt,
            schema = buildDraftSchemaJson(),
            temperature = 0.0,
            model = model,
            highAccuracyThinking = true
        )
        val draftPayload = executeGenerateContentWithRetry(
            model = model,
            apiKey = apiKey,
            bodyJson = draftBody,
            timeoutMs = CHUNK_REQUEST_TIMEOUT_MS
        )
        if (draftPayload.finishReason == "MAX_TOKENS") {
            splitAndRecurse()?.let { return it }
        }
        val draftParsed = runCatching {
            parseDraftJson(stripJsonFence(draftPayload.text))
        }.getOrElse { parseErr ->
            splitAndRecurse()?.let { return it }
            throw parseErr
        }

        if (isMultiChunk && draftParsed.transcript.isBlank()) {
            return listOf(
                ChunkTranscriptSegment(
                    suggestedTitle = draftParsed.suggestedTitle,
                    words = emptyList(),
                    chunkStartMs = chunk.startMs,
                    chunkDurationMs = chunk.durationMs,
                    overlapLeadingMs = chunk.overlapLeadingMs
                )
            )
        }

        // Pass 2: Audio Audit & Word-Level Timestamp Verification
        onStage(TranscriptionStage.AUDITING)
        val auditPrompt = buildAudioAuditPrompt(
            durationMs = chunk.durationMs,
            draftTranscript = draftParsed.transcript,
            previousContext = previousContext,
            isChunk = isMultiChunk,
            hints = hints
        )
        val auditBody = buildInlineMediaRequestJson(
            mimeType = chunk.mimeType,
            base64Data = base64Audio,
            prompt = auditPrompt,
            schema = buildTranscriptionSchemaJson(),
            temperature = 0.0,
            model = model,
            highAccuracyThinking = true
        )
        val auditPayload = executeGenerateContentWithRetry(
            model = model,
            apiKey = apiKey,
            bodyJson = auditBody,
            timeoutMs = CHUNK_REQUEST_TIMEOUT_MS
        )
        if (auditPayload.finishReason == "MAX_TOKENS") {
            splitAndRecurse()?.let { return it }
        }

        val strippedAudit = stripJsonFence(auditPayload.text)
        return try {
            val parsed = parseChunkTranscriptionJson(
                rawJson = strippedAudit,
                chunkDurationMs = chunk.durationMs,
                allowEmpty = isMultiChunk
            )
            val calibratedWords = AcousticTimestampCalibrator.calibrateChunkWords(
                words = parsed.words,
                chunkDurationMs = chunk.durationMs,
                profile = chunk.speechProfile
            )
            val resolvedTitle = parsed.suggestedTitle.ifBlank { draftParsed.suggestedTitle }
            listOf(
                ChunkTranscriptSegment(
                    suggestedTitle = resolvedTitle,
                    words = calibratedWords,
                    chunkStartMs = chunk.startMs,
                    chunkDurationMs = chunk.durationMs,
                    overlapLeadingMs = chunk.overlapLeadingMs
                )
            )
        } catch (jsonErr: Exception) {
            splitAndRecurse()?.let { return it }
            throw jsonErr
        }
    }

    private suspend fun alignChunkedAudio(
        chunks: List<AudioChunk>,
        tempDir: File,
        exactWords: List<SyncedWordEntity>,
        totalDurationMs: Long,
        apiKey: String,
        model: GeminiModelOption,
        onStage: (TranscriptionStage) -> Unit,
        onProgress: (Int, Int) -> Unit
    ): TranscriptionResult {
        onStage(TranscriptionStage.UPLOADING)
        onStage(TranscriptionStage.TRANSCRIBING)
        onProgress(0, chunks.size)

        val timingsByIndex = mutableMapOf<Int, Pair<Long, Long>>()
        var suggestedTitle = ""
        var wordCursor = 0
        var rollingWps = 2.4

        for (index in chunks.indices) {
            coroutineContext.ensureActive()
            if (wordCursor > exactWords.lastIndex) {
                onProgress(chunks.size, chunks.size)
                break
            }
            val chunk = chunks[index]
            val remainingWords = exactWords.size - wordCursor
            val expectedWords = ((chunk.durationMs / 1000.0) * rollingWps)
                .roundToInt()
                .coerceAtLeast(18)
            val leadContextCount = if (index > 0 && wordCursor > 0) minOf(10, wordCursor) else 0
            val sliceStart = wordCursor - leadContextCount
            val forwardWindow = when {
                index == chunks.lastIndex -> remainingWords.coerceAtMost(720)
                index == 0 -> (expectedWords * 3.0).roundToInt().coerceIn(180, 520).coerceAtMost(remainingWords)
                else -> (expectedWords * 2.2).roundToInt().coerceIn(120, 380).coerceAtMost(remainingWords)
            }
            val candidateSlice = exactWords.subList(
                sliceStart,
                (wordCursor + forwardWindow).coerceAtMost(exactWords.size)
            )

            val chunkResult = alignSingleChunkWithAdaptiveSplit(
                chunk = chunk,
                tempDir = tempDir,
                candidateSlice = candidateSlice,
                isLastChunk = index == chunks.lastIndex,
                apiKey = apiKey,
                model = model,
                splitDepth = 0
            )
            if (suggestedTitle.isBlank() && chunkResult.suggestedTitle.isNotBlank()) {
                suggestedTitle = chunkResult.suggestedTitle
            }

            val filteredTimings = filterOutlierAlignmentJumps(chunkResult.timings)
            val forwardMatchedCount = filteredTimings.keys.count { it >= wordCursor }
            val hasSpeech = chunk.speechProfile?.voicedIntervals?.isNotEmpty() != false
            val needsSequenceFallback = hasSpeech &&
                candidateSlice.isNotEmpty() &&
                forwardMatchedCount < maxOf(5, (expectedWords * 0.42).roundToInt())

            val resolvedChunkTimings = if (needsSequenceFallback) {
                Log.w(
                    TAG,
                    "Low alignment coverage ($forwardMatchedCount/$expectedWords) on chunk $index; running verbatim sequence alignment fallback"
                )
                runCatching {
                    transcribeAndSequenceAlignFallback(
                        chunk = chunk,
                        candidateSlice = candidateSlice,
                        apiKey = apiKey,
                        model = model
                    )
                }.getOrElse { emptyMap() }
                    .let { fallbackMap ->
                        if (fallbackMap.count { it.key >= wordCursor } > forwardMatchedCount) {
                            fallbackMap
                        } else {
                            filteredTimings
                        }
                    }
            } else {
                filteredTimings
            }

            if (resolvedChunkTimings.isNotEmpty()) {
                var maxMatched = wordCursor - 1
                var chunkMatchedForward = 0
                resolvedChunkTimings.forEach { (idx, span) ->
                    if (idx in exactWords.indices && (idx >= wordCursor || idx !in timingsByIndex)) {
                        if (idx >= wordCursor || idx !in timingsByIndex) {
                            timingsByIndex[idx] = span
                        }
                        if (idx >= wordCursor) {
                            chunkMatchedForward++
                            if (idx > maxMatched) maxMatched = idx
                        }
                    }
                }
                if (maxMatched >= wordCursor) {
                    val elapsedWords = (maxMatched - wordCursor + 1).coerceAtLeast(chunkMatchedForward)
                    val nonOverlapSec = ((chunk.durationMs - chunk.overlapLeadingMs).coerceAtLeast(5_000L)) / 1000.0
                    val chunkWps = (elapsedWords.toDouble() / nonOverlapSec).coerceIn(1.2, 4.5)
                    rollingWps = (rollingWps * 0.6) + (chunkWps * 0.4)
                    wordCursor = (maxMatched + 1).coerceAtMost(exactWords.size)
                }
            }
            onProgress(index + 1, chunks.size)
        }

        return alignWordsFromAnchors(
            suggestedTitle = suggestedTitle,
            timingsByIndex = timingsByIndex,
            exactWords = exactWords,
            durationMs = totalDurationMs
        )
    }

    private fun filterOutlierAlignmentJumps(
        timings: Map<Int, Pair<Long, Long>>
    ): Map<Int, Pair<Long, Long>> {
        if (timings.size < 4) return timings
        val sortedKeys = timings.keys.sorted()
        val kept = linkedMapOf<Int, Pair<Long, Long>>()
        var lastKeptKey = -1
        for (i in sortedKeys.indices) {
            val key = sortedKeys[i]
            val gapFromPrev = if (lastKeptKey >= 0) key - lastKeptKey else 0
            if (gapFromPrev > 24 && i > sortedKeys.size / 2) {
                val neighborCount = sortedKeys.count { it in key..(key + 10) }
                if (neighborCount < 3) {
                    continue
                }
            }
            kept[key] = timings.getValue(key)
            lastKeptKey = key
        }
        return kept
    }

    private suspend fun transcribeAndSequenceAlignFallback(
        chunk: AudioChunk,
        candidateSlice: List<SyncedWordEntity>,
        apiKey: String,
        model: GeminiModelOption
    ): Map<Int, Pair<Long, Long>> {
        coroutineContext.ensureActive()
        val audioBytes = chunk.file.readBytes()
        val base64Audio = Base64.encodeToString(audioBytes, Base64.NO_WRAP)
        val prompt = buildAudioAuditPrompt(
            durationMs = chunk.durationMs,
            draftTranscript = "",
            previousContext = null,
            isChunk = true,
            hints = TranscriptionHints()
        )
        val bodyJson = buildInlineMediaRequestJson(
            mimeType = chunk.mimeType,
            base64Data = base64Audio,
            prompt = prompt,
            schema = buildTranscriptionSchemaJson(),
            temperature = 0.0,
            model = model,
            highAccuracyThinking = true
        )
        val payload = executeGenerateContentWithRetry(
            model = model,
            apiKey = apiKey,
            bodyJson = bodyJson,
            timeoutMs = CHUNK_REQUEST_TIMEOUT_MS
        )
        val parsed = parseChunkTranscriptionJson(
            rawJson = stripJsonFence(payload.text),
            chunkDurationMs = chunk.durationMs,
            allowEmpty = true
        )
        if (parsed.words.isEmpty()) return emptyMap()
        val calibratedSpoken = AcousticTimestampCalibrator.calibrateChunkWords(
            words = parsed.words,
            chunkDurationMs = chunk.durationMs,
            profile = chunk.speechProfile
        )
        return WordSequenceAligner.alignTranscriptToTargetWords(
            spokenWords = calibratedSpoken,
            targetWords = candidateSlice,
            chunkStartMs = chunk.startMs
        )
    }

    private data class ChunkAlignmentOutput(
        val suggestedTitle: String,
        val timings: Map<Int, Pair<Long, Long>>
    )

    private suspend fun alignSingleChunkWithAdaptiveSplit(
        chunk: AudioChunk,
        tempDir: File,
        candidateSlice: List<SyncedWordEntity>,
        isLastChunk: Boolean,
        apiKey: String,
        model: GeminiModelOption,
        splitDepth: Int
    ): ChunkAlignmentOutput {
        coroutineContext.ensureActive()
        val audioBytes = chunk.file.readBytes()
        val base64Audio = Base64.encodeToString(audioBytes, Base64.NO_WRAP)
        val prompt = buildChunkedAlignmentPrompt(
            candidateWords = candidateSlice,
            chunkDurationMs = chunk.durationMs,
            isFinalSegment = isLastChunk
        )
        val bodyJson = buildInlineMediaRequestJson(
            mimeType = chunk.mimeType,
            base64Data = base64Audio,
            prompt = prompt,
            schema = buildAlignmentSchemaJson(),
            temperature = 0.0,
            model = model,
            highAccuracyThinking = true
        )

        val payload = executeGenerateContentWithRetry(
            model = model,
            apiKey = apiKey,
            bodyJson = bodyJson,
            timeoutMs = CHUNK_REQUEST_TIMEOUT_MS
        )

        if (payload.finishReason == "MAX_TOKENS" && splitDepth < 2 && chunk.durationMs >= 14_000L) {
            val halves = AudioChunker.splitWavChunkInHalf(chunk, tempDir, overlapMs = 2_000L)
            if (!halves.isNullOrEmpty()) {
                return try {
                    val combined = mutableMapOf<Int, Pair<Long, Long>>()
                    var title = ""
                    var cursorPos = 0
                    halves.forEachIndexed { hIdx, half ->
                        if (cursorPos >= candidateSlice.size) return@forEachIndexed
                        val subStart = (cursorPos - if (hIdx > 0) 6 else 0).coerceAtLeast(0)
                        val subSlice = candidateSlice.subList(subStart, candidateSlice.size)
                        val res = alignSingleChunkWithAdaptiveSplit(
                            chunk = half,
                            tempDir = tempDir,
                            candidateSlice = subSlice,
                            isLastChunk = isLastChunk && hIdx == halves.lastIndex,
                            apiKey = apiKey,
                            model = model,
                            splitDepth = splitDepth + 1
                        )
                        if (title.isBlank()) title = res.suggestedTitle
                        var maxIdx = -1
                        res.timings.forEach { (idx, span) ->
                            if (idx !in combined || idx >= (candidateSlice.getOrNull(cursorPos)?.wordIndex ?: 0)) {
                                combined[idx] = span
                            }
                            if (idx > maxIdx) maxIdx = idx
                        }
                        if (maxIdx >= 0) {
                            val localMatchPos = candidateSlice.indexOfFirst { it.wordIndex == maxIdx }
                            if (localMatchPos >= cursorPos) {
                                cursorPos = localMatchPos + 1
                            }
                        }
                    }
                    ChunkAlignmentOutput(title, combined)
                } finally {
                    halves.forEach { runCatching { it.file.delete() } }
                }
            }
        }

        val parsed = JSONObject(stripJsonFence(payload.text))
        val suggestedTitle = parsed.optString("suggestedTitle", "").trim()
        val alignmentsArr = parsed.optJSONArray("alignments") ?: JSONArray()
        val validIndices = candidateSlice.map { it.wordIndex }.toHashSet()
        val localTimings = linkedMapOf<Int, Pair<Long, Long>>()

        var rawMaxEnd = 0L
        val rawEntries = ArrayList<Triple<Int, Long, Long>>(alignmentsArr.length())
        for (i in 0 until alignmentsArr.length()) {
            val item = alignmentsArr.optJSONObject(i) ?: continue
            val idx = item.optInt("index", -1)
            if (idx !in validIndices || localTimings.containsKey(idx)) continue
            val start = item.optLong("startMs", -1L)
            if (start < 0L) continue
            val end = item.optLong("endMs", start + 180L).coerceAtLeast(start + 25L)
            if (end > rawMaxEnd) rawMaxEnd = end
            rawEntries.add(Triple(idx, start, end))
            localTimings[idx] = start to end
        }

        val scale = if (chunk.durationMs > 0L && rawMaxEnd > chunk.durationMs) {
            chunk.durationMs.toDouble() / rawMaxEnd.toDouble()
        } else {
            1.0
        }
        val preCalibratedLocal = linkedMapOf<Int, Pair<Long, Long>>()
        rawEntries.forEach { (idx, s, e) ->
            val scaledStart = (s * scale).roundToLong().coerceIn(0L, chunk.durationMs)
            val scaledEnd = (e * scale).roundToLong().coerceIn(scaledStart + 25L, chunk.durationMs + 150L)
            preCalibratedLocal[idx] = scaledStart to scaledEnd
        }
        val calibratedLocal = AcousticTimestampCalibrator.calibrateSparseTimings(
            timings = preCalibratedLocal,
            chunkDurationMs = chunk.durationMs,
            profile = chunk.speechProfile
        )
        val absTimings = linkedMapOf<Int, Pair<Long, Long>>()
        calibratedLocal.forEach { (idx, span) ->
            absTimings[idx] = (chunk.startMs + span.first) to (chunk.startMs + span.second)
        }
        return ChunkAlignmentOutput(suggestedTitle = suggestedTitle, timings = absTimings)
    }

    suspend fun extractTextFromPdf(
        pdfFile: File,
        apiKey: String,
        model: GeminiModelOption,
        onStage: (TranscriptionStage) -> Unit
    ): Result<PdfAiExtractionResult> = withContext(Dispatchers.IO) {
        val cleanedKey = apiKey.trim()
        if (cleanedKey.isEmpty()) {
            return@withContext Result.failure(GeminiApiKeyMissingException())
        }
        if (!pdfFile.exists() || pdfFile.length() == 0L) {
            return@withContext Result.failure(
                LocalizedAppException(
                    UiText.Res(R.string.gemini_error_pdf_unreadable),
                    "Selected PDF file could not be read."
                )
            )
        }
        if (pdfFile.length() > MAX_INLINE_BYTES) {
            return@withContext Result.failure(
                LocalizedAppException(
                    UiText.Res(R.string.gemini_error_pdf_too_large),
                    "PDF file exceeds the 19 MB inline limit for Gemini Vision OCR."
                )
            )
        }

        try {
            onStage(TranscriptionStage.PREPARING)
            val pdfBytes = pdfFile.readBytes()
            val base64Pdf = Base64.encodeToString(pdfBytes, Base64.NO_WRAP)

            val bodyJson = buildInlineMediaRequestJson(
                mimeType = "application/pdf",
                base64Data = base64Pdf,
                prompt = "Extract all readable book or document text from every page of this PDF in natural reading order, preserving paragraphs cleanly. Omit running page numbers or decorative headers and footers.",
                schema = buildPdfSchemaJson(),
                temperature = 0.1,
                model = model
            )

            onStage(TranscriptionStage.UPLOADING)
            onStage(TranscriptionStage.TRANSCRIBING)
            val payload = executeGenerateContentWithRetry(
                model = model,
                apiKey = cleanedKey,
                bodyJson = bodyJson,
                timeoutMs = PDF_REQUEST_TIMEOUT_MS
            )

            val parsed = JSONObject(stripJsonFence(payload.text))
            val title = parsed.optString("suggestedTitle", "").trim()
            val pArr = parsed.optJSONArray("paragraphs") ?: JSONArray()
            val paragraphs = (0 until pArr.length())
                .map { pArr.optString(it, "").trim() }
                .filter { it.isNotEmpty() }

            if (paragraphs.isEmpty()) {
                throw LocalizedAppException(
                    UiText.Res(R.string.gemini_error_pdf_no_text),
                    "No readable text could be extracted from this PDF."
                )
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
                LocalizedAppException(
                    UiText.Res(R.string.gemini_error_pdf_ocr_timeout),
                    "PDF OCR timed out after 60 seconds. Please try a smaller PDF."
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: GeminiHttpException) {
            Log.e(TAG, "Gemini HTTP error during PDF OCR", e)
            Result.failure(
                LocalizedAppException(
                    e.uiText,
                    e.message ?: "Gemini could not extract text from this PDF."
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Gemini REST PDF OCR failed", e)
            Result.failure(
                LocalizedAppException(
                    e.toUiText(R.string.gemini_error_pdf_ocr_failed),
                    e.localizedMessage ?: "Gemini could not extract text from this PDF."
                )
            )
        }
    }

    fun streamReadingInsight(
        prompt: String,
        apiKey: String,
        model: GeminiModelOption
    ): Flow<String> = flow {
        val cleanedKey = apiKey.trim()
        if (cleanedKey.isEmpty()) {
            throw GeminiApiKeyMissingException()
        }

        val bodyJson = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", prompt))
                    )
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("temperature", 0.5)
                }
            )
        }

        val request = Request.Builder()
            .url("$BASE_URL/${model.modelId}:streamGenerateContent?alt=sse")
            .header("x-goog-api-key", cleanedKey)
            .header("Accept", "text/event-stream")
            .post(bodyJson.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val call = httpClient.newCall(request)
        var response: Response? = null
        try {
            response = call.execute()
            if (!response.isSuccessful) {
                val errBody = response.body?.string().orEmpty()
                val errText = parseGeminiError(response.code, errBody)
                throw LocalizedAppException(errText, "Gemini API error (HTTP ${response.code}).")
            }

            val reader = response.body?.byteStream()?.bufferedReader()
                ?: throw LocalizedAppException(
                    UiText.Res(R.string.gemini_error_empty_stream),
                    "Gemini returned an empty stream."
                )

            reader.use { br ->
                val dataBuffer = StringBuilder()
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val line = br.readLine() ?: break
                    when {
                        line.startsWith("data:") -> {
                            val payload = line.removePrefix("data:").trim()
                            if (payload == "[DONE]") break
                            if (payload.isNotEmpty()) {
                                if (dataBuffer.isNotEmpty()) dataBuffer.append('\n')
                                dataBuffer.append(payload)
                            }
                        }
                        line.isBlank() && dataBuffer.isNotEmpty() -> {
                            val chunk = extractTextFromCandidatePayload(dataBuffer.toString()).text
                            dataBuffer.clear()
                            if (chunk.isNotEmpty()) {
                                emit(chunk)
                            }
                        }
                    }
                }
                if (dataBuffer.isNotEmpty()) {
                    val chunk = extractTextFromCandidatePayload(dataBuffer.toString()).text
                    if (chunk.isNotEmpty()) {
                        emit(chunk)
                    }
                }
            }
        } finally {
            call.cancel()
            response?.close()
        }
    }.flowOn(Dispatchers.IO)

    private fun buildInlineMediaRequestJson(
        mimeType: String,
        base64Data: String,
        prompt: String,
        schema: JSONObject,
        temperature: Double,
        model: GeminiModelOption,
        highAccuracyThinking: Boolean = false
    ): JSONObject = JSONObject().apply {
        put(
            "contents",
            JSONArray().put(
                JSONObject().put(
                    "parts",
                    JSONArray()
                        .put(
                            JSONObject().put(
                                "inline_data",
                                JSONObject().apply {
                                    put("mime_type", mimeType)
                                    put("data", base64Data)
                                }
                            )
                        )
                        .put(JSONObject().put("text", prompt))
                )
            )
        )
        put(
            "generationConfig",
            buildGenerationConfig(
                temperature = temperature,
                schema = schema,
                model = model,
                highAccuracyThinking = highAccuracyThinking
            )
        )
    }

    private fun buildFileUriMediaRequestJson(
        uploaded: UploadedGeminiFile,
        prompt: String,
        schema: JSONObject,
        temperature: Double,
        model: GeminiModelOption,
        highAccuracyThinking: Boolean = false
    ): JSONObject = JSONObject().apply {
        put(
            "contents",
            JSONArray().put(
                JSONObject().put(
                    "parts",
                    JSONArray()
                        .put(
                            JSONObject().put(
                                "file_data",
                                JSONObject().apply {
                                    put("mime_type", uploaded.mimeType)
                                    put("file_uri", uploaded.uri)
                                }
                            )
                        )
                        .put(JSONObject().put("text", prompt))
                )
            )
        )
        put(
            "generationConfig",
            buildGenerationConfig(
                temperature = temperature,
                schema = schema,
                model = model,
                highAccuracyThinking = highAccuracyThinking
            )
        )
    }

    private fun buildGenerationConfig(
        temperature: Double,
        schema: JSONObject,
        model: GeminiModelOption,
        highAccuracyThinking: Boolean = false
    ): JSONObject = JSONObject().apply {
        put("temperature", temperature)
        put("responseMimeType", "application/json")
        put("responseSchema", schema)
        when (model) {
            GeminiModelOption.GEMINI_2_5_FLASH -> {
                put("thinkingConfig", JSONObject().put("thinkingBudget", if (highAccuracyThinking) 1024 else 0))
            }
            GeminiModelOption.GEMINI_2_5_FLASH_LITE -> {
                put("thinkingConfig", JSONObject().put("thinkingBudget", if (highAccuracyThinking) 512 else 0))
            }
            GeminiModelOption.GEMINI_2_5_PRO -> {
                put("thinkingConfig", JSONObject().put("thinkingBudget", if (highAccuracyThinking) 1024 else 128))
            }
            else -> Unit
        }
    }

    private suspend fun executeGenerateContentWithRetry(
        model: GeminiModelOption,
        apiKey: String,
        bodyJson: JSONObject,
        timeoutMs: Long
    ): GenerateContentPayload {
        var activeBody = bodyJson
        var strippedThinkingConfig = false
        var lastError: Exception? = null

        for (attempt in 0 until MAX_CHUNK_RETRIES) {
            coroutineContext.ensureActive()
            val request = Request.Builder()
                .url("$BASE_URL/${model.modelId}:generateContent")
                .header("x-goog-api-key", apiKey)
                .post(activeBody.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()

            try {
                return withTimeout(timeoutMs) {
                    executeGenerateContent(request, client = longRunningHttpClient)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: GeminiHttpException) {
                if (!strippedThinkingConfig &&
                    e.statusCode == 400 &&
                    e.rawErrorMessage.contains("thinking", ignoreCase = true)
                ) {
                    strippedThinkingConfig = true
                    activeBody = JSONObject(activeBody.toString()).apply {
                        optJSONObject("generationConfig")?.remove("thinkingConfig")
                    }
                    continue
                }
                val retryableHttp = e.statusCode == 429 || e.statusCode == 500 || e.statusCode == 502 ||
                    e.statusCode == 503 || e.statusCode == 504
                if (!retryableHttp || attempt == MAX_CHUNK_RETRIES - 1) {
                    throw e
                }
                lastError = e
                val backoffMs = if (e.statusCode == 429) 8_000L * (attempt + 1) else 2_000L * (attempt + 1)
                delay(backoffMs)
            } catch (e: TimeoutCancellationException) {
                lastError = e
                if (attempt == MAX_CHUNK_RETRIES - 1) throw e
                delay(1_500L * (attempt + 1))
            } catch (e: IOException) {
                lastError = e
                if (attempt == MAX_CHUNK_RETRIES - 1) throw e
                delay(1_500L * (attempt + 1))
            }
        }
        throw lastError ?: IOException("Gemini request failed after retries")
    }

    private data class UploadedGeminiFile(
        val name: String,
        val uri: String,
        val mimeType: String,
        val state: String
    )

    private suspend fun uploadFileToGeminiFilesApi(
        file: File,
        mimeType: String,
        apiKey: String
    ): UploadedGeminiFile {
        val metadataJson = JSONObject().apply {
            put("file", JSONObject().put("display_name", file.name))
        }
        val startReq = Request.Builder()
            .url(FILES_UPLOAD_URL)
            .header("x-goog-api-key", apiKey)
            .header("X-Goog-Upload-Protocol", "resumable")
            .header("X-Goog-Upload-Command", "start")
            .header("X-Goog-Upload-Header-Content-Length", file.length().toString())
            .header("X-Goog-Upload-Header-Content-Type", mimeType)
            .post(metadataJson.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val uploadUrl = executeRawRequest(longRunningHttpClient, startReq) { resp, _ ->
            resp.header("x-goog-upload-url")
                ?: throw IOException("Missing resumable upload URL from Gemini Files API")
        }

        val uploadReq = Request.Builder()
            .url(uploadUrl)
            .header("X-Goog-Upload-Command", "upload, finalize")
            .header("X-Goog-Upload-Offset", "0")
            .post(file.asRequestBody(mimeType.toMediaType()))
            .build()

        return withTimeout(FILES_API_REQUEST_TIMEOUT_MS) {
            executeRawRequest(longRunningHttpClient, uploadReq) { _, body ->
                val fileObj = JSONObject(body).optJSONObject("file") ?: JSONObject(body)
                UploadedGeminiFile(
                    name = fileObj.getString("name"),
                    uri = fileObj.getString("uri"),
                    mimeType = fileObj.optString("mimeType", mimeType),
                    state = fileObj.optString("state", "ACTIVE")
                )
            }
        }
    }

    private suspend fun awaitGeminiFileActive(fileName: String, apiKey: String) {
        val deadlineMs = System.currentTimeMillis() + 180_000L
        while (System.currentTimeMillis() < deadlineMs) {
            coroutineContext.ensureActive()
            val req = Request.Builder()
                .url("$FILES_BASE_URL/$fileName")
                .header("x-goog-api-key", apiKey)
                .get()
                .build()
            val state = executeRawRequest(longRunningHttpClient, req) { _, body ->
                val obj = JSONObject(body)
                (obj.optJSONObject("file") ?: obj).optString("state", "ACTIVE")
            }
            when (state.uppercase()) {
                "ACTIVE" -> return
                "FAILED" -> throw IOException("Gemini Files API failed to process audio file.")
            }
            delay(2_000L)
        }
        throw IOException("Timed out waiting for Gemini Files API processing.")
    }

    private suspend fun deleteGeminiFileQuietly(fileName: String, apiKey: String) {
        runCatching {
            val req = Request.Builder()
                .url("$FILES_BASE_URL/$fileName")
                .header("x-goog-api-key", apiKey)
                .delete()
                .build()
            longRunningHttpClient.newCall(req).execute().close()
        }
    }

    private suspend fun <T> executeRawRequest(
        client: OkHttpClient,
        request: Request,
        parser: (Response, String) -> T
    ): T = suspendCancellableCoroutine { cont ->
        val call = client.newCall(request)
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { resp ->
                    val bodyString = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        if (cont.isActive) {
                            val errText = parseGeminiError(resp.code, bodyString)
                            val rawMsg = extractRawApiErrorMessage(bodyString)
                            cont.resumeWithException(GeminiHttpException(resp.code, rawMsg, errText))
                        }
                        return
                    }
                    try {
                        val parsed = parser(resp, bodyString)
                        if (cont.isActive) cont.resume(parsed)
                    } catch (e: Exception) {
                        if (cont.isActive) cont.resumeWithException(e)
                    }
                }
            }
        })
    }

    private suspend fun executeGenerateContent(
        request: Request,
        client: OkHttpClient = longRunningHttpClient
    ): GenerateContentPayload = suspendCancellableCoroutine { cont ->
        val call = client.newCall(request)
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) {
                    cont.resumeWithException(e)
                }
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { resp ->
                    val bodyString = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        if (cont.isActive) {
                            val errText = parseGeminiError(resp.code, bodyString)
                            val rawMsg = extractRawApiErrorMessage(bodyString)
                            cont.resumeWithException(GeminiHttpException(resp.code, rawMsg, errText))
                        }
                        return
                    }
                    val payload = extractTextFromCandidatePayload(bodyString)
                    val text = payload.text.trim()
                    if (text.isEmpty()) {
                        if (cont.isActive) {
                            cont.resumeWithException(
                                LocalizedAppException(
                                    UiText.Res(R.string.gemini_error_empty_response),
                                    "Gemini returned an empty response."
                                )
                            )
                        }
                    } else if (cont.isActive) {
                        cont.resume(GenerateContentPayload(text = text, finishReason = payload.finishReason))
                    }
                }
            }
        })
    }

    private suspend fun executeTestGenerateContent(request: Request) =
        suspendCancellableCoroutine<Unit> { cont ->
            val call = httpClient.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) {
                        cont.resumeWithException(e)
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { resp ->
                        val bodyString = resp.body?.string().orEmpty()
                        if (!resp.isSuccessful) {
                            if (cont.isActive) {
                                val errText = parseGeminiError(resp.code, bodyString)
                                cont.resumeWithException(
                                    LocalizedAppException(errText, "Gemini API error (HTTP ${resp.code}).")
                                )
                            }
                            return
                        }
                        val text = extractTextFromCandidatePayload(bodyString).text.trim()
                        if (text.isNotEmpty() || hasValidCandidate(bodyString)) {
                            if (cont.isActive) {
                                cont.resume(Unit)
                            }
                        } else if (cont.isActive) {
                            cont.resumeWithException(
                                LocalizedAppException(
                                    UiText.Res(R.string.gemini_error_empty_response),
                                    "Gemini returned an empty response."
                                )
                            )
                        }
                    }
                }
            })
        }

    private fun hasValidCandidate(jsonText: String): Boolean {
        return runCatching {
            val root = JSONObject(jsonText)
            val candidates = root.optJSONArray("candidates") ?: return false
            val first = candidates.optJSONObject(0) ?: return false
            val finishReason = first.optString("finishReason", "")
            first.has("content") || finishReason == "STOP" || finishReason == "MAX_TOKENS"
        }.getOrDefault(false)
    }

    private fun extractTextFromCandidatePayload(jsonText: String): GenerateContentPayload {
        return try {
            val root = JSONObject(jsonText)
            val candidates = root.optJSONArray("candidates") ?: return GenerateContentPayload("", "")
            val first = candidates.optJSONObject(0) ?: return GenerateContentPayload("", "")
            val finishReason = first.optString("finishReason", "")
            val content = first.optJSONObject("content") ?: return GenerateContentPayload("", finishReason)
            val parts = content.optJSONArray("parts") ?: return GenerateContentPayload("", finishReason)
            val text = buildString {
                for (i in 0 until parts.length()) {
                    val part = parts.optJSONObject(i) ?: continue
                    if (part.optBoolean("thought", false)) continue
                    val partText = part.optString("text", "")
                    if (partText.isNotEmpty()) append(partText)
                }
            }
            GenerateContentPayload(text = text, finishReason = finishReason)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse Gemini candidate payload", e)
            GenerateContentPayload("", "")
        }
    }

    private fun extractRawApiErrorMessage(errorBody: String): String =
        runCatching {
            JSONObject(errorBody).optJSONObject("error")?.optString("message", "").orEmpty()
        }.getOrDefault("")

    private fun parseGeminiError(statusCode: Int, errorBody: String): UiText {
        val apiMsg = extractRawApiErrorMessage(errorBody)

        return when {
            statusCode == 503 ||
                apiMsg.contains("high demand", ignoreCase = true) ||
                apiMsg.contains("overloaded", ignoreCase = true) ||
                apiMsg.contains("unavailable", ignoreCase = true) ->
                UiText.Res(R.string.gemini_error_high_demand)
            statusCode == 400 && apiMsg.contains("API key", ignoreCase = true) ->
                UiText.Res(R.string.gemini_error_invalid_api_key)
            statusCode == 401 || statusCode == 403 ->
                if (apiMsg.isNotBlank()) UiText.Plain(apiMsg) else UiText.Res(R.string.gemini_error_unauthorized)
            statusCode == 429 ->
                if (apiMsg.isNotBlank()) UiText.Plain(apiMsg) else UiText.Res(R.string.gemini_error_rate_limited)
            apiMsg.isNotBlank() -> UiText.Plain(apiMsg)
            else -> UiText.Res(R.string.gemini_error_http, listOf(statusCode))
        }
    }

    private fun stripJsonFence(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        val firstNewline = trimmed.indexOf('\n')
        val withoutStart = if (firstNewline >= 0) trimmed.substring(firstNewline + 1) else trimmed.removePrefix("```")
        return withoutStart.removeSuffix("```").trim()
    }

    private fun buildHintDirectivesBlock(hints: TranscriptionHints): String {
        val glossaryTerms = hints.normalizedGlossaryTerms()
        val glossaryLine = if (glossaryTerms.isNotEmpty()) {
            "\nGLOSSARY & EXACT SPELLINGS (use these exact spellings whenever these names, terms, or phrases are heard): ${glossaryTerms.joinToString(", ")}"
        } else {
            ""
        }
        return "LANGUAGE RULE: ${hints.languageHint.promptDirective}$glossaryLine"
    }

    private fun buildVerbatimDraftPrompt(
        durationMs: Long,
        previousContext: String?,
        isChunk: Boolean,
        hints: TranscriptionHints
    ): String {
        val durationHint = if (durationMs > 0L) {
            "This audio clip is approximately $durationMs milliseconds long."
        } else {
            "Listen through the entire audio clip from start to end."
        }
        val contextHint = if (isChunk && !previousContext.isNullOrBlank()) {
            "\nCONTINUITY CONTEXT (the clip begins with a brief audio overlap from the previous segment ending in: \"$previousContext\"). Transcribe EVERYTHING actually spoken in THIS audio clip verbatim so overlapping seam words can be matched and stitched cleanly, while keeping proper-noun spelling and punctuation consistent."
        } else {
            ""
        }
        val silenceHint = if (isChunk) {
            "\nIf this segment contains only silence, music, or no intelligible spoken words, return an empty string \"\" for transcript."
        } else {
            ""
        }
        val hintsBlock = buildHintDirectivesBlock(hints)

        return """
            PASS 1 — STRICT VERBATIM TRANSCRIPTION:
            Listen closely to the entire audio recording from 0 ms to the very end and produce an exact, word-for-word verbatim transcript.
            $durationHint
            $hintsBlock$contextHint$silenceHint
            STRICT ACCURACY RULES:
            - Transcribe EVERY spoken word exactly as heard—never paraphrase, summarize, "clean up" grammar, skip small words (articles, prepositions, pronouns, conjunctions), or substitute synonyms.
            - Pay careful phonetic attention to accents, consonant endings (-s, -ed, -d, -t), Persian ezafe / verb affixes (می‌, ها, را, است), numbers, dates, and code-switched foreign words.
            - Never invent or hallucinate words that are not clearly spoken in the audio.
            - Group the transcript into natural paragraphs separated by blank lines (\n\n) with accurate punctuation.
            - Provide a concise suggestedTitle.
        """.trimIndent()
    }

    private fun buildAudioAuditPrompt(
        durationMs: Long,
        draftTranscript: String,
        previousContext: String?,
        isChunk: Boolean,
        hints: TranscriptionHints
    ): String {
        val durationHint = if (durationMs > 0L) {
            "This audio clip is approximately $durationMs milliseconds long (0..$durationMs ms)."
        } else {
            "Estimate accurate timestamps in integer milliseconds from the audio waveform."
        }
        val contextHint = if (isChunk && !previousContext.isNullOrBlank()) {
            "\nCONTINUITY CONTEXT (previous segment ended with: \"$previousContext\"). Keep all spoken words heard in THIS clip (including any brief overlapping seam words at the start) so seam deduplication aligns cleanly."
        } else {
            ""
        }
        val silenceHint = if (isChunk) {
            "\nIf the audio contains only silence or music with no spoken words, return an empty paragraphs array []."
        } else {
            ""
        }
        val hintsBlock = buildHintDirectivesBlock(hints)
        val draftBlock = if (draftTranscript.isBlank()) {
            "(Empty draft — re-listen very carefully and transcribe any spoken words you hear.)"
        } else {
            draftTranscript
        }

        return """
            PASS 2 — AUDIO-GROUNDED ACCURACY AUDIT & WORD TIMESTAMPS:
            Re-listen carefully to every second of this audio clip and audit the DRAFT TRANSCRIPT below directly against the spoken audio.
            $durationHint
            $hintsBlock$contextHint$silenceHint

            AUDIT CHECKLIST:
            1. Verify every word phonetically against the audio. Fix any misheard words, wrong proper nouns or glossary terms, dropped short words, repeated/stuttered artifacts, or hallucinated words so the final text is 100% faithful to the spoken audio.
            2. Do NOT paraphrase, summarize, or translate—every token must match what is literally spoken.
            3. Preserve natural paragraph grouping and attach punctuation cleanly to each word (e.g., "hello," or "جهان.").
            4. For EVERY word in each paragraph, assign precise startMs and endMs integer millisecond timestamps relative to 0 ms of this clip, matching when that word is spoken. Ensure timestamps are strictly increasing across words and within the clip duration.
            5. Keep or refine suggestedTitle.

            DRAFT TRANSCRIPT TO AUDIT:
            $draftBlock
        """.trimIndent()
    }

    private fun buildIndexedAlignmentPrompt(
        exactWords: List<SyncedWordEntity>,
        durationMs: Long
    ): String {
        val durationHint = if (durationMs > 0L) {
            "The total audio duration is $durationMs milliseconds."
        } else {
            "Estimate exact millisecond timestamps from the audio waveform."
        }
        val indexedTranscript = buildString {
            var lastPara = -1
            exactWords.forEach { w ->
                if (lastPara != -1 && w.paragraphIndex != lastPara) {
                    append('\n')
                } else if (lastPara != -1) {
                    append(' ')
                }
                append(w.wordIndex).append('|').append(w.text)
                lastPara = w.paragraphIndex
            }
        }
        return """
            You are performing FORCED WORD-LEVEL AUDIO ALIGNMENT only.
            $durationHint
            CRITICAL RULES:
            - Do NOT transcribe, rewrite, translate, correct, split, merge, add, or remove ANY words.
            - Use ONLY the exact token indices 0..${exactWords.lastIndex} listed below.
            - Return one alignment entry {index, startMs, endMs} in integer milliseconds for EVERY index from 0 to ${exactWords.lastIndex} matching the exact moment that word is spoken in the audio.
            - Ensure startMs values are strictly increasing across consecutive indices and fit within the audio duration.
            - Also provide a concise suggestedTitle.

            INDEXED WORDS (index|token):
            $indexedTranscript
        """.trimIndent()
    }

    private fun buildChunkedAlignmentPrompt(
        candidateWords: List<SyncedWordEntity>,
        chunkDurationMs: Long,
        isFinalSegment: Boolean
    ): String {
        val indexedTranscript = buildString {
            var lastPara = -1
            candidateWords.forEach { w ->
                if (lastPara != -1 && w.paragraphIndex != lastPara) {
                    append('\n')
                } else if (lastPara != -1) {
                    append(' ')
                }
                append(w.wordIndex).append('|').append(w.text)
                lastPara = w.paragraphIndex
            }
        }
        val coverageInstruction = if (isFinalSegment) {
            "Align the remaining spoken words in this final audio segment."
        } else {
            "This audio segment is part of a longer recording. Match ONLY the contiguous range of candidate tokens actually spoken in this audio clip (do not guess timestamps for later words not heard in this clip)."
        }
        return """
            You are performing FORCED WORD-LEVEL AUDIO ALIGNMENT on an audio segment of approximately $chunkDurationMs milliseconds (starting at 0 ms).
            $coverageInstruction
            CRITICAL RULES:
            - Do NOT transcribe, rewrite, translate, correct, split, merge, add, or remove ANY words.
            - Use ONLY the exact token indices listed below.
            - Return {index, startMs, endMs} in integer milliseconds relative to the start (0 ms) of THIS audio clip.
            - Ensure startMs values are strictly increasing and fit within 0..$chunkDurationMs ms.
            - If this segment is only music/silence with no matching speech, return an empty alignments array [].

            CANDIDATE INDEXED WORDS (index|token):
            $indexedTranscript
        """.trimIndent()
    }

    private fun parseTranscriptionJson(
        rawJson: String,
        durationMs: Long
    ): TranscriptionResult {
        val parsed = parseChunkTranscriptionJson(
            rawJson = rawJson,
            chunkDurationMs = durationMs,
            allowEmpty = false
        )
        val sanitized = sanitizeTimestamps(parsed.words, durationMs)
        val finalDuration = maxOf(durationMs, sanitized.lastOrNull()?.endMs ?: 0L)
        return TranscriptionResult(
            suggestedTitle = parsed.suggestedTitle,
            words = sanitized,
            computedDurationMs = finalDuration
        )
    }

    private data class ParsedDraftResult(
        val suggestedTitle: String,
        val transcript: String
    )

    private fun parseDraftJson(rawJson: String): ParsedDraftResult {
        val parsed = JSONObject(rawJson)
        return ParsedDraftResult(
            suggestedTitle = parsed.optString("suggestedTitle", "").trim(),
            transcript = parsed.optString("transcript", "").trim()
        )
    }

    private data class ParsedChunkResult(
        val suggestedTitle: String,
        val words: List<SyncedWordEntity>
    )

    private fun parseChunkTranscriptionJson(
        rawJson: String,
        chunkDurationMs: Long,
        allowEmpty: Boolean
    ): ParsedChunkResult {
        val parsed = JSONObject(rawJson)
        val suggestedTitle = parsed.optString("suggestedTitle", "").trim()
        val paragraphsArray = parsed.optJSONArray("paragraphs")
            ?: throw LocalizedAppException(
                UiText.Res(R.string.gemini_error_missing_paragraphs),
                "Transcription JSON missing paragraphs array."
            )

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
                val endMs = wObj.optLong("endMs", startMs + 220L).coerceAtLeast(startMs + 25L)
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
            if (allowEmpty) {
                return ParsedChunkResult(suggestedTitle = suggestedTitle, words = emptyList())
            }
            throw LocalizedAppException(
                UiText.Res(R.string.gemini_error_no_spoken_words),
                "No spoken words were detected in the audio file."
            )
        }

        val sanitizedChunk = sanitizeTimestamps(rawWords, chunkDurationMs)
        return ParsedChunkResult(suggestedTitle = suggestedTitle, words = sanitizedChunk)
    }

    internal fun mergeChunkTranscripts(
        segments: List<ChunkTranscriptSegment>,
        totalDurationMs: Long
    ): TranscriptionResult {
        val mergedWords = mutableListOf<SyncedWordEntity>()
        var suggestedTitle = ""
        var currentParagraphIndex = 0
        var wordIndex = 0

        for (segment in segments) {
            if (suggestedTitle.isBlank() && segment.suggestedTitle.isNotBlank()) {
                suggestedTitle = segment.suggestedTitle
            }
            if (segment.words.isEmpty()) continue

            val segmentSanitized = sanitizeTimestamps(segment.words, segment.chunkDurationMs)
            val dedupedWords = if (mergedWords.isNotEmpty() && segment.overlapLeadingMs > 0L) {
                deduplicateOverlapHead(
                    previousWords = mergedWords,
                    nextWords = segmentSanitized,
                    nextChunkStartMs = segment.chunkStartMs,
                    overlapLeadingMs = segment.overlapLeadingMs
                )
            } else {
                segmentSanitized
            }
            if (dedupedWords.isEmpty()) continue

            val prevWordText = mergedWords.lastOrNull()?.text.orEmpty()
            val shouldJoinFirstParagraph = mergedWords.isNotEmpty() && !endsWithSentenceTerminal(prevWordText)

            var lastLocalParagraph = -1
            for (word in dedupedWords) {
                val localPara = word.paragraphIndex
                if (lastLocalParagraph != -1 && localPara != lastLocalParagraph) {
                    currentParagraphIndex++
                } else if (lastLocalParagraph == -1 && mergedWords.isNotEmpty() && !shouldJoinFirstParagraph) {
                    currentParagraphIndex++
                }
                lastLocalParagraph = localPara

                val absStart = (segment.chunkStartMs + word.startMs).coerceAtLeast(0L)
                val absEnd = (segment.chunkStartMs + word.endMs).coerceAtLeast(absStart + 25L)
                mergedWords.add(
                    word.copy(
                        bookId = 0L,
                        wordIndex = wordIndex++,
                        paragraphIndex = currentParagraphIndex,
                        startMs = absStart,
                        endMs = absEnd
                    )
                )
            }
        }

        if (mergedWords.isEmpty()) {
            throw LocalizedAppException(
                UiText.Res(R.string.gemini_error_no_spoken_words),
                "No spoken words were detected in the audio file."
            )
        }

        val sanitized = sanitizeTimestamps(mergedWords, totalDurationMs)
        val finalDuration = maxOf(totalDurationMs, sanitized.lastOrNull()?.endMs ?: 0L)
        return TranscriptionResult(
            suggestedTitle = suggestedTitle,
            words = sanitized,
            computedDurationMs = finalDuration
        )
    }

    private fun deduplicateOverlapHead(
        previousWords: List<SyncedWordEntity>,
        nextWords: List<SyncedWordEntity>,
        nextChunkStartMs: Long,
        overlapLeadingMs: Long
    ): List<SyncedWordEntity> {
        if (previousWords.isEmpty() || nextWords.isEmpty() || overlapLeadingMs <= 0L) {
            return nextWords
        }
        val overlapWindowEndMs = overlapLeadingMs + 2_500L
        val headEndIdx = nextWords.indexOfLast { it.startMs <= overlapWindowEndMs }
            .let { idx -> if (idx >= 0) (idx + 1).coerceAtLeast(minOf(nextWords.size, 12)) else minOf(nextWords.size, 12) }
            .coerceAtMost(minOf(nextWords.size, 36))

        val headSlice = nextWords.subList(0, headEndIdx)
        val tailCount = minOf(previousWords.size, maxOf(headEndIdx + 8, 32))
        val tailSlice = previousWords.subList(previousWords.size - tailCount, previousWords.size)

        val tailNorm = tailSlice.map { normalizeSeamToken(it.text) }
        val headNorm = headSlice.map { normalizeSeamToken(it.text) }

        val maxMatchLen = minOf(tailNorm.size, headNorm.size)
        for (matchLen in maxMatchLen downTo 2) {
            for (headStart in 0..minOf(4, headNorm.size - matchLen)) {
                val tailMinStart = (tailNorm.size - matchLen - 4).coerceAtLeast(0)
                for (tailStart in (tailNorm.size - matchLen) downTo tailMinStart) {
                    var allMatch = true
                    for (k in 0 until matchLen) {
                        val t = tailNorm[tailStart + k]
                        val h = headNorm[headStart + k]
                        if (t.isEmpty() || t != h) {
                            allMatch = false
                            break
                        }
                    }
                    if (allMatch) {
                        val dropCount = headStart + matchLen
                        return if (dropCount >= nextWords.size) {
                            emptyList()
                        } else {
                            nextWords.subList(dropCount, nextWords.size)
                        }
                    }
                }
            }
        }

        // Single-word seam fallback near the end of previous chunk if timestamps clearly overlap
        val lastPrevEndMs = previousWords.last().endMs
        for (headStart in 0..minOf(2, headNorm.size - 1)) {
            val h = headNorm[headStart]
            if (h.length < 3) continue
            val tailMinStart = (tailNorm.size - 3).coerceAtLeast(0)
            for (tailStart in (tailNorm.size - 1) downTo tailMinStart) {
                if (tailNorm[tailStart] == h) {
                    val absWordStart = nextChunkStartMs + headSlice[headStart].startMs
                    if (absWordStart <= lastPrevEndMs + 900L && absWordStart >= previousWords.last().startMs - overlapLeadingMs) {
                        val dropCount = headStart + 1
                        return if (dropCount >= nextWords.size) emptyList() else nextWords.subList(dropCount, nextWords.size)
                    }
                }
            }
        }

        // Timestamp fallback if wording/punctuation differed completely across the seam
        val midpointLocalMs = overlapLeadingMs / 2L
        var timestampDropCount = 0
        while (timestampDropCount < nextWords.size) {
            val candidate = nextWords[timestampDropCount]
            val absEnd = nextChunkStartMs + candidate.endMs
            if (candidate.startMs < overlapLeadingMs &&
                (absEnd <= lastPrevEndMs + 100L || candidate.startMs < midpointLocalMs)
            ) {
                timestampDropCount++
            } else {
                break
            }
        }
        return if (timestampDropCount >= nextWords.size) {
            emptyList()
        } else {
            nextWords.subList(timestampDropCount, nextWords.size)
        }
    }

    private fun normalizeSeamToken(raw: String): String {
        if (raw.isBlank()) return ""
        val sb = StringBuilder(raw.length)
        for (ch in raw.lowercase()) {
            when (ch) {
                '\u200C', '\u200D', '\u0640' -> Unit
                in '\u064B'..'\u065F', '\u0670' -> Unit
                'ي', 'ى', 'ئ' -> sb.append('ی')
                'ك' -> sb.append('ک')
                'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
                'ة', 'ۀ' -> sb.append('ه')
                else -> if (ch.isLetterOrDigit()) sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun endsWithSentenceTerminal(word: String): Boolean {
        val trimmed = word.trimEnd { it == '"' || it == '\'' || it == '”' || it == '’' || it == ')' || it == '»' || it == ']' }
        if (trimmed.isEmpty()) return true
        return when (trimmed.last()) {
            '.', '!', '?', '…', '؟', '۔' -> true
            else -> false
        }
    }

    private fun cleanupStaleChunkDirectories(cacheDir: File) {
        val cutoff = System.currentTimeMillis() - 6L * 60L * 60L * 1000L
        runCatching {
            cacheDir.listFiles { file ->
                file.isDirectory && file.name.startsWith("cadence_chunks_") && file.lastModified() < cutoff
            }?.forEach { it.deleteRecursively() }
        }
    }

    internal fun alignWordsFromJson(
        rawJson: String,
        exactWords: List<SyncedWordEntity>,
        durationMs: Long
    ): TranscriptionResult {
        if (exactWords.isEmpty()) {
            throw LocalizedAppException(
                UiText.Res(R.string.import_error_no_readable_words),
                "Please enter or extract some text first."
            )
        }

        val parsed = JSONObject(rawJson)
        val suggestedTitle = parsed.optString("suggestedTitle", "").trim()
        val alignmentsArr = parsed.optJSONArray("alignments") ?: JSONArray()

        val timingsByIndex = mutableMapOf<Int, Pair<Long, Long>>()
        for (i in 0 until alignmentsArr.length()) {
            val item = alignmentsArr.optJSONObject(i) ?: continue
            val idx = item.optInt("index", -1)
            if (idx !in exactWords.indices || idx in timingsByIndex) continue
            val start = item.optLong("startMs", -1L)
            if (start < 0L) continue
            val end = item.optLong("endMs", start + 180L).coerceAtLeast(start + 25L)
            timingsByIndex[idx] = start to end
        }

        return alignWordsFromAnchors(
            suggestedTitle = suggestedTitle,
            timingsByIndex = timingsByIndex,
            exactWords = exactWords,
            durationMs = durationMs
        )
    }

    internal fun alignWordsFromAnchors(
        suggestedTitle: String,
        timingsByIndex: Map<Int, Pair<Long, Long>>,
        exactWords: List<SyncedWordEntity>,
        durationMs: Long
    ): TranscriptionResult {
        if (exactWords.isEmpty()) {
            throw LocalizedAppException(
                UiText.Res(R.string.import_error_no_readable_words),
                "Please enter or extract some text first."
            )
        }

        val validTimings = timingsByIndex
            .filterKeys { it in exactWords.indices }
            .filterValues { (s, _) -> s >= 0L }
            .mapValues { (_, pair) -> pair.first to pair.second.coerceAtLeast(pair.first + 25L) }

        val aligned = if (validTimings.isEmpty()) {
            distributeAlignedWordsAcrossDuration(exactWords, durationMs)
        } else {
            val result = ArrayList<SyncedWordEntity>(exactWords.size)
            val anchorIndices = validTimings.keys.sorted()

            fun fillSpan(fromIdx: Int, toIdx: Int, spanStartMs: Long, spanEndMs: Long) {
                if (fromIdx > toIdx) return
                val count = toIdx - fromIdx + 1
                val safeEnd = maxOf(spanEndMs, spanStartMs + count.toLong())
                val spanDuration = (safeEnd - spanStartMs).toDouble()
                val totalWeight = (fromIdx..toIdx)
                    .sumOf { exactWords[it].text.length.coerceAtLeast(2) }
                    .toDouble()
                    .coerceAtLeast(1.0)
                var cursor = spanStartMs.toDouble()
                for (i in fromIdx..toIdx) {
                    val weight = exactWords[i].text.length.coerceAtLeast(2) / totalWeight
                    val s = cursor.roundToLong()
                    cursor += weight * spanDuration
                    val e = cursor.roundToLong().coerceAtLeast(s + 1L)
                    result.add(
                        exactWords[i].copy(
                            wordIndex = i,
                            startMs = s,
                            endMs = e
                        )
                    )
                }
            }

            var cursorIdx = 0
            var prevAnchorEnd = 0L
            for (anchorIdx in anchorIndices) {
                val (anchorStart, anchorEnd) = validTimings.getValue(anchorIdx)
                val minStartAfterPrev = if (result.isEmpty()) 0L else result.last().startMs + 1L
                val resolvedStart = maxOf(anchorStart, minStartAfterPrev)
                if (cursorIdx < anchorIdx) {
                    val gapCount = (anchorIdx - cursorIdx).toLong()
                    val safeSpanStart = prevAnchorEnd.coerceAtMost((resolvedStart - gapCount).coerceAtLeast(0L))
                    val safeSpanEnd = maxOf(safeSpanStart + gapCount, resolvedStart)
                    fillSpan(cursorIdx, anchorIdx - 1, safeSpanStart, safeSpanEnd)
                }
                val finalStart = maxOf(resolvedStart, if (result.isEmpty()) 0L else result.last().startMs + 1L)
                val finalEnd = maxOf(anchorEnd, finalStart + 25L)
                result.add(
                    exactWords[anchorIdx].copy(
                        wordIndex = anchorIdx,
                        startMs = finalStart,
                        endMs = finalEnd
                    )
                )
                prevAnchorEnd = finalEnd
                cursorIdx = anchorIdx + 1
            }

            if (cursorIdx <= exactWords.lastIndex) {
                val remainingCount = exactWords.lastIndex - cursorIdx + 1
                val tailEnd = maxOf(durationMs, prevAnchorEnd + remainingCount * 240L)
                fillSpan(cursorIdx, exactWords.lastIndex, prevAnchorEnd, tailEnd)
            }
            result
        }

        val sanitized = sanitizeTimestamps(aligned, durationMs)
        val finalDuration = maxOf(durationMs, sanitized.lastOrNull()?.endMs ?: 0L)
        return TranscriptionResult(
            suggestedTitle = suggestedTitle,
            words = sanitized,
            computedDurationMs = finalDuration
        )
    }

    internal fun sanitizeTimestamps(
        words: List<SyncedWordEntity>,
        audioDurationMs: Long
    ): List<SyncedWordEntity> {
        if (words.isEmpty()) return emptyList()
        val maxEnd = words.maxOf { it.endMs }
        val scale = if (audioDurationMs > 0L && maxEnd > audioDurationMs) {
            audioDurationMs.toDouble() / maxEnd.toDouble()
        } else {
            1.0
        }

        val minStepGapMs = 1L
        val minWordDurationMs = 25L
        val firstPass = ArrayList<SyncedWordEntity>(words.size)
        var prevStart = -1L

        for (idx in words.indices) {
            val w = words[idx]
            val rawStart = (w.startMs * scale).roundToLong().coerceAtLeast(0L)
            var s = if (idx == 0) rawStart else maxOf(rawStart, prevStart + minStepGapMs)
            val rawEnd = (w.endMs * scale).roundToLong()
            var e = maxOf(rawEnd, s + minWordDurationMs)
            if (audioDurationMs > 0L) {
                val maxAllowedStart = (audioDurationMs - minWordDurationMs).coerceAtLeast(0L)
                if (idx == 0 || prevStart + minStepGapMs <= maxAllowedStart) {
                    s = s.coerceAtMost(maxAllowedStart)
                }
                e = e.coerceAtMost(maxOf(audioDurationMs, s + minWordDurationMs))
                    .coerceAtLeast(s + minWordDurationMs)
            }
            prevStart = s
            firstPass.add(w.copy(wordIndex = idx, startMs = s, endMs = e))
        }

        for (idx in 0 until firstPass.lastIndex) {
            val current = firstPass[idx]
            val next = firstPass[idx + 1]
            if (current.endMs > next.startMs && next.startMs > current.startMs) {
                firstPass[idx] = current.copy(
                    endMs = next.startMs.coerceAtLeast(current.startMs + 1L)
                )
            }
        }
        return firstPass
    }

    private fun distributeAlignedWordsAcrossDuration(
        exactWords: List<SyncedWordEntity>,
        durationMs: Long
    ): List<SyncedWordEntity> {
        if (exactWords.isEmpty()) return emptyList()
        val totalMs = if (durationMs > 0L) durationMs else exactWords.size * 340L
        val totalWeight = exactWords.sumOf { it.text.length.coerceAtLeast(2) }.toDouble().coerceAtLeast(1.0)
        var cursor = 0.0
        return exactWords.mapIndexed { idx, token ->
            val weight = token.text.length.coerceAtLeast(2) / totalWeight
            val start = cursor.roundToLong()
            cursor += weight * totalMs
            val end = cursor.roundToLong().coerceAtLeast(start + 25L)
            token.copy(
                wordIndex = idx,
                startMs = start,
                endMs = end
            )
        }
    }
}
