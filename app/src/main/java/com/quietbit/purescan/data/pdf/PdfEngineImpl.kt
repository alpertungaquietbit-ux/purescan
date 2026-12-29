package com.quietbit.purescan.data.pdf

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.quietbit.purescan.domain.model.CompressionLevel
import com.quietbit.purescan.domain.model.EditablePage
import com.quietbit.purescan.domain.model.PdfQuality
import com.quietbit.purescan.domain.repository.PdfEngine
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.multipdf.Splitter
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.rendering.PDFRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToInt

@Singleton
class PdfEngineImpl @Inject constructor(
    private val imageFilterProcessor: ImageFilterProcessor
) : PdfEngine {

    override suspend fun buildPdfFromPages(
        pages: List<EditablePage>,
        outputFile: File,
        quality: PdfQuality
    ): Int = withContext(Dispatchers.IO) {
        require(pages.isNotEmpty()) { "Pages cannot be empty" }
        outputFile.parentFile?.mkdirs()

        PDDocument().use { doc ->
            for (page in pages) {
                val processedBitmap = imageFilterProcessor.loadAndProcessPage(
                    page = page,
                    maxDimensionPx = quality.maxDimensionPx
                )
                try {
                    val aspectRatio = processedBitmap.height.toFloat() / processedBitmap.width.toFloat().coerceAtLeast(1f)
                    val pageWidthPt = PDRectangle.A4.width
                    val pageHeightPt = (pageWidthPt * aspectRatio).coerceAtLeast(72f)
                    val pdPage = PDPage(PDRectangle(pageWidthPt, pageHeightPt))
                    doc.addPage(pdPage)

                    val pdImage = JPEGFactory.createFromImage(
                        doc,
                        processedBitmap,
                        quality.jpegQuality / 100f
                    )
                    PDPageContentStream(doc, pdPage).use { contentStream ->
                        contentStream.drawImage(pdImage, 0f, 0f, pageWidthPt, pageHeightPt)
                    }
                } finally {
                    if (!processedBitmap.isRecycled) {
                        processedBitmap.recycle()
                    }
                }
            }
            doc.save(outputFile)
            doc.numberOfPages
        }
    }

    /**
     * Lightweight single-bitmap PDF builder using Android's built-in [PdfDocument].
     */
    fun createSimpleAndroidPdf(bitmaps: List<Bitmap>, outputFile: File): Int {
        outputFile.parentFile?.mkdirs()
        val pdfDocument = PdfDocument()
        try {
            bitmaps.forEachIndexed { index, bitmap ->
                val pageInfo = PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, index + 1).create()
                val page = pdfDocument.startPage(pageInfo)
                page.canvas.drawColor(Color.WHITE)
                page.canvas.drawBitmap(bitmap, 0f, 0f, null)
                pdfDocument.finishPage(page)
            }
            FileOutputStream(outputFile).use { out ->
                pdfDocument.writeTo(out)
            }
            return bitmaps.size
        } finally {
            pdfDocument.close()
        }
    }

    override suspend fun mergePdfs(inputFiles: List<File>, outputFile: File): Int =
        withContext(Dispatchers.IO) {
            require(inputFiles.size >= 2) { "At least two PDF files are required to merge" }
            outputFile.parentFile?.mkdirs()

            val merger = PDFMergerUtility().apply {
                destinationFileName = outputFile.absolutePath
            }
            inputFiles.forEach { file ->
                require(file.exists()) { "PDF file not found: ${file.absolutePath}" }
                merger.addSource(file)
            }
            merger.mergeDocuments(MemoryUsageSetting.setupMixed(16L * 1024L * 1024L))
            getPageCount(outputFile)
        }

    override suspend fun splitPdfByPages(
        inputFile: File,
        zeroBasedPageIndices: List<Int>,
        outputFile: File
    ): Int = withContext(Dispatchers.IO) {
        require(zeroBasedPageIndices.isNotEmpty()) { "Page indices cannot be empty" }
        outputFile.parentFile?.mkdirs()

        PDDocument.load(inputFile).use { sourceDoc ->
            val total = sourceDoc.numberOfPages
            PDDocument().use { targetDoc ->
                for (index in zeroBasedPageIndices) {
                    require(index in 0 until total) { "Page index $index out of bounds (0 until $total)" }
                    targetDoc.importPage(sourceDoc.getPage(index))
                }
                targetDoc.save(outputFile)
                targetDoc.numberOfPages
            }
        }
    }

    override suspend fun splitPdfToSinglePages(
        inputFile: File,
        outputDir: File,
        baseName: String
    ): List<File> = withContext(Dispatchers.IO) {
        outputDir.mkdirs()
        PDDocument.load(inputFile).use { sourceDoc ->
            val splitter = Splitter()
            val splitDocs = splitter.split(sourceDoc)
            val createdFiles = mutableListOf<File>()
            try {
                splitDocs.forEachIndexed { index, singleDoc ->
                    val outFile = File(outputDir, "${UUID.randomUUID()}_${baseName}_p${index + 1}.pdf")
                    singleDoc.save(outFile)
                    createdFiles.add(outFile)
                }
            } finally {
                splitDocs.forEach { doc -> runCatching { doc.close() } }
            }
            createdFiles
        }
    }

    override suspend fun compressPdf(
        inputFile: File,
        outputFile: File,
        level: CompressionLevel
    ): Long = withContext(Dispatchers.IO) {
        outputFile.parentFile?.mkdirs()
        val pageCount = getPageCount(inputFile)
        require(pageCount > 0) { "Input PDF has no pages" }

        val pageDimensions = PDDocument.load(inputFile).use { src ->
            (0 until src.numberOfPages).map { idx ->
                val box = src.getPage(idx).cropBox ?: PDRectangle.A4
                box.width to box.height
            }
        }

        PDDocument().use { outDoc ->
            for (pageIndex in 0 until pageCount) {
                val rendered = renderPageBitmap(
                    pdfFile = inputFile,
                    pageIndex = pageIndex,
                    maxDimensionPx = level.maxDimensionPx
                ) ?: error("Failed to render page ${pageIndex + 1} for compression")

                var scaled: Bitmap? = null
                try {
                    val targetW = (rendered.width * level.scaleFactor).roundToInt().coerceAtLeast(200)
                    val targetH = (rendered.height * level.scaleFactor).roundToInt().coerceAtLeast(200)
                    val bitmapToEncode = if (targetW < rendered.width && targetH < rendered.height) {
                        Bitmap.createScaledBitmap(rendered, targetW, targetH, true).also { scaled = it }
                    } else {
                        rendered
                    }

                    val (ptW, ptH) = pageDimensions[pageIndex]
                    val newPage = PDPage(PDRectangle(ptW, ptH))
                    outDoc.addPage(newPage)

                    val jpegImage = JPEGFactory.createFromImage(
                        outDoc,
                        bitmapToEncode,
                        level.jpegQuality / 100f
                    )
                    PDPageContentStream(outDoc, newPage).use { stream ->
                        stream.drawImage(jpegImage, 0f, 0f, ptW, ptH)
                    }
                } finally {
                    scaled?.let { if (!it.isRecycled) it.recycle() }
                    if (!rendered.isRecycled) rendered.recycle()
                }
            }
            outDoc.save(outputFile)
        }
        outputFile.length()
    }

    override suspend fun encryptPdf(
        inputFile: File,
        outputFile: File,
        password: String
    ) = withContext(Dispatchers.IO) {
        require(password.isNotBlank()) { "Password must not be empty" }
        outputFile.parentFile?.mkdirs()

        PDDocument.load(inputFile).use { doc ->
            val accessPermission = AccessPermission()
            val policy = StandardProtectionPolicy(password, password, accessPermission).apply {
                encryptionKeyLength = 128
                permissions = accessPermission
            }
            doc.protect(policy)
            doc.save(outputFile)
        }
    }

    override suspend fun unlockPdf(
        inputFile: File,
        outputFile: File,
        password: String
    ) = withContext(Dispatchers.IO) {
        require(password.isNotBlank()) { "Password must not be empty" }
        outputFile.parentFile?.mkdirs()

        PDDocument.load(inputFile, password).use { doc ->
            doc.isAllSecurityToBeRemoved = true
            doc.save(outputFile)
        }
    }

    override suspend fun isPdfEncrypted(file: File): Boolean = withContext(Dispatchers.IO) {
        try {
            PDDocument.load(file).use { doc ->
                doc.isEncrypted
            }
        } catch (_: Exception) {
            true
        }
    }

    override suspend fun applySignatureToPage(
        inputFile: File,
        outputFile: File,
        pageIndex: Int,
        signaturePngFile: File,
        normalizedX: Float,
        normalizedY: Float,
        normalizedWidth: Float
    ) = withContext(Dispatchers.IO) {
        require(signaturePngFile.exists()) { "Signature file missing" }
        outputFile.parentFile?.mkdirs()

        PDDocument.load(inputFile).use { doc ->
            require(pageIndex in 0 until doc.numberOfPages) { "Invalid page index" }
            val page = doc.getPage(pageIndex)
            val cropBox = page.cropBox ?: PDRectangle.A4

            val sigBitmap = BitmapFactory.decodeFile(
                signaturePngFile.absolutePath,
                BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
            ) ?: error("Unable to decode signature PNG")

            try {
                val aspect = sigBitmap.height.toFloat() / sigBitmap.width.toFloat().coerceAtLeast(1f)
                val sigWidthPt = (normalizedWidth.coerceIn(0.08f, 0.9f)) * cropBox.width
                val sigHeightPt = sigWidthPt * aspect

                val clampedX = normalizedX.coerceIn(0f, 1f)
                val clampedY = normalizedY.coerceIn(0f, 1f)

                val pdfX = cropBox.lowerLeftX + (clampedX * (cropBox.width - sigWidthPt).coerceAtLeast(0f))
                val topDownY = clampedY * (cropBox.height - sigHeightPt).coerceAtLeast(0f)
                val pdfY = cropBox.lowerLeftY + (cropBox.height - topDownY - sigHeightPt)

                val pdImage = LosslessFactory.createFromImage(doc, sigBitmap)
                PDPageContentStream(
                    doc,
                    page,
                    PDPageContentStream.AppendMode.APPEND,
                    true,
                    true
                ).use { contentStream ->
                    contentStream.drawImage(pdImage, pdfX, pdfY, sigWidthPt, sigHeightPt)
                }
            } finally {
                if (!sigBitmap.isRecycled) {
                    sigBitmap.recycle()
                }
            }
            doc.save(outputFile)
        }
    }

    override suspend fun extractPagesToImages(
        pdfFile: File,
        outputDir: File,
        maxDimensionPx: Int
    ): List<File> = withContext(Dispatchers.IO) {
        outputDir.mkdirs()
        val count = getPageCount(pdfFile)
        val imageFiles = mutableListOf<File>()
        for (i in 0 until count) {
            val bitmap = renderPageBitmap(pdfFile, i, maxDimensionPx) ?: continue
            try {
                val imgFile = File(outputDir, "extracted_${UUID.randomUUID()}_p${i + 1}.jpg")
                FileOutputStream(imgFile).use { fos ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 92, fos)
                }
                imageFiles.add(imgFile)
            } finally {
                if (!bitmap.isRecycled) bitmap.recycle()
            }
        }
        imageFiles
    }

    override suspend fun renderPageBitmap(
        pdfFile: File,
        pageIndex: Int,
        maxDimensionPx: Int,
        password: String?
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (!pdfFile.exists()) return@withContext null

        // Fast native Android PdfRenderer path for unencrypted PDFs
        if (password.isNullOrEmpty()) {
            val nativeBitmap = runCatching {
                renderWithAndroidPdfRenderer(pdfFile, pageIndex, maxDimensionPx)
            }.getOrNull()
            if (nativeBitmap != null) {
                return@withContext nativeBitmap
            }
        }

        // Fallback to PDFBox PDFRenderer (supports password-encrypted PDFs & JVM test environments)
        runCatching {
            val loadDoc = if (password.isNullOrEmpty()) {
                PDDocument.load(pdfFile)
            } else {
                PDDocument.load(pdfFile, password)
            }
            loadDoc.use { pdDoc ->
                if (pageIndex !in 0 until pdDoc.numberOfPages) return@runCatching null
                val box = pdDoc.getPage(pageIndex).cropBox ?: PDRectangle.A4
                val longestPt = max(box.width, box.height).coerceAtLeast(72f)
                val scale = (maxDimensionPx.toFloat() / longestPt).coerceIn(0.5f, 4.0f)
                PDFRenderer(pdDoc).renderImage(pageIndex, scale)
            }
        }.getOrNull()
    }

    private fun renderWithAndroidPdfRenderer(
        pdfFile: File,
        pageIndex: Int,
        maxDimensionPx: Int
    ): Bitmap? {
        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                if (pageIndex !in 0 until renderer.pageCount) return null
                renderer.openPage(pageIndex).use { page ->
                    val longest = max(page.width, page.height).coerceAtLeast(1)
                    val scale = maxDimensionPx.toFloat() / longest.toFloat()
                    val targetW = (page.width * scale).roundToInt().coerceAtLeast(1)
                    val targetH = (page.height * scale).roundToInt().coerceAtLeast(1)

                    val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                    Canvas(bitmap).drawColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    return bitmap
                }
            }
        }
    }

    override suspend fun generateThumbnail(
        pdfFile: File,
        outputThumbnailFile: File
    ): String? = withContext(Dispatchers.IO) {
        val bitmap = renderPageBitmap(pdfFile, pageIndex = 0, maxDimensionPx = 480)
            ?: return@withContext null
        try {
            outputThumbnailFile.parentFile?.mkdirs()
            FileOutputStream(outputThumbnailFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 80, fos)
            }
            outputThumbnailFile.absolutePath
        } finally {
            if (!bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
    }

    override suspend fun getPageCount(pdfFile: File, password: String?): Int =
        withContext(Dispatchers.IO) {
            if (!pdfFile.exists()) return@withContext 0
            if (password.isNullOrEmpty()) {
                val nativeCount = runCatching {
                    ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                        PdfRenderer(pfd).use { it.pageCount }
                    }
                }.getOrNull()
                if (nativeCount != null && nativeCount > 0) {
                    return@withContext nativeCount
                }
            }

            val doc = if (password.isNullOrEmpty()) {
                PDDocument.load(pdfFile)
            } else {
                PDDocument.load(pdfFile, password)
            }
            doc.use { it.numberOfPages }
        }
}
