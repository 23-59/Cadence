package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.example.R
import com.example.data.local.SyncedWordEntity
import com.example.ui.theme.containsPersianOrArabic
import com.example.util.UiText
import com.example.util.toUiText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToLong

data class SystemTtsEngineInfo(
    val packageName: String,
    val label: String,
    val isDefault: Boolean = false
)

data class SystemVoiceInfo(
    val name: String,
    val localeTag: String,
    val displayName: String,
    val shortCode: String = "",
    val quality: Int,
    val isNetworkRequired: Boolean
)

data class TtsCatalogState(
    val isReady: Boolean = false,
    val activeEnginePackage: String = "",
    val isUsingDefaultEngine: Boolean = true,
    val isPersianSupported: Boolean = true,
    val engines: List<SystemTtsEngineInfo> = emptyList(),
    val voices: List<SystemVoiceInfo> = emptyList(),
    val errorMessage: UiText? = null
)

data class TtsPlaybackState(
    val isActive: Boolean = false,
    val isPlaying: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val activeWordIndex: Int = 0,
    val playbackSpeed: Float = 1.0f,
    val pitch: Float = 1.0f,
    val errorMessage: UiText? = null,
    val isPersianUnavailableError: Boolean = false
)

class TtsSpeechEngine(
    private val appContext: Context,
    private val scope: CoroutineScope,
    private val onBookFinished: () -> Unit = {}
) {
    private val _catalogState = MutableStateFlow(TtsCatalogState())
    val catalogState: StateFlow<TtsCatalogState> = _catalogState.asStateFlow()

    private val _playbackState = MutableStateFlow(TtsPlaybackState())
    val playbackState: StateFlow<TtsPlaybackState> = _playbackState.asStateFlow()

    private val _isSpeakingPreview = MutableStateFlow(false)
    val isSpeakingPreview: StateFlow<Boolean> = _isSpeakingPreview.asStateFlow()

    private data class WordSpan(
        val wordIndex: Int,
        val startChar: Int,
        val endChar: Int
    )

    private data class TtsChunk(
        val index: Int,
        val text: String,
        val wordSpans: List<WordSpan>,
        val startWordIndex: Int,
        val endWordIndex: Int
    )

    private data class PendingPreview(
        val text: String,
        val enginePackage: String,
        val voiceName: String,
        val pitch: Float,
        val rate: Float
    )

    private var tts: TextToSpeech? = null
    private var isEngineReady = false
    private var isInitializing = false
    private var loadedEnginePackage: String = ""

    private var configuredEnginePackage: String = ""
    private var configuredVoiceName: String = ""
    private var configuredPitch: Float = 1.0f
    private var configuredRate: Float = 1.0f
    private var configuredUiSpeed: Float = 1.0f

    private var words: List<SyncedWordEntity> = emptyList()
    private var wordTimingsMs: List<LongRange> = emptyList()
    private var totalDurationMs: Long = 0L
    private var chunks: List<TtsChunk> = emptyList()
    private var prefersPersianBook: Boolean = false

    private val generation = AtomicInteger(0)
    private var activeChunkIndex: Int = 0
    private var pendingSpeakFromWordIndex: Int? = null
    private var pendingPreview: PendingPreview? = null
    private var fallbackTickerJob: Job? = null
    private var rangeCallbackSeenForUtterance = false

    companion object {
        private const val TAG = "TtsSpeechEngine"
        private const val CHUNK_SOFT_SENTENCE_LIMIT = 240
        private const val CHUNK_HARD_CHAR_LIMIT = 380
        private const val PREVIEW_PREFIX = "preview_"
        private const val CHUNK_PREFIX = "chunk_"
    }

    fun refreshCatalog() {
        if (tts == null && !isInitializing) {
            initializeTts(configuredEnginePackage)
        } else if (isEngineReady) {
            tts?.let { publishCatalog(it) }
        }
    }

    fun updateVoiceConfig(
        enginePackage: String,
        voiceName: String,
        pitch: Float,
        effectiveRate: Float,
        uiSpeed: Float,
        restartIfPlaying: Boolean
    ) {
        val cleanedEngine = enginePackage.trim()
        val cleanedVoice = voiceName.trim()
        val clampedPitch = pitch.coerceIn(0.6f, 1.6f)
        val clampedRate = effectiveRate.coerceIn(0.4f, 2.8f)
        val clampedUiSpeed = uiSpeed.coerceIn(0.5f, 2.0f)

        val engineChanged = cleanedEngine != configuredEnginePackage
        val voiceOrToneChanged = cleanedVoice != configuredVoiceName ||
            kotlin.math.abs(clampedPitch - configuredPitch) > 0.01f ||
            kotlin.math.abs(clampedRate - configuredRate) > 0.01f

        configuredEnginePackage = cleanedEngine
        configuredVoiceName = cleanedVoice
        configuredPitch = clampedPitch
        configuredRate = clampedRate
        configuredUiSpeed = clampedUiSpeed

        _playbackState.value = _playbackState.value.copy(
            playbackSpeed = clampedUiSpeed,
            pitch = clampedPitch
        )

        if (engineChanged) {
            val wasPlaying = _playbackState.value.isPlaying && _playbackState.value.isActive
            val resumeWord = _playbackState.value.activeWordIndex
            if (wasPlaying) {
                pendingSpeakFromWordIndex = resumeWord
            }
            initializeTts(cleanedEngine)
            return
        }

        if (isEngineReady && voiceOrToneChanged) {
            tts?.let { applyEngineSettings(it, cleanedVoice, clampedPitch, clampedRate) }
            if (restartIfPlaying && _playbackState.value.isPlaying && _playbackState.value.isActive) {
                speakFromWord(_playbackState.value.activeWordIndex)
            }
        }
    }

    fun loadAndPlay(
        words: List<SyncedWordEntity>,
        startWordIndex: Int,
        uiSpeed: Float
    ) {
        prepareWords(words, startWordIndex, uiSpeed)
        if (words.isEmpty()) return
        play()
    }

    fun loadPaused(
        words: List<SyncedWordEntity>,
        startWordIndex: Int,
        uiSpeed: Float
    ) {
        stopInternal(keepActive = true)
        prepareWords(words, startWordIndex, uiSpeed)
    }

    private fun prepareWords(
        words: List<SyncedWordEntity>,
        startWordIndex: Int,
        uiSpeed: Float
    ) {
        this.words = words
        this.prefersPersianBook = words.take(500).any { containsPersianOrArabic(it.text) }
        this.wordTimingsMs = buildSyntheticWordTimings(words)
        this.totalDurationMs = wordTimingsMs.lastOrNull()?.last ?: 0L
        this.chunks = buildChunks(words)
        this.configuredUiSpeed = uiSpeed.coerceIn(0.5f, 2.0f)

        val maxIdx = (words.size - 1).coerceAtLeast(0)
        val safeWord = startWordIndex.coerceIn(0, maxIdx)
        val posMs = wordTimingsMs.getOrNull(safeWord)?.first ?: 0L

        _playbackState.value = TtsPlaybackState(
            isActive = words.isNotEmpty(),
            isPlaying = false,
            currentPositionMs = posMs,
            durationMs = totalDurationMs,
            activeWordIndex = safeWord,
            playbackSpeed = configuredUiSpeed,
            pitch = configuredPitch,
            errorMessage = null
        )
    }

    fun togglePlayPause() {
        if (!_playbackState.value.isActive || words.isEmpty()) return
        if (_playbackState.value.isPlaying) pause() else play()
    }

    fun play() {
        if (words.isEmpty()) return
        val current = _playbackState.value
        val targetWord = if (current.activeWordIndex >= words.lastIndex &&
            current.durationMs > 0L &&
            current.currentPositionMs >= current.durationMs - 400L
        ) {
            0
        } else {
            current.activeWordIndex.coerceIn(0, words.lastIndex)
        }
        speakFromWord(targetWord)
    }

    fun pause() {
        stopInternal(keepActive = true)
        _playbackState.value = _playbackState.value.copy(isPlaying = false)
    }

    fun seekToWord(wordIndex: Int) {
        if (!_playbackState.value.isActive || words.isEmpty()) return
        val safeIdx = wordIndex.coerceIn(0, words.lastIndex)
        val posMs = wordTimingsMs.getOrNull(safeIdx)?.first ?: 0L
        val wasPlaying = _playbackState.value.isPlaying
        _playbackState.value = _playbackState.value.copy(
            activeWordIndex = safeIdx,
            currentPositionMs = posMs,
            errorMessage = null
        )
        if (wasPlaying) {
            speakFromWord(safeIdx)
        }
    }

    fun seekToPositionMs(positionMs: Long) {
        if (!_playbackState.value.isActive || words.isEmpty()) return
        val clamped = positionMs.coerceIn(0L, totalDurationMs.coerceAtLeast(1L))
        val targetIdx = findWordIndexForPosition(clamped)
        seekToWord(targetIdx)
    }

    fun skipBySeconds(deltaSeconds: Int) {
        if (!_playbackState.value.isActive || words.isEmpty()) return
        val effectiveDeltaMs = (deltaSeconds * 1000L * configuredRate).roundToLong()
        val targetMs = (_playbackState.value.currentPositionMs + effectiveDeltaMs)
            .coerceIn(0L, totalDurationMs.coerceAtLeast(1L))
        seekToPositionMs(targetMs)
    }

    fun previewVoice(
        sampleText: String,
        enginePackage: String,
        voiceName: String,
        pitch: Float,
        rate: Float
    ) {
        val cleanedText = sampleText.trim().ifEmpty { appContext.getString(R.string.speech_preview_fallback) }
        val cleanedEngine = enginePackage.trim()
        val cleanedVoice = voiceName.trim()
        val clampedPitch = pitch.coerceIn(0.6f, 1.6f)
        val clampedRate = rate.coerceIn(0.4f, 2.8f)

        // Pause active book narration if currently speaking so preview plays cleanly
        if (_playbackState.value.isPlaying) {
            pause()
        }

        val request = PendingPreview(
            text = cleanedText,
            enginePackage = cleanedEngine,
            voiceName = cleanedVoice,
            pitch = clampedPitch,
            rate = clampedRate
        )

        if (tts == null || !isEngineReady || cleanedEngine != loadedEnginePackage) {
            pendingPreview = request
            initializeTts(cleanedEngine)
            return
        }

        if ((containsPersianOrArabic(cleanedText) || prefersPersianBook) &&
            _catalogState.value.isReady &&
            !_catalogState.value.isPersianSupported &&
            !isVoicePersian(tts, cleanedVoice)
        ) {
            _playbackState.value = _playbackState.value.copy(isPersianUnavailableError = true)
            return
        }

        speakPreviewNow(request)
    }

    fun clearError() {
        _playbackState.value = _playbackState.value.copy(
            errorMessage = null,
            isPersianUnavailableError = false
        )
    }

    fun stopPreview() {
        pendingPreview = null
        if (_isSpeakingPreview.value) {
            generation.incrementAndGet()
            runCatching { tts?.stop() }
            _isSpeakingPreview.value = false
        }
    }

    fun releasePlayback() {
        stopInternal(keepActive = false)
        words = emptyList()
        wordTimingsMs = emptyList()
        chunks = emptyList()
        totalDurationMs = 0L
        _playbackState.value = TtsPlaybackState(
            playbackSpeed = configuredUiSpeed,
            pitch = configuredPitch
        )
    }

    fun releaseAll() {
        releasePlayback()
        pendingPreview = null
        pendingSpeakFromWordIndex = null
        _isSpeakingPreview.value = false
        destroyTtsInstance()
    }

    private fun stopInternal(keepActive: Boolean) {
        generation.incrementAndGet()
        fallbackTickerJob?.cancel()
        fallbackTickerJob = null
        pendingSpeakFromWordIndex = null
        _isSpeakingPreview.value = false
        runCatching { tts?.stop() }
        if (!keepActive) {
            _playbackState.value = _playbackState.value.copy(
                isActive = false,
                isPlaying = false
            )
        }
    }

    private fun speakFromWord(wordIndex: Int) {
        if (words.isEmpty() || chunks.isEmpty()) return
        val safeIdx = wordIndex.coerceIn(0, words.lastIndex)
        val posMs = wordTimingsMs.getOrNull(safeIdx)?.first ?: 0L

        if (tts != null &&
            isEngineReady &&
            configuredEnginePackage == loadedEnginePackage &&
            prefersPersianBook &&
            _catalogState.value.isReady &&
            !_catalogState.value.isPersianSupported &&
            !isVoicePersian(tts, configuredVoiceName)
        ) {
            _playbackState.value = _playbackState.value.copy(
                isPlaying = false,
                isPersianUnavailableError = true,
                errorMessage = null
            )
            return
        }

        _playbackState.value = _playbackState.value.copy(
            isActive = true,
            isPlaying = true,
            activeWordIndex = safeIdx,
            currentPositionMs = posMs,
            durationMs = totalDurationMs,
            playbackSpeed = configuredUiSpeed,
            pitch = configuredPitch,
            errorMessage = null,
            isPersianUnavailableError = false
        )

        if (tts == null || !isEngineReady || configuredEnginePackage != loadedEnginePackage) {
            pendingSpeakFromWordIndex = safeIdx
            initializeTts(configuredEnginePackage)
            return
        }

        speakChunkFromWord(safeIdx)
    }

    private fun speakChunkFromWord(wordIndex: Int) {
        val engine = tts ?: return
        if (!isEngineReady || chunks.isEmpty()) return
        if (prefersPersianBook &&
            _catalogState.value.isReady &&
            !_catalogState.value.isPersianSupported &&
            !isVoicePersian(engine, configuredVoiceName)
        ) {
            _playbackState.value = _playbackState.value.copy(
                isPlaying = false,
                isPersianUnavailableError = true,
                errorMessage = null
            )
            return
        }

        val chunkIdx = chunks.indexOfFirst { wordIndex in it.startWordIndex..it.endWordIndex }
            .takeIf { it >= 0 } ?: 0
        val chunk = chunks[chunkIdx]
        val spanIdx = chunk.wordSpans.indexOfFirst { it.wordIndex >= wordIndex }
            .takeIf { it >= 0 } ?: 0

        val subSpans: List<WordSpan>
        val spokenText: String
        if (spanIdx == 0) {
            spokenText = chunk.text
            subSpans = chunk.wordSpans
        } else {
            val sliceStart = chunk.wordSpans[spanIdx].startChar
            spokenText = chunk.text.substring(sliceStart)
            subSpans = chunk.wordSpans.drop(spanIdx).map {
                it.copy(
                    startChar = it.startChar - sliceStart,
                    endChar = it.endChar - sliceStart
                )
            }
        }

        activeChunkIndex = chunkIdx
        val gen = generation.incrementAndGet()
        _isSpeakingPreview.value = false
        applyEngineSettings(engine, configuredVoiceName, configuredPitch, configuredRate)

        val utteranceId = "${CHUNK_PREFIX}${gen}_${chunkIdx}"
        val params = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
        }
        val status = engine.speak(spokenText, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        if (status == TextToSpeech.ERROR) {
            _playbackState.value = _playbackState.value.copy(
                isPlaying = false,
                errorMessage = UiText.Res(R.string.speech_error_engine_start_failed)
            )
        } else {
            // Store active sub-spans for range lookup & fallback ticker
            currentSpokenSpans = subSpans
            currentSpokenGen = gen
        }
    }

    private var currentSpokenSpans: List<WordSpan> = emptyList()
    private var currentSpokenGen: Int = -1

    private fun speakPreviewNow(request: PendingPreview) {
        val engine = tts ?: return
        if (!isEngineReady) return
        val gen = generation.incrementAndGet()
        fallbackTickerJob?.cancel()
        fallbackTickerJob = null
        applyEngineSettings(engine, request.voiceName, request.pitch, request.rate)

        val utteranceId = "${PREVIEW_PREFIX}${gen}"
        val params = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
        }
        _isSpeakingPreview.value = true
        val status = engine.speak(request.text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        if (status == TextToSpeech.ERROR) {
            _isSpeakingPreview.value = false
        }
    }

    private fun initializeTts(targetEnginePackage: String) {
        val cleanedTarget = targetEnginePackage.trim()
        if (isInitializing && cleanedTarget == loadedEnginePackage) return

        destroyTtsInstance()
        isInitializing = true
        isEngineReady = false
        loadedEnginePackage = cleanedTarget

        val listener = TextToSpeech.OnInitListener { status ->
            scope.launch(Dispatchers.Main.immediate) {
                isInitializing = false
                val activeTts = tts
                if (status != TextToSpeech.SUCCESS || activeTts == null) {
                    isEngineReady = false
                    _isSpeakingPreview.value = false
                    _catalogState.value = _catalogState.value.copy(
                        isReady = true,
                        activeEnginePackage = cleanedTarget,
                        isUsingDefaultEngine = cleanedTarget.isBlank(),
                        isPersianSupported = false,
                        errorMessage = UiText.Res(R.string.speech_error_unavailable)
                    )
                    if (_playbackState.value.isPlaying) {
                        _playbackState.value = _playbackState.value.copy(
                            isPlaying = false,
                            errorMessage = if (prefersPersianBook) null else UiText.Res(R.string.speech_error_init_failed),
                            isPersianUnavailableError = prefersPersianBook
                        )
                    }
                    pendingSpeakFromWordIndex = null
                    pendingPreview = null
                    return@launch
                }

                isEngineReady = true
                configureTtsListenerAndAudio(activeTts)
                publishCatalog(activeTts)

                val previewToRun = pendingPreview
                val wordToSpeak = pendingSpeakFromWordIndex
                pendingPreview = null
                pendingSpeakFromWordIndex = null

                if (previewToRun != null && previewToRun.enginePackage == cleanedTarget) {
                    if ((containsPersianOrArabic(previewToRun.text) || prefersPersianBook) &&
                        !_catalogState.value.isPersianSupported &&
                        !isVoicePersian(activeTts, previewToRun.voiceName)
                    ) {
                        _playbackState.value = _playbackState.value.copy(isPersianUnavailableError = true)
                    } else {
                        speakPreviewNow(previewToRun)
                    }
                } else if (wordToSpeak != null && _playbackState.value.isPlaying) {
                    if (prefersPersianBook &&
                        !_catalogState.value.isPersianSupported &&
                        !isVoicePersian(activeTts, configuredVoiceName)
                    ) {
                        _playbackState.value = _playbackState.value.copy(
                            isPlaying = false,
                            isPersianUnavailableError = true,
                            errorMessage = null
                        )
                    } else {
                        speakChunkFromWord(wordToSpeak)
                    }
                }
            }
        }

        try {
            tts = if (cleanedTarget.isNotEmpty()) {
                TextToSpeech(appContext, listener, cleanedTarget)
            } else {
                TextToSpeech(appContext, listener)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed creating TextToSpeech instance", e)
            isInitializing = false
            isEngineReady = false
            _catalogState.value = _catalogState.value.copy(
                isReady = true,
                isPersianSupported = false,
                errorMessage = e.toUiText(R.string.speech_error_start_failed)
            )
        }
    }

    private fun destroyTtsInstance() {
        fallbackTickerJob?.cancel()
        fallbackTickerJob = null
        isEngineReady = false
        isInitializing = false
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }

    private fun configureTtsListenerAndAudio(engine: TextToSpeech) {
        runCatching {
            engine.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
        }

        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                val id = utteranceId ?: return
                scope.launch(Dispatchers.Main.immediate) {
                    if (id.startsWith(PREVIEW_PREFIX)) {
                        val gen = id.removePrefix(PREVIEW_PREFIX).toIntOrNull()
                        if (gen == generation.get()) {
                            _isSpeakingPreview.value = true
                        }
                        return@launch
                    }
                    if (!id.startsWith(CHUNK_PREFIX)) return@launch
                    val parts = id.removePrefix(CHUNK_PREFIX).split("_")
                    val gen = parts.getOrNull(0)?.toIntOrNull() ?: return@launch
                    if (gen != generation.get() || !_playbackState.value.isPlaying) return@launch

                    rangeCallbackSeenForUtterance = false
                    val firstSpan = if (currentSpokenGen == gen) {
                        currentSpokenSpans.firstOrNull()
                    } else null

                    if (firstSpan != null) {
                        updateActiveWordFromEngine(firstSpan.wordIndex)
                        startFallbackWordTicker(gen, currentSpokenSpans)
                    }
                }
            }

            override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                val id = utteranceId ?: return
                if (!id.startsWith(CHUNK_PREFIX)) return
                scope.launch(Dispatchers.Main.immediate) {
                    val parts = id.removePrefix(CHUNK_PREFIX).split("_")
                    val gen = parts.getOrNull(0)?.toIntOrNull() ?: return@launch
                    if (gen != generation.get() || !_playbackState.value.isPlaying) return@launch

                    rangeCallbackSeenForUtterance = true
                    fallbackTickerJob?.cancel()
                    fallbackTickerJob = null

                    val spans = if (currentSpokenGen == gen) currentSpokenSpans else return@launch
                    val matched = spans.firstOrNull { start in it.startChar until it.endChar }
                        ?: spans.lastOrNull { it.startChar <= start }
                        ?: spans.firstOrNull()
                    if (matched != null) {
                        updateActiveWordFromEngine(matched.wordIndex)
                    }
                }
            }

            override fun onDone(utteranceId: String?) {
                val id = utteranceId ?: return
                scope.launch(Dispatchers.Main.immediate) {
                    if (id.startsWith(PREVIEW_PREFIX)) {
                        val gen = id.removePrefix(PREVIEW_PREFIX).toIntOrNull()
                        if (gen == generation.get()) {
                            _isSpeakingPreview.value = false
                            // Restore user's configured engine if preview used another engine
                            if (configuredEnginePackage != loadedEnginePackage) {
                                initializeTts(configuredEnginePackage)
                            }
                        }
                        return@launch
                    }
                    if (!id.startsWith(CHUNK_PREFIX)) return@launch
                    val parts = id.removePrefix(CHUNK_PREFIX).split("_")
                    val gen = parts.getOrNull(0)?.toIntOrNull() ?: return@launch
                    val chunkIdx = parts.getOrNull(1)?.toIntOrNull() ?: return@launch
                    if (gen != generation.get()) return@launch

                    fallbackTickerJob?.cancel()
                    fallbackTickerJob = null

                    if (!_playbackState.value.isPlaying) return@launch

                    val nextChunkIdx = chunkIdx + 1
                    if (nextChunkIdx < chunks.size) {
                        val nextStartWord = chunks[nextChunkIdx].startWordIndex
                        updateActiveWordFromEngine(nextStartWord)
                        speakChunkFromWord(nextStartWord)
                    } else {
                        val lastIdx = (words.size - 1).coerceAtLeast(0)
                        _playbackState.value = _playbackState.value.copy(
                            isPlaying = false,
                            activeWordIndex = lastIdx,
                            currentPositionMs = totalDurationMs
                        )
                        onBookFinished()
                    }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                handleError(utteranceId)
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                handleError(utteranceId)
            }

            private fun handleError(utteranceId: String?) {
                val id = utteranceId ?: return
                scope.launch(Dispatchers.Main.immediate) {
                    if (id.startsWith(PREVIEW_PREFIX)) {
                        _isSpeakingPreview.value = false
                        return@launch
                    }
                    if (!id.startsWith(CHUNK_PREFIX)) return@launch
                    val gen = id.removePrefix(CHUNK_PREFIX).split("_").firstOrNull()?.toIntOrNull()
                        ?: return@launch
                    if (gen != generation.get()) return@launch

                    fallbackTickerJob?.cancel()
                    fallbackTickerJob = null
                    _playbackState.value = _playbackState.value.copy(
                        isPlaying = false,
                        errorMessage = UiText.Res(R.string.speech_error_playback)
                    )
                }
            }
        })
    }

    private fun startFallbackWordTicker(gen: Int, spans: List<WordSpan>) {
        fallbackTickerJob?.cancel()
        if (spans.size <= 1) return
        fallbackTickerJob = scope.launch {
            delay(180L)
            if (!isActive || rangeCallbackSeenForUtterance || gen != generation.get()) return@launch
            for (i in 1 until spans.size) {
                if (!isActive || rangeCallbackSeenForUtterance || gen != generation.get() || !_playbackState.value.isPlaying) {
                    break
                }
                val prevSpan = spans[i - 1]
                val currSpan = spans[i]
                val wordText = words.getOrNull(prevSpan.wordIndex)?.text.orEmpty()
                val stepMs = estimateWordMs(wordText, configuredRate)
                delay(stepMs)
                if (!isActive || rangeCallbackSeenForUtterance || gen != generation.get() || !_playbackState.value.isPlaying) {
                    break
                }
                updateActiveWordFromEngine(currSpan.wordIndex)
            }
        }
    }

    private fun updateActiveWordFromEngine(wordIndex: Int) {
        if (words.isEmpty()) return
        val safeIdx = wordIndex.coerceIn(0, words.lastIndex)
        val posMs = wordTimingsMs.getOrNull(safeIdx)?.first ?: 0L
        if (_playbackState.value.activeWordIndex != safeIdx || _playbackState.value.currentPositionMs != posMs) {
            _playbackState.value = _playbackState.value.copy(
                activeWordIndex = safeIdx,
                currentPositionMs = posMs
            )
        }
    }

    private fun applyEngineSettings(
        engine: TextToSpeech,
        voiceName: String,
        pitch: Float,
        rate: Float
    ) {
        runCatching { engine.setPitch(pitch.coerceIn(0.6f, 1.6f)) }
        runCatching { engine.setSpeechRate(rate.coerceIn(0.4f, 2.8f)) }

        val availableVoices = runCatching { engine.voices }.getOrNull().orEmpty()
        if (voiceName.isNotBlank()) {
            val matched = availableVoices.firstOrNull { it.name == voiceName }
            if (matched != null) {
                runCatching { engine.voice = matched }
                return
            }
        }

        // System default mode: prefer matching Persian voice if book prose is Persian and default isn't
        val defaultVoice = runCatching { engine.defaultVoice }.getOrNull()
        if (prefersPersianBook && defaultVoice?.locale?.language?.equals("fa", ignoreCase = true) != true) {
            val persianVoice = availableVoices
                .filter { it.locale?.language?.equals("fa", ignoreCase = true) == true }
                .sortedWith(
                    compareBy<Voice> { it.isNetworkConnectionRequired }
                        .thenByDescending { it.quality }
                )
                .firstOrNull()
            if (persianVoice != null) {
                runCatching { engine.voice = persianVoice }
                return
            }
        }

        if (defaultVoice != null) {
            runCatching { engine.voice = defaultVoice }
        }
    }

    private fun publishCatalog(engine: TextToSpeech) {
        val defaultPkg = runCatching { engine.defaultEngine }.getOrNull().orEmpty()
        val resolvedActivePkg = loadedEnginePackage.ifBlank { defaultPkg }

        val engineInfos = runCatching { engine.engines }.getOrNull().orEmpty()
            .map { info ->
                SystemTtsEngineInfo(
                    packageName = info.name.orEmpty(),
                    label = info.label?.takeIf { it.isNotBlank() } ?: info.name.orEmpty(),
                    isDefault = info.name == defaultPkg
                )
            }
            .filter { it.packageName.isNotBlank() }
            .sortedWith(compareByDescending<SystemTtsEngineInfo> { it.isDefault }.thenBy { it.label.lowercase(Locale.US) })

        val rawVoices = runCatching { engine.voices }.getOrNull().orEmpty()
        val voiceList = rawVoices
            .map { voice ->
                val locale = voice.locale ?: Locale.getDefault()
                val localeLabel = locale.getDisplayName(Locale.getDefault())
                    .takeIf { it.isNotBlank() }
                    ?: locale.toLanguageTag()
                val shortSuffix = extractVoiceShortCode(voice)
                val shortCode = buildFriendlyVoiceName(voice, localeLabel, shortSuffix)
                SystemVoiceInfo(
                    name = voice.name,
                    localeTag = locale.toLanguageTag(),
                    displayName = shortCode,
                    shortCode = shortSuffix,
                    quality = voice.quality,
                    isNetworkRequired = voice.isNetworkConnectionRequired
                )
            }
            .sortedWith(
                compareBy<SystemVoiceInfo> { it.localeTag }
                    .thenBy { it.isNetworkRequired }
                    .thenByDescending { it.quality }
                    .thenBy { it.displayName }
            )

        val persianSupported = isPersianLanguageSupported(engine, rawVoices)
        val usingDefaultEngine = configuredEnginePackage.isBlank() ||
            (defaultPkg.isNotBlank() && resolvedActivePkg == defaultPkg) ||
            engineInfos.firstOrNull { it.packageName == resolvedActivePkg }?.isDefault == true

        _catalogState.value = TtsCatalogState(
            isReady = true,
            activeEnginePackage = resolvedActivePkg,
            isUsingDefaultEngine = usingDefaultEngine,
            isPersianSupported = persianSupported,
            engines = engineInfos,
            voices = voiceList,
            errorMessage = null
        )
    }

    private fun isVoicePersian(engine: TextToSpeech?, voiceName: String): Boolean {
        if (engine == null || voiceName.isBlank()) return false
        val matched = runCatching { engine.voices }
            .getOrNull()
            .orEmpty()
            .firstOrNull { it.name == voiceName }
            ?: return false
        val lang = matched.locale?.language.orEmpty()
        val isFa = lang.equals("fa", ignoreCase = true) || lang.equals("pes", ignoreCase = true)
        val notInstalled = matched.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) == true
        return isFa && !notInstalled
    }

    private fun isPersianLanguageSupported(
        engine: TextToSpeech,
        rawVoices: Collection<Voice>
    ): Boolean {
        val faStatus = runCatching { engine.isLanguageAvailable(Locale("fa")) }
            .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        val faIrStatus = runCatching { engine.isLanguageAvailable(Locale("fa", "IR")) }
            .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        val langAvailable = faStatus >= TextToSpeech.LANG_AVAILABLE ||
            faIrStatus >= TextToSpeech.LANG_AVAILABLE
        val missingDataExplicitly = faStatus == TextToSpeech.LANG_MISSING_DATA ||
            faIrStatus == TextToSpeech.LANG_MISSING_DATA

        val persianVoices = rawVoices.filter { voice ->
            val lang = voice.locale?.language.orEmpty()
            lang.equals("fa", ignoreCase = true) || lang.equals("pes", ignoreCase = true)
        }
        val hasInstalledPersianVoice = persianVoices.any { voice ->
            voice.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) != true
        }

        return when {
            persianVoices.isNotEmpty() -> hasInstalledPersianVoice && !missingDataExplicitly &&
                (langAvailable || (faStatus != TextToSpeech.LANG_NOT_SUPPORTED || faIrStatus != TextToSpeech.LANG_NOT_SUPPORTED))
            else -> langAvailable
        }
    }

    private fun extractVoiceShortCode(voice: Voice): String {
        val raw = voice.name.trim()
        val suffix = raw
            .substringAfterLast('-', raw)
            .substringBefore('#')
            .takeIf { it.isNotBlank() && it.length <= 12 && !it.equals("local", ignoreCase = true) && !it.equals("network", ignoreCase = true) }
            ?: raw.split('-', '_').lastOrNull {
                it.isNotBlank() && !it.equals("local", ignoreCase = true) && !it.equals("network", ignoreCase = true)
            }.orEmpty()
        return suffix.uppercase(Locale.US)
    }

    private fun buildFriendlyVoiceName(voice: Voice, localeLabel: String, suffix: String): String {
        val qualityLabel = when {
            voice.quality >= Voice.QUALITY_VERY_HIGH -> "HD"
            voice.quality >= Voice.QUALITY_HIGH -> "High"
            else -> ""
        }

        return buildString {
            append(localeLabel)
            if (suffix.isNotBlank()) {
                append(" · ")
                append(suffix)
            }
            if (qualityLabel.isNotBlank()) {
                append(" (")
                append(qualityLabel)
                append(")")
            }
        }
    }

    private fun buildSyntheticWordTimings(words: List<SyncedWordEntity>): List<LongRange> {
        if (words.isEmpty()) return emptyList()
        var cursor = 0L
        return words.map { word ->
            val duration = estimateWordMs(word.text, rate = 1.0f)
            val start = cursor
            val end = cursor + duration
            cursor = end
            start..end
        }
    }

    private fun estimateWordMs(text: String, rate: Float): Long {
        val safeRate = rate.coerceIn(0.4f, 2.8f)
        val charBonus = (text.length.coerceIn(1, 14) * 28L)
        val pauseBonus = when {
            text.endsWith(".") || text.endsWith("!") || text.endsWith("?") || text.endsWith("؟") -> 240L
            text.endsWith(",") || text.endsWith(";") || text.endsWith(":") || text.endsWith("،") -> 130L
            else -> 0L
        }
        val baseMs = 210L + charBonus + pauseBonus
        return (baseMs / safeRate).roundToLong().coerceIn(90L, 1800L)
    }

    private fun buildChunks(words: List<SyncedWordEntity>): List<TtsChunk> {
        if (words.isEmpty()) return emptyList()
        val result = mutableListOf<TtsChunk>()
        val builder = StringBuilder()
        val spans = mutableListOf<WordSpan>()
        var currentParagraph = words.first().paragraphIndex

        fun flushChunk() {
            if (spans.isEmpty()) return
            result.add(
                TtsChunk(
                    index = result.size,
                    text = builder.toString(),
                    wordSpans = spans.toList(),
                    startWordIndex = spans.first().wordIndex,
                    endWordIndex = spans.last().wordIndex
                )
            )
            builder.clear()
            spans.clear()
        }

        words.forEach { word ->
            if (word.paragraphIndex != currentParagraph && spans.isNotEmpty()) {
                flushChunk()
            }
            currentParagraph = word.paragraphIndex

            val token = word.text
            val projectedAdd = (if (builder.isEmpty()) 0 else 1) + token.length
            if (spans.isNotEmpty() && builder.length + projectedAdd > CHUNK_HARD_CHAR_LIMIT) {
                flushChunk()
            }

            if (builder.isNotEmpty()) {
                builder.append(' ')
            }
            val startChar = builder.length
            builder.append(token)
            val endChar = builder.length
            spans.add(WordSpan(word.wordIndex, startChar, endChar))

            val endsSentence = token.endsWith(".") || token.endsWith("!") ||
                token.endsWith("?") || token.endsWith("؟")
            if (endsSentence && builder.length >= CHUNK_SOFT_SENTENCE_LIMIT) {
                flushChunk()
            }
        }
        flushChunk()
        return result
    }

    private fun findWordIndexForPosition(positionMs: Long): Int {
        if (wordTimingsMs.isEmpty()) return 0
        var low = 0
        var high = wordTimingsMs.lastIndex
        var best = 0
        while (low <= high) {
            val mid = (low + high) ushr 1
            val start = wordTimingsMs[mid].first
            if (positionMs < start) {
                high = mid - 1
            } else {
                best = mid
                low = mid + 1
            }
        }
        return best
    }
}
