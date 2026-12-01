package com.example.network

import com.example.data.local.SyncedWordEntity
import kotlin.math.abs
import kotlin.math.max

/**
 * Monotonic dynamic-programming token aligner used as a self-healing fallback when
 * forced index-based alignment for user text/PDF has low coverage or drifts out of phase.
 * Matches spoken timestamped transcript tokens onto the exact candidate slice of user words.
 */
internal object WordSequenceAligner {

    fun alignTranscriptToTargetWords(
        spokenWords: List<SyncedWordEntity>,
        targetWords: List<SyncedWordEntity>,
        chunkStartMs: Long
    ): Map<Int, Pair<Long, Long>> {
        if (spokenWords.isEmpty() || targetWords.isEmpty()) return emptyMap()

        val n = spokenWords.size
        val m = targetWords.size
        val spokenNorm = spokenWords.map { normalizeToken(it.text) }
        val targetNorm = targetWords.map { normalizeToken(it.text) }

        val stride = m + 1
        val dp = IntArray((n + 1) * stride)
        val choice = ByteArray((n + 1) * stride) // 1 = match/sub, 2 = skip spoken (up), 3 = skip target (left)

        for (i in 1..n) {
            dp[i * stride] = -i
            choice[i * stride] = 2
        }
        for (j in 1..m) {
            // Allow skipping leading target words cheaply (e.g., overlap seam or unread header)
            dp[j] = 0
            choice[j] = 3
        }

        for (i in 1..n) {
            val sTok = spokenNorm[i - 1]
            val rowOffset = i * stride
            val prevRowOffset = (i - 1) * stride
            for (j in 1..m) {
                val tTok = targetNorm[j - 1]
                val matchScore = scoreTokens(sTok, tTok)
                val diag = dp[prevRowOffset + (j - 1)] + matchScore
                val skipSpoken = dp[prevRowOffset + j] - 1
                val skipTarget = dp[rowOffset + (j - 1)] - 1

                if (diag >= skipSpoken && diag >= skipTarget) {
                    dp[rowOffset + j] = diag
                    choice[rowOffset + j] = 1
                } else if (skipSpoken >= skipTarget) {
                    dp[rowOffset + j] = skipSpoken
                    choice[rowOffset + j] = 2
                } else {
                    dp[rowOffset + j] = skipTarget
                    choice[rowOffset + j] = 3
                }
            }
        }

        // Allow trailing target words past the end of the chunk to remain unpenalized
        var bestJ = m
        var bestScore = Int.MIN_VALUE
        val lastRowOffset = n * stride
        for (j in 1..m) {
            if (dp[lastRowOffset + j] >= bestScore) {
                bestScore = dp[lastRowOffset + j]
                bestJ = j
            }
        }
        if (bestScore <= 0) return emptyMap()

        val timings = linkedMapOf<Int, Pair<Long, Long>>()
        var i = n
        var j = bestJ
        val pairs = mutableListOf<Pair<Int, SyncedWordEntity>>()

        while (i > 0 && j > 0) {
            when (choice[i * stride + j].toInt()) {
                1 -> {
                    val score = scoreTokens(spokenNorm[i - 1], targetNorm[j - 1])
                    if (score > 0) {
                        pairs.add(targetWords[j - 1].wordIndex to spokenWords[i - 1])
                    }
                    i--
                    j--
                }
                2 -> i--
                else -> j--
            }
        }

        pairs.asReversed().forEach { (targetWordIdx, spoken) ->
            val absStart = (chunkStartMs + spoken.startMs).coerceAtLeast(0L)
            val absEnd = (chunkStartMs + spoken.endMs).coerceAtLeast(absStart + 25L)
            timings[targetWordIdx] = absStart to absEnd
        }
        return timings
    }

    internal fun normalizeToken(raw: String): String {
        if (raw.isBlank()) return ""
        val sb = StringBuilder(raw.length)
        for (ch in raw.lowercase()) {
            when (ch) {
                '\u200C', '\u200D', '\u0640' -> Unit
                in '\u064B'..'\u065F', '\u0670' -> Unit
                'ي', 'ى', 'ئ' -> sb.append('ی')
                'ك' -> sb.append('ک')
                'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
                'ة', 'ۀ' -> sb.append('ه')
                else -> if (ch.isLetterOrDigit()) sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun scoreTokens(a: String, b: String): Int {
        if (a.isEmpty() || b.isEmpty()) return -2
        if (a == b) return 4
        val maxLen = max(a.length, b.length)
        if (abs(a.length - b.length) > maxOf(2, maxLen / 2)) return -3
        val dist = editDistance(a, b)
        val sim = 1.0 - dist.toDouble() / maxLen.toDouble()
        return when {
            sim >= 0.78 -> 3
            sim >= 0.62 && maxLen >= 4 -> 2
            else -> -3
        }
    }

    private fun editDistance(a: String, b: String): Int {
        val m = b.length
        var prev = IntArray(m + 1) { it }
        var cur = IntArray(m + 1)
        for (i in a.indices) {
            cur[0] = i + 1
            for (j in b.indices) {
                val cost = if (a[i] == b[j]) 0 else 1
                cur[j + 1] = minOf(
                    cur[j] + 1,
                    prev[j + 1] + 1,
                    prev[j] + cost
                )
            }
            val tmp = prev
            prev = cur
            cur = tmp
        }
        return prev[m]
    }
}
