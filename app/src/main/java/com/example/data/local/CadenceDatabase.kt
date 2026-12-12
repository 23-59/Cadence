package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        BookEntity::class,
        SyncedWordEntity::class,
        SavedPassageEntity::class,
        ReadingSessionEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class CadenceDatabase : RoomDatabase() {
    abstract fun cadenceDao(): CadenceDao

    companion object {
        @Volatile
        private var INSTANCE: CadenceDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE books ADD COLUMN lastReadAt INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `reading_sessions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `bookId` INTEGER NOT NULL,
                        `bookTitle` TEXT NOT NULL,
                        `bookAccentHex` INTEGER NOT NULL,
                        `isAudioSession` INTEGER NOT NULL,
                        `startedAt` INTEGER NOT NULL,
                        `endedAt` INTEGER NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `wordsProcessed` INTEGER NOT NULL,
                        `startWordIndex` INTEGER NOT NULL,
                        `endWordIndex` INTEGER NOT NULL,
                        FOREIGN KEY(`bookId`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reading_sessions_bookId` ON `reading_sessions` (`bookId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reading_sessions_startedAt` ON `reading_sessions` (`startedAt`)")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE books ADD COLUMN syncOffsetMs INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE synced_words ADD COLUMN speakerLabel TEXT")
            }
        }

        fun getInstance(context: Context): CadenceDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CadenceDatabase::class.java,
                    "cadence_library.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

object TextWordTokenizer {

    fun tokenizePlainText(rawText: String): List<SyncedWordEntity> {
        val normalized = rawText.replace("\r\n", "\n").replace("\r", "\n").trim()
        if (normalized.isEmpty()) return emptyList()

        val paragraphs = normalized
            .split(Regex("\\n\\s*\\n+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val effectiveParagraphs = if (paragraphs.size == 1 && normalized.contains('\n')) {
            normalized.lines().map { it.trim() }.filter { it.isNotEmpty() }
        } else {
            paragraphs
        }

        val result = mutableListOf<SyncedWordEntity>()
        var wordIdx = 0

        effectiveParagraphs.forEachIndexed { pIdx, paragraph ->
            val tokens = paragraph.split(Regex("\\s+")).filter { it.isNotEmpty() }
            tokens.forEach { token ->
                result.add(
                    SyncedWordEntity(
                        bookId = 0L,
                        wordIndex = wordIdx++,
                        paragraphIndex = pIdx,
                        text = token,
                        startMs = 0L,
                        endMs = 0L
                    )
                )
            }
        }
        return result
    }
}
