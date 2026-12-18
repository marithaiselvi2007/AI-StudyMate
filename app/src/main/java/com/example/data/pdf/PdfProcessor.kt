package com.example.data.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.Log
import com.example.data.ai.GeminiStudyService
import com.example.data.local.DocumentChunkEntity
import com.example.data.rag.LocalRetriever
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private const val TAG = "PdfProcessor"
private const val MAX_PDF_BYTES = 40L * 1024L * 1024L // 40 MB safety cap
private const val CHUNK_SIZE_CHARS = 900
private const val CHUNK_OVERLAP_CHARS = 150
private const val MAX_OCR_PAGES = 10

sealed interface PdfExtractionOutcome {
    data class Success(
        val filePath: String,
        val fileSizeBytes: Long,
        val pageCount: Int,
        val chunks: List<DocumentChunkEntity>,
        val usedOcr: Boolean,
    ) : PdfExtractionOutcome

    data class PasswordProtected(val message: String) : PdfExtractionOutcome
    data class EmptyOrUnreadable(val message: String) : PdfExtractionOutcome
    data class Failed(val message: String) : PdfExtractionOutcome
}

class PdfProcessor(
    private val context: Context,
    private val geminiStudyService: GeminiStudyService,
) {
    init {
        PDFBoxResourceLoader.init(context.applicationContext)
    }

    fun resolveDisplayName(uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "Study_Document.pdf"
    }

    suspend fun processPdfUri(
        uri: Uri,
        userId: String,
        documentId: String,
        documentTitle: String,
        onProgress: (Float, String) -> Unit,
    ): PdfExtractionOutcome = withContext(Dispatchers.IO) {
        val pdfDir = File(context.filesDir, "pdfs").apply { mkdirs() }
        val targetFile = File(pdfDir, "$documentId.pdf")

        try {
            onProgress(0.10f, "Copying PDF to secure local storage...")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(8192)
                    var total = 0L
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        total += read
                        if (total > MAX_PDF_BYTES) {
                            targetFile.delete()
                            return@withContext PdfExtractionOutcome.Failed(
                                "PDF exceeds maximum supported size (40 MB)."
                            )
                        }
                        output.write(buffer, 0, read)
                    }
                }
            } ?: return@withContext PdfExtractionOutcome.Failed("Unable to open the selected PDF file.")

            val fileSize = targetFile.length()
            if (fileSize <= 0L) {
                targetFile.delete()
                return@withContext PdfExtractionOutcome.EmptyOrUnreadable("The selected PDF file is empty (0 bytes).")
            }

            onProgress(0.25f, "Validating PDF structure...")
            val pageTexts = mutableListOf<Pair<Int, String>>()
            var totalPages = 0

            val pdDoc: PDDocument = try {
                PDDocument.load(targetFile)
            } catch (e: InvalidPasswordException) {
                targetFile.delete()
                return@withContext PdfExtractionOutcome.PasswordProtected(
                    "This PDF is password-protected. Please unlock it first and upload again."
                )
            } catch (e: Exception) {
                Log.e(TAG, "Corrupted PDF", e)
                targetFile.delete()
                return@withContext PdfExtractionOutcome.Failed(
                    "This file appears corrupted or is not a valid PDF document."
                )
            }

            pdDoc.use { doc ->
                if (doc.isEncrypted) {
                    targetFile.delete()
                    return@withContext PdfExtractionOutcome.PasswordProtected(
                        "This PDF is encrypted/password-protected. Please remove the password and retry."
                    )
                }
                totalPages = doc.numberOfPages
                if (totalPages <= 0) {
                    targetFile.delete()
                    return@withContext PdfExtractionOutcome.EmptyOrUnreadable("This PDF has 0 pages.")
                }

                val stripper = PDFTextStripper()
                for (page in 1..totalPages) {
                    stripper.startPage = page
                    stripper.endPage = page
                    val text = stripper.getText(doc).orEmpty().trim()
                    if (text.isNotBlank()) {
                        pageTexts.add(page to text)
                    }
                    val pct = 0.25f + (0.45f * (page.toFloat() / totalPages.toFloat()))
                    onProgress(pct, "Extracting text from page $page of $totalPages...")
                }
            }

            var usedOcr = false
            val totalExtractedChars = pageTexts.sumOf { it.second.length }
            if (totalExtractedChars < 30) {
                // Scanned PDF fallback via Android PdfRenderer + Gemini Vision OCR
                onProgress(0.72f, "Scanned PDF detected — running AI OCR on pages...")
                usedOcr = true
                val ocrPages = extractScannedPdfWithOcr(targetFile, totalPages, onProgress)
                pageTexts.clear()
                pageTexts.addAll(ocrPages)
            }

            if (pageTexts.isEmpty() || pageTexts.sumOf { it.second.length } < 10) {
                targetFile.delete()
                return@withContext PdfExtractionOutcome.EmptyOrUnreadable(
                    "No readable text was found in this PDF (empty or unsupported scan)."
                )
            }

            onProgress(0.88f, "Chunking text & indexing page references...")
            val chunks = mutableListOf<DocumentChunkEntity>()
            for ((pageNum, rawText) in pageTexts) {
                val cleaned = rawText.replace(Regex("[ \\t]+"), " ").replace(Regex("\\n{3,}"), "\n\n").trim()
                val pageChunks = splitTextWithOverlap(cleaned, CHUNK_SIZE_CHARS, CHUNK_OVERLAP_CHARS)
                pageChunks.forEachIndexed { idx, chunkContent ->
                    chunks.add(
                        DocumentChunkEntity(
                            userId = userId,
                            documentId = documentId,
                            documentTitle = documentTitle,
                            pageNumber = pageNum,
                            chunkIndex = idx,
                            content = chunkContent,
                            keywords = LocalRetriever.extractKeywords(chunkContent),
                        )
                    )
                }
            }

            onProgress(1.0f, "Document ready!")
            PdfExtractionOutcome.Success(
                filePath = targetFile.absolutePath,
                fileSizeBytes = fileSize,
                pageCount = totalPages,
                chunks = chunks,
                usedOcr = usedOcr,
            )
        } catch (e: Exception) {
            Log.e(TAG, "PDF processing failed", e)
            targetFile.delete()
            PdfExtractionOutcome.Failed(e.localizedMessage ?: "Failed to process PDF.")
        }
    }

    private suspend fun extractScannedPdfWithOcr(
        file: File,
        totalPages: Int,
        onProgress: (Float, String) -> Unit,
    ): List<Pair<Int, String>> {
        val result = mutableListOf<Pair<Int, String>>()
        val pagesToScan = totalPages.coerceAtMost(MAX_OCR_PAGES)
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            PdfRenderer(fd).use { renderer ->
                for (i in 0 until pagesToScan) {
                    val pageNum = i + 1
                    onProgress(
                        0.72f + 0.15f * (pageNum.toFloat() / pagesToScan.toFloat()),
                        "Scanning page $pageNum of $pagesToScan with AI OCR..."
                    )
                    renderer.openPage(i).use { page ->
                        val scale = 1.5f
                        val width = (page.width * scale).toInt().coerceIn(400, 1400)
                        val height = (page.height * scale).toInt().coerceIn(400, 1900)
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(android.graphics.Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        try {
                            val ocrText = geminiStudyService.extractTextFromScannedPageBitmap(bitmap, pageNum)
                            if (ocrText.isNotBlank()) {
                                result.add(pageNum to ocrText)
                            }
                        } catch (e: Exception) {
                            Log.w(TAG, "OCR failed on page $pageNum", e)
                        } finally {
                            bitmap.recycle()
                        }
                    }
                }
            }
        }
        return result
    }

    private fun splitTextWithOverlap(text: String, maxLen: Int, overlap: Int): List<String> {
        if (text.length <= maxLen) return listOf(text)
        val chunks = mutableListOf<String>()
        var start = 0
        while (start < text.length) {
            val end = (start + maxLen).coerceAtMost(text.length)
            var sliceEnd = end
            if (end < text.length) {
                val lastPeriod = text.lastIndexOf('.', end)
                val lastNewline = text.lastIndexOf('\n', end)
                val breakPoint = maxOf(lastPeriod, lastNewline)
                if (breakPoint > start + maxLen / 2) {
                    sliceEnd = breakPoint + 1
                }
            }
            val chunk = text.substring(start, sliceEnd).trim()
            if (chunk.isNotEmpty()) chunks.add(chunk)
            if (sliceEnd >= text.length) break
            start = (sliceEnd - overlap).coerceAtLeast(start + 1)
        }
        return chunks
    }
}
