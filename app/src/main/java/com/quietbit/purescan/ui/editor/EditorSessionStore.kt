package com.quietbit.purescan.ui.editor

import com.quietbit.purescan.domain.model.EditablePage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class EditorSeed(
    val pages: List<EditablePage>,
    val existingDocumentId: Long? = null,
    val initialTitle: String? = null,
    val initialFolderId: Long? = null
)

@Singleton
class EditorSessionStore @Inject constructor() {
    private val _seed = MutableStateFlow<EditorSeed?>(null)
    val seed: StateFlow<EditorSeed?> = _seed.asStateFlow()

    fun startNewSessionFromFiles(
        imageFiles: List<File>,
        existingDocumentId: Long? = null,
        initialTitle: String? = null,
        initialFolderId: Long? = null
    ) {
        val pages = imageFiles.map { file ->
            EditablePage(
                id = UUID.randomUUID().toString(),
                imagePath = file.absolutePath
            )
        }
        _seed.value = EditorSeed(
            pages = pages,
            existingDocumentId = existingDocumentId,
            initialTitle = initialTitle,
            initialFolderId = initialFolderId
        )
    }

    fun clear() {
        _seed.value = null
    }
}
