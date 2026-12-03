package com.ascend.workout

import android.app.Application
import android.app.WallpaperManager
import android.content.res.Configuration
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.ascend.workout.di.AppContainer
import com.ascend.workout.widget.AscendWorkoutWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AscendApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _widgetPaletteRevision = MutableStateFlow(0)
    internal val widgetPaletteRevision = _widgetPaletteRevision.asStateFlow()

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                WallpaperManager.getInstance(this).addOnColorsChangedListener({ _, which ->
                    if ((which and WallpaperManager.FLAG_SYSTEM) != 0 &&
                        container.preferences.settings.value.dynamicColorEnabled
                    ) {
                        refreshWidgetPalette()
                    }
                }, Handler(Looper.getMainLooper()))
            }
        }
        appScope.launch {
            container.repository.ensureSeeded()
            if (container.preferences.settings.value.waterReminderEnabled) {
                container.waterReminderManager.syncSchedule()
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        refreshWidgetPalette()
    }

    private fun refreshWidgetPalette() {
        // A running Glance session keeps its composition when updateAll is called.
        _widgetPaletteRevision.update { it + 1 }
        appScope.launch { AscendWorkoutWidget.refresh(this@AscendApplication) }
    }
}
