package com.ascend.workout.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AvTimer
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.ascend.workout.data.local.entity.ExerciseEntity
import com.ascend.workout.data.local.entity.RoutineWithExercises
import com.ascend.workout.data.local.entity.WorkoutSessionWithSets
import com.ascend.workout.data.local.entity.WorkoutSetEntity
import com.ascend.workout.data.local.entity.WorkoutSetWithExercise
import com.ascend.workout.domain.analytics.MesocycleStatus
import com.ascend.workout.domain.analytics.MuscleRecoveryStatus
import com.ascend.workout.domain.analytics.RecoveryLevel
import com.ascend.workout.domain.model.ExerciseTrackingType
import com.ascend.workout.domain.model.SetType
import com.ascend.workout.domain.model.TimerMode
import com.ascend.workout.domain.model.WeightUnit
import com.ascend.workout.domain.overload.OverloadSuggestion
import com.ascend.workout.domain.util.WarmupSetPlan
import com.ascend.workout.domain.util.WaterCalculator
import com.ascend.workout.domain.util.WorkoutMath
import com.ascend.workout.timer.RestTimerState
import com.ascend.workout.ui.components.AscendCard
import com.ascend.workout.ui.components.IntervalTimerSheetContent
import com.ascend.workout.ui.components.PillBadge
import com.ascend.workout.ui.components.PlateAndWarmupSheetContent
import com.ascend.workout.ui.components.TermInfoButton
import com.ascend.workout.ui.viewmodel.ActiveWorkoutUiState
import com.ascend.workout.ui.viewmodel.FinishedWorkoutSummary
import com.ascend.workout.ui.viewmodel.HomeTelemetryUi
import com.ascend.workout.ui.viewmodel.WorkoutViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow

private data class PlateCalculatorLaunch(
    val exerciseId: Long?,
    val exerciseOrder: Int?,
    val exerciseName: String?,
    val initialWeightKg: Double
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutScreen(
    viewModel: WorkoutViewModel,
    onOpenAiWizard: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenWaterCalculator: () -> Unit = {}
) {
    val activeWorkoutUi by viewModel.activeWorkoutUi.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val lastSummary by viewModel.lastSummary.collectAsStateWithLifecycle()
    val canSyncRoutineChanges by viewModel.canSyncRoutineChanges.collectAsStateWithLifecycle()

    var showExercisePicker by remember { mutableStateOf(false) }
    var swapTarget by remember { mutableStateOf<Pair<Long, Int>?>(null) }
    var editingCueExercise by remember { mutableStateOf<ExerciseEntity?>(null) }
    var showFinishDialog by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var finishNotes by remember { mutableStateOf("") }
    var syncRoutineChanges by remember(showFinishDialog, canSyncRoutineChanges) {
        mutableStateOf(canSyncRoutineChanges)
    }
    var plateCalculatorLaunch by remember { mutableStateOf<PlateCalculatorLaunch?>(null) }
    var showIntervalTimerSheet by remember { mutableStateOf(false) }

    lastSummary?.let { summary ->
        WorkoutSummaryDialog(
            summary = summary,
            unit = settings.weightUnit,
            onDismiss = viewModel::dismissSummary
        )
    }

    editingCueExercise?.let { targetEx ->
        var cueDraft by remember(targetEx.id) { mutableStateOf(targetEx.cueNotes) }
        AlertDialog(
            onDismissRequest = { editingCueExercise = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Cue Notes · ${targetEx.name}") },
            text = {
                OutlinedTextField(
                    value = cueDraft,
                    onValueChange = { cueDraft = it },
                    label = { Text("Setup / form cues (e.g., seat pin 4, pause 1s)") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 4
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateExerciseCueNotes(targetEx.id, cueDraft)
                        editingCueExercise = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingCueExercise = null }) { Text("Cancel") }
            }
        )
    }

    if (showFinishDialog) {
        AlertDialog(
            onDismissRequest = { showFinishDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Finish Workout?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Completed sets will be saved to your history and PRs.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = finishNotes,
                        onValueChange = { finishNotes = it },
                        label = { Text("Session notes (optional)") },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 3
                    )
                    if (canSyncRoutineChanges) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { syncRoutineChanges = !syncRoutineChanges }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Checkbox(
                                checked = syncRoutineChanges,
                                onCheckedChange = { syncRoutineChanges = it }
                            )
                            Text(
                                text = "Update routine template with live exercise & set changes",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.finishWorkout(finishNotes, syncRoutineChanges && canSyncRoutineChanges)
                        finishNotes = ""
                        showFinishDialog = false
                    }
                ) { Text("Save & Finish") }
            },
            dismissButton = {
                TextButton(onClick = { showFinishDialog = false }) { Text("Keep Training") }
            }
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Discard Workout?") },
            text = { Text("All sets logged in this active session will be deleted.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    onClick = {
                        viewModel.discardWorkout()
                        showDiscardDialog = false
                    }
                ) { Text("Discard") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showExercisePicker || swapTarget != null) {
        val exercises by viewModel.exercises.collectAsStateWithLifecycle()
        val currentSwap = swapTarget
        ModalBottomSheet(
            onDismissRequest = {
                showExercisePicker = false
                swapTarget = null
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            ExercisePickerSheetContent(
                title = if (currentSwap != null) "Swap Exercise" else "Add Exercise",
                exercises = exercises,
                onSelect = { exercise ->
                    if (currentSwap != null) {
                        viewModel.swapExercise(currentSwap.first, currentSwap.second, exercise.id)
                        swapTarget = null
                    } else {
                        viewModel.addExercise(exercise.id)
                        showExercisePicker = false
                    }
                }
            )
        }
    }

    plateCalculatorLaunch?.let { launch ->
        ModalBottomSheet(
            onDismissRequest = { plateCalculatorLaunch = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            PlateAndWarmupSheetContent(
                exerciseName = launch.exerciseName,
                initialWeightKg = launch.initialWeightKg,
                unit = settings.weightUnit,
                canInsertWarmups = launch.exerciseId != null && launch.exerciseOrder != null && activeWorkoutUi != null,
                onApplyWarmups = { plans: List<WarmupSetPlan> ->
                    if (launch.exerciseId != null && launch.exerciseOrder != null) {
                        viewModel.insertWarmupSets(launch.exerciseId, launch.exerciseOrder, plans)
                    }
                    plateCalculatorLaunch = null
                }
            )
        }
    }

    if (showIntervalTimerSheet) {
        ModalBottomSheet(
            onDismissRequest = { showIntervalTimerSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            IntervalTimerSheetContent(
                onStartInterval = { mode, workSec, restSec, rounds, label ->
                    viewModel.startIntervalTimer(mode, workSec, restSec, rounds, label)
                    showIntervalTimerSheet = false
                }
            )
        }
    }

    val currentWorkout = activeWorkoutUi
    if (currentWorkout == null) {
        val routines by viewModel.routines.collectAsStateWithLifecycle()
        val readiness by viewModel.muscleReadiness.collectAsStateWithLifecycle()
        val mesocycle by viewModel.mesocycleStatus.collectAsStateWithLifecycle()
        val telemetry by viewModel.homeTelemetry.collectAsStateWithLifecycle()
        IdleWorkoutDashboard(
            routines = routines,
            readiness = readiness,
            mesocycle = mesocycle,
            telemetry = telemetry,
            onQuickLogWater = viewModel::quickLogWater,
            onToggleDeload = viewModel::setDeloadModeEnabled,
            onResetMesocycle = viewModel::resetMesocycleBlock,
            onStartEmpty = { viewModel.startEmptyWorkout() },
            onStartRoutine = viewModel::startFromRoutine,
            onOpenAiWizard = onOpenAiWizard,
            onOpenSettings = onOpenSettings,
            onOpenWaterCalculator = onOpenWaterCalculator,
            onOpenPlateCalculator = {
                plateCalculatorLaunch = PlateCalculatorLaunch(
                    exerciseId = null,
                    exerciseOrder = null,
                    exerciseName = null,
                    initialWeightKg = 60.0
                )
            }
        )
    } else {
        val previousHints by viewModel.previousHints.collectAsStateWithLifecycle()
        val overloadSuggestions by viewModel.overloadSuggestions.collectAsStateWithLifecycle()
        val isRecoveredSession by viewModel.isRecoveredSession.collectAsStateWithLifecycle()
        ActiveWorkoutView(
            workoutUi = currentWorkout,
            isRecoveredSession = isRecoveredSession,
            onDismissRecoveryBanner = viewModel::dismissRecoveryBanner,
            unit = settings.weightUnit,
            defaultRestSeconds = settings.defaultRestSeconds,
            restTimerFlow = viewModel.restTimer,
            previousHints = previousHints,
            overloadSuggestions = overloadSuggestions,
            onUpdateSessionName = viewModel::updateSessionName,
            onStartManualRest = { viewModel.startRestTimer(settings.defaultRestSeconds, "Manual Rest") },
            onOpenIntervalTimer = { showIntervalTimerSheet = true },
            onOpenPlateCalculator = { exId, order, exName, weightKg ->
                plateCalculatorLaunch = PlateCalculatorLaunch(exId, order, exName, weightKg)
            },
            onQuickWarmups = { ex, order, fallbackWeightKg ->
                if (!viewModel.quickGenerateWarmups(ex, order)) {
                    plateCalculatorLaunch = PlateCalculatorLaunch(ex.id, order, ex.name, fallbackWeightKg)
                }
            },
            onStartTimedHold = viewModel::startTimedSetCountdown,
            onPauseResumeRest = viewModel::pauseOrResumeRestTimer,
            onAdjustRest = viewModel::adjustRestTimer,
            onSkipRest = viewModel::skipRestTimer,
            onUpdateSet = viewModel::updateSet,
            onNudgeSet = viewModel::nudgeSetValues,
            onToggleSet = viewModel::toggleSetCompleted,
            onDeleteSet = viewModel::deleteSet,
            onAddSet = { exId, order, setType -> viewModel.addSet(exId, order, setType) },
            onApplyOverload = { order, suggestion -> viewModel.applyOverloadSuggestion(order, suggestion) },
            onCycleSuperset = { order, currentGroup ->
                val nextGroup = when (currentGroup) {
                    null -> 1
                    1 -> 2
                    2 -> 3
                    else -> null
                }
                viewModel.setExerciseSupersetGroup(order, nextGroup)
            },
            onSwapExercise = { oldExId, order -> swapTarget = oldExId to order },
            onMoveExerciseUp = viewModel::moveExerciseUp,
            onMoveExerciseDown = viewModel::moveExerciseDown,
            onEditCueNotes = { ex -> editingCueExercise = ex },
            onRemoveExercise = viewModel::removeExerciseFromSession,
            onOpenExercisePicker = { showExercisePicker = true },
            onFinishClick = { showFinishDialog = true },
            onDiscardClick = { showDiscardDialog = true }
        )
    }
}

@Composable
private fun IdleWorkoutDashboard(
    routines: List<RoutineWithExercises>,
    readiness: List<MuscleRecoveryStatus>,
    mesocycle: MesocycleStatus,
    telemetry: HomeTelemetryUi,
    onQuickLogWater: (Int) -> Unit,
    onToggleDeload: (Boolean) -> Unit,
    onResetMesocycle: () -> Unit,
    onStartEmpty: () -> Unit,
    onStartRoutine: (Long) -> Unit,
    onOpenAiWizard: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenWaterCalculator: () -> Unit,
    onOpenPlateCalculator: () -> Unit
) {
    val trainedMuscles = remember(readiness) {
        readiness.filter { it.hoursSinceLastTrained != null }.sortedBy { it.readinessPercent }
    }
    val heroRoutine = remember(routines, telemetry.upNextRoutineId) {
        telemetry.upNextRoutineId?.let { id -> routines.firstOrNull { it.routine.id == id } }
            ?: routines.firstOrNull()
    }
    val remainingRoutines = remember(routines, heroRoutine) {
        val heroId = heroRoutine?.routine?.id
        if (heroId == null) routines else routines.filterNot { it.routine.id == heroId }
    }
    val quickCupMl = remember(telemetry.unit) {
        WaterCalculator.defaultQuickCupOptionsMl(telemetry.unit).firstOrNull() ?: 250
    }
    val weekProgress = (telemetry.workoutsThisWeek.toFloat() / telemetry.weeklyGoal.coerceAtLeast(1).toFloat())
        .coerceIn(0f, 1f)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "header", contentType = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ASCEND",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Ready to Train",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                IconButton(onClick = onOpenWaterCalculator) {
                    Icon(
                        imageVector = Icons.Rounded.WaterDrop,
                        contentDescription = "Water Intake Calculator & Reminder",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onOpenPlateCalculator) {
                    Icon(
                        imageVector = Icons.Rounded.Calculate,
                        contentDescription = "Plate Calculator & Warm-up Generator",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item(key = "telemetry_strip", contentType = "telemetry_strip") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AscendCard(
                    modifier = Modifier
                        .weight(1f)
                        .height(116.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Workouts",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${telemetry.workoutsThisWeek} / ${telemetry.weeklyGoal}",
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                        LinearProgressIndicator(
                            progress = { weekProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    }
                }

                AscendCard(
                    modifier = Modifier
                        .weight(1.1f)
                        .height(116.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenWaterCalculator() },
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Hydration",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${WaterCalculator.formatTotalVolume(telemetry.todayWaterMl, telemetry.unit)} / ${WaterCalculator.formatTotalVolume(telemetry.waterGoalMl, telemetry.unit)}",
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            onClick = { onQuickLogWater(quickCupMl) },
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = "+${WaterCalculator.formatCupSize(quickCupMl, telemetry.unit)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                AscendCard(
                    modifier = Modifier
                        .weight(0.95f)
                        .height(116.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Block",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                TermInfoButton(
                                    term = "Mesocycle & Deload",
                                    explanation = "A Mesocycle tracks weeks inside a 4–6 week progressive block. Enabling Deload scales overload targets to ~75% load and ~70% reps for active recovery."
                                )
                            }
                            Text(
                                text = "Wk ${mesocycle.blockWeek}",
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = when {
                                mesocycle.deloadModeActive -> "Deload On"
                                mesocycle.deloadSuggested -> "Deload Due"
                                else -> "Ready"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (mesocycle.deloadModeActive || mesocycle.deloadSuggested) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            maxLines = 1
                        )
                    }
                }
            }
        }

        item(key = "hero_up_next", contentType = "hero_card") {
            if (heroRoutine != null) {
                val heroPreview = remember(heroRoutine.exercises) {
                    heroRoutine.exercises
                        .sortedBy { it.routineExercise.orderIndex }
                        .take(3)
                        .joinToString(" • ") { it.exercise.name }
                }
                AscendCard(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PillBadge(
                            text = "UP NEXT • ${heroRoutine.routine.splitTag}",
                            backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "${heroRoutine.exercises.size} exercises",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = heroRoutine.routine.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (heroPreview.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = heroPreview,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { onStartRoutine(heroRoutine.routine.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Start Workout",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    FilledTonalButton(
                        onClick = onStartEmpty,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Start Empty Workout", fontWeight = FontWeight.Medium)
                    }
                }
            } else {
                Button(
                    onClick = onStartEmpty,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Start Empty Workout",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        item(key = "ai_banner", contentType = "ai_banner") {
            AscendCard(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "AI Routine Builder",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Copy a tailored prompt, ask any AI model, and paste JSON straight into Ascend.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = onOpenAiWizard,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text("Open")
                    }
                }
            }
        }

        if (trainedMuscles.isNotEmpty() || mesocycle.deloadModeActive || mesocycle.deloadSuggested) {
            item(key = "readiness_mesocycle", contentType = "readiness_card") {
                AscendCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Mesocycle & Readiness",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                TermInfoButton(
                                    term = "Mesocycle & Deload",
                                    explanation = "Shows where you are in your current training block and lets you toggle Deload mode (~75% suggested load, ~70% reps) when fatigue accumulates."
                                )
                            }
                            Text(
                                text = mesocycle.summaryText,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (mesocycle.deloadSuggested || mesocycle.deloadModeActive) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        FilterChip(
                            selected = mesocycle.deloadModeActive,
                            onClick = { onToggleDeload(!mesocycle.deloadModeActive) },
                            label = { Text(if (mesocycle.deloadModeActive) "Deload On" else "Deload") }
                        )
                    }
                    if (mesocycle.deloadSuggested || mesocycle.blockWeek >= 4) {
                        Spacer(Modifier.height(6.dp))
                        TextButton(
                            onClick = onResetMesocycle,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Start New Mesocycle Block (Week 1)")
                        }
                    }
                    if (trainedMuscles.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            trainedMuscles.forEach { status ->
                                val bg = when (status.level) {
                                    RecoveryLevel.READY -> MaterialTheme.colorScheme.primaryContainer
                                    RecoveryLevel.RECOVERING -> MaterialTheme.colorScheme.secondaryContainer
                                    RecoveryLevel.FATIGUED -> MaterialTheme.colorScheme.errorContainer
                                }
                                val fg = when (status.level) {
                                    RecoveryLevel.READY -> MaterialTheme.colorScheme.onPrimaryContainer
                                    RecoveryLevel.RECOVERING -> MaterialTheme.colorScheme.onSecondaryContainer
                                    RecoveryLevel.FATIGUED -> MaterialTheme.colorScheme.onErrorContainer
                                }
                                PillBadge(
                                    text = "${status.muscleGroup.displayName} ${status.readinessPercent}%",
                                    backgroundColor = bg,
                                    contentColor = fg
                                )
                            }
                        }
                    }
                }
            }
        }

        if (remainingRoutines.isNotEmpty() || routines.isEmpty()) {
            item(key = "routines_heading", contentType = "section_heading") {
                Text(
                    text = if (heroRoutine != null) "Other Routines" else "Start From Routine",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        if (routines.isEmpty()) {
            item(key = "empty_routines", contentType = "empty_card") {
                AscendCard {
                    Text(
                        "No routines yet. Create one in the Routines tab or import with AI!",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(
                items = remainingRoutines,
                key = { it.routine.id },
                contentType = { "routine_card" }
            ) { rw ->
                val preview = remember(rw.exercises) {
                    rw.exercises
                        .sortedBy { it.routineExercise.orderIndex }
                        .take(3)
                        .joinToString(" • ") { it.exercise.name }
                }
                AscendCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PillBadge(
                                    text = rw.routine.splitTag,
                                    backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "${rw.exercises.size} exercises",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = rw.routine.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (preview.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = preview,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        FilledTonalButton(
                            onClick = { onStartRoutine(rw.routine.id) },
                            shape = RoundedCornerShape(999.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text("Start", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionElapsedClock(startedAtMillis: Long) {
    var elapsedSeconds by remember(startedAtMillis) {
        mutableLongStateOf(((System.currentTimeMillis() - startedAtMillis) / 1000L).coerceAtLeast(0L))
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(startedAtMillis, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val now = System.currentTimeMillis()
                val diffMs = (now - startedAtMillis).coerceAtLeast(0L)
                elapsedSeconds = diffMs / 1000L
                val untilNextSecondMs = (1000L - (diffMs % 1000L)).coerceIn(100L, 1000L)
                delay(untilNextSecondMs)
            }
        }
    }

    Text(
        text = WorkoutMath.formatDurationSeconds(elapsedSeconds),
        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun RestTimerBanner(
    restTimerFlow: StateFlow<RestTimerState>,
    onAdjustRest: (Int) -> Unit,
    onPauseResumeRest: () -> Unit,
    onSkipRest: () -> Unit
) {
    val restTimer by restTimerFlow.collectAsStateWithLifecycle()

    AnimatedVisibility(visible = restTimer.isActive) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        val headerText = if (restTimer.mode == TimerMode.REST) {
                            "REST TIMER"
                        } else {
                            "${restTimer.mode.displayName.uppercase()} · ROUND ${restTimer.currentRound}/${restTimer.totalRounds} · ${restTimer.phase.label.uppercase()}"
                        }
                        Text(
                            text = headerText,
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (restTimer.exerciseName.isNotBlank()) {
                            Text(
                                text = restTimer.exerciseName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = WorkoutMath.formatDurationSeconds(restTimer.remainingSeconds.toLong()),
                        style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                LinearProgressIndicator(
                    progress = { restTimer.progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainer
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { onAdjustRest(-15) },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minWidth = 1.dp, minHeight = 36.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("-15s", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { onAdjustRest(15) },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minWidth = 1.dp, minHeight = 36.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("+15s", style = MaterialTheme.typography.labelMedium)
                    }
                    FilledTonalButton(
                        onClick = onPauseResumeRest,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minWidth = 1.dp, minHeight = 36.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = if (restTimer.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (restTimer.isRunning) "Pause" else "Resume",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    FilledTonalButton(
                        onClick = onSkipRest,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minWidth = 1.dp, minHeight = 36.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Skip", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveWorkoutView(
    workoutUi: ActiveWorkoutUiState,
    isRecoveredSession: Boolean,
    onDismissRecoveryBanner: () -> Unit,
    unit: WeightUnit,
    defaultRestSeconds: Int,
    restTimerFlow: StateFlow<RestTimerState>,
    previousHints: Map<Long, List<WorkoutSetEntity>>,
    overloadSuggestions: Map<Long, OverloadSuggestion>,
    onUpdateSessionName: (String) -> Unit,
    onStartManualRest: () -> Unit,
    onOpenIntervalTimer: () -> Unit,
    onOpenPlateCalculator: (Long, Int, String, Double) -> Unit,
    onQuickWarmups: (ExerciseEntity, Int, Double) -> Unit,
    onStartTimedHold: (Int, String) -> Unit,
    onPauseResumeRest: () -> Unit,
    onAdjustRest: (Int) -> Unit,
    onSkipRest: () -> Unit,
    onUpdateSet: (WorkoutSetEntity, Double, Int, Float?, SetType, Int?, Double?) -> Unit,
    onNudgeSet: (WorkoutSetEntity, ExerciseEntity, Double, Int) -> Unit,
    onToggleSet: (WorkoutSetEntity, ExerciseEntity) -> Unit,
    onDeleteSet: (Long) -> Unit,
    onAddSet: (Long, Int, SetType) -> Unit,
    onApplyOverload: (Int, OverloadSuggestion) -> Unit,
    onCycleSuperset: (Int, Int?) -> Unit,
    onSwapExercise: (Long, Int) -> Unit,
    onMoveExerciseUp: (Int) -> Unit,
    onMoveExerciseDown: (Int) -> Unit,
    onEditCueNotes: (ExerciseEntity) -> Unit,
    onRemoveExercise: (Long, Int) -> Unit,
    onOpenExercisePicker: () -> Unit,
    onFinishClick: () -> Unit,
    onDiscardClick: () -> Unit
) {
    val grouped = workoutUi.groups
    val liveVolumeKg = workoutUi.liveVolumeKg
    val completedCount = workoutUi.completedCount

    var editingTitle by remember(workoutUi.session.id) {
        mutableStateOf(workoutUi.session.name)
    }
    var expandedCompletedIds by remember(workoutUi.session.id) {
        mutableStateOf(emptySet<Long>())
    }
    var focusedSetId by remember(workoutUi.session.id) {
        mutableStateOf<Long?>(null)
    }

    val activeTargetPair = remember(grouped, focusedSetId) {
        val byFocus = focusedSetId?.let { id ->
            grouped.firstNotNullOfOrNull { g ->
                g.sets.firstOrNull { it.set.id == id }?.let { g.exercise to it.set }
            }
        }
        byFocus ?: grouped.firstNotNullOfOrNull { g ->
            g.sets.firstOrNull { !it.set.isCompleted }?.let { g.exercise to it.set }
        }
    }
    val weightStep = if (unit == WeightUnit.KG) 2.5 else 5.0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Compact 2-line active workout header
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 1.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BasicTextField(
                        value = editingTitle,
                        onValueChange = {
                            editingTitle = it
                            onUpdateSessionName(it)
                        },
                        maxLines = 2,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        textStyle = MaterialTheme.typography.titleLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = onFinishClick,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.defaultMinSize(minWidth = 1.dp, minHeight = 36.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Text("Finish", fontWeight = FontWeight.SemiBold)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SessionElapsedClock(startedAtMillis = workoutUi.session.startedAt)
                        Text(
                            text = WorkoutMath.formatWeight(liveVolumeKg, unit),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$completedCount / ${workoutUi.totalSetCount} sets",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onOpenIntervalTimer,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.Rounded.AvTimer,
                                contentDescription = "EMOM / Circuit Timer",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onStartManualRest,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Timer,
                                contentDescription = "Start ${defaultRestSeconds}s timer",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onDiscardClick,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Discard workout",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isRecoveredSession) {
                item(key = "recovery_banner", contentType = "recovery_banner") {
                    val startLabel = remember(workoutUi.session.startedAt) {
                        java.text.SimpleDateFormat("MMM d, h:mm a", java.util.Locale.US)
                            .format(java.util.Date(workoutUi.session.startedAt))
                    }
                    AscendCard(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        borderColor = MaterialTheme.colorScheme.secondary
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Resume Active Workout",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "Recovered session started $startLabel (${workoutUi.totalSetCount} sets)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                )
                            }
                            IconButton(onClick = onDismissRecoveryBanner, modifier = Modifier.size(28.dp)) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Dismiss recovery banner",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (grouped.isEmpty()) {
                item(key = "empty_workout", contentType = "empty_workout") {
                    AscendCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Rounded.FitnessCenter,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text("No exercises yet", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Tap Add Exercise below to start logging sets.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            itemsIndexed(
                items = grouped,
                key = { _, group -> group.firstSetId },
                contentType = { _, group ->
                    val allDone = group.sets.isNotEmpty() && group.sets.all { it.set.isCompleted }
                    if (allDone && group.firstSetId !in expandedCompletedIds) "collapsed_exercise" else "exercise_log_card"
                }
            ) { groupIndex, group ->
                val allDone = group.sets.isNotEmpty() && group.sets.all { it.set.isCompleted }
                val isCollapsed = allDone && group.firstSetId !in expandedCompletedIds
                if (isCollapsed) {
                    CollapsedCompletedExerciseCard(
                        exercise = group.exercise,
                        sets = group.sets,
                        unit = unit,
                        onExpand = {
                            expandedCompletedIds = expandedCompletedIds + group.firstSetId
                        }
                    )
                } else {
                    val activeWeightKg = group.activeWeightKg
                    ExerciseLogCard(
                        exercise = group.exercise,
                        sets = group.sets,
                        previousSets = previousHints[group.exercise.id].orEmpty(),
                        overloadSuggestion = overloadSuggestions[group.exercise.id],
                        supersetGroup = group.sets.firstOrNull()?.set?.supersetGroup,
                        canMoveUp = groupIndex > 0,
                        canMoveDown = groupIndex in 0 until grouped.lastIndex,
                        canCollapse = allDone,
                        focusedSetId = focusedSetId,
                        unit = unit,
                        onCollapse = {
                            expandedCompletedIds = expandedCompletedIds - group.firstSetId
                        },
                        onFocusSet = { setId -> focusedSetId = setId },
                        onUpdateSet = onUpdateSet,
                        onToggleSet = { set -> onToggleSet(set, group.exercise) },
                        onDeleteSet = onDeleteSet,
                        onAddSet = { setType -> onAddSet(group.exercise.id, group.order, setType) },
                        onQuickWarmups = {
                            onQuickWarmups(group.exercise, group.order, activeWeightKg)
                        },
                        onOpenPlateCalculator = {
                            onOpenPlateCalculator(group.exercise.id, group.order, group.exercise.name, activeWeightKg)
                        },
                        onStartTimedHold = { seconds ->
                            onStartTimedHold(seconds, group.exercise.name)
                        },
                        onApplyOverload = { suggestion ->
                            onApplyOverload(group.order, suggestion)
                        },
                        onCycleSuperset = {
                            onCycleSuperset(group.order, group.sets.firstOrNull()?.set?.supersetGroup)
                        },
                        onSwapExercise = { onSwapExercise(group.exercise.id, group.order) },
                        onMoveUp = { onMoveExerciseUp(group.order) },
                        onMoveDown = { onMoveExerciseDown(group.order) },
                        onEditCueNotes = { onEditCueNotes(group.exercise) },
                        onRemoveExercise = { onRemoveExercise(group.exercise.id, group.order) }
                    )
                }
            }

            item(key = "add_exercise_btn", contentType = "add_exercise_btn") {
                OutlinedButton(
                    onClick = onOpenExercisePicker,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Add Exercise", fontWeight = FontWeight.Medium)
                }
            }
        }

        // Bottom-Docked Thumb Zone: Quick-adjust bar + isolated RestTimerBanner
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 2.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                activeTargetPair?.let { (targetEx, targetSet) ->
                    val deltaUnitText = if (unit == WeightUnit.KG) "2.5" else "5"
                    val secondLabel = when (targetEx.trackingType) {
                        ExerciseTrackingType.TIMED -> "5s"
                        ExerciseTrackingType.CARDIO -> "1m"
                        ExerciseTrackingType.WEIGHT_REPS -> "1"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalButton(
                            onClick = { onNudgeSet(targetSet, targetEx, -weightStep, 0) },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minWidth = 1.dp, minHeight = 36.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text("-$deltaUnitText", style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"))
                        }
                        FilledTonalButton(
                            onClick = { onNudgeSet(targetSet, targetEx, weightStep, 0) },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minWidth = 1.dp, minHeight = 36.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text("+$deltaUnitText", style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"))
                        }
                        FilledTonalButton(
                            onClick = { onNudgeSet(targetSet, targetEx, 0.0, -1) },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minWidth = 1.dp, minHeight = 36.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text("-$secondLabel", style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"))
                        }
                        FilledTonalButton(
                            onClick = { onNudgeSet(targetSet, targetEx, 0.0, 1) },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minWidth = 1.dp, minHeight = 36.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text("+$secondLabel", style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"))
                        }
                        Button(
                            onClick = { onToggleSet(targetSet, targetEx) },
                            modifier = Modifier
                                .weight(1.25f)
                                .defaultMinSize(minWidth = 1.dp, minHeight = 36.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = if (targetSet.isCompleted) "Undo" else "Next ✓",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
                // Isolated Rest Timer subscription so ticks never recompose the exercise list
                RestTimerBanner(
                    restTimerFlow = restTimerFlow,
                    onAdjustRest = onAdjustRest,
                    onPauseResumeRest = onPauseResumeRest,
                    onSkipRest = onSkipRest
                )
            }
        }
    }
}

@Composable
private fun CollapsedCompletedExerciseCard(
    exercise: ExerciseEntity,
    sets: List<WorkoutSetWithExercise>,
    unit: WeightUnit,
    onExpand: () -> Unit
) {
    val summary = remember(sets, unit, exercise.trackingType) {
        val count = sets.size
        val hasPr = sets.any { it.set.hasAnyPr }
        val topText = when (exercise.trackingType) {
            ExerciseTrackingType.WEIGHT_REPS -> {
                val top = sets.maxByOrNull { it.set.weightKg * it.set.reps }?.set
                top?.let { "${WorkoutMath.formatWeight(it.weightKg, unit)} × ${it.reps}" } ?: ""
            }
            ExerciseTrackingType.TIMED -> {
                val top = sets.maxByOrNull { it.set.durationSeconds ?: 0 }?.set
                top?.let { "${it.durationSeconds ?: 0}s" } ?: ""
            }
            ExerciseTrackingType.CARDIO -> {
                val top = sets.maxByOrNull { it.set.distanceMeters ?: 0.0 }?.set
                top?.let { WorkoutMath.formatDistance(it.distanceMeters ?: 0.0, unit) } ?: ""
            }
        }
        Triple("$count/$count sets" + if (topText.isNotBlank()) " • Top $topText" else "", hasPr, sets.any { it.set.isPr })
    }

    AscendCard(
        modifier = Modifier.clickable(onClick = onExpand),
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Completed",
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = exercise.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (summary.second) {
                        PillBadge(
                            text = if (summary.third) "★ 1RM" else "★ PR",
                            backgroundColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
                Text(
                    text = summary.first,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = "Expand completed sets",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ExerciseLogCard(
    exercise: ExerciseEntity,
    sets: List<WorkoutSetWithExercise>,
    previousSets: List<WorkoutSetEntity>,
    overloadSuggestion: OverloadSuggestion?,
    supersetGroup: Int?,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    canCollapse: Boolean,
    focusedSetId: Long?,
    unit: WeightUnit,
    onCollapse: () -> Unit,
    onFocusSet: (Long) -> Unit,
    onUpdateSet: (WorkoutSetEntity, Double, Int, Float?, SetType, Int?, Double?) -> Unit,
    onToggleSet: (WorkoutSetEntity) -> Unit,
    onDeleteSet: (Long) -> Unit,
    onAddSet: (SetType) -> Unit,
    onQuickWarmups: () -> Unit,
    onOpenPlateCalculator: () -> Unit,
    onStartTimedHold: (Int) -> Unit,
    onApplyOverload: (OverloadSuggestion) -> Unit,
    onCycleSuperset: () -> Unit,
    onSwapExercise: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEditCueNotes: () -> Unit,
    onRemoveExercise: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    val lastSetHint = remember(previousSets, unit, exercise.trackingType) {
        if (previousSets.isEmpty()) {
            null
        } else {
            when (exercise.trackingType) {
                ExerciseTrackingType.TIMED -> {
                    val top = previousSets.maxByOrNull { it.durationSeconds ?: 0 } ?: previousSets.first()
                    val sec = top.durationSeconds ?: 0
                    val weightPart = if (top.weightKg > 0.0) "${WorkoutMath.formatWeight(top.weightKg, unit)} · " else ""
                    "Last: $weightPart${sec}s"
                }
                ExerciseTrackingType.CARDIO -> {
                    val top = previousSets.maxByOrNull { it.distanceMeters ?: 0.0 } ?: previousSets.first()
                    val dist = WorkoutMath.formatDistance(top.distanceMeters ?: 0.0, unit)
                    val dur = WorkoutMath.formatDurationSeconds((top.durationSeconds ?: 0).toLong())
                    "Last: $dist · $dur"
                }
                ExerciseTrackingType.WEIGHT_REPS -> {
                    val top = previousSets.maxByOrNull { it.weightKg * it.reps } ?: previousSets.first()
                    "Last: ${WorkoutMath.formatWeight(top.weightKg, unit)} × ${top.reps}"
                }
            }
        }
    }

    val supersetTag = when (supersetGroup) {
        1 -> "SS A"
        2 -> "SS B"
        3 -> "SS C"
        else -> null
    }

    AscendCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = exercise.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        onClick = onCycleSuperset,
                        shape = RoundedCornerShape(999.dp),
                        color = if (supersetTag != null) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                    ) {
                        Text(
                            text = supersetTag ?: "+ SS",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (supersetTag != null) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    TermInfoButton(
                        term = "Superset (SS)",
                        explanation = "Tap + SS to link two or more exercises into a superset (SS A, SS B, SS C) so you perform them back-to-back with minimal rest."
                    )
                    if (canCollapse) {
                        TextButton(
                            onClick = onCollapse,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier.defaultMinSize(minWidth = 1.dp, minHeight = 24.dp)
                        ) {
                            Text("Collapse", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Text(
                    text = "${exercise.muscleGroup.displayName} • ${exercise.equipment.displayName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (lastSetHint != null) {
                    Text(
                        text = lastSetHint,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                if (exercise.cueNotes.isNotBlank()) {
                    Surface(
                        onClick = onEditCueNotes,
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.EditNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = exercise.cueNotes,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            if (exercise.trackingType == ExerciseTrackingType.TIMED) {
                val defaultHoldSec = sets.firstOrNull { !it.set.isCompleted }?.set?.durationSeconds
                    ?: sets.firstOrNull()?.set?.durationSeconds
                    ?: 45
                IconButton(
                    onClick = { onStartTimedHold(defaultHoldSec) },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Rounded.Timer,
                        contentDescription = "Start Hold Timer",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else if (exercise.trackingType == ExerciseTrackingType.WEIGHT_REPS) {
                IconButton(
                    onClick = onOpenPlateCalculator,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Rounded.Calculate,
                        contentDescription = "Plate Calculator & Warm-up",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        contentDescription = "Exercise actions",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Swap Exercise") },
                        leadingIcon = { Icon(Icons.Rounded.SwapHoriz, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onSwapExercise()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Move Up") },
                        leadingIcon = { Icon(Icons.Rounded.ArrowUpward, contentDescription = null) },
                        enabled = canMoveUp,
                        onClick = {
                            menuExpanded = false
                            onMoveUp()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Move Down") },
                        leadingIcon = { Icon(Icons.Rounded.ArrowDownward, contentDescription = null) },
                        enabled = canMoveDown,
                        onClick = {
                            menuExpanded = false
                            onMoveDown()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (exercise.cueNotes.isBlank()) "Add Cue Note" else "Edit Cue Note") },
                        leadingIcon = { Icon(Icons.Rounded.EditNote, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onEditCueNotes()
                        }
                    )
                    if (exercise.trackingType == ExerciseTrackingType.WEIGHT_REPS) {
                        DropdownMenuItem(
                            text = { Text("Plate Calculator & Warm-up") },
                            leadingIcon = { Icon(Icons.Rounded.Calculate, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onOpenPlateCalculator()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Remove Exercise", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onRemoveExercise()
                        }
                    )
                }
            }
        }

        if (overloadSuggestion != null) {
            Spacer(Modifier.height(8.dp))
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.TrendingUp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Target: ${WorkoutMath.formatWeight(overloadSuggestion.suggestedWeightKg, unit)} × ${overloadSuggestion.suggestedReps}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = overloadSuggestion.rationale,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    FilledTonalButton(
                        onClick = { onApplyOverload(overloadSuggestion) },
                        modifier = Modifier.defaultMinSize(minWidth = 1.dp, minHeight = 32.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Apply", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        val firstColLabel = when (exercise.trackingType) {
            ExerciseTrackingType.CARDIO -> WorkoutMath.distanceUnitLabel(unit).uppercase()
            ExerciseTrackingType.TIMED -> "+${unit.label.uppercase()}"
            ExerciseTrackingType.WEIGHT_REPS -> unit.label.uppercase()
        }
        val secondColLabel = when (exercise.trackingType) {
            ExerciseTrackingType.CARDIO -> "MIN"
            ExerciseTrackingType.TIMED -> "SEC"
            ExerciseTrackingType.WEIGHT_REPS -> "REPS"
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "SET",
                modifier = Modifier.width(32.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Text(
                firstColLabel,
                modifier = Modifier.weight(1.1f),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Text(
                secondColLabel,
                modifier = Modifier.weight(0.95f),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Row(
                modifier = Modifier.weight(0.85f),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "RPE",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TermInfoButton(
                    term = "RPE (Rate of Perceived Exertion)",
                    explanation = "Scale from 1 to 10 measuring set difficulty. RPE 8 means ~2 reps left in reserve; RPE 9 means ~1 rep left; RPE 10 is all-out failure."
                )
            }
            Spacer(Modifier.width(72.dp))
        }

        Spacer(Modifier.height(8.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            sets.forEachIndexed { idx, wrapper ->
                SetRowItem(
                    set = wrapper.set,
                    trackingType = exercise.trackingType,
                    displayNumber = idx + 1,
                    isFocused = focusedSetId == wrapper.set.id,
                    unit = unit,
                    onFocus = { onFocusSet(wrapper.set.id) },
                    onUpdate = onUpdateSet,
                    onToggle = { onToggleSet(wrapper.set) },
                    onDelete = { onDeleteSet(wrapper.set.id) }
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TextButton(
                onClick = { onAddSet(SetType.WORKING) },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add Set", maxLines = 1)
            }
            if (exercise.trackingType == ExerciseTrackingType.WEIGHT_REPS) {
                TextButton(
                    onClick = { onAddSet(SetType.DROP_SET) },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Drop", maxLines = 1)
                }
                TextButton(
                    onClick = onQuickWarmups,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Text("Warm-Ups", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun SetRowItem(
    set: WorkoutSetEntity,
    trackingType: ExerciseTrackingType,
    displayNumber: Int,
    isFocused: Boolean,
    unit: WeightUnit,
    onFocus: () -> Unit,
    onUpdate: (WorkoutSetEntity, Double, Int, Float?, SetType, Int?, Double?) -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    var firstColText by remember(set.id, unit, trackingType) {
        mutableStateOf(
            when (trackingType) {
                ExerciseTrackingType.CARDIO -> {
                    val m = set.distanceMeters ?: 0.0
                    if (m > 0.0) WorkoutMath.formatDistanceNumber(m, unit) else ""
                }
                ExerciseTrackingType.TIMED, ExerciseTrackingType.WEIGHT_REPS -> {
                    if (set.weightKg > 0.0) WorkoutMath.formatWeightNumber(set.weightKg, unit) else ""
                }
            }
        )
    }
    var secondColText by remember(set.id, trackingType) {
        mutableStateOf(
            when (trackingType) {
                ExerciseTrackingType.CARDIO -> {
                    val mins = (set.durationSeconds ?: 0) / 60
                    if (mins > 0) mins.toString() else ""
                }
                ExerciseTrackingType.TIMED -> {
                    val sec = set.durationSeconds ?: 0
                    if (sec > 0) sec.toString() else ""
                }
                ExerciseTrackingType.WEIGHT_REPS -> {
                    if (set.reps > 0) set.reps.toString() else ""
                }
            }
        )
    }
    var rpeText by remember(set.id) {
        mutableStateOf(set.rpe?.let { if (it % 1f == 0f) it.toInt().toString() else it.toString() } ?: "")
    }

    LaunchedEffect(set.weightKg, set.reps, set.durationSeconds, set.distanceMeters, set.rpe, unit, trackingType) {
        when (trackingType) {
            ExerciseTrackingType.CARDIO -> {
                val meters = set.distanceMeters ?: 0.0
                val expected = WorkoutMath.toDisplayDistance(meters, unit)
                val parsed = firstColText.toDoubleOrNull()
                if (parsed == null && meters > 0.0) {
                    firstColText = WorkoutMath.formatDistanceNumber(meters, unit)
                } else if (parsed != null && kotlin.math.abs(parsed - expected) > 0.1 && firstColText.lastOrNull() != '.') {
                    firstColText = if (meters > 0.0) WorkoutMath.formatDistanceNumber(meters, unit) else ""
                }
                val mins = (set.durationSeconds ?: 0) / 60
                if (mins > 0 && secondColText.toIntOrNull() != mins) {
                    secondColText = mins.toString()
                }
            }
            ExerciseTrackingType.TIMED -> {
                val parsed = firstColText.toDoubleOrNull()
                val expected = WorkoutMath.toDisplayWeight(set.weightKg, unit)
                if (parsed == null && set.weightKg > 0.0) {
                    firstColText = WorkoutMath.formatWeightNumber(set.weightKg, unit)
                } else if (parsed != null && kotlin.math.abs(parsed - expected) > 0.2 && firstColText.lastOrNull() != '.') {
                    firstColText = if (set.weightKg > 0.0) WorkoutMath.formatWeightNumber(set.weightKg, unit) else ""
                }
                val sec = set.durationSeconds ?: 0
                if (sec > 0 && secondColText.toIntOrNull() != sec) {
                    secondColText = sec.toString()
                }
            }
            ExerciseTrackingType.WEIGHT_REPS -> {
                val parsed = firstColText.toDoubleOrNull()
                val expected = WorkoutMath.toDisplayWeight(set.weightKg, unit)
                if (parsed == null && set.weightKg > 0.0) {
                    firstColText = WorkoutMath.formatWeightNumber(set.weightKg, unit)
                } else if (parsed != null && kotlin.math.abs(parsed - expected) > 0.2 && firstColText.lastOrNull() != '.') {
                    firstColText = if (set.weightKg > 0.0) WorkoutMath.formatWeightNumber(set.weightKg, unit) else ""
                }
                if (set.reps > 0 && secondColText.toIntOrNull() != set.reps) {
                    secondColText = set.reps.toString()
                }
            }
        }
        val expectedRpe = set.rpe?.let { if (it % 1f == 0f) it.toInt().toString() else it.toString() } ?: ""
        val parsedRpe = rpeText.toFloatOrNull()
        if (parsedRpe == null && set.rpe != null) {
            rpeText = expectedRpe
        } else if (parsedRpe != null && (set.rpe == null || kotlin.math.abs(parsedRpe - set.rpe) > 0.05f) && rpeText.lastOrNull() != '.') {
            rpeText = expectedRpe
        }
    }

    val effectiveType = if (set.isWarmup && set.setType == SetType.WORKING) SetType.WARMUP else set.setType

    fun pushUpdate(setType: SetType = effectiveType) {
        when (trackingType) {
            ExerciseTrackingType.CARDIO -> {
                val distDisplay = firstColText.toDoubleOrNull() ?: 0.0
                val durSeconds = (secondColText.toIntOrNull() ?: 0) * 60
                onUpdate(set, 0.0, 0, rpeText.toFloatOrNull(), setType, durSeconds, distDisplay)
            }
            ExerciseTrackingType.TIMED -> {
                val weightDisplay = firstColText.toDoubleOrNull() ?: 0.0
                val durSeconds = secondColText.toIntOrNull() ?: 0
                onUpdate(set, weightDisplay, 0, rpeText.toFloatOrNull(), setType, durSeconds, null)
            }
            ExerciseTrackingType.WEIGHT_REPS -> {
                onUpdate(
                    set,
                    firstColText.toDoubleOrNull() ?: 0.0,
                    secondColText.toIntOrNull() ?: 0,
                    rpeText.toFloatOrNull(),
                    setType,
                    null,
                    null
                )
            }
        }
    }

    val rowBg = when {
        set.isCompleted -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        isFocused -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(rowBg)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(
            modifier = Modifier.width(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val badgeBg = when (effectiveType) {
                SetType.WARMUP -> MaterialTheme.colorScheme.tertiaryContainer
                SetType.DROP_SET -> MaterialTheme.colorScheme.secondaryContainer
                SetType.FAILURE -> MaterialTheme.colorScheme.errorContainer
                SetType.WORKING -> MaterialTheme.colorScheme.surfaceContainer
            }
            val badgeFg = when (effectiveType) {
                SetType.WARMUP -> MaterialTheme.colorScheme.onTertiaryContainer
                SetType.DROP_SET -> MaterialTheme.colorScheme.onSecondaryContainer
                SetType.FAILURE -> MaterialTheme.colorScheme.onErrorContainer
                SetType.WORKING -> MaterialTheme.colorScheme.onSurface
            }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(badgeBg)
                    .clickable {
                        val nextType = when (effectiveType) {
                            SetType.WORKING -> SetType.WARMUP
                            SetType.WARMUP -> SetType.DROP_SET
                            SetType.DROP_SET -> SetType.FAILURE
                            SetType.FAILURE -> SetType.WORKING
                        }
                        pushUpdate(setType = nextType)
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = effectiveType.shortBadge.ifEmpty { displayNumber.toString() },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = badgeFg
                )
            }
            if (set.hasAnyPr) {
                val prLabels = buildList {
                    if (set.isPr) add(if (trackingType == ExerciseTrackingType.WEIGHT_REPS) "1RM" else "PR")
                    if (set.isRepPr) add("REP")
                    if (set.isVolumePr) add("VOL")
                }
                Text(
                    text = prLabels.joinToString("·"),
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.sp),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.tertiary,
                    maxLines = 1
                )
            }
        }

        CompactNumberBox(
            value = firstColText,
            placeholder = "0",
            keyboardType = KeyboardType.Decimal,
            modifier = Modifier.weight(1.1f),
            onFocus = onFocus,
            onValueChange = {
                firstColText = it
                pushUpdate()
            }
        )

        CompactNumberBox(
            value = secondColText,
            placeholder = "0",
            keyboardType = KeyboardType.Number,
            modifier = Modifier.weight(0.95f),
            onFocus = onFocus,
            onValueChange = {
                secondColText = it
                pushUpdate()
            }
        )

        CompactNumberBox(
            value = rpeText,
            placeholder = "-",
            keyboardType = KeyboardType.Decimal,
            modifier = Modifier.weight(0.85f),
            onFocus = onFocus,
            onValueChange = {
                rpeText = it
                pushUpdate()
            }
        )

        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (set.isCompleted) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    }
                )
                .clickable(
                    onClickLabel = if (set.isCompleted) {
                        "Mark set incomplete"
                    } else {
                        "Mark set complete"
                    },
                    role = Role.Checkbox
                ) { onToggle() }
                .semantics {
                    contentDescription = "Set ${set.setNumber} completion"
                    toggleableState = ToggleableState(set.isCompleted)
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.Check,
                contentDescription = null,
                tint = if (set.isCompleted) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(18.dp)
            )
        }

        IconButton(
            onClick = onDelete,
            modifier = Modifier.size(28.dp)
        ) {
            Icon(
                Icons.Rounded.Close,
                contentDescription = "Delete set",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun CompactNumberBox(
    value: String,
    placeholder: String,
    keyboardType: KeyboardType,
    modifier: Modifier = Modifier,
    onFocus: () -> Unit = {},
    onValueChange: (String) -> Unit
) {
    BasicTextField(
        value = value,
        onValueChange = { input ->
            val filtered = input.filter { it.isDigit() || (keyboardType == KeyboardType.Decimal && it == '.') }
            if (filtered.count { it == '.' } <= 1 && filtered.length <= 6) {
                onValueChange(filtered)
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        textStyle = TextStyle(
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            fontFeatureSettings = "tnum"
        ),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .onFocusChanged { if (it.isFocused) onFocus() }
            .padding(horizontal = 6.dp),
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                }
                innerTextField()
            }
        }
    )
}

@Composable
fun ExercisePickerSheetContent(
    exercises: List<ExerciseEntity>,
    onSelect: (ExerciseEntity) -> Unit,
    title: String = "Add Exercise"
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(exercises, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) exercises else exercises.filter {
            it.name.lowercase().contains(q) || it.muscleGroup.displayName.lowercase().contains(q)
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search name or muscle group...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        LazyColumn(
            modifier = Modifier.height(380.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(
                items = filtered,
                key = { it.id },
                contentType = { "exercise_picker_row" }
            ) { ex ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(ex) },
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                ex.name,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "${ex.muscleGroup.displayName} • ${ex.equipment.displayName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun WorkoutSummaryDialog(
    summary: FinishedWorkoutSummary,
    unit: WeightUnit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        icon = {
            Icon(
                Icons.Rounded.EmojiEvents,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        },
        title = { Text("Workout Complete!") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    summary.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text("Duration: ${WorkoutMath.formatDurationSeconds(summary.durationSeconds)}")
                Text("Total Volume: ${WorkoutMath.formatWeight(summary.totalVolumeKg, unit)}")
                Text("Completed Sets: ${summary.completedSets}")
                if (summary.prCount > 0) {
                    Text(
                        "New Personal Records: ${summary.prCount}",
                        color = MaterialTheme.colorScheme.tertiary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Done") }
        }
    )
}
