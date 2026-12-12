package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import com.example.R
import com.example.data.local.BookEntity
import com.example.data.local.ReadingSessionEntity
import com.example.data.local.SyncedWordEntity
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.CadenceRepository
import com.example.ui.theme.containsPersianOrArabic
import com.example.util.UiText
import com.example.viewmodel.SleepTimerOption
import com.example.viewmodel.SleepTimerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

data class GlobalPlaybackState(
    val activeBook: BookEntity? = null,
    val activeWordText: String = "",
    val playback: PlaybackSnapshot = PlaybackSnapshot(),
    val sleepTimer: SleepTimerState = SleepTimerState(),
    val sleepFinishedNotice: UiText? = null
) {
    val hasActiveAudioSession: Boolean
        get() = activeBook != null && (playback.hasAudio || playback.isSpeechMode)
}

class GlobalPlaybackController(
    context: Context,
    private val repository: CadenceRepository,
    private val preferences: UserPreferencesRepository
) {
    private val controllerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _activeBook = MutableStateFlow<BookEntity?>(null)
    private val _words = MutableStateFlow<List<SyncedWordEntity>>(emptyList())
    private val _isSpeechMode = MutableStateFlow(false)
    private val _sleepTimer = MutableStateFlow(SleepTimerState())
    private val _sleepNotice = MutableStateFlow<UiText?>(null)
    private val _persianTtsUnavailablePrompt = MutableStateFlow(false)
    private val _isPreviewingClip = MutableStateFlow(false)
    private var clipPreviewPlayer: MediaPlayer? = null
    private var clipPreviewJob: Job? = null

    private var latestPrefs = UserPreferences()
    private var sleepJob: Job? = null
    private var lastSavedWordIndex = -1

    private val sessionMutex = Mutex()
    private val deletedBookIds = ConcurrentHashMap.newKeySet<Long>()
    private var audioSessionId: Long = 0L
    private var audioSessionBook: BookEntity? = null
    private var audioSessionStartedAt: Long = 0L
    private var audioSessionDurationMs: Long = 0L
    private var audioSessionLastSavedDurationMs: Long = 0L
    private var audioSessionWordsProcessed: Int = 0
    private var audioSessionStartWord: Int = 0
    private var audioSessionLastWord: Int = 0
    private var audioLastTickWallMs: Long = 0L

    private val engine = AudioSyncEngine(
        scope = controllerScope,
        onBookFinished = {
            if (_sleepTimer.value.option == SleepTimerOption.END_OF_BOOK) {
                cancelSleepTimer()
                _sleepNotice.value = UiText.Res(R.string.sleep_timer_finished_notice)
            }
            finalizePlayingElapsedAndFlush(resetAfter = true)
            persistCurrentProgress()
        }
    )

    private val ttsEngine = TtsSpeechEngine(
        appContext = context.applicationContext,
        scope = controllerScope,
        onBookFinished = {
            if (_sleepTimer.value.option == SleepTimerOption.END_OF_BOOK) {
                cancelSleepTimer()
                _sleepNotice.value = UiText.Res(R.string.sleep_timer_finished_notice)
            }
            finalizePlayingElapsedAndFlush(resetAfter = true)
            persistCurrentProgress()
        }
    )

    private val geminiTtsEngine = GeminiTtsEngine(
        appContext = context.applicationContext,
        scope = controllerScope,
        onBookFinished = {
            if (_sleepTimer.value.option == SleepTimerOption.END_OF_BOOK) {
                cancelSleepTimer()
                _sleepNotice.value = UiText.Res(R.string.sleep_timer_finished_notice)
            }
            finalizePlayingElapsedAndFlush(resetAfter = true)
            persistCurrentProgress()
        }
    )

    private val _useGeminiTts = MutableStateFlow(false)

    val ttsCatalogState: StateFlow<TtsCatalogState> = ttsEngine.catalogState
    val isSpeakingPreview: StateFlow<Boolean> = combine(
        ttsEngine.isSpeakingPreview,
        geminiTtsEngine.isSpeakingPreview
    ) { systemSpeaking, geminiSpeaking ->
        systemSpeaking || geminiSpeaking
    }.stateIn(
        scope = controllerScope,
        started = SharingStarted.Eagerly,
        initialValue = false
    )
    val geminiPreviewingVoiceName: StateFlow<String?> = geminiTtsEngine.previewingVoiceName
    val persianTtsUnavailablePrompt: StateFlow<Boolean> = _persianTtsUnavailablePrompt.asStateFlow()
    val isPreviewingClip: StateFlow<Boolean> = _isPreviewingClip.asStateFlow()

    fun consumePersianTtsUnavailablePrompt() {
        _persianTtsUnavailablePrompt.value = false
    }

    private val combinedPlaybackFlow = combine(
        engine.state,
        ttsEngine.playbackState,
        geminiTtsEngine.playbackState,
        _isSpeechMode,
        _useGeminiTts
    ) { audioSnap, ttsSnap, geminiSnap, speechMode, useGeminiTts ->
        if (speechMode) {
            if (useGeminiTts) {
                PlaybackSnapshot(
                    isPlaying = geminiSnap.isPlaying,
                    isBuffering = geminiSnap.isBuffering,
                    currentPositionMs = geminiSnap.currentPositionMs,
                    durationMs = geminiSnap.durationMs,
                    activeWordIndex = geminiSnap.activeWordIndex,
                    playbackSpeed = geminiSnap.playbackSpeed,
                    hasAudio = false,
                    isSpeechMode = true,
                    errorMessage = geminiSnap.errorMessage
                )
            } else {
                PlaybackSnapshot(
                    isPlaying = ttsSnap.isPlaying,
                    isBuffering = false,
                    currentPositionMs = ttsSnap.currentPositionMs,
                    durationMs = ttsSnap.durationMs,
                    activeWordIndex = ttsSnap.activeWordIndex,
                    playbackSpeed = ttsSnap.playbackSpeed,
                    hasAudio = false,
                    isSpeechMode = true,
                    errorMessage = ttsSnap.errorMessage
                )
            }
        } else {
            audioSnap
        }
    }

    val state: StateFlow<GlobalPlaybackState> = combine(
        _activeBook,
        _words,
        combinedPlaybackFlow,
        _sleepTimer,
        _sleepNotice
    ) { book, wordList, playback, sleep, notice ->
        val activeWord = wordList.getOrNull(playback.activeWordIndex)?.text.orEmpty()
        GlobalPlaybackState(
            activeBook = book,
            activeWordText = activeWord,
            playback = playback,
            sleepTimer = sleep,
            sleepFinishedNotice = notice
        )
    }.stateIn(
        scope = controllerScope,
        started = SharingStarted.Eagerly,
        initialValue = GlobalPlaybackState()
    )

    init {
        controllerScope.launch {
            preferences.preferencesFlow.collect { prefs ->
                val engineModeChanged = latestPrefs.useGeminiTts != prefs.useGeminiTts
                latestPrefs = prefs
                _useGeminiTts.value = prefs.useGeminiTts
                applyTtsConfigFromPrefs(
                    prefs = prefs,
                    restartIfPlaying = _isSpeechMode.value,
                    engineModeChanged = engineModeChanged
                )
            }
        }

        controllerScope.launch {
            combinedPlaybackFlow.collect { snap ->
                val book = _activeBook.value ?: return@collect
                if (snap.hasActiveVoiceOrAudio && snap.activeWordIndex != lastSavedWordIndex) {
                    lastSavedWordIndex = snap.activeWordIndex
                    saveProgressForSnapshot(book, snap)
                }
                if (snap.hasActiveVoiceOrAudio) {
                    trackAudioSessionTick(book, snap)
                }
            }
        }

        controllerScope.launch {
            ttsEngine.playbackState.collect { ttsSnap ->
                if (!latestPrefs.useGeminiTts && ttsSnap.isPersianUnavailableError) {
                    ttsEngine.clearError()
                    if (_isSpeechMode.value) {
                        _isSpeechMode.value = false
                        if (_activeBook.value?.hasAudio != true) {
                            ttsEngine.releasePlayback()
                        }
                    }
                    _persianTtsUnavailablePrompt.value = true
                }
            }
        }
    }

    private fun applyTtsConfigFromPrefs(
        prefs: UserPreferences,
        restartIfPlaying: Boolean,
        engineModeChanged: Boolean = false
    ) {
        val custom = prefs.activeCustomVoice
        val enginePkg = custom?.enginePackage?.ifBlank { prefs.ttsEnginePackage } ?: prefs.ttsEnginePackage
        val voiceName = custom?.baseVoiceName ?: prefs.ttsVoiceName
        val pitch = custom?.pitch ?: prefs.ttsPitch
        val speedMult = custom?.speedMultiplier ?: 1.0f
        val effectiveRate = (prefs.playbackSpeed * speedMult).coerceIn(0.4f, 2.8f)

        ttsEngine.updateVoiceConfig(
            enginePackage = enginePkg,
            voiceName = voiceName,
            pitch = pitch,
            effectiveRate = effectiveRate,
            uiSpeed = prefs.playbackSpeed,
            restartIfPlaying = restartIfPlaying && !prefs.useGeminiTts
        )

        geminiTtsEngine.updateConfig(
            apiKey = prefs.geminiApiKey,
            voiceName = prefs.geminiTtsVoiceName,
            style = prefs.geminiTtsStyle,
            playbackSpeed = prefs.playbackSpeed,
            restartIfPlaying = restartIfPlaying && prefs.useGeminiTts
        )

        if (engineModeChanged && _isSpeechMode.value) {
            val activeBook = _activeBook.value
            val currentWords = _words.value
            if (activeBook != null && currentWords.isNotEmpty()) {
                val resumeWord = if (prefs.useGeminiTts) {
                    ttsEngine.playbackState.value.activeWordIndex
                } else {
                    geminiTtsEngine.playbackState.value.activeWordIndex
                }
                val wasPlaying = if (prefs.useGeminiTts) {
                    ttsEngine.playbackState.value.isPlaying
                } else {
                    geminiTtsEngine.playbackState.value.isPlaying || geminiTtsEngine.playbackState.value.isBuffering
                }
                if (prefs.useGeminiTts) {
                    ttsEngine.releasePlayback()
                    if (wasPlaying) {
                        geminiTtsEngine.loadAndPlay(activeBook.id, currentWords, resumeWord, prefs.playbackSpeed)
                    } else {
                        geminiTtsEngine.loadPaused(activeBook.id, currentWords, resumeWord, prefs.playbackSpeed)
                    }
                } else {
                    geminiTtsEngine.releasePlayback()
                    if (wasPlaying) {
                        ttsEngine.loadAndPlay(currentWords, resumeWord, prefs.playbackSpeed)
                    } else {
                        ttsEngine.loadPaused(currentWords, resumeWord, prefs.playbackSpeed)
                    }
                }
            }
        }
    }

    fun refreshTtsCatalog() {
        ttsEngine.refreshCatalog()
    }

    fun previewVoice(
        sampleText: String,
        enginePackage: String,
        voiceName: String,
        pitch: Float,
        speedMultiplier: Float
    ) {
        geminiTtsEngine.stopPreview()
        val catalog = ttsCatalogState.value
        val textIsPersian = containsPersianOrArabic(sampleText) ||
            _words.value.take(500).any { containsPersianOrArabic(it.text) }
        val sameEngine = enginePackage.trim() == catalog.activeEnginePackage ||
            (enginePackage.isBlank() && catalog.isUsingDefaultEngine)
        val explicitPersianVoice = voiceName.isNotBlank() &&
            catalog.voices.any {
                it.name == voiceName &&
                    (it.localeTag.startsWith("fa", ignoreCase = true) ||
                        it.localeTag.startsWith("pes", ignoreCase = true))
            }
        if (catalog.isReady && sameEngine && !catalog.isPersianSupported && textIsPersian && !explicitPersianVoice) {
            _persianTtsUnavailablePrompt.value = true
            return
        }
        val effectiveRate = (latestPrefs.playbackSpeed * speedMultiplier).coerceIn(0.4f, 2.8f)
        ttsEngine.previewVoice(
            sampleText = sampleText,
            enginePackage = enginePackage,
            voiceName = voiceName,
            pitch = pitch,
            rate = effectiveRate
        )
    }

    fun previewGeminiVoice(
        sampleText: String,
        voiceName: String,
        style: com.example.data.preferences.GeminiTtsStyleOption = latestPrefs.geminiTtsStyle
    ) {
        ttsEngine.stopPreview()
        geminiTtsEngine.previewVoice(
            sampleText = sampleText,
            voiceName = voiceName,
            style = style,
            apiKey = latestPrefs.geminiApiKey
        )
    }

    fun stopVoicePreview() {
        ttsEngine.stopPreview()
        geminiTtsEngine.stopPreview()
    }

    fun attachOrLoadBook(
        book: BookEntity,
        words: List<SyncedWordEntity>,
        explicitStartWord: Int?,
        playbackSpeed: Float
    ) {
        if (book.id in deletedBookIds) return
        val currentBook = _activeBook.value
        val currentSnap = engine.state.value

        // If this exact book is already running in Speech Synthesis mode (and TTS is still allowed), keep it active seamlessly
        if (currentBook != null && currentBook.id == book.id && _isSpeechMode.value && !book.isTtsDisabled) {
            _activeBook.value = book
            _words.value = words
            if (explicitStartWord != null) {
                if (latestPrefs.useGeminiTts) {
                    geminiTtsEngine.seekToWord(explicitStartWord)
                } else {
                    ttsEngine.seekToWord(explicitStartWord)
                }
                persistCurrentProgress()
            }
            return
        }

        // If the exact same audio book is already loaded and no explicit jump was requested, keep playing seamlessly!
        if (currentBook != null &&
            currentBook.id == book.id &&
            currentBook.audioFilePath == book.audioFilePath &&
            currentSnap.hasAudio &&
            !_isSpeechMode.value &&
            explicitStartWord == null
        ) {
            _activeBook.value = book
            _words.value = words
            return
        }

        // If same audio book and explicit jump requested, seek cleanly without re-preparing MediaPlayer
        if (currentBook != null &&
            currentBook.id == book.id &&
            currentBook.audioFilePath == book.audioFilePath &&
            currentSnap.hasAudio &&
            !_isSpeechMode.value &&
            explicitStartWord != null
        ) {
            _activeBook.value = book
            _words.value = words
            engine.seekToWord(explicitStartWord)
            persistCurrentProgress()
            return
        }

        // Silent text-only book: keep silent reader independent until user starts Speech Synthesis
        if (!book.hasAudio) {
            return
        }

        // Load new audio book into shared engine
        finalizePlayingElapsedAndFlush(resetAfter = true)
        persistCurrentProgress()
        ttsEngine.releasePlayback()
        geminiTtsEngine.releasePlayback()
        _isSpeechMode.value = false
        _activeBook.value = book
        _words.value = words
        lastSavedWordIndex = -1

        val startIdx = explicitStartWord?.coerceIn(0, (words.size - 1).coerceAtLeast(0))
            ?: book.lastWordIndex
        val startPos = if (explicitStartWord != null) {
            words.getOrNull(startIdx)?.startMs ?: 0L
        } else {
            book.lastPositionMs
        }

        engine.load(
            words = words,
            audioFilePath = book.audioFilePath,
            durationMs = book.durationMs,
            initialWordIndex = startIdx,
            initialPositionMs = startPos,
            playbackSpeed = playbackSpeed,
            initialSyncOffsetMs = book.syncOffsetMs
        )
    }

    private fun hasActivePersianVoiceConfigured(): Boolean {
        if (latestPrefs.useGeminiTts) return true
        val catalog = ttsCatalogState.value
        if (!catalog.isReady) return true
        if (catalog.isPersianSupported) return true
        val configuredVoice = latestPrefs.activeCustomVoice?.baseVoiceName ?: latestPrefs.ttsVoiceName
        if (configuredVoice.isBlank()) return false
        return catalog.voices.any {
            it.name == configuredVoice &&
                (it.localeTag.startsWith("fa", ignoreCase = true) ||
                    it.localeTag.startsWith("pes", ignoreCase = true))
        }
    }

    fun startSpeechSynthesis(
        book: BookEntity,
        words: List<SyncedWordEntity>,
        startWordIndex: Int?,
        playbackSpeed: Float
    ) {
        if (book.isTtsDisabled || words.isEmpty()) return
        val isPersianBook = containsPersianOrArabic(book.title) ||
            words.take(500).any { containsPersianOrArabic(it.text) }
        if (!latestPrefs.useGeminiTts && isPersianBook && !hasActivePersianVoiceConfigured()) {
            _persianTtsUnavailablePrompt.value = true
            return
        }

        val activeEngineRunning = if (latestPrefs.useGeminiTts) {
            geminiTtsEngine.playbackState.value.isActive
        } else {
            ttsEngine.playbackState.value.isActive
        }
        val sameBookSpeechAlready = _activeBook.value?.id == book.id &&
            _isSpeechMode.value &&
            activeEngineRunning

        if (sameBookSpeechAlready && startWordIndex == null) {
            togglePlayPause()
            return
        }

        finalizePlayingElapsedAndFlush(resetAfter = true)
        persistCurrentProgress()
        engine.pause()
        engine.release()

        _isSpeechMode.value = true
        _activeBook.value = book
        _words.value = words
        lastSavedWordIndex = -1

        val maxIdx = (words.size - 1).coerceAtLeast(0)
        val startIdx = (startWordIndex ?: book.lastWordIndex).coerceIn(0, maxIdx)
        applyTtsConfigFromPrefs(latestPrefs.copy(playbackSpeed = playbackSpeed), restartIfPlaying = false)
        if (latestPrefs.useGeminiTts) {
            ttsEngine.releasePlayback()
            geminiTtsEngine.loadAndPlay(
                bookId = book.id,
                words = words,
                startWordIndex = startIdx,
                speed = playbackSpeed
            )
        } else {
            geminiTtsEngine.releasePlayback()
            ttsEngine.loadAndPlay(
                words = words,
                startWordIndex = startIdx,
                uiSpeed = playbackSpeed
            )
        }
    }

    fun setUseSpeechSynthesis(
        book: BookEntity,
        words: List<SyncedWordEntity>,
        useSpeech: Boolean,
        playbackSpeed: Float
    ) {
        if (useSpeech) {
            if (book.isTtsDisabled) return
            val isPersianBook = containsPersianOrArabic(book.title) ||
                words.take(500).any { containsPersianOrArabic(it.text) }
            if (!latestPrefs.useGeminiTts && isPersianBook && !hasActivePersianVoiceConfigured()) {
                _persianTtsUnavailablePrompt.value = true
                return
            }
            val alreadyActive = if (latestPrefs.useGeminiTts) {
                geminiTtsEngine.playbackState.value.isActive
            } else {
                ttsEngine.playbackState.value.isActive
            }
            if (_activeBook.value?.id == book.id && _isSpeechMode.value && alreadyActive) {
                return
            }
            val wasPlaying = _activeBook.value?.id == book.id && engine.state.value.isPlaying
            val currentWord = if (_activeBook.value?.id == book.id && engine.state.value.hasAudio) {
                engine.state.value.activeWordIndex
            } else {
                book.lastWordIndex
            }
            finalizePlayingElapsedAndFlush(resetAfter = true)
            persistCurrentProgress()
            engine.pause()
            engine.release()

            _isSpeechMode.value = true
            _activeBook.value = book
            _words.value = words
            lastSavedWordIndex = -1
            applyTtsConfigFromPrefs(latestPrefs.copy(playbackSpeed = playbackSpeed), restartIfPlaying = false)
            if (latestPrefs.useGeminiTts) {
                ttsEngine.releasePlayback()
                if (wasPlaying) {
                    geminiTtsEngine.loadAndPlay(book.id, words, currentWord, playbackSpeed)
                } else {
                    geminiTtsEngine.loadPaused(book.id, words, currentWord, playbackSpeed)
                }
            } else {
                geminiTtsEngine.releasePlayback()
                if (wasPlaying) {
                    ttsEngine.loadAndPlay(words, currentWord, playbackSpeed)
                } else {
                    ttsEngine.loadPaused(words, currentWord, playbackSpeed)
                }
            }
        } else {
            if (!book.hasAudio) return
            val wasPlaying = _activeBook.value?.id == book.id && (
                if (latestPrefs.useGeminiTts) geminiTtsEngine.playbackState.value.isPlaying
                else ttsEngine.playbackState.value.isPlaying
            )
            val currentWord = if (_activeBook.value?.id == book.id && _isSpeechMode.value) {
                if (latestPrefs.useGeminiTts) geminiTtsEngine.playbackState.value.activeWordIndex
                else ttsEngine.stateOrZeroWord()
            } else {
                book.lastWordIndex
            }
            finalizePlayingElapsedAndFlush(resetAfter = true)
            persistCurrentProgress()
            ttsEngine.releasePlayback()
            geminiTtsEngine.releasePlayback()

            _isSpeechMode.value = false
            _activeBook.value = book
            _words.value = words
            lastSavedWordIndex = -1
            val startPos = words.getOrNull(currentWord)?.startMs ?: book.lastPositionMs
            engine.load(
                words = words,
                audioFilePath = book.audioFilePath,
                durationMs = book.durationMs,
                initialWordIndex = currentWord,
                initialPositionMs = startPos,
                playbackSpeed = playbackSpeed,
                initialSyncOffsetMs = book.syncOffsetMs
            )
            if (wasPlaying) {
                engine.play()
            }
        }
    }

    private fun TtsSpeechEngine.stateOrZeroWord(): Int = playbackState.value.activeWordIndex

    fun reloadWithAttachedAudio(
        book: BookEntity,
        words: List<SyncedWordEntity>,
        playbackSpeed: Float
    ) {
        finalizePlayingElapsedAndFlush(resetAfter = true)
        engine.pause()
        ttsEngine.releasePlayback()
        geminiTtsEngine.releasePlayback()
        _isSpeechMode.value = false
        _activeBook.value = book
        _words.value = words
        lastSavedWordIndex = -1
        engine.load(
            words = words,
            audioFilePath = book.audioFilePath,
            durationMs = book.durationMs,
            initialWordIndex = 0,
            initialPositionMs = 0L,
            playbackSpeed = playbackSpeed,
            initialSyncOffsetMs = book.syncOffsetMs
        )
    }

    fun refreshActiveBookWords(bookId: Long, newWords: List<SyncedWordEntity>) {
        val current = _activeBook.value ?: return
        if (current.id != bookId) return
        _words.value = newWords
        _activeBook.value = current.copy(wordCount = newWords.size)
        if (!_isSpeechMode.value) {
            engine.updateWordsPreservingPlayback(newWords)
        }
    }

    fun previewWordClip(audioFilePath: String?, startMs: Long, endMs: Long) {
        stopWordClipPreview()
        if (audioFilePath.isNullOrBlank()) return
        val file = java.io.File(audioFilePath)
        if (!file.exists()) return
        pauseIfPlaying()

        val leadStartMs = (startMs - 160L).coerceAtLeast(0L)
        val clipEndMs = maxOf(endMs + 280L, leadStartMs + 750L)

        var createdPlayer: MediaPlayer? = null
        try {
            createdPlayer = MediaPlayer()
            clipPreviewPlayer = createdPlayer
            createdPlayer.apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(audioFilePath)
                prepare()
                val totalDuration = duration.toLong().coerceAtLeast(1L)
                val boundedStart = leadStartMs.coerceIn(0L, (totalDuration - 50L).coerceAtLeast(0L))
                val boundedEnd = clipEndMs.coerceIn(boundedStart + 200L, totalDuration)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    seekTo(boundedStart, MediaPlayer.SEEK_CLOSEST)
                } else {
                    seekTo(boundedStart.toInt())
                }
                setOnCompletionListener {
                    stopWordClipPreview()
                }
                start()

                _isPreviewingClip.value = true
                clipPreviewJob = controllerScope.launch {
                    while (isActive) {
                        val playing = runCatching { isPlaying }.getOrDefault(false)
                        val pos = runCatching { currentPosition.toLong() }.getOrDefault(boundedEnd)
                        if (!playing || pos >= boundedEnd) {
                            stopWordClipPreview()
                            break
                        }
                        delay(30L)
                    }
                }
            }
        } catch (_: Exception) {
            runCatching { createdPlayer?.release() }
            if (clipPreviewPlayer === createdPlayer) {
                clipPreviewPlayer = null
            }
            stopWordClipPreview()
        }
    }

    fun stopWordClipPreview() {
        clipPreviewJob?.cancel()
        clipPreviewJob = null
        runCatching {
            clipPreviewPlayer?.stop()
            clipPreviewPlayer?.release()
        }
        clipPreviewPlayer = null
        _isPreviewingClip.value = false
    }

    fun onBookDeleted(bookId: Long) {
        deletedBookIds.add(bookId)
        if (audioSessionBook?.id == bookId) {
            clearAudioSessionFields()
        }
        if (_activeBook.value?.id == bookId) {
            stopWordClipPreview()
            cancelSleepTimer()
            engine.pause()
            engine.release()
            ttsEngine.releasePlayback()
            geminiTtsEngine.releasePlayback()
            _isSpeechMode.value = false
            _activeBook.value = null
            _words.value = emptyList()
            lastSavedWordIndex = -1
        }
    }

    fun stopAndClearSession() {
        stopWordClipPreview()
        finalizePlayingElapsedAndFlush(resetAfter = true)
        persistCurrentProgress()
        cancelSleepTimer()
        engine.pause()
        engine.release()
        ttsEngine.releasePlayback()
        geminiTtsEngine.releasePlayback()
        _isSpeechMode.value = false
        _activeBook.value = null
        _words.value = emptyList()
        lastSavedWordIndex = -1
    }

    fun togglePlayPause() {
        val currentSnap = state.value.playback
        if (currentSnap.isPlaying) {
            finalizePlayingElapsedAndFlush(resetAfter = false)
        }
        if (_isSpeechMode.value) {
            if (latestPrefs.useGeminiTts) {
                geminiTtsEngine.togglePlayPause()
                if (!geminiTtsEngine.playbackState.value.isPlaying) {
                    persistCurrentProgress()
                }
            } else {
                ttsEngine.togglePlayPause()
                if (!ttsEngine.playbackState.value.isPlaying) {
                    persistCurrentProgress()
                }
            }
        } else {
            engine.togglePlayPause()
            if (!engine.state.value.isPlaying) {
                persistCurrentProgress()
            }
        }
    }

    fun pauseIfPlaying() {
        if (state.value.playback.isPlaying || state.value.playback.isBuffering) {
            finalizePlayingElapsedAndFlush(resetAfter = false)
            if (_isSpeechMode.value) {
                ttsEngine.pause()
                geminiTtsEngine.pause()
            } else {
                engine.pause()
            }
            persistCurrentProgress()
        }
    }

    fun seekToWord(wordIndex: Int) {
        val currentSnap = state.value.playback
        if (!currentSnap.hasActiveVoiceOrAudio) return
        finalizePlayingElapsedAndFlush(resetAfter = false)
        if (_isSpeechMode.value) {
            if (latestPrefs.useGeminiTts) {
                geminiTtsEngine.seekToWord(wordIndex)
                audioSessionLastWord = geminiTtsEngine.playbackState.value.activeWordIndex
            } else {
                ttsEngine.seekToWord(wordIndex)
                audioSessionLastWord = ttsEngine.playbackState.value.activeWordIndex
            }
        } else {
            engine.seekToWord(wordIndex)
            audioSessionLastWord = engine.state.value.activeWordIndex
        }
        persistCurrentProgress()
    }

    fun seekToPositionMs(positionMs: Long) {
        val currentSnap = state.value.playback
        if (!currentSnap.hasActiveVoiceOrAudio) return
        finalizePlayingElapsedAndFlush(resetAfter = false)
        if (_isSpeechMode.value) {
            if (latestPrefs.useGeminiTts) {
                geminiTtsEngine.seekToPositionMs(positionMs)
                audioSessionLastWord = geminiTtsEngine.playbackState.value.activeWordIndex
            } else {
                ttsEngine.seekToPositionMs(positionMs)
                audioSessionLastWord = ttsEngine.playbackState.value.activeWordIndex
            }
        } else {
            engine.seekToPositionMs(positionMs)
            audioSessionLastWord = engine.state.value.activeWordIndex
        }
        persistCurrentProgress()
    }

    fun skipBySeconds(deltaSeconds: Int) {
        val currentSnap = state.value.playback
        if (!currentSnap.hasActiveVoiceOrAudio) return
        finalizePlayingElapsedAndFlush(resetAfter = false)
        if (_isSpeechMode.value) {
            if (latestPrefs.useGeminiTts) {
                geminiTtsEngine.skipBySeconds(deltaSeconds)
                audioSessionLastWord = geminiTtsEngine.playbackState.value.activeWordIndex
            } else {
                ttsEngine.skipBySeconds(deltaSeconds)
                audioSessionLastWord = ttsEngine.playbackState.value.activeWordIndex
            }
        } else {
            engine.skipBySeconds(deltaSeconds)
            audioSessionLastWord = engine.state.value.activeWordIndex
        }
        persistCurrentProgress()
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        engine.setPlaybackSpeed(clamped)
        applyTtsConfigFromPrefs(
            prefs = latestPrefs.copy(playbackSpeed = clamped),
            restartIfPlaying = _isSpeechMode.value && !latestPrefs.useGeminiTts
        )
    }

    fun setSyncOffsetMs(offsetMs: Long) {
        if (_isSpeechMode.value) return
        val book = _activeBook.value ?: return
        if (!book.hasAudio || book.id in deletedBookIds) return
        val clamped = engine.setSyncOffsetMs(offsetMs)
        _activeBook.value = book.copy(syncOffsetMs = clamped)
        controllerScope.launch {
            if (book.id !in deletedBookIds) {
                repository.updateBookSyncOffset(book.id, clamped)
            }
        }
    }

    fun adjustSyncOffsetMs(deltaMs: Long) {
        val currentOffset = engine.state.value.syncOffsetMs
        setSyncOffsetMs(currentOffset + deltaMs)
    }

    fun setSleepTimer(option: SleepTimerOption) {
        sleepJob?.cancel()
        when (option) {
            SleepTimerOption.OFF -> _sleepTimer.value = SleepTimerState()
            SleepTimerOption.END_OF_BOOK -> {
                _sleepTimer.value = SleepTimerState(option = option, remainingSeconds = 0)
            }
            else -> {
                val totalSeconds = (option.minutes ?: 15) * 60
                _sleepTimer.value = SleepTimerState(option = option, remainingSeconds = totalSeconds)
                sleepJob = controllerScope.launch {
                    var left = totalSeconds
                    while (isActive && left > 0) {
                        delay(1000L)
                        left--
                        _sleepTimer.value = SleepTimerState(option = option, remainingSeconds = left)
                    }
                    if (isActive && left == 0) {
                        engine.pause()
                        ttsEngine.pause()
                        geminiTtsEngine.pause()
                        persistCurrentProgress()
                        _sleepTimer.value = SleepTimerState()
                        _sleepNotice.value = UiText.Res(R.string.sleep_timer_finished_notice)
                    }
                }
            }
        }
    }

    fun consumeSleepNotice() {
        _sleepNotice.value = null
    }

    private fun cancelSleepTimer() {
        sleepJob?.cancel()
        _sleepTimer.value = SleepTimerState()
    }

    fun persistCurrentProgressNow() {
        finalizePlayingElapsedAndFlush(resetAfter = false)
        persistCurrentProgress()
    }

    fun persistTextReadingProgress(bookId: Long, wordIndex: Int) {
        if (bookId in deletedBookIds) return
        controllerScope.launch {
            if (bookId in deletedBookIds) return@launch
            repository.updateTextReadingPosition(bookId, wordIndex)
        }
    }

    fun upsertReadingSessionAsync(
        session: ReadingSessionEntity,
        onIdAssigned: (Long) -> Unit = {}
    ) {
        if (session.bookId in deletedBookIds) return
        controllerScope.launch {
            sessionMutex.withLock {
                if (session.bookId in deletedBookIds) return@withLock
                val savedId = repository.upsertReadingSession(session)
                if (savedId > 0L) {
                    onIdAssigned(savedId)
                }
            }
        }
    }

    private fun trackAudioSessionTick(book: BookEntity, snap: PlaybackSnapshot) {
        val now = System.currentTimeMillis()
        if (snap.isPlaying) {
            if (audioLastTickWallMs == 0L || audioSessionBook?.id != book.id) {
                if (audioSessionBook != null && audioSessionBook?.id != book.id) {
                    flushActiveAudioSession(resetAfter = true)
                }
                if (audioSessionStartedAt == 0L || audioSessionBook?.id != book.id) {
                    audioSessionId = 0L
                    audioSessionBook = book
                    audioSessionStartedAt = now
                    audioSessionDurationMs = 0L
                    audioSessionLastSavedDurationMs = 0L
                    audioSessionWordsProcessed = 0
                    audioSessionStartWord = snap.activeWordIndex
                }
                audioLastTickWallMs = now
                audioSessionLastWord = snap.activeWordIndex
            } else {
                val wallDelta = (now - audioLastTickWallMs).coerceIn(0L, 4_000L)
                audioSessionDurationMs += wallDelta
                audioLastTickWallMs = now

                val wordDelta = snap.activeWordIndex - audioSessionLastWord
                if (wordDelta in 1..25) {
                    audioSessionWordsProcessed += wordDelta
                }
                audioSessionLastWord = snap.activeWordIndex

                if (audioSessionDurationMs - audioSessionLastSavedDurationMs >= 4_000L) {
                    flushActiveAudioSession(resetAfter = false)
                }
            }
        } else if (audioLastTickWallMs > 0L) {
            audioSessionDurationMs += (now - audioLastTickWallMs).coerceIn(0L, 4_000L)
            audioLastTickWallMs = 0L
            flushActiveAudioSession(resetAfter = false)
        }
    }

    private fun finalizePlayingElapsedAndFlush(resetAfter: Boolean) {
        val now = System.currentTimeMillis()
        if (audioLastTickWallMs > 0L) {
            audioSessionDurationMs += (now - audioLastTickWallMs).coerceIn(0L, 4_000L)
            audioLastTickWallMs = if (state.value.playback.isPlaying && !resetAfter) now else 0L
        }
        flushActiveAudioSession(resetAfter = resetAfter)
    }

    private fun clearAudioSessionFields() {
        audioSessionId = 0L
        audioSessionBook = null
        audioSessionStartedAt = 0L
        audioSessionDurationMs = 0L
        audioSessionLastSavedDurationMs = 0L
        audioSessionWordsProcessed = 0
        audioSessionStartWord = 0
        audioSessionLastWord = 0
        audioLastTickWallMs = 0L
    }

    private fun flushActiveAudioSession(resetAfter: Boolean) {
        val book = audioSessionBook
        val duration = audioSessionDurationMs
        val words = audioSessionWordsProcessed
        val startedAt = audioSessionStartedAt
        val startWord = audioSessionStartWord
        val endWord = audioSessionLastWord
        val existingId = audioSessionId

        if (resetAfter) {
            clearAudioSessionFields()
        }

        if (book == null || startedAt <= 0L || book.id in deletedBookIds) return
        if (duration < 2_000L && !(words > 0 && duration >= 1_000L)) return

        audioSessionLastSavedDurationMs = if (resetAfter) 0L else duration
        val session = ReadingSessionEntity(
            id = existingId,
            bookId = book.id,
            bookTitle = book.title,
            bookAccentHex = book.accentColorHex,
            isAudioSession = true,
            startedAt = startedAt,
            endedAt = System.currentTimeMillis(),
            durationMs = duration,
            wordsProcessed = words,
            startWordIndex = startWord,
            endWordIndex = endWord
        )
        controllerScope.launch {
            sessionMutex.withLock {
                if (book.id in deletedBookIds) return@withLock
                val savedId = repository.upsertReadingSession(session)
                if (!resetAfter && savedId > 0L && audioSessionBook?.id == book.id && audioSessionId == 0L) {
                    audioSessionId = savedId
                }
            }
        }
    }

    private fun saveProgressForSnapshot(book: BookEntity, snap: PlaybackSnapshot) {
        if (book.id in deletedBookIds) return
        controllerScope.launch {
            if (book.id in deletedBookIds) return@launch
            if (snap.isSpeechMode) {
                if (book.hasAudio) {
                    val syncedPos = _words.value.getOrNull(snap.activeWordIndex)?.startMs ?: book.lastPositionMs
                    repository.updateReadingProgress(book.id, syncedPos, snap.activeWordIndex)
                } else {
                    repository.updateTextReadingPosition(book.id, snap.activeWordIndex)
                }
            } else if (snap.hasAudio) {
                repository.updateReadingProgress(book.id, snap.currentPositionMs, snap.activeWordIndex)
            }
        }
    }

    private fun persistCurrentProgress() {
        val book = _activeBook.value ?: return
        if (book.id in deletedBookIds) return
        val snap = state.value.playback
        if (!snap.hasActiveVoiceOrAudio) return
        lastSavedWordIndex = snap.activeWordIndex
        saveProgressForSnapshot(book, snap)
    }
}
