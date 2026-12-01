package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.GlobalPlaybackController
import com.example.data.local.BookEntity
import com.example.data.local.BookSourceType
import com.example.data.preferences.AppAppearanceMode
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.AppThemePalette
import com.example.data.preferences.GeminiModelOption
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.CadenceRepository
import com.example.R
import android.content.Context
import com.example.network.GeminiConnectionTestState
import com.example.network.GeminiTranscriptionClient
import com.example.service.TranscriptionCoordinator
import com.example.service.TranscriptionJobState
import com.example.util.UiText
import com.example.util.toUiText
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LibraryFilter {
    ALL,
    AUDIO_SYNCED,
    TEXT_ONLY,
    IN_PROGRESS
}

data class LibraryUiState(
    val allBooks: List<BookEntity> = emptyList(),
    val recentBooks: List<BookEntity> = emptyList(),
    val filteredBooks: List<BookEntity> = emptyList(),
    val featuredBook: BookEntity? = null,
    val selectedFilter: LibraryFilter = LibraryFilter.ALL,
    val preferences: UserPreferences = UserPreferences(),
    val savedCount: Int = 0,
    val insightsAvailability: InsightsAvailabilityState = InsightsAvailabilityState(),
    val insightsSummary: ReadingInsightsSummary = ReadingInsightsSummary(),
    val weeklyActivity: List<DailyReadingStat> = emptyList(),
    val geminiConnectionTestState: GeminiConnectionTestState = GeminiConnectionTestState.Idle,
    val activeTranscriptionJob: TranscriptionJobState = TranscriptionJobState.Idle
)

class LibraryViewModel(
    private val repository: CadenceRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val geminiClient: GeminiTranscriptionClient,
    private val playbackController: GlobalPlaybackController,
    private val transcriptionCoordinator: TranscriptionCoordinator
) : ViewModel() {

    private val _selectedFilter = MutableStateFlow(LibraryFilter.ALL)
    private val _geminiConnectionTestState = MutableStateFlow<GeminiConnectionTestState>(GeminiConnectionTestState.Idle)
    private var connectionTestJob: Job? = null

    private val clockTickFlow: Flow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(30_000L)
        }
    }

    private data class LibraryMeta(
        val prefs: UserPreferences,
        val filter: LibraryFilter,
        val nowMs: Long,
        val connectionTestState: GeminiConnectionTestState,
        val activeJob: TranscriptionJobState
    )

    private val metaFlow = combine(
        preferencesRepository.preferencesFlow,
        _selectedFilter,
        clockTickFlow,
        _geminiConnectionTestState,
        transcriptionCoordinator.jobState
    ) { prefs, filter, nowMs, testState, activeJob ->
        LibraryMeta(prefs, filter, nowMs, testState, activeJob)
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        repository.allBooks,
        repository.allSavedPassages,
        repository.allReadingSessions,
        metaFlow
    ) { books, saved, sessions, (prefs, filter, nowMs, testState, activeJob) ->
        val userBooks = books.filter { it.sourceType != BookSourceType.STARTER }
        val recentBooks = userBooks
            .filter { it.lastReadAt > 0L || it.lastWordIndex > 0 || it.lastPositionMs > 0L }
            .sortedWith(
                compareByDescending<BookEntity> { it.lastReadAt }
                    .thenByDescending { it.lastWordIndex > 0 || it.lastPositionMs > 0L }
                    .thenByDescending { it.createdAt }
            )
            .take(3)
        val filtered = when (filter) {
            LibraryFilter.ALL -> userBooks
            LibraryFilter.AUDIO_SYNCED -> userBooks.filter { it.hasAudio }
            LibraryFilter.TEXT_ONLY -> userBooks.filter { !it.hasAudio }
            LibraryFilter.IN_PROGRESS -> userBooks.filter { it.lastWordIndex > 0 }
        }
        val featured = userBooks.firstOrNull { it.lastWordIndex > 0 } ?: userBooks.firstOrNull()
        LibraryUiState(
            allBooks = userBooks,
            recentBooks = recentBooks,
            filteredBooks = filtered,
            featuredBook = featured,
            selectedFilter = filter,
            preferences = prefs,
            savedCount = saved.size,
            insightsAvailability = computeInsightsAvailability(
                firstTrackedAtMs = prefs.insightsFirstTrackedAtMs,
                sessions = sessions,
                nowMs = nowMs
            ),
            insightsSummary = computeReadingInsightsSummary(sessions, books),
            weeklyActivity = buildLast7DaysStats(sessions),
            geminiConnectionTestState = testState,
            activeTranscriptionJob = activeJob
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = LibraryUiState()
    )

    init {
        viewModelScope.launch {
            preferencesRepository.ensureInsightsTrackingStartRecorded()
            repository.purgeLegacyStarterBooks()
        }
    }

    fun selectFilter(filter: LibraryFilter) {
        _selectedFilter.value = filter
    }

    fun setAppThemePalette(palette: AppThemePalette) {
        viewModelScope.launch {
            preferencesRepository.setAppThemePalette(palette)
        }
    }

    fun setAppAppearanceMode(mode: AppAppearanceMode) {
        viewModelScope.launch {
            preferencesRepository.setAppAppearanceMode(mode)
        }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch {
            preferencesRepository.setAppLanguage(language)
        }
    }

    fun syncDemoIntroBookForLocale(isPersian: Boolean) {
        viewModelScope.launch {
            repository.seedDemoIntroBookIfNeeded(
                isPersian = isPersian,
                preferencesRepository = preferencesRepository
            )
        }
    }

    fun restoreDemoIntroBook(isPersian: Boolean, onOpened: (Long) -> Unit) {
        viewModelScope.launch {
            val bookId = repository.restoreDemoIntroBook(isPersian)
            preferencesRepository.markDemoIntroSeeded()
            onOpened(bookId)
        }
    }

    fun deleteBook(book: BookEntity) {
        viewModelScope.launch {
            playbackController.onBookDeleted(book.id)
            repository.deleteBook(book)
        }
    }

    fun cancelActiveTranscription(context: Context) {
        transcriptionCoordinator.requestCancel(context)
    }

    fun setGeminiApiKey(apiKey: String) {
        viewModelScope.launch {
            preferencesRepository.setGeminiApiKey(apiKey)
        }
    }

    fun setGeminiModel(model: GeminiModelOption) {
        viewModelScope.launch {
            preferencesRepository.setGeminiModel(model)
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
                    GeminiConnectionTestState.Success(
                        model = verified.model,
                        latencyMs = verified.latencyMs
                    )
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
}
