package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.AppAppearanceMode
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.AppThemePalette
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class WelcomeUiState(
    val preferences: UserPreferences = UserPreferences()
)

class WelcomeViewModel(
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    val uiState: StateFlow<WelcomeUiState> = preferencesRepository.preferencesFlow
        .map { prefs -> WelcomeUiState(preferences = prefs) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = WelcomeUiState()
        )

    fun completeOnboarding() {
        viewModelScope.launch(NonCancellable) {
            preferencesRepository.setOnboardingCompleted(true)
        }
    }

    fun setAppThemePalette(palette: AppThemePalette) {
        viewModelScope.launch { preferencesRepository.setAppThemePalette(palette) }
    }

    fun setAppAppearanceMode(mode: AppAppearanceMode) {
        viewModelScope.launch { preferencesRepository.setAppAppearanceMode(mode) }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch { preferencesRepository.setAppLanguage(language) }
    }
}
