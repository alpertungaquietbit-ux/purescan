package com.quietbit.purescan.domain.repository

import android.app.Activity
import android.graphics.Bitmap
import com.quietbit.purescan.domain.model.BillingEvent
import com.quietbit.purescan.domain.model.CompressionLevel
import com.quietbit.purescan.domain.model.EditablePage
import com.quietbit.purescan.domain.model.ExportedPublicPdf
import com.quietbit.purescan.domain.model.PdfQuality
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File

interface PdfEngine {
    suspend fun buildPdfFromPages(
        pages: List<EditablePage>,
        outputFile: File,
        quality: PdfQuality
    ): Int

    suspend fun mergePdfs(inputFiles: List<File>, outputFile: File): Int

    suspend fun splitPdfByPages(
        inputFile: File,
        zeroBasedPageIndices: List<Int>,
        outputFile: File
    ): Int

    suspend fun splitPdfToSinglePages(
        inputFile: File,
        outputDir: File,
        baseName: String
    ): List<File>

    suspend fun compressPdf(
        inputFile: File,
        outputFile: File,
        level: CompressionLevel
    ): Long

    suspend fun encryptPdf(
        inputFile: File,
        outputFile: File,
        password: String
    )

    suspend fun unlockPdf(
        inputFile: File,
        outputFile: File,
        password: String
    )

    suspend fun isPdfEncrypted(file: File): Boolean

    suspend fun applySignatureToPage(
        inputFile: File,
        outputFile: File,
        pageIndex: Int,
        signaturePngFile: File,
        normalizedX: Float,
        normalizedY: Float,
        normalizedWidth: Float
    )

    suspend fun extractPagesToImages(
        pdfFile: File,
        outputDir: File,
        maxDimensionPx: Int = 2000
    ): List<File>

    suspend fun renderPageBitmap(
        pdfFile: File,
        pageIndex: Int,
        maxDimensionPx: Int = 1400,
        password: String? = null
    ): Bitmap?

    suspend fun generateThumbnail(
        pdfFile: File,
        outputThumbnailFile: File
    ): String?

    suspend fun getPageCount(pdfFile: File, password: String? = null): Int
}

interface OcrService {
    suspend fun extractTextFromPdf(pdfFile: File): String
    suspend fun extractTextFromImage(imageFile: File): String
}

interface PublicStorageExporter {
    suspend fun exportToPublicDocuments(
        sourcePdfFile: File,
        title: String,
        folderName: String? = null,
        previousPublicUri: String? = null
    ): ExportedPublicPdf?

    suspend fun deletePublicCopy(publicUri: String?)

    fun getPublicRootDisplayPath(): String = "Documents/PureScan"
}

interface BillingRepository {
    val isProUnlocked: StateFlow<Boolean>
    val proFormattedPrice: StateFlow<String>
    val coffeeFormattedPrice: StateFlow<String>
    val events: SharedFlow<BillingEvent>

    suspend fun purchasePro(activity: Activity)
    suspend fun tipCoffee(activity: Activity)
    suspend fun restorePurchases()

    companion object {
        const val PRODUCT_PRO_LIFETIME = "pro_lifetime_unlock"
        const val PRODUCT_TIP_COFFEE = "tip_coffee"
    }
}
