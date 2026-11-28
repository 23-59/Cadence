package com.example.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import com.example.data.preferences.CadenceHapticMode

/**
 * Provides subtle, low-fatigue tactile micro-ticks synchronized with word-by-word
 * reading cadence using Android's native View haptic feedback constants (no extra permissions).
 */
object CadenceHaptics {

    private val CLAUSE_END_CHARS = charArrayOf(
        '.', '!', '?', ',', ';', ':', '—', '…',
        '؟', '،', '؛'
    )

    private val SENTENCE_END_CHARS = charArrayOf(
        '.', '!', '?', ';', ':', '—', '…',
        '؟', '؛'
    )

    fun minCadenceIntervalMs(playbackSpeed: Float): Long {
        val normalizedSpeed = playbackSpeed.coerceIn(0.5f, 2.0f)
        return (96f / normalizedSpeed).toLong().coerceIn(64L, 140L)
    }

    fun isClauseBoundary(wordText: String): Boolean {
        val cleaned = wordText.trim().trimEnd('"', '\'', '”', '’', ')', ']', '»', '}')
        val last = cleaned.lastOrNull() ?: return false
        return last in CLAUSE_END_CHARS
    }

    fun isSentenceBoundary(wordText: String): Boolean {
        val cleaned = wordText.trim().trimEnd('"', '\'', '”', '’', ')', ']', '»', '}')
        val last = cleaned.lastOrNull() ?: return false
        return last in SENTENCE_END_CHARS
    }

    fun performWordCadenceTick(
        view: View,
        wordText: String,
        isParagraphStart: Boolean,
        mode: CadenceHapticMode
    ): Boolean {
        when (mode) {
            CadenceHapticMode.OFF -> return false
            CadenceHapticMode.PHRASE_BEATS -> {
                if (!isParagraphStart && !isClauseBoundary(wordText)) return false
                return performAccentTick(view)
            }
            CadenceHapticMode.WORD_BY_WORD -> {
                return if (isParagraphStart || isSentenceBoundary(wordText)) {
                    performAccentTick(view)
                } else {
                    performSubtleWordTick(view)
                }
            }
        }
    }

    fun performSubtleWordTick(view: View): Boolean {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        return view.performHapticFeedback(constant)
    }

    fun performAccentTick(view: View): Boolean {
        val constant = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                HapticFeedbackConstants.SEGMENT_TICK
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 -> {
                HapticFeedbackConstants.TEXT_HANDLE_MOVE
            }
            else -> HapticFeedbackConstants.CLOCK_TICK
        }
        return view.performHapticFeedback(constant)
    }
}
