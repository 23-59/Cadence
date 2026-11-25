package com.example.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.GlobalPlaybackController
import com.example.audio.PlaybackSnapshot
import com.example.data.local.BookEntity
import com.example.data.local.ReadingSessionEntity
import com.example.data.local.SavedPassageEntity
import com.example.data.local.SyncedWordEntity
import com.example.data.preferences.AppAppearanceMode
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.AppThemePalette
import com.example.data.preferences.ReaderFontStyle
import com.example.data.preferences.ReaderHighlightStyle
import com.example.data.preferences.ReaderHighlightTheme
import com.example.data.preferences.ReaderThemeMode
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.CadenceRepository
import com.example.network.GeminiTranscriptionClient
import com.example.network.TranscriptionStage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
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
    val endWordIndex: Int
)

enum class SleepTimerOption(val label: String, val minutes: Int?) {
    OFF("Off", null),
    MIN_5("5 min", 5),
    MIN_15("15 min", 15),
    MIN_30("30 min", 30),
    MIN_45("45 min", 45),
    END_OF_BOOK("End of volume", -1)
}

data class SleepTimerState(
    val option: SleepTimerOption = SleepTimerOption.OFF,
    val remainingSeconds: Int = 0
) {
    val isActive: Boolean get() = option != SleepTimerOption.OFF
}

sealed interface AttachAudioState {
    data object Idle : AttachAudioState
    data class Running(val stage: TranscriptionStage) : AttachAudioState
    data class Error(val message: String) : AttachAudioState
}

enum class AiCompanionAction {
    SUMMARY,
    EXPLAIN_PASSAGE,
    KEY_TAKEAWAYS,
    CUSTOM_QUESTION
}

sealed interface AiCompanionState {
    data object Idle : AiCompanionState
    data class Loading(val heading: String) : AiCompanionState
    data class Streaming(val heading: String, val text: String) : AiCompanionState
    data class Success(val heading: String, val text: String) : AiCompanionState
    data class Error(val heading: String, val message: String) : AiCompanionState
}

sealed interface WordExplainState {
    data object Idle : WordExplainState
    data object Loading : WordExplainState
    data class Streaming(val text: String) : WordExplainState
    data class Success(val text: String) : WordExplainState
    data class Error(val message: String) : WordExplainState
}

data class WordPopoverState(
    val anchorWord: SyncedWordEntity,
    val startWordIndex: Int = anchorWord.wordIndex,
    val endWordIndex: Int = anchorWord.wordIndex,
    val selectedText: String = anchorWord.text,
    val sentence: String,
    val startTimestampMs: Long = anchorWord.startMs,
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
    val playback: PlaybackSnapshot = PlaybackSnapshot(),
    val preferences: UserPreferences = UserPreferences(),
    val sleepTimer: SleepTimerState = SleepTimerState(),
    val attachAudioState: AttachAudioState = AttachAudioState.Idle,
    val aiCompanionState: AiCompanionState = AiCompanionState.Idle,
    val wordPopover: WordPopoverState? = null,
    val snackbarMessage: String? = null
)

class ReaderViewModel(
    private val bookId: Long,
    private val initialStartWord: Int?,
    private val repository: CadenceRepository,
    private val preferences: UserPreferencesRepository,
    private val geminiClient: GeminiTranscriptionClient,
    private val playbackController: GlobalPlaybackController
) : ViewModel() {

    private val _attachAudioState = MutableStateFlow<AttachAudioState>(AttachAudioState.Idle)
    private val _aiCompanionState = MutableStateFlow<AiCompanionState>(AiCompanionState.Idle)
    private val _wordPopover = MutableStateFlow<WordPopoverState?>(null)
    private val _snackbar = MutableStateFlow<String?>(null)
    private val _textActiveWordIndex = MutableStateFlow<Int?>(initialStartWord)
    private val _isPositionReady = MutableStateFlow(false)

    private var aiJob: Job? = null
    private var popoverAiJob: Job? = null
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

    private val bookAndWordsFlow = combine(
        repository.observeBook(bookId),
        repository.observeWordsForBook(bookId),
        repository.observeSavedPassagesForBook(bookId)
    ) { book, words, passages ->
        Triple(book, words, passages)
    }

    private val readerMetaFlow = combine(
        _attachAudioState,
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
        val message: String?,
        val textWordIndex: Int?,
        val isPositionReady: Boolean
    )

    val uiState: StateFlow<ReaderUiState> = combine(
        bookAndWordsFlow,
        playbackController.state,
        preferences.preferencesFlow,
        readerMetaFlow
    ) { (book, words, passages), globalPlayback, prefs, meta ->
        val paragraphs = groupWordsIntoParagraphs(words)
        val isThisBookActive = globalPlayback.activeBook?.id == bookId
        val maxIdx = (words.size - 1).coerceAtLeast(0)
        val effectivePlayback = if (book != null && book.hasAudio && isThisBookActive) {
            globalPlayback.playback
        } else if (book != null && !book.hasAudio) {
            PlaybackSnapshot(
                hasAudio = false,
                durationMs = 0L,
                currentPositionMs = 0L,
                activeWordIndex = (meta.textWordIndex ?: book.lastWordIndex).coerceIn(0, maxIdx),
                playbackSpeed = prefs.playbackSpeed
            )
        } else {
            PlaybackSnapshot(
                hasAudio = book?.hasAudio == true,
                durationMs = book?.durationMs ?: 0L,
                currentPositionMs = book?.lastPositionMs ?: 0L,
                activeWordIndex = (book?.lastWordIndex ?: 0).coerceIn(0, maxIdx),
                playbackSpeed = prefs.playbackSpeed
            )
        }
        val effectiveNotice = meta.message ?: globalPlayback.sleepFinishedNotice
        ReaderUiState(
            isLoading = book == null,
            isPositionReady = meta.isPositionReady,
            book = book,
            words = words,
            paragraphs = paragraphs,
            bookmarks = passages,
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
            wordCount = (safeEnd - safeStart + 1).coerceAtLeast(1),
            isFullSentenceSelected = safeStart == sStart && safeEnd == sEnd && sEnd > sStart,
            isParagraphSelected = safeStart == pStart && safeEnd == pEnd && pEnd > pStart,
            explainState = WordExplainState.Idle
        )
    }

    fun dismissWordPopover() {
        popoverAiJob?.cancel()
        _wordPopover.value = null
    }

    fun explainPopoverWordWithGemini() {
        val currentPopover = _wordPopover.value ?: return
        val book = uiState.value.book ?: return

        popoverAiJob?.cancel()
        popoverAiJob = viewModelScope.launch {
            _wordPopover.value = currentPopover.copy(explainState = WordExplainState.Loading)
            val accumulated = StringBuilder()
            val prompt = if (currentPopover.wordCount <= 1) {
                """
                You are an insightful, concise reading tutor inside an audiobook reader.
                In 2 to 3 crisp, crystal-clear sentences, explain the word "${currentPopover.selectedText}" and the meaning/nuance of the sentence below from "${book.title}" by ${book.author}. Match the language of the passage if non-English. No markdown headings or bullet lists—just smooth, helpful prose.

                SENTENCE:
                "${currentPopover.sentence}"
                """.trimIndent()
            } else {
                """
                You are an insightful, concise reading tutor inside an audiobook reader.
                In 2 to 4 crisp, crystal-clear sentences, explain the meaning, nuance, and significance of the selected excerpt below from "${book.title}" by ${book.author}. Match the language of the excerpt if non-English. No markdown headings or bullet lists—just smooth, helpful prose.

                SELECTED EXCERPT:
                "${currentPopover.selectedText}"

                SURROUNDING CONTEXT:
                "${currentPopover.sentence}"
                """.trimIndent()
            }

            try {
                withTimeout(60_000L) {
                    geminiClient.streamReadingInsight(prompt).collect { chunk ->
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
                        explainState = WordExplainState.Error("Gemini returned an empty explanation.")
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Popover AI explain timed out", e)
                _wordPopover.value = _wordPopover.value?.copy(
                    explainState = WordExplainState.Error("Explanation timed out after 60 seconds.")
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Popover AI explain failed", e)
                _wordPopover.value = _wordPopover.value?.copy(
                    explainState = WordExplainState.Error(
                        e.localizedMessage ?: "Gemini could not explain this passage."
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
            _snackbar.value = "Bookmark saved"
        }
    }

    fun attachAudioFileToBook(uri: Uri) {
        viewModelScope.launch {
            val prefs = preferences.preferencesFlow.first()
            _attachAudioState.value = AttachAudioState.Running(TranscriptionStage.PREPARING)
            try {
                val audioMeta = repository.copyAudioUriToAppStorage(uri)
                val existingWords = repository.getWordsForBook(bookId)
                val fullText = existingWords
                    .groupBy { it.paragraphIndex }
                    .entries
                    .sortedBy { it.key }
                    .joinToString("\n\n") { (_, pWords) -> pWords.joinToString(" ") { it.text } }

                val result = geminiClient.transcribeAndSyncAudio(
                    audioFile = audioMeta.localFile,
                    mimeType = audioMeta.mimeType,
                    providedText = fullText.ifBlank { null },
                    durationMs = audioMeta.durationMs,
                    onStage = { stage ->
                        _attachAudioState.value = AttachAudioState.Running(stage)
                    }
                )

                result.fold(
                    onSuccess = { transcription ->
                        _attachAudioState.value = AttachAudioState.Running(TranscriptionStage.SAVING)
                        repository.attachAudioToExistingBook(
                            bookId = bookId,
                            audioFilePath = audioMeta.localFile.absolutePath,
                            durationMs = transcription.computedDurationMs,
                            words = transcription.words
                        )
                        val refreshedBook = repository.getBookById(bookId)
                        val refreshedWords = repository.getWordsForBook(bookId)
                        if (refreshedBook != null) {
                            playbackController.reloadWithAttachedAudio(
                                book = refreshedBook,
                                words = refreshedWords,
                                playbackSpeed = prefs.playbackSpeed
                            )
                        }
                        _attachAudioState.value = AttachAudioState.Idle
                        _snackbar.value = "Voiceover synced word-by-word!"
                    },
                    onFailure = { err ->
                        _attachAudioState.value = AttachAudioState.Error(
                            message = err.localizedMessage ?: "Failed to sync audio with text."
                        )
                    }
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Attach audio alignment timed out", e)
                _attachAudioState.value = AttachAudioState.Error(
                    message = "Audio alignment timed out after 60 seconds. Please try a shorter clip."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Attach audio alignment failed", e)
                _attachAudioState.value = AttachAudioState.Error(
                    message = e.localizedMessage ?: "Audio alignment failed. Please try again."
                )
            }
        }
    }

    fun dismissAttachAudioError() {
        _attachAudioState.value = AttachAudioState.Idle
    }

    fun runAiCompanionAction(action: AiCompanionAction, customQuestion: String = "") {
        val snapshot = uiState.value
        val book = snapshot.book ?: return
        val fullText = snapshot.paragraphs
            .joinToString("\n\n") { p -> p.words.joinToString(" ") { it.text } }
            .take(18_000)

        if (fullText.isBlank()) {
            _aiCompanionState.value = AiCompanionState.Error(
                heading = "Gemini Companion",
                message = "No text content is available in this volume yet."
            )
            return
        }

        val activeWordIdx = snapshot.playback.activeWordIndex
        val activeParagraph = snapshot.paragraphs.firstOrNull {
            activeWordIdx in it.startWordIndex..it.endWordIndex
        } ?: snapshot.paragraphs.firstOrNull()
        val passageText = activeParagraph?.words?.joinToString(" ") { it.text }.orEmpty()

        val (heading, prompt) = when (action) {
            AiCompanionAction.SUMMARY -> "Executive Summary" to """
                You are an insightful literary editor. Summarize the following volume titled "${book.title}" by ${book.author} in 2 crisp, engaging paragraphs followed by a one-sentence core theme. Avoid markdown tables or hashtags; use clean prose.

                TEXT:
                $fullText
            """.trimIndent()

            AiCompanionAction.EXPLAIN_PASSAGE -> "Passage Breakdown" to """
                You are a sharp reading companion. Explain the meaning, tone, and any subtle vocabulary or ideas in the focal passage below within the context of "${book.title}". Keep it clear, concise, and illuminating.

                FOCAL PASSAGE:
                $passageText

                BROADER CONTEXT:
                ${fullText.take(6_000)}
            """.trimIndent()

            AiCompanionAction.KEY_TAKEAWAYS -> "Key Takeaways" to """
                Extract 4 to 5 memorable key takeaways or big ideas from "${book.title}" by ${book.author}. Present each as a concise bullet point starting with "• ".

                TEXT:
                $fullText
            """.trimIndent()

            AiCompanionAction.CUSTOM_QUESTION -> {
                val q = customQuestion.trim()
                if (q.isEmpty()) return
                "Answer" to """
                    Answer the reader's question accurately and concisely based on the text of "${book.title}" by ${book.author}.

                    QUESTION: $q

                    TEXT:
                    $fullText
                """.trimIndent()
            }
        }

        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            _aiCompanionState.value = AiCompanionState.Loading(heading)
            val accumulated = StringBuilder()
            try {
                withTimeout(60_000L) {
                    geminiClient.streamReadingInsight(prompt).collect { chunk ->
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
                        message = "Gemini returned an empty response."
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini companion timed out", e)
                _aiCompanionState.value = AiCompanionState.Error(
                    heading = heading,
                    message = "Gemini response timed out after 60 seconds. Please try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini companion stream failed", e)
                _aiCompanionState.value = AiCompanionState.Error(
                    heading = heading,
                    message = e.localizedMessage ?: "Gemini request failed."
                )
            }
        }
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
        if (book.hasAudio) return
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
        if (book.hasAudio) {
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
        if (book.hasAudio) {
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
        val rounded = (Math.round(speed * 20f) / 20f).coerceIn(0.5f, 2.0f)
        playbackController.setPlaybackSpeed(rounded)
        viewModelScope.launch {
            preferences.setPlaybackSpeed(rounded)
        }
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

    fun setFontStyle(style: ReaderFontStyle) {
        viewModelScope.launch { preferences.setFontStyle(style) }
    }

    fun setHighlightTheme(theme: ReaderHighlightTheme) {
        viewModelScope.launch { preferences.setHighlightTheme(theme) }
    }

    fun setHighlightStyle(style: ReaderHighlightStyle) {
        viewModelScope.launch { preferences.setHighlightStyle(style) }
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
            _snackbar.value = "Bookmark saved"
        }
    }

    fun saveHighlightedPassage(
        wordIndex: Int,
        excerptText: String,
        note: String,
        snackbarLabel: String = "Passage clipped to Vault"
    ) {
        val current = uiState.value
        val book = current.book ?: return
        val timestampMs = current.words.getOrNull(wordIndex)?.startMs ?: current.playback.currentPositionMs
        viewModelScope.launch {
            repository.savePassage(
                SavedPassageEntity(
                    bookId = book.id,
                    bookTitle = book.title,
                    bookAccentHex = book.accentColorHex,
                    wordIndex = wordIndex,
                    timestampMs = timestampMs,
                    excerptText = excerptText.trim(),
                    note = note.trim(),
                    isBookmarkOnly = false
                )
            )
            _snackbar.value = snackbarLabel
        }
    }

    fun deleteSavedPassage(passageId: Long) {
        viewModelScope.launch {
            repository.deleteSavedPassage(passageId)
        }
    }

    fun showSnackbar(message: String) {
        _snackbar.value = message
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
        if (!book.hasAudio) return
        if (playbackController.state.value.activeBook?.id != book.id) {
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
                    endWordIndex = pWords.last().wordIndex
                )
            }
    }

    override fun onCleared() {
        // Persist latest reading word position and finalize active silent reading session.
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
