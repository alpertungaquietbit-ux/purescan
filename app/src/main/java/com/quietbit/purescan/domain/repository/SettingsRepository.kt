package com.quietbit.purescan.domain.repository

import com.quietbit.purescan.domain.model.AppIconChoice
import com.quietbit.purescan.domain.model.AppLanguage
import com.quietbit.purescan.domain.model.PdfQuality
import com.quietbit.purescan.domain.model.ThemeMode
import com.quietbit.purescan.domain.model.UserSettings
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settingsFlow: Flow<UserSettings>

    suspend fun setThemeMode(mode: ThemeMode)

    suspend fun setDefaultQuality(quality: PdfQuality)

    suspend fun setNamingTemplate(template: String)

    suspend fun consumeNextSequenceNumber(): Int

    suspend fun setAppLanguage(language: AppLanguage)

    suspend fun setAppIcon(icon: AppIconChoice)

    suspend fun setProUnlocked(unlocked: Boolean)
}
