package com.ascend.workout.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ascend.workout.data.local.entity.WorkoutSetEntity
import com.ascend.workout.domain.model.ExerciseTrackingType
import com.ascend.workout.domain.model.SetType
import com.ascend.workout.domain.model.WeightUnit
import com.ascend.workout.domain.util.WorkoutMath

@Composable
internal fun SetRowItem(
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
