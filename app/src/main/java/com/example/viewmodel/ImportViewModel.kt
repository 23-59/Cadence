package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.local.BookEntity
import com.example.data.local.BookSourceType
import com.example.data.local.TextWordTokenizer
import com.example.data.pdf.PdfExtractionResult
import com.example.data.preferences.GeminiModelOption
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.CadenceRepository
import com.example.data.repository.PickedAudioMeta
import com.example.network.GeminiApiKeyMissingException
import com.example.network.GeminiConnectionTestState
import com.example.network.GeminiTranscriptionClient
import com.example.network.TranscriptionHints
import com.example.network.TranscriptionLanguageHint
import com.example.network.TranscriptionStage
import com.example.ui.theme.AtelierCoverPalettes
import com.example.ui.theme.CoverPalette
import com.example.util.UiText
import com.example.util.resolveLocale
import com.example.util.toUiText
import com.example.util.withAppLocale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.NumberFormat

private const val TAG = "ImportViewModel"

enum class ImportMode {
    PDF_TEXT,
    AUTO_TRANSCRIBE,
    SYNC_PROVIDED_TEXT
}

sealed interface ImportProcessState {
    data object Idle : ImportProcessState
    data class Running(
        val stage: TranscriptionStage,
        val completedChunks: Int = 0,
        val totalChunks: Int = 0
    ) : ImportProcessState
    data class Success(val createdBookId: Long) : ImportProcessState
    data class Error(
        val message: UiText,
        val isMissingApiKey: Boolean = false
    ) : ImportProcessState
}

data class ImportFormState(
    val mode: ImportMode = ImportMode.PDF_TEXT,
    val pickedAudio: PickedAudioMeta? = null,
    val isCopyingAudio: Boolean = false,
    val pickedPdf: PdfExtractionResult? = null,
    val isExtractingPdf: Boolean = false,
    val scannedPdfNeedsOcr: Boolean = false,
    val title: String = "",
    val author: String = "",
    val providedText: String = "",
    val languageHint: TranscriptionLanguageHint = TranscriptionLanguageHint.AUTO,
    val customGlossary: String = "",
    val selectedPalette: CoverPalette = AtelierCoverPalettes.first(),
    val customCoverPath: String? = null,
    val processState: ImportProcessState = ImportProcessState.Idle
) {
    val wordCountEstimate: Int
        get() = providedText.trim().takeIf { it.isNotEmpty() }
            ?.split(Regex("\\s+"))
            ?.size ?: 0
}

data class ImportUiState(
    val form: ImportFormState = ImportFormState(),
    val preferences: UserPreferences = UserPreferences()
)

class ImportViewModel(
    private val appContext: Context,
    private val repository: CadenceRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val geminiClient: GeminiTranscriptionClient
) : ViewModel() {

    private val _form = MutableStateFlow(ImportFormState())

    val uiState: StateFlow<ImportUiState> = combine(
        _form,
        preferencesRepository.preferencesFlow
    ) { form, prefs ->
        ImportUiState(form = form, preferences = prefs)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = ImportUiState()
    )

    fun selectMode(mode: ImportMode) {
        _form.update { it.copy(mode = mode, processState = ImportProcessState.Idle) }
    }

    fun updateTitle(value: String) {
        _form.update { it.copy(title = value) }
    }

    fun updateAuthor(value: String) {
        _form.update { it.copy(author = value) }
    }

    fun updateProvidedText(value: String) {
        _form.update { it.copy(providedText = value) }
    }

    fun updateLanguageHint(languageHint: TranscriptionLanguageHint) {
        _form.update { it.copy(languageHint = languageHint) }
    }

    fun updateCustomGlossary(glossary: String) {
        _form.update { it.copy(customGlossary = glossary) }
    }

    fun selectCoverPalette(palette: CoverPalette) {
        _form.update { it.copy(selectedPalette = palette, customCoverPath = null) }
    }

    fun onPdfFilePicked(uri: Uri) {
        viewModelScope.launch {
            _form.update {
                it.copy(
                    isExtractingPdf = true,
                    scannedPdfNeedsOcr = false,
                    processState = ImportProcessState.Idle
                )
            }
            try {
                val result = repository.extractPdfFromUri(uri)
                val guessedTitle = result.displayName
                    .substringBeforeLast('.')
                    .replace('_', ' ')
                    .replace('-', ' ')
                    .trim()
                _form.update { current ->
                    current.copy(
                        pickedPdf = result,
                        isExtractingPdf = false,
                        scannedPdfNeedsOcr = result.looksScanned,
                        title = current.title.ifBlank { guessedTitle },
                        providedText = if (result.extractedText.isNotBlank()) {
                            result.extractedText
                        } else {
                            current.providedText
                        }
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Offline PDF extraction failed", e)
                _form.update {
                    it.copy(
                        isExtractingPdf = false,
                        processState = ImportProcessState.Error(
                            e.toUiText(R.string.import_error_pdf_read)
                        )
                    )
                }
            }
        }
    }

    fun extractScannedPdfWithGemini() {
        val pdf = _form.value.pickedPdf ?: return

        viewModelScope.launch {
            val prefs = preferencesRepository.preferencesFlow.first()
            if (prefs.geminiApiKey.isBlank()) {
                _form.update {
                    it.copy(
                        processState = ImportProcessState.Error(
                            message = UiText.Res(R.string.ai_api_key_missing_error),
                            isMissingApiKey = true
                        )
                    )
                }
                return@launch
            }
            _form.update {
                it.copy(processState = ImportProcessState.Running(TranscriptionStage.PREPARING))
            }
            try {
                val result = geminiClient.extractTextFromPdf(
                    pdfFile = pdf.tempPdfFile,
                    apiKey = prefs.geminiApiKey,
                    model = prefs.geminiModel,
                    onStage = { stage ->
                        _form.update {
                            it.copy(processState = ImportProcessState.Running(stage))
                        }
                    }
                )
                result.fold(
                    onSuccess = { extracted ->
                        _form.update { current ->
                            current.copy(
                                providedText = extracted.extractedText,
                                title = current.title.ifBlank { extracted.suggestedTitle },
                                scannedPdfNeedsOcr = false,
                                processState = ImportProcessState.Idle
                            )
                        }
                    },
                    onFailure = { err ->
                        _form.update {
                            it.copy(
                                processState = ImportProcessState.Error(
                                    message = err.toUiText(R.string.gemini_error_pdf_ocr_failed),
                                    isMissingApiKey = err is GeminiApiKeyMissingException
                                )
                            )
                        }
                    }
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Scanned PDF OCR timed out", e)
                _form.update {
                    it.copy(
                        processState = ImportProcessState.Error(
                            UiText.Res(R.string.import_error_pdf_ocr_timeout)
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Scanned PDF OCR failed", e)
                _form.update {
                    it.copy(
                        processState = ImportProcessState.Error(
                            e.toUiText(R.string.import_error_pdf_ocr_failed)
                        )
                    )
                }
            }
        }
    }

    fun onAudioFilePicked(uri: Uri) {
        viewModelScope.launch {
            _form.update {
                it.copy(isCopyingAudio = true, processState = ImportProcessState.Idle)
            }
            try {
                val meta = repository.copyAudioUriToAppStorage(uri)
                val guessedTitle = meta.displayName
                    .substringBeforeLast('.')
                    .replace('_', ' ')
                    .replace('-', ' ')
                    .trim()
                _form.update { current ->
                    current.copy(
                        pickedAudio = meta,
                        isCopyingAudio = false,
                        title = current.title.ifBlank { guessedTitle }
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Audio file import failed", e)
                _form.update {
                    it.copy(
                        isCopyingAudio = false,
                        processState = ImportProcessState.Error(
                            e.toUiText(R.string.import_error_audio_load)
                        )
                    )
                }
            }
        }
    }

    fun onTextFilePicked(uri: Uri) {
        viewModelScope.launch {
            try {
                val content = repository.readTextFileUri(uri)
                _form.update {
                    it.copy(
                        providedText = content,
                        scannedPdfNeedsOcr = false,
                        processState = ImportProcessState.Idle
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Text file import failed", e)
                _form.update {
                    it.copy(
                        processState = ImportProcessState.Error(
                            e.toUiText(R.string.import_error_text_read)
                        )
                    )
                }
            }
        }
    }

    fun onCustomCoverPicked(uri: Uri) {
        viewModelScope.launch {
            try {
                val savedPath = repository.copyCoverImageToAppStorage(uri)
                _form.update { it.copy(customCoverPath = savedPath) }
            } catch (_: Exception) {
                // Keep palette cover if image copy fails
            }
        }
    }

    fun submitPrimaryAction() {
        when (_form.value.mode) {
            ImportMode.PDF_TEXT -> savePdfOrTextBook()
            ImportMode.AUTO_TRANSCRIBE, ImportMode.SYNC_PROVIDED_TEXT -> startTranscriptionOrSync()
        }
    }

    private fun savePdfOrTextBook() {
        val form = _form.value
        val text = form.providedText.trim()
        if (text.isEmpty()) {
            _form.update {
                it.copy(
                    processState = ImportProcessState.Error(
                        UiText.Res(R.string.import_error_pdf_empty_select)
                    )
                )
            }
            return
        }

        viewModelScope.launch {
            _form.update { it.copy(processState = ImportProcessState.Running(TranscriptionStage.SAVING)) }
            try {
                val words = TextWordTokenizer.tokenizePlainText(text)
                if (words.isEmpty()) {
                    _form.update {
                        it.copy(
                            processState = ImportProcessState.Error(
                                UiText.Res(R.string.import_error_no_readable_words)
                            )
                        )
                    }
                    return@launch
                }

                val prefs = preferencesRepository.preferencesFlow.first()
                val localizedContext = appContext.withAppLocale(prefs.appLanguage)
                val locale = prefs.appLanguage.resolveLocale(appContext.resources.configuration)
                val intFormat = NumberFormat.getIntegerInstance(locale)

                val pdfName = form.pickedPdf?.displayName?.substringBeforeLast('.')
                val finalTitle = form.title.trim()
                    .ifBlank { pdfName.orEmpty() }
                    .ifBlank { localizedContext.getString(R.string.import_default_untitled_volume) }
                val finalAuthor = form.author.trim().ifBlank {
                    if (form.pickedPdf != null) {
                        localizedContext.getString(R.string.import_default_pdf_author)
                    } else {
                        localizedContext.getString(R.string.import_default_manuscript_author)
                    }
                }
                val formattedWords = intFormat.format(words.size)
                val subtitle = if (form.pickedPdf != null) {
                    localizedContext.getString(
                        R.string.import_subtitle_pdf,
                        intFormat.format(form.pickedPdf.pageCount),
                        formattedWords
                    )
                } else {
                    localizedContext.getString(
                        R.string.import_subtitle_manuscript,
                        formattedWords
                    )
                }

                val book = BookEntity(
                    title = finalTitle,
                    author = finalAuthor,
                    subtitle = subtitle,
                    coverDrawableName = null,
                    customCoverPath = form.customCoverPath,
                    accentColorHex = form.selectedPalette.primaryHex,
                    secondaryColorHex = form.selectedPalette.secondaryHex,
                    audioFilePath = null,
                    sourceType = BookSourceType.TEXT_ONLY,
                    durationMs = 0L,
                    lastPositionMs = 0L,
                    lastWordIndex = 0,
                    wordCount = words.size
                )
                val newBookId = repository.createSyncedBook(book, words)
                _form.value = ImportFormState(
                    mode = ImportMode.PDF_TEXT,
                    processState = ImportProcessState.Success(newBookId)
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed saving text book", e)
                _form.update {
                    it.copy(
                        processState = ImportProcessState.Error(
                            e.toUiText(R.string.import_error_save_failed)
                        )
                    )
                }
            }
        }
    }

    private fun startTranscriptionOrSync() {
        val form = _form.value
        val audio = form.pickedAudio

        if (audio == null) {
            _form.update {
                it.copy(
                    processState = ImportProcessState.Error(
                        UiText.Res(R.string.import_error_select_audio_first)
                    )
                )
            }
            return
        }
        if (form.mode == ImportMode.SYNC_PROVIDED_TEXT && form.providedText.isBlank()) {
            _form.update {
                it.copy(
                    processState = ImportProcessState.Error(
                        UiText.Res(R.string.import_error_missing_text_for_sync)
                    )
                )
            }
            return
        }

        viewModelScope.launch {
            val prefs = preferencesRepository.preferencesFlow.first()
            if (prefs.geminiApiKey.isBlank()) {
                _form.update {
                    it.copy(
                        processState = ImportProcessState.Error(
                            message = UiText.Res(R.string.ai_api_key_missing_error),
                            isMissingApiKey = true
                        )
                    )
                }
                return@launch
            }
            _form.update { it.copy(processState = ImportProcessState.Running(TranscriptionStage.PREPARING)) }
            try {
                val result = geminiClient.transcribeAndSyncAudio(
                    audioFile = audio.localFile,
                    mimeType = audio.mimeType,
                    providedText = if (form.mode == ImportMode.SYNC_PROVIDED_TEXT) {
                        form.providedText
                    } else null,
                    durationMs = audio.durationMs,
                    apiKey = prefs.geminiApiKey,
                    model = prefs.geminiModel,
                    hints = TranscriptionHints(
                        languageHint = form.languageHint,
                        customGlossary = form.customGlossary
                    ),
                    onStage = { stage ->
                        _form.update { state ->
                            val prevRunning = state.processState as? ImportProcessState.Running
                            val keepChunkCount = stage == TranscriptionStage.TRANSCRIBING ||
                                stage == TranscriptionStage.AUDITING
                            state.copy(
                                processState = ImportProcessState.Running(
                                    stage = stage,
                                    completedChunks = if (keepChunkCount) {
                                        prevRunning?.completedChunks ?: 0
                                    } else 0,
                                    totalChunks = if (keepChunkCount) {
                                        prevRunning?.totalChunks ?: 0
                                    } else 0
                                )
                            )
                        }
                    },
                    onProgress = { completed, total ->
                        _form.update { state ->
                            state.copy(
                                processState = ImportProcessState.Running(
                                    stage = TranscriptionStage.TRANSCRIBING,
                                    completedChunks = completed,
                                    totalChunks = total
                                )
                            )
                        }
                    },
                    cacheDir = appContext.cacheDir
                )

                result.fold(
                    onSuccess = { transcription ->
                        _form.update { it.copy(processState = ImportProcessState.Running(TranscriptionStage.SAVING)) }
                        val localizedContext = appContext.withAppLocale(prefs.appLanguage)
                        val locale = prefs.appLanguage.resolveLocale(appContext.resources.configuration)
                        val formattedWords = NumberFormat.getIntegerInstance(locale).format(transcription.words.size)

                        val finalTitle = form.title.trim()
                            .ifBlank { transcription.suggestedTitle }
                            .ifBlank { audio.displayName.substringBeforeLast('.') }
                        val finalAuthor = form.author.trim()
                            .ifBlank { localizedContext.getString(R.string.import_default_audio_author) }
                        val sourceType = if (form.mode == ImportMode.AUTO_TRANSCRIBE) {
                            BookSourceType.AI_TRANSCRIBED
                        } else {
                            BookSourceType.TEXT_AUDIO_SYNC
                        }
                        val book = BookEntity(
                            title = finalTitle,
                            author = finalAuthor,
                            subtitle = if (sourceType == BookSourceType.AI_TRANSCRIBED) {
                                localizedContext.getString(R.string.import_subtitle_gemini_transcribed, formattedWords)
                            } else {
                                localizedContext.getString(R.string.import_subtitle_voice_synced, formattedWords)
                            },
                            coverDrawableName = null,
                            customCoverPath = form.customCoverPath,
                            accentColorHex = form.selectedPalette.primaryHex,
                            secondaryColorHex = form.selectedPalette.secondaryHex,
                            audioFilePath = audio.localFile.absolutePath,
                            sourceType = sourceType,
                            durationMs = transcription.computedDurationMs,
                            lastPositionMs = 0L,
                            lastWordIndex = 0,
                            wordCount = transcription.words.size
                        )
                        val newBookId = repository.createSyncedBook(book, transcription.words)
                        _form.value = ImportFormState(
                            mode = form.mode,
                            processState = ImportProcessState.Success(newBookId)
                        )
                    },
                    onFailure = { error ->
                        _form.update {
                            it.copy(
                                processState = ImportProcessState.Error(
                                    message = error.toUiText(R.string.import_error_transcription_failed),
                                    isMissingApiKey = error is GeminiApiKeyMissingException
                                )
                            )
                        }
                    }
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Transcription timed out", e)
                _form.update {
                    it.copy(
                        processState = ImportProcessState.Error(
                            UiText.Res(R.string.import_error_transcription_timeout)
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Transcription failed", e)
                _form.update {
                    it.copy(
                        processState = ImportProcessState.Error(
                            e.toUiText(R.string.import_error_transcription_generic)
                        )
                    )
                }
            }
        }
    }

    fun consumeSuccess() {
        _form.update { it.copy(processState = ImportProcessState.Idle) }
    }

    fun setGeminiApiKey(apiKey: String) {
        viewModelScope.launch {
            preferencesRepository.setGeminiApiKey(apiKey)
            if (apiKey.isNotBlank() && (_form.value.processState as? ImportProcessState.Error)?.isMissingApiKey == true) {
                _form.update { it.copy(processState = ImportProcessState.Idle) }
            }
        }
    }

    private val _geminiConnectionTestState = MutableStateFlow<GeminiConnectionTestState>(GeminiConnectionTestState.Idle)
    val geminiConnectionTestState: StateFlow<GeminiConnectionTestState> = _geminiConnectionTestState.asStateFlow()
    private var connectionTestJob: Job? = null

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
}
