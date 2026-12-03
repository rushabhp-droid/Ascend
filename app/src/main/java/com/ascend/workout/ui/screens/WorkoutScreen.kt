package com.ascend.workout.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ascend.workout.data.local.entity.ExerciseEntity
import com.ascend.workout.data.local.entity.WorkoutSessionWithSets
import com.ascend.workout.domain.model.WeightUnit
import com.ascend.workout.domain.util.WarmupSetPlan
import com.ascend.workout.domain.util.WorkoutMath
import com.ascend.workout.ui.components.IntervalTimerSheetContent
import com.ascend.workout.ui.components.PlateAndWarmupSheetContent
import com.ascend.workout.ui.share.rememberWorkoutSharePalette
import com.ascend.workout.ui.share.renderAndShareWorkoutCard
import com.ascend.workout.ui.viewmodel.FinishedWorkoutSummary
import com.ascend.workout.ui.viewmodel.WorkoutViewModel
import kotlinx.coroutines.launch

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

    var showExercisePicker by remember { mutableStateOf(false) }
    var swapTarget by remember { mutableStateOf<Pair<Long, Int>?>(null) }
    var editingCueExercise by remember { mutableStateOf<ExerciseEntity?>(null) }
    var showFinishDialog by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var finishNotes by remember { mutableStateOf("") }
    var plateCalculatorLaunch by remember { mutableStateOf<PlateCalculatorLaunch?>(null) }
    var showIntervalTimerSheet by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sharePalette = rememberWorkoutSharePalette()
    var isSharingPicture by remember { mutableStateOf(false) }
    var shareError by remember { mutableStateOf<String?>(null) }

    val shareSessionPicture: (WorkoutSessionWithSets) -> Unit = { sessionWithSets ->
        if (!isSharingPicture) {
            isSharingPicture = true
            scope.launch {
                try {
                    renderAndShareWorkoutCard(
                        context = context,
                        sessionWithSets = sessionWithSets,
                        unit = settings.weightUnit,
                        palette = sharePalette
                    ).onFailure { error ->
                        shareError = error.localizedMessage?.takeIf { it.isNotBlank() }
                            ?: "Unable to generate workout summary picture."
                    }
                } finally {
                    isSharingPicture = false
                }
            }
        }
    }

    lastSummary?.let { summary ->
        WorkoutSummaryDialog(
            summary = summary,
            unit = settings.weightUnit,
            isSharing = isSharingPicture,
            onSharePicture = summary.sessionWithSets?.let { sessionWithSets ->
                { shareSessionPicture(sessionWithSets) }
            },
            onDismiss = viewModel::dismissSummary
        )
    }

    shareError?.let { errorMessage ->
        AlertDialog(
            onDismissRequest = { shareError = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Share Failed") },
            text = { Text(errorMessage) },
            confirmButton = {
                TextButton(onClick = { shareError = null }) { Text("OK") }
            }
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
        val canSyncRoutineChanges by viewModel.canSyncRoutineChanges.collectAsStateWithLifecycle()
        var syncRoutineChanges by remember(canSyncRoutineChanges) { mutableStateOf(canSyncRoutineChanges) }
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
        val todayCompletedSession by viewModel.todayCompletedSession.collectAsStateWithLifecycle()
        IdleWorkoutDashboard(
            routines = routines,
            readiness = readiness,
            mesocycle = mesocycle,
            telemetry = telemetry,
            todayCompletedSession = todayCompletedSession,
            onShareTodayWorkout = shareSessionPicture,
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
private fun WorkoutSummaryDialog(
    summary: FinishedWorkoutSummary,
    unit: WeightUnit,
    isSharing: Boolean = false,
    onSharePicture: (() -> Unit)? = null,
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
        dismissButton = onSharePicture?.let { shareAction ->
            {
                FilledTonalButton(
                    onClick = shareAction,
                    enabled = !isSharing
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Share Picture")
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Done") }
        }
    )
}
