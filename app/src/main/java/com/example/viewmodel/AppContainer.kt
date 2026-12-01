package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.CadenceApplication
import com.example.audio.GlobalPlaybackController
import com.example.data.local.CadenceDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.CadenceRepository
import com.example.network.GeminiTranscriptionClient
import com.example.service.TranscriptionCoordinator
import kotlinx.coroutines.flow.MutableStateFlow

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: CadenceDatabase by lazy { CadenceDatabase.getInstance(appContext) }
    val repository: CadenceRepository by lazy { CadenceRepository(appContext, database.cadenceDao()) }
    val preferences: UserPreferencesRepository by lazy { UserPreferencesRepository(appContext) }
    val geminiClient: GeminiTranscriptionClient by lazy { GeminiTranscriptionClient() }
    val transcriptionCoordinator: TranscriptionCoordinator by lazy { TranscriptionCoordinator() }
    val isAppForeground = MutableStateFlow(false)
    val playbackController: GlobalPlaybackController by lazy {
        GlobalPlaybackController(appContext, repository, preferences)
    }

    val libraryViewModelFactory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LibraryViewModel(
                repository = repository,
                preferencesRepository = preferences,
                geminiClient = geminiClient,
                playbackController = playbackController,
                transcriptionCoordinator = transcriptionCoordinator
            ) as T
        }
    }

    val importViewModelFactory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ImportViewModel(
                appContext = appContext,
                repository = repository,
                preferencesRepository = preferences,
                geminiClient = geminiClient,
                transcriptionCoordinator = transcriptionCoordinator
            ) as T
        }
    }

    val savedViewModelFactory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SavedViewModel(repository) as T
        }
    }

    val insightsViewModelFactory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return InsightsViewModel(repository, preferences) as T
        }
    }

    val welcomeViewModelFactory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WelcomeViewModel(preferences) as T
        }
    }

    fun readerViewModelFactory(bookId: Long, startWordIndex: Int?): ViewModelProvider.Factory =
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ReaderViewModel(
                    bookId = bookId,
                    initialStartWord = startWordIndex,
                    appContext = appContext,
                    repository = repository,
                    preferences = preferences,
                    geminiClient = geminiClient,
                    playbackController = playbackController,
                    transcriptionCoordinator = transcriptionCoordinator
                ) as T
            }
        }

    companion object {
        fun from(context: Context): AppContainer =
            (context.applicationContext as CadenceApplication).container
    }
}
