package com.example.ui.components

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToLong

fun formatDurationMs(ms: Long, locale: Locale = Locale.US): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    val nf = NumberFormat.getIntegerInstance(locale).apply { isGroupingUsed = false }
    val nf2 = NumberFormat.getIntegerInstance(locale).apply {
        isGroupingUsed = false
        minimumIntegerDigits = 2
    }
    return if (hours > 0L) {
        "${nf.format(hours)}:${nf2.format(minutes)}:${nf2.format(seconds)}"
    } else {
        "${nf.format(minutes)}:${nf2.format(seconds)}"
    }
}

fun formatSecondsCountdown(totalSeconds: Int, locale: Locale = Locale.US): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val minutes = safe / 60
    val seconds = safe % 60
    val nf = NumberFormat.getIntegerInstance(locale).apply { isGroupingUsed = false }
    val nf2 = NumberFormat.getIntegerInstance(locale).apply {
        isGroupingUsed = false
        minimumIntegerDigits = 2
    }
    return "${nf.format(minutes)}:${nf2.format(seconds)}"
}

fun formatPlaybackSpeed(speed: Float, locale: Locale = Locale.US): String {
    val rounded = Math.round(speed * 100f) / 100f
    val twoDecimals = (rounded * 10f) != (rounded * 10f).toInt().toFloat()
    val nf = NumberFormat.getNumberInstance(locale).apply {
        isGroupingUsed = false
        minimumFractionDigits = if (twoDecimals) 2 else 1
        maximumFractionDigits = if (twoDecimals) 2 else 1
    }
    val unit = if (locale.language.equals("fa", ignoreCase = true)) "×" else "x"
    return "${nf.format(rounded.toDouble())}$unit"
}

fun formatLineSpacing(multiplier: Float, locale: Locale = Locale.US): String {
    val nf = NumberFormat.getNumberInstance(locale).apply {
        isGroupingUsed = false
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }
    val unit = if (locale.language.equals("fa", ignoreCase = true)) "×" else "x"
    return "${nf.format(multiplier.toDouble())}$unit"
}

fun formatFileSize(bytes: Long, isPersian: Boolean = false, locale: Locale = Locale.US): String {
    val kbUnit = if (isPersian) "کیلوبایت" else "KB"
    val mbUnit = if (isPersian) "مگابایت" else "MB"
    val nfInt = NumberFormat.getIntegerInstance(locale)
    if (bytes <= 0L) return "${nfInt.format(0)} $kbUnit"
    val kb = bytes / 1024.0
    if (kb < 1024.0) {
        return "${nfInt.format(kb.roundToLong())} $kbUnit"
    }
    val nfDecimal = NumberFormat.getNumberInstance(locale).apply {
        minimumFractionDigits = 1
        maximumFractionDigits = 1
    }
    return "${nfDecimal.format(kb / 1024.0)} $mbUnit"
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

fun estimateReadingDurationMs(
    wordCount: Int,
    audioDurationMs: Long,
    hasAudio: Boolean,
    playbackSpeed: Float
): Long {
    val safeSpeed = playbackSpeed.coerceIn(0.5f, 2.0f).toDouble()
    if (hasAudio && audioDurationMs > 0L) {
        return (audioDurationMs.toDouble() / safeSpeed).roundToLong().coerceAtLeast(1_000L)
    }
    if (wordCount <= 0) return 0L
    val baseMinutes = wordCount.toDouble() / (200.0 * safeSpeed)
    return (baseMinutes * 60_000.0).roundToLong().coerceAtLeast(1_000L)
}

fun formatSyncOffsetSeconds(offsetMs: Long, locale: Locale = Locale.US): String {
    val roundedTenths = (offsetMs / 100.0).roundToLong()
    val absSeconds = kotlin.math.abs(roundedTenths) / 10.0
    val nf = NumberFormat.getNumberInstance(locale).apply {
        isGroupingUsed = false
        minimumFractionDigits = 1
        maximumFractionDigits = 1
    }
    val sign = when {
        roundedTenths > 0L -> "+"
        roundedTenths < 0L -> "-"
        else -> ""
    }
    val unit = if (locale.language.equals("fa", ignoreCase = true)) " ث" else "s"
    return "$sign${nf.format(absSeconds)}$unit"
}

