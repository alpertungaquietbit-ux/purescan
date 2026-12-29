package com.quietbit.purescan.ui.settings

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.quietbit.purescan.R
import com.quietbit.purescan.domain.model.AppIconChoice
import com.quietbit.purescan.domain.model.AppLanguage
import com.quietbit.purescan.domain.model.BillingEvent
import com.quietbit.purescan.domain.model.PdfQuality
import com.quietbit.purescan.domain.model.ThemeMode
import com.quietbit.purescan.ui.common.ProBadge
import com.quietbit.purescan.ui.common.ProUnlockBottomSheet
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    billingEvents: SharedFlow<BillingEvent>,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAppIconChange: (AppIconChoice) -> Unit,
    onDefaultQualityChange: (PdfQuality) -> Unit,
    onNamingTemplateChange: (String) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onPurchasePro: (Activity) -> Unit,
    onTipCoffee: (Activity) -> Unit,
    onRestorePurchases: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onSyncPublicFolder: suspend () -> Int = { 0 }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showProSheet by remember { mutableStateOf(false) }
    var templateInput by remember(uiState.settings.namingTemplate) {
        mutableStateOf(uiState.settings.namingTemplate)
    }

    val coffeeMsg = stringResource(R.string.thank_you_coffee)
    val proUnlockedMsg = stringResource(R.string.pro_card_unlocked)

    LaunchedEffect(billingEvents) {
        billingEvents.collect { event ->
            when (event) {
                BillingEvent.ProPurchased -> snackbarHostState.showSnackbar(proUnlockedMsg)
                BillingEvent.CoffeeTipSent -> snackbarHostState.showSnackbar(coffeeMsg)
                BillingEvent.PurchasesRestored -> snackbarHostState.showSnackbar(proUnlockedMsg)
                is BillingEvent.Error -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    val isPro = uiState.settings.isProUnlocked

    Scaffold(
        modifier = modifier.testTag("settings_screen"),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.settings_title),
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("btn_settings_back")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Privacy Pledge Card (QuietBit Studio Promise)
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("privacy_pledge_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = stringResource(R.string.privacy_pledge_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Text(
                        text = stringResource(R.string.privacy_pledge_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            // Appearance Section
            Card(
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_appearance_section),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = uiState.settings.themeMode == ThemeMode.SYSTEM,
                            onClick = { onThemeModeChange(ThemeMode.SYSTEM) },
                            label = { Text(stringResource(R.string.theme_system)) }
                        )
                        FilterChip(
                            selected = uiState.settings.themeMode == ThemeMode.LIGHT,
                            onClick = { onThemeModeChange(ThemeMode.LIGHT) },
                            label = { Text(stringResource(R.string.theme_light)) }
                        )
                        FilterChip(
                            selected = uiState.settings.themeMode == ThemeMode.DARK,
                            onClick = { onThemeModeChange(ThemeMode.DARK) },
                            label = { Text(stringResource(R.string.theme_dark)) }
                        )
                        FilterChip(
                            selected = uiState.settings.themeMode == ThemeMode.OLED_BLACK,
                            onClick = {
                                if (isPro) {
                                    onThemeModeChange(ThemeMode.OLED_BLACK)
                                } else {
                                    showProSheet = true
                                }
                            },
                            label = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(stringResource(R.string.theme_oled_pro))
                                    if (!isPro) ProBadge()
                                }
                            },
                            modifier = Modifier.testTag("chip_theme_oled")
                        )
                    }

                    Text(
                        text = stringResource(R.string.app_icon_title),
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = uiState.settings.appIcon == AppIconChoice.DEFAULT,
                            onClick = { onAppIconChange(AppIconChoice.DEFAULT) },
                            label = { Text(stringResource(R.string.icon_default)) }
                        )
                        FilterChip(
                            selected = uiState.settings.appIcon == AppIconChoice.OLED,
                            onClick = {
                                if (isPro) onAppIconChange(AppIconChoice.OLED) else showProSheet = true
                            },
                            label = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(stringResource(R.string.icon_oled))
                                    if (!isPro) ProBadge()
                                }
                            }
                        )
                        FilterChip(
                            selected = uiState.settings.appIcon == AppIconChoice.CLASSIC,
                            onClick = {
                                if (isPro) onAppIconChange(AppIconChoice.CLASSIC) else showProSheet = true
                            },
                            label = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(stringResource(R.string.icon_classic))
                                    if (!isPro) ProBadge()
                                }
                            }
                        )
                    }
                }
            }

            // Defaults & Naming Template & Language Section
            Card(
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_defaults_section),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FolderCopy,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.storage_location_title),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = stringResource(R.string.storage_location_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val count = onSyncPublicFolder()
                                val msg = context.resources.getQuantityString(
                                    R.plurals.sync_public_folder_done,
                                    count,
                                    count
                                )
                                snackbarHostState.showSnackbar(msg)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_sync_public_folder")
                    ) {
                        Text(stringResource(R.string.action_sync_public_folder))
                    }

                    Text(
                        text = stringResource(R.string.default_quality_title),
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = uiState.settings.defaultQuality == PdfQuality.STANDARD,
                            onClick = { onDefaultQualityChange(PdfQuality.STANDARD) },
                            label = { Text(stringResource(R.string.quality_standard)) }
                        )
                        FilterChip(
                            selected = uiState.settings.defaultQuality == PdfQuality.HIGH,
                            onClick = { onDefaultQualityChange(PdfQuality.HIGH) },
                            label = { Text(stringResource(R.string.quality_high)) }
                        )
                        FilterChip(
                            selected = uiState.settings.defaultQuality == PdfQuality.MAXIMUM,
                            onClick = { onDefaultQualityChange(PdfQuality.MAXIMUM) },
                            label = { Text(stringResource(R.string.quality_max)) }
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.naming_template_title),
                            style = MaterialTheme.typography.labelLarge
                        )
                        if (!isPro) ProBadge()
                    }
                    OutlinedTextField(
                        value = templateInput,
                        onValueChange = { value ->
                            if (isPro) {
                                templateInput = value
                                onNamingTemplateChange(value)
                            } else {
                                showProSheet = true
                            }
                        },
                        readOnly = !isPro,
                        singleLine = true,
                        supportingText = {
                            Column {
                                Text(stringResource(R.string.naming_template_hint))
                                Text(
                                    stringResource(
                                        R.string.naming_template_preview,
                                        uiState.templatePreview
                                    )
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_naming_template")
                    )

                    Text(
                        text = stringResource(R.string.language_title),
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = uiState.settings.appLanguage == AppLanguage.SYSTEM,
                            onClick = { onLanguageChange(AppLanguage.SYSTEM) },
                            label = { Text(stringResource(R.string.lang_system)) }
                        )
                        FilterChip(
                            selected = uiState.settings.appLanguage == AppLanguage.TR,
                            onClick = { onLanguageChange(AppLanguage.TR) },
                            label = { Text(stringResource(R.string.lang_tr)) }
                        )
                        FilterChip(
                            selected = uiState.settings.appLanguage == AppLanguage.EN,
                            onClick = { onLanguageChange(AppLanguage.EN) },
                            label = { Text(stringResource(R.string.lang_en)) }
                        )
                    }
                }
            }

            // One-Time Pro & Buy Me a Coffee Section
            Card(
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pro_purchase_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WorkspacePremium,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(
                                if (isPro) R.string.pro_card_unlocked else R.string.pro_card_title
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = stringResource(R.string.pro_card_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!isPro) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = { (context as? Activity)?.let(onPurchasePro) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("btn_buy_pro")
                            ) {
                                val priceSuffix = if (uiState.proFormattedPrice.isNotBlank()) {
                                    " (${uiState.proFormattedPrice})"
                                } else {
                                    ""
                                }
                                Text(stringResource(R.string.action_buy_pro) + priceSuffix)
                            }
                            TextButton(onClick = onRestorePurchases) {
                                Text(stringResource(R.string.action_restore_purchases))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.tip_coffee_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(R.string.tip_coffee_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        OutlinedButton(
                            onClick = { (context as? Activity)?.let(onTipCoffee) },
                            modifier = Modifier.testTag("btn_tip_coffee")
                        ) {
                            Icon(Icons.Outlined.Coffee, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            val label = if (uiState.coffeeFormattedPrice.isNotBlank()) {
                                uiState.coffeeFormattedPrice
                            } else {
                                stringResource(R.string.action_tip_coffee)
                            }
                            Text(label)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showProSheet) {
        ProUnlockBottomSheet(
            formattedPrice = uiState.proFormattedPrice,
            onUnlockClick = onPurchasePro,
            onDismiss = { showProSheet = false }
        )
    }
}
