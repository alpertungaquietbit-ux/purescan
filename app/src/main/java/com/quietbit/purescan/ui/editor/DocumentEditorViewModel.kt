package com.quietbit.purescan.ui.editor

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quietbit.purescan.data.local.UriFileImporter
import com.quietbit.purescan.domain.model.EditablePage
import com.quietbit.purescan.domain.model.Folder
import com.quietbit.purescan.domain.model.PageFilter
import com.quietbit.purescan.domain.model.PdfQuality
import com.quietbit.purescan.domain.repository.DocumentRepository
import com.quietbit.purescan.domain.repository.SettingsRepository
import com.quietbit.purescan.domain.usecase.GenerateNextTitleUseCase
import com.quietbit.purescan.domain.usecase.SaveEditedDocumentUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import javax.inject.Inject

data class DocumentEditorUiState(
    val pages: List<EditablePage> = emptyList(),
    val selectedIndex: Int = 0,
    val existingDocumentId: Long? = null,
    val draftTitle: String = "",
    val selectedFolderId: Long? = null,
    val selectedQuality: PdfQuality = PdfQuality.HIGH,
    val folders: List<Folder> = emptyList(),
    val isSaving: Boolean = false,
    val savedDocumentId: Long? = null,
    val errorMessage: String? = null
) {
    val currentPage: EditablePage?
        get() = pages.getOrNull(selectedIndex)
}

@HiltViewModel
class DocumentEditorViewModel @Inject constructor(
    private val sessionStore: EditorSessionStore,
    private val uriFileImporter: UriFileImporter,
    documentRepository: DocumentRepository,
    private val settingsRepository: SettingsRepository,
    private val generateNextTitleUseCase: GenerateNextTitleUseCase,
    private val saveEditedDocumentUseCase: SaveEditedDocumentUseCase
) : ViewModel() {

    private val internalState = MutableStateFlow(DocumentEditorUiState())

    val uiState: StateFlow<DocumentEditorUiState> = combine(
        internalState,
        documentRepository.observeFolders()
    ) { state, folders ->
        state.copy(folders = folders)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DocumentEditorUiState()
    )

    init {
        viewModelScope.launch {
            val defaultQuality = settingsRepository.settingsFlow.first().defaultQuality
            val seed = sessionStore.seed.value
            val suggestedTitle = seed?.initialTitle ?: generateNextTitleUseCase()
            internalState.update {
                it.copy(
                    pages = seed?.pages.orEmpty(),
                    selectedIndex = 0,
                    existingDocumentId = seed?.existingDocumentId,
                    draftTitle = suggestedTitle,
                    selectedFolderId = seed?.initialFolderId,
                    selectedQuality = defaultQuality
                )
            }
        }
    }

    fun selectPage(index: Int) {
        internalState.update { state ->
            if (index in state.pages.indices) state.copy(selectedIndex = index) else state
        }
    }

    fun rotateCurrentPage() {
        updateCurrentPage { page ->
            page.copy(rotationDegrees = (page.rotationDegrees + 90) % 360)
        }
    }

    fun setCurrentFilter(filter: PageFilter) {
        updateCurrentPage { page -> page.copy(filter = filter) }
    }

    fun setCurrentContrast(contrast: Float) {
        updateCurrentPage { page -> page.copy(contrast = contrast.coerceIn(0.5f, 2.0f)) }
    }

    fun deleteCurrentPage() {
        internalState.update { state ->
            if (state.pages.isEmpty()) return@update state
            val mutable = state.pages.toMutableList()
            val idx = state.selectedIndex.coerceIn(mutable.indices)
            mutable.removeAt(idx)
            val newSelected = (idx - 1).coerceAtLeast(0).coerceAtMost((mutable.size - 1).coerceAtLeast(0))
            state.copy(pages = mutable, selectedIndex = newSelected)
        }
    }

    fun movePage(fromIndex: Int, toIndex: Int) {
        internalState.update { state ->
            if (fromIndex !in state.pages.indices || toIndex !in state.pages.indices || fromIndex == toIndex) {
                return@update state
            }
            val mutable = state.pages.toMutableList()
            val moved = mutable.removeAt(fromIndex)
            mutable.add(toIndex, moved)
            state.copy(pages = mutable, selectedIndex = toIndex)
        }
    }

    fun appendImageUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val files = uriFileImporter.importImagesToPagesDir(uris)
            appendImageFiles(files)
        }
    }

    fun appendImageFiles(files: List<File>) {
        if (files.isEmpty()) return
        internalState.update { state ->
            val added = files.map { file ->
                EditablePage(
                    id = UUID.randomUUID().toString(),
                    imagePath = file.absolutePath
                )
            }
            val combined = state.pages + added
            state.copy(
                pages = combined,
                selectedIndex = combined.lastIndex.coerceAtLeast(0)
            )
        }
    }

    fun updateDraftTitle(title: String) {
        internalState.update { it.copy(draftTitle = title) }
    }

    fun selectFolder(folderId: Long?) {
        internalState.update { it.copy(selectedFolderId = folderId) }
    }

    fun selectQuality(quality: PdfQuality) {
        internalState.update { it.copy(selectedQuality = quality) }
    }

    fun saveDocument() {
        val current = internalState.value
        if (current.pages.isEmpty() || current.isSaving) return
        viewModelScope.launch {
            internalState.update { it.copy(isSaving = true, errorMessage = null) }
            val result = saveEditedDocumentUseCase(
                pages = current.pages,
                title = current.draftTitle,
                folderId = current.selectedFolderId,
                quality = current.selectedQuality,
                existingDocumentId = current.existingDocumentId
            )
            result.fold(
                onSuccess = { doc ->
                    sessionStore.clear()
                    internalState.update {
                        it.copy(isSaving = false, savedDocumentId = doc.id)
                    }
                },
                onFailure = { err ->
                    internalState.update {
                        it.copy(isSaving = false, errorMessage = err.message ?: "Failed to save PDF")
                    }
                }
            )
        }
    }

    private fun updateCurrentPage(transform: (EditablePage) -> EditablePage) {
        internalState.update { state ->
            val idx = state.selectedIndex
            if (idx !in state.pages.indices) return@update state
            val mutable = state.pages.toMutableList()
            mutable[idx] = transform(mutable[idx])
            state.copy(pages = mutable)
        }
    }
}
