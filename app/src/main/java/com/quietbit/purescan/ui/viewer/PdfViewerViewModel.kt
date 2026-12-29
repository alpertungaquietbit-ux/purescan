package com.quietbit.purescan.ui.viewer

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quietbit.purescan.data.local.UriFileImporter
import com.quietbit.purescan.domain.model.CompressionLevel
import com.quietbit.purescan.domain.model.CompressionResult
import com.quietbit.purescan.domain.model.ScannedDocument
import com.quietbit.purescan.domain.repository.DocumentRepository
import com.quietbit.purescan.domain.repository.PdfEngine
import com.quietbit.purescan.domain.usecase.CompressPdfUseCase
import com.quietbit.purescan.ui.editor.EditorSessionStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import javax.inject.Named

data class PdfViewerUiState(
    val document: ScannedDocument? = null,
    val pageCount: Int = 0,
    val needsPassword: Boolean = false,
    val verifiedPassword: String? = null,
    val passwordError: Boolean = false,
    val isBusy: Boolean = false,
    val compressionResult: CompressionResult? = null,
    val readyToOpenEditor: Boolean = false
)

@HiltViewModel
class PdfViewerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val documentRepository: DocumentRepository,
    private val pdfEngine: PdfEngine,
    private val compressPdfUseCase: CompressPdfUseCase,
    private val editorSessionStore: EditorSessionStore,
    private val uriFileImporter: UriFileImporter,
    @Named("pagesDir") private val pagesDir: File
) : ViewModel() {

    private val documentId: Long = savedStateHandle.get<Long>("documentId") ?: 0L

    private val _uiState = MutableStateFlow(PdfViewerUiState())
    val uiState: StateFlow<PdfViewerUiState> = _uiState.asStateFlow()

    init {
        reloadDocument()
    }

    fun reloadDocument() {
        viewModelScope.launch {
            val doc = documentRepository.getDocumentById(documentId) ?: return@launch
            val file = File(doc.filePath)
            val locked = doc.isEncrypted || pdfEngine.isPdfEncrypted(file)
            val currentPassword = _uiState.value.verifiedPassword
            if (locked && currentPassword == null) {
                _uiState.update {
                    it.copy(
                        document = doc,
                        pageCount = doc.pageCount,
                        needsPassword = true
                    )
                }
            } else {
                val count = runCatching {
                    pdfEngine.getPageCount(file, currentPassword)
                }.getOrDefault(doc.pageCount)
                _uiState.update {
                    it.copy(
                        document = doc,
                        pageCount = count,
                        needsPassword = false,
                        passwordError = false
                    )
                }
            }
        }
    }

    fun submitViewPassword(password: String) {
        val doc = _uiState.value.document ?: return
        viewModelScope.launch {
            runCatching {
                pdfEngine.getPageCount(File(doc.filePath), password)
            }.fold(
                onSuccess = { count ->
                    _uiState.update {
                        it.copy(
                            pageCount = count,
                            verifiedPassword = password,
                            needsPassword = false,
                            passwordError = false
                        )
                    }
                },
                onFailure = {
                    _uiState.update { it.copy(passwordError = true) }
                }
            )
        }
    }

    suspend fun renderPage(pageIndex: Int): Bitmap? {
        val doc = _uiState.value.document ?: return null
        return pdfEngine.renderPageBitmap(
            pdfFile = File(doc.filePath),
            pageIndex = pageIndex,
            maxDimensionPx = 1400,
            password = _uiState.value.verifiedPassword
        )
    }

    fun compressCurrentDocument(level: CompressionLevel) {
        val doc = _uiState.value.document ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            compressPdfUseCase(
                inputFile = File(doc.filePath),
                outputTitle = "${doc.title}_compressed",
                level = level,
                folderId = doc.folderId
            ).fold(
                onSuccess = { res ->
                    _uiState.update { it.copy(isBusy = false, compressionResult = res) }
                },
                onFailure = {
                    _uiState.update { it.copy(isBusy = false) }
                }
            )
        }
    }

    fun prepareEditSession() {
        val doc = _uiState.value.document ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val extracted = pdfEngine.extractPagesToImages(
                pdfFile = File(doc.filePath),
                outputDir = pagesDir,
                maxDimensionPx = 2000
            )
            if (extracted.isNotEmpty()) {
                editorSessionStore.startNewSessionFromFiles(
                    imageFiles = extracted,
                    existingDocumentId = doc.id,
                    initialTitle = doc.title,
                    initialFolderId = doc.folderId
                )
                _uiState.update { it.copy(isBusy = false, readyToOpenEditor = true) }
            } else {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    fun consumeReadyToOpenEditor() {
        _uiState.update { it.copy(readyToOpenEditor = false) }
    }

    fun dismissCompressionResult() {
        _uiState.update { it.copy(compressionResult = null) }
    }

    suspend fun saveCopyToUri(targetUri: Uri): Boolean {
        val doc = _uiState.value.document ?: return false
        return uriFileImporter.exportPdfToTargetUri(File(doc.filePath), targetUri)
    }
}
