package com.quietbit.purescan.ui.tools

import android.app.Activity
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CallMerge
import androidx.compose.material.icons.automirrored.outlined.CallSplit
import androidx.compose.material.icons.automirrored.outlined.TextSnippet
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EnhancedEncryption
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.quietbit.purescan.R
import com.quietbit.purescan.domain.model.CompressionLevel
import com.quietbit.purescan.domain.model.ScannedDocument
import com.quietbit.purescan.ui.common.FormatUtils
import com.quietbit.purescan.ui.common.ProBadge
import com.quietbit.purescan.ui.common.ProUnlockBottomSheet
import com.quietbit.purescan.ui.common.ShareHelper
import kotlinx.coroutines.launch
import java.io.File

private enum class ActiveToolSheet {
    NONE,
    MERGE,
    SPLIT,
    COMPRESS,
    OCR,
    SECURITY
}

private data class ToolCardModel(
    val id: String,
    val titleRes: Int,
    val descRes: Int,
    val icon: ImageVector,
    val requiresPro: Boolean,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsScreen(
    uiState: ToolsUiState,
    onAddMergeUris: (List<Uri>) -> Unit,
    onAddMergeDocument: (ScannedDocument) -> Unit,
    onMoveMergeCandidate: (Int, Int) -> Unit,
    onRemoveMergeCandidate: (Int) -> Unit,
    onExecuteMerge: (String) -> Unit,
    onExecuteSplit: (File, Boolean, String, String) -> Unit,
    onExecuteCompress: (File, CompressionLevel, String) -> Unit,
    onExecuteOcr: (File) -> Unit,
    onExecuteSecurity: (File, Boolean, String, String) -> Unit,
    onImportSingleExternalPdf: suspend (Uri) -> SelectedPdfCandidate?,
    onImagesPickedForPdf: (List<Uri>) -> Unit,
    onPurchasePro: (Activity) -> Unit,
    onOpenDocument: (Long) -> Unit,
    onDismissCompressionResult: () -> Unit,
    onDismissOcrResult: () -> Unit,
    onConsumeLastCreatedDocument: () -> Unit,
    onClearError: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeSheet by remember { mutableStateOf(ActiveToolSheet.NONE) }
    var showProSheet by remember { mutableStateOf(false) }
    var selectedTargetPdf by remember { mutableStateOf<SelectedPdfCandidate?>(null) }

    val multiplePdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        onAddMergeUris(uris)
    }

    val singlePdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                selectedTargetPdf = onImportSingleExternalPdf(uri)
            }
        }
    }

    val multipleImagesPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 50)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onImagesPickedForPdf(uris)
        }
    }

    LaunchedEffect(uiState.lastCreatedDocumentId) {
        val docId = uiState.lastCreatedDocumentId
        if (docId != null) {
            activeSheet = ActiveToolSheet.NONE
            onConsumeLastCreatedDocument()
            onOpenDocument(docId)
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        val err = uiState.errorMessage
        if (!err.isNullOrBlank()) {
            snackbarHostState.showSnackbar(err)
            onClearError()
        }
    }

    val tools = listOf(
        ToolCardModel(
            id = "merge",
            titleRes = R.string.tool_merge_title,
            descRes = R.string.tool_merge_desc,
            icon = Icons.AutoMirrored.Outlined.CallMerge,
            requiresPro = false,
            onClick = { activeSheet = ActiveToolSheet.MERGE }
        ),
        ToolCardModel(
            id = "split",
            titleRes = R.string.tool_split_title,
            descRes = R.string.tool_split_desc,
            icon = Icons.AutoMirrored.Outlined.CallSplit,
            requiresPro = false,
            onClick = {
                selectedTargetPdf = uiState.existingDocuments.firstOrNull()?.let {
                    SelectedPdfCandidate(File(it.filePath), it.title)
                }
                activeSheet = ActiveToolSheet.SPLIT
            }
        ),
        ToolCardModel(
            id = "compress",
            titleRes = R.string.tool_compress_title,
            descRes = R.string.tool_compress_desc,
            icon = Icons.Outlined.Compress,
            requiresPro = false,
            onClick = {
                selectedTargetPdf = uiState.existingDocuments.firstOrNull()?.let {
                    SelectedPdfCandidate(File(it.filePath), it.title)
                }
                activeSheet = ActiveToolSheet.COMPRESS
            }
        ),
        ToolCardModel(
            id = "image_to_pdf",
            titleRes = R.string.tool_image_to_pdf_title,
            descRes = R.string.tool_image_to_pdf_desc,
            icon = Icons.Outlined.PhotoLibrary,
            requiresPro = false,
            onClick = {
                multipleImagesPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
        ),
        ToolCardModel(
            id = "ocr",
            titleRes = R.string.tool_ocr_title,
            descRes = R.string.tool_ocr_desc,
            icon = Icons.AutoMirrored.Outlined.TextSnippet,
            requiresPro = true,
            onClick = {
                if (!uiState.isProUnlocked) {
                    showProSheet = true
                } else {
                    selectedTargetPdf = uiState.existingDocuments.firstOrNull()?.let {
                        SelectedPdfCandidate(File(it.filePath), it.title)
                    }
                    activeSheet = ActiveToolSheet.OCR
                }
            }
        ),
        ToolCardModel(
            id = "security",
            titleRes = R.string.tool_security_title,
            descRes = R.string.tool_security_desc,
            icon = Icons.Outlined.EnhancedEncryption,
            requiresPro = true,
            onClick = {
                if (!uiState.isProUnlocked) {
                    showProSheet = true
                } else {
                    selectedTargetPdf = uiState.existingDocuments.firstOrNull()?.let {
                        SelectedPdfCandidate(File(it.filePath), it.title)
                    }
                    activeSheet = ActiveToolSheet.SECURITY
                }
            }
        )
    )

    Scaffold(
        modifier = modifier.testTag("tools_screen"),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.tools_title),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.tools_subtitle),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = stringResource(R.string.action_settings)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("tools_grid")
            ) {
                items(tools, key = { it.id }) { tool ->
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 152.dp)
                            .clickable(onClick = tool.onClick)
                            .testTag("tool_card_${tool.id}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = tool.icon,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }

                                if (tool.requiresPro && !uiState.isProUnlocked) {
                                    ProBadge()
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Column {
                                Text(
                                    text = stringResource(tool.titleRes),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(tool.descRes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.isBusy) {
                Surface(
                    color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.status_processing),
                            color = MaterialTheme.colorScheme.inverseOnSurface,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }

    // Merge Bottom Sheet
    if (activeSheet == ActiveToolSheet.MERGE) {
        var outputName by remember { mutableStateOf("Merged_PDF") }
        ModalBottomSheet(onDismissRequest = { activeSheet = ActiveToolSheet.NONE }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.tool_merge_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.merge_order_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { multiplePdfPicker.launch(arrayOf("application/pdf")) }
                    ) {
                        Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.merge_select_pdfs))
                    }
                }

                if (uiState.existingDocuments.isNotEmpty()) {
                    LazyColumn(modifier = Modifier.heightIn(max = 120.dp)) {
                        itemsIndexed(uiState.existingDocuments) { _, doc ->
                            TextButton(
                                onClick = { onAddMergeDocument(doc) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("+ ${doc.title} (${doc.pageCount}p)", modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }

                LazyColumn(modifier = Modifier.heightIn(max = 180.dp)) {
                    itemsIndexed(uiState.mergeCandidates) { idx, item ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${idx + 1}. ${item.displayTitle}",
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            IconButton(
                                onClick = { onMoveMergeCandidate(idx, -1) },
                                enabled = idx > 0
                            ) {
                                Icon(Icons.Outlined.ArrowUpward, contentDescription = null)
                            }
                            IconButton(
                                onClick = { onMoveMergeCandidate(idx, 1) },
                                enabled = idx < uiState.mergeCandidates.lastIndex
                            ) {
                                Icon(Icons.Outlined.ArrowDownward, contentDescription = null)
                            }
                            IconButton(onClick = { onRemoveMergeCandidate(idx) }) {
                                Icon(Icons.Outlined.Delete, contentDescription = null)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = outputName,
                    onValueChange = { outputName = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.output_filename_label)) },
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = { onExecuteMerge(outputName) },
                    enabled = uiState.mergeCandidates.size >= 2 && !uiState.isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.action_merge_create))
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Split Bottom Sheet
    if (activeSheet == ActiveToolSheet.SPLIT) {
        var singlePagesMode by remember { mutableStateOf(false) }
        var rangeText by remember { mutableStateOf("1") }
        var outputName by remember { mutableStateOf("Split_PDF") }

        ModalBottomSheet(onDismissRequest = { activeSheet = ActiveToolSheet.NONE }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.tool_split_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                PdfSourceSelectorSection(
                    selected = selectedTargetPdf,
                    existingDocuments = uiState.existingDocuments,
                    onPickExternal = { singlePdfPicker.launch(arrayOf("application/pdf")) },
                    onSelectExisting = {
                        selectedTargetPdf = SelectedPdfCandidate(File(it.filePath), it.title)
                    }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !singlePagesMode,
                        onClick = { singlePagesMode = false },
                        label = { Text(stringResource(R.string.split_mode_range)) }
                    )
                    FilterChip(
                        selected = singlePagesMode,
                        onClick = { singlePagesMode = true },
                        label = { Text(stringResource(R.string.split_mode_single)) }
                    )
                }
                if (!singlePagesMode) {
                    OutlinedTextField(
                        value = rangeText,
                        onValueChange = { rangeText = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.split_range_hint)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = outputName,
                    onValueChange = { outputName = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.output_filename_label)) },
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        selectedTargetPdf?.let {
                            onExecuteSplit(it.file, singlePagesMode, rangeText, outputName)
                        }
                    },
                    enabled = selectedTargetPdf != null && !uiState.isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.action_split_create))
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Compress Bottom Sheet
    if (activeSheet == ActiveToolSheet.COMPRESS) {
        var level by remember { mutableStateOf(CompressionLevel.MEDIUM) }
        var outputName by remember(selectedTargetPdf) {
            mutableStateOf("${selectedTargetPdf?.displayTitle ?: "Document"}_compressed")
        }

        ModalBottomSheet(onDismissRequest = { activeSheet = ActiveToolSheet.NONE }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.tool_compress_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                PdfSourceSelectorSection(
                    selected = selectedTargetPdf,
                    existingDocuments = uiState.existingDocuments,
                    onPickExternal = { singlePdfPicker.launch(arrayOf("application/pdf")) },
                    onSelectExisting = {
                        selectedTargetPdf = SelectedPdfCandidate(File(it.filePath), it.title)
                    }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = level == CompressionLevel.LOW,
                        onClick = { level = CompressionLevel.LOW },
                        label = { Text(stringResource(R.string.compress_level_low)) }
                    )
                    FilterChip(
                        selected = level == CompressionLevel.MEDIUM,
                        onClick = { level = CompressionLevel.MEDIUM },
                        label = { Text(stringResource(R.string.compress_level_medium)) }
                    )
                }
                FilterChip(
                    selected = level == CompressionLevel.HIGH,
                    onClick = { level = CompressionLevel.HIGH },
                    label = { Text(stringResource(R.string.compress_level_high)) }
                )
                OutlinedTextField(
                    value = outputName,
                    onValueChange = { outputName = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.output_filename_label)) },
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        selectedTargetPdf?.let { target ->
                            activeSheet = ActiveToolSheet.NONE
                            onExecuteCompress(target.file, level, outputName)
                        }
                    },
                    enabled = selectedTargetPdf != null && !uiState.isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.action_compress_now))
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // OCR Bottom Sheet
    if (activeSheet == ActiveToolSheet.OCR) {
        ModalBottomSheet(onDismissRequest = { activeSheet = ActiveToolSheet.NONE }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.tool_ocr_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                PdfSourceSelectorSection(
                    selected = selectedTargetPdf,
                    existingDocuments = uiState.existingDocuments,
                    onPickExternal = { singlePdfPicker.launch(arrayOf("application/pdf")) },
                    onSelectExisting = {
                        selectedTargetPdf = SelectedPdfCandidate(File(it.filePath), it.title)
                    }
                )
                Button(
                    onClick = {
                        selectedTargetPdf?.let {
                            activeSheet = ActiveToolSheet.NONE
                            onExecuteOcr(it.file)
                        }
                    },
                    enabled = selectedTargetPdf != null && !uiState.isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.tool_ocr_title))
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Security (Encrypt / Unlock) Bottom Sheet
    if (activeSheet == ActiveToolSheet.SECURITY) {
        var encryptMode by remember { mutableStateOf(true) }
        var password by remember { mutableStateOf("") }
        var outputName by remember(selectedTargetPdf, encryptMode) {
            val suffix = if (encryptMode) "_locked" else "_unlocked"
            mutableStateOf("${selectedTargetPdf?.displayTitle ?: "Document"}$suffix")
        }

        ModalBottomSheet(onDismissRequest = { activeSheet = ActiveToolSheet.NONE }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.tool_security_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = encryptMode,
                        onClick = { encryptMode = true },
                        label = { Text(stringResource(R.string.security_mode_encrypt)) }
                    )
                    FilterChip(
                        selected = !encryptMode,
                        onClick = { encryptMode = false },
                        label = { Text(stringResource(R.string.security_mode_unlock)) }
                    )
                }
                PdfSourceSelectorSection(
                    selected = selectedTargetPdf,
                    existingDocuments = uiState.existingDocuments,
                    onPickExternal = { singlePdfPicker.launch(arrayOf("application/pdf")) },
                    onSelectExisting = {
                        selectedTargetPdf = SelectedPdfCandidate(File(it.filePath), it.title)
                    }
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    label = { Text(stringResource(R.string.password_label)) },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = outputName,
                    onValueChange = { outputName = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.output_filename_label)) },
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        selectedTargetPdf?.let {
                            onExecuteSecurity(it.file, encryptMode, password, outputName)
                        }
                    },
                    enabled = selectedTargetPdf != null && password.isNotBlank() && !uiState.isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        stringResource(
                            if (encryptMode) R.string.action_encrypt_pdf else R.string.action_unlock_pdf
                        )
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Compression Before/After Size Comparison Dialog
    uiState.latestCompressionResult?.let { comp ->
        AlertDialog(
            onDismissRequest = onDismissCompressionResult,
            title = { Text(stringResource(R.string.tool_compress_title)) },
            text = {
                Text(
                    text = stringResource(
                        R.string.compress_result_comparison,
                        FormatUtils.formatFileSize(comp.originalSizeBytes),
                        FormatUtils.formatFileSize(comp.compressedSizeBytes),
                        comp.savedPercent
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val docId = comp.document.id
                        onDismissCompressionResult()
                        onOpenDocument(docId)
                    }
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissCompressionResult) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    // Extracted OCR Text Dialog
    uiState.extractedOcrText?.let { ocrText ->
        val displayBody = ocrText.ifBlank { stringResource(R.string.ocr_empty_text) }
        val copiedMsg = stringResource(R.string.copied_to_clipboard)
        val ocrTitle = stringResource(R.string.ocr_result_title)
        AlertDialog(
            onDismissRequest = onDismissOcrResult,
            title = { Text(ocrTitle) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(text = displayBody, style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {
                Row {
                    if (ocrText.isNotBlank()) {
                        TextButton(
                            onClick = {
                                ShareHelper.copyToClipboard(context, ocrTitle, ocrText)
                                Toast.makeText(context, copiedMsg, Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.action_copy_text))
                        }
                        TextButton(
                            onClick = {
                                ShareHelper.sharePlainText(context, ocrText, ocrTitle)
                            }
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.action_share_text))
                        }
                    }
                    TextButton(onClick = onDismissOcrResult) {
                        Text(stringResource(R.string.action_close))
                    }
                }
            }
        )
    }

    if (showProSheet) {
        ProUnlockBottomSheet(
            formattedPrice = uiState.proPrice,
            onUnlockClick = onPurchasePro,
            onDismiss = { showProSheet = false }
        )
    }
}

@Composable
private fun PdfSourceSelectorSection(
    selected: SelectedPdfCandidate?,
    existingDocuments: List<ScannedDocument>,
    onPickExternal: () -> Unit,
    onSelectExisting: (ScannedDocument) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = selected?.displayTitle ?: "—",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(onClick = onPickExternal) {
                Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("PDF")
            }
        }
        if (existingDocuments.isNotEmpty()) {
            LazyColumn(modifier = Modifier.heightIn(max = 110.dp)) {
                itemsIndexed(existingDocuments) { _, doc ->
                    TextButton(
                        onClick = { onSelectExisting(doc) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${doc.title} (${FormatUtils.formatFileSize(doc.sizeBytes)})",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}
