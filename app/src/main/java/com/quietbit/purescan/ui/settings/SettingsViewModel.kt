package com.quietbit.purescan.ui.settings

import android.app.Activity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quietbit.purescan.data.local.AppIconManager
import com.quietbit.purescan.domain.model.AppIconChoice
import com.quietbit.purescan.domain.model.AppLanguage
import com.quietbit.purescan.domain.model.BillingEvent
import com.quietbit.purescan.domain.model.PdfQuality
import com.quietbit.purescan.domain.model.ThemeMode
import com.quietbit.purescan.domain.model.UserSettings
import com.quietbit.purescan.domain.repository.BillingRepository
import com.quietbit.purescan.domain.repository.DocumentRepository
import com.quietbit.purescan.domain.repository.SettingsRepository
import com.quietbit.purescan.domain.usecase.NamingTemplateFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val settings: UserSettings = UserSettings(),
    val proFormattedPrice: String = "",
    val coffeeFormattedPrice: String = "",
    val templatePreview: String = ""
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val documentRepository: DocumentRepository,
    private val billingRepository: BillingRepository,
    private val appIconManager: AppIconManager,
    private val namingTemplateFormatter: NamingTemplateFormatter
) : ViewModel() {

    val billingEvents: SharedFlow<BillingEvent> = billingRepository.events

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.settingsFlow,
        billingRepository.proFormattedPrice,
        billingRepository.coffeeFormattedPrice
    ) { settings, proPrice, coffeePrice ->
        SettingsUiState(
            settings = settings,
            proFormattedPrice = proPrice,
            coffeeFormattedPrice = coffeePrice,
            templatePreview = namingTemplateFormatter.formatFileName(
                template = settings.namingTemplate,
                sequenceNumber = settings.nextSequenceNumber
            )
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            settingsRepository.setThemeMode(mode)
        }
    }

    fun setAppIcon(icon: AppIconChoice) {
        viewModelScope.launch {
            settingsRepository.setAppIcon(icon)
            appIconManager.applyAppIcon(icon)
        }
    }

    fun setDefaultQuality(quality: PdfQuality) {
        viewModelScope.launch {
            settingsRepository.setDefaultQuality(quality)
        }
    }

    fun setNamingTemplate(template: String) {
        viewModelScope.launch {
            settingsRepository.setNamingTemplate(template)
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            settingsRepository.setAppLanguage(language)
            val locales = if (language.tag.isEmpty()) {
                LocaleListCompat.getEmptyLocaleList()
            } else {
                LocaleListCompat.forLanguageTags(language.tag)
            }
            AppCompatDelegate.setApplicationLocales(locales)
        }
    }

    fun purchasePro(activity: Activity) {
        viewModelScope.launch {
            billingRepository.purchasePro(activity)
        }
    }

    fun tipCoffee(activity: Activity) {
        viewModelScope.launch {
            billingRepository.tipCoffee(activity)
        }
    }

    fun restorePurchases() {
        viewModelScope.launch {
            billingRepository.restorePurchases()
        }
    }

    suspend fun syncPublicFolderNow(): Int {
        return documentRepository.syncAllDocumentsToPublicFolder(forceAll = true)
    }
}
