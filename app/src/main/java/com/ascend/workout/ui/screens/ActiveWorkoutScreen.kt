package com.ascend.workout.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AvTimer
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.ascend.workout.data.local.entity.ExerciseEntity
import com.ascend.workout.data.local.entity.WorkoutSetEntity
import com.ascend.workout.domain.model.ExerciseTrackingType
import com.ascend.workout.domain.model.SetType
import com.ascend.workout.domain.model.WeightUnit
import com.ascend.workout.domain.overload.OverloadSuggestion
import com.ascend.workout.domain.util.WorkoutMath
import com.ascend.workout.timer.RestTimerState
import com.ascend.workout.ui.components.AscendCard
import com.ascend.workout.ui.viewmodel.ActiveWorkoutUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val RECOVERY_TIME_FORMATTER = DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.US)

@Composable
internal fun ActiveWorkoutView(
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
                        Instant.ofEpochMilli(workoutUi.session.startedAt)
                            .atZone(ZoneId.systemDefault())
                            .format(RECOVERY_TIME_FORMATTER)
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
                    val cardFocusedSetId = focusedSetId?.takeIf { id -> group.sets.any { it.set.id == id } }
                    ExerciseLogCard(
                        exercise = group.exercise,
                        sets = group.sets,
                        previousSets = previousHints[group.exercise.id].orEmpty(),
                        overloadSuggestion = overloadSuggestions[group.exercise.id],
                        supersetGroup = group.sets.firstOrNull()?.set?.supersetGroup,
                        canMoveUp = groupIndex > 0,
                        canMoveDown = groupIndex in 0 until grouped.lastIndex,
                        canCollapse = allDone,
                        focusedSetId = cardFocusedSetId,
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
