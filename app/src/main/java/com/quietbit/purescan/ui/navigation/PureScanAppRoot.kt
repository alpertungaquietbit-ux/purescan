package com.quietbit.purescan.ui.navigation

import android.app.Activity
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.quietbit.purescan.R
import com.quietbit.purescan.data.local.UriFileImporter
import com.quietbit.purescan.ui.documents.DocumentsScreen
import com.quietbit.purescan.ui.documents.DocumentsViewModel
import com.quietbit.purescan.ui.editor.DocumentEditorScreen
import com.quietbit.purescan.ui.editor.DocumentEditorViewModel
import com.quietbit.purescan.ui.editor.EditorSessionStore
import com.quietbit.purescan.ui.settings.SettingsScreen
import com.quietbit.purescan.ui.settings.SettingsViewModel
import com.quietbit.purescan.ui.signature.SignatureScreen
import com.quietbit.purescan.ui.signature.SignatureViewModel
import com.quietbit.purescan.ui.tools.ToolsScreen
import com.quietbit.purescan.ui.tools.ToolsViewModel
import com.quietbit.purescan.ui.viewer.PdfViewerScreen
import com.quietbit.purescan.ui.viewer.PdfViewerViewModel
import kotlinx.coroutines.launch

object PureScanRoutes {
    const val DOCUMENTS = "documents"
    const val TOOLS = "tools"
    const val EDITOR = "editor"
    const val SETTINGS = "settings"
    const val VIEWER = "viewer/{documentId}"
    const val SIGNATURE = "signature/{documentId}/{pageIndex}"

    fun viewer(documentId: Long): String = "viewer/$documentId"
    fun signature(documentId: Long, pageIndex: Int): String = "signature/$documentId/$pageIndex"
}

@Composable
fun PureScanAppRoot(
    uriFileImporter: UriFileImporter,
    editorSessionStore: EditorSessionStore
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    var appendToActiveEditorCallback by remember { mutableStateOf<((List<Uri>) -> Unit)?>(null) }

    val fallbackGalleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 40)
    ) { uris ->
        if (uris.isNotEmpty()) {
            val appendCb = appendToActiveEditorCallback
            if (appendCb != null) {
                appendToActiveEditorCallback = null
                appendCb(uris)
            } else {
                scope.launch {
                    val files = uriFileImporter.importImagesToPagesDir(uris)
                    if (files.isNotEmpty()) {
                        editorSessionStore.startNewSessionFromFiles(files)
                        navController.navigate(PureScanRoutes.EDITOR)
                    }
                }
            }
        }
    }

    val scannerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
            val pageUris = scanResult?.pages?.map { it.imageUri }.orEmpty()
            if (pageUris.isNotEmpty()) {
                val appendCb = appendToActiveEditorCallback
                if (appendCb != null) {
                    appendToActiveEditorCallback = null
                    appendCb(pageUris)
                } else {
                    scope.launch {
                        val files = uriFileImporter.importImagesToPagesDir(pageUris)
                        if (files.isNotEmpty()) {
                            editorSessionStore.startNewSessionFromFiles(files)
                            navController.navigate(PureScanRoutes.EDITOR)
                        }
                    }
                }
            }
        } else {
            appendToActiveEditorCallback = null
        }
    }

    val scannerUnavailableMsg = stringResource(R.string.error_scanner_unavailable)

    fun launchDocumentScanner(appendCallback: ((List<Uri>) -> Unit)? = null) {
        appendToActiveEditorCallback = appendCallback
        val activity = context as? Activity
        if (activity == null) {
            fallbackGalleryPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
            return
        }

        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(50)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()

        GmsDocumentScanning.getClient(options)
            .getStartScanIntent(activity)
            .addOnSuccessListener { intentSender ->
                scannerLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
            }
            .addOnFailureListener {
                Toast.makeText(context, scannerUnavailableMsg, Toast.LENGTH_SHORT).show()
                fallbackGalleryPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
    }

    val showRootBottomBar = currentRoute == PureScanRoutes.DOCUMENTS || currentRoute == PureScanRoutes.TOOLS

    Scaffold(
        bottomBar = {
            if (showRootBottomBar) {
                PureScanBottomBar(
                    currentRoute = currentRoute,
                    onSelectTab = { route ->
                        navController.navigate(route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onScanClick = { launchDocumentScanner(appendCallback = null) }
                )
            }
        }
    ) { rootPadding ->
        NavHost(
            navController = navController,
            startDestination = PureScanRoutes.DOCUMENTS,
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = if (showRootBottomBar) rootPadding.calculateBottomPadding() else 0.dp)
        ) {
            composable(PureScanRoutes.DOCUMENTS) {
                val viewModel: DocumentsViewModel = hiltViewModel()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                DocumentsScreen(
                    uiState = uiState,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onSelectFolder = viewModel::onSelectFolder,
                    onSortOrderChange = viewModel::onSortOrderChange,
                    onCreateFolder = viewModel::createFolder,
                    onRenameFolder = viewModel::renameFolder,
                    onDeleteFolder = viewModel::deleteFolder,
                    onRenameDocument = viewModel::renameDocument,
                    onMoveDocumentToFolder = viewModel::moveDocumentToFolder,
                    onDeleteDocument = viewModel::deleteDocument,
                    onSaveDocumentCopyToUri = viewModel::saveDocumentCopyToUri,
                    onOpenDocument = { id -> navController.navigate(PureScanRoutes.viewer(id)) },
                    onStartScan = { launchDocumentScanner(appendCallback = null) },
                    onOpenSettings = { navController.navigate(PureScanRoutes.SETTINGS) }
                )
            }

            composable(PureScanRoutes.TOOLS) {
                val viewModel: ToolsViewModel = hiltViewModel()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                ToolsScreen(
                    uiState = uiState,
                    onAddMergeUris = viewModel::addMergeUris,
                    onAddMergeDocument = viewModel::addMergeDocument,
                    onMoveMergeCandidate = viewModel::moveMergeCandidate,
                    onRemoveMergeCandidate = viewModel::removeMergeCandidate,
                    onExecuteMerge = viewModel::executeMerge,
                    onExecuteSplit = viewModel::executeSplit,
                    onExecuteCompress = viewModel::executeCompress,
                    onExecuteOcr = viewModel::executeBatchOcr,
                    onExecuteSecurity = viewModel::executeSecurity,
                    onImportSingleExternalPdf = viewModel::importSingleExternalPdf,
                    onImagesPickedForPdf = { uris ->
                        scope.launch {
                            val files = uriFileImporter.importImagesToPagesDir(uris)
                            if (files.isNotEmpty()) {
                                editorSessionStore.startNewSessionFromFiles(files)
                                navController.navigate(PureScanRoutes.EDITOR)
                            }
                        }
                    },
                    onPurchasePro = viewModel::purchasePro,
                    onOpenDocument = { id -> navController.navigate(PureScanRoutes.viewer(id)) },
                    onDismissCompressionResult = viewModel::dismissCompressionResult,
                    onDismissOcrResult = viewModel::dismissOcrResult,
                    onConsumeLastCreatedDocument = viewModel::consumeLastCreatedDocument,
                    onClearError = viewModel::clearError,
                    onOpenSettings = { navController.navigate(PureScanRoutes.SETTINGS) }
                )
            }

            composable(PureScanRoutes.EDITOR) {
                val viewModel: DocumentEditorViewModel = hiltViewModel()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                DocumentEditorScreen(
                    uiState = uiState,
                    onSelectPage = viewModel::selectPage,
                    onRotatePage = viewModel::rotateCurrentPage,
                    onSelectFilter = viewModel::setCurrentFilter,
                    onContrastChange = viewModel::setCurrentContrast,
                    onDeletePage = viewModel::deleteCurrentPage,
                    onMovePage = viewModel::movePage,
                    onAppendGalleryUris = viewModel::appendImageUris,
                    onRequestScanMorePages = {
                        launchDocumentScanner(appendCallback = viewModel::appendImageUris)
                    },
                    onDraftTitleChange = viewModel::updateDraftTitle,
                    onSelectFolder = viewModel::selectFolder,
                    onSelectQuality = viewModel::selectQuality,
                    onSaveDocument = viewModel::saveDocument,
                    onDocumentSaved = { docId ->
                        navController.navigate(PureScanRoutes.viewer(docId)) {
                            popUpTo(PureScanRoutes.DOCUMENTS)
                        }
                    },
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(
                route = PureScanRoutes.VIEWER,
                arguments = listOf(navArgument("documentId") { type = NavType.LongType })
            ) {
                val viewModel: PdfViewerViewModel = hiltViewModel()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                PdfViewerScreen(
                    uiState = uiState,
                    renderPage = viewModel::renderPage,
                    onSubmitPassword = viewModel::submitViewPassword,
                    onCompress = viewModel::compressCurrentDocument,
                    onDismissCompressionResult = viewModel::dismissCompressionResult,
                    onOpenCompressedDocument = { newId ->
                        navController.navigate(PureScanRoutes.viewer(newId))
                    },
                    onOpenSignature = { docId, pageIdx ->
                        navController.navigate(PureScanRoutes.signature(docId, pageIdx))
                    },
                    onPrepareEdit = viewModel::prepareEditSession,
                    onConsumeReadyToOpenEditor = viewModel::consumeReadyToOpenEditor,
                    onOpenEditor = { navController.navigate(PureScanRoutes.EDITOR) },
                    onSaveCopyToUri = viewModel::saveCopyToUri,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(
                route = PureScanRoutes.SIGNATURE,
                arguments = listOf(
                    navArgument("documentId") { type = NavType.LongType },
                    navArgument("pageIndex") { type = NavType.IntType }
                )
            ) {
                val viewModel: SignatureViewModel = hiltViewModel()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                SignatureScreen(
                    uiState = uiState,
                    loadTargetPageBitmap = viewModel::loadTargetPageBitmap,
                    onSaveSignatureBitmap = viewModel::saveDrawnSignatureBitmap,
                    onSelectSignature = viewModel::selectSignature,
                    onDeleteSignature = viewModel::deleteSignature,
                    onUpdatePlacement = viewModel::updatePlacement,
                    onUpdateScale = viewModel::updateScale,
                    onApplySignature = viewModel::applySelectedSignature,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(PureScanRoutes.SETTINGS) {
                val viewModel: SettingsViewModel = hiltViewModel()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                SettingsScreen(
                    uiState = uiState,
                    billingEvents = viewModel.billingEvents,
                    onThemeModeChange = viewModel::setThemeMode,
                    onAppIconChange = viewModel::setAppIcon,
                    onDefaultQualityChange = viewModel::setDefaultQuality,
                    onNamingTemplateChange = viewModel::setNamingTemplate,
                    onLanguageChange = viewModel::setLanguage,
                    onPurchasePro = viewModel::purchasePro,
                    onTipCoffee = viewModel::tipCoffee,
                    onRestorePurchases = viewModel::restorePurchases,
                    onSyncPublicFolder = viewModel::syncPublicFolderNow,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }
    }
}

@Composable
fun PureScanBottomBar(
    currentRoute: String?,
    onSelectTab: (String) -> Unit,
    onScanClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        NavigationBar(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("bottom_nav_bar")
        ) {
            NavigationBarItem(
                selected = currentRoute == PureScanRoutes.DOCUMENTS,
                onClick = { onSelectTab(PureScanRoutes.DOCUMENTS) },
                icon = { Icon(Icons.Outlined.FolderCopy, contentDescription = null) },
                label = { Text(stringResource(R.string.nav_documents)) },
                modifier = Modifier.testTag("nav_tab_documents")
            )

            // Center spacer slot reserved for prominent Camera Scan FAB
            Spacer(modifier = Modifier.width(76.dp))

            NavigationBarItem(
                selected = currentRoute == PureScanRoutes.TOOLS,
                onClick = { onSelectTab(PureScanRoutes.TOOLS) },
                icon = { Icon(Icons.Outlined.Build, contentDescription = null) },
                label = { Text(stringResource(R.string.nav_tools)) },
                modifier = Modifier.testTag("nav_tab_tools")
            )
        }

        FloatingActionButton(
            onClick = onScanClick,
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
            modifier = Modifier
                .offset(y = (-14).dp)
                .size(64.dp)
                .testTag("fab_scan_camera")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.CameraAlt,
                    contentDescription = stringResource(R.string.action_scan_now),
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}
