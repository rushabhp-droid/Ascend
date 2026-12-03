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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.ascend.workout.data.local.entity.WaterIntakeEntity
import com.ascend.workout.data.preferences.AppSettings
import com.ascend.workout.domain.model.WeightUnit
import com.ascend.workout.domain.util.WaterCalculator
import com.ascend.workout.domain.util.WorkoutMath
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val WATER_INTERVAL_OPTIONS = listOf(60, 90, 120, 180)
private val WORKOUT_DURATION_OPTIONS = listOf(30, 60, 90, 120)

@Composable
fun HydrationTrackerCard(
    todayTotalMl: Int,
    dailyGoalMl: Int,
    unit: WeightUnit,
    reminderEnabled: Boolean,
    nextReminderLabel: String?,
    onQuickAddMl: (Int) -> Unit,
    onOpenCalculator: () -> Unit,
    modifier: Modifier = Modifier
) {
    val safeGoal = dailyGoalMl.coerceAtLeast(1)
    val progress = (todayTotalMl.toFloat() / safeGoal.toFloat()).coerceIn(0f, 1f)
    val pct = ((todayTotalMl * 100f) / safeGoal).roundToInt().coerceAtLeast(0)
    val quickOptions = remember(unit) { WaterCalculator.defaultQuickCupOptionsMl(unit) }

    AscendCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WaterDrop,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Hydration",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            PillBadge(
                text = if (reminderEnabled && nextReminderLabel != null) {
                    "Next $nextReminderLabel"
                } else {
                    "$pct%"
                },
                backgroundColor = if (todayTotalMl >= safeGoal) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                contentColor = if (todayTotalMl >= safeGoal) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }

        Spacer(Modifier.height(6.dp))

        Text(
            text = "${WaterCalculator.formatTotalVolume(todayTotalMl, unit)} / ${WaterCalculator.formatTotalVolume(safeGoal, unit)}",
            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(Modifier.height(8.dp))

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickOptions.forEach { amountMl ->
                OutlinedButton(
                    onClick = { onQuickAddMl(amountMl) },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minWidth = 1.dp, minHeight = 36.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "+${WaterCalculator.formatCupSize(amountMl, unit)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        TextButton(
            onClick = onOpenCalculator,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Calculate,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text("Water Calculator & Reminder Settings")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WaterCalculatorAndReminderSheetContent(
    todayTotalMl: Int,
    todayLogs: List<WaterIntakeEntity>,
    settings: AppSettings,
    currentBodyWeightKg: Double?,
    weeklyFrequency: Int,
    nextReminderLabel: String?,
    onApplyGoalMl: (Int) -> Unit,
    onUpdateReminder: (Boolean, Int, Int, Int) -> Unit,
    onLogWaterMl: (Int) -> Unit,
    onDeleteWaterLog: (Long) -> Unit,
    modifier: Modifier = Modifier,
    initialTab: Int = 0,
    lastDeletedLog: WaterIntakeEntity? = null,
    onDeleteWaterLogWithUndo: ((WaterIntakeEntity) -> Unit)? = null,
    onUndoDeleteWaterLog: () -> Unit = {}
) {
    val context = LocalContext.current
    val unit = settings.weightUnit
    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.US) }
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }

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
    var customAddInput by remember(unit) {
        mutableStateOf(if (unit == WeightUnit.KG) "300" else "12")
    }
    val rangeText = remember(unit) { WaterCalculator.formatAllowedDrinkRange(unit) }
    val validatedDrinkMl = remember(customAddInput, unit) {
        WaterCalculator.parseValidatedDrinkAmountMl(customAddInput, unit)
    }
    val hasInvalidDrinkInput = customAddInput.isNotBlank() && validatedDrinkMl == null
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

    val safeGoal = settings.waterDailyGoalMl.coerceAtLeast(1)
    val progress = (todayTotalMl.toFloat() / safeGoal.toFloat()).coerceIn(0f, 1f)
    val pct = ((todayTotalMl * 100f) / safeGoal).roundToInt().coerceAtLeast(0)
    val quickOptions = remember(unit) { WaterCalculator.defaultQuickCupOptionsMl(unit) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Hydration", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "Today: ${WaterCalculator.formatTotalVolume(todayTotalMl, unit)} / ${WaterCalculator.formatTotalVolume(safeGoal, unit)} ($pct%)",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Icon(
                imageVector = Icons.Rounded.WaterDrop,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
            ) {
                Text("Log & Today")
            }
            SegmentedButton(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
            ) {
                Text("Goal & Reminders")
            }
        }

        if (selectedTab == 0) {
            AscendCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${WaterCalculator.formatTotalVolume(todayTotalMl, unit)} / ${WaterCalculator.formatTotalVolume(safeGoal, unit)}",
                        style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    PillBadge(
                        text = "$pct%",
                        backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainer
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickOptions.forEach { amountMl ->
                        FilledTonalButton(
                            onClick = { onLogWaterMl(amountMl) },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minWidth = 1.dp, minHeight = 40.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "+${WaterCalculator.formatCupSize(amountMl, unit)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                OutlinedTextField(
                    value = customAddInput,
                    onValueChange = { input ->
                        val filtered = input.filter { it.isDigit() || (unit == WeightUnit.LBS && it == '.') }
                        if (filtered.count { it == '.' } <= 1) {
                            customAddInput = filtered
                        }
                    },
                    label = {
                        Text(if (unit == WeightUnit.KG) "Log Water (ml)" else "Log Water (fl oz)")
                    },
                    isError = hasInvalidDrinkInput,
                    supportingText = {
                        Text(
                            if (hasInvalidDrinkInput) {
                                "Enter $rangeText"
                            } else {
                                "Accepted: $rangeText"
                            }
                        )
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (unit == WeightUnit.KG) KeyboardType.Number else KeyboardType.Decimal
                    ),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    enabled = validatedDrinkMl != null,
                    onClick = {
                        validatedDrinkMl?.let(onLogWaterMl)
                    },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Log")
                }
            }

            if (lastDeletedLog != null) {
                Surface(
                    color = MaterialTheme.colorScheme.inverseSurface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Removed ${WaterCalculator.formatCupSize(lastDeletedLog.amountMl, unit)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.inverseOnSurface
                        )
                        TextButton(onClick = onUndoDeleteWaterLog) {
                            Text(
                                "UNDO",
                                color = MaterialTheme.colorScheme.inversePrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            if (todayLogs.isNotEmpty()) {
                Text(
                    "Today's Entries",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    todayLogs.take(8).forEach { entry ->
                        AscendCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${WaterCalculator.formatCupSize(entry.amountMl, unit)} · ${timeFmt.format(Date(entry.recordedAt))}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                IconButton(
                                    onClick = {
                                        if (onDeleteWaterLogWithUndo != null) {
                                            onDeleteWaterLogWithUndo(entry)
                                        } else {
                                            onDeleteWaterLog(entry.id)
                                        }
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete water entry",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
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

        Spacer(Modifier.height(16.dp))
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
