package com.quietbit.purescan.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.quietbit.purescan.data.local.PureScanDatabase
import com.quietbit.purescan.domain.model.DocumentSortOrder
import com.quietbit.purescan.domain.model.ExportedPublicPdf
import com.quietbit.purescan.domain.model.ScannedDocument
import com.quietbit.purescan.domain.repository.PublicStorageExporter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class RoomDocumentRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var database: PureScanDatabase
    private lateinit var repository: DocumentRepositoryImpl
    private lateinit var publicDir: File

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PureScanDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        publicDir = tempFolder.newFolder("public_documents")
        val fakePublicExporter = object : PublicStorageExporter {
            override suspend fun exportToPublicDocuments(
                sourcePdfFile: File,
                title: String,
                folderName: String?,
                previousPublicUri: String?
            ): ExportedPublicPdf? {
                previousPublicUri?.let { File(it).delete() }
                val dir = if (!folderName.isNullOrBlank()) {
                    File(publicDir, folderName).apply { mkdirs() }
                } else {
                    publicDir
                }
                val out = File(dir, "$title.pdf")
                sourcePdfFile.copyTo(out, overwrite = true)
                val rel = if (!folderName.isNullOrBlank()) {
                    "Documents/PureScan/$folderName/$title.pdf"
                } else {
                    "Documents/PureScan/$title.pdf"
                }
                return ExportedPublicPdf(uriString = out.absolutePath, displayPath = rel)
            }

            override suspend fun deletePublicCopy(publicUri: String?) {
                publicUri?.let { File(it).delete() }
            }
        }
        repository = DocumentRepositoryImpl(
            dao = database.pureScanDao(),
            signaturesDir = tempFolder.newFolder("signatures"),
            publicStorageExporter = fakePublicExporter
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `folder creation search sorting tag filtering and file cleanup work end to end`() = runTest {
        val invoicesFolderId = repository.createFolder("Faturalar")
        val contractsFolderId = repository.createFolder("Sözleşmeler")

        val fileA = tempFolder.newFile("a.pdf").apply { writeBytes(ByteArray(1200)) }
        val fileB = tempFolder.newFile("b.pdf").apply { writeBytes(ByteArray(8400)) }
        val fileC = tempFolder.newFile("c.pdf").apply { writeBytes(ByteArray(3200)) }

        val idA = repository.insertDocument(
            ScannedDocument(
                title = "Elektrik Faturası",
                filePath = fileA.absolutePath,
                pageCount = 1,
                sizeBytes = 1200L,
                folderId = invoicesFolderId,
                createdAt = 1000L,
                updatedAt = 1000L
            )
        )
        val idB = repository.insertDocument(
            ScannedDocument(
                title = "Kira Sözleşmesi",
                filePath = fileB.absolutePath,
                pageCount = 4,
                sizeBytes = 8400L,
                folderId = contractsFolderId,
                createdAt = 2000L,
                updatedAt = 3000L
            )
        )
        val idC = repository.insertDocument(
            ScannedDocument(
                title = "Araç Sigorta Poliçesi",
                filePath = fileC.absolutePath,
                pageCount = 2,
                sizeBytes = 3200L,
                folderId = invoicesFolderId,
                createdAt = 2500L,
                updatedAt = 2000L
            )
        )

        repository.setDocumentTags(idC, listOf("kasko", "2026"))

        // Folder counts
        val folders = repository.observeFolders().first()
        assertThat(folders).hasSize(2)
        val invoiceFolder = folders.first { it.id == invoicesFolderId }
        assertThat(invoiceFolder.documentCount).isEqualTo(2)

        // Sort by size descending
        val bySize = repository.observeDocuments("", null, DocumentSortOrder.SIZE_DESC).first()
        assertThat(bySize.map { it.id }).containsExactly(idB, idC, idA).inOrder()

        // Sort by name ascending
        val byName = repository.observeDocuments("", null, DocumentSortOrder.NAME_ASC).first()
        assertThat(byName.map { it.id }).containsExactly(idC, idA, idB).inOrder()

        // Search by tag name
        val tagSearch = repository.observeDocuments("kasko", null, DocumentSortOrder.DATE_DESC).first()
        assertThat(tagSearch).hasSize(1)
        assertThat(tagSearch.first().id).isEqualTo(idC)

        // Filter by folder
        val folderFiltered = repository.observeDocuments("", contractsFolderId, DocumentSortOrder.DATE_DESC).first()
        assertThat(folderFiltered.map { it.id }).containsExactly(idB)

        // Rename & move also syncs public Documents/PureScan folder
        repository.renameDocument(idA, "Su Faturası")
        repository.moveDocumentToFolder(idA, contractsFolderId)
        val updatedA = repository.getDocumentById(idA)
        assertThat(updatedA?.title).isEqualTo("Su Faturası")
        assertThat(updatedA?.folderId).isEqualTo(contractsFolderId)
        assertThat(updatedA?.publicPath).isEqualTo("Documents/PureScan/Sözleşmeler/Su Faturası.pdf")
        assertThat(File(publicDir, "Sözleşmeler/Su Faturası.pdf").exists()).isTrue()

        // Deleting folder sets folderId to null instead of deleting documents
        repository.deleteFolder(contractsFolderId)
        assertThat(repository.getDocumentById(idB)?.folderId).isNull()

        // Deleting document deletes underlying PDF file AND public copy too
        assertThat(fileA.exists()).isTrue()
        val publicFileBeforeDelete = updatedA?.publicUri?.let { File(it) }
        repository.deleteDocument(idA)
        assertThat(repository.getDocumentById(idA)).isNull()
        assertThat(fileA.exists()).isFalse()
        assertThat(publicFileBeforeDelete?.exists()).isFalse()
    }

    @Test
    fun `saved signatures are stored listed and deleted properly`() = runTest {
        val saved = repository.saveSignaturePng(byteArrayOf(1, 2, 3, 4))
        assertThat(File(saved.filePath).exists()).isTrue()

        val list = repository.getSavedSignatures()
        assertThat(list).hasSize(1)
        assertThat(list.first().id).isEqualTo(saved.id)

        repository.deleteSignature(saved)
        assertThat(repository.getSavedSignatures()).isEmpty()
    }
}
