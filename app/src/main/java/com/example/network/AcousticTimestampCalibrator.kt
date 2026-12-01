package com.example.network

import com.example.data.local.SyncedWordEntity
import kotlin.math.abs
import kotlin.math.roundToLong

data class SpeechInterval(
    val startMs: Long,
    val endMs: Long
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
}

data class ChunkSpeechProfile(
    val speechStartMs: Long,
    val speechEndMs: Long,
    val voicedIntervals: List<SpeechInterval>,
    val silenceGaps: List<SpeechInterval>
)

/**
 * Calibrates LLM-predicted word timestamps inside an audio chunk against the actual
 * on-device PCM speech envelope ([ChunkSpeechProfile]) so progressive lag, overshoot,
 * and drift into long silence valleys are corrected deterministically before merging.
 */
internal object AcousticTimestampCalibrator {

    fun buildSpeechProfileFromFrameRms(
        frameRmsValues: List<Double>,
        frameDurationMs: Long,
        chunkDurationMs: Long
    ): ChunkSpeechProfile? {
        if (frameRmsValues.isEmpty() || chunkDurationMs <= 0L || frameDurationMs <= 0L) {
            return null
        }

        val sorted = frameRmsValues.sorted()
        val p15Index = ((sorted.size - 1) * 0.15).toInt().coerceIn(0, sorted.lastIndex)
        val p75Index = ((sorted.size - 1) * 0.75).toInt().coerceIn(0, sorted.lastIndex)
        val noiseFloor = sorted[p15Index].coerceIn(25.0, 450.0)
        val highSpeechRef = sorted[p75Index].coerceAtLeast(noiseFloor * 1.5)
        val voicedThreshold = maxOf(150.0, noiseFloor * 2.5, highSpeechRef * 0.16)

        val rawIntervals = mutableListOf<SpeechInterval>()
        var openStart = -1L
        frameRmsValues.forEachIndexed { idx, rms ->
            val fStart = (idx * frameDurationMs).coerceAtMost(chunkDurationMs)
            val fEnd = ((idx + 1) * frameDurationMs).coerceAtMost(chunkDurationMs)
            if (rms >= voicedThreshold) {
                if (openStart < 0L) {
                    openStart = fStart
                }
            } else if (openStart >= 0L) {
                if (fStart > openStart) {
                    rawIntervals.add(SpeechInterval(openStart, fStart))
                }
                openStart = -1L
            }
            if (idx == frameRmsValues.lastIndex && openStart >= 0L && fEnd > openStart) {
                rawIntervals.add(SpeechInterval(openStart, fEnd))
            }
        }

        if (rawIntervals.isEmpty()) {
            return ChunkSpeechProfile(
                speechStartMs = 0L,
                speechEndMs = chunkDurationMs,
                voicedIntervals = emptyList(),
                silenceGaps = emptyList()
            )
        }

        // Bridge short plosive / intra-word gaps (<= 260ms)
        val mergedIntervals = mutableListOf<SpeechInterval>()
        for (interval in rawIntervals) {
            val prev = mergedIntervals.lastOrNull()
            if (prev != null && interval.startMs - prev.endMs <= 260L) {
                mergedIntervals[mergedIntervals.lastIndex] = prev.copy(endMs = interval.endMs)
            } else {
                mergedIntervals.add(interval)
            }
        }

        // Drop tiny isolated micro-clicks (< 60ms) unless that leaves nothing
        val significant = mergedIntervals.filter { it.durationMs >= 60L }
            .ifEmpty { mergedIntervals }

        val silenceGaps = mutableListOf<SpeechInterval>()
        for (i in 0 until significant.lastIndex) {
            val gapStart = significant[i].endMs
            val gapEnd = significant[i + 1].startMs
            if (gapEnd - gapStart >= 360L) {
                silenceGaps.add(SpeechInterval(gapStart, gapEnd))
            }
        }

        return ChunkSpeechProfile(
            speechStartMs = significant.first().startMs.coerceIn(0L, chunkDurationMs),
            speechEndMs = significant.last().endMs.coerceIn(significant.first().startMs + 1L, chunkDurationMs),
            voicedIntervals = significant,
            silenceGaps = silenceGaps
        )
    }

    fun calibrateChunkWords(
        words: List<SyncedWordEntity>,
        chunkDurationMs: Long,
        profile: ChunkSpeechProfile?
    ): List<SyncedWordEntity> {
        if (words.isEmpty() || chunkDurationMs <= 0L) return words
        if (profile == null || profile.voicedIntervals.isEmpty()) {
            return enforceMonotonicChunkBounds(words, chunkDurationMs)
        }

        val totalVoicedMs = profile.voicedIntervals.sumOf { it.durationMs }
        if (totalVoicedMs < 400L) {
            return enforceMonotonicChunkBounds(words, chunkDurationMs)
        }

        val ordered = words.sortedBy { it.wordIndex }
        val predStart = ordered.first().startMs.coerceAtLeast(0L)
        val predEnd = ordered.last().endMs.coerceAtLeast(predStart + ordered.size * 25L)
        val predSpan = (predEnd - predStart).coerceAtLeast(1L)

        val acousticStart = profile.speechStartMs.coerceIn(0L, chunkDurationMs)
        val acousticEnd = profile.speechEndMs.coerceIn(acousticStart + 1L, chunkDurationMs)
        val acousticSpan = (acousticEnd - acousticStart).coerceAtLeast(1L)

        // Only adjust start/end boundaries when prediction clearly overshoots or lags the real
        // active-speech envelope so already accurate timestamps remain untouched.
        val shouldPullStartEarlier = predStart > acousticStart + 650L && ordered.size >= 4
        val shouldPushStartOutOfSilence = predStart + 350L < acousticStart
        val targetStart = when {
            shouldPushStartOutOfSilence -> acousticStart
            shouldPullStartEarlier -> acousticStart + 120L
            else -> predStart.coerceIn(0L, chunkDurationMs)
        }

        val shouldPullEndEarlier = predEnd > acousticEnd + 320L || predEnd > chunkDurationMs
        val shouldExtendEnd = predEnd + 1_100L < acousticEnd && ordered.size >= 6 &&
            predSpan.toDouble() / acousticSpan.toDouble() < 0.85
        val targetEnd = when {
            shouldPullEndEarlier -> acousticEnd
            shouldExtendEnd -> acousticEnd - 80L
            else -> predEnd.coerceIn(targetStart + ordered.size * 25L, chunkDurationMs + 100L)
                .coerceAtMost(chunkDurationMs)
        }.coerceAtLeast(targetStart + 50L)

        // Collect piecewise monotonic anchors from interior silence gaps when predicted gaps
        // correspond clearly to real acoustic silence valleys.
        val anchorPairs = mutableListOf<Pair<Long, Long>>()
        anchorPairs.add(predStart to targetStart)

        if (ordered.size >= 10 && profile.silenceGaps.isNotEmpty()) {
            val scaleApprox = (targetEnd - targetStart).toDouble() / predSpan.toDouble()
            val candidateWordGaps = (0 until ordered.lastIndex)
                .map { idx ->
                    val leftEnd = ordered[idx].endMs
                    val rightStart = ordered[idx + 1].startMs
                    val midPred = (leftEnd + rightStart) / 2L
                    Triple(idx, rightStart - leftEnd, midPred)
                }
                .filter { it.second >= 280L }
                .sortedByDescending { it.second }

            var minAllowedPredAnchor = predStart + 500L
            var minAllowedAcousticAnchor = targetStart + 500L

            for (gap in profile.silenceGaps.filter { it.durationMs >= 480L }) {
                val acousticMid = (gap.startMs + gap.endMs) / 2L
                if (acousticMid <= minAllowedAcousticAnchor || acousticMid >= targetEnd - 500L) {
                    continue
                }
                val bestPredGap = candidateWordGaps.minByOrNull { (_, _, predMid) ->
                    val approxMapped = targetStart + ((predMid - predStart) * scaleApprox).roundToLong()
                    abs(approxMapped - acousticMid)
                } ?: continue

                val predMid = bestPredGap.third
                val approxMapped = targetStart + ((predMid - predStart) * scaleApprox).roundToLong()
                if (predMid > minAllowedPredAnchor &&
                    predMid < predEnd - 500L &&
                    abs(approxMapped - acousticMid) <= 2_800L
                ) {
                    anchorPairs.add(predMid to acousticMid)
                    minAllowedPredAnchor = predMid + 400L
                    minAllowedAcousticAnchor = acousticMid + 400L
                }
            }
        }

        anchorPairs.add(predEnd to targetEnd)
        val monotonicAnchors = anchorPairs
            .distinctBy { it.first }
            .sortedBy { it.first }

        fun mapTimestamp(rawMs: Long): Long {
            if (monotonicAnchors.size < 2) return rawMs
            if (rawMs <= monotonicAnchors.first().first) {
                return monotonicAnchors.first().second
            }
            if (rawMs >= monotonicAnchors.last().first) {
                return monotonicAnchors.last().second
            }
            for (i in 0 until monotonicAnchors.lastIndex) {
                val (p0, a0) = monotonicAnchors[i]
                val (p1, a1) = monotonicAnchors[i + 1]
                if (rawMs in p0..p1) {
                    val denom = (p1 - p0).coerceAtLeast(1L).toDouble()
                    val t = (rawMs - p0).toDouble() / denom
                    return (a0 + t * (a1 - a0)).roundToLong()
                }
            }
            return rawMs
        }

        val mapped = ordered.map { word ->
            val mappedStart = mapTimestamp(word.startMs)
            val mappedEnd = mapTimestamp(word.endMs).coerceAtLeast(mappedStart + 25L)
            val nudged = nudgeOutOfDeepSilence(
                startMs = mappedStart,
                endMs = mappedEnd,
                profile = profile,
                chunkDurationMs = chunkDurationMs
            )
            word.copy(startMs = nudged.first, endMs = nudged.second)
        }

        return enforceMonotonicChunkBounds(mapped, chunkDurationMs)
    }

    fun calibrateSparseTimings(
        timings: Map<Int, Pair<Long, Long>>,
        chunkDurationMs: Long,
        profile: ChunkSpeechProfile?
    ): Map<Int, Pair<Long, Long>> {
        if (timings.isEmpty()) return timings
        val synthetic = timings.entries
            .sortedBy { it.key }
            .map { (idx, span) ->
                SyncedWordEntity(
                    bookId = 0L,
                    wordIndex = idx,
                    paragraphIndex = 0,
                    text = "w$idx",
                    startMs = span.first,
                    endMs = span.second
                )
            }
        val calibrated = calibrateChunkWords(synthetic, chunkDurationMs, profile)
        return calibrated.associate { it.wordIndex to (it.startMs to it.endMs) }
    }

    private fun nudgeOutOfDeepSilence(
        startMs: Long,
        endMs: Long,
        profile: ChunkSpeechProfile,
        chunkDurationMs: Long
    ): Pair<Long, Long> {
        val mid = (startMs + endMs) / 2L
        val dur = (endMs - startMs).coerceAtLeast(25L)
        val enclosingGap = profile.silenceGaps.firstOrNull { gap ->
            mid > gap.startMs + 160L && mid < gap.endMs - 160L
        } ?: return startMs to endMs

        val distToLeft = mid - enclosingGap.startMs
        val distToRight = enclosingGap.endMs - mid
        val shiftedStart = if (distToLeft <= distToRight) {
            (enclosingGap.startMs - dur).coerceAtLeast(0L)
        } else {
            enclosingGap.endMs.coerceAtMost((chunkDurationMs - dur).coerceAtLeast(0L))
        }
        return shiftedStart to (shiftedStart + dur).coerceAtMost(chunkDurationMs)
    }

    private fun enforceMonotonicChunkBounds(
        words: List<SyncedWordEntity>,
        chunkDurationMs: Long
    ): List<SyncedWordEntity> {
        if (words.isEmpty()) return emptyList()
        val maxEnd = words.maxOf { it.endMs }
        val scale = if (chunkDurationMs > 0L && maxEnd > chunkDurationMs) {
            chunkDurationMs.toDouble() / maxEnd.toDouble()
        } else {
            1.0
        }

        val out = ArrayList<SyncedWordEntity>(words.size)
        var prevStart = -1L
        for (i in words.indices) {
            val w = words[i]
            val scaledStart = (w.startMs * scale).roundToLong().coerceAtLeast(0L)
            var s = if (i == 0) scaledStart else maxOf(scaledStart, prevStart + 1L)
            val scaledEnd = (w.endMs * scale).roundToLong()
            var e = maxOf(scaledEnd, s + 25L)
            if (chunkDurationMs > 0L) {
                val maxStart = (chunkDurationMs - 25L).coerceAtLeast(0L)
                if (i == 0 || prevStart + 1L <= maxStart) {
                    s = s.coerceAtMost(maxStart)
                }
                e = e.coerceAtMost(maxOf(chunkDurationMs, s + 25L)).coerceAtLeast(s + 25L)
            }
            prevStart = s
            out.add(w.copy(startMs = s, endMs = e))
        }

        for (i in 0 until out.lastIndex) {
            val cur = out[i]
            val next = out[i + 1]
            if (cur.endMs > next.startMs && next.startMs > cur.startMs) {
                out[i] = cur.copy(endMs = next.startMs.coerceAtLeast(cur.startMs + 1L))
            }
        }
        return out
    }
}
