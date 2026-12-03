package com.ascend.workout

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.service.quicksettings.TileService
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.DisposableEffect
import androidx.fragment.app.FragmentActivity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ascend.workout.di.AppContainer
import com.ascend.workout.tile.AscendQuickTileService
import com.ascend.workout.ui.components.WaterCalculatorAndReminderSheetContent
import com.ascend.workout.ui.screens.AiRoutineScreen
import com.ascend.workout.ui.screens.AppLockScreen
import com.ascend.workout.ui.screens.ExercisesScreen
import com.ascend.workout.ui.screens.PhysiqueSetupScreen
import com.ascend.workout.ui.screens.ProgressScreen
import com.ascend.workout.ui.screens.RoutineEditorScreen
import com.ascend.workout.ui.screens.RoutinesScreen
import com.ascend.workout.ui.screens.SettingsSheetContent
import com.ascend.workout.ui.screens.WorkoutScreen
import com.ascend.workout.ui.theme.AscendTheme
import com.ascend.workout.ui.theme.isAscendDarkTheme
import com.ascend.workout.ui.viewmodel.ProgressAndLibraryViewModel
import com.ascend.workout.ui.viewmodel.RoutinesViewModel
import com.ascend.workout.ui.viewmodel.WorkoutViewModel
import com.ascend.workout.widget.AscendWidgetIntents
import com.ascend.workout.widget.AscendWorkoutWidget
import kotlinx.coroutines.flow.MutableStateFlow

private sealed class TopTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    data object Workout : TopTab("workout", "Workout", Icons.Rounded.FitnessCenter)
    data object Routines : TopTab("routines", "Routines", Icons.AutoMirrored.Rounded.ListAlt)
    data object Exercises : TopTab("exercises", "Exercises", Icons.Rounded.Search)
    data object Progress : TopTab("progress", "Progress", Icons.Rounded.Insights)
}

private val TOP_TABS = listOf(TopTab.Workout, TopTab.Routines, TopTab.Exercises, TopTab.Progress)
private val TOP_TAB_ROUTES = TOP_TABS.mapTo(HashSet()) { it.route }

private const val ROUTE_AI_WIZARD = "ai_wizard"
private const val ROUTE_ONBOARDING = "onboarding_setup"
private const val ROUTE_PROFILE_EDIT = "profile_edit"
private const val ROUTE_ROUTINE_EDITOR = "routine_editor?routineId={routineId}"
private fun routineEditorRoute(routineId: Long?): String =
    "routine_editor?routineId=${routineId ?: -1L}"

private const val STATE_PENDING_ACTION = "pending_launch_action"
private const val STATE_PENDING_ROUTINE = "pending_launch_routine"

private data class PendingLaunchCommand(
    val id: Long,
    val action: String?,
    val routineId: Long?
)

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
                    val savedContent = rememberSaveableStateHolder()
                    if (!isLocked) {
                        savedContent.SaveableStateProvider("unlocked") {
                            AscendRootApp(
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

    override fun onStop() {
        super.onStop()
        if (::appContainer.isInitialized) {
            appContainer.appLockManager.onAppBackgrounded()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AscendRootApp(
    container: AppContainer,
    launchCommand: PendingLaunchCommand?,
    onLaunchCommandHandled: () -> Unit
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    val context = LocalContext.current
    val workoutVm: WorkoutViewModel = viewModel(factory = WorkoutViewModel.factory(context.applicationContext, container))
    val routinesVm: RoutinesViewModel = viewModel(factory = RoutinesViewModel.factory(context.applicationContext, container))
    val progressVm: ProgressAndLibraryViewModel =
        viewModel(factory = ProgressAndLibraryViewModel.factory(container))

    val hasCompletedOnboarding by progressVm.hasCompletedOnboarding.collectAsStateWithLifecycle()
    val startRoute = remember {
        if (hasCompletedOnboarding) TopTab.Workout.route else ROUTE_ONBOARDING
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, workoutVm) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                workoutVm.flushPendingUpdatesAsync()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showWaterCalculator by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(launchCommand?.id, hasCompletedOnboarding) {
        val cmd = launchCommand ?: return@LaunchedEffect
        if (cmd.action == "health_rationale") {
            showSettings = true
            onLaunchCommandHandled()
            return@LaunchedEffect
        }
        if (hasCompletedOnboarding) {
            if (cmd.action == AscendWidgetIntents.ACTION_START_ROUTINE && cmd.routineId != null) {
                workoutVm.startFromRoutine(cmd.routineId)
            }
            navController.navigate(TopTab.Workout.route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
        onLaunchCommandHandled()
    }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = {}
    )
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    if (showSettings) {
        ModalBottomSheet(
            onDismissRequest = { showSettings = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            SettingsSheetContent(
                viewModel = progressVm,
                onEditPhysiqueProfile = {
                    showSettings = false
                    navController.navigate(ROUTE_PROFILE_EDIT)
                },
                onOpenWaterCalculator = {
                    showSettings = false
                    showWaterCalculator = true
                }
            )
        }
    }

    if (showWaterCalculator) {
        val waterSettings by progressVm.settings.collectAsStateWithLifecycle()
        val waterTotalMl by progressVm.todayWaterTotalMl.collectAsStateWithLifecycle()
        val waterLogs by progressVm.todayWaterLogs.collectAsStateWithLifecycle()
        val lastDeletedWaterLog by progressVm.lastDeletedWaterLog.collectAsStateWithLifecycle()
        val bodyStats by progressVm.bodyStatsSummary.collectAsStateWithLifecycle()
        val profile by progressVm.profile.collectAsStateWithLifecycle()
        LaunchedEffect(Unit) {
            progressVm.refreshTodayWaterDate()
        }
        val waterSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                progressVm.clearDeletedWaterUndo()
                showWaterCalculator = false
            },
            sheetState = waterSheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            WaterCalculatorAndReminderSheetContent(
                todayTotalMl = waterTotalMl,
                todayLogs = waterLogs,
                settings = waterSettings,
                currentBodyWeightKg = bodyStats.currentWeightKg,
                weeklyFrequency = profile.daysPerWeek,
                nextReminderLabel = progressVm.getNextWaterReminderLabel(),
                onApplyGoalMl = progressVm::setWaterDailyGoalMl,
                onUpdateReminder = progressVm::setWaterReminderConfig,
                onLogWaterMl = progressVm::logWater,
                onDeleteWaterLog = progressVm::deleteWaterLog,
                lastDeletedLog = lastDeletedWaterLog,
                onDeleteWaterLogWithUndo = progressVm::deleteWaterLogWithUndo,
                onUndoDeleteWaterLog = progressVm::undoDeleteWaterLog
            )
        }
    }

    val showBottomBar = currentRoute in TOP_TAB_ROUTES

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    TOP_TABS.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startRoute,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(ROUTE_ONBOARDING) {
                PhysiqueSetupScreen(
                    viewModel = progressVm,
                    isEditingFromSettings = false,
                    onDone = {
                        navController.navigate(TopTab.Workout.route) {
                            popUpTo(ROUTE_ONBOARDING) { inclusive = true }
                        }
                    }
                )
            }
            composable(ROUTE_PROFILE_EDIT) {
                PhysiqueSetupScreen(
                    viewModel = progressVm,
                    isEditingFromSettings = true,
                    onDone = { navController.popBackStack() }
                )
            }
            composable(TopTab.Workout.route) {
                WorkoutScreen(
                    viewModel = workoutVm,
                    onOpenAiWizard = { navController.navigate(ROUTE_AI_WIZARD) },
                    onOpenSettings = { showSettings = true },
                    onOpenWaterCalculator = { showWaterCalculator = true }
                )
            }
            composable(TopTab.Routines.route) {
                RoutinesScreen(
                    viewModel = routinesVm,
                    onStartWorkoutFromRoutine = { routineId ->
                        workoutVm.startFromRoutine(routineId)
                        navController.navigate(TopTab.Workout.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onOpenAiWizard = { navController.navigate(ROUTE_AI_WIZARD) },
                    onOpenRoutineEditor = { routineId ->
                        navController.navigate(routineEditorRoute(routineId))
                    }
                )
            }
            composable(
                route = ROUTE_ROUTINE_EDITOR,
                arguments = listOf(
                    navArgument("routineId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    }
                )
            ) { entry ->
                val routineId = entry.arguments?.getLong("routineId")?.takeIf { it > 0L }
                RoutineEditorScreen(
                    routineId = routineId,
                    viewModel = routinesVm,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(TopTab.Exercises.route) {
                ExercisesScreen(viewModel = progressVm)
            }
            composable(TopTab.Progress.route) {
                ProgressScreen(
                    viewModel = progressVm,
                    onOpenSettings = { showSettings = true },
                    onEditPhysiqueProfile = { navController.navigate(ROUTE_PROFILE_EDIT) },
                    onOpenWaterCalculator = { showWaterCalculator = true }
                )
            }
            composable(ROUTE_AI_WIZARD) {
                AiRoutineScreen(
                    viewModel = routinesVm,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
