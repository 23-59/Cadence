package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
import android.util.Log
import com.example.R
import com.example.data.local.SyncedWordEntity
import com.example.data.preferences.GeminiTtsStyleOption
import com.example.network.AcousticTimestampCalibrator
import com.example.network.GeminiTranscriptionClient
import com.example.util.UiText
import com.example.util.toUiText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToLong
import kotlin.math.sqrt

data class GeminiTtsPlaybackState(
    val isActive: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val activeWordIndex: Int = 0,
    val playbackSpeed: Float = 1.0f,
    val errorMessage: UiText? = null
)

internal data class GeminiTtsChunk(
    val index: Int,
    val text: String,
    val words: List<SyncedWordEntity>,
    val startWordIndex: Int,
    val endWordIndex: Int
)

class GeminiTtsEngine(
    private val appContext: Context,
    private val scope: CoroutineScope,
    private val geminiClient: GeminiTranscriptionClient = GeminiTranscriptionClient(),
    private val onBookFinished: () -> Unit = {}
) {
    private val _playbackState = MutableStateFlow(GeminiTtsPlaybackState())
    val playbackState: StateFlow<GeminiTtsPlaybackState> = _playbackState.asStateFlow()

    private val _isSpeakingPreview = MutableStateFlow(false)
    val isSpeakingPreview: StateFlow<Boolean> = _isSpeakingPreview.asStateFlow()

    private val _previewingVoiceName = MutableStateFlow<String?>(null)
    val previewingVoiceName: StateFlow<String?> = _previewingVoiceName.asStateFlow()

    private val synthMutex = Mutex()
    private val generation = AtomicInteger(0)

    private var bookId: Long = 0L
    private var words: List<SyncedWordEntity> = emptyList()
    private var chunks: List<GeminiTtsChunk> = emptyList()
    private var bookWordEstimatedSpans: List<LongRange> = emptyList()
    private var chunkEstimatedStartMs: List<Long> = emptyList()
    private var totalEstimatedDurationMs: Long = 0L

    private var configuredApiKey: String = ""
    private var configuredVoiceName: String = "Kore"
    private var configuredStyle: GeminiTtsStyleOption = GeminiTtsStyleOption.NATURAL
    private var configuredSpeed: Float = 1.0f

    private var mediaPlayer: MediaPlayer? = null
    private var previewPlayer: MediaPlayer? = null
    private var playJob: Job? = null
    private var tickJob: Job? = null
    private var prefetchJob: Job? = null
    private var previewJob: Job? = null

    private var activeChunkIndex: Int = 0
    private var activeChunkWordSpans: List<LongRange> = emptyList()
    private var activeChunkDurationMs: Long = 0L

    private val cacheRoot: File by lazy {
        File(appContext.cacheDir, "gemini_tts").apply { mkdirs() }
    }

    companion object {
        private const val TAG = "GeminiTtsEngine"
        private const val MAX_CACHE_FILES = 64

        internal fun planChunks(words: List<SyncedWordEntity>): List<GeminiTtsChunk> {
            if (words.isEmpty()) return emptyList()
            val result = mutableListOf<GeminiTtsChunk>()
            val bucket = mutableListOf<SyncedWordEntity>()

            fun flush() {
                if (bucket.isEmpty()) return
                val text = bucket.joinToString(" ") { it.text }.trim()
                if (text.isNotEmpty()) {
                    result.add(
                        GeminiTtsChunk(
                            index = result.size,
                            text = text,
                            words = bucket.toList(),
                            startWordIndex = bucket.first().wordIndex,
                            endWordIndex = bucket.last().wordIndex
                        )
                    )
                }
                bucket.clear()
            }

            for (word in words) {
                val prev = bucket.lastOrNull()
                if (prev != null) {
                    val paraChanged = word.paragraphIndex != prev.paragraphIndex
                    val speakerChanged = word.speakerLabel != null &&
                        prev.speakerLabel != null &&
                        word.speakerLabel != prev.speakerLabel
                    val hitHardLimit = bucket.size >= 68
                    val hitSoftSentenceLimit = bucket.size >= 40 && endsWithSentenceEnd(prev.text)
                    if (paraChanged || speakerChanged || hitHardLimit || hitSoftSentenceLimit) {
                        flush()
                    }
                }
                bucket.add(word)
            }
            flush()
            return result
        }

        private fun endsWithSentenceEnd(token: String): Boolean {
            val trimmed = token.trimEnd('"', '\'', '”', '’', ')', '»', ']')
            if (trimmed.isEmpty()) return false
            return when (trimmed.last()) {
                '.', '!', '?', '…', '؟', '۔' -> true
                else -> false
            }
        }

        internal fun computeChunkWordTimingsFromWavBytes(
            chunkWords: List<SyncedWordEntity>,
            wavBytes: ByteArray
        ): Pair<List<LongRange>, Long> {
            if (chunkWords.isEmpty()) return emptyList<LongRange>() to 0L
            val parsedWav = extractPcm16MetadataAndRms(wavBytes)
            val totalDurationMs = parsedWav.durationMs.coerceAtLeast(chunkWords.size * 180L)

            val weights = chunkWords.map { word ->
                val base = word.text.length.coerceIn(2, 16).toDouble()
                val pause = when {
                    endsWithSentenceEnd(word.text) -> 4.5
                    word.text.endsWith(",") || word.text.endsWith("،") || word.text.endsWith(";") -> 2.0
                    else -> 0.0
                }
                base + pause
            }
            val totalWeight = weights.sum().coerceAtLeast(1.0)
            var cursor = 0.0
            val initialWords = chunkWords.mapIndexed { idx, word ->
                val spanMs = (weights[idx] / totalWeight) * totalDurationMs
                val s = cursor.roundToLong().coerceAtLeast(0L)
                cursor += spanMs
                val e = cursor.roundToLong().coerceAtLeast(s + 30L)
                word.copy(wordIndex = idx, startMs = s, endMs = e)
            }

            val calibrated = AcousticTimestampCalibrator.calibrateChunkWords(
                words = initialWords,
                chunkDurationMs = totalDurationMs,
                profile = parsedWav.speechProfile
            )
            val spans = calibrated.map { it.startMs..it.endMs }
            return spans to totalDurationMs
        }

        private data class ParsedWavPcmInfo(
            val durationMs: Long,
            val speechProfile: com.example.network.ChunkSpeechProfile?
        )

        private fun extractPcm16MetadataAndRms(wavBytes: ByteArray): ParsedWavPcmInfo {
            if (wavBytes.size <= 44) return ParsedWavPcmInfo(0L, null)
            val hasRiff = wavBytes[0] == 'R'.code.toByte() &&
                wavBytes[1] == 'I'.code.toByte() &&
                wavBytes[2] == 'F'.code.toByte() &&
                wavBytes[3] == 'F'.code.toByte()
            val sampleRate = if (hasRiff) {
                readIntLe(wavBytes, 24).coerceIn(8_000, 96_000)
            } else {
                24_000
            }
            val channels = if (hasRiff) readShortLe(wavBytes, 22).coerceIn(1, 2) else 1
            val headerOffset = if (hasRiff) 44 else 0
            val pcmByteCount = (wavBytes.size - headerOffset).coerceAtLeast(0)
            val totalSampleFrames = pcmByteCount / (2 * channels)
            val durationMs = ((totalSampleFrames.toLong() * 1000L) / sampleRate).coerceAtLeast(0L)
            if (durationMs <= 0L || totalSampleFrames < 10) {
                return ParsedWavPcmInfo(durationMs, null)
            }

            val frameDurationMs = 25L
            val samplesPerWindow = ((sampleRate * frameDurationMs) / 1000L).toInt().coerceAtLeast(1)
            val rmsValues = mutableListOf<Double>()
            var sumSq = 0.0
            var count = 0

            var byteIdx = headerOffset
            val stride = 2 * channels
            while (byteIdx + 1 < wavBytes.size) {
                val low = wavBytes[byteIdx].toInt() and 0xFF
                val high = wavBytes[byteIdx + 1].toInt()
                val sample = ((high shl 8) or low).toShort().toDouble()
                sumSq += sample * sample
                count++
                if (count >= samplesPerWindow) {
                    rmsValues.add(sqrt(sumSq / count))
                    sumSq = 0.0
                    count = 0
                }
                byteIdx += stride
            }
            if (count > 0) {
                rmsValues.add(sqrt(sumSq / count))
            }

            val profile = AcousticTimestampCalibrator.buildSpeechProfileFromFrameRms(
                frameRmsValues = rmsValues,
                frameDurationMs = frameDurationMs,
                chunkDurationMs = durationMs
            )
            return ParsedWavPcmInfo(durationMs = durationMs, speechProfile = profile)
        }

        private fun readIntLe(src: ByteArray, offset: Int): Int {
            if (offset + 3 >= src.size) return 24_000
            return (src[offset].toInt() and 0xFF) or
                ((src[offset + 1].toInt() and 0xFF) shl 8) or
                ((src[offset + 2].toInt() and 0xFF) shl 16) or
                ((src[offset + 3].toInt() and 0xFF) shl 24)
        }

        private fun readShortLe(src: ByteArray, offset: Int): Int {
            if (offset + 1 >= src.size) return 1
            return (src[offset].toInt() and 0xFF) or
                ((src[offset + 1].toInt() and 0xFF) shl 8)
        }
    }

    fun updateConfig(
        apiKey: String,
        voiceName: String,
        style: GeminiTtsStyleOption,
        playbackSpeed: Float,
        restartIfPlaying: Boolean
    ) {
        val cleanedKey = apiKey.trim()
        val cleanedVoice = voiceName.trim().ifEmpty { "Kore" }
        val clampedSpeed = playbackSpeed.coerceIn(0.5f, 2.0f)

        val voiceOrStyleChanged = cleanedVoice != configuredVoiceName || style != configuredStyle
        val speedChanged = kotlin.math.abs(clampedSpeed - configuredSpeed) > 0.01f

        configuredApiKey = cleanedKey
        configuredVoiceName = cleanedVoice
        configuredStyle = style
        configuredSpeed = clampedSpeed

        _playbackState.value = _playbackState.value.copy(playbackSpeed = clampedSpeed)

        if (speedChanged) {
            mediaPlayer?.let { mp -> applyPlayerSpeed(mp, clampedSpeed) }
        }

        if (voiceOrStyleChanged && _playbackState.value.isActive) {
            prefetchJob?.cancel()
            val resumeWord = _playbackState.value.activeWordIndex
            if (restartIfPlaying && _playbackState.value.isPlaying) {
                playFromWord(resumeWord)
            } else if (!restartIfPlaying || !_playbackState.value.isPlaying) {
                releaseMediaPlayer()
            }
        }
    }

    fun loadAndPlay(
        bookId: Long,
        words: List<SyncedWordEntity>,
        startWordIndex: Int,
        speed: Float
    ) {
        prepareWords(bookId, words, startWordIndex, speed)
        if (words.isEmpty()) return
        play()
    }

    fun loadPaused(
        bookId: Long,
        words: List<SyncedWordEntity>,
        startWordIndex: Int,
        speed: Float
    ) {
        stopInternal(keepActive = true)
        prepareWords(bookId, words, startWordIndex, speed)
    }

    private fun prepareWords(
        bookId: Long,
        words: List<SyncedWordEntity>,
        startWordIndex: Int,
        speed: Float
    ) {
        this.bookId = bookId
        this.words = words
        this.chunks = planChunks(words)
        this.configuredSpeed = speed.coerceIn(0.5f, 2.0f)

        var cursor = 0L
        val wordSpans = ArrayList<LongRange>(words.size)
        words.forEach { w ->
            val est = estimateBookWordMs(w.text)
            wordSpans.add(cursor..(cursor + est))
            cursor += est
        }
        this.bookWordEstimatedSpans = wordSpans
        this.totalEstimatedDurationMs = cursor
        this.chunkEstimatedStartMs = chunks.map { chunk ->
            wordSpans.getOrNull(chunk.startWordIndex)?.first ?: 0L
        }

        val maxIdx = (words.size - 1).coerceAtLeast(0)
        val safeWord = startWordIndex.coerceIn(0, maxIdx)
        val posMs = wordSpans.getOrNull(safeWord)?.first ?: 0L
        this.activeChunkIndex = findChunkForWord(safeWord)

        _playbackState.value = GeminiTtsPlaybackState(
            isActive = words.isNotEmpty(),
            isPlaying = false,
            isBuffering = false,
            currentPositionMs = posMs,
            durationMs = totalEstimatedDurationMs,
            activeWordIndex = safeWord,
            playbackSpeed = configuredSpeed,
            errorMessage = null
        )
    }

    fun togglePlayPause() {
        if (!_playbackState.value.isActive || words.isEmpty()) return
        if (_playbackState.value.isPlaying || _playbackState.value.isBuffering) {
            pause()
        } else {
            play()
        }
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
            current.activeWordIndex
        }
        playFromWord(targetWord)
    }

    fun pause() {
        generation.incrementAndGet()
        playJob?.cancel()
        tickJob?.cancel()
        runCatching {
            mediaPlayer?.let { if (it.isPlaying) it.pause() }
        }
        _playbackState.value = _playbackState.value.copy(
            isPlaying = false,
            isBuffering = false
        )
    }

    fun seekToWord(wordIndex: Int) {
        if (!_playbackState.value.isActive || words.isEmpty()) return
        val safeIdx = wordIndex.coerceIn(0, words.lastIndex)
        val wasPlaying = _playbackState.value.isPlaying || _playbackState.value.isBuffering
        val targetChunkIdx = findChunkForWord(safeIdx)
        val estPos = bookWordEstimatedSpans.getOrNull(safeIdx)?.first ?: 0L

        if (wasPlaying) {
            playFromWord(safeIdx)
        } else {
            activeChunkIndex = targetChunkIdx
            releaseMediaPlayer()
            _playbackState.value = _playbackState.value.copy(
                activeWordIndex = safeIdx,
                currentPositionMs = estPos,
                isPlaying = false,
                isBuffering = false,
                errorMessage = null
            )
        }
    }

    fun seekToPositionMs(positionMs: Long) {
        if (!_playbackState.value.isActive || words.isEmpty()) return
        val clamped = positionMs.coerceIn(0L, totalEstimatedDurationMs.coerceAtLeast(1L))
        val targetWord = findEstimatedWordForPosition(clamped)
        seekToWord(targetWord)
    }

    fun skipBySeconds(deltaSeconds: Int) {
        if (!_playbackState.value.isActive || words.isEmpty()) return
        val targetMs = (_playbackState.value.currentPositionMs + deltaSeconds * 1000L)
            .coerceIn(0L, totalEstimatedDurationMs.coerceAtLeast(1L))
        seekToPositionMs(targetMs)
    }

    fun clearError() {
        _playbackState.value = _playbackState.value.copy(errorMessage = null)
    }

    fun releasePlayback() {
        stopInternal(keepActive = false)
        words = emptyList()
        chunks = emptyList()
        bookWordEstimatedSpans = emptyList()
        chunkEstimatedStartMs = emptyList()
        totalEstimatedDurationMs = 0L
        _playbackState.value = GeminiTtsPlaybackState()
    }

    fun previewVoice(
        sampleText: String,
        voiceName: String,
        style: GeminiTtsStyleOption,
        apiKey: String
    ) {
        stopPreview()
        val cleanedKey = apiKey.trim()
        val cleanedVoice = voiceName.trim().ifEmpty { "Kore" }
        val text = sampleText.trim()
        if (cleanedKey.isEmpty() || text.isEmpty()) {
            _playbackState.value = _playbackState.value.copy(
                errorMessage = UiText.Res(R.string.ai_api_key_missing_error)
            )
            return
        }

        _isSpeakingPreview.value = true
        _previewingVoiceName.value = cleanedVoice
        previewJob = scope.launch {
            try {
                val previewFile = withContext(Dispatchers.IO) {
                    val file = File(
                        cacheRoot,
                        "preview_${cleanedVoice}_${style.storageKey}_${text.hashCode().toUInt().toString(16)}.wav"
                    )
                    if (file.exists() && file.length() > 44L) {
                        file
                    } else {
                        val result = geminiClient.synthesizeSpeechWithGeminiTts(
                            text = text,
                            voiceName = cleanedVoice,
                            style = style,
                            apiKey = cleanedKey
                        )
                        val bytes = result.getOrThrow()
                        writeFileAtomically(file, bytes)
                        file
                    }
                }
                if (!isActive) return@launch
                startPreviewPlayer(previewFile)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gemini voice preview failed", e)
                _playbackState.value = _playbackState.value.copy(
                    errorMessage = e.toUiText(R.string.gemini_error_tts_failed)
                )
                stopPreview()
            }
        }
    }

    fun stopPreview() {
        previewJob?.cancel()
        previewJob = null
        runCatching {
            previewPlayer?.stop()
            previewPlayer?.release()
        }
        previewPlayer = null
        _isSpeakingPreview.value = false
        _previewingVoiceName.value = null
    }

    private fun startPreviewPlayer(file: File) {
        val player = MediaPlayer()
        previewPlayer = player
        try {
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            player.setDataSource(file.absolutePath)
            player.prepare()
            player.setOnCompletionListener {
                stopPreview()
            }
            player.setOnErrorListener { _, _, _ ->
                stopPreview()
                true
            }
            player.start()
        } catch (_: Exception) {
            runCatching { player.release() }
            if (previewPlayer === player) previewPlayer = null
            stopPreview()
        }
    }

    private fun playFromWord(wordIndex: Int) {
        if (chunks.isEmpty() || words.isEmpty()) return
        val apiKey = configuredApiKey.trim()
        if (apiKey.isEmpty()) {
            _playbackState.value = _playbackState.value.copy(
                isPlaying = false,
                isBuffering = false,
                errorMessage = UiText.Res(R.string.ai_api_key_missing_error)
            )
            return
        }

        val safeWord = wordIndex.coerceIn(0, words.lastIndex)
        val chunkIdx = findChunkForWord(safeWord)
        val chunk = chunks.getOrNull(chunkIdx) ?: return

        val gen = generation.incrementAndGet()
        playJob?.cancel()
        tickJob?.cancel()
        releaseMediaPlayer()

        activeChunkIndex = chunkIdx
        val estPos = bookWordEstimatedSpans.getOrNull(safeWord)?.first ?: 0L
        _playbackState.value = _playbackState.value.copy(
            isActive = true,
            isPlaying = false,
            isBuffering = true,
            activeWordIndex = safeWord,
            currentPositionMs = estPos,
            errorMessage = null
        )

        playJob = scope.launch {
            try {
                val (wavFile, wavBytes) = getOrSynthesizeChunk(chunk, apiKey)
                if (!isActive || generation.get() != gen) return@launch

                val (wordSpans, wavDurationMs) = withContext(Dispatchers.Default) {
                    computeChunkWordTimingsFromWavBytes(chunk.words, wavBytes)
                }
                if (!isActive || generation.get() != gen) return@launch

                activeChunkWordSpans = wordSpans
                activeChunkDurationMs = wavDurationMs.coerceAtLeast(1L)

                val localWordOffset = (safeWord - chunk.startWordIndex).coerceIn(0, (chunk.words.size - 1).coerceAtLeast(0))
                val initialPlayerMs = wordSpans.getOrNull(localWordOffset)?.first ?: 0L

                prepareAndStartChunkPlayer(
                    wavFile = wavFile,
                    chunk = chunk,
                    chunkIdx = chunkIdx,
                    startPlayerMs = initialPlayerMs,
                    gen = gen
                )
                schedulePrefetch(chunkIdx + 1, apiKey, gen)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (generation.get() == gen) {
                    Log.e(TAG, "Gemini TTS playback failed on chunk $chunkIdx", e)
                    _playbackState.value = _playbackState.value.copy(
                        isPlaying = false,
                        isBuffering = false,
                        errorMessage = e.toUiText(R.string.gemini_error_tts_failed)
                    )
                }
            }
        }
    }

    private fun prepareAndStartChunkPlayer(
        wavFile: File,
        chunk: GeminiTtsChunk,
        chunkIdx: Int,
        startPlayerMs: Long,
        gen: Int
    ) {
        if (generation.get() != gen) return
        releaseMediaPlayer()
        val mp = MediaPlayer()
        mediaPlayer = mp
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            mp.setDataSource(wavFile.absolutePath)
            mp.prepare()
            val realDur = mp.duration.toLong().coerceAtLeast(activeChunkDurationMs).coerceAtLeast(1L)
            activeChunkDurationMs = realDur
            val targetMs = startPlayerMs.coerceIn(0L, (realDur - 40L).coerceAtLeast(0L))
            if (targetMs > 0L) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    mp.seekTo(targetMs, MediaPlayer.SEEK_CLOSEST)
                } else {
                    mp.seekTo(targetMs.toInt())
                }
            }
            applyPlayerSpeed(mp, configuredSpeed)
            mp.setOnCompletionListener {
                if (generation.get() != gen) return@setOnCompletionListener
                tickJob?.cancel()
                val nextIdx = chunkIdx + 1
                if (nextIdx <= chunks.lastIndex) {
                    val nextStartWord = chunks[nextIdx].startWordIndex
                    playFromWord(nextStartWord)
                } else {
                    releaseMediaPlayer()
                    val lastWord = (words.size - 1).coerceAtLeast(0)
                    _playbackState.value = _playbackState.value.copy(
                        isPlaying = false,
                        isBuffering = false,
                        activeWordIndex = lastWord,
                        currentPositionMs = totalEstimatedDurationMs
                    )
                    onBookFinished()
                }
            }
            mp.setOnErrorListener { _, _, _ ->
                if (generation.get() == gen) {
                    _playbackState.value = _playbackState.value.copy(
                        isPlaying = false,
                        isBuffering = false,
                        errorMessage = UiText.Res(R.string.gemini_error_tts_failed)
                    )
                }
                true
            }
            mp.start()
            _playbackState.value = _playbackState.value.copy(
                isPlaying = true,
                isBuffering = false,
                errorMessage = null
            )
            startChunkTickLoop(chunk, chunkIdx, gen)
        } catch (e: Exception) {
            releaseMediaPlayer()
            throw e
        }
    }

    private fun startChunkTickLoop(chunk: GeminiTtsChunk, chunkIdx: Int, gen: Int) {
        tickJob?.cancel()
        tickJob = scope.launch {
            val chunkEstStart = chunkEstimatedStartMs.getOrNull(chunkIdx) ?: 0L
            val nextChunkEstStart = chunkEstimatedStartMs.getOrNull(chunkIdx + 1) ?: totalEstimatedDurationMs
            val chunkEstSpan = (nextChunkEstStart - chunkEstStart).coerceAtLeast(1L)

            while (isActive && generation.get() == gen) {
                val mp = mediaPlayer ?: break
                val playing = runCatching { mp.isPlaying }.getOrDefault(false)
                if (!playing) break

                val playerPosMs = runCatching { mp.currentPosition.toLong() }.getOrDefault(0L)
                val localIdx = findLocalWordForPlayerPos(playerPosMs)
                val globalWordIdx = chunk.words.getOrNull(localIdx)?.wordIndex ?: chunk.startWordIndex
                val fraction = (playerPosMs.toDouble() / activeChunkDurationMs.coerceAtLeast(1L).toDouble())
                    .coerceIn(0.0, 1.0)
                val mappedBookPos = (chunkEstStart + (fraction * chunkEstSpan)).roundToLong()

                val prev = _playbackState.value
                if (globalWordIdx != prev.activeWordIndex ||
                    kotlin.math.abs(mappedBookPos - prev.currentPositionMs) >= 35L
                ) {
                    _playbackState.value = prev.copy(
                        activeWordIndex = globalWordIdx,
                        currentPositionMs = mappedBookPos.coerceIn(0L, totalEstimatedDurationMs.coerceAtLeast(1L))
                    )
                }
                delay(20L)
            }
        }
    }

    private fun schedulePrefetch(startChunkIdx: Int, apiKey: String, gen: Int) {
        prefetchJob?.cancel()
        prefetchJob = scope.launch(Dispatchers.IO) {
            for (offset in 0..1) {
                if (!isActive || generation.get() != gen) break
                val targetChunk = chunks.getOrNull(startChunkIdx + offset) ?: break
                runCatching {
                    getOrSynthesizeChunk(targetChunk, apiKey)
                }
            }
        }
    }

    private suspend fun getOrSynthesizeChunk(
        chunk: GeminiTtsChunk,
        apiKey: String
    ): Pair<File, ByteArray> = withContext(Dispatchers.IO) {
        val voice = configuredVoiceName
        val style = configuredStyle
        val file = chunkCacheFile(chunk, voice, style)
        if (file.exists() && file.length() > 44L) {
            return@withContext file to file.readBytes()
        }
        synthMutex.withLock {
            if (file.exists() && file.length() > 44L) {
                return@withLock file to file.readBytes()
            }
            val result = geminiClient.synthesizeSpeechWithGeminiTts(
                text = chunk.text,
                voiceName = voice,
                style = style,
                apiKey = apiKey
            )
            val wavBytes = result.getOrThrow()
            writeFileAtomically(file, wavBytes)
            trimCacheIfNeeded()
            file to wavBytes
        }
    }

    private fun chunkCacheFile(
        chunk: GeminiTtsChunk,
        voiceName: String,
        style: GeminiTtsStyleOption
    ): File {
        val hash = chunk.text.hashCode().toUInt().toString(16)
        return File(cacheRoot, "b${bookId}_${voiceName}_${style.storageKey}_c${chunk.index}_$hash.wav")
    }

    private fun writeFileAtomically(target: File, bytes: ByteArray) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(target)) {
            target.writeBytes(bytes)
            runCatching { tmp.delete() }
        }
    }

    private fun trimCacheIfNeeded() {
        runCatching {
            val files = cacheRoot.listFiles { f -> f.isFile && f.name.endsWith(".wav") } ?: return
            if (files.size <= MAX_CACHE_FILES) return
            files.sortedBy { it.lastModified() }
                .take(files.size - MAX_CACHE_FILES)
                .forEach { it.delete() }
        }
    }

    private fun applyPlayerSpeed(mp: MediaPlayer, speed: Float) {
        runCatching {
            val wasPlaying = mp.isPlaying
            val params = PlaybackParams().setSpeed(speed.coerceIn(0.5f, 2.0f)).setPitch(1.0f)
            mp.playbackParams = params
            if (!wasPlaying && mp.isPlaying) {
                mp.pause()
            }
        }
    }

    private fun stopInternal(keepActive: Boolean) {
        generation.incrementAndGet()
        playJob?.cancel()
        tickJob?.cancel()
        prefetchJob?.cancel()
        releaseMediaPlayer()
        _playbackState.value = _playbackState.value.copy(
            isActive = if (keepActive) words.isNotEmpty() else false,
            isPlaying = false,
            isBuffering = false
        )
    }

    private fun releaseMediaPlayer() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    private fun findChunkForWord(wordIndex: Int): Int {
        if (chunks.isEmpty()) return 0
        val idx = chunks.indexOfFirst { wordIndex in it.startWordIndex..it.endWordIndex }
        return if (idx >= 0) idx else chunks.indexOfLast { it.startWordIndex <= wordIndex }.coerceAtLeast(0)
    }

    private fun findLocalWordForPlayerPos(posMs: Long): Int {
        if (activeChunkWordSpans.isEmpty()) return 0
        var low = 0
        var high = activeChunkWordSpans.lastIndex
        var best = 0
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (posMs < activeChunkWordSpans[mid].first) {
                high = mid - 1
            } else {
                best = mid
                low = mid + 1
            }
        }
        return best
    }

    private fun findEstimatedWordForPosition(positionMs: Long): Int {
        if (bookWordEstimatedSpans.isEmpty()) return 0
        var low = 0
        var high = bookWordEstimatedSpans.lastIndex
        var best = 0
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (positionMs < bookWordEstimatedSpans[mid].first) {
                high = mid - 1
            } else {
                best = mid
                low = mid + 1
            }
        }
        return best
    }

    private fun estimateBookWordMs(text: String): Long {
        val charBonus = text.length.coerceIn(1, 14) * 28L
        val pauseBonus = when {
            endsWithSentenceEnd(text) -> 240L
            text.endsWith(",") || text.endsWith(";") || text.endsWith(":") || text.endsWith("،") -> 130L
            else -> 0L
        }
        return (210L + charBonus + pauseBonus).coerceIn(90L, 1800L)
    }
}
