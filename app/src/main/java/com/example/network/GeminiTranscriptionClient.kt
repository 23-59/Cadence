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
import kotlin.math.roundToLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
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
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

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

class GeminiTranscriptionClient {

    companion object {
        private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
        private const val MAX_INLINE_BYTES = 19L * 1024L * 1024L
        private const val REQUEST_TIMEOUT_MS = 60_000L
        private const val CONNECTION_TEST_TIMEOUT_MS = 15_000L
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
        onStage: (TranscriptionStage) -> Unit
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
        if (audioFile.length() > MAX_INLINE_BYTES) {
            return@withContext Result.failure(
                LocalizedAppException(
                    UiText.Res(R.string.gemini_error_audio_too_large),
                    "Audio file exceeds the 19 MB inline limit. Please trim or compress to a shorter clip."
                )
            )
        }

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
            val isAlignmentMode = exactWords != null
            val audioBytes = audioFile.readBytes()
            val base64Audio = Base64.encodeToString(audioBytes, Base64.NO_WRAP)
            val prompt = if (exactWords != null) {
                buildIndexedAlignmentPrompt(exactWords, durationMs)
            } else {
                buildTranscriptionPrompt(durationMs)
            }
            val schema = if (isAlignmentMode) {
                buildAlignmentSchemaJson()
            } else {
                buildTranscriptionSchemaJson()
            }

            val bodyJson = JSONObject().apply {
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
                                            put("data", base64Audio)
                                        }
                                    )
                                )
                                .put(JSONObject().put("text", prompt))
                        )
                    )
                )
                put(
                    "generationConfig",
                    JSONObject().apply {
                        put("temperature", if (isAlignmentMode) 0.0 else 0.1)
                        put("responseMimeType", "application/json")
                        put("responseSchema", schema)
                    }
                )
            }

            onStage(TranscriptionStage.UPLOADING)
            val request = Request.Builder()
                .url("$BASE_URL/${model.modelId}:generateContent")
                .header("x-goog-api-key", cleanedKey)
                .post(bodyJson.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()

            onStage(TranscriptionStage.TRANSCRIBING)
            val rawJson = withTimeout(REQUEST_TIMEOUT_MS) {
                executeGenerateContent(request)
            }

            val stripped = stripJsonFence(rawJson)
            val result = if (exactWords != null) {
                alignWordsFromJson(stripped, exactWords, durationMs)
            } else {
                parseTranscriptionJson(stripped, durationMs)
            }
            Result.success(result)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Audio transcription timed out", e)
            Result.failure(
                LocalizedAppException(
                    UiText.Res(R.string.gemini_error_transcription_timeout),
                    "Gemini transcription timed out after 60 seconds. Try a shorter audio clip."
                )
            )
        } catch (e: CancellationException) {
            throw e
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

            val bodyJson = JSONObject().apply {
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
                                            put("mime_type", "application/pdf")
                                            put("data", base64Pdf)
                                        }
                                    )
                                )
                                .put(
                                    JSONObject().put(
                                        "text",
                                        "Extract all readable book or document text from every page of this PDF in natural reading order, preserving paragraphs cleanly. Omit running page numbers or decorative headers and footers."
                                    )
                                )
                        )
                    )
                )
                put(
                    "generationConfig",
                    JSONObject().apply {
                        put("temperature", 0.1)
                        put("responseMimeType", "application/json")
                        put("responseSchema", buildPdfSchemaJson())
                    }
                )
            }

            onStage(TranscriptionStage.UPLOADING)
            val request = Request.Builder()
                .url("$BASE_URL/${model.modelId}:generateContent")
                .header("x-goog-api-key", cleanedKey)
                .post(bodyJson.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()

            onStage(TranscriptionStage.TRANSCRIBING)
            val rawJson = withTimeout(REQUEST_TIMEOUT_MS) {
                executeGenerateContent(request)
            }

            val parsed = JSONObject(stripJsonFence(rawJson))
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
                            val chunk = extractTextFromCandidatePayload(dataBuffer.toString())
                            dataBuffer.clear()
                            if (chunk.isNotEmpty()) {
                                emit(chunk)
                            }
                        }
                    }
                }
                if (dataBuffer.isNotEmpty()) {
                    val chunk = extractTextFromCandidatePayload(dataBuffer.toString())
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

    private suspend fun executeGenerateContent(request: Request): String =
        suspendCancellableCoroutine { cont ->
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
                        val text = extractTextFromCandidatePayload(bodyString).trim()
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
                            cont.resume(text)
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
                        val text = extractTextFromCandidatePayload(bodyString).trim()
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

    private fun extractTextFromCandidatePayload(jsonText: String): String {
        return try {
            val root = JSONObject(jsonText)
            val candidates = root.optJSONArray("candidates") ?: return ""
            val first = candidates.optJSONObject(0) ?: return ""
            val content = first.optJSONObject("content") ?: return ""
            val parts = content.optJSONArray("parts") ?: return ""
            buildString {
                for (i in 0 until parts.length()) {
                    val part = parts.optJSONObject(i) ?: continue
                    val partText = part.optString("text", "")
                    if (partText.isNotEmpty()) append(partText)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse Gemini candidate payload", e)
            ""
        }
    }

    private fun parseGeminiError(statusCode: Int, errorBody: String): UiText {
        val apiMsg = runCatching {
            JSONObject(errorBody).optJSONObject("error")?.optString("message", "").orEmpty()
        }.getOrDefault("")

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

    private fun buildTranscriptionPrompt(durationMs: Long): String {
        val durationHint = if (durationMs > 0L) {
            "The total audio duration is approximately $durationMs milliseconds."
        } else {
            "Estimate accurate timestamps in milliseconds from the audio waveform."
        }

        return """
            Listen carefully to the entire audio recording and transcribe every spoken word accurately.
            $durationHint
            Group the transcript into natural readable paragraphs.
            For EVERY word in each paragraph, provide precise startMs and endMs timestamps in integer milliseconds matching when that word is spoken in the audio.
            Preserve natural punctuation attached to each word (for example, "hello," or "world.").
            Ensure timestamps are strictly increasing across words and fit within the audio duration.
            Also propose a concise, clean title for this audio in suggestedTitle.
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

    private fun parseTranscriptionJson(
        rawJson: String,
        durationMs: Long
    ): TranscriptionResult {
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
            throw LocalizedAppException(
                UiText.Res(R.string.gemini_error_no_spoken_words),
                "No spoken words were detected in the audio file."
            )
        }

        val sanitized = sanitizeTimestamps(rawWords, durationMs)
        val finalDuration = maxOf(durationMs, sanitized.lastOrNull()?.endMs ?: 0L)
        return TranscriptionResult(
            suggestedTitle = suggestedTitle,
            words = sanitized,
            computedDurationMs = finalDuration
        )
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
                val safeEnd = maxOf(spanEndMs, spanStartMs + count * 40L)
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
                    val e = cursor.roundToLong().coerceAtLeast(s + 25L)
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
                if (cursorIdx < anchorIdx) {
                    val safeSpanStart = prevAnchorEnd
                    val safeSpanEnd = maxOf(anchorStart, safeSpanStart + (anchorIdx - cursorIdx) * 40L)
                    fillSpan(cursorIdx, anchorIdx - 1, safeSpanStart, safeSpanEnd)
                }
                val resolvedStart = maxOf(anchorStart, if (result.isEmpty()) 0L else result.last().startMs + 1L)
                val resolvedEnd = maxOf(anchorEnd, resolvedStart + 25L)
                result.add(
                    exactWords[anchorIdx].copy(
                        wordIndex = anchorIdx,
                        startMs = resolvedStart,
                        endMs = resolvedEnd
                    )
                )
                prevAnchorEnd = resolvedEnd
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
        val scale = if (audioDurationMs > 0L && maxEnd > audioDurationMs * 1.15) {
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
