package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CadenceDao {
    @Query("SELECT * FROM books ORDER BY lastReadAt DESC, (lastWordIndex > 0 OR lastPositionMs > 0) DESC, createdAt DESC")
    fun observeAllBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE id = :bookId LIMIT 1")
    fun observeBook(bookId: Long): Flow<BookEntity?>

    @Query("SELECT * FROM books WHERE id = :bookId LIMIT 1")
    suspend fun getBookById(bookId: Long): BookEntity?

    @Query("SELECT COUNT(*) FROM books")
    suspend fun getBookCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBook(book: BookEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWords(words: List<SyncedWordEntity>)

    @Transaction
    suspend fun insertBookWithWords(book: BookEntity, words: List<SyncedWordEntity>): Long {
        val bookId = insertBook(book)
        if (words.isNotEmpty()) {
            insertWords(words.map { it.copy(bookId = bookId) })
        }
        return bookId
    }

    @Query(
        "UPDATE books SET lastPositionMs = :positionMs, lastWordIndex = :wordIndex, lastReadAt = :readAt WHERE id = :bookId"
    )
    suspend fun updateReadingProgress(
        bookId: Long,
        positionMs: Long,
        wordIndex: Int,
        readAt: Long = System.currentTimeMillis()
    )

    @Query(
        "UPDATE books SET lastWordIndex = :wordIndex, lastReadAt = :readAt WHERE id = :bookId"
    )
    suspend fun updateReadingWordIndex(
        bookId: Long,
        wordIndex: Int,
        readAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE books SET lastReadAt = :readAt WHERE id = :bookId")
    suspend fun touchBookLastReadAt(
        bookId: Long,
        readAt: Long = System.currentTimeMillis()
    )

    @Query(
        """
        UPDATE books
        SET audioFilePath = :audioFilePath,
            sourceType = :sourceType,
            subtitle = :subtitle,
            durationMs = :durationMs,
            wordCount = :wordCount,
            lastPositionMs = 0,
            lastWordIndex = 0,
            syncOffsetMs = 0
        WHERE id = :bookId
        """
    )
    suspend fun updateBookAudioMetadata(
        bookId: Long,
        audioFilePath: String,
        sourceType: String,
        subtitle: String,
        durationMs: Long,
        wordCount: Int
    )

    @Query("UPDATE books SET syncOffsetMs = :syncOffsetMs WHERE id = :bookId")
    suspend fun updateBookSyncOffset(bookId: Long, syncOffsetMs: Long)

    @Query("DELETE FROM synced_words WHERE bookId = :bookId")
    suspend fun deleteWordsForBook(bookId: Long)

    @Transaction
    suspend fun attachAudioAndReplaceWords(
        bookId: Long,
        audioFilePath: String,
        sourceType: String,
        subtitle: String,
        durationMs: Long,
        words: List<SyncedWordEntity>
    ) {
        deleteWordsForBook(bookId)
        if (words.isNotEmpty()) {
            insertWords(words.map { it.copy(id = 0L, bookId = bookId) })
        }
        updateBookAudioMetadata(
            bookId = bookId,
            audioFilePath = audioFilePath,
            sourceType = sourceType,
            subtitle = subtitle,
            durationMs = durationMs,
            wordCount = words.size
        )
    }

    @Query("SELECT * FROM books WHERE sourceType = 'DEMO_GUIDE' LIMIT 1")
    suspend fun getDemoGuideBook(): BookEntity?

    @Query(
        """
        UPDATE books
        SET title = :title,
            author = :author,
            subtitle = :subtitle,
            wordCount = :wordCount,
            lastWordIndex = :lastWordIndex
        WHERE id = :bookId
        """
    )
    suspend fun updateBookMetadataAndWordCount(
        bookId: Long,
        title: String,
        author: String,
        subtitle: String,
        wordCount: Int,
        lastWordIndex: Int
    )

    @Transaction
    suspend fun updateDemoGuideBookContent(
        bookId: Long,
        title: String,
        author: String,
        subtitle: String,
        lastWordIndex: Int,
        words: List<SyncedWordEntity>
    ) {
        deleteWordsForBook(bookId)
        if (words.isNotEmpty()) {
            insertWords(words.map { it.copy(id = 0L, bookId = bookId) })
        }
        updateBookMetadataAndWordCount(
            bookId = bookId,
            title = title,
            author = author,
            subtitle = subtitle,
            wordCount = words.size,
            lastWordIndex = lastWordIndex
        )
    }

    @Query(
        """
        UPDATE books
        SET subtitle = :subtitle,
            wordCount = :wordCount,
            lastWordIndex = :lastWordIndex
        WHERE id = :bookId
        """
    )
    suspend fun updateBookWordCountAndPosition(
        bookId: Long,
        subtitle: String,
        wordCount: Int,
        lastWordIndex: Int
    )

    @Transaction
    suspend fun replaceBookWordsTransaction(
        bookId: Long,
        words: List<SyncedWordEntity>,
        lastWordIndex: Int,
        subtitle: String
    ) {
        deleteWordsForBook(bookId)
        if (words.isNotEmpty()) {
            insertWords(words.map { it.copy(id = 0L, bookId = bookId) })
        }
        updateBookWordCountAndPosition(
            bookId = bookId,
            subtitle = subtitle,
            wordCount = words.size,
            lastWordIndex = lastWordIndex
        )
    }

    @Query("DELETE FROM books WHERE sourceType = 'STARTER'")
    suspend fun deleteStarterBooks()

    @Query("DELETE FROM books WHERE id = :bookId")
    suspend fun deleteBookById(bookId: Long)

    @Query("SELECT * FROM synced_words WHERE bookId = :bookId ORDER BY wordIndex ASC")
    fun observeWordsForBook(bookId: Long): Flow<List<SyncedWordEntity>>

    @Query("SELECT * FROM synced_words WHERE bookId = :bookId ORDER BY wordIndex ASC")
    suspend fun getWordsForBook(bookId: Long): List<SyncedWordEntity>

    @Query("UPDATE synced_words SET speakerLabel = :newLabel WHERE bookId = :bookId AND speakerLabel = :oldLabel")
    suspend fun renameSpeakerLabel(bookId: Long, oldLabel: String, newLabel: String)

    @Query("SELECT * FROM saved_passages ORDER BY createdAt DESC")
    fun observeAllSavedPassages(): Flow<List<SavedPassageEntity>>

    @Query("SELECT * FROM saved_passages WHERE bookId = :bookId ORDER BY timestampMs ASC")
    fun observeSavedPassagesForBook(bookId: Long): Flow<List<SavedPassageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedPassage(passage: SavedPassageEntity): Long

    @Query("DELETE FROM saved_passages WHERE id = :passageId")
    suspend fun deleteSavedPassageById(passageId: Long)

    @Query("SELECT * FROM reading_sessions ORDER BY endedAt DESC")
    fun observeAllReadingSessions(): Flow<List<ReadingSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReadingSession(session: ReadingSessionEntity): Long

    @Query("DELETE FROM reading_sessions")
    suspend fun clearReadingSessions()
}
