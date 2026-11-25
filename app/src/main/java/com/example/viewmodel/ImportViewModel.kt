package com.example.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.BookEntity
import com.example.data.local.BookSourceType
import com.example.data.local.TextWordTokenizer
import com.example.data.pdf.PdfExtractionResult
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.CadenceRepository
import com.example.data.repository.PickedAudioMeta
import com.example.network.GeminiTranscriptionClient
import com.example.network.TranscriptionStage
import com.example.ui.theme.CoverPalette
import com.example.ui.theme.AtelierCoverPalettes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "ImportViewModel"

enum class ImportMode {
    PDF_TEXT,
    AUTO_TRANSCRIBE,
    SYNC_PROVIDED_TEXT
}

sealed interface ImportProcessState {
    data object Idle : ImportProcessState
    data class Running(val stage: TranscriptionStage) : ImportProcessState
    data class Success(val createdBookId: Long) : ImportProcessState
    data class Error(val message: String) : ImportProcessState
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
                            e.localizedMessage ?: "Failed to read the selected PDF file."
                        )
                    )
                }
            }
        }
    }

    fun extractScannedPdfWithGemini() {
        val pdf = _form.value.pickedPdf ?: return

        viewModelScope.launch {
            _form.update {
                it.copy(processState = ImportProcessState.Running(TranscriptionStage.PREPARING))
            }
            try {
                val result = geminiClient.extractTextFromPdf(
                    pdfFile = pdf.tempPdfFile,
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
                                    err.localizedMessage ?: "Gemini could not extract text from this PDF."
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
                            "PDF extraction timed out after 60 seconds. Please try again."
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
                            e.localizedMessage ?: "PDF extraction failed. Please try again."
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
                            e.localizedMessage ?: "Failed to load selected audio file."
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
                            e.localizedMessage ?: "Could not read selected text file."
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
                        "Import a PDF / .txt file or paste prose to save to your shelf."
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
                                "No readable words were found in the provided text."
                            )
                        )
                    }
                    return@launch
                }

                val pdfName = form.pickedPdf?.displayName?.substringBeforeLast('.')
                val finalTitle = form.title.trim()
                    .ifBlank { pdfName.orEmpty() }
                    .ifBlank { "Untitled Volume" }
                val finalAuthor = form.author.trim().ifBlank {
                    if (form.pickedPdf != null) "PDF Folio" else "Personal Manuscript"
                }
                val subtitle = if (form.pickedPdf != null) {
                    "PDF • ${form.pickedPdf.pageCount} pages • ${words.size} words"
                } else {
                    "Manuscript • ${words.size} words"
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
                            e.localizedMessage ?: "Failed to save volume to shelf."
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
                        "Please select an audio track first."
                    )
                )
            }
            return
        }
        if (form.mode == ImportMode.SYNC_PROVIDED_TEXT && form.providedText.isBlank()) {
            _form.update {
                it.copy(
                    processState = ImportProcessState.Error(
                        "Please import a PDF/.txt file or paste text to align with your audio."
                    )
                )
            }
            return
        }

        viewModelScope.launch {
            _form.update { it.copy(processState = ImportProcessState.Running(TranscriptionStage.PREPARING)) }
            try {
                val result = geminiClient.transcribeAndSyncAudio(
                    audioFile = audio.localFile,
                    mimeType = audio.mimeType,
                    providedText = if (form.mode == ImportMode.SYNC_PROVIDED_TEXT) {
                        form.providedText
                    } else null,
                    durationMs = audio.durationMs,
                    onStage = { stage ->
                        _form.update { it.copy(processState = ImportProcessState.Running(stage)) }
                    }
                )

                result.fold(
                    onSuccess = { transcription ->
                        _form.update { it.copy(processState = ImportProcessState.Running(TranscriptionStage.SAVING)) }
                        val finalTitle = form.title.trim()
                            .ifBlank { transcription.suggestedTitle }
                            .ifBlank { audio.displayName.substringBeforeLast('.') }
                        val finalAuthor = form.author.trim().ifBlank { "Studio Narration" }
                        val sourceType = if (form.mode == ImportMode.AUTO_TRANSCRIBE) {
                            BookSourceType.AI_TRANSCRIBED
                        } else {
                            BookSourceType.TEXT_AUDIO_SYNC
                        }
                        val book = BookEntity(
                            title = finalTitle,
                            author = finalAuthor,
                            subtitle = if (sourceType == BookSourceType.AI_TRANSCRIBED) {
                                "Gemini Transcribed • ${transcription.words.size} words"
                            } else {
                                "Voice Synced • ${transcription.words.size} words"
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
                                    error.localizedMessage ?: "Audio transcription failed."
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
                            "Transcription timed out after 60 seconds. Try a shorter clip."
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
                            e.localizedMessage ?: "Transcription failed. Please try again."
                        )
                    )
                }
            }
        }
    }

    fun consumeSuccess() {
        _form.update { it.copy(processState = ImportProcessState.Idle) }
    }
}
