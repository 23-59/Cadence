package com.example.data.repository

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.R
import com.example.data.local.BookEntity
import com.example.data.local.BookSourceType
import com.example.data.local.CadenceDao
import com.example.data.local.DemoIntroBook
import com.example.data.local.ReadingSessionEntity
import com.example.data.local.SavedPassageEntity
import com.example.data.local.SyncedWordEntity
import com.example.data.pdf.PdfExtractionResult
import com.example.data.pdf.PdfTextExtractor
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.UserPreferencesRepository
import com.example.ui.theme.containsPersianOrArabic
import com.example.util.LocalizedAppException
import com.example.util.UiText
import com.example.util.resolveLocale
import com.example.util.withAppLocale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

data class PickedAudioMeta(
    val localFile: File,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val durationMs: Long
)

class CadenceRepository(
    private val context: Context,
    private val dao: CadenceDao
) {
    private val demoGuideMutex = Mutex()
    private val deletedBookIds = ConcurrentHashMap.newKeySet<Long>()

    val allBooks: Flow<List<BookEntity>> = dao.observeAllBooks()
    val allSavedPassages: Flow<List<SavedPassageEntity>> = dao.observeAllSavedPassages()
    val allReadingSessions: Flow<List<ReadingSessionEntity>> = dao.observeAllReadingSessions()

    suspend fun purgeLegacyStarterBooks() {
        withContext(Dispatchers.IO) {
            dao.deleteStarterBooks()
        }
    }

    suspend fun seedDemoIntroBookIfNeeded(
        isPersian: Boolean,
        preferencesRepository: UserPreferencesRepository
    ) = withContext(Dispatchers.IO) {
        demoGuideMutex.withLock {
            val existingDemo = dao.getDemoGuideBook()
            if (existingDemo != null) {
                syncDemoGuideLanguageInternal(existingDemo, isPersian)
                if (!preferencesRepository.isDemoIntroSeeded()) {
                    preferencesRepository.markDemoIntroSeeded()
                }
                return@withLock
            }

            if (!preferencesRepository.isDemoIntroSeeded()) {
                val spec = DemoIntroBook.build(isPersian = isPersian)
                dao.insertBookWithWords(spec.book, spec.words)
                preferencesRepository.markDemoIntroSeeded()
            }
        }
    }

    suspend fun restoreDemoIntroBook(isPersian: Boolean): Long = withContext(Dispatchers.IO) {
        demoGuideMutex.withLock {
            val existingDemo = dao.getDemoGuideBook()
            if (existingDemo != null) {
                syncDemoGuideLanguageInternal(existingDemo, isPersian)
                return@withLock existingDemo.id
            }
            val spec = DemoIntroBook.build(isPersian = isPersian)
            dao.insertBookWithWords(spec.book, spec.words)
        }
    }

    private suspend fun syncDemoGuideLanguageInternal(demo: BookEntity, isPersian: Boolean) {
        val currentlyPersian = containsPersianOrArabic(demo.title)
        if (currentlyPersian == isPersian) return
        val targetSpec = DemoIntroBook.build(isPersian = isPersian)
        val mappedWordIndex = if (demo.lastWordIndex > 0 && demo.wordCount > 1 && targetSpec.words.size > 1) {
            val ratio = demo.lastWordIndex.toFloat() / (demo.wordCount - 1).toFloat()
            (ratio * (targetSpec.words.size - 1)).roundToInt().coerceIn(0, targetSpec.words.lastIndex)
        } else {
            0
        }
        dao.updateDemoGuideBookContent(
            bookId = demo.id,
            title = targetSpec.book.title,
            author = targetSpec.book.author,
            subtitle = targetSpec.book.subtitle,
            lastWordIndex = mappedWordIndex,
            words = targetSpec.words
        )
    }

    fun observeBook(bookId: Long): Flow<BookEntity?> = dao.observeBook(bookId)

    fun observeWordsForBook(bookId: Long): Flow<List<SyncedWordEntity>> =
        dao.observeWordsForBook(bookId)

    fun observeSavedPassagesForBook(bookId: Long): Flow<List<SavedPassageEntity>> =
        dao.observeSavedPassagesForBook(bookId)

    suspend fun getBookById(bookId: Long): BookEntity? = dao.getBookById(bookId)

    suspend fun getWordsForBook(bookId: Long): List<SyncedWordEntity> = dao.getWordsForBook(bookId)

    suspend fun createSyncedBook(
        book: BookEntity,
        words: List<SyncedWordEntity>
    ): Long = withContext(Dispatchers.IO) {
        dao.insertBookWithWords(book, words)
    }

    suspend fun attachAudioToExistingBook(
        bookId: Long,
        audioFilePath: String,
        durationMs: Long,
        words: List<SyncedWordEntity>,
        language: AppLanguage = AppLanguage.SYSTEM,
        sourceType: String = BookSourceType.TEXT_AUDIO_SYNC
    ) = withContext(Dispatchers.IO) {
        val localizedContext = context.withAppLocale(language)
        val locale = language.resolveLocale(context.resources.configuration)
        val formattedCount = NumberFormat.getIntegerInstance(locale).format(words.size)
        val localizedSubtitle = if (sourceType == BookSourceType.AI_TRANSCRIBED) {
            localizedContext.getString(R.string.import_subtitle_gemini_transcribed, formattedCount)
        } else {
            localizedContext.getString(R.string.repo_subtitle_attached_audio, formattedCount)
        }
        dao.attachAudioAndReplaceWords(
            bookId = bookId,
            audioFilePath = audioFilePath,
            sourceType = sourceType,
            subtitle = localizedSubtitle,
            durationMs = durationMs,
            words = words
        )
    }

    suspend fun updateWordRangeText(
        bookId: Long,
        startWordIndex: Int,
        endWordIndex: Int,
        editedText: String,
        language: AppLanguage = AppLanguage.SYSTEM
    ): List<SyncedWordEntity>? = withContext(Dispatchers.IO) {
        if (bookId in deletedBookIds) return@withContext null
        val book = dao.getBookById(bookId) ?: return@withContext null
        val existingWords = dao.getWordsForBook(bookId)
        val updatedWords = com.example.data.local.WordEditHelper.applyEditedRange(
            allWords = existingWords,
            startWordIndex = startWordIndex,
            endWordIndex = endWordIndex,
            editedText = editedText
        ) ?: return@withContext null

        val localizedContext = context.withAppLocale(language)
        val locale = language.resolveLocale(context.resources.configuration)
        val formattedCount = NumberFormat.getIntegerInstance(locale).format(updatedWords.size)
        val updatedSubtitle = when (book.sourceType) {
            BookSourceType.AI_TRANSCRIBED ->
                localizedContext.getString(R.string.import_subtitle_gemini_transcribed, formattedCount)
            BookSourceType.TEXT_AUDIO_SYNC ->
                localizedContext.getString(R.string.repo_subtitle_attached_audio, formattedCount)
            BookSourceType.TEXT_ONLY ->
                localizedContext.getString(R.string.import_subtitle_manuscript, formattedCount)
            else -> book.subtitle
        }
        val clampedLastWord = book.lastWordIndex.coerceIn(0, (updatedWords.size - 1).coerceAtLeast(0))
        dao.replaceBookWordsTransaction(
            bookId = bookId,
            words = updatedWords,
            lastWordIndex = clampedLastWord,
            subtitle = updatedSubtitle
        )
        dao.getWordsForBook(bookId)
    }

    suspend fun extractPdfFromUri(uri: Uri): PdfExtractionResult =
        PdfTextExtractor.extractFromUri(context, uri)

    suspend fun updateReadingProgress(bookId: Long, positionMs: Long, wordIndex: Int) {
        if (bookId in deletedBookIds) return
        withContext(Dispatchers.IO) {
            if (bookId in deletedBookIds) return@withContext
            dao.updateReadingProgress(
                bookId = bookId,
                positionMs = positionMs,
                wordIndex = wordIndex.coerceAtLeast(0),
                readAt = System.currentTimeMillis()
            )
        }
    }

    suspend fun updateTextReadingPosition(bookId: Long, wordIndex: Int) {
        if (bookId in deletedBookIds) return
        withContext(Dispatchers.IO) {
            if (bookId in deletedBookIds) return@withContext
            dao.updateReadingWordIndex(
                bookId = bookId,
                wordIndex = wordIndex.coerceAtLeast(0),
                readAt = System.currentTimeMillis()
            )
        }
    }

    suspend fun markBookOpened(bookId: Long) {
        if (bookId in deletedBookIds) return
        withContext(Dispatchers.IO) {
            if (bookId in deletedBookIds) return@withContext
            dao.touchBookLastReadAt(bookId = bookId, readAt = System.currentTimeMillis())
        }
    }

    suspend fun updateBookSyncOffset(bookId: Long, syncOffsetMs: Long) {
        if (bookId in deletedBookIds) return
        withContext(Dispatchers.IO) {
            if (bookId in deletedBookIds) return@withContext
            dao.updateBookSyncOffset(bookId = bookId, syncOffsetMs = syncOffsetMs)
        }
    }

    suspend fun renameSpeakerLabel(bookId: Long, oldLabel: String, newLabel: String) {
        if (bookId in deletedBookIds) return
        val cleanedOld = oldLabel.trim()
        val cleanedNew = newLabel.trim()
        if (cleanedOld.isEmpty() || cleanedNew.isEmpty() || cleanedOld == cleanedNew) return
        withContext(Dispatchers.IO) {
            if (bookId in deletedBookIds) return@withContext
            dao.renameSpeakerLabel(bookId = bookId, oldLabel = cleanedOld, newLabel = cleanedNew)
        }
    }

    suspend fun deleteBook(book: BookEntity) = withContext(Dispatchers.IO) {
        deletedBookIds.add(book.id)
        dao.deleteBookById(book.id)
        book.audioFilePath?.let { path ->
            runCatching { File(path).delete() }
        }
        book.customCoverPath?.let { path ->
            runCatching { File(path).delete() }
        }
    }

    suspend fun savePassage(passage: SavedPassageEntity): Long {
        if (passage.bookId in deletedBookIds) return 0L
        return try {
            dao.insertSavedPassage(passage)
        } catch (_: SQLiteConstraintException) {
            0L
        }
    }

    suspend fun deleteSavedPassage(passageId: Long) = dao.deleteSavedPassageById(passageId)

    suspend fun upsertReadingSession(session: ReadingSessionEntity): Long =
        withContext(Dispatchers.IO) {
            if (session.bookId in deletedBookIds) return@withContext 0L
            try {
                dao.upsertReadingSession(session)
            } catch (_: SQLiteConstraintException) {
                0L
            }
        }

    suspend fun clearReadingSessions() = withContext(Dispatchers.IO) {
        dao.clearReadingSessions()
    }

    suspend fun copyAudioUriToAppStorage(uri: Uri): PickedAudioMeta = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val rawMime = resolver.getType(uri) ?: "audio/mpeg"
        val displayName = queryDisplayName(uri) ?: "audio_${System.currentTimeMillis()}.mp3"
        val ext = guessAudioExtension(displayName, rawMime)

        val audioDir = File(context.filesDir, "audio").apply { mkdirs() }
        val targetFile = File(audioDir, "${UUID.randomUUID()}.$ext")

        resolver.openInputStream(uri)?.use { input ->
            FileOutputStream(targetFile).use { output ->
                input.copyTo(output, bufferSize = 32 * 1024)
            }
        } ?: throw LocalizedAppException(
            UiText.Res(R.string.repo_error_open_audio),
            "Could not open the selected audio file."
        )

        val durationMs = extractDurationMs(targetFile)
        val normalizedMime = normalizeAudioMime(rawMime, ext)

        PickedAudioMeta(
            localFile = targetFile,
            displayName = displayName,
            mimeType = normalizedMime,
            sizeBytes = targetFile.length(),
            durationMs = durationMs
        )
    }

    suspend fun probeLocalAudioFile(filePath: String): PickedAudioMeta? = withContext(Dispatchers.IO) {
        val file = File(filePath)
        if (!file.exists() || !file.isFile || file.length() <= 0L) return@withContext null
        val ext = guessAudioExtension(file.name, "")
        val durationMs = extractDurationMs(file)
        val mimeType = normalizeAudioMime("", ext)
        PickedAudioMeta(
            localFile = file,
            displayName = file.name,
            mimeType = mimeType,
            sizeBytes = file.length(),
            durationMs = durationMs
        )
    }

    suspend fun copyCoverImageToAppStorage(uri: Uri): String = withContext(Dispatchers.IO) {
        val coverDir = File(context.filesDir, "covers").apply { mkdirs() }
        val targetFile = File(coverDir, "cover_${UUID.randomUUID()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(targetFile).use { output ->
                input.copyTo(output, bufferSize = 16 * 1024)
            }
        } ?: throw LocalizedAppException(
            UiText.Res(R.string.repo_error_read_cover),
            "Could not read selected cover image."
        )
        targetFile.absolutePath
    }

    suspend fun readTextFileUri(uri: Uri): String = withContext(Dispatchers.IO) {
        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: throw LocalizedAppException(
                UiText.Res(R.string.repo_error_read_text),
                "Could not read selected text file."
            )
    }

    private fun queryDisplayName(uri: Uri): String? {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
    }

    private fun extractDurationMs(file: File): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun guessAudioExtension(fileName: String, mimeType: String): String {
        val fromName = fileName.substringAfterLast('.', "").lowercase()
        if (fromName in setOf("mp3", "m4a", "wav", "ogg", "aac", "flac", "opus", "webm")) {
            return fromName
        }
        return when {
            mimeType.contains("wav") -> "wav"
            mimeType.contains("ogg") -> "ogg"
            mimeType.contains("mp4") || mimeType.contains("m4a") || mimeType.contains("aac") -> "m4a"
            mimeType.contains("flac") -> "flac"
            else -> "mp3"
        }
    }

    private fun normalizeAudioMime(rawMime: String, ext: String): String {
        val base = rawMime.substringBefore(';').trim().lowercase()
        return when (base) {
            "audio/wav", "audio/x-wav", "audio/wave", "audio/vnd.wave" -> "audio/wav"
            "audio/mp4", "audio/m4a", "audio/x-m4a", "audio/mp4a-latm", "video/mp4" -> "audio/mp4"
            "audio/mpeg", "audio/mp3", "audio/x-mp3", "audio/x-mpeg", "audio/mpg" -> "audio/mpeg"
            "audio/aac", "audio/x-aac" -> "audio/aac"
            "audio/ogg", "audio/vorbis", "audio/opus", "application/ogg" -> "audio/ogg"
            "audio/flac", "audio/x-flac" -> "audio/flac"
            "audio/webm", "video/webm" -> "audio/webm"
            else -> when {
                base.startsWith("audio/") && base != "audio/*" -> base
                ext == "wav" -> "audio/wav"
                ext == "ogg" || ext == "opus" -> "audio/ogg"
                ext == "m4a" -> "audio/mp4"
                ext == "aac" -> "audio/aac"
                ext == "flac" -> "audio/flac"
                ext == "webm" -> "audio/webm"
                else -> "audio/mpeg"
            }
        }
    }
}
