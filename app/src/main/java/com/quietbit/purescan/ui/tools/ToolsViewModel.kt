package com.quietbit.purescan.ui.tools

import android.app.Activity
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quietbit.purescan.data.local.UriFileImporter
import com.quietbit.purescan.domain.model.CompressionLevel
import com.quietbit.purescan.domain.model.CompressionResult
import com.quietbit.purescan.domain.model.ScannedDocument
import com.quietbit.purescan.domain.repository.BillingRepository
import com.quietbit.purescan.domain.repository.DocumentRepository
import com.quietbit.purescan.domain.usecase.BatchOcrUseCase
import com.quietbit.purescan.domain.usecase.CompressPdfUseCase
import com.quietbit.purescan.domain.usecase.EncryptUnlockPdfUseCase
import com.quietbit.purescan.domain.usecase.GenerateNextTitleUseCase
import com.quietbit.purescan.domain.usecase.MergePdfsUseCase
import com.quietbit.purescan.domain.usecase.SplitPdfUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class SelectedPdfCandidate(
    val file: File,
    val displayTitle: String
)

data class ToolsUiState(
    val isProUnlocked: Boolean = false,
    val proPrice: String = "",
    val existingDocuments: List<ScannedDocument> = emptyList(),
    val isBusy: Boolean = false,
    val mergeCandidates: List<SelectedPdfCandidate> = emptyList(),
    val latestCompressionResult: CompressionResult? = null,
    val extractedOcrText: String? = null,
    val lastCreatedDocumentId: Long? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class ToolsViewModel @Inject constructor(
    documentRepository: DocumentRepository,
    private val billingRepository: BillingRepository,
    private val uriFileImporter: UriFileImporter,
    private val mergePdfsUseCase: MergePdfsUseCase,
    private val splitPdfUseCase: SplitPdfUseCase,
    private val compressPdfUseCase: CompressPdfUseCase,
    private val encryptUnlockPdfUseCase: EncryptUnlockPdfUseCase,
    private val batchOcrUseCase: BatchOcrUseCase,
    private val generateNextTitleUseCase: GenerateNextTitleUseCase
) : ViewModel() {

    private val internalState = MutableStateFlow(ToolsUiState())

    val uiState: StateFlow<ToolsUiState> = combine(
        internalState,
        billingRepository.isProUnlocked,
        billingRepository.proFormattedPrice,
        documentRepository.observeAllDocuments()
    ) { state, isPro, price, docs ->
        state.copy(
            isProUnlocked = isPro,
            proPrice = price,
            existingDocuments = docs
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ToolsUiState()
    )

    fun addMergeUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val imported = uris.mapNotNull { uriFileImporter.importPdfToTempCache(it) }
                .map { (file, name) -> SelectedPdfCandidate(file, name) }
            internalState.update { it.copy(mergeCandidates = it.mergeCandidates + imported) }
        }
    }

    fun addMergeDocument(doc: ScannedDocument) {
        val candidate = SelectedPdfCandidate(File(doc.filePath), doc.title)
        internalState.update { it.copy(mergeCandidates = it.mergeCandidates + candidate) }
    }

    fun moveMergeCandidate(index: Int, delta: Int) {
        internalState.update { current ->
            val list = current.mergeCandidates.toMutableList()
            val target = index + delta
            if (index in list.indices && target in list.indices) {
                val item = list.removeAt(index)
                list.add(target, item)
            }
            current.copy(mergeCandidates = list)
        }
    }

    fun removeMergeCandidate(index: Int) {
        internalState.update { current ->
            val list = current.mergeCandidates.toMutableList()
            if (index in list.indices) list.removeAt(index)
            current.copy(mergeCandidates = list)
        }
    }

    fun clearMergeCandidates() {
        internalState.update { it.copy(mergeCandidates = emptyList()) }
    }

    fun executeMerge(outputTitle: String) {
        val files = internalState.value.mergeCandidates.map { it.file }
        if (files.size < 2) return
        viewModelScope.launch {
            internalState.update { it.copy(isBusy = true, errorMessage = null) }
            val title = outputTitle.ifBlank { generateNextTitleUseCase() }
            val res = mergePdfsUseCase(files, title)
            res.fold(
                onSuccess = { created ->
                    internalState.update {
                        it.copy(
                            isBusy = false,
                            mergeCandidates = emptyList(),
                            lastCreatedDocumentId = created.id
                        )
                    }
                },
                onFailure = { err ->
                    internalState.update {
                        it.copy(isBusy = false, errorMessage = err.message ?: "Merge failed")
                    }
                }
            )
        }
    }

    fun executeSplit(
        sourceFile: File,
        bySinglePages: Boolean,
        rangeSpec: String,
        outputTitle: String
    ) {
        viewModelScope.launch {
            internalState.update { it.copy(isBusy = true, errorMessage = null) }
            val title = outputTitle.ifBlank { generateNextTitleUseCase() }
            if (bySinglePages) {
                splitPdfUseCase.splitIntoSinglePages(sourceFile, title).fold(
                    onSuccess = { createdList ->
                        internalState.update {
                            it.copy(
                                isBusy = false,
                                lastCreatedDocumentId = createdList.firstOrNull()?.id
                            )
                        }
                    },
                    onFailure = { err ->
                        internalState.update {
                            it.copy(isBusy = false, errorMessage = err.message ?: "Split failed")
                        }
                    }
                )
            } else {
                splitPdfUseCase.splitByRange(sourceFile, rangeSpec, title).fold(
                    onSuccess = { created ->
                        internalState.update {
                            it.copy(isBusy = false, lastCreatedDocumentId = created.id)
                        }
                    },
                    onFailure = { err ->
                        internalState.update {
                            it.copy(isBusy = false, errorMessage = err.message ?: "Invalid range")
                        }
                    }
                )
            }
        }
    }

    fun executeCompress(
        sourceFile: File,
        level: CompressionLevel,
        outputTitle: String
    ) {
        viewModelScope.launch {
            internalState.update { it.copy(isBusy = true, errorMessage = null) }
            val title = outputTitle.ifBlank { "${sourceFile.nameWithoutExtension}_compressed" }
            compressPdfUseCase(sourceFile, title, level).fold(
                onSuccess = { result ->
                    internalState.update {
                        it.copy(
                            isBusy = false,
                            latestCompressionResult = result
                        )
                    }
                },
                onFailure = { err ->
                    internalState.update {
                        it.copy(isBusy = false, errorMessage = err.message ?: "Compression failed")
                    }
                }
            )
        }
    }

    fun executeBatchOcr(sourceFile: File) {
        viewModelScope.launch {
            internalState.update { it.copy(isBusy = true, errorMessage = null) }
            batchOcrUseCase(sourceFile).fold(
                onSuccess = { text ->
                    internalState.update {
                        it.copy(isBusy = false, extractedOcrText = text)
                    }
                },
                onFailure = { err ->
                    internalState.update {
                        it.copy(isBusy = false, errorMessage = err.message ?: "OCR failed")
                    }
                }
            )
        }
    }

    fun executeSecurity(
        sourceFile: File,
        encryptMode: Boolean,
        password: String,
        outputTitle: String
    ) {
        viewModelScope.launch {
            internalState.update { it.copy(isBusy = true, errorMessage = null) }
            val title = outputTitle.ifBlank { generateNextTitleUseCase() }
            val result = if (encryptMode) {
                encryptUnlockPdfUseCase.encrypt(sourceFile, password, title)
            } else {
                encryptUnlockPdfUseCase.unlock(sourceFile, password, title)
            }
            result.fold(
                onSuccess = { created ->
                    internalState.update {
                        it.copy(isBusy = false, lastCreatedDocumentId = created.id)
                    }
                },
                onFailure = { err ->
                    internalState.update {
                        it.copy(isBusy = false, errorMessage = err.message ?: "Security operation failed")
                    }
                }
            )
        }
    }

    suspend fun importSingleExternalPdf(uri: Uri): SelectedPdfCandidate? {
        return uriFileImporter.importPdfToTempCache(uri)?.let { (file, name) ->
            SelectedPdfCandidate(file, name)
        }
    }

    fun purchasePro(activity: Activity) {
        viewModelScope.launch {
            billingRepository.purchasePro(activity)
        }
    }

    fun dismissCompressionResult() {
        internalState.update { it.copy(latestCompressionResult = null) }
    }

    fun dismissOcrResult() {
        internalState.update { it.copy(extractedOcrText = null) }
    }

    fun consumeLastCreatedDocument() {
        internalState.update { it.copy(lastCreatedDocumentId = null) }
    }

    fun clearError() {
        internalState.update { it.copy(errorMessage = null) }
    }
}
