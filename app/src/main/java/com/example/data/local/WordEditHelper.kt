package com.example.data.local

import kotlin.math.roundToLong

object WordEditHelper {

    fun applyEditedRange(
        allWords: List<SyncedWordEntity>,
        startWordIndex: Int,
        endWordIndex: Int,
        editedText: String
    ): List<SyncedWordEntity>? {
        if (allWords.isEmpty()) return null
        val newTokens = editedText.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
        if (newTokens.isEmpty()) return null

        val safeStart = startWordIndex.coerceIn(0, allWords.lastIndex)
        val safeEnd = endWordIndex.coerceIn(safeStart, allWords.lastIndex)
        val slice = allWords.subList(safeStart, safeEnd + 1)

        val result = ArrayList<SyncedWordEntity>(allWords.size - slice.size + newTokens.size)
        for (i in 0 until safeStart) {
            result.add(allWords[i])
        }

        if (newTokens.size == slice.size) {
            for (i in slice.indices) {
                result.add(slice[i].copy(text = newTokens[i]))
            }
        } else {
            val template = slice.first()
            val spanStart = template.startMs.coerceAtLeast(0L)
            val rawSpanEnd = slice.last().endMs.coerceAtLeast(spanStart + 1L)
            val hasTiming = rawSpanEnd > 0L && (slice.last().endMs > spanStart || slice.first().startMs > 0L)
            val spanMs = (rawSpanEnd - spanStart).coerceAtLeast(newTokens.size.toLong())
            val totalWeight = newTokens
                .sumOf { it.length.coerceAtLeast(2) }
                .toDouble()
                .coerceAtLeast(1.0)

            var cursor = spanStart.toDouble()
            var prevStart = spanStart - 1L
            for (idx in newTokens.indices) {
                val token = newTokens[idx]
                if (!hasTiming) {
                    result.add(
                        SyncedWordEntity(
                            bookId = template.bookId,
                            wordIndex = safeStart + idx,
                            paragraphIndex = template.paragraphIndex,
                            text = token,
                            startMs = 0L,
                            endMs = 0L,
                            speakerLabel = template.speakerLabel
                        )
                    )
                } else {
                    val weight = token.length.coerceAtLeast(2) / totalWeight
                    val rawStart = cursor.roundToLong().coerceAtLeast(spanStart)
                    val isLast = idx == newTokens.lastIndex
                    val nextCursor = cursor + weight * spanMs
                    cursor = nextCursor
                    val s = if (idx == 0) spanStart else maxOf(rawStart, prevStart + 1L).coerceAtMost(rawSpanEnd - 1L)
                    val e = if (isLast) {
                        maxOf(rawSpanEnd, s + 1L)
                    } else {
                        nextCursor.roundToLong().coerceIn(s + 1L, rawSpanEnd)
                    }
                    prevStart = s
                    result.add(
                        SyncedWordEntity(
                            bookId = template.bookId,
                            wordIndex = safeStart + idx,
                            paragraphIndex = template.paragraphIndex,
                            text = token,
                            startMs = s,
                            endMs = e,
                            speakerLabel = template.speakerLabel
                        )
                    )
                }
            }
        }

        for (i in (safeEnd + 1) until allWords.size) {
            result.add(allWords[i])
        }

        return result.mapIndexed { idx, entity ->
            if (entity.wordIndex == idx) entity else entity.copy(wordIndex = idx)
        }
    }
}
