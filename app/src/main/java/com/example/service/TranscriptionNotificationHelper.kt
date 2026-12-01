package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.preferences.AppLanguage
import com.example.network.TranscriptionStage
import com.example.util.resolveLocale
import com.example.util.withAppLocale
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

object TranscriptionNotificationHelper {
    const val CHANNEL_ID_PROGRESS = "cadence_transcription_progress"
    const val CHANNEL_ID_COMPLETE = "cadence_transcription_complete"
    const val NOTIFICATION_ID_PROGRESS = 4001
    private const val NOTIFICATION_ID_COMPLETE_BASE = 4100
    private const val NOTIFICATION_ID_FAILURE = 4099
    const val EXTRA_OPEN_BOOK_ID = "com.example.extra.OPEN_BOOK_ID"

    fun ensureNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val progressChannel = NotificationChannel(
            CHANNEL_ID_PROGRESS,
            context.getString(R.string.notification_channel_progress_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.notification_channel_progress_desc)
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }

        val completeChannel = NotificationChannel(
            CHANNEL_ID_COMPLETE,
            context.getString(R.string.notification_channel_complete_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notification_channel_complete_desc)
            setShowBadge(true)
            enableVibration(true)
        }

        manager.createNotificationChannel(progressChannel)
        manager.createNotificationChannel(completeChannel)
    }

    fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    internal fun formatEstimatedFinishText(
        localizedContext: Context,
        locale: Locale,
        estimatedRemainingMs: Long?,
        estimatedFinishTimeMs: Long?
    ): String? {
        if (estimatedFinishTimeMs == null || estimatedFinishTimeMs <= 0L) return null
        val finishClock = DateFormat.getTimeInstance(DateFormat.SHORT, locale)
            .format(Date(estimatedFinishTimeMs))

        val remMs = estimatedRemainingMs?.coerceAtLeast(0L)
        if (remMs == null || remMs <= 0L) {
            return localizedContext.getString(R.string.notification_progress_eta_finish, finishClock)
        }

        val numberFormat = NumberFormat.getIntegerInstance(locale)
        val remainingText = if (remMs < 60_000L) {
            localizedContext.getString(R.string.notification_eta_under_minute)
        } else {
            val totalMinutes = ceil(remMs / 60_000.0).toInt().coerceAtLeast(1)
            val hours = totalMinutes / 60
            val minutes = totalMinutes % 60
            if (hours > 0) {
                localizedContext.getString(
                    R.string.notification_eta_hours_minutes,
                    numberFormat.format(hours),
                    numberFormat.format(minutes)
                )
            } else {
                localizedContext.getString(
                    R.string.notification_eta_minutes,
                    numberFormat.format(totalMinutes)
                )
            }
        }
        return localizedContext.getString(
            R.string.notification_progress_eta_finish_with_left,
            finishClock,
            remainingText
        )
    }

    fun buildProgressNotification(
        context: Context,
        title: String,
        stage: TranscriptionStage,
        completedChunks: Int,
        totalChunks: Int,
        isSyncExistingBook: Boolean,
        isRetranscribeMode: Boolean,
        estimatedRemainingMs: Long?,
        estimatedFinishTimeMs: Long?,
        language: AppLanguage
    ): Notification {
        ensureNotificationChannels(context)
        val localizedContext = context.withAppLocale(language)
        val locale = language.resolveLocale(context.resources.configuration)
        val numberFormat = NumberFormat.getIntegerInstance(locale)

        val fallbackTitle = localizedContext.getString(
            if (isSyncExistingBook) R.string.notification_sync_default_title
            else R.string.notification_transcription_default_title
        )
        val resolvedTitle = title.trim().ifBlank { fallbackTitle }

        val activeChunk = (completedChunks + 1).coerceAtMost(totalChunks.coerceAtLeast(1))
        val stageText = when {
            stage == TranscriptionStage.AUDITING && totalChunks > 1 -> localizedContext.getString(
                R.string.import_status_auditing_progress,
                numberFormat.format(activeChunk),
                numberFormat.format(totalChunks)
            )
            stage == TranscriptionStage.AUDITING -> localizedContext.getString(R.string.import_status_auditing)
            stage == TranscriptionStage.TRANSCRIBING && totalChunks > 1 -> localizedContext.getString(
                R.string.import_status_transcribing_progress,
                numberFormat.format(activeChunk),
                numberFormat.format(totalChunks)
            )
            stage == TranscriptionStage.PREPARING -> localizedContext.getString(R.string.import_status_preparing)
            stage == TranscriptionStage.UPLOADING -> localizedContext.getString(R.string.import_status_uploading)
            stage == TranscriptionStage.TRANSCRIBING -> localizedContext.getString(R.string.import_status_transcribing)
            else -> localizedContext.getString(R.string.import_status_saving)
        }

        val etaText = formatEstimatedFinishText(
            localizedContext = localizedContext,
            locale = locale,
            estimatedRemainingMs = estimatedRemainingMs,
            estimatedFinishTimeMs = estimatedFinishTimeMs
        )
        val combinedText = if (!etaText.isNullOrBlank()) {
            "$stageText\n$etaText"
        } else {
            stageText
        }
        val compactText = if (!etaText.isNullOrBlank()) {
            "$stageText • $etaText"
        } else {
            stageText
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_PROGRESS,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cancelPendingIntent = PendingIntent.getService(
            context,
            NOTIFICATION_ID_PROGRESS + 1,
            TranscriptionForegroundService.createCancelIntent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val progressFraction = TranscriptionEtaEstimator.computeProgressFraction(
            stage = stage,
            completedChunks = completedChunks,
            totalChunks = totalChunks,
            isRetranscribeMode = isRetranscribeMode
        )
        val progressPercent = progressFraction?.let { (it * 100f).roundToInt().coerceIn(1, 99) }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID_PROGRESS)
            .setSmallIcon(R.drawable.ic_stat_cadence)
            .setContentTitle(resolvedTitle)
            .setContentText(compactText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(combinedText))
            .setContentIntent(contentPendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(
                0,
                localizedContext.getString(R.string.notification_transcription_cancel),
                cancelPendingIntent
            )

        if (progressPercent != null) {
            val percentFormat = NumberFormat.getPercentInstance(locale)
            builder.setProgress(100, progressPercent, false)
            builder.setSubText(percentFormat.format(progressPercent / 100.0))
        } else {
            builder.setProgress(0, 0, true)
        }

        return builder.build()
    }

    fun updateProgressNotificationIfPermitted(
        context: Context,
        notification: Notification
    ) {
        if (!canPostNotifications(context)) return
        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_PROGRESS, notification)
        }
    }

    fun showCompletionNotification(
        context: Context,
        bookId: Long,
        bookTitle: String,
        wordCount: Int,
        isSyncExistingBook: Boolean,
        language: AppLanguage
    ) {
        ensureNotificationChannels(context)
        if (!canPostNotifications(context)) return

        val localizedContext = context.withAppLocale(language)
        val locale = language.resolveLocale(context.resources.configuration)
        val formattedWords = NumberFormat.getIntegerInstance(locale).format(wordCount.coerceAtLeast(0))

        val title = localizedContext.getString(
            if (isSyncExistingBook) R.string.notification_sync_ready_title
            else R.string.notification_transcription_ready_title
        )
        val body = localizedContext.getString(
            if (isSyncExistingBook) R.string.notification_sync_ready_body
            else R.string.notification_transcription_ready_body,
            bookTitle.ifBlank { localizedContext.getString(R.string.import_default_untitled_volume) },
            formattedWords
        )

        val openBookIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_BOOK_ID, bookId)
        }
        val notificationId = NOTIFICATION_ID_COMPLETE_BASE + (bookId % 1000L).toInt()
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openBookIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_COMPLETE)
            .setSmallIcon(R.drawable.ic_stat_cadence)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    fun showFailureNotification(
        context: Context,
        bookTitle: String,
        errorMessage: String,
        language: AppLanguage
    ) {
        ensureNotificationChannels(context)
        if (!canPostNotifications(context)) return

        val localizedContext = context.withAppLocale(language)
        val title = if (bookTitle.isNotBlank()) {
            "$bookTitle — ${localizedContext.getString(R.string.notification_transcription_failed_title)}"
        } else {
            localizedContext.getString(R.string.notification_transcription_failed_title)
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_FAILURE,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_COMPLETE)
            .setSmallIcon(R.drawable.ic_stat_cadence)
            .setContentTitle(title)
            .setContentText(errorMessage)
            .setStyle(NotificationCompat.BigTextStyle().bigText(errorMessage))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_ERROR)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_FAILURE, notification)
        }
    }
}
