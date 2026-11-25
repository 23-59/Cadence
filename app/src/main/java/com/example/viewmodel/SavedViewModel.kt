package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.SavedPassageEntity
import com.example.data.repository.CadenceRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SavedFilter {
    ALL,
    PASSAGES,
    BOOKMARKS
}

data class SavedUiState(
    val items: List<SavedPassageEntity> = emptyList(),
    val selectedFilter: SavedFilter = SavedFilter.ALL,
    val totalCount: Int = 0
)

class SavedViewModel(
    private val repository: CadenceRepository
) : ViewModel() {

    private val _filter = MutableStateFlow(SavedFilter.ALL)

    val uiState: StateFlow<SavedUiState> = combine(
        repository.allSavedPassages,
        _filter
    ) { all, filter ->
        val filtered = when (filter) {
            SavedFilter.ALL -> all
            SavedFilter.PASSAGES -> all.filter { !it.isBookmarkOnly }
            SavedFilter.BOOKMARKS -> all.filter { it.isBookmarkOnly }
        }
        SavedUiState(
            items = filtered,
            selectedFilter = filter,
            totalCount = all.size
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = SavedUiState()
    )

    fun selectFilter(filter: SavedFilter) {
        _filter.value = filter
    }

    fun deletePassage(id: Long) {
        viewModelScope.launch {
            repository.deleteSavedPassage(id)
        }
    }
}
