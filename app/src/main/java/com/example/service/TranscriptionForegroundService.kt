package com.example.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.ServiceCompat
import com.example.R
import com.example.data.local.BookEntity
import com.example.data.local.BookSourceType
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.GeminiModelOption
import com.example.network.GeminiApiKeyMissingException
import com.example.network.TranscriptionStage
import com.example.util.UiText
import com.example.util.resolveLocale
import com.example.util.toUiText
import com.example.util.withAppLocale
import com.example.viewmodel.AppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.NumberFormat

class TranscriptionForegroundService : Service() {

    companion object {
        private const val TAG = "TranscriptionFgService"
        const val ACTION_START = "com.example.service.action.START_TRANSCRIPTION"
        const val ACTION_CANCEL = "com.example.service.action.CANCEL_TRANSCRIPTION"
        private const val WAKE_LOCK_TIMEOUT_MS = 45L * 60L * 1000L

        fun createStartIntent(context: Context): Intent =
            Intent(context, TranscriptionForegroundService::class.java).apply {
                action = ACTION_START
            }

        fun createCancelIntent(context: Context): Intent =
            Intent(context, TranscriptionForegroundService::class.java).apply {
                action = ACTION_CANCEL
            }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var cachedLanguage: AppLanguage = AppLanguage.SYSTEM

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        TranscriptionNotificationHelper.ensureNotificationChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val container = AppContainer.from(this)
        val coordinator = container.transcriptionCoordinator

        if (intent?.action == ACTION_CANCEL) {
            Log.i(TAG, "Cancellation requested via notification or UI")
            val activeReq = coordinator.currentActiveRequest()
            activeJob?.cancel()
            activeJob = null
            cleanupFailedSyncTempFile(activeReq)
            coordinator.markCancelledIfActive(UiText.Res(R.string.import_error_transcription_cancelled))
            releaseWakeLock()
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
            return START_NOT_STICKY
        }

        val initialState = coordinator.jobState.value as? TranscriptionJobState.Running
        val initialTitle = initialState?.displayTitle.orEmpty()
        val isSyncExisting = initialState?.isImportJob == false
        val initialNotification = TranscriptionNotificationHelper.buildProgressNotification(
            context = this,
            title = initialTitle,
            stage = initialState?.stage ?: TranscriptionStage.PREPARING,
            completedChunks = initialState?.completedChunks ?: 0,
            totalChunks = initialState?.totalChunks ?: 0,
            isSyncExistingBook = isSyncExisting,
            isRetranscribeMode = initialState?.isRetranscribeMode ?: true,
            estimatedRemainingMs = initialState?.estimatedRemainingMs,
            estimatedFinishTimeMs = initialState?.estimatedFinishTimeMs,
            language = cachedLanguage
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                TranscriptionNotificationHelper.NOTIFICATION_ID_PROGRESS,
                initialNotification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ServiceCompat.startForeground(
                this,
                TranscriptionNotificationHelper.NOTIFICATION_ID_PROGRESS,
                initialNotification,
                0
            )
        }

        val request = coordinator.claimPendingRequest()
        if (request == null) {
            if (activeJob?.isActive != true) {
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf(startId)
            }
            return START_NOT_STICKY
        }

        activeJob?.cancel()
        acquireWakeLock()
        activeJob = serviceScope.launch {
            executeTranscriptionJob(container, request, startId)
        }

        return START_NOT_STICKY
    }

    private suspend fun executeTranscriptionJob(
        container: AppContainer,
        request: TranscriptionRequest,
        startId: Int
    ) {
        val coordinator = container.transcriptionCoordinator
        val repository = container.repository
        val preferencesRepo = container.preferences
        val geminiClient = container.geminiClient
        val playbackController = container.playbackController

        val audioFilePath = when (request) {
            is TranscriptionRequest.NewBookImport -> request.audioFilePath
            is TranscriptionRequest.ExistingBookSync -> request.audioFilePath
        }
        val mimeType = when (request) {
            is TranscriptionRequest.NewBookImport -> request.mimeType
            is TranscriptionRequest.ExistingBookSync -> request.mimeType
        }
        val durationMs = when (request) {
            is TranscriptionRequest.NewBookImport -> request.durationMs
            is TranscriptionRequest.ExistingBookSync -> request.durationMs
        }
        val providedText = when (request) {
            is TranscriptionRequest.NewBookImport -> request.providedText
            is TranscriptionRequest.ExistingBookSync -> request.providedText
        }
        val hints = when (request) {
            is TranscriptionRequest.NewBookImport -> request.hints
            is TranscriptionRequest.ExistingBookSync -> request.hints
        }
        val isRetranscribeMode = providedText == null

        var currentStage = TranscriptionStage.PREPARING
        var completedChunks = 0
        var totalChunks = 0
        var processingStartedAtMs = 0L
        var lastNotifiedKey = ""
        var lastEtaUpdateAtMs = 0L

        fun publishProgress(
            stage: TranscriptionStage,
            completed: Int? = null,
            total: Int? = null,
            language: AppLanguage = cachedLanguage
        ) {
            val now = System.currentTimeMillis()
            if (processingStartedAtMs == 0L &&
                (stage == TranscriptionStage.TRANSCRIBING || stage == TranscriptionStage.AUDITING)
            ) {
                processingStartedAtMs = now
            }

            currentStage = stage
            val preserveCounts = stage == TranscriptionStage.TRANSCRIBING || stage == TranscriptionStage.AUDITING
            completedChunks = completed ?: if (preserveCounts) completedChunks else 0
            totalChunks = total ?: if (preserveCounts) totalChunks else 0

            val elapsedMs = if (processingStartedAtMs > 0L) (now - processingStartedAtMs) else 0L
            val estimatedRem = TranscriptionEtaEstimator.estimateRemainingMs(
                stage = stage,
                completedChunks = completedChunks,
                totalChunks = totalChunks,
                isRetranscribeMode = isRetranscribeMode,
                audioDurationMs = durationMs,
                elapsedSinceProcessingStartMs = elapsedMs
            )
            val estimatedFinish = estimatedRem?.let { now + it }

            coordinator.updateProgress(
                requestId = request.requestId,
                stage = stage,
                completedChunks = completedChunks,
                totalChunks = totalChunks,
                estimatedRemainingMs = estimatedRem,
                estimatedFinishTimeMs = estimatedFinish
            )

            val key = "$stage:$completedChunks:$totalChunks:$language"
            if (key != lastNotifiedKey || (now - lastEtaUpdateAtMs) >= 15_000L) {
                lastNotifiedKey = key
                lastEtaUpdateAtMs = now
                val notification = TranscriptionNotificationHelper.buildProgressNotification(
                    context = this@TranscriptionForegroundService,
                    title = request.displayTitle,
                    stage = stage,
                    completedChunks = completedChunks,
                    totalChunks = totalChunks,
                    isSyncExistingBook = !request.isImportJob,
                    isRetranscribeMode = isRetranscribeMode,
                    estimatedRemainingMs = estimatedRem,
                    estimatedFinishTimeMs = estimatedFinish,
                    language = language
                )
                TranscriptionNotificationHelper.updateProgressNotificationIfPermitted(
                    context = this@TranscriptionForegroundService,
                    notification = notification
                )
            }
        }

        try {
            val prefs = preferencesRepo.preferencesFlow.first()
            cachedLanguage = prefs.appLanguage

            if (prefs.geminiApiKey.isBlank()) {
                cleanupFailedSyncTempFile(request)
                val msg = UiText.Res(R.string.ai_api_key_missing_error)
                coordinator.markFailed(
                    TranscriptionJobState.Failed(
                        requestId = request.requestId,
                        targetBookId = request.targetBookId,
                        message = msg,
                        isMissingApiKey = true,
                        isImportJob = request.isImportJob
                    )
                )
                return
            }

            publishProgress(TranscriptionStage.PREPARING, 0, 0, prefs.appLanguage)

            val result = geminiClient.transcribeAndSyncAudio(
                audioFile = File(audioFilePath),
                mimeType = mimeType,
                providedText = providedText,
                durationMs = durationMs,
                apiKey = prefs.geminiApiKey,
                model = GeminiModelOption.FLASH_LITE,
                hints = hints,
                onStage = { stage ->
                    publishProgress(stage = stage, language = prefs.appLanguage)
                },
                onProgress = { completed, total ->
                    val activeStage = if (currentStage == TranscriptionStage.AUDITING) {
                        TranscriptionStage.AUDITING
                    } else {
                        TranscriptionStage.TRANSCRIBING
                    }
                    publishProgress(
                        stage = activeStage,
                        completed = completed,
                        total = total,
                        language = prefs.appLanguage
                    )
                },
                cacheDir = cacheDir
            )

            result.fold(
                onSuccess = { transcription ->
                    publishProgress(TranscriptionStage.SAVING, completedChunks, totalChunks, prefs.appLanguage)
                    val localizedContext = withAppLocale(prefs.appLanguage)
                    val locale = prefs.appLanguage.resolveLocale(resources.configuration)

                    when (request) {
                        is TranscriptionRequest.NewBookImport -> {
                            val formattedWords = NumberFormat.getIntegerInstance(locale)
                                .format(transcription.words.size)
                            val finalTitle = request.title.trim()
                                .ifBlank { transcription.suggestedTitle }
                                .ifBlank { request.audioDisplayName.substringBeforeLast('.') }
                            val finalAuthor = request.author.trim()
                                .ifBlank { localizedContext.getString(R.string.import_default_audio_author) }
                            val sourceType = if (request.isAutoTranscribe) {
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
                                customCoverPath = request.customCoverPath,
                                accentColorHex = request.accentColorHex,
                                secondaryColorHex = request.secondaryColorHex,
                                audioFilePath = request.audioFilePath,
                                sourceType = sourceType,
                                durationMs = transcription.computedDurationMs,
                                lastPositionMs = 0L,
                                lastWordIndex = 0,
                                wordCount = transcription.words.size
                            )
                            val newBookId = repository.createSyncedBook(book, transcription.words)
                            coordinator.markCompleted(
                                TranscriptionJobState.Completed(
                                    requestId = request.requestId,
                                    bookId = newBookId,
                                    bookTitle = finalTitle,
                                    wordCount = transcription.words.size,
                                    isImportJob = true,
                                    isRetranscribeMode = request.isAutoTranscribe
                                )
                            )
                            TranscriptionNotificationHelper.showCompletionNotification(
                                context = this@TranscriptionForegroundService,
                                bookId = newBookId,
                                bookTitle = finalTitle,
                                wordCount = transcription.words.size,
                                isSyncExistingBook = false,
                                language = prefs.appLanguage
                            )
                        }

                        is TranscriptionRequest.ExistingBookSync -> {
                            repository.attachAudioToExistingBook(
                                bookId = request.bookId,
                                audioFilePath = request.audioFilePath,
                                durationMs = transcription.computedDurationMs,
                                words = transcription.words,
                                language = prefs.appLanguage,
                                sourceType = request.targetSourceType
                            )
                            val prevPath = request.previousAudioPathToReplace
                            if (!prevPath.isNullOrBlank() &&
                                prevPath != request.audioFilePath &&
                                prevPath.startsWith(filesDir.absolutePath)
                            ) {
                                runCatching { File(prevPath).delete() }
                            }
                            val refreshedBook = repository.getBookById(request.bookId)
                            val refreshedWords = repository.getWordsForBook(request.bookId)
                            if (refreshedBook != null) {
                                withContext(Dispatchers.Main) {
                                    playbackController.reloadWithAttachedAudio(
                                        book = refreshedBook,
                                        words = refreshedWords,
                                        playbackSpeed = prefs.playbackSpeed
                                    )
                                }
                            }
                            val bookTitle = refreshedBook?.title ?: request.existingBookTitle
                            val isRetranscribe = request.targetSourceType == BookSourceType.AI_TRANSCRIBED
                            coordinator.markCompleted(
                                TranscriptionJobState.Completed(
                                    requestId = request.requestId,
                                    bookId = request.bookId,
                                    bookTitle = bookTitle,
                                    wordCount = transcription.words.size,
                                    isImportJob = false,
                                    isRetranscribeMode = isRetranscribe
                                )
                            )
                            TranscriptionNotificationHelper.showCompletionNotification(
                                context = this@TranscriptionForegroundService,
                                bookId = request.bookId,
                                bookTitle = bookTitle,
                                wordCount = transcription.words.size,
                                isSyncExistingBook = true,
                                language = prefs.appLanguage
                            )
                        }
                    }
                },
                onFailure = { error ->
                    cleanupFailedSyncTempFile(request)
                    val fallbackRes = if (request.isImportJob) {
                        R.string.import_error_transcription_failed
                    } else {
                        R.string.reader_error_attach_audio_failed
                    }
                    val uiMessage = error.toUiText(fallbackRes)
                    coordinator.markFailed(
                        TranscriptionJobState.Failed(
                            requestId = request.requestId,
                            targetBookId = request.targetBookId,
                            message = uiMessage,
                            isMissingApiKey = error is GeminiApiKeyMissingException,
                            isImportJob = request.isImportJob
                        )
                    )
                    if (!container.isAppForeground.value) {
                        val errorString = resolveUiText(uiMessage, prefs.appLanguage)
                        TranscriptionNotificationHelper.showFailureNotification(
                            context = this@TranscriptionForegroundService,
                            bookTitle = request.displayTitle,
                            errorMessage = errorString,
                            language = prefs.appLanguage
                        )
                    }
                }
            )
        } catch (e: CancellationException) {
            cleanupFailedSyncTempFile(request)
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Background transcription job failed", e)
            cleanupFailedSyncTempFile(request)
            val fallbackRes = if (request.isImportJob) {
                R.string.import_error_transcription_generic
            } else {
                R.string.reader_error_attach_audio_generic
            }
            val uiMessage = e.toUiText(fallbackRes)
            coordinator.markFailed(
                TranscriptionJobState.Failed(
                    requestId = request.requestId,
                    targetBookId = request.targetBookId,
                    message = uiMessage,
                    isMissingApiKey = e is GeminiApiKeyMissingException,
                    isImportJob = request.isImportJob
                )
            )
            if (!container.isAppForeground.value) {
                val errorString = resolveUiText(uiMessage, cachedLanguage)
                TranscriptionNotificationHelper.showFailureNotification(
                    context = this@TranscriptionForegroundService,
                    bookTitle = request.displayTitle,
                    errorMessage = errorString,
                    language = cachedLanguage
                )
            }
        } finally {
            releaseWakeLock()
            withContext(Dispatchers.Main.immediate) {
                ServiceCompat.stopForeground(this@TranscriptionForegroundService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf(startId)
            }
        }
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        Log.w(TAG, "Foreground service timeout reached for type=$fgsType")
        val container = AppContainer.from(this)
        val req = container.transcriptionCoordinator.currentActiveRequest()
        activeJob?.cancel()
        cleanupFailedSyncTempFile(req)
        container.transcriptionCoordinator.markFailed(
            TranscriptionJobState.Failed(
                requestId = req?.requestId.orEmpty(),
                targetBookId = req?.targetBookId,
                message = UiText.Res(R.string.import_error_transcription_timeout),
                isImportJob = req?.isImportJob ?: true
            )
        )
        releaseWakeLock()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf(startId)
    }

    override fun onDestroy() {
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        runCatching {
            val pm = getSystemService(PowerManager::class.java)
            wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Cadence:TranscriptionWakeLock")
                ?.apply {
                    setReferenceCounted(false)
                    acquire(WAKE_LOCK_TIMEOUT_MS)
                }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
        wakeLock = null
    }

    private fun cleanupFailedSyncTempFile(request: TranscriptionRequest?) {
        if (request is TranscriptionRequest.ExistingBookSync) {
            request.cleanupAudioPathOnFailure?.let { path ->
                runCatching { File(path).delete() }
            }
        }
    }

    private fun resolveUiText(uiText: UiText, language: AppLanguage): String {
        val localizedContext = withAppLocale(language)
        return when (uiText) {
            is UiText.Plain -> uiText.text
            is UiText.Res -> localizedContext.getString(uiText.resId, *uiText.args.toTypedArray())
        }
    }
}
