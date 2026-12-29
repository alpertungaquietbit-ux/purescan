package com.quietbit.purescan.data.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.quietbit.purescan.domain.model.CompressionLevel
import com.quietbit.purescan.domain.model.EditablePage
import com.quietbit.purescan.domain.model.PageFilter
import com.quietbit.purescan.domain.model.PdfQuality
import com.quietbit.purescan.domain.repository.DocumentRepository
import com.quietbit.purescan.domain.usecase.CompressPdfUseCase
import com.quietbit.purescan.domain.usecase.MergePdfsUseCase
import com.quietbit.purescan.domain.usecase.NamingTemplateFormatter
import com.quietbit.purescan.domain.usecase.PageRangeParser
import com.quietbit.purescan.domain.usecase.SplitPdfUseCase
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PdfEngineAndUseCasesTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var pdfEngine: PdfEngineImpl
    private lateinit var documentRepository: DocumentRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        PDFBoxResourceLoader.init(context)
        pdfEngine = PdfEngineImpl(ImageFilterProcessor())
        documentRepository = mockk(relaxed = true)
        coEvery { documentRepository.insertDocument(any()) } returns 42L
    }

    @Test
    fun `buildPdfFromPages and mergePdfs combines multiple PDFs accurately`() = runTest {
        val img1 = createDetailedTestImage("p1.jpg", width = 800, height = 1000, seed = 11)
        val img2 = createDetailedTestImage("p2.jpg", width = 800, height = 1000, seed = 22)
        val img3 = createDetailedTestImage("p3.jpg", width = 800, height = 1000, seed = 33)

        val pdfA = tempFolder.newFile("docA.pdf")
        val pdfB = tempFolder.newFile("docB.pdf")

        val countA = pdfEngine.buildPdfFromPages(
            pages = listOf(
                EditablePage("1", img1.absolutePath, filter = PageFilter.ORIGINAL),
                EditablePage("2", img2.absolutePath, filter = PageFilter.GRAYSCALE)
            ),
            outputFile = pdfA,
            quality = PdfQuality.STANDARD
        )
        val countB = pdfEngine.buildPdfFromPages(
            pages = listOf(
                EditablePage("3", img3.absolutePath, rotationDegrees = 90, filter = PageFilter.BLACK_AND_WHITE)
            ),
            outputFile = pdfB,
            quality = PdfQuality.STANDARD
        )

        assertThat(countA).isEqualTo(2)
        assertThat(countB).isEqualTo(1)

        val mergeUseCase = MergePdfsUseCase(
            pdfEngine = pdfEngine,
            documentRepository = documentRepository,
            namingFormatter = NamingTemplateFormatter(),
            pdfsDir = tempFolder.newFolder("merged_pdfs"),
            thumbnailsDir = tempFolder.newFolder("merged_thumbs")
        )

        val mergedResult = mergeUseCase(listOf(pdfA, pdfB), "Combined_Report")
        assertThat(mergedResult.isSuccess).isTrue()
        val mergedDoc = mergedResult.getOrThrow()
        assertThat(mergedDoc.pageCount).isEqualTo(3)
        assertThat(File(mergedDoc.filePath).exists()).isTrue()
        assertThat(pdfEngine.getPageCount(File(mergedDoc.filePath))).isEqualTo(3)
    }

    @Test
    fun `splitPdfUseCase extracts custom page range and single pages`() = runTest {
        val pages = (1..4).map { idx ->
            val img = createDetailedTestImage("split_$idx.jpg", width = 600, height = 800, seed = idx * 7)
            EditablePage(idx.toString(), img.absolutePath)
        }
        val sourcePdf = tempFolder.newFile("four_pages.pdf")
        pdfEngine.buildPdfFromPages(pages, sourcePdf, PdfQuality.STANDARD)

        val splitUseCase = SplitPdfUseCase(
            pdfEngine = pdfEngine,
            pageRangeParser = PageRangeParser(),
            documentRepository = documentRepository,
            namingFormatter = NamingTemplateFormatter(),
            pdfsDir = tempFolder.newFolder("split_pdfs"),
            thumbnailsDir = tempFolder.newFolder("split_thumbs")
        )

        val rangeDoc = splitUseCase.splitByRange(sourcePdf, "1-2, 4", "Range_Extract").getOrThrow()
        assertThat(rangeDoc.pageCount).isEqualTo(3)
        assertThat(pdfEngine.getPageCount(File(rangeDoc.filePath))).isEqualTo(3)

        val singleDocs = splitUseCase.splitIntoSinglePages(sourcePdf, "Single").getOrThrow()
        assertThat(singleDocs).hasSize(4)
        singleDocs.forEach { doc ->
            assertThat(pdfEngine.getPageCount(File(doc.filePath))).isEqualTo(1)
        }
    }

    @Test
    fun `compressPdfUseCase reduces high resolution PDF byte size`() = runTest {
        val largeImg = createDetailedTestImage("detailed_large.jpg", width = 1800, height = 2400, seed = 99)
        val sourcePdf = tempFolder.newFile("uncompressed.pdf")
        pdfEngine.buildPdfFromPages(
            pages = listOf(EditablePage("1", largeImg.absolutePath)),
            outputFile = sourcePdf,
            quality = PdfQuality.MAXIMUM
        )

        val compressUseCase = CompressPdfUseCase(
            pdfEngine = pdfEngine,
            documentRepository = documentRepository,
            namingFormatter = NamingTemplateFormatter(),
            pdfsDir = tempFolder.newFolder("comp_pdfs"),
            thumbnailsDir = tempFolder.newFolder("comp_thumbs")
        )

        val compResult = compressUseCase(
            inputFile = sourcePdf,
            outputTitle = "Compressed_Out",
            level = CompressionLevel.HIGH
        ).getOrThrow()

        assertThat(compResult.originalSizeBytes).isGreaterThan(0L)
        assertThat(compResult.compressedSizeBytes).isGreaterThan(0L)
        assertThat(compResult.compressedSizeBytes).isLessThan(compResult.originalSizeBytes)
        assertThat(compResult.savedPercent).isGreaterThan(0)
    }

    @Test
    fun `encryptPdf and unlockPdf enforce password protection and remove lock`() = runTest {
        val img = createDetailedTestImage("sec.jpg", width = 600, height = 800, seed = 5)
        val plainPdf = tempFolder.newFile("plain.pdf")
        pdfEngine.buildPdfFromPages(
            pages = listOf(EditablePage("1", img.absolutePath)),
            outputFile = plainPdf,
            quality = PdfQuality.STANDARD
        )
        assertThat(pdfEngine.isPdfEncrypted(plainPdf)).isFalse()

        val encryptedPdf = File(tempFolder.root, "locked.pdf")
        pdfEngine.encryptPdf(plainPdf, encryptedPdf, "PureScanSecret!")
        assertThat(encryptedPdf.exists()).isTrue()
        assertThat(pdfEngine.isPdfEncrypted(encryptedPdf)).isTrue()

        val wrongUnlock = runCatching {
            pdfEngine.unlockPdf(encryptedPdf, File(tempFolder.root, "bad.pdf"), "WrongPass")
        }
        assertThat(wrongUnlock.isFailure).isTrue()

        val unlockedPdf = File(tempFolder.root, "unlocked.pdf")
        pdfEngine.unlockPdf(encryptedPdf, unlockedPdf, "PureScanSecret!")
        assertThat(unlockedPdf.exists()).isTrue()
        assertThat(pdfEngine.isPdfEncrypted(unlockedPdf)).isFalse()
        assertThat(pdfEngine.getPageCount(unlockedPdf)).isEqualTo(1)
    }

    @Test
    fun `applySignatureToPage embeds transparent PNG signature without corrupting PDF`() = runTest {
        val img = createDetailedTestImage("contract.jpg", width = 700, height = 950, seed = 17)
        val sourcePdf = tempFolder.newFile("contract.pdf")
        pdfEngine.buildPdfFromPages(
            pages = listOf(EditablePage("1", img.absolutePath)),
            outputFile = sourcePdf,
            quality = PdfQuality.STANDARD
        )

        val sigPng = tempFolder.newFile("sig.png")
        val sigBmp = Bitmap.createBitmap(240, 100, Bitmap.Config.ARGB_8888)
        Canvas(sigBmp).apply {
            drawColor(Color.TRANSPARENT)
            val paint = Paint().apply {
                color = Color.BLUE
                strokeWidth = 6f
            }
            drawLine(10f, 80f, 220f, 25f, paint)
        }
        FileOutputStream(sigPng).use { sigBmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        sigBmp.recycle()

        val signedPdf = File(tempFolder.root, "contract_signed.pdf")
        pdfEngine.applySignatureToPage(
            inputFile = sourcePdf,
            outputFile = signedPdf,
            pageIndex = 0,
            signaturePngFile = sigPng,
            normalizedX = 0.5f,
            normalizedY = 0.75f,
            normalizedWidth = 0.35f
        )

        assertThat(signedPdf.exists()).isTrue()
        assertThat(signedPdf.length()).isGreaterThan(sourcePdf.length())
        assertThat(pdfEngine.getPageCount(signedPdf)).isEqualTo(1)
    }

    private fun createDetailedTestImage(name: String, width: Int, height: Int, seed: Int): File {
        val file = tempFolder.newFile(name)
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)
        val rng = Random(seed)
        val paint = Paint()
        repeat(180) {
            paint.color = Color.rgb(rng.nextInt(256), rng.nextInt(256), rng.nextInt(256))
            val left = rng.nextInt(width - 40).toFloat()
            val top = rng.nextInt(height - 40).toFloat()
            canvas.drawRect(left, top, left + 38f, top + 28f, paint)
        }
        FileOutputStream(file).use { fos ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 96, fos)
        }
        bmp.recycle()
        return file
    }
}
