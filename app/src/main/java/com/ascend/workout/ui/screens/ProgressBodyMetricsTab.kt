package com.ascend.workout.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ascend.workout.data.local.entity.BodyMetricEntity
import com.ascend.workout.domain.model.WeightUnit
import com.ascend.workout.domain.util.WorkoutMath
import com.ascend.workout.ui.components.AscendCard
import com.ascend.workout.ui.components.ChartPoint
import com.ascend.workout.ui.components.HydrationTrackerCard
import com.ascend.workout.ui.components.PillBadge
import com.ascend.workout.ui.components.TermInfoButton
import com.ascend.workout.ui.components.TrendLineChart
import com.ascend.workout.ui.viewmodel.BodyStatsSummaryUi
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun BodyMetricsTab(
    bodyStats: BodyStatsSummaryUi,
    metrics: List<BodyMetricEntity>,
    unit: WeightUnit,
    todayWaterTotalMl: Int,
    dailyWaterGoalMl: Int,
    waterReminderEnabled: Boolean,
    nextWaterReminderLabel: String?,
    onQuickLogWater: (Int) -> Unit,
    onOpenWaterCalculator: () -> Unit,
    onOpenLogDialog: () -> Unit,
    onEditPhysiqueProfile: () -> Unit,
    onDeleteMetric: (Long) -> Unit
) {
    val shortFmt = remember { SimpleDateFormat("MM/dd", Locale.US) }
    val fullFmt = remember { SimpleDateFormat("MMM d, yyyy", Locale.US) }

    val weightPoints = remember(metrics, unit) {
        metrics
            .filter { it.weightKg != null }
            .sortedBy { it.recordedAt }
            .takeLast(16)
            .map {
                ChartPoint(
                    label = shortFmt.format(Date(it.recordedAt)),
                    value = WorkoutMath.toDisplayWeight(it.weightKg!!, unit)
                )
            }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "body_stats", contentType = "body_stats") {
            BodyStatsSummaryCard(
                stats = bodyStats,
                unit = unit,
                onEditProfile = onEditPhysiqueProfile
            )
        }

        item(key = "hydration_card", contentType = "hydration_card") {
            HydrationTrackerCard(
                todayTotalMl = todayWaterTotalMl,
                dailyGoalMl = dailyWaterGoalMl,
                unit = unit,
                reminderEnabled = waterReminderEnabled,
                nextReminderLabel = nextWaterReminderLabel,
                onQuickAddMl = onQuickLogWater,
                onOpenCalculator = onOpenWaterCalculator
            )
        }

        item(key = "log_measurements", contentType = "log_measurements") {
            Button(
                onClick = onOpenLogDialog,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Log Bodyweight & Measurements")
            }
        }

        item(key = "weight_trend", contentType = "weight_trend") {
            AscendCard {
                Text("Bodyweight Trend (${unit.label})", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                TrendLineChart(
                    points = weightPoints,
                    lineColor = MaterialTheme.colorScheme.primary,
                    unitSuffix = " ${unit.label}"
                )
            }
        }

        if (metrics.isEmpty()) {
            item(key = "empty_metrics", contentType = "empty_metrics") {
                AscendCard {
                    Text(
                        "No body measurements logged yet.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(
                items = metrics,
                key = { it.id },
                contentType = { "body_metric" }
            ) { m ->
                AscendCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = fullFmt.format(Date(m.recordedAt)),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            val parts = buildList {
                                m.weightKg?.let { add("Weight: ${WorkoutMath.formatWeight(it, unit)}") }
                                m.bodyFatPercent?.let { add("BF: ${"%.1f".format(it)}%") }
                                m.waistCm?.let { add("Waist: ${WorkoutMath.formatLength(it, unit)}") }
                                m.chestCm?.let { add("Chest: ${WorkoutMath.formatLength(it, unit)}") }
                                m.armCm?.let { add("Arm: ${WorkoutMath.formatLength(it, unit)}") }
                                m.thighCm?.let { add("Thigh: ${WorkoutMath.formatLength(it, unit)}") }
                            }
                            Text(
                                text = parts.joinToString(" • ").ifBlank { "Entry" },
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium
                            )
                            if (m.notes.isNotBlank()) {
                                Text(
                                    m.notes,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                        IconButton(onClick = { onDeleteMetric(m.id) }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BodyStatsSummaryCard(
    stats: BodyStatsSummaryUi,
    unit: WeightUnit,
    onEditProfile: () -> Unit
) {
    AscendCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Physique Summary",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            TextButton(onClick = onEditProfile) {
                Text(if (stats.currentWeightKg == null && stats.heightCm == null) "Set Up" else "Edit Profile")
            }
        }

        if (stats.currentWeightKg == null && stats.heightCm == null) {
            Text(
                text = "Add your weight, height, and age in Physique Profile to track weight delta, BMI, and estimated BMR.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@AscendCard
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Starting Weight",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stats.startingWeightKg?.let { WorkoutMath.formatWeight(it, unit) } ?: "—",
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Current Weight",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stats.currentWeightKg?.let { WorkoutMath.formatWeight(it, unit) } ?: "—",
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    stats.weightDeltaKg?.let { deltaKg ->
                        val sign = if (deltaKg >= 0) "+" else ""
                        PillBadge(
                            text = "$sign${WorkoutMath.formatWeight(deltaKg, unit)}",
                            backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        "BMI",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TermInfoButton(
                        term = "BMI & Est. BMR",
                        explanation = "BMI (Body Mass Index) estimates weight relative to height. Est. BMR (Basal Metabolic Rate) uses the Mifflin-St Jeor equation to estimate calories burned at complete rest each day."
                    )
                }
                Text(
                    text = stats.bmi?.let {
                        "${"%.1f".format(it)} (${stats.bmiCategory ?: ""})"
                    } ?: "—",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Medium
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Est. BMR",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stats.estimatedBmrKcal?.let { "$it kcal/day" } ?: "—",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
internal fun LogBodyMetricDialog(
    unit: WeightUnit,
    onDismiss: () -> Unit,
    onSave: (Double?, Float?, Double?, Double?, Double?, Double?, String) -> Unit
) {
    var weight by remember { mutableStateOf("") }
    var bodyFat by remember { mutableStateOf("") }
    var waist by remember { mutableStateOf("") }
    var chest by remember { mutableStateOf("") }
    var arm by remember { mutableStateOf("") }
    var thigh by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text("Log Body Metrics") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = weight,
                        onValueChange = { weight = it },
                        label = { Text("Weight (${unit.label})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = bodyFat,
                        onValueChange = { bodyFat = it },
                        label = { Text("Body Fat %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = waist,
                        onValueChange = { waist = it },
                        label = { Text("Waist (${unit.lengthLabel})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = chest,
                        onValueChange = { chest = it },
                        label = { Text("Chest (${unit.lengthLabel})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = arm,
                        onValueChange = { arm = it },
                        label = { Text("Arm (${unit.lengthLabel})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = thigh,
                        onValueChange = { thigh = it },
                        label = { Text("Thigh (${unit.lengthLabel})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        weight.toDoubleOrNull(),
                        bodyFat.toFloatOrNull(),
                        waist.toDoubleOrNull(),
                        chest.toDoubleOrNull(),
                        arm.toDoubleOrNull(),
                        thigh.toDoubleOrNull(),
                        notes
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
