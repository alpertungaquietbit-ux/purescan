package com.quietbit.purescan.ui.viewer

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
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
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quietbit.purescan.R
import com.quietbit.purescan.domain.model.CompressionLevel
import com.quietbit.purescan.ui.common.FormatUtils
import com.quietbit.purescan.ui.common.ShareHelper
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfViewerScreen(
    uiState: PdfViewerUiState,
    renderPage: suspend (Int) -> Bitmap?,
    onSubmitPassword: (String) -> Unit,
    onCompress: (CompressionLevel) -> Unit,
    onDismissCompressionResult: () -> Unit,
    onOpenCompressedDocument: (Long) -> Unit,
    onOpenSignature: (Long, Int) -> Unit,
    onPrepareEdit: () -> Unit,
    onConsumeReadyToOpenEditor: () -> Unit,
    onOpenEditor: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onSaveCopyToUri: suspend (Uri) -> Boolean = { false }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var showCompressSheet by remember { mutableStateOf(false) }

    val savedCopyMsg = stringResource(R.string.saved_copy_success)
    val saveCopyLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { targetUri ->
        if (targetUri != null) {
            scope.launch {
                if (onSaveCopyToUri(targetUri)) {
                    Toast.makeText(context, savedCopyMsg, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val activePageIndex by remember {
        derivedStateOf { listState.firstVisibleItemIndex }
    }

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val newScale = (scale * zoomChange).coerceIn(1f, 4f)
        scale = newScale
        offset = if (newScale > 1.02f) {
            Offset(
                x = (offset.x + panChange.x).coerceIn(-900f, 900f),
                y = (offset.y + panChange.y).coerceIn(-1200f, 1200f)
            )
        } else {
            Offset.Zero
        }
    }

    LaunchedEffect(uiState.readyToOpenEditor) {
        if (uiState.readyToOpenEditor) {
            onConsumeReadyToOpenEditor()
            onOpenEditor()
        }
    }

    val document = uiState.document

    Scaffold(
        modifier = modifier.testTag("pdf_viewer_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = document?.title.orEmpty(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.Bold
                        )
                        if (uiState.pageCount > 0) {
                            val pageLabel = stringResource(
                                R.string.viewer_page_indicator,
                                (activePageIndex + 1).coerceAtMost(uiState.pageCount),
                                uiState.pageCount
                            )
                            val locLabel = document?.publicPath ?: "Documents/PureScan"
                            Text(
                                text = "$pageLabel • $locLabel",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    if (document != null && !uiState.needsPassword) {
                        IconButton(
                            onClick = { saveCopyLauncher.launch("${document.title}.pdf") }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FileDownload,
                                contentDescription = stringResource(R.string.action_save_copy_to_device)
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (document != null && !uiState.needsPassword) {
                NavigationBar(modifier = Modifier.testTag("viewer_bottom_actions")) {
                    NavigationBarItem(
                        selected = false,
                        onClick = {
                            ShareHelper.sharePdf(context, File(document.filePath), document.title)
                        },
                        icon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                        label = { Text(stringResource(R.string.action_share)) }
                    )
                    NavigationBarItem(
                        selected = false,
                        onClick = { onOpenSignature(document.id, activePageIndex) },
                        icon = { Icon(Icons.Outlined.Draw, contentDescription = null) },
                        label = { Text(stringResource(R.string.action_sign)) }
                    )
                    NavigationBarItem(
                        selected = false,
                        onClick = { showCompressSheet = true },
                        icon = { Icon(Icons.Outlined.Compress, contentDescription = null) },
                        label = { Text(stringResource(R.string.action_compress)) }
                    )
                    NavigationBarItem(
                        selected = false,
                        onClick = onPrepareEdit,
                        icon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                        label = { Text(stringResource(R.string.action_edit_pages)) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            if (uiState.needsPassword) {
                PasswordUnlockCard(
                    hasError = uiState.passwordError,
                    onSubmit = onSubmitPassword,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp)
                )
            } else if (uiState.pageCount > 0) {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    userScrollEnabled = scale <= 1.05f,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y
                        )
                        .transformable(state = transformState)
                ) {
                    items(uiState.pageCount, key = { "pdf_page_${document?.updatedAt}_$it" }) { pageIdx ->
                        PdfRenderedPageCard(
                            pageIndex = pageIdx,
                            reloadKey = document?.updatedAt ?: 0L,
                            renderPage = renderPage
                        )
                    }
                }
            }

            if (uiState.isBusy) {
                Surface(
                    color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
        }
    }

    if (showCompressSheet) {
        var selectedLevel by remember { mutableStateOf(CompressionLevel.MEDIUM) }
        ModalBottomSheet(onDismissRequest = { showCompressSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.tool_compress_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                FilterChip(
                    selected = selectedLevel == CompressionLevel.LOW,
                    onClick = { selectedLevel = CompressionLevel.LOW },
                    label = { Text(stringResource(R.string.compress_level_low)) }
                )
                FilterChip(
                    selected = selectedLevel == CompressionLevel.MEDIUM,
                    onClick = { selectedLevel = CompressionLevel.MEDIUM },
                    label = { Text(stringResource(R.string.compress_level_medium)) }
                )
                FilterChip(
                    selected = selectedLevel == CompressionLevel.HIGH,
                    onClick = { selectedLevel = CompressionLevel.HIGH },
                    label = { Text(stringResource(R.string.compress_level_high)) }
                )
                Button(
                    onClick = {
                        showCompressSheet = false
                        onCompress(selectedLevel)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.action_compress_now))
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    uiState.compressionResult?.let { comp ->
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
                        val id = comp.document.id
                        onDismissCompressionResult()
                        onOpenCompressedDocument(id)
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
}

@Composable
private fun PdfRenderedPageCard(
    pageIndex: Int,
    reloadKey: Long,
    renderPage: suspend (Int) -> Bitmap?
) {
    var bitmap by remember(pageIndex, reloadKey) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(pageIndex, reloadKey) {
        val bmp = renderPage(pageIndex)
        val old = bitmap
        bitmap = bmp
        if (old != null && old !== bmp && !old.isRecycled) {
            old.recycle()
        }
    }

    DisposableEffect(pageIndex, reloadKey) {
        onDispose {
            bitmap?.let {
                if (!it.isRecycled) it.recycle()
            }
        }
    }

    Card(
        shape = RoundedCornerShape(8.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        val bmp = bitmap
        if (bmp != null && !bmp.isRecycled) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Page ${pageIndex + 1}",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 340.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
    }
}

@Composable
private fun PasswordUnlockCard(
    hasError: Boolean,
    onSubmit: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var password by remember { mutableStateOf("") }
    Card(
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.viewer_locked_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(R.string.viewer_unlock_prompt),
                style = MaterialTheme.typography.bodyMedium
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                singleLine = true,
                isError = hasError,
                visualTransformation = PasswordVisualTransformation(),
                label = { Text(stringResource(R.string.password_label)) },
                supportingText = if (hasError) {
                    { Text(stringResource(R.string.error_wrong_password)) }
                } else {
                    null
                },
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { onSubmit(password) },
                enabled = password.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.action_confirm))
            }
        }
    }
}
