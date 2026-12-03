package com.ascend.workout.ui.navigation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.ascend.workout.ui.components.WaterCalculatorAndReminderSheetContent
import com.ascend.workout.ui.screens.AiRoutineScreen
import com.ascend.workout.ui.screens.ExercisesScreen
import com.ascend.workout.ui.screens.PhysiqueSetupScreen
import com.ascend.workout.ui.screens.ProgressScreen
import com.ascend.workout.ui.screens.RoutineEditorScreen
import com.ascend.workout.ui.screens.RoutinesScreen
import com.ascend.workout.ui.screens.SettingsSheetContent
import com.ascend.workout.ui.screens.WorkoutScreen
import com.ascend.workout.ui.viewmodel.ProgressAndLibraryViewModel
import com.ascend.workout.ui.viewmodel.RoutinesViewModel
import com.ascend.workout.ui.viewmodel.WorkoutViewModel
import com.ascend.workout.widget.AscendWidgetIntents

sealed class TopTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    data object Workout : TopTab("workout", "Workout", Icons.Rounded.FitnessCenter)
    data object Routines : TopTab("routines", "Routines", Icons.AutoMirrored.Rounded.ListAlt)
    data object Exercises : TopTab("exercises", "Exercises", Icons.Rounded.Search)
    data object Progress : TopTab("progress", "Progress", Icons.Rounded.Insights)
}

val TOP_TABS = listOf(TopTab.Workout, TopTab.Routines, TopTab.Exercises, TopTab.Progress)
val TOP_TAB_ROUTES = TOP_TABS.mapTo(HashSet()) { it.route }

const val ROUTE_AI_WIZARD = "ai_wizard"
const val ROUTE_ONBOARDING = "onboarding_setup"
const val ROUTE_PROFILE_EDIT = "profile_edit"
const val ROUTE_ROUTINE_EDITOR = "routine_editor?routineId={routineId}"
fun routineEditorRoute(routineId: Long?): String =
    "routine_editor?routineId=${routineId ?: -1L}"

data class PendingLaunchCommand(
    val id: Long,
    val action: String?,
    val routineId: Long?
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AscendNavHost(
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
            when (event) {
                Lifecycle.Event.ON_START -> workoutVm.refreshCalendarDay()
                Lifecycle.Event.ON_STOP -> workoutVm.flushPendingUpdatesAsync()
                else -> Unit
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
            } else if (cmd.action == AscendWidgetIntents.ACTION_SHARE_TODAY_WORKOUT) {
                workoutVm.openTodayCompletedSummary()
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
