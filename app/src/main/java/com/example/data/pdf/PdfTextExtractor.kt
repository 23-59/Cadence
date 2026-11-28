package com.example.data.pdf

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.R
import com.example.util.LocalizedAppException
import com.example.util.UiText
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class PdfExtractionResult(
    val tempPdfFile: File,
    val displayName: String,
    val pageCount: Int,
    val extractedText: String,
    val looksScanned: Boolean
)

object PdfTextExtractor {
    @Volatile
    private var initialized = false

    private fun ensureInitialized(context: Context) {
        if (!initialized) {
            synchronized(this) {
                if (!initialized) {
                    PDFBoxResourceLoader.init(context.applicationContext)
                    initialized = true
                }
            }
        }
    }

    suspend fun extractFromUri(context: Context, uri: Uri): PdfExtractionResult =
        withContext(Dispatchers.IO) {
            ensureInitialized(context)

            val displayName = queryDisplayName(context, uri) ?: "document_${System.currentTimeMillis()}.pdf"
            val pdfCacheDir = File(context.cacheDir, "imported_pdfs").apply { mkdirs() }
            val tempFile = File(pdfCacheDir, "${UUID.randomUUID()}.pdf")

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output, bufferSize = 32 * 1024)
                }
            } ?: throw LocalizedAppException(
                UiText.Res(R.string.pdf_error_open),
                "Could not open the selected PDF file."
            )

            var pageCount = 0
            var rawText = ""

            PDDocument.load(tempFile).use { document ->
                if (document.isEncrypted) {
                    throw LocalizedAppException(
                        UiText.Res(R.string.pdf_error_encrypted),
                        "This PDF is password-protected and cannot be read."
                    )
                }
                pageCount = document.numberOfPages
                val stripper = PDFTextStripper().apply {
                    sortByPosition = true
                    paragraphEnd = "\n\n"
                }
                rawText = stripper.getText(document).orEmpty()
            }

            val cleaned = cleanExtractedPdfText(rawText)
            val nonWhitespaceCount = cleaned.count { !it.isWhitespace() }
            val looksScanned = pageCount > 0 && nonWhitespaceCount < 40

            PdfExtractionResult(
                tempPdfFile = tempFile,
                displayName = displayName,
                pageCount = pageCount,
                extractedText = cleaned,
                looksScanned = looksScanned
            )
        }

    private fun cleanExtractedPdfText(raw: String): String {
        if (raw.isBlank()) return ""
        val normalized = raw.replace("\r\n", "\n").replace("\r", "\n")
        val rawParagraphs = normalized.split(Regex("\\n\\s*\\n+"))
        return rawParagraphs
            .map { paragraph ->
                paragraph
                    .lines()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .joinToString(" ")
                    .replace(Regex("-\\s+"), "")
                    .replace(Regex("\\s{2,}"), " ")
                    .trim()
            }
            .filter { it.isNotEmpty() }
            .joinToString("\n\n")
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return context.contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
    }
}
