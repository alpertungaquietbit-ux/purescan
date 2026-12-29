package com.quietbit.purescan.domain.usecase

import com.quietbit.purescan.domain.model.CompressionLevel
import com.quietbit.purescan.domain.model.CompressionResult
import com.quietbit.purescan.domain.model.EditablePage
import com.quietbit.purescan.domain.model.PdfQuality
import com.quietbit.purescan.domain.model.ScannedDocument
import com.quietbit.purescan.domain.model.UserSettings
import com.quietbit.purescan.domain.repository.DocumentRepository
import com.quietbit.purescan.domain.repository.OcrService
import com.quietbit.purescan.domain.repository.PdfEngine
import com.quietbit.purescan.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.first
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Named

class GenerateNextTitleUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val namingFormatter: NamingTemplateFormatter
) {
    suspend operator fun invoke(nowMillis: Long = System.currentTimeMillis()): String {
        val settings = settingsRepository.settingsFlow.first()
        val template = if (settings.isProUnlocked) {
            settings.namingTemplate
        } else {
            UserSettings.DEFAULT_NAMING_TEMPLATE
        }
        val seq = settingsRepository.consumeNextSequenceNumber()
        return namingFormatter.formatTitle(template, seq, nowMillis)
    }
}

class SaveEditedDocumentUseCase @Inject constructor(
    private val pdfEngine: PdfEngine,
    private val documentRepository: DocumentRepository,
    private val namingFormatter: NamingTemplateFormatter,
    @Named("pdfsDir") private val pdfsDir: File,
    @Named("thumbnailsDir") private val thumbnailsDir: File
) {
    suspend operator fun invoke(
        pages: List<EditablePage>,
        title: String,
        folderId: Long?,
        quality: PdfQuality,
        existingDocumentId: Long? = null
    ): Result<ScannedDocument> = runCatching {
        require(pages.isNotEmpty()) { "At least one page is required" }
        pdfsDir.mkdirs()
        thumbnailsDir.mkdirs()

        val cleanTitle = namingFormatter.sanitizeFileName(title).ifBlank { "PureScan_Document" }
        val now = System.currentTimeMillis()
        val existing = existingDocumentId?.let { documentRepository.getDocumentById(it) }

        val targetPdfFile = if (existing != null) {
            File(existing.filePath)
        } else {
            File(pdfsDir, "${UUID.randomUUID()}_$cleanTitle.pdf")
        }

        val pageCount = pdfEngine.buildPdfFromPages(pages, targetPdfFile, quality)
        val thumbFile = File(thumbnailsDir, "${targetPdfFile.nameWithoutExtension}_thumb.jpg")
        val thumbPath = pdfEngine.generateThumbnail(targetPdfFile, thumbFile)

        if (existing != null) {
            val updated = existing.copy(
                title = cleanTitle,
                pageCount = pageCount,
                sizeBytes = targetPdfFile.length(),
                thumbnailPath = thumbPath,
                folderId = folderId,
                isEncrypted = false,
                updatedAt = now
            )
            documentRepository.updateDocument(updated)
            updated
        } else {
            val doc = ScannedDocument(
                title = cleanTitle,
                filePath = targetPdfFile.absolutePath,
                thumbnailPath = thumbPath,
                pageCount = pageCount,
                sizeBytes = targetPdfFile.length(),
                folderId = folderId,
                isEncrypted = false,
                createdAt = now,
                updatedAt = now
            )
            val id = documentRepository.insertDocument(doc)
            doc.copy(id = id)
        }
    }
}

class MergePdfsUseCase @Inject constructor(
    private val pdfEngine: PdfEngine,
    private val documentRepository: DocumentRepository,
    private val namingFormatter: NamingTemplateFormatter,
    @Named("pdfsDir") private val pdfsDir: File,
    @Named("thumbnailsDir") private val thumbnailsDir: File
) {
    suspend operator fun invoke(
        inputFiles: List<File>,
        outputTitle: String,
        folderId: Long? = null
    ): Result<ScannedDocument> = runCatching {
        require(inputFiles.size >= 2) { "Select at least two PDF files to merge" }
        pdfsDir.mkdirs()
        thumbnailsDir.mkdirs()

        val cleanTitle = namingFormatter.sanitizeFileName(outputTitle).ifBlank { "Merged_Document" }
        val outFile = File(pdfsDir, "${UUID.randomUUID()}_$cleanTitle.pdf")
        val totalPages = pdfEngine.mergePdfs(inputFiles, outFile)
        val thumbFile = File(thumbnailsDir, "${outFile.nameWithoutExtension}_thumb.jpg")
        val thumbPath = pdfEngine.generateThumbnail(outFile, thumbFile)
        val now = System.currentTimeMillis()

        val doc = ScannedDocument(
            title = cleanTitle,
            filePath = outFile.absolutePath,
            thumbnailPath = thumbPath,
            pageCount = totalPages,
            sizeBytes = outFile.length(),
            folderId = folderId,
            isEncrypted = false,
            createdAt = now,
            updatedAt = now
        )
        val id = documentRepository.insertDocument(doc)
        doc.copy(id = id)
    }
}

class SplitPdfUseCase @Inject constructor(
    private val pdfEngine: PdfEngine,
    private val pageRangeParser: PageRangeParser,
    private val documentRepository: DocumentRepository,
    private val namingFormatter: NamingTemplateFormatter,
    @Named("pdfsDir") private val pdfsDir: File,
    @Named("thumbnailsDir") private val thumbnailsDir: File
) {
    suspend fun splitByRange(
        inputFile: File,
        rangeSpec: String,
        outputTitle: String,
        folderId: Long? = null
    ): Result<ScannedDocument> = runCatching {
        pdfsDir.mkdirs()
        thumbnailsDir.mkdirs()

        val totalPages = pdfEngine.getPageCount(inputFile)
        val indices = pageRangeParser.parseToZeroBasedIndices(rangeSpec, totalPages).getOrThrow()

        val cleanTitle = namingFormatter.sanitizeFileName(outputTitle).ifBlank { "Split_Document" }
        val outFile = File(pdfsDir, "${UUID.randomUUID()}_$cleanTitle.pdf")
        val outPages = pdfEngine.splitPdfByPages(inputFile, indices, outFile)
        val thumbFile = File(thumbnailsDir, "${outFile.nameWithoutExtension}_thumb.jpg")
        val thumbPath = pdfEngine.generateThumbnail(outFile, thumbFile)
        val now = System.currentTimeMillis()

        val doc = ScannedDocument(
            title = cleanTitle,
            filePath = outFile.absolutePath,
            thumbnailPath = thumbPath,
            pageCount = outPages,
            sizeBytes = outFile.length(),
            folderId = folderId,
            isEncrypted = false,
            createdAt = now,
            updatedAt = now
        )
        val id = documentRepository.insertDocument(doc)
        doc.copy(id = id)
    }

    suspend fun splitIntoSinglePages(
        inputFile: File,
        baseTitle: String,
        folderId: Long? = null
    ): Result<List<ScannedDocument>> = runCatching {
        pdfsDir.mkdirs()
        thumbnailsDir.mkdirs()

        val cleanBase = namingFormatter.sanitizeFileName(baseTitle).ifBlank { "Page" }
        val files = pdfEngine.splitPdfToSinglePages(inputFile, pdfsDir, cleanBase)
        val now = System.currentTimeMillis()

        files.mapIndexed { index, file ->
            val thumbFile = File(thumbnailsDir, "${file.nameWithoutExtension}_thumb.jpg")
            val thumbPath = pdfEngine.generateThumbnail(file, thumbFile)
            val doc = ScannedDocument(
                title = "${cleanBase}_p${index + 1}",
                filePath = file.absolutePath,
                thumbnailPath = thumbPath,
                pageCount = 1,
                sizeBytes = file.length(),
                folderId = folderId,
                isEncrypted = false,
                createdAt = now + index,
                updatedAt = now + index
            )
            val id = documentRepository.insertDocument(doc)
            doc.copy(id = id)
        }
    }
}

class CompressPdfUseCase @Inject constructor(
    private val pdfEngine: PdfEngine,
    private val documentRepository: DocumentRepository,
    private val namingFormatter: NamingTemplateFormatter,
    @Named("pdfsDir") private val pdfsDir: File,
    @Named("thumbnailsDir") private val thumbnailsDir: File
) {
    suspend operator fun invoke(
        inputFile: File,
        outputTitle: String,
        level: CompressionLevel,
        folderId: Long? = null
    ): Result<CompressionResult> = runCatching {
        pdfsDir.mkdirs()
        thumbnailsDir.mkdirs()

        val originalSize = inputFile.length()
        val cleanTitle = namingFormatter.sanitizeFileName(outputTitle).ifBlank { "Compressed_PDF" }
        val outFile = File(pdfsDir, "${UUID.randomUUID()}_$cleanTitle.pdf")
        val compressedSize = pdfEngine.compressPdf(inputFile, outFile, level)
        val pageCount = pdfEngine.getPageCount(outFile)
        val thumbFile = File(thumbnailsDir, "${outFile.nameWithoutExtension}_thumb.jpg")
        val thumbPath = pdfEngine.generateThumbnail(outFile, thumbFile)
        val now = System.currentTimeMillis()

        val doc = ScannedDocument(
            title = cleanTitle,
            filePath = outFile.absolutePath,
            thumbnailPath = thumbPath,
            pageCount = pageCount,
            sizeBytes = compressedSize,
            folderId = folderId,
            isEncrypted = false,
            createdAt = now,
            updatedAt = now
        )
        val id = documentRepository.insertDocument(doc)
        CompressionResult(
            document = doc.copy(id = id),
            originalSizeBytes = originalSize,
            compressedSizeBytes = compressedSize
        )
    }
}

class EncryptUnlockPdfUseCase @Inject constructor(
    private val pdfEngine: PdfEngine,
    private val documentRepository: DocumentRepository,
    private val namingFormatter: NamingTemplateFormatter,
    @Named("pdfsDir") private val pdfsDir: File,
    @Named("thumbnailsDir") private val thumbnailsDir: File
) {
    suspend fun encrypt(
        inputFile: File,
        password: String,
        outputTitle: String,
        folderId: Long? = null
    ): Result<ScannedDocument> = runCatching {
        require(password.isNotBlank()) { "Password cannot be blank" }
        pdfsDir.mkdirs()
        thumbnailsDir.mkdirs()

        val pageCountBeforeLock = pdfEngine.getPageCount(inputFile)
        val cleanTitle = namingFormatter.sanitizeFileName(outputTitle).ifBlank { "Locked_Document" }
        val thumbFile = File(thumbnailsDir, "${UUID.randomUUID()}_${cleanTitle}_thumb.jpg")
        val thumbPath = pdfEngine.generateThumbnail(inputFile, thumbFile)

        val outFile = File(pdfsDir, "${UUID.randomUUID()}_$cleanTitle.pdf")
        pdfEngine.encryptPdf(inputFile, outFile, password)
        val now = System.currentTimeMillis()

        val doc = ScannedDocument(
            title = cleanTitle,
            filePath = outFile.absolutePath,
            thumbnailPath = thumbPath,
            pageCount = pageCountBeforeLock,
            sizeBytes = outFile.length(),
            folderId = folderId,
            isEncrypted = true,
            createdAt = now,
            updatedAt = now
        )
        val id = documentRepository.insertDocument(doc)
        doc.copy(id = id)
    }

    suspend fun unlock(
        inputFile: File,
        password: String,
        outputTitle: String,
        folderId: Long? = null
    ): Result<ScannedDocument> = runCatching {
        require(password.isNotBlank()) { "Password cannot be blank" }
        pdfsDir.mkdirs()
        thumbnailsDir.mkdirs()

        val cleanTitle = namingFormatter.sanitizeFileName(outputTitle).ifBlank { "Unlocked_Document" }
        val outFile = File(pdfsDir, "${UUID.randomUUID()}_$cleanTitle.pdf")
        pdfEngine.unlockPdf(inputFile, outFile, password)

        val pageCount = pdfEngine.getPageCount(outFile)
        val thumbFile = File(thumbnailsDir, "${outFile.nameWithoutExtension}_thumb.jpg")
        val thumbPath = pdfEngine.generateThumbnail(outFile, thumbFile)
        val now = System.currentTimeMillis()

        val doc = ScannedDocument(
            title = cleanTitle,
            filePath = outFile.absolutePath,
            thumbnailPath = thumbPath,
            pageCount = pageCount,
            sizeBytes = outFile.length(),
            folderId = folderId,
            isEncrypted = false,
            createdAt = now,
            updatedAt = now
        )
        val id = documentRepository.insertDocument(doc)
        doc.copy(id = id)
    }
}

class BatchOcrUseCase @Inject constructor(
    private val ocrService: OcrService
) {
    suspend operator fun invoke(pdfFile: File): Result<String> = runCatching {
        ocrService.extractTextFromPdf(pdfFile)
    }
}

class ApplySignatureUseCase @Inject constructor(
    private val pdfEngine: PdfEngine,
    private val documentRepository: DocumentRepository,
    @Named("thumbnailsDir") private val thumbnailsDir: File
) {
    suspend operator fun invoke(
        documentId: Long,
        pageIndex: Int,
        signaturePngFile: File,
        normalizedX: Float,
        normalizedY: Float,
        normalizedWidth: Float
    ): Result<ScannedDocument> = runCatching {
        val doc = documentRepository.getDocumentById(documentId)
            ?: error("Document not found")
        val sourceFile = File(doc.filePath)
        val tempOut = File(sourceFile.parentFile, "${sourceFile.nameWithoutExtension}_signed_tmp.pdf")

        pdfEngine.applySignatureToPage(
            inputFile = sourceFile,
            outputFile = tempOut,
            pageIndex = pageIndex,
            signaturePngFile = signaturePngFile,
            normalizedX = normalizedX,
            normalizedY = normalizedY,
            normalizedWidth = normalizedWidth
        )

        if (!tempOut.renameTo(sourceFile)) {
            tempOut.copyTo(sourceFile, overwrite = true)
            tempOut.delete()
        }

        val updatedThumbPath = if (pageIndex == 0) {
            thumbnailsDir.mkdirs()
            val thumbFile = File(thumbnailsDir, "${sourceFile.nameWithoutExtension}_thumb_${System.currentTimeMillis()}.jpg")
            doc.thumbnailPath?.let { File(it).delete() }
            pdfEngine.generateThumbnail(sourceFile, thumbFile)
        } else {
            doc.thumbnailPath
        }

        val updated = doc.copy(
            sizeBytes = sourceFile.length(),
            thumbnailPath = updatedThumbPath,
            updatedAt = System.currentTimeMillis()
        )
        documentRepository.updateDocument(updated)
        updated
    }
}
