package com.example.service

import android.content.Context
import androidx.core.content.ContextCompat
import com.example.network.TranscriptionHints
import com.example.network.TranscriptionStage
import com.example.util.UiText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

sealed interface TranscriptionRequest {
    val requestId: String
    val displayTitle: String
    val isImportJob: Boolean
    val targetBookId: Long?

    data class NewBookImport(
        override val requestId: String = UUID.randomUUID().toString(),
        val isAutoTranscribe: Boolean,
        val audioFilePath: String,
        val audioDisplayName: String,
        val mimeType: String,
        val durationMs: Long,
        val providedText: String?,
        val title: String,
        val author: String,
        val customCoverPath: String?,
        val accentColorHex: Long,
        val secondaryColorHex: Long,
        val hints: TranscriptionHints
    ) : TranscriptionRequest {
        override val isImportJob: Boolean = true
        override val targetBookId: Long? = null
        override val displayTitle: String
            get() = title.trim().ifBlank { audioDisplayName.substringBeforeLast('.') }
    }

    data class ExistingBookSync(
        override val requestId: String = UUID.randomUUID().toString(),
        val bookId: Long,
        val existingBookTitle: String,
        val audioFilePath: String,
        val cleanupAudioPathOnFailure: String?,
        val previousAudioPathToReplace: String?,
        val mimeType: String,
        val durationMs: Long,
        val providedText: String?,
        val targetSourceType: String,
        val hints: TranscriptionHints
    ) : TranscriptionRequest {
        override val isImportJob: Boolean = false
        override val targetBookId: Long = bookId
        override val displayTitle: String
            get() = existingBookTitle
    }
}

sealed interface TranscriptionJobState {
    data object Idle : TranscriptionJobState

    data class Running(
        val requestId: String,
        val targetBookId: Long?,
        val displayTitle: String,
        val stage: TranscriptionStage,
        val completedChunks: Int = 0,
        val totalChunks: Int = 0,
        val isImportJob: Boolean = true,
        val isRetranscribeMode: Boolean = true,
        val estimatedRemainingMs: Long? = null,
        val estimatedFinishTimeMs: Long? = null
    ) : TranscriptionJobState

    data class Completed(
        val requestId: String,
        val bookId: Long,
        val bookTitle: String,
        val wordCount: Int,
        val isImportJob: Boolean,
        val isRetranscribeMode: Boolean
    ) : TranscriptionJobState

    data class Failed(
        val requestId: String,
        val targetBookId: Long?,
        val message: UiText,
        val isMissingApiKey: Boolean = false,
        val isImportJob: Boolean = true
    ) : TranscriptionJobState
}

internal object TranscriptionEtaEstimator {
    fun estimateRemainingMs(
        stage: TranscriptionStage,
        completedChunks: Int,
        totalChunks: Int,
        isRetranscribeMode: Boolean,
        audioDurationMs: Long,
        elapsedSinceProcessingStartMs: Long
    ): Long? {
        if (stage == TranscriptionStage.SAVING) return null

        val passesPerChunk = if (isRetranscribeMode) 2 else 1
        if (totalChunks > 1) {
            val totalPasses = totalChunks * passesPerChunk
            val inChunkOffset = if (isRetranscribeMode && stage == TranscriptionStage.AUDITING) 1 else 0
            val completedPasses = (completedChunks * passesPerChunk + inChunkOffset).coerceIn(0, totalPasses)
            if (completedPasses >= 1 && elapsedSinceProcessingStartMs >= 1_500L) {
                val msPerPass = elapsedSinceProcessingStartMs.toDouble() / completedPasses.toDouble()
                val remainingPasses = (totalPasses - completedPasses).coerceAtLeast(0)
                return (msPerPass * remainingPasses).toLong().coerceAtLeast(2_000L) + 1_500L
            }
        }

        val safeAudioMs = audioDurationMs.coerceAtLeast(0L)
        if (safeAudioMs <= 0L) return null
        val factor = if (isRetranscribeMode) 0.16 else 0.09
        val minBaselineMs = if (isRetranscribeMode) 14_000L else 8_000L
        val baselineTotalMs = (safeAudioMs * factor).toLong().coerceAtLeast(minBaselineMs)
        return (baselineTotalMs - elapsedSinceProcessingStartMs.coerceAtLeast(0L)).coerceAtLeast(5_000L)
    }

    fun computeProgressFraction(
        stage: TranscriptionStage,
        completedChunks: Int,
        totalChunks: Int,
        isRetranscribeMode: Boolean
    ): Float? {
        if (stage == TranscriptionStage.SAVING) return 0.99f
        if ((stage != TranscriptionStage.TRANSCRIBING && stage != TranscriptionStage.AUDITING) || totalChunks <= 1) {
            return null
        }
        val passesPerChunk = if (isRetranscribeMode) 2 else 1
        val totalSteps = (totalChunks * passesPerChunk).coerceAtLeast(1)
        val inChunkOffset = if (isRetranscribeMode && stage == TranscriptionStage.AUDITING) 1 else 0
        val currentStep = (completedChunks * passesPerChunk + inChunkOffset).coerceIn(0, totalSteps)
        return (currentStep.toFloat() / totalSteps.toFloat()).coerceIn(0.03f, 0.99f)
    }
}

class TranscriptionCoordinator {
    private val lock = Any()
    private var pendingRequest: TranscriptionRequest? = null
    private var activeRequest: TranscriptionRequest? = null

    private val _jobState = MutableStateFlow<TranscriptionJobState>(TranscriptionJobState.Idle)
    val jobState: StateFlow<TranscriptionJobState> = _jobState.asStateFlow()

    fun isRunning(): Boolean = _jobState.value is TranscriptionJobState.Running

    fun submitAndStartService(
        context: Context,
        request: TranscriptionRequest
    ): Boolean {
        synchronized(lock) {
            if (_jobState.value is TranscriptionJobState.Running || pendingRequest != null || activeRequest != null) {
                return false
            }
            pendingRequest = request
            val isRetranscribe = when (request) {
                is TranscriptionRequest.NewBookImport -> request.isAutoTranscribe
                is TranscriptionRequest.ExistingBookSync -> request.providedText == null
            }
            val durationMs = when (request) {
                is TranscriptionRequest.NewBookImport -> request.durationMs
                is TranscriptionRequest.ExistingBookSync -> request.durationMs
            }
            val initialRem = TranscriptionEtaEstimator.estimateRemainingMs(
                stage = TranscriptionStage.PREPARING,
                completedChunks = 0,
                totalChunks = 0,
                isRetranscribeMode = isRetranscribe,
                audioDurationMs = durationMs,
                elapsedSinceProcessingStartMs = 0L
            )
            val now = System.currentTimeMillis()
            _jobState.value = TranscriptionJobState.Running(
                requestId = request.requestId,
                targetBookId = request.targetBookId,
                displayTitle = request.displayTitle,
                stage = TranscriptionStage.PREPARING,
                completedChunks = 0,
                totalChunks = 0,
                isImportJob = request.isImportJob,
                isRetranscribeMode = isRetranscribe,
                estimatedRemainingMs = initialRem,
                estimatedFinishTimeMs = initialRem?.let { now + it }
            )
        }
        return runCatching {
            ContextCompat.startForegroundService(
                context,
                TranscriptionForegroundService.createStartIntent(context)
            )
            true
        }.getOrElse { err ->
            synchronized(lock) {
                pendingRequest = null
                activeRequest = null
            }
            _jobState.value = TranscriptionJobState.Idle
            throw err
        }
    }

    internal fun claimPendingRequest(): TranscriptionRequest? = synchronized(lock) {
        val next = pendingRequest
        if (next != null) {
            pendingRequest = null
            activeRequest = next
        }
        next
    }

    internal fun currentActiveRequest(): TranscriptionRequest? = synchronized(lock) {
        activeRequest ?: pendingRequest
    }

    internal fun updateProgress(
        requestId: String,
        stage: TranscriptionStage,
        completedChunks: Int? = null,
        totalChunks: Int? = null,
        estimatedRemainingMs: Long? = null,
        estimatedFinishTimeMs: Long? = null
    ) {
        val current = _jobState.value as? TranscriptionJobState.Running ?: return
        if (current.requestId != requestId) return
        val preserveCounts = stage == TranscriptionStage.TRANSCRIBING || stage == TranscriptionStage.AUDITING
        val nextCompleted = completedChunks ?: if (preserveCounts) current.completedChunks else 0
        val nextTotal = totalChunks ?: if (preserveCounts) current.totalChunks else 0
        _jobState.value = current.copy(
            stage = stage,
            completedChunks = nextCompleted,
            totalChunks = nextTotal,
            estimatedRemainingMs = estimatedRemainingMs,
            estimatedFinishTimeMs = estimatedFinishTimeMs
        )
    }

    internal fun markCompleted(completed: TranscriptionJobState.Completed) {
        synchronized(lock) {
            activeRequest = null
            pendingRequest = null
        }
        _jobState.value = completed
    }

    internal fun markFailed(failed: TranscriptionJobState.Failed) {
        synchronized(lock) {
            activeRequest = null
            pendingRequest = null
        }
        _jobState.value = failed
    }

    internal fun markCancelledIfActive(cancelMessage: UiText? = null) {
        val active = synchronized(lock) {
            val req = activeRequest ?: pendingRequest
            activeRequest = null
            pendingRequest = null
            req
        }
        val running = _jobState.value as? TranscriptionJobState.Running
        if (active != null && cancelMessage != null) {
            _jobState.value = TranscriptionJobState.Failed(
                requestId = active.requestId,
                targetBookId = active.targetBookId,
                message = cancelMessage,
                isMissingApiKey = false,
                isImportJob = active.isImportJob
            )
        } else if (running != null && cancelMessage != null) {
            _jobState.value = TranscriptionJobState.Failed(
                requestId = running.requestId,
                targetBookId = running.targetBookId,
                message = cancelMessage,
                isMissingApiKey = false,
                isImportJob = running.isImportJob
            )
        } else if (running != null || active != null) {
            _jobState.value = TranscriptionJobState.Idle
        }
    }

    fun requestCancel(context: Context) {
        if (!isRunning()) return
        runCatching {
            context.startService(TranscriptionForegroundService.createCancelIntent(context))
        }.onFailure {
            markCancelledIfActive()
        }
    }

    fun consumeCompletionForImport(bookId: Long? = null) {
        val completed = _jobState.value as? TranscriptionJobState.Completed ?: return
        if (completed.isImportJob && (bookId == null || completed.bookId == bookId)) {
            _jobState.value = TranscriptionJobState.Idle
        }
    }

    fun consumeCompletionForBook(bookId: Long) {
        val current = _jobState.value
        if (current is TranscriptionJobState.Completed && current.bookId == bookId) {
            _jobState.value = TranscriptionJobState.Idle
        }
    }

    fun clearFailureForImport() {
        val failed = _jobState.value as? TranscriptionJobState.Failed ?: return
        if (failed.isImportJob) {
            _jobState.value = TranscriptionJobState.Idle
        }
    }

    fun clearFailureForBook(bookId: Long) {
        val failed = _jobState.value as? TranscriptionJobState.Failed ?: return
        if (!failed.isImportJob && failed.targetBookId == bookId) {
            _jobState.value = TranscriptionJobState.Idle
        }
    }
}
