package com.quietbit.purescan.ui.signature

import android.graphics.Bitmap
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quietbit.purescan.domain.model.SavedSignature
import com.quietbit.purescan.domain.repository.DocumentRepository
import com.quietbit.purescan.domain.repository.PdfEngine
import com.quietbit.purescan.domain.usecase.ApplySignatureUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject

data class SignatureUiState(
    val documentId: Long = 0L,
    val pageIndex: Int = 0,
    val savedSignatures: List<SavedSignature> = emptyList(),
    val selectedSignature: SavedSignature? = null,
    val normalizedX: Float = 0.55f,
    val normalizedY: Float = 0.78f,
    val normalizedWidth: Float = 0.32f,
    val isApplying: Boolean = false,
    val appliedSuccess: Boolean = false
)

@HiltViewModel
class SignatureViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val documentRepository: DocumentRepository,
    private val pdfEngine: PdfEngine,
    private val applySignatureUseCase: ApplySignatureUseCase
) : ViewModel() {

    private val documentId: Long = savedStateHandle.get<Long>("documentId") ?: 0L
    private val pageIndex: Int = savedStateHandle.get<Int>("pageIndex") ?: 0

    private val _uiState = MutableStateFlow(
        SignatureUiState(documentId = documentId, pageIndex = pageIndex)
    )
    val uiState: StateFlow<SignatureUiState> = _uiState.asStateFlow()

    init {
        refreshSignatures()
    }

    private fun refreshSignatures() {
        viewModelScope.launch {
            val list = documentRepository.getSavedSignatures()
            _uiState.update { state ->
                state.copy(
                    savedSignatures = list,
                    selectedSignature = state.selectedSignature ?: list.firstOrNull()
                )
            }
        }
    }

    suspend fun loadTargetPageBitmap(): Bitmap? {
        val doc = documentRepository.getDocumentById(documentId) ?: return null
        return pdfEngine.renderPageBitmap(File(doc.filePath), pageIndex, maxDimensionPx = 1100)
    }

    fun saveDrawnSignatureBitmap(bitmap: Bitmap) {
        viewModelScope.launch {
            val bytes = ByteArrayOutputStream().use { bos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, bos)
                bos.toByteArray()
            }
            if (!bitmap.isRecycled) {
                bitmap.recycle()
            }
            val saved = documentRepository.saveSignaturePng(bytes)
            val list = documentRepository.getSavedSignatures()
            _uiState.update {
                it.copy(savedSignatures = list, selectedSignature = saved)
            }
        }
    }

    fun selectSignature(signature: SavedSignature) {
        _uiState.update { it.copy(selectedSignature = signature) }
    }

    fun deleteSignature(signature: SavedSignature) {
        viewModelScope.launch {
            documentRepository.deleteSignature(signature)
            val list = documentRepository.getSavedSignatures()
            _uiState.update { state ->
                val newSelected = if (state.selectedSignature?.id == signature.id) {
                    list.firstOrNull()
                } else {
                    state.selectedSignature
                }
                state.copy(savedSignatures = list, selectedSignature = newSelected)
            }
        }
    }

    fun updatePlacement(normalizedX: Float, normalizedY: Float) {
        _uiState.update {
            it.copy(
                normalizedX = normalizedX.coerceIn(0f, 1f),
                normalizedY = normalizedY.coerceIn(0f, 1f)
            )
        }
    }

    fun updateScale(normalizedWidth: Float) {
        _uiState.update {
            it.copy(normalizedWidth = normalizedWidth.coerceIn(0.12f, 0.75f))
        }
    }

    fun applySelectedSignature() {
        val current = _uiState.value
        val sig = current.selectedSignature ?: return
        if (current.isApplying) return

        viewModelScope.launch {
            _uiState.update { it.copy(isApplying = true) }
            applySignatureUseCase(
                documentId = current.documentId,
                pageIndex = current.pageIndex,
                signaturePngFile = File(sig.filePath),
                normalizedX = current.normalizedX,
                normalizedY = current.normalizedY,
                normalizedWidth = current.normalizedWidth
            ).fold(
                onSuccess = {
                    _uiState.update { it.copy(isApplying = false, appliedSuccess = true) }
                },
                onFailure = {
                    _uiState.update { it.copy(isApplying = false) }
                }
            )
        }
    }
}
