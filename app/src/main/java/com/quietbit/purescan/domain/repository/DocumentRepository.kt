package com.quietbit.purescan.domain.repository

import com.quietbit.purescan.domain.model.DocumentSortOrder
import com.quietbit.purescan.domain.model.Folder
import com.quietbit.purescan.domain.model.SavedSignature
import com.quietbit.purescan.domain.model.ScannedDocument
import kotlinx.coroutines.flow.Flow

interface DocumentRepository {
    fun observeDocuments(
        query: String,
        folderId: Long?,
        sortOrder: DocumentSortOrder
    ): Flow<List<ScannedDocument>>

    fun observeAllDocuments(): Flow<List<ScannedDocument>>

    suspend fun getDocumentById(id: Long): ScannedDocument?

    suspend fun insertDocument(document: ScannedDocument): Long

    suspend fun updateDocument(document: ScannedDocument)

    suspend fun renameDocument(id: Long, newTitle: String)

    suspend fun moveDocumentToFolder(documentId: Long, folderId: Long?)

    suspend fun deleteDocument(id: Long)

    fun observeFolders(): Flow<List<Folder>>

    suspend fun createFolder(name: String): Long

    suspend fun renameFolder(id: Long, newName: String)

    suspend fun deleteFolder(id: Long)

    suspend fun setDocumentTags(documentId: Long, tagNames: List<String>)

    suspend fun getSavedSignatures(): List<SavedSignature>

    suspend fun saveSignaturePng(pngBytes: ByteArray): SavedSignature

    suspend fun deleteSignature(signature: SavedSignature)

    suspend fun syncAllDocumentsToPublicFolder(forceAll: Boolean = false): Int
}
