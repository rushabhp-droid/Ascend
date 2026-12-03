package com.ascend.workout.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.ascend.workout.data.preferences.AppSettings
import com.ascend.workout.domain.model.WeightUnit
import com.ascend.workout.domain.util.WaterCalculator
import com.ascend.workout.domain.util.WorkoutMath
import java.util.Locale
import kotlin.math.roundToInt

private val WATER_INTERVAL_OPTIONS = listOf(60, 90, 120, 180)
private val WORKOUT_DURATION_OPTIONS = listOf(30, 60, 90, 120)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HydrationGoalRemindersTab(
    settings: AppSettings,
    currentBodyWeightKg: Double?,
    weeklyFrequency: Int,
    nextReminderLabel: String?,
    onApplyGoalMl: (Int) -> Unit,
    onUpdateReminder: (Boolean, Int, Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val unit = settings.weightUnit

    var weightInput by remember(currentBodyWeightKg, unit) {
        mutableStateOf(
            currentBodyWeightKg?.let { WorkoutMath.formatWeightNumber(it, unit) } ?: ""
        )
    }
    var isTrainingDay by remember { mutableStateOf(true) }
    var workoutMinutes by remember { mutableIntStateOf(60) }
    var warmClimate by remember { mutableStateOf(false) }

    val parsedWeightKg = remember(weightInput, unit, currentBodyWeightKg) {
        val raw = weightInput.toDoubleOrNull()
        if (raw != null && raw > 0.0) WorkoutMath.toCanonicalKg(raw, unit) else currentBodyWeightKg
    }

    val calculatedMl = remember(parsedWeightKg, isTrainingDay, workoutMinutes, weeklyFrequency, warmClimate) {
        WaterCalculator.calculateDailyGoalMl(
            weightKg = parsedWeightKg,
            workoutMinutes = workoutMinutes,
            workoutDaysPerWeek = weeklyFrequency,
            isTrainingDay = isTrainingDay,
            warmClimate = warmClimate
        )
    }

    var customGoalInput by remember(settings.waterDailyGoalMl, unit) {
        mutableStateOf(
            when (unit) {
                WeightUnit.KG -> settings.waterDailyGoalMl.toString()
                WeightUnit.LBS -> WaterCalculator.mlToFluidOz(settings.waterDailyGoalMl).roundToInt().toString()
            }
        )
    }
    var notifFeedback by remember { mutableStateOf<String?>(null) }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            notifFeedback = null
            onUpdateReminder(
                true,
                settings.waterReminderIntervalMinutes,
                settings.waterReminderStartHour,
                settings.waterReminderEndHour
            )
        } else {
            notifFeedback = "Allow notifications in system settings to receive hydration alerts."
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        OutlinedTextField(
            value = weightInput,
            onValueChange = { input ->
                weightInput = input.filter { it.isDigit() || it == '.' }
            },
            label = { Text("Bodyweight (${unit.label})") },
            placeholder = { Text(if (unit == WeightUnit.KG) "75" else "165") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Training Day Adjustment", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Adds workout sweat replacement",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = isTrainingDay,
                onCheckedChange = { isTrainingDay = it }
            )
        }

        if (isTrainingDay) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Session Duration",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    WORKOUT_DURATION_OPTIONS.forEach { mins ->
                        FilterChip(
                            selected = workoutMinutes == mins,
                            onClick = { workoutMinutes = mins },
                            label = { Text("${mins}m") }
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Warm Climate / Heavy Sweat", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Adds +${WaterCalculator.formatCupSize(400, unit)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = warmClimate,
                onCheckedChange = { warmClimate = it }
            )
        }

        AscendCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        "Recommended Daily Goal",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = WaterCalculator.formatTotalVolume(calculatedMl, unit),
                        style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Button(
                    onClick = { onApplyGoalMl(calculatedMl) },
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text("Apply Goal")
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = customGoalInput,
                onValueChange = { customGoalInput = it.filter(Char::isDigit) },
                label = {
                    Text(if (unit == WeightUnit.KG) "Custom Goal (ml)" else "Custom Goal (fl oz)")
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            FilledTonalButton(
                onClick = {
                    val value = customGoalInput.toDoubleOrNull() ?: return@FilledTonalButton
                    val ml = if (unit == WeightUnit.KG) value.roundToInt() else WaterCalculator.fluidOzToMl(value)
                    onApplyGoalMl(ml)
                }
            ) {
                Text("Set")
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text("Hydration Reminders", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    text = if (settings.waterReminderEnabled && nextReminderLabel != null) {
                        "Every ${settings.waterReminderIntervalMinutes}m · Next at $nextReminderLabel"
                    } else {
                        "Notify periodically during active hours"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = settings.waterReminderEnabled,
                onCheckedChange = { enable ->
                    if (!enable) {
                        notifFeedback = null
                        onUpdateReminder(
                            false,
                            settings.waterReminderIntervalMinutes,
                            settings.waterReminderStartHour,
                            settings.waterReminderEndHour
                        )
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        notifFeedback = null
                        onUpdateReminder(
                            true,
                            settings.waterReminderIntervalMinutes,
                            settings.waterReminderStartHour,
                            settings.waterReminderEndHour
                        )
                    }
                }
            )
        }

        notifFeedback?.let { msg ->
            Text(
                text = msg,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Reminder Interval",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                WATER_INTERVAL_OPTIONS.forEach { mins ->
                    val label = if (mins % 60 == 0) "${mins / 60}h" else "${mins}m"
                    FilterChip(
                        selected = settings.waterReminderIntervalMinutes == mins,
                        onClick = {
                            onUpdateReminder(
                                settings.waterReminderEnabled,
                                mins,
                                settings.waterReminderStartHour,
                                settings.waterReminderEndHour
                            )
                        },
                        label = { Text(label) }
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HourStepper(
                label = "Start Hour",
                hour = settings.waterReminderStartHour,
                onDecrement = {
                    val nextStart = (settings.waterReminderStartHour - 1).coerceAtLeast(0)
                    onUpdateReminder(
                        settings.waterReminderEnabled,
                        settings.waterReminderIntervalMinutes,
                        nextStart,
                        settings.waterReminderEndHour.coerceAtLeast(nextStart + 1)
                    )
                },
                onIncrement = {
                    val nextStart = (settings.waterReminderStartHour + 1)
                        .coerceAtMost(settings.waterReminderEndHour - 1)
                    onUpdateReminder(
                        settings.waterReminderEnabled,
                        settings.waterReminderIntervalMinutes,
                        nextStart,
                        settings.waterReminderEndHour
                    )
                },
                modifier = Modifier.weight(1f)
            )
            HourStepper(
                label = "End Hour",
                hour = settings.waterReminderEndHour,
                onDecrement = {
                    val nextEnd = (settings.waterReminderEndHour - 1)
                        .coerceAtLeast(settings.waterReminderStartHour + 1)
                    onUpdateReminder(
                        settings.waterReminderEnabled,
                        settings.waterReminderIntervalMinutes,
                        settings.waterReminderStartHour,
                        nextEnd
                    )
                },
                onIncrement = {
                    val nextEnd = (settings.waterReminderEndHour + 1).coerceAtMost(23)
                    onUpdateReminder(
                        settings.waterReminderEnabled,
                        settings.waterReminderIntervalMinutes,
                        settings.waterReminderStartHour,
                        nextEnd
                    )
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun HourStepper(
    label: String,
    hour: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hourText = String.format(Locale.US, "%02d:00", hour.coerceIn(0, 23))
    AscendCard(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onDecrement,
                modifier = Modifier.defaultMinSize(minWidth = 34.dp, minHeight = 32.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
            ) { Text("-") }
            Text(
                text = hourText,
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold
            )
            OutlinedButton(
                onClick = onIncrement,
                modifier = Modifier.defaultMinSize(minWidth = 34.dp, minHeight = 32.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
            ) { Text("+") }
        }
    }
}
