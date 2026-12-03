package com.ascend.workout.ui.components

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ascend.workout.data.local.entity.WaterIntakeEntity
import com.ascend.workout.data.preferences.AppSettings
import com.ascend.workout.domain.model.WeightUnit
import com.ascend.workout.domain.util.WaterCalculator
import kotlin.math.roundToInt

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
    val unit = settings.weightUnit
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }

    val safeGoal = settings.waterDailyGoalMl.coerceAtLeast(1)
    val pct = ((todayTotalMl * 100f) / safeGoal).roundToInt().coerceAtLeast(0)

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
            HydrationLogTab(
                todayTotalMl = todayTotalMl,
                todayLogs = todayLogs,
                dailyGoalMl = settings.waterDailyGoalMl,
                unit = unit,
                onLogWaterMl = onLogWaterMl,
                onDeleteWaterLog = onDeleteWaterLog,
                lastDeletedLog = lastDeletedLog,
                onDeleteWaterLogWithUndo = onDeleteWaterLogWithUndo,
                onUndoDeleteWaterLog = onUndoDeleteWaterLog
            )
        } else {
            HydrationGoalRemindersTab(
                settings = settings,
                currentBodyWeightKg = currentBodyWeightKg,
                weeklyFrequency = weeklyFrequency,
                nextReminderLabel = nextReminderLabel,
                onApplyGoalMl = onApplyGoalMl,
                onUpdateReminder = onUpdateReminder
            )
        }

        Spacer(Modifier.height(16.dp))
    }
}
