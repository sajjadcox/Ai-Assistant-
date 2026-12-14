package com.example.integrations

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.zip.ZipInputStream
import kotlin.coroutines.resume

data class VisionAnalysisResult(
    val extractedText: String,
    val detectedObjects: List<String>,
    val barcodes: List<String>
)

data class DocumentReadResult(
    val fileName: String,
    val mimeType: String,
    val extractedText: String,
    val pageCount: Int,
    val summaryHint: String
)

class VisionAndDocumentIntegration(private val context: Context) {

    suspend fun analyzeImageUri(uri: Uri): Result<VisionAnalysisResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val inputImage = InputImage.fromFilePath(context, uri)
                val ocrText = runTextRecognition(inputImage)
                val labels = runImageLabeling(inputImage)
                val barcodes = runBarcodeScanning(inputImage)
                VisionAnalysisResult(
                    extractedText = ocrText,
                    detectedObjects = labels,
                    barcodes = barcodes
                )
            }
        }

    suspend fun readDocumentUri(uri: Uri): Result<DocumentReadResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                val name = resolveDisplayName(uri) ?: "document"
                val mime = resolver.getType(uri).orEmpty()
                val lower = name.lowercase()

                when {
                    mime == "application/pdf" || lower.endsWith(".pdf") -> {
                        readPdfViaRendererAndOcr(uri, name, mime)
                    }
                    lower.endsWith(".docx") || mime.contains("wordprocessingml") -> {
                        val docxText = readDocxText(uri)
                        DocumentReadResult(
                            fileName = name,
                            mimeType = mime,
                            extractedText = docxText,
                            pageCount = 1,
                            summaryHint = "${docxText.length} characters extracted from DOCX."
                        )
                    }
                    lower.endsWith(".csv") || mime.contains("csv") -> {
                        val raw = readPlainText(uri)
                        val lines = raw.lines().filter { it.isNotBlank() }
                        val cols = lines.firstOrNull()?.split(",")?.size ?: 0
                        val hint = "CSV: ${lines.size} rows, ~$cols columns."
                        DocumentReadResult(
                            fileName = name,
                            mimeType = mime,
                            extractedText = raw.take(12_000),
                            pageCount = 1,
                            summaryHint = hint
                        )
                    }
                    else -> {
                        val raw = readPlainText(uri)
                        DocumentReadResult(
                            fileName = name,
                            mimeType = mime,
                            extractedText = raw.take(12_000),
                            pageCount = 1,
                            summaryHint = "${raw.lines().size} lines, ${raw.length} characters."
                        )
                    }
                }
            }
        }

    private suspend fun readPdfViaRendererAndOcr(
        uri: Uri,
        name: String,
        mime: String
    ): DocumentReadResult {
        val pfd = context.contentResolver.openFileDescriptor(uri, "r")
            ?: throw IllegalStateException("Cannot open PDF file.")
        pfd.use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                val totalPages = renderer.pageCount
                val maxPagesToScan = minOf(totalPages, 5)
                val sb = StringBuilder()

                for (i in 0 until maxPagesToScan) {
                    renderer.openPage(i).use { page ->
                        val scale = 2
                        val bmp = Bitmap.createBitmap(
                            (page.width * scale).coerceAtMost(2048),
                            (page.height * scale).coerceAtMost(2048),
                            Bitmap.Config.ARGB_8888
                        )
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        val pageText = runTextRecognition(InputImage.fromBitmap(bmp, 0))
                        bmp.recycle()
                        if (pageText.isNotBlank()) {
                            sb.append("--- Page ${i + 1} ---\n").append(pageText).append("\n\n")
                        }
                    }
                }
                val finalText = sb.toString().trim()
                val hint = if (totalPages > maxPagesToScan) {
                    "Scanned first $maxPagesToScan of $totalPages pages on-device."
                } else {
                    "Extracted $totalPages PDF page(s) on-device."
                }
                return DocumentReadResult(
                    fileName = name,
                    mimeType = mime,
                    extractedText = finalText.ifEmpty { "No readable text found in PDF pages." },
                    pageCount = totalPages,
                    summaryHint = hint
                )
            }
        }
    }

    private fun readPlainText(uri: Uri): String {
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
        }.orEmpty()
    }

    private fun readDocxText(uri: Uri): String {
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            ZipInputStream(stream).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (entry.name == "word/document.xml") {
                        val xml = zis.bufferedReader(Charsets.UTF_8).readText()
                        return@use xml
                            .replace(Regex("</w:p>"), "\n")
                            .replace(Regex("<[^>]+>"), "")
                            .replace("&amp;", "&")
                            .replace("&lt;", "<")
                            .replace("&gt;", ">")
                            .replace(Regex("\\n{3,}"), "\n\n")
                            .trim()
                            .take(12_000)
                    }
                    entry = zis.nextEntry
                }
                ""
            }
        }.orEmpty()
    }

    private suspend fun runTextRecognition(image: InputImage): String =
        suspendCancellableCoroutine { cont ->
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(image)
                .addOnSuccessListener { result ->
                    if (cont.isActive) cont.resume(result.text.trim())
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume("")
                }
        }

    private suspend fun runImageLabeling(image: InputImage): List<String> =
        suspendCancellableCoroutine { cont ->
            val labeler = ImageLabeling.getClient(ImageLabelerOptions.DEFAULT_OPTIONS)
            labeler.process(image)
                .addOnSuccessListener { labels ->
                    val formatted = labels.take(6).map {
                        "${it.text} (${(it.confidence * 100).toInt()}%)"
                    }
                    if (cont.isActive) cont.resume(formatted)
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(emptyList())
                }
        }

    private suspend fun runBarcodeScanning(image: InputImage): List<String> =
        suspendCancellableCoroutine { cont ->
            val scanner = BarcodeScanning.getClient()
            scanner.process(image)
                .addOnSuccessListener { barcodes ->
                    val values = barcodes.mapNotNull { it.rawValue?.takeIf { v -> v.isNotBlank() } }
                    if (cont.isActive) cont.resume(values)
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(emptyList())
                }
        }

    private fun resolveDisplayName(uri: Uri): String? {
        return context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && idx >= 0) cursor.getString(idx) else null
        }
    }
}
