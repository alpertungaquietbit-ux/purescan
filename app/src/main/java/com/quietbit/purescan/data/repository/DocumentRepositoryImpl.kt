package com.quietbit.purescan.data.repository

import com.quietbit.purescan.data.local.DocumentTagCrossRef
import com.quietbit.purescan.data.local.FolderEntity
import com.quietbit.purescan.data.local.PureScanDao
import com.quietbit.purescan.data.local.TagEntity
import com.quietbit.purescan.data.local.toEntity
import com.quietbit.purescan.domain.model.DocumentSortOrder
import com.quietbit.purescan.domain.model.Folder
import com.quietbit.purescan.domain.model.SavedSignature
import com.quietbit.purescan.domain.model.ScannedDocument
import com.quietbit.purescan.domain.repository.DocumentRepository
import com.quietbit.purescan.domain.repository.PublicStorageExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

@Singleton
class DocumentRepositoryImpl @Inject constructor(
    private val dao: PureScanDao,
    @Named("signaturesDir") private val signaturesDir: File,
    private val publicStorageExporter: PublicStorageExporter? = null
) : DocumentRepository {

    override fun observeDocuments(
        query: String,
        folderId: Long?,
        sortOrder: DocumentSortOrder
    ): Flow<List<ScannedDocument>> {
        val normalizedQuery = query.trim().lowercase(Locale.getDefault())
        return dao.observeAllDocumentsWithTags().map { list ->
            val mapped = list.map { it.toDomain() }
                .filter { doc ->
                    val matchesFolder = folderId == null || doc.folderId == folderId
                    val matchesQuery = normalizedQuery.isEmpty() ||
                        doc.title.lowercase(Locale.getDefault()).contains(normalizedQuery) ||
                        doc.tags.any { it.name.lowercase(Locale.getDefault()).contains(normalizedQuery) }
                    matchesFolder && matchesQuery
                }

            when (sortOrder) {
                DocumentSortOrder.DATE_DESC -> mapped.sortedByDescending { it.updatedAt }
                DocumentSortOrder.NAME_ASC -> mapped.sortedBy { it.title.lowercase(Locale.getDefault()) }
                DocumentSortOrder.SIZE_DESC -> mapped.sortedByDescending { it.sizeBytes }
            }
        }
    }

    override fun observeAllDocuments(): Flow<List<ScannedDocument>> =
        dao.observeAllDocumentsWithTags().map { list -> list.map { it.toDomain() } }

    override suspend fun getDocumentById(id: Long): ScannedDocument? = withContext(Dispatchers.IO) {
        dao.getDocumentWithTagsById(id)?.toDomain()
    }

    override suspend fun insertDocument(document: ScannedDocument): Long = withContext(Dispatchers.IO) {
        val id = dao.insertDocument(document.toEntity())
        if (document.tags.isNotEmpty()) {
            setDocumentTags(id, document.tags.map { it.name })
        }
        syncSingleDocumentToPublic(
            docId = id,
            filePath = document.filePath,
            title = document.title,
            folderId = document.folderId,
            previousPublicUri = document.publicUri
        )
        id
    }

    override suspend fun updateDocument(document: ScannedDocument): Unit = withContext(Dispatchers.IO) {
        dao.updateDocument(document.toEntity())
        syncSingleDocumentToPublic(
            docId = document.id,
            filePath = document.filePath,
            title = document.title,
            folderId = document.folderId,
            previousPublicUri = document.publicUri
        )
    }

    override suspend fun renameDocument(id: Long, newTitle: String): Unit = withContext(Dispatchers.IO) {
        val cleaned = newTitle.trim()
        if (cleaned.isNotEmpty()) {
            val existing = dao.getDocumentWithTagsById(id)?.document
            dao.renameDocument(id, cleaned, System.currentTimeMillis())
            if (existing != null) {
                syncSingleDocumentToPublic(
                    docId = id,
                    filePath = existing.filePath,
                    title = cleaned,
                    folderId = existing.folderId,
                    previousPublicUri = existing.publicUri
                )
            }
        }
    }

    override suspend fun moveDocumentToFolder(documentId: Long, folderId: Long?): Unit =
        withContext(Dispatchers.IO) {
            val existing = dao.getDocumentWithTagsById(documentId)?.document
            dao.moveDocumentToFolder(documentId, folderId, System.currentTimeMillis())
            if (existing != null) {
                syncSingleDocumentToPublic(
                    docId = documentId,
                    filePath = existing.filePath,
                    title = existing.title,
                    folderId = folderId,
                    previousPublicUri = existing.publicUri
                )
            }
        }

    override suspend fun deleteDocument(id: Long): Unit = withContext(Dispatchers.IO) {
        val existing = dao.getDocumentWithTagsById(id)?.document
        dao.deleteDocumentById(id)
        existing?.let {
            runCatching { File(it.filePath).delete() }
            it.thumbnailPath?.let { thumb -> runCatching { File(thumb).delete() } }
            publicStorageExporter?.deletePublicCopy(it.publicUri)
        }
        Unit
    }

    override fun observeFolders(): Flow<List<Folder>> =
        dao.observeFoldersWithCount().map { list -> list.map { it.toDomain() } }

    override suspend fun createFolder(name: String): Long = withContext(Dispatchers.IO) {
        val cleaned = name.trim()
        require(cleaned.isNotEmpty()) { "Folder name cannot be empty" }
        dao.insertFolder(FolderEntity(name = cleaned, createdAt = System.currentTimeMillis()))
    }

    override suspend fun renameFolder(id: Long, newName: String): Unit = withContext(Dispatchers.IO) {
        val cleaned = newName.trim()
        if (cleaned.isNotEmpty()) {
            dao.renameFolder(id, cleaned)
            syncAllDocumentsToPublicFolder(forceAll = true)
        }
    }

    override suspend fun deleteFolder(id: Long): Unit = withContext(Dispatchers.IO) {
        dao.deleteFolderById(id)
        syncAllDocumentsToPublicFolder(forceAll = true)
        Unit
    }

    override suspend fun setDocumentTags(documentId: Long, tagNames: List<String>): Unit =
        withContext(Dispatchers.IO) {
            dao.clearTagsForDocument(documentId)
            val distinct = tagNames.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            for (tagName in distinct) {
                val existing = dao.getTagByName(tagName)
                val tagId = existing?.id ?: dao.insertTag(TagEntity(name = tagName))
                if (tagId > 0L) {
                    dao.insertDocumentTagCrossRef(DocumentTagCrossRef(documentId, tagId))
                }
            }
        }

    override suspend fun getSavedSignatures(): List<SavedSignature> = withContext(Dispatchers.IO) {
        if (!signaturesDir.exists()) return@withContext emptyList()
        signaturesDir.listFiles { file -> file.isFile && file.extension.equals("png", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            ?.map { file ->
                SavedSignature(
                    id = file.nameWithoutExtension,
                    filePath = file.absolutePath,
                    createdAt = file.lastModified()
                )
            }
            ?: emptyList()
    }

    override suspend fun saveSignaturePng(pngBytes: ByteArray): SavedSignature =
        withContext(Dispatchers.IO) {
            signaturesDir.mkdirs()
            val id = "sig_${UUID.randomUUID()}"
            val outFile = File(signaturesDir, "$id.png")
            outFile.writeBytes(pngBytes)
            SavedSignature(
                id = id,
                filePath = outFile.absolutePath,
                createdAt = outFile.lastModified()
            )
        }

    override suspend fun deleteSignature(signature: SavedSignature): Unit = withContext(Dispatchers.IO) {
        runCatching { File(signature.filePath).delete() }
        Unit
    }

    override suspend fun syncAllDocumentsToPublicFolder(forceAll: Boolean): Int =
        withContext(Dispatchers.IO) {
            val exporter = publicStorageExporter ?: return@withContext 0
            val allDocs = dao.getAllDocumentsSnapshot()
            var syncedCount = 0
            for (item in allDocs) {
                val entity = item.document
                val needsSync = forceAll || entity.publicUri.isNullOrBlank() || entity.publicPath.isNullOrBlank()
                if (!needsSync) continue
                val sourceFile = File(entity.filePath)
                if (!sourceFile.exists()) continue

                val folderName = entity.folderId?.let { dao.getFolderNameById(it) }
                val exported = exporter.exportToPublicDocuments(
                    sourcePdfFile = sourceFile,
                    title = entity.title,
                    folderName = folderName,
                    previousPublicUri = entity.publicUri
                )
                if (exported != null) {
                    dao.updateDocumentPublicExport(
                        id = entity.id,
                        publicUri = exported.uriString,
                        publicPath = exported.displayPath
                    )
                    syncedCount++
                }
            }
            syncedCount
        }

    private suspend fun syncSingleDocumentToPublic(
        docId: Long,
        filePath: String,
        title: String,
        folderId: Long?,
        previousPublicUri: String?
    ) {
        val exporter = publicStorageExporter ?: return
        val file = File(filePath)
        if (!file.exists()) return
        val folderName = folderId?.let { dao.getFolderNameById(it) }
        val exported = exporter.exportToPublicDocuments(
            sourcePdfFile = file,
            title = title,
            folderName = folderName,
            previousPublicUri = previousPublicUri
        )
        if (exported != null) {
            dao.updateDocumentPublicExport(
                id = docId,
                publicUri = exported.uriString,
                publicPath = exported.displayPath
            )
        }
    }
}
