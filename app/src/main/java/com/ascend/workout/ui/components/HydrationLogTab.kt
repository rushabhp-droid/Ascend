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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ascend.workout.data.local.entity.WaterIntakeEntity
import com.ascend.workout.domain.model.WeightUnit
import com.ascend.workout.domain.util.WaterCalculator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun HydrationLogTab(
    todayTotalMl: Int,
    todayLogs: List<WaterIntakeEntity>,
    dailyGoalMl: Int,
    unit: WeightUnit,
    onLogWaterMl: (Int) -> Unit,
    onDeleteWaterLog: (Long) -> Unit,
    modifier: Modifier = Modifier,
    lastDeletedLog: WaterIntakeEntity? = null,
    onDeleteWaterLogWithUndo: ((WaterIntakeEntity) -> Unit)? = null,
    onUndoDeleteWaterLog: () -> Unit = {}
) {
    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.US) }
    var customAddInput by remember(unit) {
        mutableStateOf(if (unit == WeightUnit.KG) "300" else "12")
    }
    val rangeText = remember(unit) { WaterCalculator.formatAllowedDrinkRange(unit) }
    val validatedDrinkMl = remember(customAddInput, unit) {
        WaterCalculator.parseValidatedDrinkAmountMl(customAddInput, unit)
    }
    val hasInvalidDrinkInput = customAddInput.isNotBlank() && validatedDrinkMl == null

    val safeGoal = dailyGoalMl.coerceAtLeast(1)
    val progress = (todayTotalMl.toFloat() / safeGoal.toFloat()).coerceIn(0f, 1f)
    val pct = ((todayTotalMl * 100f) / safeGoal).roundToInt().coerceAtLeast(0)
    val quickOptions = remember(unit) { WaterCalculator.defaultQuickCupOptionsMl(unit) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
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
    }
}
