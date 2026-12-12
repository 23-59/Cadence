package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.audio.GlobalPlaybackController
import com.example.audio.PlaybackSnapshot
import com.example.audio.TtsCatalogState
import com.example.data.local.BookEntity
import com.example.data.local.BookSourceType
import com.example.data.local.ReadingSessionEntity
import com.example.data.local.SavedPassageEntity
import com.example.data.local.SyncedWordEntity
import java.io.File
import com.example.data.preferences.AppAppearanceMode
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.AppThemePalette
import com.example.data.preferences.CustomVoiceProfile
import com.example.data.preferences.GeminiModelOption
import com.example.data.preferences.GeminiTtsStyleOption
import com.example.data.preferences.ReaderHighlightStyle
import com.example.data.preferences.ReaderHighlightTheme
import com.example.data.preferences.ReaderThemeMode
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.preferences.snapToNarrationTempoPreset
import com.example.data.repository.CadenceRepository
import com.example.network.GeminiApiKeyMissingException
import com.example.network.GeminiConnectionTestState
import com.example.network.GeminiTranscriptionClient
import com.example.network.TranscriptionHints
import com.example.network.TranscriptionStage
import com.example.service.TranscriptionCoordinator
import com.example.service.TranscriptionJobState
import com.example.service.TranscriptionRequest
import com.example.ui.theme.containsPersianOrArabic
import com.example.util.UiText
import com.example.util.resolveLocale
import com.example.util.toUiText
import com.example.util.uiTextOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val TAG = "ReaderViewModel"

data class ReaderParagraph(
    val paragraphIndex: Int,
    val words: List<SyncedWordEntity>,
    val startWordIndex: Int,
    val endWordIndex: Int,
    val speakerLabel: String? = null
)

enum class SleepTimerOption(val minutes: Int?) {
    OFF(null),
    MIN_5(5),
    MIN_15(15),
    MIN_30(30),
    MIN_45(45),
    END_OF_BOOK(-1)
}

data class SleepTimerState(
    val option: SleepTimerOption = SleepTimerOption.OFF,
    val remainingSeconds: Int = 0
) {
    val isActive: Boolean get() = option != SleepTimerOption.OFF
}

enum class AudioSyncActionMode {
    RESYNC_EXISTING_TEXT,
    RETRANSCRIBE_AUDIO
}

sealed interface AttachAudioState {
    data object Idle : AttachAudioState
    data class Running(
        val stage: TranscriptionStage,
        val mode: AudioSyncActionMode = AudioSyncActionMode.RESYNC_EXISTING_TEXT,
        val completedChunks: Int = 0,
        val totalChunks: Int = 0,
        val isRetranscribeMode: Boolean = false,
        val estimatedRemainingMs: Long? = null,
        val estimatedFinishTimeMs: Long? = null
    ) : AttachAudioState
    data class Error(
        val message: UiText,
        val isMissingApiKey: Boolean = false
    ) : AttachAudioState
}

enum class AiCompanionAction {
    SUMMARY,
    EXPLAIN_PASSAGE,
    KEY_TAKEAWAYS,
    CUSTOM_QUESTION
}

sealed interface AiCompanionState {
    data object Idle : AiCompanionState
    data class Loading(val heading: UiText) : AiCompanionState
    data class Streaming(val heading: UiText, val text: String) : AiCompanionState
    data class Success(val heading: UiText, val text: String) : AiCompanionState
    data class Error(
        val heading: UiText,
        val message: UiText,
        val isMissingApiKey: Boolean = false
    ) : AiCompanionState
}

sealed interface WordExplainState {
    data object Idle : WordExplainState
    data object Loading : WordExplainState
    data class Streaming(val text: String) : WordExplainState
    data class Success(val text: String) : WordExplainState
    data class Error(
        val message: UiText,
        val isMissingApiKey: Boolean = false
    ) : WordExplainState
}

data class WordPopoverState(
    val anchorWord: SyncedWordEntity,
    val startWordIndex: Int = anchorWord.wordIndex,
    val endWordIndex: Int = anchorWord.wordIndex,
    val selectedText: String = anchorWord.text,
    val sentence: String,
    val startTimestampMs: Long = anchorWord.startMs,
    val endTimestampMs: Long = anchorWord.endMs,
    val wordCount: Int = 1,
    val isFullSentenceSelected: Boolean = false,
    val isParagraphSelected: Boolean = false,
    val explainState: WordExplainState = WordExplainState.Idle
) {
    val word: SyncedWordEntity get() = anchorWord
    val selectedRange: IntRange get() = startWordIndex..endWordIndex
}

data class ReaderUiState(
    val isLoading: Boolean = true,
    val isPositionReady: Boolean = false,
    val book: BookEntity? = null,
    val words: List<SyncedWordEntity> = emptyList(),
    val paragraphs: List<ReaderParagraph> = emptyList(),
    val bookmarks: List<SavedPassageEntity> = emptyList(),
    val savedHighlightRanges: List<IntRange> = emptyList(),
    val playback: PlaybackSnapshot = PlaybackSnapshot(),
    val preferences: UserPreferences = UserPreferences(),
    val sleepTimer: SleepTimerState = SleepTimerState(),
    val attachAudioState: AttachAudioState = AttachAudioState.Idle,
    val aiCompanionState: AiCompanionState = AiCompanionState.Idle,
    val wordPopover: WordPopoverState? = null,
    val snackbarMessage: UiText? = null
)

class ReaderViewModel(
    private val bookId: Long,
    private val initialStartWord: Int?,
    private val appContext: Context,
    private val repository: CadenceRepository,
    private val preferences: UserPreferencesRepository,
    private val geminiClient: GeminiTranscriptionClient,
    private val playbackController: GlobalPlaybackController,
    private val transcriptionCoordinator: TranscriptionCoordinator
) : ViewModel() {

    private val _attachAudioState = MutableStateFlow<AttachAudioState>(AttachAudioState.Idle)
    private val _aiCompanionState = MutableStateFlow<AiCompanionState>(AiCompanionState.Idle)
    private val _wordPopover = MutableStateFlow<WordPopoverState?>(null)
    private val _snackbar = MutableStateFlow<UiText?>(null)
    private val _textActiveWordIndex = MutableStateFlow<Int?>(initialStartWord)
    private val _isPositionReady = MutableStateFlow(false)
    private val _geminiConnectionTestState = MutableStateFlow<GeminiConnectionTestState>(GeminiConnectionTestState.Idle)
    val geminiConnectionTestState: StateFlow<GeminiConnectionTestState> = _geminiConnectionTestState.asStateFlow()
    val ttsCatalogState: StateFlow<TtsCatalogState> = playbackController.ttsCatalogState
    val isSpeakingPreview: StateFlow<Boolean> = playbackController.isSpeakingPreview
    val geminiPreviewingVoiceName: StateFlow<String?> = playbackController.geminiPreviewingVoiceName
    val isPreviewingClip: StateFlow<Boolean> = playbackController.isPreviewingClip
    val persianTtsUnavailablePrompt: StateFlow<Boolean> = playbackController.persianTtsUnavailablePrompt

    private var aiJob: Job? = null
    private var popoverAiJob: Job? = null
    private var connectionTestJob: Job? = null
    private var textSaveDebounceJob: Job? = null
    private var silentTickerJob: Job? = null
    private var lastPersistedTextWordIndex = -1

    private var isReaderForeground = false
    private var silentSessionId = 0L
    private var silentSessionStartedAt = 0L
    private var silentDurationMs = 0L
    private var silentLastSavedDurationMs = 0L
    private var silentLastSavedWords = 0
    private var silentWordsProcessed = 0
    private var silentStartWord = 0
    private var silentLastWord = 0
    private var silentLastTickWallMs = 0L

    private data class BookContentSnapshot(
        val book: BookEntity?,
        val words: List<SyncedWordEntity>,
        val paragraphs: List<ReaderParagraph>,
        val passages: List<SavedPassageEntity>,
        val highlightRanges: List<IntRange>
    )

    private val bookAndWordsFlow = combine(
        repository.observeBook(bookId),
        repository.observeWordsForBook(bookId),
        repository.observeSavedPassagesForBook(bookId)
    ) { book, words, passages ->
        val paragraphs = groupWordsIntoParagraphs(words)
        val highlightRanges = mergeDisjointHighlightRanges(
            passages
                .filter { !it.isBookmarkOnly && it.excerptText.isNotBlank() }
                .mapNotNull { computeHighlightWordRange(it, words) }
        )
        BookContentSnapshot(
            book = book,
            words = words,
            paragraphs = paragraphs,
            passages = passages,
            highlightRanges = highlightRanges
        )
    }

    private val effectiveAttachAudioFlow = combine(
        _attachAudioState,
        transcriptionCoordinator.jobState
    ) { localState, jobState ->
        when (jobState) {
            is TranscriptionJobState.Running -> {
                if (!jobState.isImportJob && jobState.targetBookId == bookId) {
                    AttachAudioState.Running(
                        stage = jobState.stage,
                        mode = if (jobState.isRetranscribeMode) {
                            AudioSyncActionMode.RETRANSCRIBE_AUDIO
                        } else {
                            AudioSyncActionMode.RESYNC_EXISTING_TEXT
                        },
                        completedChunks = jobState.completedChunks,
                        totalChunks = jobState.totalChunks,
                        isRetranscribeMode = jobState.isRetranscribeMode,
                        estimatedRemainingMs = jobState.estimatedRemainingMs,
                        estimatedFinishTimeMs = jobState.estimatedFinishTimeMs
                    )
                } else {
                    localState
                }
            }
            is TranscriptionJobState.Failed -> {
                if (!jobState.isImportJob && jobState.targetBookId == bookId) {
                    AttachAudioState.Error(
                        message = jobState.message,
                        isMissingApiKey = jobState.isMissingApiKey
                    )
                } else {
                    localState
                }
            }
            else -> localState
        }
    }

    private val readerMetaFlow = combine(
        effectiveAttachAudioFlow,
        _aiCompanionState,
        _wordPopover,
        _snackbar,
        combine(_textActiveWordIndex, _isPositionReady) { textIdx, ready -> textIdx to ready }
    ) { attachState, aiState, popover, message, (textWordIndex, isPositionReady) ->
        ReaderMeta(attachState, aiState, popover, message, textWordIndex, isPositionReady)
    }

    private data class ReaderMeta(
        val attachState: AttachAudioState,
        val aiState: AiCompanionState,
        val popover: WordPopoverState?,
        val message: UiText?,
        val textWordIndex: Int?,
        val isPositionReady: Boolean
    )

    val uiState: StateFlow<ReaderUiState> = combine(
        bookAndWordsFlow,
        playbackController.state,
        preferences.preferencesFlow,
        readerMetaFlow
    ) { content, globalPlayback, prefs, meta ->
        val book = content.book
        val words = content.words
        val isThisBookActive = globalPlayback.activeBook?.id == bookId
        val isThisBookVoiceSession = isThisBookActive &&
            (book?.hasAudio == true || globalPlayback.playback.isSpeechMode)
        val maxIdx = (words.size - 1).coerceAtLeast(0)
        val effectivePlayback = if (book != null && isThisBookVoiceSession) {
            globalPlayback.playback
        } else if (book != null && !book.hasAudio) {
            PlaybackSnapshot(
                hasAudio = false,
                isSpeechMode = false,
                durationMs = 0L,
                currentPositionMs = 0L,
                activeWordIndex = (meta.textWordIndex ?: book.lastWordIndex).coerceIn(0, maxIdx),
                playbackSpeed = prefs.playbackSpeed
            )
        } else {
            PlaybackSnapshot(
                hasAudio = book?.hasAudio == true,
                isSpeechMode = false,
                durationMs = book?.durationMs ?: 0L,
                currentPositionMs = book?.lastPositionMs ?: 0L,
                activeWordIndex = (book?.lastWordIndex ?: 0).coerceIn(0, maxIdx),
                playbackSpeed = prefs.playbackSpeed,
                syncOffsetMs = book?.syncOffsetMs ?: 0L
            )
        }
        val effectiveNotice = meta.message ?: globalPlayback.sleepFinishedNotice
        ReaderUiState(
            isLoading = book == null,
            isPositionReady = meta.isPositionReady,
            book = book,
            words = words,
            paragraphs = content.paragraphs,
            bookmarks = content.passages,
            savedHighlightRanges = content.highlightRanges,
            playback = effectivePlayback,
            preferences = prefs,
            sleepTimer = if (isThisBookActive) globalPlayback.sleepTimer else SleepTimerState(),
            attachAudioState = meta.attachState,
            aiCompanionState = meta.aiState,
            wordPopover = meta.popover,
            snackbarMessage = effectiveNotice
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = ReaderUiState()
    )

    init {
        viewModelScope.launch {
            try {
                val book = repository.getBookById(bookId)
                val words = repository.getWordsForBook(bookId)
                val prefs = preferences.preferencesFlow.first()
                if (book != null) {
                    repository.markBookOpened(bookId)
                    if (book.hasAudio) {
                        playbackController.attachOrLoadBook(
                            book = book,
                            words = words,
                            explicitStartWord = initialStartWord,
                            playbackSpeed = prefs.playbackSpeed
                        )
                        val maxIdx = (words.size - 1).coerceAtLeast(0)
                        val startIdx = (initialStartWord ?: book.lastWordIndex).coerceIn(0, maxIdx)
                        silentStartWord = startIdx
                        silentLastWord = startIdx
                    } else {
                        val maxIdx = (words.size - 1).coerceAtLeast(0)
                        val targetWord = (initialStartWord ?: book.lastWordIndex).coerceIn(0, maxIdx)
                        _textActiveWordIndex.value = targetWord
                        lastPersistedTextWordIndex = book.lastWordIndex.coerceIn(0, maxIdx)
                        silentStartWord = targetWord
                        silentLastWord = targetWord
                        if (initialStartWord != null && targetWord != lastPersistedTextWordIndex) {
                            lastPersistedTextWordIndex = targetWord
                            playbackController.persistTextReadingProgress(bookId, targetWord)
                        }
                    }
                }
            } finally {
                _isPositionReady.value = true
            }
        }
        viewModelScope.launch {
            transcriptionCoordinator.jobState.collect { jobState ->
                if (jobState is TranscriptionJobState.Completed &&
                    !jobState.isImportJob &&
                    jobState.bookId == bookId
                ) {
                    transcriptionCoordinator.consumeCompletionForBook(bookId)
                    _textActiveWordIndex.value = null
                    _snackbar.value = UiText.Res(
                        if (jobState.isRetranscribeMode) {
                            R.string.reader_snackbar_audio_retranscribed
                        } else {
                            R.string.reader_snackbar_voiceover_synced
                        }
                    )
                }
            }
        }
    }

    fun openWordPopover(word: SyncedWordEntity) {
        popoverAiJob?.cancel()
        _wordPopover.value = buildSelectionState(
            anchor = word,
            startIndex = word.wordIndex,
            endIndex = word.wordIndex
        )
    }

    fun updateSelectionDrag(anchorWord: SyncedWordEntity, currentWord: SyncedWordEntity) {
        val current = _wordPopover.value
        val newStart = minOf(anchorWord.wordIndex, currentWord.wordIndex)
        val newEnd = maxOf(anchorWord.wordIndex, currentWord.wordIndex)
        if (current != null &&
            current.anchorWord.wordIndex == anchorWord.wordIndex &&
            current.startWordIndex == newStart &&
            current.endWordIndex == newEnd
        ) {
            return
        }
        popoverAiJob?.cancel()
        _wordPopover.value = buildSelectionState(
            anchor = anchorWord,
            startIndex = newStart,
            endIndex = newEnd
        )
    }

    fun setSelectionRange(startIndex: Int, endIndex: Int): Boolean {
        val current = _wordPopover.value ?: return false
        val words = uiState.value.words
        if (words.isEmpty()) return false
        val maxIdx = words.lastIndex
        val newStart = minOf(startIndex, endIndex).coerceIn(0, maxIdx)
        val newEnd = maxOf(startIndex, endIndex).coerceIn(newStart, maxIdx)
        if (newStart == current.startWordIndex && newEnd == current.endWordIndex) {
            return false
        }
        popoverAiJob?.cancel()
        val updatedAnchor = words.getOrNull(newStart) ?: current.anchorWord
        _wordPopover.value = buildSelectionState(
            anchor = updatedAnchor,
            startIndex = newStart,
            endIndex = newEnd
        )
        return true
    }

    fun extendSelectionToWord(targetWord: SyncedWordEntity) {
        val current = _wordPopover.value ?: run {
            openWordPopover(targetWord)
            return
        }
        val target = targetWord.wordIndex
        val (newStart, newEnd) = when {
            target < current.startWordIndex -> target to current.endWordIndex
            target > current.endWordIndex -> current.startWordIndex to target
            current.wordCount <= 1 -> return
            else -> {
                val distStart = target - current.startWordIndex
                val distEnd = current.endWordIndex - target
                if (distStart <= distEnd) target to current.endWordIndex
                else current.startWordIndex to target
            }
        }
        if (current.startWordIndex == newStart && current.endWordIndex == newEnd) {
            return
        }
        popoverAiJob?.cancel()
        val updatedAnchor = uiState.value.words.getOrNull(newStart) ?: current.anchorWord
        _wordPopover.value = buildSelectionState(
            anchor = updatedAnchor,
            startIndex = newStart,
            endIndex = newEnd
        )
    }

    fun toggleSelectSentence() {
        val current = _wordPopover.value ?: return
        val words = uiState.value.words
        if (words.isEmpty()) return
        popoverAiJob?.cancel()
        if (current.isFullSentenceSelected) {
            _wordPopover.value = buildSelectionState(
                anchor = current.anchorWord,
                startIndex = current.anchorWord.wordIndex,
                endIndex = current.anchorWord.wordIndex
            )
        } else {
            val (sStart, sEnd) = findSentenceBounds(words, current.anchorWord.wordIndex)
            _wordPopover.value = buildSelectionState(
                anchor = words.getOrNull(sStart) ?: current.anchorWord,
                startIndex = sStart,
                endIndex = sEnd
            )
        }
    }

    fun toggleSelectParagraph() {
        val current = _wordPopover.value ?: return
        val words = uiState.value.words
        if (words.isEmpty()) return
        popoverAiJob?.cancel()
        if (current.isParagraphSelected) {
            _wordPopover.value = buildSelectionState(
                anchor = current.anchorWord,
                startIndex = current.anchorWord.wordIndex,
                endIndex = current.anchorWord.wordIndex
            )
        } else {
            val paraIdx = current.anchorWord.paragraphIndex
            val paraWords = words.filter { it.paragraphIndex == paraIdx }
            val pStart = paraWords.firstOrNull()?.wordIndex ?: current.startWordIndex
            val pEnd = paraWords.lastOrNull()?.wordIndex ?: current.endWordIndex
            _wordPopover.value = buildSelectionState(
                anchor = words.getOrNull(pStart) ?: current.anchorWord,
                startIndex = pStart,
                endIndex = pEnd
            )
        }
    }

    fun adjustSelectionBoundary(expandEnd: Boolean, delta: Int) {
        val current = _wordPopover.value ?: return
        val words = uiState.value.words
        if (words.isEmpty()) return
        val maxIdx = words.lastIndex
        val newStart: Int
        val newEnd: Int
        if (expandEnd) {
            newStart = current.startWordIndex
            newEnd = (current.endWordIndex + delta).coerceIn(newStart, maxIdx)
        } else {
            newEnd = current.endWordIndex
            newStart = (current.startWordIndex + delta).coerceIn(0, newEnd)
        }
        if (newStart == current.startWordIndex && newEnd == current.endWordIndex) return
        popoverAiJob?.cancel()
        _wordPopover.value = buildSelectionState(
            anchor = words.getOrNull(newStart) ?: current.anchorWord,
            startIndex = newStart,
            endIndex = newEnd
        )
    }

    private fun buildSelectionState(
        anchor: SyncedWordEntity,
        startIndex: Int,
        endIndex: Int
    ): WordPopoverState {
        val words = uiState.value.words
        val safeStart = startIndex.coerceIn(0, (words.size - 1).coerceAtLeast(0))
        val safeEnd = endIndex.coerceIn(safeStart, (words.size - 1).coerceAtLeast(0))
        val selectedSlice = if (words.isNotEmpty()) {
            words.subList(safeStart, (safeEnd + 1).coerceAtMost(words.size))
        } else {
            listOf(anchor)
        }
        val selectedText = selectedSlice.joinToString(" ") { it.text }.ifBlank { anchor.text }
        val (sStart, sEnd) = findSentenceBounds(words, anchor.wordIndex)
        val sentence = if (words.isNotEmpty() && sEnd >= sStart) {
            words.subList(sStart, (sEnd + 1).coerceAtMost(words.size)).joinToString(" ") { it.text }
        } else {
            selectedText
        }
        val paraIdx = anchor.paragraphIndex
        val pStart = words.firstOrNull { it.paragraphIndex == paraIdx }?.wordIndex ?: safeStart
        val pEnd = words.lastOrNull { it.paragraphIndex == paraIdx }?.wordIndex ?: safeEnd

        return WordPopoverState(
            anchorWord = anchor,
            startWordIndex = safeStart,
            endWordIndex = safeEnd,
            selectedText = selectedText,
            sentence = sentence,
            startTimestampMs = selectedSlice.firstOrNull()?.startMs ?: anchor.startMs,
            endTimestampMs = selectedSlice.lastOrNull()?.endMs ?: anchor.endMs,
            wordCount = (safeEnd - safeStart + 1).coerceAtLeast(1),
            isFullSentenceSelected = safeStart == sStart && safeEnd == sEnd && sEnd > sStart,
            isParagraphSelected = safeStart == pStart && safeEnd == pEnd && pEnd > pStart,
            explainState = WordExplainState.Idle
        )
    }

    fun playSelectionAudioPreview() {
        val popover = _wordPopover.value ?: return
        val book = uiState.value.book ?: return
        if (!book.hasAudio) return
        if (playbackController.isPreviewingClip.value) {
            playbackController.stopWordClipPreview()
        } else {
            playbackController.previewWordClip(
                audioFilePath = book.audioFilePath,
                startMs = popover.startTimestampMs,
                endMs = popover.endTimestampMs
            )
        }
    }

    fun stopSelectionAudioPreview() {
        playbackController.stopWordClipPreview()
    }

    fun editSelectedWords(editedText: String) {
        val popover = _wordPopover.value ?: return
        val book = uiState.value.book ?: return
        val trimmed = editedText.trim()
        if (trimmed.isEmpty()) return

        playbackController.stopWordClipPreview()
        popoverAiJob?.cancel()
        viewModelScope.launch {
            val prefs = preferences.preferencesFlow.first()
            val updatedWords = repository.updateWordRangeText(
                bookId = book.id,
                startWordIndex = popover.startWordIndex,
                endWordIndex = popover.endWordIndex,
                editedText = trimmed,
                language = prefs.appLanguage
            )
            if (updatedWords != null) {
                playbackController.refreshActiveBookWords(book.id, updatedWords)
                dismissWordPopover()
                _snackbar.value = UiText.Res(R.string.reader_snackbar_words_updated)
            }
        }
    }

    fun dismissWordPopover() {
        playbackController.stopWordClipPreview()
        popoverAiJob?.cancel()
        _wordPopover.value = null
    }

    fun explainPopoverWordWithGemini() {
        val currentPopover = _wordPopover.value ?: return
        val book = uiState.value.book ?: return

        popoverAiJob?.cancel()
        popoverAiJob = viewModelScope.launch {
            val prefs = preferences.preferencesFlow.first()
            if (prefs.geminiApiKey.isBlank()) {
                _wordPopover.value = currentPopover.copy(
                    explainState = WordExplainState.Error(
                        message = UiText.Res(R.string.ai_api_key_missing_error),
                        isMissingApiKey = true
                    )
                )
                return@launch
            }

            val activeLocale = prefs.appLanguage.resolveLocale(appContext.resources.configuration)
            val replyInPersian = activeLocale.language.equals("fa", ignoreCase = true) ||
                containsPersianOrArabic(currentPopover.selectedText) ||
                containsPersianOrArabic(currentPopover.sentence)
            val languageDirective = if (replyInPersian) {
                " Respond naturally in Persian (فارسی)."
            } else {
                " Match the language of the passage if non-English."
            }

            _wordPopover.value = currentPopover.copy(explainState = WordExplainState.Loading)
            val accumulated = StringBuilder()
            val prompt = if (currentPopover.wordCount <= 1) {
                """
                You are an insightful, concise reading tutor inside an audiobook reader.
                In 2 to 3 crisp, crystal-clear sentences, explain the word "${currentPopover.selectedText}" and the meaning/nuance of the sentence below from "${book.title}" by ${book.author}.$languageDirective No markdown headings or bullet lists—just smooth, helpful prose.

                SENTENCE:
                "${currentPopover.sentence}"
                """.trimIndent()
            } else {
                """
                You are an insightful, concise reading tutor inside an audiobook reader.
                In 2 to 4 crisp, crystal-clear sentences, explain the meaning, nuance, and significance of the selected excerpt below from "${book.title}" by ${book.author}.$languageDirective No markdown headings or bullet lists—just smooth, helpful prose.

                SELECTED EXCERPT:
                "${currentPopover.selectedText}"

                SURROUNDING CONTEXT:
                "${currentPopover.sentence}"
                """.trimIndent()
            }

            try {
                withTimeout(60_000L) {
                    geminiClient.streamReadingInsight(
                        prompt = prompt,
                        apiKey = prefs.geminiApiKey,
                        model = prefs.geminiModel
                    ).collect { chunk ->
                        accumulated.append(chunk)
                        _wordPopover.value = _wordPopover.value?.copy(
                            explainState = WordExplainState.Streaming(accumulated.toString())
                        )
                    }
                }
                if (accumulated.isNotBlank()) {
                    _wordPopover.value = _wordPopover.value?.copy(
                        explainState = WordExplainState.Success(accumulated.toString().trim())
                    )
                } else {
                    _wordPopover.value = _wordPopover.value?.copy(
                        explainState = WordExplainState.Error(
                            UiText.Res(R.string.reader_error_empty_explanation)
                        )
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Popover AI explain timed out", e)
                _wordPopover.value = _wordPopover.value?.copy(
                    explainState = WordExplainState.Error(
                        UiText.Res(R.string.reader_error_explanation_timeout)
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: GeminiApiKeyMissingException) {
                _wordPopover.value = _wordPopover.value?.copy(
                    explainState = WordExplainState.Error(
                        message = UiText.Res(R.string.ai_api_key_missing_error),
                        isMissingApiKey = true
                    )
                )
            } catch (e: Exception) {
                Log.e(TAG, "Popover AI explain failed", e)
                _wordPopover.value = _wordPopover.value?.copy(
                    explainState = WordExplainState.Error(
                        e.toUiText(R.string.reader_error_explain_failed)
                    )
                )
            }
        }
    }

    fun addBookmarkAtWord(word: SyncedWordEntity) {
        val current = uiState.value
        val book = current.book ?: return
        val excerpt = buildSentenceAroundWord(current.words, word.wordIndex)
        viewModelScope.launch {
            repository.savePassage(
                SavedPassageEntity(
                    bookId = book.id,
                    bookTitle = book.title,
                    bookAccentHex = book.accentColorHex,
                    wordIndex = word.wordIndex,
                    timestampMs = word.startMs,
                    excerptText = excerpt,
                    note = "",
                    isBookmarkOnly = true
                )
            )
            _snackbar.value = UiText.Res(R.string.reader_snackbar_bookmark_saved)
        }
    }

    fun attachAudioFileToBook(uri: Uri) {
        runAudioSyncOrTranscribe(
            mode = AudioSyncActionMode.RESYNC_EXISTING_TEXT,
            newAudioUri = uri
        )
    }

    fun resyncExistingTextWithAudio(newAudioUri: Uri? = null) {
        runAudioSyncOrTranscribe(
            mode = AudioSyncActionMode.RESYNC_EXISTING_TEXT,
            newAudioUri = newAudioUri
        )
    }

    fun retranscribeBookFromAudio(
        newAudioUri: Uri? = null,
        hints: TranscriptionHints = TranscriptionHints()
    ) {
        runAudioSyncOrTranscribe(
            mode = AudioSyncActionMode.RETRANSCRIBE_AUDIO,
            newAudioUri = newAudioUri,
            hints = hints
        )
    }

    private fun runAudioSyncOrTranscribe(
        mode: AudioSyncActionMode,
        newAudioUri: Uri?,
        hints: TranscriptionHints = TranscriptionHints()
    ) {
        if (_attachAudioState.value is AttachAudioState.Running) return
        val runningJob = transcriptionCoordinator.jobState.value as? TranscriptionJobState.Running
        if (runningJob != null) {
            if (!runningJob.isImportJob && runningJob.targetBookId == bookId) return
            _attachAudioState.value = AttachAudioState.Error(
                message = UiText.Res(R.string.import_error_transcription_already_running)
            )
            return
        }

        viewModelScope.launch {
            val prefs = preferences.preferencesFlow.first()
            if (prefs.geminiApiKey.isBlank()) {
                _attachAudioState.value = AttachAudioState.Error(
                    message = UiText.Res(R.string.ai_api_key_missing_error),
                    isMissingApiKey = true
                )
                return@launch
            }
            transcriptionCoordinator.clearFailureForBook(bookId)
            val isRetranscribe = mode == AudioSyncActionMode.RETRANSCRIBE_AUDIO
            _attachAudioState.value = AttachAudioState.Running(
                stage = TranscriptionStage.PREPARING,
                mode = mode,
                isRetranscribeMode = isRetranscribe
            )
            var copiedTempFile: File? = null
            try {
                val currentBook = repository.getBookById(bookId)
                val existingAudioPath = currentBook?.audioFilePath
                val audioMeta = if (newAudioUri != null) {
                    repository.copyAudioUriToAppStorage(newAudioUri).also {
                        copiedTempFile = it.localFile
                    }
                } else {
                    val probed = existingAudioPath?.let { repository.probeLocalAudioFile(it) }
                    if (probed == null) {
                        _attachAudioState.value = AttachAudioState.Error(
                            message = UiText.Res(R.string.reader_audio_sync_missing_file)
                        )
                        return@launch
                    }
                    probed
                }

                val existingWords = repository.getWordsForBook(bookId)
                val providedText = if (mode == AudioSyncActionMode.RESYNC_EXISTING_TEXT) {
                    val fullText = existingWords
                        .groupBy { it.paragraphIndex }
                        .entries
                        .sortedBy { it.key }
                        .joinToString("\n\n") { (_, pWords) -> pWords.joinToString(" ") { it.text } }
                    if (fullText.isBlank()) {
                        copiedTempFile?.let { runCatching { it.delete() } }
                        _attachAudioState.value = AttachAudioState.Error(
                            message = UiText.Res(R.string.reader_error_no_readable_text)
                        )
                        return@launch
                    }
                    fullText
                } else {
                    null
                }

                val targetSourceType = if (isRetranscribe) {
                    BookSourceType.AI_TRANSCRIBED
                } else {
                    BookSourceType.TEXT_AUDIO_SYNC
                }
                val request = TranscriptionRequest.ExistingBookSync(
                    bookId = bookId,
                    existingBookTitle = currentBook?.title.orEmpty(),
                    audioFilePath = audioMeta.localFile.absolutePath,
                    cleanupAudioPathOnFailure = copiedTempFile?.absolutePath,
                    previousAudioPathToReplace = if (newAudioUri != null) existingAudioPath else null,
                    mimeType = audioMeta.mimeType,
                    durationMs = audioMeta.durationMs,
                    providedText = providedText,
                    targetSourceType = targetSourceType,
                    hints = hints
                )
                val started = transcriptionCoordinator.submitAndStartService(appContext, request)
                if (!started) {
                    copiedTempFile?.let { runCatching { it.delete() } }
                    _attachAudioState.value = AttachAudioState.Error(
                        message = UiText.Res(R.string.import_error_transcription_already_running)
                    )
                } else {
                    copiedTempFile = null
                    _attachAudioState.value = AttachAudioState.Idle
                }
            } catch (e: CancellationException) {
                copiedTempFile?.let { runCatching { it.delete() } }
                throw e
            } catch (e: Exception) {
                copiedTempFile?.let { runCatching { it.delete() } }
                Log.e(TAG, "Failed to start background audio alignment/transcription", e)
                _attachAudioState.value = AttachAudioState.Error(
                    message = e.toUiText(R.string.reader_error_attach_audio_generic)
                )
            }
        }
    }

    fun cancelActiveAudioSync() {
        transcriptionCoordinator.requestCancel(appContext)
    }

    fun dismissAttachAudioError() {
        _attachAudioState.value = AttachAudioState.Idle
        transcriptionCoordinator.clearFailureForBook(bookId)
    }

    fun runAiCompanionAction(action: AiCompanionAction, customQuestion: String = "") {
        val snapshot = uiState.value
        val book = snapshot.book ?: return
        val fullText = snapshot.paragraphs
            .joinToString("\n\n") { p -> p.words.joinToString(" ") { it.text } }
            .take(18_000)

        if (fullText.isBlank()) {
            _aiCompanionState.value = AiCompanionState.Error(
                heading = UiText.Res(R.string.ai_companion_title),
                message = UiText.Res(R.string.reader_error_no_text_in_volume)
            )
            return
        }

        val activeWordIdx = snapshot.playback.activeWordIndex
        val activeParagraph = snapshot.paragraphs.firstOrNull {
            activeWordIdx in it.startWordIndex..it.endWordIndex
        } ?: snapshot.paragraphs.firstOrNull()
        val passageText = activeParagraph?.words?.joinToString(" ") { it.text }.orEmpty()

        val activeLocale = snapshot.preferences.appLanguage.resolveLocale(appContext.resources.configuration)
        val replyInPersian = activeLocale.language.equals("fa", ignoreCase = true) ||
            containsPersianOrArabic(fullText) ||
            containsPersianOrArabic(customQuestion)
        val languageDirective = if (replyInPersian) {
            " Respond naturally in Persian (فارسی)."
        } else {
            ""
        }

        val (heading, prompt) = when (action) {
            AiCompanionAction.SUMMARY -> UiText.Res(R.string.ai_companion_heading_summary) to """
                You are an insightful literary editor. Summarize the following volume titled "${book.title}" by ${book.author} in 2 crisp, engaging paragraphs followed by a one-sentence core theme. Avoid markdown tables or hashtags; use clean prose.$languageDirective

                TEXT:
                $fullText
            """.trimIndent()

            AiCompanionAction.EXPLAIN_PASSAGE -> UiText.Res(R.string.ai_companion_heading_explain) to """
                You are a sharp reading companion. Explain the meaning, tone, and any subtle vocabulary or ideas in the focal passage below within the context of "${book.title}". Keep it clear, concise, and illuminating.$languageDirective

                FOCAL PASSAGE:
                $passageText

                BROADER CONTEXT:
                ${fullText.take(6_000)}
            """.trimIndent()

            AiCompanionAction.KEY_TAKEAWAYS -> UiText.Res(R.string.ai_companion_heading_takeaways) to """
                Extract 4 to 5 memorable key takeaways or big ideas from "${book.title}" by ${book.author}. Present each as a concise bullet point starting with "• ".$languageDirective

                TEXT:
                $fullText
            """.trimIndent()

            AiCompanionAction.CUSTOM_QUESTION -> {
                val q = customQuestion.trim()
                if (q.isEmpty()) return
                UiText.Res(R.string.ai_companion_heading_answer) to """
                    Answer the reader's question accurately and concisely based on the text of "${book.title}" by ${book.author}.$languageDirective

                    QUESTION: $q

                    TEXT:
                    $fullText
                """.trimIndent()
            }
        }

        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            val prefs = preferences.preferencesFlow.first()
            if (prefs.geminiApiKey.isBlank()) {
                _aiCompanionState.value = AiCompanionState.Error(
                    heading = heading,
                    message = UiText.Res(R.string.ai_api_key_missing_error),
                    isMissingApiKey = true
                )
                return@launch
            }

            _aiCompanionState.value = AiCompanionState.Loading(heading)
            val accumulated = StringBuilder()
            try {
                withTimeout(60_000L) {
                    geminiClient.streamReadingInsight(
                        prompt = prompt,
                        apiKey = prefs.geminiApiKey,
                        model = prefs.geminiModel
                    ).collect { chunk ->
                        accumulated.append(chunk)
                        _aiCompanionState.value = AiCompanionState.Streaming(
                            heading = heading,
                            text = accumulated.toString()
                        )
                    }
                }
                if (accumulated.isNotBlank()) {
                    _aiCompanionState.value = AiCompanionState.Success(
                        heading = heading,
                        text = accumulated.toString().trim()
                    )
                } else {
                    _aiCompanionState.value = AiCompanionState.Error(
                        heading = heading,
                        message = UiText.Res(R.string.reader_error_ai_empty_response)
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini companion timed out", e)
                _aiCompanionState.value = AiCompanionState.Error(
                    heading = heading,
                    message = UiText.Res(R.string.reader_error_ai_timeout)
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: GeminiApiKeyMissingException) {
                _aiCompanionState.value = AiCompanionState.Error(
                    heading = heading,
                    message = UiText.Res(R.string.ai_api_key_missing_error),
                    isMissingApiKey = true
                )
            } catch (e: Exception) {
                Log.e(TAG, "Gemini companion stream failed", e)
                _aiCompanionState.value = AiCompanionState.Error(
                    heading = heading,
                    message = e.toUiText(R.string.reader_error_ai_failed)
                )
            }
        }
    }

    fun setGeminiApiKey(apiKey: String) {
        viewModelScope.launch {
            preferences.setGeminiApiKey(apiKey)
            if (apiKey.isNotBlank()) {
                val jobFailed = transcriptionCoordinator.jobState.value as? TranscriptionJobState.Failed
                if (jobFailed != null && !jobFailed.isImportJob && jobFailed.targetBookId == bookId && jobFailed.isMissingApiKey) {
                    transcriptionCoordinator.clearFailureForBook(bookId)
                }
            }
        }
    }

    fun setGeminiModel(model: GeminiModelOption) {
        viewModelScope.launch {
            preferences.setGeminiModel(model)
        }
    }

    fun testGeminiConnection(apiKey: String, model: GeminiModelOption) {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) {
            _geminiConnectionTestState.value = GeminiConnectionTestState.Failure(
                UiText.Res(R.string.ai_api_key_required_for_test)
            )
            return
        }
        connectionTestJob?.cancel()
        connectionTestJob = viewModelScope.launch {
            _geminiConnectionTestState.value = GeminiConnectionTestState.Testing
            val result = geminiClient.testConnection(trimmed, model)
            _geminiConnectionTestState.value = result.fold(
                onSuccess = { verified ->
                    GeminiConnectionTestState.Success(verified.model, verified.latencyMs)
                },
                onFailure = { error ->
                    GeminiConnectionTestState.Failure(
                        error.toUiText(R.string.gemini_connection_test_failed)
                    )
                }
            )
        }
    }

    fun resetGeminiConnectionTest() {
        connectionTestJob?.cancel()
        _geminiConnectionTestState.value = GeminiConnectionTestState.Idle
    }

    fun togglePlayPause() {
        ensureBookLoadedInController()
        playbackController.togglePlayPause()
    }

    fun seekToWord(wordIndex: Int) {
        ensureBookLoadedInController()
        playbackController.seekToWord(wordIndex)
    }

    fun setReaderForeground(foreground: Boolean) {
        if (foreground == isReaderForeground) return
        isReaderForeground = foreground
        if (foreground) {
            silentLastTickWallMs = System.currentTimeMillis()
            if (silentTickerJob?.isActive != true) {
                silentTickerJob = viewModelScope.launch {
                    while (true) {
                        delay(1000L)
                        tickSilentReadingSession()
                    }
                }
            }
        } else {
            silentTickerJob?.cancel()
            silentTickerJob = null
            finalizeSilentElapsedAndFlush(resetAfter = false)
        }
    }

    fun updateVisibleReadingWord(wordIndex: Int) {
        val current = uiState.value
        val book = current.book ?: return
        if (book.hasAudio || current.playback.isSpeechMode) return
        val maxIdx = (current.words.size - 1).coerceAtLeast(0)
        val clamped = wordIndex.coerceIn(0, maxIdx)
        recordSilentWordAdvance(clamped, current.playback.isPlaying)
        if (_textActiveWordIndex.value == clamped && lastPersistedTextWordIndex == clamped) return

        _textActiveWordIndex.value = clamped
        textSaveDebounceJob?.cancel()
        textSaveDebounceJob = viewModelScope.launch {
            delay(350L)
            if (lastPersistedTextWordIndex != clamped) {
                lastPersistedTextWordIndex = clamped
                repository.updateTextReadingPosition(book.id, clamped)
            }
        }
    }

    fun selectReadingWord(wordIndex: Int) {
        val current = uiState.value
        val book = current.book ?: return
        if (book.hasAudio || current.playback.isSpeechMode) {
            seekToWord(wordIndex)
            return
        }
        val maxIdx = (current.words.size - 1).coerceAtLeast(0)
        val clamped = wordIndex.coerceIn(0, maxIdx)
        recordSilentWordAdvance(clamped, current.playback.isPlaying)
        _textActiveWordIndex.value = clamped
        textSaveDebounceJob?.cancel()
        if (lastPersistedTextWordIndex != clamped) {
            lastPersistedTextWordIndex = clamped
            playbackController.persistTextReadingProgress(book.id, clamped)
        }
    }

    fun flushReadingPosition() {
        val current = uiState.value
        val book = current.book ?: return
        textSaveDebounceJob?.cancel()
        if (book.hasAudio || current.playback.isSpeechMode) {
            playbackController.persistCurrentProgressNow()
        } else {
            val maxIdx = (current.words.size - 1).coerceAtLeast(0)
            val wordToSave = (_textActiveWordIndex.value ?: book.lastWordIndex).coerceIn(0, maxIdx)
            if (wordToSave != lastPersistedTextWordIndex || book.lastReadAt == 0L) {
                lastPersistedTextWordIndex = wordToSave
                playbackController.persistTextReadingProgress(book.id, wordToSave)
            }
        }
    }

    private fun recordSilentWordAdvance(wordIndex: Int, isAudioPlaying: Boolean) {
        if (!_isPositionReady.value || !isReaderForeground || isAudioPlaying) return
        val now = System.currentTimeMillis()
        if (silentSessionStartedAt == 0L) {
            silentSessionId = 0L
            silentSessionStartedAt = now
            silentDurationMs = 0L
            silentLastSavedDurationMs = 0L
            silentLastSavedWords = 0
            silentWordsProcessed = 0
            silentStartWord = silentLastWord
            silentLastTickWallMs = now
        }
        val delta = wordIndex - silentLastWord
        if (delta in 1..250) {
            silentWordsProcessed += delta
        }
        silentLastWord = wordIndex
    }

    private fun tickSilentReadingSession() {
        if (!isReaderForeground || !_isPositionReady.value) return
        val current = uiState.value
        val book = current.book ?: return
        val now = System.currentTimeMillis()
        if (current.playback.isPlaying) {
            silentLastTickWallMs = now
            return
        }
        if (silentSessionStartedAt == 0L) {
            val activeWord = current.playback.activeWordIndex
            silentSessionId = 0L
            silentSessionStartedAt = now
            silentDurationMs = 0L
            silentLastSavedDurationMs = 0L
            silentLastSavedWords = 0
            silentWordsProcessed = 0
            silentStartWord = activeWord
            silentLastWord = activeWord
            silentLastTickWallMs = now
            return
        }
        val delta = if (silentLastTickWallMs > 0L) {
            (now - silentLastTickWallMs).coerceIn(0L, 2_500L)
        } else {
            1_000L
        }
        silentDurationMs += delta
        silentLastTickWallMs = now

        if (silentDurationMs - silentLastSavedDurationMs >= 4_000L) {
            flushSilentReadingSession(book = book, resetAfter = false)
        }
    }

    private fun finalizeSilentElapsedAndFlush(resetAfter: Boolean) {
        val now = System.currentTimeMillis()
        val current = uiState.value
        val book = current.book
        if (book != null && silentSessionStartedAt > 0L && silentLastTickWallMs > 0L && !current.playback.isPlaying) {
            silentDurationMs += (now - silentLastTickWallMs).coerceIn(0L, 2_500L)
        }
        silentLastTickWallMs = if (isReaderForeground && !resetAfter) now else 0L
        if (book != null) {
            flushSilentReadingSession(book = book, resetAfter = resetAfter)
        }
    }

    private fun flushSilentReadingSession(book: BookEntity, resetAfter: Boolean) {
        val duration = silentDurationMs
        val words = silentWordsProcessed
        val startedAt = silentSessionStartedAt
        val startWord = silentStartWord
        val endWord = silentLastWord
        val existingId = silentSessionId
        val unchangedSinceLastSave = duration == silentLastSavedDurationMs && words == silentLastSavedWords

        if (resetAfter) {
            silentSessionId = 0L
            silentSessionStartedAt = 0L
            silentDurationMs = 0L
            silentLastSavedDurationMs = 0L
            silentLastSavedWords = 0
            silentWordsProcessed = 0
            silentStartWord = endWord
            silentLastTickWallMs = 0L
        }

        if (startedAt <= 0L || unchangedSinceLastSave) return
        if (duration < 2_000L && !(words > 0 && duration >= 1_000L)) return

        if (!resetAfter) {
            silentLastSavedDurationMs = duration
            silentLastSavedWords = words
        }
        val session = ReadingSessionEntity(
            id = existingId,
            bookId = book.id,
            bookTitle = book.title,
            bookAccentHex = book.accentColorHex,
            isAudioSession = false,
            startedAt = startedAt,
            endedAt = System.currentTimeMillis(),
            durationMs = duration,
            wordsProcessed = words,
            startWordIndex = startWord,
            endWordIndex = endWord
        )
        playbackController.upsertReadingSessionAsync(session) { savedId ->
            if (!resetAfter && silentSessionId == 0L && silentSessionStartedAt == startedAt) {
                silentSessionId = savedId
            }
        }
    }

    fun seekToPositionMs(positionMs: Long) {
        ensureBookLoadedInController()
        playbackController.seekToPositionMs(positionMs)
    }

    fun skipBack15s() {
        ensureBookLoadedInController()
        playbackController.skipBySeconds(-15)
    }

    fun skipForward15s() {
        ensureBookLoadedInController()
        playbackController.skipBySeconds(15)
    }

    fun setPlaybackSpeed(speed: Float) {
        val snapped = snapToNarrationTempoPreset(speed)
        playbackController.setPlaybackSpeed(snapped)
        viewModelScope.launch {
            preferences.setPlaybackSpeed(snapped)
        }
    }

    fun setSyncOffsetMs(offsetMs: Long) {
        ensureBookLoadedInController()
        playbackController.setSyncOffsetMs(offsetMs)
    }

    fun adjustSyncOffsetMs(deltaMs: Long) {
        ensureBookLoadedInController()
        playbackController.adjustSyncOffsetMs(deltaMs)
    }

    fun resetSyncOffsetMs() {
        ensureBookLoadedInController()
        playbackController.setSyncOffsetMs(0L)
    }

    fun startSpeechPlayback(startWordIndex: Int? = null) {
        val current = uiState.value
        val book = current.book ?: return
        if (book.isTtsDisabled) return
        if (current.words.isEmpty()) {
            _snackbar.value = UiText.Res(R.string.reader_error_no_readable_text)
            return
        }
        if (current.preferences.useGeminiTts && current.preferences.geminiApiKey.isBlank()) {
            _snackbar.value = UiText.Res(R.string.ai_api_key_missing_error)
            return
        }
        val targetWord = startWordIndex ?: if (book.hasAudio || current.playback.isSpeechMode) {
            current.playback.activeWordIndex
        } else {
            _textActiveWordIndex.value ?: book.lastWordIndex
        }
        playbackController.startSpeechSynthesis(
            book = book,
            words = current.words,
            startWordIndex = targetWord,
            playbackSpeed = current.preferences.playbackSpeed
        )
    }

    fun setUseSpeechSynthesis(useSpeech: Boolean) {
        val current = uiState.value
        val book = current.book ?: return
        if (useSpeech && book.isTtsDisabled) return
        if (useSpeech && current.preferences.useGeminiTts && current.preferences.geminiApiKey.isBlank()) {
            _snackbar.value = UiText.Res(R.string.ai_api_key_missing_error)
            return
        }
        playbackController.setUseSpeechSynthesis(
            book = book,
            words = current.words,
            useSpeech = useSpeech,
            playbackSpeed = current.preferences.playbackSpeed
        )
    }

    fun setUseGeminiTts(enabled: Boolean) {
        viewModelScope.launch { preferences.setUseGeminiTts(enabled) }
    }

    fun selectGeminiTtsVoice(voiceName: String) {
        viewModelScope.launch { preferences.setGeminiTtsVoiceName(voiceName) }
    }

    fun selectGeminiTtsStyle(style: GeminiTtsStyleOption) {
        viewModelScope.launch { preferences.setGeminiTtsStyle(style) }
    }

    fun previewGeminiVoice(
        sampleText: String,
        voiceName: String,
        style: GeminiTtsStyleOption
    ) {
        val current = uiState.value
        if (current.preferences.geminiApiKey.isBlank()) {
            _snackbar.value = UiText.Res(R.string.ai_api_key_missing_error)
            return
        }
        playbackController.previewGeminiVoice(
            sampleText = sampleText,
            voiceName = voiceName,
            style = style
        )
    }

    fun renameSpeakerLabel(oldLabel: String, newLabel: String) {
        val trimmedOld = oldLabel.trim()
        val trimmedNew = newLabel.trim()
        if (trimmedOld.isEmpty() || trimmedNew.isEmpty() || trimmedOld == trimmedNew) return
        viewModelScope.launch {
            repository.renameSpeakerLabel(bookId, trimmedOld, trimmedNew)
            _snackbar.value = uiTextOf(R.string.speaker_renamed_snackbar, trimmedNew)
        }
    }

    fun selectTtsEngine(enginePackage: String) {
        viewModelScope.launch { preferences.setTtsEnginePackage(enginePackage) }
    }

    fun selectSystemVoice(voiceName: String) {
        viewModelScope.launch { preferences.selectSystemVoice(voiceName) }
    }

    fun setTtsPitch(pitch: Float) {
        val rounded = (Math.round(pitch * 20f) / 20f).coerceIn(0.6f, 1.6f)
        viewModelScope.launch { preferences.setTtsPitch(rounded) }
    }

    fun selectCustomVoice(customVoiceId: String) {
        viewModelScope.launch { preferences.selectCustomVoice(customVoiceId) }
    }

    fun saveCustomVoice(profile: CustomVoiceProfile) {
        viewModelScope.launch { preferences.upsertCustomVoice(profile, selectAfterSave = true) }
    }

    fun deleteCustomVoice(customVoiceId: String) {
        viewModelScope.launch { preferences.deleteCustomVoice(customVoiceId) }
    }

    fun previewVoice(
        sampleText: String,
        enginePackage: String,
        voiceName: String,
        pitch: Float,
        speedMultiplier: Float
    ) {
        playbackController.previewVoice(
            sampleText = sampleText,
            enginePackage = enginePackage,
            voiceName = voiceName,
            pitch = pitch,
            speedMultiplier = speedMultiplier
        )
    }

    fun stopVoicePreview() {
        playbackController.stopVoicePreview()
    }

    fun refreshTtsCatalog() {
        playbackController.refreshTtsCatalog()
    }

    fun dismissPersianTtsUnavailablePrompt() {
        playbackController.consumePersianTtsUnavailablePrompt()
    }

    fun setAppThemePalette(palette: AppThemePalette) {
        viewModelScope.launch { preferences.setAppThemePalette(palette) }
    }

    fun setAppAppearanceMode(mode: AppAppearanceMode) {
        viewModelScope.launch { preferences.setAppAppearanceMode(mode) }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch { preferences.setAppLanguage(language) }
    }

    fun setThemeMode(mode: ReaderThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun setHighlightTheme(theme: ReaderHighlightTheme) {
        viewModelScope.launch { preferences.setHighlightTheme(theme) }
    }

    fun setHighlightStyle(style: ReaderHighlightStyle) {
        viewModelScope.launch { preferences.setHighlightStyle(style) }
    }

    fun setHighlightCornerRadiusDp(radiusDp: Float) {
        viewModelScope.launch { preferences.setHighlightCornerRadiusDp(radiusDp) }
    }

    fun setActiveWordScale(scale: Float) {
        viewModelScope.launch { preferences.setActiveWordScale(scale) }
    }

    fun setCustomHighlightColorHex(hex: String) {
        viewModelScope.launch { preferences.setCustomHighlightColorHex(hex, activateCustomTheme = true) }
    }

    fun setCustomHighlightTextColorHex(hex: String?) {
        viewModelScope.launch { preferences.setCustomHighlightTextColorHex(hex, activateCustomTheme = true) }
    }

    fun setFontSizeSp(size: Float) {
        viewModelScope.launch { preferences.setFontSizeSp(size) }
    }

    fun setLineHeightMultiplier(multiplier: Float) {
        viewModelScope.launch { preferences.setLineHeightMultiplier(multiplier) }
    }

    fun setAutoScrollEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoScrollEnabled(enabled) }
    }

    fun setCadenceHapticMode(mode: com.example.data.preferences.CadenceHapticMode) {
        viewModelScope.launch { preferences.setCadenceHapticMode(mode) }
    }

    fun setSleepTimer(option: SleepTimerOption) {
        playbackController.setSleepTimer(option)
    }

    fun addQuickBookmark() {
        val current = uiState.value
        val book = current.book ?: return
        val wordIdx = current.playback.activeWordIndex.coerceIn(0, (current.words.size - 1).coerceAtLeast(0))
        val excerpt = buildSentenceAroundWord(current.words, wordIdx)
        viewModelScope.launch {
            repository.savePassage(
                SavedPassageEntity(
                    bookId = book.id,
                    bookTitle = book.title,
                    bookAccentHex = book.accentColorHex,
                    wordIndex = wordIdx,
                    timestampMs = current.playback.currentPositionMs,
                    excerptText = excerpt,
                    note = "",
                    isBookmarkOnly = true
                )
            )
            _snackbar.value = UiText.Res(R.string.reader_snackbar_bookmark_saved)
        }
    }

    fun saveHighlightedPassage(
        wordIndex: Int,
        endWordIndex: Int? = null,
        excerptText: String,
        note: String,
        snackbarLabel: String = "",
        alreadyHighlightedLabel: String = ""
    ) {
        val savedSnackbar = if (snackbarLabel.isNotBlank()) {
            UiText.Plain(snackbarLabel)
        } else {
            UiText.Res(R.string.popover_highlighted)
        }
        val duplicateSnackbar = if (alreadyHighlightedLabel.isNotBlank()) {
            UiText.Plain(alreadyHighlightedLabel)
        } else {
            UiText.Res(R.string.popover_already_highlighted_msg)
        }
        val current = uiState.value
        val book = current.book ?: return
        val words = current.words
        val trimmedNote = note.trim()

        if (words.isEmpty()) {
            val timestampMs = current.playback.currentPositionMs
            viewModelScope.launch {
                repository.savePassage(
                    SavedPassageEntity(
                        bookId = book.id,
                        bookTitle = book.title,
                        bookAccentHex = book.accentColorHex,
                        wordIndex = wordIndex,
                        timestampMs = timestampMs,
                        excerptText = excerptText.trim(),
                        note = trimmedNote,
                        isBookmarkOnly = false
                    )
                )
                _snackbar.value = savedSnackbar
            }
            return
        }

        val maxIdx = words.lastIndex
        val safeStart = wordIndex.coerceIn(0, maxIdx)
        val tokenCount = excerptText.trim()
            .split(Regex("\\s+"))
            .count { it.isNotEmpty() }
            .coerceAtLeast(1)
        val safeEnd = (endWordIndex ?: (safeStart + tokenCount - 1)).coerceIn(safeStart, maxIdx)

        val existingHighlights = current.bookmarks
            .filter { !it.isBookmarkOnly && it.excerptText.isNotBlank() }
            .mapNotNull { passage ->
                computeHighlightWordRange(passage, words)?.let { passage to it }
            }

        val highlightedWordIndices = HashSet<Int>()
        existingHighlights.forEach { (_, range) ->
            for (idx in range) highlightedWordIndices.add(idx)
        }

        val uncoveredIndices = (safeStart..safeEnd).filter { it !in highlightedWordIndices }
        if (uncoveredIndices.isEmpty()) {
            if (trimmedNote.isNotEmpty()) {
                val overlapping = existingHighlights.firstOrNull { (_, range) ->
                    safeStart <= range.last && safeEnd >= range.first
                }?.first
                if (overlapping != null) {
                    val updatedNote = if (overlapping.note.isBlank()) {
                        trimmedNote
                    } else if (overlapping.note == trimmedNote) {
                        overlapping.note
                    } else {
                        "${overlapping.note}\n$trimmedNote"
                    }
                    viewModelScope.launch {
                        repository.savePassage(overlapping.copy(note = updatedNote))
                        _snackbar.value = savedSnackbar
                    }
                    return
                }
            }
            _snackbar.value = duplicateSnackbar
            return
        }

        val segmentsToSave = if (uncoveredIndices.size == (safeEnd - safeStart + 1)) {
            listOf(safeStart..safeEnd)
        } else {
            groupContiguousIndices(uncoveredIndices)
        }

        viewModelScope.launch {
            segmentsToSave.forEachIndexed { idx, segment ->
                val segmentText = words.subList(segment.first, (segment.last + 1).coerceAtMost(words.size))
                    .joinToString(" ") { it.text }
                    .ifBlank { excerptText.trim() }
                val timestampMs = words.getOrNull(segment.first)?.startMs ?: current.playback.currentPositionMs
                repository.savePassage(
                    SavedPassageEntity(
                        bookId = book.id,
                        bookTitle = book.title,
                        bookAccentHex = book.accentColorHex,
                        wordIndex = segment.first,
                        timestampMs = timestampMs,
                        excerptText = segmentText,
                        note = if (idx == 0) trimmedNote else "",
                        isBookmarkOnly = false
                    )
                )
            }
            _snackbar.value = savedSnackbar
        }
    }

    private fun groupContiguousIndices(sortedIndices: List<Int>): List<IntRange> {
        if (sortedIndices.isEmpty()) return emptyList()
        val result = mutableListOf<IntRange>()
        var segStart = sortedIndices.first()
        var segEnd = segStart
        for (i in 1 until sortedIndices.size) {
            val value = sortedIndices[i]
            if (value == segEnd + 1) {
                segEnd = value
            } else {
                result.add(segStart..segEnd)
                segStart = value
                segEnd = value
            }
        }
        result.add(segStart..segEnd)
        return result
    }

    private fun computeHighlightWordRange(
        passage: SavedPassageEntity,
        words: List<SyncedWordEntity>
    ): IntRange? {
        if (words.isEmpty()) return null
        val tokens = passage.excerptText.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return null
        val anchorIdx = passage.wordIndex.coerceIn(0, words.lastIndex)
        val firstToken = tokens.first()
        val matchedStart = if (words.getOrNull(anchorIdx)?.text == firstToken) {
            anchorIdx
        } else {
            val searchLow = (anchorIdx - 30).coerceAtLeast(0)
            val searchHigh = (anchorIdx + 10).coerceAtMost(words.lastIndex)
            (searchLow..searchHigh).lastOrNull { idx ->
                words[idx].text == firstToken
            } ?: anchorIdx
        }
        return matchedStart..(matchedStart + tokens.size - 1).coerceAtMost(words.lastIndex)
    }

    private fun mergeDisjointHighlightRanges(ranges: List<IntRange>): List<IntRange> {
        if (ranges.size <= 1) return ranges
        val sorted = ranges.sortedWith(compareBy<IntRange> { it.first }.thenBy { it.last })
        val merged = mutableListOf<IntRange>()
        var current = sorted.first()
        for (i in 1 until sorted.size) {
            val next = sorted[i]
            if (next.first <= current.last) {
                current = current.first..maxOf(current.last, next.last)
            } else {
                merged.add(current)
                current = next
            }
        }
        merged.add(current)
        return merged
    }

    fun deleteSavedPassage(passageId: Long) {
        viewModelScope.launch {
            repository.deleteSavedPassage(passageId)
        }
    }

    fun removeHighlightInRange(
        startWordIndex: Int,
        endWordIndex: Int,
        removedLabel: String = ""
    ) {
        val removedSnackbar = if (removedLabel.isNotBlank()) {
            UiText.Plain(removedLabel)
        } else {
            UiText.Res(R.string.popover_highlight_removed)
        }
        val current = uiState.value
        val words = current.words
        val existingHighlights = current.bookmarks
            .filter { !it.isBookmarkOnly && it.excerptText.isNotBlank() }

        if (existingHighlights.isEmpty()) return

        if (words.isEmpty()) {
            val matching = existingHighlights.filter { it.wordIndex in startWordIndex..endWordIndex }
            if (matching.isEmpty()) return
            viewModelScope.launch {
                matching.forEach { repository.deleteSavedPassage(it.id) }
                _snackbar.value = removedSnackbar
            }
            return
        }

        val maxIdx = words.lastIndex
        val safeStart = startWordIndex.coerceIn(0, maxIdx)
        val safeEnd = endWordIndex.coerceIn(safeStart, maxIdx)

        val overlapping = existingHighlights.mapNotNull { passage ->
            val range = computeHighlightWordRange(passage, words) ?: return@mapNotNull null
            if (range.first <= safeEnd && range.last >= safeStart) passage to range else null
        }
        if (overlapping.isEmpty()) return

        viewModelScope.launch {
            overlapping.forEach { (passage, range) ->
                val remaining = range.filter { it !in safeStart..safeEnd }
                if (remaining.isEmpty()) {
                    repository.deleteSavedPassage(passage.id)
                } else {
                    val segments = groupContiguousIndices(remaining)
                    segments.forEachIndexed { segIdx, seg ->
                        val segmentText = words.subList(seg.first, (seg.last + 1).coerceAtMost(words.size))
                            .joinToString(" ") { it.text }
                        val segmentTs = words.getOrNull(seg.first)?.startMs ?: passage.timestampMs
                        if (segIdx == 0) {
                            repository.savePassage(
                                passage.copy(
                                    wordIndex = seg.first,
                                    timestampMs = segmentTs,
                                    excerptText = segmentText
                                )
                            )
                        } else {
                            repository.savePassage(
                                SavedPassageEntity(
                                    bookId = passage.bookId,
                                    bookTitle = passage.bookTitle,
                                    bookAccentHex = passage.bookAccentHex,
                                    wordIndex = seg.first,
                                    timestampMs = segmentTs,
                                    excerptText = segmentText,
                                    note = "",
                                    isBookmarkOnly = false
                                )
                            )
                        }
                    }
                }
            }
            _snackbar.value = removedSnackbar
        }
    }

    fun showSnackbar(message: String) {
        _snackbar.value = UiText.Plain(message)
    }

    private fun findSentenceBounds(words: List<SyncedWordEntity>, centerIndex: Int): Pair<Int, Int> {
        if (words.isEmpty()) return 0 to 0
        val safeCenter = centerIndex.coerceIn(0, words.lastIndex)
        val paragraphId = words[safeCenter].paragraphIndex

        var start = safeCenter
        while (start > 0 && words[start - 1].paragraphIndex == paragraphId) {
            val prevText = words[start - 1].text
            if (isSentenceTerminal(prevText)) {
                break
            }
            start--
        }

        var end = safeCenter
        while (end < words.lastIndex && words[end + 1].paragraphIndex == paragraphId) {
            val currText = words[end].text
            if (isSentenceTerminal(currText)) {
                break
            }
            end++
        }

        return start to end
    }

    private fun isSentenceTerminal(token: String): Boolean {
        return token.endsWith(".") ||
            token.endsWith("!") ||
            token.endsWith("?") ||
            token.endsWith("؟") ||
            token.endsWith(".\u201D") ||
            token.endsWith("!\u201D") ||
            token.endsWith("?\u201D") ||
            token.endsWith(".\"") ||
            token.endsWith("!\"") ||
            token.endsWith("?\"") ||
            token.endsWith("»")
    }

    fun buildSentenceAroundWord(words: List<SyncedWordEntity>, centerIndex: Int): String {
        if (words.isEmpty()) return ""
        val (start, end) = findSentenceBounds(words, centerIndex)
        return words.subList(start, (end + 1).coerceAtMost(words.size))
            .joinToString(" ") { it.text }
    }

    fun consumeSnackbar() {
        _snackbar.value = null
        playbackController.consumeSleepNotice()
    }

    private fun ensureBookLoadedInController() {
        val book = uiState.value.book ?: return
        val activeState = playbackController.state.value
        if (activeState.activeBook?.id == book.id && activeState.playback.isSpeechMode) {
            return
        }
        if (!book.hasAudio) return
        if (activeState.activeBook?.id != book.id) {
            playbackController.attachOrLoadBook(
                book = book,
                words = uiState.value.words,
                explicitStartWord = null,
                playbackSpeed = uiState.value.preferences.playbackSpeed
            )
        }
    }

    private fun groupWordsIntoParagraphs(words: List<SyncedWordEntity>): List<ReaderParagraph> {
        if (words.isEmpty()) return emptyList()
        return words.groupBy { it.paragraphIndex }
            .entries
            .sortedBy { it.key }
            .map { (pIdx, pWords) ->
                ReaderParagraph(
                    paragraphIndex = pIdx,
                    words = pWords,
                    startWordIndex = pWords.first().wordIndex,
                    endWordIndex = pWords.last().wordIndex,
                    speakerLabel = pWords.firstOrNull { !it.speakerLabel.isNullOrBlank() }?.speakerLabel
                )
            }
    }

    override fun onCleared() {
        // Persist latest reading word position and finalize active silent reading session.
        playbackController.stopWordClipPreview()
        isReaderForeground = false
        silentTickerJob?.cancel()
        finalizeSilentElapsedAndFlush(resetAfter = true)
        flushReadingPosition()
        textSaveDebounceJob?.cancel()
        aiJob?.cancel()
        popoverAiJob?.cancel()
        super.onCleared()
    }
}
