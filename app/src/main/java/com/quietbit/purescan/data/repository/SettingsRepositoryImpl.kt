package com.quietbit.purescan.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.quietbit.purescan.domain.model.AppIconChoice
import com.quietbit.purescan.domain.model.AppLanguage
import com.quietbit.purescan.domain.model.PdfQuality
import com.quietbit.purescan.domain.model.ThemeMode
import com.quietbit.purescan.domain.model.UserSettings
import com.quietbit.purescan.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>
) : SettingsRepository {

    override val settingsFlow: Flow<UserSettings> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val themeMode = prefs[KEY_THEME_MODE]
                ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM
            val defaultQuality = prefs[KEY_DEFAULT_QUALITY]
                ?.let { runCatching { PdfQuality.valueOf(it) }.getOrNull() }
                ?: PdfQuality.HIGH
            val namingTemplate = prefs[KEY_NAMING_TEMPLATE]
                ?.takeIf { it.isNotBlank() }
                ?: UserSettings.DEFAULT_NAMING_TEMPLATE
            val nextSequence = prefs[KEY_NEXT_SEQUENCE] ?: 1
            val language = prefs[KEY_LANGUAGE]
                ?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
                ?: AppLanguage.SYSTEM
            val appIcon = prefs[KEY_APP_ICON]
                ?.let { runCatching { AppIconChoice.valueOf(it) }.getOrNull() }
                ?: AppIconChoice.DEFAULT
            val isProUnlocked = prefs[KEY_IS_PRO_UNLOCKED] ?: false

            UserSettings(
                themeMode = themeMode,
                defaultQuality = defaultQuality,
                namingTemplate = namingTemplate,
                nextSequenceNumber = nextSequence,
                appLanguage = language,
                appIcon = appIcon,
                isProUnlocked = isProUnlocked
            )
        }

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[KEY_THEME_MODE] = mode.name }
    }

    override suspend fun setDefaultQuality(quality: PdfQuality) {
        dataStore.edit { it[KEY_DEFAULT_QUALITY] = quality.name }
    }

    override suspend fun setNamingTemplate(template: String) {
        dataStore.edit {
            it[KEY_NAMING_TEMPLATE] = template.trim().ifBlank { UserSettings.DEFAULT_NAMING_TEMPLATE }
        }
    }

    override suspend fun consumeNextSequenceNumber(): Int {
        var assigned = 1
        dataStore.edit { prefs ->
            val current = prefs[KEY_NEXT_SEQUENCE] ?: 1
            assigned = current
            prefs[KEY_NEXT_SEQUENCE] = current + 1
        }
        return assigned
    }

    override suspend fun setAppLanguage(language: AppLanguage) {
        dataStore.edit { it[KEY_LANGUAGE] = language.name }
    }

    override suspend fun setAppIcon(icon: AppIconChoice) {
        dataStore.edit { it[KEY_APP_ICON] = icon.name }
    }

    override suspend fun setProUnlocked(unlocked: Boolean) {
        dataStore.edit { it[KEY_IS_PRO_UNLOCKED] = unlocked }
    }

    companion object {
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_DEFAULT_QUALITY = stringPreferencesKey("default_quality")
        private val KEY_NAMING_TEMPLATE = stringPreferencesKey("naming_template")
        private val KEY_NEXT_SEQUENCE = intPreferencesKey("next_sequence_number")
        private val KEY_LANGUAGE = stringPreferencesKey("app_language")
        private val KEY_APP_ICON = stringPreferencesKey("app_icon")
        private val KEY_IS_PRO_UNLOCKED = booleanPreferencesKey("is_pro_unlocked")
    }
}
