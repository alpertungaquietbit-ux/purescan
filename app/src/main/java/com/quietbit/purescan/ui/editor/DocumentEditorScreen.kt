package com.quietbit.purescan.ui.editor

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.quietbit.purescan.R
import com.quietbit.purescan.data.pdf.ImageFilterProcessor
import com.quietbit.purescan.domain.model.PageFilter
import com.quietbit.purescan.domain.model.PdfQuality
import com.quietbit.purescan.ui.common.LocalFileThumbnail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentEditorScreen(
    uiState: DocumentEditorUiState,
    onSelectPage: (Int) -> Unit,
    onRotatePage: () -> Unit,
    onSelectFilter: (PageFilter) -> Unit,
    onContrastChange: (Float) -> Unit,
    onDeletePage: () -> Unit,
    onMovePage: (Int, Int) -> Unit,
    onAppendGalleryUris: (List<Uri>) -> Unit,
    onRequestScanMorePages: () -> Unit,
    onDraftTitleChange: (String) -> Unit,
    onSelectFolder: (Long?) -> Unit,
    onSelectQuality: (PdfQuality) -> Unit,
    onSaveDocument: () -> Unit,
    onDocumentSaved: (Long) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val filterProcessor = remember { ImageFilterProcessor() }
    var showSaveSheet by remember { mutableStateOf(false) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 30)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onAppendGalleryUris(uris)
        }
    }

    LaunchedEffect(uiState.savedDocumentId) {
        val docId = uiState.savedDocumentId
        if (docId != null) {
            onDocumentSaved(docId)
        }
    }

    LaunchedEffect(uiState.pages.isEmpty()) {
        // Stay on editor if still loading, allow user to add pages if all were deleted
    }

    val currentPage = uiState.currentPage
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(
        currentPage?.id,
        currentPage?.imagePath,
        currentPage?.rotationDegrees,
        currentPage?.filter,
        currentPage?.contrast
    ) {
        val page = currentPage
        if (page == null) {
            previewBitmap = null
        } else {
            val generated = withContext(Dispatchers.IO) {
                runCatching {
                    filterProcessor.loadAndProcessPage(page, maxDimensionPx = 1100)
                }.getOrNull()
            }
            val old = previewBitmap
            previewBitmap = generated
            if (old != null && old !== generated && !old.isRecycled) {
                old.recycle()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            previewBitmap?.let { bmp ->
                if (!bmp.isRecycled) bmp.recycle()
            }
        }
    }

    Scaffold(
        modifier = modifier.testTag("document_editor_screen"),
        topBar = {
            TopAppBar(
                title = {
                    val countSuffix = if (uiState.pages.isNotEmpty()) {
                        " (${uiState.selectedIndex + 1}/${uiState.pages.size})"
                    } else {
                        ""
                    }
                    Text(
                        text = stringResource(R.string.editor_title) + countSuffix,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = null
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onRequestScanMorePages) {
                        Icon(
                            imageVector = Icons.Outlined.AddAPhoto,
                            contentDescription = stringResource(R.string.action_add_page_camera)
                        )
                    }
                    IconButton(
                        onClick = {
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AddPhotoAlternate,
                            contentDescription = stringResource(R.string.action_add_page_gallery)
                        )
                    }
                    Button(
                        onClick = { showSaveSheet = true },
                        enabled = uiState.pages.isNotEmpty() && !uiState.isSaving,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("btn_open_save_sheet")
                    ) {
                        Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_save_pdf))
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Main Active Page Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(12.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                val bmp = previewBitmap
                if (bmp != null && !bmp.isRecycled) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                    )
                } else if (uiState.pages.isEmpty()) {
                    Button(
                        onClick = {
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    ) {
                        Text(stringResource(R.string.action_add_page_gallery))
                    }
                } else {
                    CircularProgressIndicator()
                }
            }

            // Filter & Page Manipulation Controls
            if (currentPage != null) {
                Surface(
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Filter selector + Rotate / Reorder / Delete actions
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = currentPage.filter == PageFilter.ORIGINAL,
                                    onClick = { onSelectFilter(PageFilter.ORIGINAL) },
                                    label = { Text(stringResource(R.string.filter_original)) }
                                )
                                FilterChip(
                                    selected = currentPage.filter == PageFilter.BLACK_AND_WHITE,
                                    onClick = { onSelectFilter(PageFilter.BLACK_AND_WHITE) },
                                    label = { Text(stringResource(R.string.filter_bw)) }
                                )
                                FilterChip(
                                    selected = currentPage.filter == PageFilter.GRAYSCALE,
                                    onClick = { onSelectFilter(PageFilter.GRAYSCALE) },
                                    label = { Text(stringResource(R.string.filter_grayscale)) }
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.contrast_label),
                                style = MaterialTheme.typography.labelMedium
                            )
                            Slider(
                                value = currentPage.contrast,
                                onValueChange = onContrastChange,
                                valueRange = 0.6f..1.8f,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 12.dp)
                            )
                            IconButton(
                                onClick = {
                                    if (uiState.selectedIndex > 0) {
                                        onMovePage(uiState.selectedIndex, uiState.selectedIndex - 1)
                                    }
                                },
                                enabled = uiState.selectedIndex > 0
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                                    contentDescription = stringResource(R.string.action_move_left)
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (uiState.selectedIndex < uiState.pages.lastIndex) {
                                        onMovePage(uiState.selectedIndex, uiState.selectedIndex + 1)
                                    }
                                },
                                enabled = uiState.selectedIndex < uiState.pages.lastIndex
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = stringResource(R.string.action_move_right)
                                )
                            }
                            IconButton(onClick = onRotatePage) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.RotateRight,
                                    contentDescription = stringResource(R.string.action_rotate_90)
                                )
                            }
                            IconButton(onClick = onDeletePage) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = stringResource(R.string.action_delete_page),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        // Drag-and-Drop Reorderable Thumbnail Strip
                        val itemStepPx = with(LocalDensity.current) { 74.dp.toPx() }
                        var draggedPageId by remember { mutableStateOf<String?>(null) }
                        var dragOffsetX by remember { mutableFloatStateOf(0f) }

                        LazyRow(
                            contentPadding = PaddingValues(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            itemsIndexed(uiState.pages, key = { _, page -> page.id }) { index, page ->
                                val isSelected = index == uiState.selectedIndex
                                val isDragged = draggedPageId == page.id
                                Box(
                                    modifier = Modifier
                                        .zIndex(if (isDragged) 2f else 0f)
                                        .offset {
                                            IntOffset(
                                                x = if (isDragged) dragOffsetX.roundToInt() else 0,
                                                y = 0
                                            )
                                        }
                                        .size(width = 64.dp, height = 82.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(
                                            width = if (isSelected) 2.5.dp else 1.dp,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outline
                                            },
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable { onSelectPage(index) }
                                        .pointerInput(page.id, uiState.pages.size) {
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = {
                                                    draggedPageId = page.id
                                                    dragOffsetX = 0f
                                                },
                                                onDragEnd = {
                                                    draggedPageId = null
                                                    dragOffsetX = 0f
                                                },
                                                onDragCancel = {
                                                    draggedPageId = null
                                                    dragOffsetX = 0f
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragOffsetX += dragAmount.x
                                                    val currentIdx = uiState.pages.indexOfFirst { it.id == page.id }
                                                    if (currentIdx >= 0 && dragOffsetX > itemStepPx && currentIdx < uiState.pages.lastIndex) {
                                                        onMovePage(currentIdx, currentIdx + 1)
                                                        dragOffsetX -= itemStepPx
                                                    } else if (currentIdx > 0 && dragOffsetX < -itemStepPx) {
                                                        onMovePage(currentIdx, currentIdx - 1)
                                                        dragOffsetX += itemStepPx
                                                    }
                                                }
                                            )
                                        }
                                ) {
                                    LocalFileThumbnail(
                                        filePath = page.imagePath,
                                        contentDescription = "${index + 1}",
                                        maxDimensionPx = 200,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Surface(
                                        color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.65f),
                                        shape = RoundedCornerShape(bottomEnd = 8.dp),
                                        modifier = Modifier.align(Alignment.TopStart)
                                    ) {
                                        Text(
                                            text = "${index + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.inverseOnSurface,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Single Save PDF Bottom Sheet
    if (showSaveSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSaveSheet = false },
            modifier = Modifier.testTag("save_pdf_bottom_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.save_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = uiState.draftTitle,
                    onValueChange = onDraftTitleChange,
                    singleLine = true,
                    label = { Text(stringResource(R.string.output_filename_label)) },
                    modifier = Modifier.fillMaxWidth()
                )

                if (uiState.folders.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.select_folder_label),
                        style = MaterialTheme.typography.labelLarge
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = uiState.selectedFolderId == null,
                                onClick = { onSelectFolder(null) },
                                label = { Text(stringResource(R.string.folder_all)) }
                            )
                        }
                        itemsIndexed(uiState.folders) { _, folder ->
                            FilterChip(
                                selected = uiState.selectedFolderId == folder.id,
                                onClick = { onSelectFolder(folder.id) },
                                label = { Text(folder.name) }
                            )
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.quality_label),
                    style = MaterialTheme.typography.labelLarge
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = uiState.selectedQuality == PdfQuality.STANDARD,
                        onClick = { onSelectQuality(PdfQuality.STANDARD) },
                        label = { Text(stringResource(R.string.quality_standard)) }
                    )
                    FilterChip(
                        selected = uiState.selectedQuality == PdfQuality.HIGH,
                        onClick = { onSelectQuality(PdfQuality.HIGH) },
                        label = { Text(stringResource(R.string.quality_high)) }
                    )
                    FilterChip(
                        selected = uiState.selectedQuality == PdfQuality.MAXIMUM,
                        onClick = { onSelectQuality(PdfQuality.MAXIMUM) },
                        label = { Text(stringResource(R.string.quality_max)) }
                    )
                }

                Button(
                    onClick = {
                        showSaveSheet = false
                        onSaveDocument()
                    },
                    enabled = !uiState.isSaving && uiState.pages.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_confirm_save_pdf")
                ) {
                    Text(stringResource(R.string.action_save_pdf))
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
