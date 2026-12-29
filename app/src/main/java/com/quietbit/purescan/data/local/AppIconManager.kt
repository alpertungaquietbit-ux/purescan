package com.quietbit.purescan.data.local

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.quietbit.purescan.domain.model.AppIconChoice
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppIconManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun applyAppIcon(selected: AppIconChoice) {
        val pm = context.packageManager
        val pkg = context.packageName
        AppIconChoice.entries.forEach { choice ->
            val componentName = ComponentName(pkg, choice.aliasClassName)
            val targetState = if (choice == selected) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            runCatching {
                if (pm.getComponentEnabledSetting(componentName) != targetState) {
                    pm.setComponentEnabledSetting(
                        componentName,
                        targetState,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }
        }
    }
}
