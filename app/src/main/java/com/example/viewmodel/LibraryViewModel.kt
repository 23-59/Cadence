package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.GlobalPlaybackController
import com.example.data.local.BookEntity
import com.example.data.local.BookSourceType
import com.example.data.preferences.AppAppearanceMode
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.AppThemePalette
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.CadenceRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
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
    val insightsSummary: ReadingInsightsSummary = ReadingInsightsSummary(),
    val weeklyActivity: List<DailyReadingStat> = emptyList()
)

class LibraryViewModel(
    private val repository: CadenceRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val playbackController: GlobalPlaybackController
) : ViewModel() {

    private val _selectedFilter = MutableStateFlow(LibraryFilter.ALL)

    val uiState: StateFlow<LibraryUiState> = combine(
        repository.allBooks,
        repository.allSavedPassages,
        repository.allReadingSessions,
        preferencesRepository.preferencesFlow,
        _selectedFilter
    ) { books, saved, sessions, prefs, filter ->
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
            insightsSummary = computeReadingInsightsSummary(sessions, books),
            weeklyActivity = buildLast7DaysStats(sessions)
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = LibraryUiState()
    )

    init {
        viewModelScope.launch {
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
}
