package com.quietbit.purescan.ui

import android.app.Application
import android.content.pm.ActivityInfo
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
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
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ComposeScreensRobolectricUiTest {

    @get:Rule(order = 0)
    val registerComponentActivityRule = object : ExternalResource() {
        override fun before() {
            val app = ApplicationProvider.getApplicationContext<Application>()
            val activityInfo = ActivityInfo().apply {
                name = ComponentActivity::class.java.name
                packageName = app.packageName
            }
            Shadows.shadowOf(app.packageManager).addOrUpdateActivity(activityInfo)
        }
    }

    @get:Rule(order = 1)
    val composeTestRule = createComposeRule()

    @Test
    fun `documents screen displays empty state and triggers scan action`() {
        var scanClicked = false
        var settingsClicked = false

        composeTestRule.setContent {
            PureScanTheme {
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
                    onStartScan = { scanClicked = true },
                    onOpenSettings = { settingsClicked = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("empty_documents_state").assertIsDisplayed()
        composeTestRule.onNodeWithTag("search_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_empty_start_scan").performClick()
        composeTestRule.onNodeWithTag("btn_settings").performClick()

        assertThat(scanClicked).isTrue()
        assertThat(settingsClicked).isTrue()
    }

    @Test
    fun `bottom navigation bar switches between documents tools and triggers center camera fab`() {
        var activeRoute by mutableStateOf(PureScanRoutes.DOCUMENTS)
        var fabClicked = false

        composeTestRule.setContent {
            PureScanTheme {
                PureScanBottomBar(
                    currentRoute = activeRoute,
                    onSelectTab = { activeRoute = it },
                    onScanClick = { fabClicked = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("nav_tab_tools").performClick()
        assertThat(activeRoute).isEqualTo(PureScanRoutes.TOOLS)

        composeTestRule.onNodeWithTag("fab_scan_camera").performClick()
        assertThat(fabClicked).isTrue()

        composeTestRule.onNodeWithTag("nav_tab_documents").performClick()
        assertThat(activeRoute).isEqualTo(PureScanRoutes.DOCUMENTS)
    }

    @Test
    fun `tools screen renders all 6 tool cards and opens Pro unlock sheet for locked Pro tool`() {
        composeTestRule.setContent {
            PureScanTheme {
                ToolsScreen(
                    uiState = ToolsUiState(isProUnlocked = false, proPrice = "₺149,99"),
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
                    onOpenSettings = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("tool_card_merge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tool_card_split").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tool_card_compress").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tool_card_image_to_pdf").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tool_card_ocr").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tool_card_security").assertIsDisplayed()

        composeTestRule.onNodeWithTag("tool_card_ocr").performClick()
        composeTestRule.onNodeWithTag("pro_unlock_sheet").assertIsDisplayed()
    }

    @Test
    fun `settings screen shows privacy pledge naming template and one-time pro purchase card`() {
        val events = MutableSharedFlow<BillingEvent>()

        composeTestRule.setContent {
            PureScanTheme {
                SettingsScreen(
                    uiState = SettingsUiState(
                        settings = UserSettings(isProUnlocked = false),
                        proFormattedPrice = "₺149,99",
                        coffeeFormattedPrice = "₺49,99",
                        templatePreview = "Scan_2026-12-25_1.pdf"
                    ),
                    billingEvents = events,
                    onThemeModeChange = {},
                    onAppIconChange = {},
                    onDefaultQualityChange = {},
                    onNamingTemplateChange = {},
                    onLanguageChange = {},
                    onPurchasePro = {},
                    onTipCoffee = {},
                    onRestorePurchases = {},
                    onNavigateBack = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("privacy_pledge_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("input_naming_template").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("pro_purchase_card").performScrollTo().assertIsDisplayed()
    }
}
