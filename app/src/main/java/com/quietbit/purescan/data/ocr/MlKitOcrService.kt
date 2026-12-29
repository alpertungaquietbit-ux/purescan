package com.quietbit.purescan.data.ocr

import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.quietbit.purescan.data.pdf.ImageFilterProcessor
import com.quietbit.purescan.domain.repository.OcrService
import com.quietbit.purescan.domain.repository.PdfEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MlKitOcrService @Inject constructor(
    private val pdfEngine: PdfEngine,
    private val imageFilterProcessor: ImageFilterProcessor
) : OcrService {

    override suspend fun extractTextFromPdf(pdfFile: File): String = withContext(Dispatchers.IO) {
        val pageCount = pdfEngine.getPageCount(pdfFile)
        if (pageCount <= 0) return@withContext ""

        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val builder = StringBuilder()
            for (pageIndex in 0 until pageCount) {
                val bitmap = pdfEngine.renderPageBitmap(
                    pdfFile = pdfFile,
                    pageIndex = pageIndex,
                    maxDimensionPx = 1800
                ) ?: continue

                try {
                    val inputImage = InputImage.fromBitmap(bitmap, 0)
                    val visionText = recognizer.process(inputImage).await()
                    val pageText = visionText.text.trim()
                    if (pageText.isNotEmpty()) {
                        if (builder.isNotEmpty()) {
                            builder.append("\n\n")
                        }
                        if (pageCount > 1) {
                            builder.append("--- [").append(pageIndex + 1).append("] ---\n")
                        }
                        builder.append(pageText)
                    }
                } finally {
                    if (!bitmap.isRecycled) {
                        bitmap.recycle()
                    }
                }
            }
            builder.toString()
        } finally {
            runCatching { recognizer.close() }
        }
    }

    override suspend fun extractTextFromImage(imageFile: File): String = withContext(Dispatchers.IO) {
        val bitmap = imageFilterProcessor.decodeSampledBitmap(imageFile, maxDimensionPx = 1800)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val inputImage = InputImage.fromBitmap(bitmap, 0)
            recognizer.process(inputImage).await().text.trim()
        } finally {
            if (!bitmap.isRecycled) {
                bitmap.recycle()
            }
            runCatching { recognizer.close() }
        }
    }
}
