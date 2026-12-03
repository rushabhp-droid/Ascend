package com.ascend.workout.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ascend.workout.data.local.entity.ExerciseEntity
import com.ascend.workout.data.local.entity.WorkoutSetEntity
import com.ascend.workout.data.local.entity.WorkoutSetWithExercise
import com.ascend.workout.domain.model.ExerciseTrackingType
import com.ascend.workout.domain.model.SetType
import com.ascend.workout.domain.model.WeightUnit
import com.ascend.workout.domain.overload.OverloadSuggestion
import com.ascend.workout.domain.util.WorkoutMath
import com.ascend.workout.ui.components.AscendCard
import com.ascend.workout.ui.components.PillBadge
import com.ascend.workout.ui.components.TermInfoButton

@Composable
internal fun CollapsedCompletedExerciseCard(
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
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onExpand),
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
internal fun ExerciseLogCard(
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
