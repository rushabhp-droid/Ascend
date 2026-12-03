package com.ascend.workout

import android.content.ComponentName
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.service.quicksettings.TileService
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.ascend.workout.di.AppContainer
import com.ascend.workout.tile.AscendQuickTileService
import com.ascend.workout.ui.navigation.AscendNavHost
import com.ascend.workout.ui.navigation.PendingLaunchCommand
import com.ascend.workout.ui.screens.AppLockScreen
import com.ascend.workout.ui.theme.AscendTheme
import com.ascend.workout.ui.theme.isAscendDarkTheme
import com.ascend.workout.widget.AscendWidgetIntents
import com.ascend.workout.widget.AscendWorkoutWidget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

private const val STATE_PENDING_ACTION = "pending_launch_action"
private const val STATE_PENDING_ROUTINE = "pending_launch_routine"

class MainActivity : FragmentActivity() {
    private lateinit var appContainer: AppContainer
    private val _launchCommand = MutableStateFlow<PendingLaunchCommand?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        appContainer = (application as AscendApplication).container
        if (appContainer.preferences.settings.value.appLockEnabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        if (savedInstanceState == null) {
            dispatchIntentCommand(intent)
        } else {
            savedInstanceState.getString(STATE_PENDING_ACTION)?.let { action ->
                _launchCommand.value = PendingLaunchCommand(
                    id = System.nanoTime(),
                    action = action,
                    routineId = savedInstanceState.getLong(STATE_PENDING_ROUTINE).takeIf { it > 0 }
                )
            }
        }
        setContent {
            val settings by appContainer.preferences.settings.collectAsStateWithLifecycle()
            val isLocked by appContainer.appLockManager.isLocked.collectAsStateWithLifecycle()
            val launchCommand by _launchCommand.collectAsStateWithLifecycle()
            val useDarkTheme = isAscendDarkTheme(settings.themeMode)

            SideEffect(isLocked, settings.appLockEnabled) {
                if (isLocked || settings.appLockEnabled) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            LaunchedEffect(settings.appLockEnabled) {
                AscendWorkoutWidget.refresh(applicationContext)
                runCatching {
                    TileService.requestListeningState(
                        applicationContext,
                        ComponentName(applicationContext, AscendQuickTileService::class.java)
                    )
                }
            }

            SideEffect(useDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (useDarkTheme) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (useDarkTheme) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                )
            }

            AscendTheme(
                themeMode = settings.themeMode,
                dynamicColor = settings.dynamicColorEnabled,
                amoledBackground = settings.amoledBackgroundEnabled
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    val savedContent = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
                    if (!isLocked) {
                        savedContent.SaveableStateProvider("unlocked") {
                            AscendNavHost(
                                container = appContainer,
                                launchCommand = launchCommand,
                                onLaunchCommandHandled = { _launchCommand.value = null }
                            )
                        }
                    }
                    if (isLocked) {
                        AppLockScreen(
                            appLockManager = appContainer.appLockManager,
                            biometricEnabled = settings.biometricLockEnabled,
                            pinCooldownSeconds = appContainer.preferences::pinCooldownSeconds,
                            verifyPin = appContainer.preferences::verifyBackupPin,
                            onUnlocked = {
                                if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                                    appContainer.appLockManager.unlock()
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        _launchCommand.value?.let { pending ->
            outState.putString(STATE_PENDING_ACTION, pending.action)
            pending.routineId?.let { outState.putLong(STATE_PENDING_ROUTINE, it) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        dispatchIntentCommand(intent)
    }

    private fun dispatchIntentCommand(intent: Intent?) {
        if (intent == null) return
        val fromShortcut = intent.component?.className == AscendWidgetIntents.SHORTCUT_ACTIVITY
        val action = if (fromShortcut) intent.getStringExtra(AscendWidgetIntents.EXTRA_ACTION) else null
        val isHealthRationale = intent.action == "androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE" ||
            intent.action == "android.intent.action.VIEW_PERMISSION_USAGE"
        if (action == null && !isHealthRationale) return
        val routineId = if (action == AscendWidgetIntents.ACTION_START_ROUTINE) {
            intent.getLongExtra(AscendWidgetIntents.EXTRA_ROUTINE_ID, -1L).takeIf { it > 0L }
        } else null
        _launchCommand.value = PendingLaunchCommand(
            id = System.nanoTime(),
            action = if (isHealthRationale) "health_rationale" else action,
            routineId = routineId
        )
    }

    override fun onStart() {
        super.onStart()
        if (::appContainer.isInitialized && !appContainer.preferences.settings.value.appLockEnabled) {
            lifecycleScope.launch {
                AscendWorkoutWidget.refresh(applicationContext)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (::appContainer.isInitialized) {
            appContainer.appLockManager.onAppBackgrounded()
        }
    }
}
