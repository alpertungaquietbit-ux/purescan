package com.quietbit.purescan

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quietbit.purescan.data.local.UriFileImporter
import com.quietbit.purescan.domain.model.ThemeMode
import com.quietbit.purescan.domain.model.UserSettings
import com.quietbit.purescan.domain.repository.SettingsRepository
import com.quietbit.purescan.ui.editor.EditorSessionStore
import com.quietbit.purescan.ui.navigation.PureScanAppRoot
import com.quietbit.purescan.ui.theme.PureScanTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var uriFileImporter: UriFileImporter

    @Inject
    lateinit var editorSessionStore: EditorSessionStore

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            val userSettings by settingsRepository.settingsFlow.collectAsStateWithLifecycle(
                initialValue = UserSettings()
            )
            val effectiveTheme = if (
                userSettings.themeMode == ThemeMode.OLED_BLACK && !userSettings.isProUnlocked
            ) {
                ThemeMode.DARK
            } else {
                userSettings.themeMode
            }

            PureScanTheme(themeMode = effectiveTheme) {
                PureScanAppRoot(
                    uriFileImporter = uriFileImporter,
                    editorSessionStore = editorSessionStore
                )
            }
        }
    }
}
