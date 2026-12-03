package com.ascend.workout.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ascend.workout.domain.model.TimerMode
import com.ascend.workout.domain.model.WeightUnit
import com.ascend.workout.domain.util.PlateCalculator
import com.ascend.workout.domain.util.PlateLoadBreakdown
import com.ascend.workout.domain.util.WarmupGenerator
import com.ascend.workout.domain.util.WarmupSetPlan
import com.ascend.workout.domain.util.WorkoutMath

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlateAndWarmupSheetContent(
    exerciseName: String?,
    initialWeightKg: Double,
    unit: WeightUnit,
    canInsertWarmups: Boolean,
    onApplyWarmups: (List<WarmupSetPlan>) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val initialDisplay = remember(initialWeightKg, unit) {
        val w = if (initialWeightKg > 0.0) {
            WorkoutMath.toDisplayWeight(initialWeightKg, unit)
        } else {
            if (unit == WeightUnit.KG) 60.0 else 135.0
        }
        PlateLoadBreakdown.formatPlateValue(
            PlateCalculator.calculate(w, unit).achievableWeight
        )
    }
    var targetWeightText by remember(initialWeightKg, unit) { mutableStateOf(initialDisplay) }
    var barWeight by remember(unit) { mutableDoubleStateOf(PlateCalculator.defaultBarWeight(unit)) }

    val targetDisplay = targetWeightText.toDoubleOrNull() ?: 0.0
    val breakdown = remember(targetDisplay, barWeight, unit) {
        PlateCalculator.calculate(targetDisplay, unit, barWeight)
    }
    val warmupPlans = remember(targetDisplay, barWeight, unit) {
        WarmupGenerator.generate(
            workingWeightKg = WorkoutMath.toCanonicalKg(targetDisplay, unit),
            unit = unit,
            barWeightDisplay = barWeight
        )
    }

    val scroll = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(scroll)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (!exerciseName.isNullOrBlank()) "$exerciseName Tools" else "Plate & Warm-up Tools",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                label = { Text("Plate Calculator") }
            )
            FilterChip(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                label = { Text("Warm-up Generator") }
            )
        }

        val step = if (unit == WeightUnit.KG) 2.5 else 5.0
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = {
                    val next = (targetDisplay - step).coerceAtLeast(barWeight)
                    targetWeightText = PlateLoadBreakdown.formatPlateValue(next)
                }
            ) {
                Text("-${PlateLoadBreakdown.formatPlateValue(step)}")
            }
            OutlinedTextField(
                value = targetWeightText,
                onValueChange = { targetWeightText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                label = {
                    Text(
                        if (selectedTab == 0) "Total Bar Weight (${unit.label})" else "Working Weight (${unit.label})"
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = {
                    val next = (targetDisplay + step).coerceAtLeast(barWeight)
                    targetWeightText = PlateLoadBreakdown.formatPlateValue(next)
                }
            ) {
                Text("+${PlateLoadBreakdown.formatPlateValue(step)}")
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Bar:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            PlateCalculator.barPresets(unit).forEach { preset ->
                FilterChip(
                    selected = kotlin.math.abs(barWeight - preset) < 0.01,
                    onClick = { barWeight = preset },
                    label = { Text("${PlateLoadBreakdown.formatPlateValue(preset)} ${unit.label}") }
                )
            }
        }

        if (selectedTab == 0) {
            AscendCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Text(
                    text = breakdown.summaryPerSide(),
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Loaded Total: ${PlateLoadBreakdown.formatPlateValue(breakdown.achievableWeight)} ${unit.label}" +
                        if (!breakdown.isExact) " (nearest loadable weight)" else "",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (breakdown.platesPerSide.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "One Side Stack (inside -> collar)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        breakdown.platesPerSide.forEach { pc ->
                            repeat(pc.count) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                        .padding(horizontal = 10.dp, vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = PlateLoadBreakdown.formatPlateValue(pc.weight),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (warmupPlans.isEmpty()) {
                Text(
                    "Enter a working weight above zero to generate warm-up sets.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                AscendCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Text(
                        "Progressive Warm-up Ramp",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(8.dp))
                    warmupPlans.forEachIndexed { idx, plan ->
                        if (idx > 0) {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 6.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "W${idx + 1} · ${plan.label}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${plan.percentOfWorking}% of working weight",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${WorkoutMath.formatWeight(plan.weightKg, unit)} × ${plan.reps}",
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (canInsertWarmups) {
                    Button(
                        onClick = { onApplyWarmups(warmupPlans) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Add ${warmupPlans.size} Warm-up Sets to Exercise")
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun IntervalTimerSheetContent(
    onStartInterval: (mode: TimerMode, workSec: Int, restSec: Int, rounds: Int, label: String) -> Unit
) {
    var mode by remember { mutableStateOf(TimerMode.EMOM) }
    var workSeconds by remember { mutableIntStateOf(60) }
    var restSeconds by remember { mutableIntStateOf(20) }
    var totalRounds by remember { mutableIntStateOf(10) }
    var customLabel by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                "EMOM & Circuit Interval Timer",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            TermInfoButton(
                term = "EMOM & Circuit",
                explanation = "EMOM (Every Minute on the Minute) starts each new round at the start of the interval with no separate rest phase. Circuit alternates timed work intervals with rest periods across rounds."
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = mode == TimerMode.EMOM,
                onClick = {
                    mode = TimerMode.EMOM
                    workSeconds = 60
                    restSeconds = 0
                },
                label = { Text("EMOM") }
            )
            FilterChip(
                selected = mode == TimerMode.CIRCUIT,
                onClick = {
                    mode = TimerMode.CIRCUIT
                    if (workSeconds == 60) workSeconds = 40
                    if (restSeconds == 0) restSeconds = 20
                },
                label = { Text("Circuit / HIIT") }
            )
        }

        OutlinedTextField(
            value = customLabel,
            onValueChange = { customLabel = it },
            label = { Text("Label (optional, e.g. Kettlebell EMOM)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                if (mode == TimerMode.EMOM) "Interval Length" else "Work Interval",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val options = if (mode == TimerMode.EMOM) listOf(45, 60, 90, 120) else listOf(20, 30, 40, 45)
                options.forEach { sec ->
                    FilterChip(
                        selected = workSeconds == sec,
                        onClick = { workSeconds = sec },
                        label = { Text("${sec}s") }
                    )
                }
            }
        }

        if (mode == TimerMode.CIRCUIT) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Rest Interval",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 20, 30, 45).forEach { sec ->
                        FilterChip(
                            selected = restSeconds == sec,
                            onClick = { restSeconds = sec },
                            label = { Text("${sec}s") }
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Rounds",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 8, 10, 12, 15).forEach { r ->
                    FilterChip(
                        selected = totalRounds == r,
                        onClick = { totalRounds = r },
                        label = { Text("${r}x") }
                    )
                }
            }
        }

        val totalSec = totalRounds * (workSeconds + if (mode == TimerMode.EMOM) 0 else restSeconds)
        Text(
            text = "Total session length: ${WorkoutMath.formatDurationSeconds(totalSec.toLong())}",
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.primary
        )

        Button(
            onClick = {
                val title = customLabel.trim().ifBlank {
                    if (mode == TimerMode.EMOM) "EMOM · ${totalRounds} min" else "Circuit · ${totalRounds} rounds"
                }
                onStartInterval(mode, workSeconds, restSeconds, totalRounds, title)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Start ${mode.displayName} Timer")
        }

        Spacer(Modifier.height(16.dp))
    }
}
