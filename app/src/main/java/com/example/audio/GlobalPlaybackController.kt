package com.example.audio

import com.example.data.local.BookEntity
import com.example.data.local.ReadingSessionEntity
import com.example.data.local.SyncedWordEntity
import com.example.data.repository.CadenceRepository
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class GlobalPlaybackState(
    val activeBook: BookEntity? = null,
    val activeWordText: String = "",
    val playback: PlaybackSnapshot = PlaybackSnapshot(),
    val sleepTimer: SleepTimerState = SleepTimerState(),
    val sleepFinishedNotice: String? = null
) {
    val hasActiveAudioSession: Boolean
        get() = activeBook != null && playback.hasAudio
}

class GlobalPlaybackController(
    private val repository: CadenceRepository
) {
    private val controllerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _activeBook = MutableStateFlow<BookEntity?>(null)
    private val _words = MutableStateFlow<List<SyncedWordEntity>>(emptyList())
    private val _sleepTimer = MutableStateFlow(SleepTimerState())
    private val _sleepNotice = MutableStateFlow<String?>(null)

    private var sleepJob: Job? = null
    private var lastSavedWordIndex = -1

    private val sessionMutex = Mutex()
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
                _sleepNotice.value = "Sleep timer finished — playback paused"
            }
            finalizePlayingElapsedAndFlush(resetAfter = true)
            persistCurrentProgress()
        }
    )

    val state: StateFlow<GlobalPlaybackState> = combine(
        _activeBook,
        _words,
        engine.state,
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
            engine.state.collect { snap ->
                val book = _activeBook.value ?: return@collect
                if (snap.hasAudio && snap.activeWordIndex != lastSavedWordIndex) {
                    lastSavedWordIndex = snap.activeWordIndex
                    repository.updateReadingProgress(book.id, snap.currentPositionMs, snap.activeWordIndex)
                }
                if (snap.hasAudio) {
                    trackAudioSessionTick(book, snap)
                }
            }
        }
    }

    fun attachOrLoadBook(
        book: BookEntity,
        words: List<SyncedWordEntity>,
        explicitStartWord: Int?,
        playbackSpeed: Float
    ) {
        val currentBook = _activeBook.value
        val currentSnap = engine.state.value

        // If the exact same audio book is already loaded and no explicit jump was requested, keep playing seamlessly!
        if (currentBook != null &&
            currentBook.id == book.id &&
            currentBook.audioFilePath == book.audioFilePath &&
            currentSnap.hasAudio &&
            explicitStartWord == null
        ) {
            _activeBook.value = book
            _words.value = words
            return
        }

        // If same book and explicit jump requested, seek cleanly without re-preparing MediaPlayer
        if (currentBook != null &&
            currentBook.id == book.id &&
            currentBook.audioFilePath == book.audioFilePath &&
            currentSnap.hasAudio &&
            explicitStartWord != null
        ) {
            _activeBook.value = book
            _words.value = words
            engine.seekToWord(explicitStartWord)
            persistCurrentProgress()
            return
        }

        // Silent text-only book: do NOT kill an unrelated active audio session unless desired,
        // wait — if opening a silent book we only pause if user hits play, or we keep silent reader independent.
        if (!book.hasAudio) {
            return
        }

        // Load new audio book into shared engine
        finalizePlayingElapsedAndFlush(resetAfter = true)
        persistCurrentProgress()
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
            playbackSpeed = playbackSpeed
        )
    }

    fun reloadWithAttachedAudio(
        book: BookEntity,
        words: List<SyncedWordEntity>,
        playbackSpeed: Float
    ) {
        _activeBook.value = book
        _words.value = words
        lastSavedWordIndex = -1
        engine.load(
            words = words,
            audioFilePath = book.audioFilePath,
            durationMs = book.durationMs,
            initialWordIndex = 0,
            initialPositionMs = 0L,
            playbackSpeed = playbackSpeed
        )
    }

    fun onBookDeleted(bookId: Long) {
        if (_activeBook.value?.id == bookId) {
            stopAndClearSession()
        }
    }

    fun stopAndClearSession() {
        finalizePlayingElapsedAndFlush(resetAfter = true)
        persistCurrentProgress()
        cancelSleepTimer()
        engine.pause()
        engine.release()
        _activeBook.value = null
        _words.value = emptyList()
        lastSavedWordIndex = -1
    }

    fun togglePlayPause() {
        val wasPlaying = engine.state.value.isPlaying
        if (wasPlaying) {
            finalizePlayingElapsedAndFlush(resetAfter = false)
        }
        engine.togglePlayPause()
        if (!engine.state.value.isPlaying) {
            persistCurrentProgress()
        }
    }

    fun pauseIfPlaying() {
        if (engine.state.value.isPlaying) {
            finalizePlayingElapsedAndFlush(resetAfter = false)
            engine.pause()
            persistCurrentProgress()
        }
    }

    fun seekToWord(wordIndex: Int) {
        if (!engine.state.value.hasAudio) return
        finalizePlayingElapsedAndFlush(resetAfter = false)
        engine.seekToWord(wordIndex)
        audioSessionLastWord = engine.state.value.activeWordIndex
        persistCurrentProgress()
    }

    fun seekToPositionMs(positionMs: Long) {
        if (!engine.state.value.hasAudio) return
        finalizePlayingElapsedAndFlush(resetAfter = false)
        engine.seekToPositionMs(positionMs)
        audioSessionLastWord = engine.state.value.activeWordIndex
        persistCurrentProgress()
    }

    fun skipBySeconds(deltaSeconds: Int) {
        if (!engine.state.value.hasAudio) return
        finalizePlayingElapsedAndFlush(resetAfter = false)
        engine.skipBySeconds(deltaSeconds)
        audioSessionLastWord = engine.state.value.activeWordIndex
        persistCurrentProgress()
    }

    fun setPlaybackSpeed(speed: Float) {
        engine.setPlaybackSpeed(speed)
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
                        persistCurrentProgress()
                        _sleepTimer.value = SleepTimerState()
                        _sleepNotice.value = "Sleep timer finished — playback paused"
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
        controllerScope.launch {
            repository.updateTextReadingPosition(bookId, wordIndex)
        }
    }

    fun upsertReadingSessionAsync(
        session: ReadingSessionEntity,
        onIdAssigned: (Long) -> Unit = {}
    ) {
        controllerScope.launch {
            sessionMutex.withLock {
                val savedId = repository.upsertReadingSession(session)
                onIdAssigned(savedId)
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
            audioLastTickWallMs = if (engine.state.value.isPlaying && !resetAfter) now else 0L
        }
        flushActiveAudioSession(resetAfter = resetAfter)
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

        if (book == null || startedAt <= 0L) return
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
                val savedId = repository.upsertReadingSession(session)
                if (!resetAfter && audioSessionBook?.id == book.id && audioSessionId == 0L) {
                    audioSessionId = savedId
                }
            }
        }
    }

    private fun persistCurrentProgress() {
        val book = _activeBook.value ?: return
        val snap = engine.state.value
        if (!snap.hasAudio) return
        lastSavedWordIndex = snap.activeWordIndex
        controllerScope.launch {
            repository.updateReadingProgress(book.id, snap.currentPositionMs, snap.activeWordIndex)
        }
    }
}
