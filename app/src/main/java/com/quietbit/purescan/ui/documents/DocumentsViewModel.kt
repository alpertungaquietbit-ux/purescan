package com.quietbit.purescan.ui.documents

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quietbit.purescan.data.local.UriFileImporter
import com.quietbit.purescan.domain.model.DocumentSortOrder
import com.quietbit.purescan.domain.model.Folder
import com.quietbit.purescan.domain.model.ScannedDocument
import com.quietbit.purescan.domain.repository.DocumentRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class DocumentsUiState(
    val searchQuery: String = "",
    val selectedFolderId: Long? = null,
    val sortOrder: DocumentSortOrder = DocumentSortOrder.DATE_DESC,
    val folders: List<Folder> = emptyList(),
    val documents: List<ScannedDocument> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DocumentsViewModel @Inject constructor(
    private val documentRepository: DocumentRepository,
    private val uriFileImporter: UriFileImporter
) : ViewModel() {

    init {
        viewModelScope.launch {
            runCatching { documentRepository.syncAllDocumentsToPublicFolder(forceAll = false) }
        }
    }

    private val searchQuery = MutableStateFlow("")
    private val selectedFolderId = MutableStateFlow<Long?>(null)
    private val sortOrder = MutableStateFlow(DocumentSortOrder.DATE_DESC)

    private val filteredDocuments = combine(
        searchQuery,
        selectedFolderId,
        sortOrder
    ) { query, folderId, sort ->
        Triple(query, folderId, sort)
    }.flatMapLatest { (query, folderId, sort) ->
        documentRepository.observeDocuments(query, folderId, sort)
    }

    val uiState: StateFlow<DocumentsUiState> = combine(
        searchQuery,
        selectedFolderId,
        sortOrder,
        documentRepository.observeFolders(),
        filteredDocuments
    ) { query, folderId, sort, folders, docs ->
        DocumentsUiState(
            searchQuery = query,
            selectedFolderId = folderId,
            sortOrder = sort,
            folders = folders,
            documents = docs
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DocumentsUiState()
    )

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onSelectFolder(folderId: Long?) {
        selectedFolderId.value = folderId
    }

    fun onSortOrderChange(newSortOrder: DocumentSortOrder) {
        sortOrder.value = newSortOrder
    }

    fun createFolder(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            runCatching { documentRepository.createFolder(name) }
        }
    }

    fun renameFolder(folderId: Long, newName: String) {
        if (newName.isBlank()) return
        viewModelScope.launch {
            documentRepository.renameFolder(folderId, newName)
        }
    }

    fun deleteFolder(folderId: Long) {
        viewModelScope.launch {
            if (selectedFolderId.value == folderId) {
                selectedFolderId.value = null
            }
            documentRepository.deleteFolder(folderId)
        }
    }

    fun renameDocument(documentId: Long, newTitle: String) {
        if (newTitle.isBlank()) return
        viewModelScope.launch {
            documentRepository.renameDocument(documentId, newTitle)
        }
    }

    fun moveDocumentToFolder(documentId: Long, folderId: Long?) {
        viewModelScope.launch {
            documentRepository.moveDocumentToFolder(documentId, folderId)
        }
    }

    fun deleteDocument(documentId: Long) {
        viewModelScope.launch {
            documentRepository.deleteDocument(documentId)
        }
    }

    suspend fun saveDocumentCopyToUri(document: ScannedDocument, targetUri: Uri): Boolean {
        return uriFileImporter.exportPdfToTargetUri(File(document.filePath), targetUri)
    }
}
