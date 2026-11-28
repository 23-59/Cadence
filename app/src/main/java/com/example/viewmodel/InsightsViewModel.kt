package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.BookEntity
import com.example.data.local.BookSourceType
import com.example.data.local.ReadingSessionEntity
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.CadenceRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

data class DailyReadingStat(
    val dayLabel: String,
    val dayKey: Long,
    val durationMs: Long,
    val wordsProcessed: Int,
    val isToday: Boolean
)

data class BookInsightSummary(
    val bookId: Long,
    val title: String,
    val accentColorHex: Long,
    val isAudio: Boolean,
    val totalTimeMs: Long,
    val wordsProcessed: Int,
    val averageWpm: Int,
    val progressFraction: Float,
    val sessionCount: Int
)

data class ReadingInsightsSummary(
    val totalTimeMs: Long = 0L,
    val totalWordsProcessed: Int = 0,
    val averageWpm: Int = 0,
    val audioTimeMs: Long = 0L,
    val audioWordsProcessed: Int = 0,
    val silentTimeMs: Long = 0L,
    val silentWordsProcessed: Int = 0,
    val sessionCount: Int = 0,
    val activeBookCount: Int = 0
)

data class InsightsAvailabilityState(
    val isAvailable: Boolean = false,
    val remainingMs: Long = UserPreferences.INSIGHTS_UNLOCK_DELAY_MS,
    val unlockAtMs: Long = 0L,
    val progressFraction: Float = 0f
)

data class InsightsUiState(
    val availability: InsightsAvailabilityState = InsightsAvailabilityState(),
    val summary: ReadingInsightsSummary = ReadingInsightsSummary(),
    val dailyActivity: List<DailyReadingStat> = emptyList(),
    val bookBreakdowns: List<BookInsightSummary> = emptyList(),
    val recentSessions: List<ReadingSessionEntity> = emptyList()
)

fun computeInsightsAvailability(
    firstTrackedAtMs: Long,
    sessions: List<ReadingSessionEntity>,
    nowMs: Long = System.currentTimeMillis()
): InsightsAvailabilityState {
    val earliestSessionMs = sessions
        .mapNotNull { it.startedAt.takeIf { ts -> ts > 0L } }
        .minOrNull()
    val baselineMs = when {
        firstTrackedAtMs > 0L && earliestSessionMs != null -> minOf(firstTrackedAtMs, earliestSessionMs)
        firstTrackedAtMs > 0L -> firstTrackedAtMs
        earliestSessionMs != null -> earliestSessionMs
        else -> nowMs
    }
    val unlockDelay = UserPreferences.INSIGHTS_UNLOCK_DELAY_MS
    val unlockAtMs = baselineMs + unlockDelay
    val remainingMs = (unlockAtMs - nowMs).coerceAtLeast(0L)
    val elapsedMs = (nowMs - baselineMs).coerceIn(0L, unlockDelay)
    val progress = (elapsedMs.toFloat() / unlockDelay.toFloat()).coerceIn(0f, 1f)
    return InsightsAvailabilityState(
        isAvailable = remainingMs == 0L,
        remainingMs = remainingMs,
        unlockAtMs = unlockAtMs,
        progressFraction = progress
    )
}

fun computeReadingInsightsSummary(
    sessions: List<ReadingSessionEntity>,
    books: List<BookEntity>
): ReadingInsightsSummary {
    val totalTimeMs = sessions.sumOf { it.durationMs.coerceAtLeast(0L) }
    val totalWords = sessions.sumOf { it.wordsProcessed.coerceAtLeast(0) }
    val audioSessions = sessions.filter { it.isAudioSession }
    val silentSessions = sessions.filterNot { it.isAudioSession }

    val averageWpm = computeAverageWpm(totalTimeMs, totalWords)
    val userBooks = books.filter { it.sourceType != BookSourceType.STARTER }

    return ReadingInsightsSummary(
        totalTimeMs = totalTimeMs,
        totalWordsProcessed = totalWords,
        averageWpm = averageWpm,
        audioTimeMs = audioSessions.sumOf { it.durationMs.coerceAtLeast(0L) },
        audioWordsProcessed = audioSessions.sumOf { it.wordsProcessed.coerceAtLeast(0) },
        silentTimeMs = silentSessions.sumOf { it.durationMs.coerceAtLeast(0L) },
        silentWordsProcessed = silentSessions.sumOf { it.wordsProcessed.coerceAtLeast(0) },
        sessionCount = sessions.size,
        activeBookCount = userBooks.size
    )
}

fun computeAverageWpm(durationMs: Long, wordsProcessed: Int): Int {
    if (durationMs < 5_000L || wordsProcessed <= 0) return 0
    val minutes = durationMs.toDouble() / 60_000.0
    if (minutes <= 0.0) return 0
    return (wordsProcessed / minutes).roundToInt().coerceIn(1, 999)
}

fun buildLast7DaysStats(sessions: List<ReadingSessionEntity>): List<DailyReadingStat> {
    val dayFmt = SimpleDateFormat("EEE", Locale.getDefault())
    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val todayStart = cal.timeInMillis
    val dayMs = 86_400_000L

    return (6 downTo 0).map { daysAgo ->
        val start = todayStart - daysAgo * dayMs
        val end = start + dayMs
        val daySessions = sessions.filter { it.endedAt in start until end }
        cal.timeInMillis = start
        DailyReadingStat(
            dayLabel = if (daysAgo == 0) "" else dayFmt.format(cal.time),
            dayKey = start,
            durationMs = daySessions.sumOf { it.durationMs.coerceAtLeast(0L) },
            wordsProcessed = daySessions.sumOf { it.wordsProcessed.coerceAtLeast(0) },
            isToday = daysAgo == 0
        )
    }
}

class InsightsViewModel(
    private val repository: CadenceRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val clockTickFlow: Flow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(30_000L)
        }
    }

    init {
        viewModelScope.launch {
            preferencesRepository.ensureInsightsTrackingStartRecorded()
        }
    }

    val uiState: StateFlow<InsightsUiState> = combine(
        repository.allReadingSessions,
        repository.allBooks,
        preferencesRepository.preferencesFlow,
        clockTickFlow
    ) { sessions, books, prefs, nowMs ->
        val availability = computeInsightsAvailability(
            firstTrackedAtMs = prefs.insightsFirstTrackedAtMs,
            sessions = sessions,
            nowMs = nowMs
        )
        val summary = computeReadingInsightsSummary(sessions, books)
        val daily = buildLast7DaysStats(sessions)
        val bookMap = books.associateBy { it.id }

        val breakdowns = sessions
            .groupBy { it.bookId }
            .map { (bookId, bookSessions) ->
                val book = bookMap[bookId]
                val totalTime = bookSessions.sumOf { it.durationMs.coerceAtLeast(0L) }
                val totalWords = bookSessions.sumOf { it.wordsProcessed.coerceAtLeast(0) }
                val sample = bookSessions.first()
                BookInsightSummary(
                    bookId = bookId,
                    title = book?.title ?: sample.bookTitle,
                    accentColorHex = book?.accentColorHex ?: sample.bookAccentHex,
                    isAudio = book?.hasAudio ?: sample.isAudioSession,
                    totalTimeMs = totalTime,
                    wordsProcessed = totalWords,
                    averageWpm = computeAverageWpm(totalTime, totalWords),
                    progressFraction = book?.progressFraction ?: 0f,
                    sessionCount = bookSessions.size
                )
            }
            .sortedByDescending { it.totalTimeMs }

        InsightsUiState(
            availability = availability,
            summary = summary,
            dailyActivity = daily,
            bookBreakdowns = breakdowns,
            recentSessions = sessions.take(20)
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = InsightsUiState()
    )

    fun clearAllInsights() {
        viewModelScope.launch {
            repository.clearReadingSessions()
        }
    }
}
