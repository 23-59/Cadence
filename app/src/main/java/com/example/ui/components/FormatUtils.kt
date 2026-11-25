package com.example.ui.components

import java.text.NumberFormat
import java.util.Locale

fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

fun formatSecondsCountdown(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val minutes = safe / 60
    val seconds = safe % 60
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}

fun formatPlaybackSpeed(speed: Float): String {
    val rounded = Math.round(speed * 100f) / 100f
    return when {
        rounded == rounded.toInt().toFloat() -> String.format(Locale.US, "%.1fx", rounded)
        (rounded * 10f) == (rounded * 10f).toInt().toFloat() -> String.format(Locale.US, "%.1fx", rounded)
        else -> String.format(Locale.US, "%.2fx", rounded)
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb)
    return String.format(Locale.US, "%.1f MB", kb / 1024.0)
}

fun formatInsightDuration(ms: Long, isPersian: Boolean = false, locale: Locale = Locale.US): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val nf = NumberFormat.getIntegerInstance(locale)
    if (totalSec == 0L) {
        return if (isPersian) "${nf.format(0)} دقیقه" else "0m"
    }
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return if (isPersian) {
        when {
            hours > 0L -> "${nf.format(hours)}س ${nf.format(minutes)}د"
            minutes > 0L -> "${nf.format(minutes)}د ${nf.format(seconds)}ث"
            else -> "${nf.format(seconds)} ثانیه"
        }
    } else {
        when {
            hours > 0L -> "${hours}h ${minutes}m"
            minutes > 0L -> "${minutes}m ${seconds}s"
            else -> "${seconds}s"
        }
    }
}

fun formatWordCount(count: Int, locale: Locale = Locale.US): String {
    val safe = count.coerceAtLeast(0)
    return NumberFormat.getIntegerInstance(locale).format(safe)
}

fun formatLocalizedNumber(value: Int, locale: Locale = Locale.US): String {
    return NumberFormat.getIntegerInstance(locale).format(value)
}
