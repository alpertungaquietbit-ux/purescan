package com.quietbit.purescan.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.quietbit.purescan.domain.model.BillingEvent
import com.quietbit.purescan.domain.model.UserSettings
import com.quietbit.purescan.ui.documents.DocumentsScreen
import com.quietbit.purescan.ui.documents.DocumentsUiState
import com.quietbit.purescan.ui.navigation.PureScanBottomBar
import com.quietbit.purescan.ui.navigation.PureScanRoutes
import com.quietbit.purescan.ui.settings.SettingsScreen
import com.quietbit.purescan.ui.settings.SettingsUiState
import com.quietbit.purescan.ui.theme.PureScanTheme
import com.quietbit.purescan.ui.tools.ToolsScreen
import com.quietbit.purescan.ui.tools.ToolsUiState
import kotlinx.coroutines.flow.MutableSharedFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PureScanNavigationAndScreensTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun navigationFlow_emptyDocumentsToToolsToSettings() {
        var currentScreen by mutableStateOf("documents")
        val events = MutableSharedFlow<BillingEvent>()

        composeTestRule.setContent {
            PureScanTheme {
                when (currentScreen) {
                    "documents" -> {
                        DocumentsScreen(
                            uiState = DocumentsUiState(),
                            onSearchQueryChange = {},
                            onSelectFolder = {},
                            onSortOrderChange = {},
                            onCreateFolder = {},
                            onRenameFolder = { _, _ -> },
                            onDeleteFolder = {},
                            onRenameDocument = { _, _ -> },
                            onMoveDocumentToFolder = { _, _ -> },
                            onDeleteDocument = {},
                            onOpenDocument = {},
                            onStartScan = {},
                            onOpenSettings = { currentScreen = "settings" }
                        )
                        PureScanBottomBar(
                            currentRoute = PureScanRoutes.DOCUMENTS,
                            onSelectTab = { route -> currentScreen = route },
                            onScanClick = {}
                        )
                    }
                    "tools" -> {
                        ToolsScreen(
                            uiState = ToolsUiState(isProUnlocked = false),
                            onAddMergeUris = {},
                            onAddMergeDocument = {},
                            onMoveMergeCandidate = { _, _ -> },
                            onRemoveMergeCandidate = {},
                            onExecuteMerge = {},
                            onExecuteSplit = { _, _, _, _ -> },
                            onExecuteCompress = { _, _, _ -> },
                            onExecuteOcr = {},
                            onExecuteSecurity = { _, _, _, _ -> },
                            onImportSingleExternalPdf = { null },
                            onImagesPickedForPdf = {},
                            onPurchasePro = {},
                            onOpenDocument = {},
                            onDismissCompressionResult = {},
                            onDismissOcrResult = {},
                            onConsumeLastCreatedDocument = {},
                            onClearError = {},
                            onOpenSettings = { currentScreen = "settings" }
                        )
                    }
                    "settings" -> {
                        SettingsScreen(
                            uiState = SettingsUiState(settings = UserSettings()),
                            billingEvents = events,
                            onThemeModeChange = {},
                            onAppIconChange = {},
                            onDefaultQualityChange = {},
                            onNamingTemplateChange = {},
                            onLanguageChange = {},
                            onPurchasePro = {},
                            onTipCoffee = {},
                            onRestorePurchases = {},
                            onNavigateBack = { currentScreen = "documents" }
                        )
                    }
                }
            }
        }

        // 1. Empty state on Documents
        composeTestRule.onNodeWithTag("empty_documents_state").assertIsDisplayed()

        // 2. Navigate to Settings and verify Privacy Pledge
        composeTestRule.onNodeWithTag("btn_settings").performClick()
        assertThat(currentScreen).isEqualTo("settings")
        composeTestRule.onNodeWithTag("privacy_pledge_card").assertIsDisplayed()

        // 3. Back to Documents, then switch to Tools tab
        composeTestRule.onNodeWithTag("btn_settings_back").performClick()
        composeTestRule.onNodeWithTag("nav_tab_tools").performClick()
        assertThat(currentScreen).isEqualTo("tools")
        composeTestRule.onNodeWithTag("tool_card_merge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tool_card_compress").assertIsDisplayed()
    }
}
