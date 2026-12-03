package com.ascend.workout.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.unit.dp
import com.ascend.workout.R
import com.ascend.workout.domain.analytics.ConsistencySummary
import com.ascend.workout.domain.analytics.HeatmapDay
import com.ascend.workout.domain.analytics.MesocycleStatus
import com.ascend.workout.domain.analytics.MuscleRecoveryStatus
import com.ascend.workout.domain.analytics.RecoveryLevel
import com.ascend.workout.domain.model.WeightUnit
import com.ascend.workout.domain.util.WorkoutMath
import com.ascend.workout.ui.components.AscendCard
import com.ascend.workout.ui.components.PillBadge
import com.ascend.workout.ui.components.StatTile
import com.ascend.workout.ui.components.TermInfoButton
import com.ascend.workout.ui.components.TrendLineChart
import com.ascend.workout.ui.viewmodel.ProgressOverviewUi
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun AnalyticsTab(
    overview: ProgressOverviewUi,
    unit: WeightUnit,
    onToggleDeload: (Boolean) -> Unit,
    onResetMesocycle: () -> Unit
) {
    val activeRecovery = remember(overview.muscleReadiness) {
        overview.muscleReadiness.filter { it.hoursSinceLastTrained != null }.sortedBy { it.readinessPercent }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "workout_totals", contentType = "workout_totals") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(
                    label = "Workouts",
                    value = overview.totalWorkouts.toString(),
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = "Total PRs",
                    value = overview.totalPrs.toString(),
                    accentColor = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (overview.totalPrs > 0) {
            item(key = "pr_breakdown", contentType = "pr_breakdown") {
                AscendCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text("PR Breakdown", style = MaterialTheme.typography.titleMedium)
                        TermInfoButton(
                            term = "PR Types (1RM, Rep, Volume)",
                            explanation = "1RM/Peak marks your highest estimated one-rep max (or best hold/distance). Rep PR marks your highest reps at a weight; Vol PR marks highest single-set tonnage."
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PillBadge(
                            text = "${overview.oneRmPrs} 1RM/Peak",
                            backgroundColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        PillBadge(
                            text = "${overview.repPrs} Rep PR",
                            backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        PillBadge(
                            text = "${overview.volumePrs} Vol PR",
                            backgroundColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }

        item(key = "lifetime_volume", contentType = "lifetime_volume") {
            StatTile(
                label = "Lifetime Working Volume",
                value = WorkoutMath.formatWeight(overview.totalVolumeKg, unit),
                accentColor = MaterialTheme.colorScheme.secondary
            )
        }

        item(key = "consistency", contentType = "consistency") {
            ConsistencyHeatmapCard(
                consistency = overview.consistency,
                unit = unit
            )
        }

        if (activeRecovery.isNotEmpty()) {
            item(key = "readiness", contentType = "readiness") {
                MuscleReadinessCard(statuses = activeRecovery)
            }
        }

        item(key = "mesocycle", contentType = "mesocycle") {
            MesocycleStatusCard(
                status = overview.mesocycleStatus,
                onToggleDeload = onToggleDeload,
                onResetBlock = onResetMesocycle
            )
        }

        item(key = "weekly_volume", contentType = "weekly_volume") {
            AscendCard {
                Text("Weekly Volume (${unit.label})", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                TrendLineChart(
                    points = overview.weeklyVolumePoints,
                    lineColor = MaterialTheme.colorScheme.primary,
                    unitSuffix = " ${unit.label}"
                )
            }
        }

        if (overview.weeklyHardSetsByMuscle.isNotEmpty()) {
            item(key = "hard_sets", contentType = "hard_sets") {
                val maxSets = remember(overview.weeklyHardSetsByMuscle) {
                    (overview.weeklyHardSetsByMuscle.maxOfOrNull { it.setCount } ?: 1).coerceAtLeast(1)
                }
                AscendCard {
                    Text(
                        "Weekly Hard Sets (Last 7 Days)",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(8.dp))
                    overview.weeklyHardSetsByMuscle.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.muscleGroup.displayName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.width(100.dp)
                            )
                            LinearProgressIndicator(
                                progress = { item.setCount.toFloat() / maxSets.toFloat() },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(8.dp),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                            Text(
                                text = pluralStringResource(R.plurals.set_count, item.setCount, item.setCount),
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsistencyHeatmapCard(
    consistency: ConsistencySummary,
    unit: WeightUnit
) {
    val weekProgress = (consistency.workoutsThisWeek.toFloat() / consistency.weeklyGoal.toFloat())
        .coerceIn(0f, 1f)
    val monthFmt = remember { DateTimeFormatter.ofPattern("MMM", Locale.US) }
    val dayFmt = remember { DateTimeFormatter.ofPattern("MMM d", Locale.US) }
    val monthLabels = remember(consistency.heatmapWeeks) {
        val weeks = consistency.heatmapWeeks
        if (weeks.isEmpty()) {
            emptyList()
        } else {
            val indices = listOf(0, weeks.size / 2, weeks.lastIndex).distinct()
            indices.mapNotNull { idx -> weeks.getOrNull(idx)?.firstOrNull()?.date?.format(monthFmt) }
        }
    }
    var inspectedDay by remember(consistency.heatmapWeeks) { mutableStateOf<HeatmapDay?>(null) }

    AscendCard {
        val surfaceHighColor = MaterialTheme.colorScheme.surfaceContainerHigh
        val primaryColor = MaterialTheme.colorScheme.primary
        val level2Color = primaryColor.copy(alpha = 0.65f)
        val level1Color = primaryColor.copy(alpha = 0.35f)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Consistency & Streak", style = MaterialTheme.typography.titleMedium)
            PillBadge(
                text = "${consistency.weeklyStreakCount}w streak",
                backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "This week: ${consistency.workoutsThisWeek} / ${consistency.weeklyGoal} workouts",
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${consistency.activeDaysLast84} active days (12 wk)",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { weekProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
        if (monthLabels.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 22.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                monthLabels.forEach { month ->
                    Text(
                        text = month,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(end = 4.dp)
            ) {
                listOf("M", "", "W", "", "F", "", "S").forEach { lbl ->
                    Box(
                        modifier = Modifier.size(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = lbl,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            val weeks = consistency.heatmapWeeks
            Spacer(
                modifier = Modifier
                    .weight(1f)
                    .height(122.dp)
                    .pointerInput(weeks) {
                        detectTapGestures { offset ->
                            if (weeks.isEmpty() || size.width <= 0 || size.height <= 0) return@detectTapGestures
                            val weekIdx = ((offset.x / size.width.toFloat()) * weeks.size)
                                .toInt()
                                .coerceIn(0, weeks.lastIndex)
                            val dayIdx = ((offset.y / size.height.toFloat()) * 7)
                                .toInt()
                                .coerceIn(0, 6)
                            inspectedDay = weeks[weekIdx].getOrNull(dayIdx)
                        }
                    }
                    .drawWithCache {
                        val cellPx = 14.dp.toPx()
                        val gapPx = 4.dp.toPx()
                        val corner = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        val cellSize = Size(cellPx, cellPx)
                        val topOffsetBase = ((size.height - (cellPx * 7 + gapPx * 6)) / 2f).coerceAtLeast(0f)
                        onDrawBehind {
                            val weekCount = weeks.size.coerceAtLeast(1)
                            val colStep = (size.width - gapPx * (weekCount - 1)) / weekCount.toFloat()
                            for (w in weeks.indices) {
                                val weekDays = weeks[w]
                                val cellLeft = w * (colStep + gapPx) + ((colStep - cellPx) / 2f).coerceAtLeast(0f)
                                for (d in weekDays.indices) {
                                    val color = when (weekDays[d].intensityLevel) {
                                        3 -> primaryColor
                                        2 -> level2Color
                                        1 -> level1Color
                                        else -> surfaceHighColor
                                    }
                                    drawRoundRect(
                                        color = color,
                                        topLeft = Offset(cellLeft, topOffsetBase + d * (cellPx + gapPx)),
                                        size = cellSize,
                                        cornerRadius = corner
                                    )
                                }
                            }
                        }
                    }
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val selected = inspectedDay
            if (selected != null) {
                PillBadge(
                    text = if (selected.workoutCount > 0) {
                        "${selected.date.format(dayFmt)}: ${WorkoutMath.formatWeight(selected.totalVolumeKg, unit)}"
                    } else {
                        "${selected.date.format(dayFmt)}: Rest day"
                    },
                    backgroundColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            } else {
                Text(
                    text = "Tap any day for volume",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val legendColors = remember(surfaceHighColor, primaryColor) {
                listOf(surfaceHighColor, level1Color, level2Color, primaryColor)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    "Less",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                legendColors.forEach { swatch ->
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(swatch)
                    )
                }
                Text(
                    "More",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MesocycleStatusCard(
    status: MesocycleStatus,
    onToggleDeload: (Boolean) -> Unit,
    onResetBlock: () -> Unit
) {
    AscendCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text("Mesocycle & Deload", style = MaterialTheme.typography.titleMedium)
                    TermInfoButton(
                        term = "Mesocycle & Deload",
                        explanation = "A Mesocycle tracks weeks inside a progressive training block. Deload reduces recommended weights to ~75% and reps to ~70% to dissipate fatigue."
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = status.summaryText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (status.deloadSuggested || status.deloadModeActive) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            Switch(
                checked = status.deloadModeActive,
                onCheckedChange = onToggleDeload
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (status.recentAvgRpe != null) {
                    "14d Avg RPE: ${"%.1f".format(status.recentAvgRpe)}"
                } else {
                    "Log RPE on sets for fatigue tracking"
                },
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = onResetBlock) {
                Text("Start Block Wk 1")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MuscleReadinessCard(statuses: List<MuscleRecoveryStatus>) {
    AscendCard {
        Text("Muscle Readiness", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            statuses.take(6).forEach { st ->
                val bg = when (st.level) {
                    RecoveryLevel.READY -> MaterialTheme.colorScheme.tertiaryContainer
                    RecoveryLevel.RECOVERING -> MaterialTheme.colorScheme.secondaryContainer
                    RecoveryLevel.FATIGUED -> MaterialTheme.colorScheme.errorContainer
                }
                val fg = when (st.level) {
                    RecoveryLevel.READY -> MaterialTheme.colorScheme.onTertiaryContainer
                    RecoveryLevel.RECOVERING -> MaterialTheme.colorScheme.onSecondaryContainer
                    RecoveryLevel.FATIGUED -> MaterialTheme.colorScheme.onErrorContainer
                }
                PillBadge(
                    text = "${st.muscleGroup.displayName}: ${st.level.label}",
                    backgroundColor = bg,
                    contentColor = fg
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        statuses.forEach { st ->
            val barColor = when (st.level) {
                RecoveryLevel.READY -> MaterialTheme.colorScheme.primary
                RecoveryLevel.RECOVERING -> MaterialTheme.colorScheme.secondary
                RecoveryLevel.FATIGUED -> MaterialTheme.colorScheme.error
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = st.muscleGroup.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.width(96.dp)
                )
                LinearProgressIndicator(
                    progress = { (st.readinessPercent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .weight(1f)
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = barColor,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
                Text(
                    text = "${st.readinessPercent}%",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = barColor
                )
            }
        }
    }
}
