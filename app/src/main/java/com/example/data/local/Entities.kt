package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object BookSourceType {
    const val STARTER = "STARTER"
    const val DEMO_GUIDE = "DEMO_GUIDE"
    const val TEXT_ONLY = "TEXT_ONLY"
    const val AI_TRANSCRIBED = "AI_TRANSCRIBED"
    const val TEXT_AUDIO_SYNC = "TEXT_AUDIO_SYNC"
}

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val author: String,
    val subtitle: String = "",
    val coverDrawableName: String? = null,
    val customCoverPath: String? = null,
    val accentColorHex: Long = 0xFFF05A28,
    val secondaryColorHex: Long = 0xFFFFB347,
    val audioFilePath: String? = null,
    val sourceType: String = BookSourceType.TEXT_ONLY,
    val durationMs: Long = 0L,
    val lastPositionMs: Long = 0L,
    val lastWordIndex: Int = 0,
    val lastReadAt: Long = 0L,
    val wordCount: Int = 0,
    val syncOffsetMs: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
) {
    val hasAudio: Boolean
        get() = !audioFilePath.isNullOrBlank()

    val isTtsDisabled: Boolean
        get() = sourceType == BookSourceType.AI_TRANSCRIBED ||
            sourceType == BookSourceType.TEXT_AUDIO_SYNC

    val progressFraction: Float
        get() = when {
            wordCount > 1 -> (lastWordIndex.toFloat() / (wordCount - 1).toFloat()).coerceIn(0f, 1f)
            durationMs > 0L -> (lastPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }
}

@Entity(
    tableName = "synced_words",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["bookId", "wordIndex"], unique = true),
        Index(value = ["bookId", "paragraphIndex"])
    ]
)
data class SyncedWordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val bookId: Long,
    val wordIndex: Int,
    val paragraphIndex: Int,
    val text: String,
    val startMs: Long,
    val endMs: Long,
    val speakerLabel: String? = null
)

@Entity(
    tableName = "saved_passages",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["bookId"])]
)
data class SavedPassageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val bookId: Long,
    val bookTitle: String,
    val bookAccentHex: Long,
    val wordIndex: Int,
    val timestampMs: Long,
    val excerptText: String,
    val note: String = "",
    val isBookmarkOnly: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "reading_sessions",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["bookId"]),
        Index(value = ["startedAt"])
    ]
)
data class ReadingSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val bookId: Long,
    val bookTitle: String,
    val bookAccentHex: Long,
    val isAudioSession: Boolean,
    val startedAt: Long,
    val endedAt: Long,
    val durationMs: Long,
    val wordsProcessed: Int,
    val startWordIndex: Int,
    val endWordIndex: Int
)
