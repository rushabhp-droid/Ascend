package com.ascend.workout.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ascend.workout.R
import com.ascend.workout.data.local.entity.RoutineWithExercises
import com.ascend.workout.data.local.entity.WorkoutSessionWithSets
import com.ascend.workout.domain.analytics.MesocycleStatus
import com.ascend.workout.domain.analytics.MuscleRecoveryStatus
import com.ascend.workout.domain.util.WaterCalculator
import com.ascend.workout.domain.util.WorkoutMath
import com.ascend.workout.ui.components.AscendCard
import com.ascend.workout.ui.components.PillBadge
import com.ascend.workout.ui.components.TermInfoButton
import com.ascend.workout.ui.components.TrendLineChart
import com.ascend.workout.ui.viewmodel.HomeTelemetryUi

@Composable
internal fun IdleWorkoutDashboard(
    routines: List<RoutineWithExercises>,
    readiness: List<MuscleRecoveryStatus>,
    mesocycle: MesocycleStatus,
    telemetry: HomeTelemetryUi,
    todayCompletedSession: WorkoutSessionWithSets? = null,
    onShareTodayWorkout: (WorkoutSessionWithSets) -> Unit = {},
    onQuickLogWater: (Int) -> Unit,
    onToggleDeload: (Boolean) -> Unit,
    onResetMesocycle: () -> Unit,
    onStartEmpty: () -> Unit,
    onStartRoutine: (Long) -> Unit,
    onOpenAiWizard: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenWaterCalculator: () -> Unit,
    onOpenPlateCalculator: () -> Unit
) {
    val trainedMuscles = remember(readiness) {
        readiness.filter { it.hoursSinceLastTrained != null }.sortedBy { it.hoursSinceLastTrained }.take(3)
    }
    val heroRoutine = remember(routines, telemetry.todayRoutineId) {
        routines.firstOrNull { it.routine.id == telemetry.todayRoutineId }
    }
    val quickCupMl = remember(telemetry.unit) {
        WaterCalculator.defaultQuickCupOptionsMl(telemetry.unit).firstOrNull() ?: 250
    }
    val weekProgress = (telemetry.workoutsThisWeek.toFloat() / telemetry.weeklyGoal.coerceAtLeast(1).toFloat())
        .coerceIn(0f, 1f)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "header", contentType = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ASCEND",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Ready to Train",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                IconButton(onClick = onOpenWaterCalculator) {
                    Icon(
                        imageVector = Icons.Rounded.WaterDrop,
                        contentDescription = "Water Intake Calculator & Reminder",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onOpenPlateCalculator) {
                    Icon(
                        imageVector = Icons.Rounded.Calculate,
                        contentDescription = "Plate Calculator & Warm-up Generator",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item(key = "telemetry_strip", contentType = "telemetry_strip") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AscendCard(
                    modifier = Modifier
                        .weight(1f)
                        .height(116.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Workouts",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${telemetry.workoutsThisWeek} / ${telemetry.weeklyGoal}",
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                        LinearProgressIndicator(
                            progress = { weekProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    }
                }

                AscendCard(
                    modifier = Modifier
                        .weight(1.1f)
                        .height(116.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenWaterCalculator() },
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Hydration",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = WaterCalculator.formatCupSize(telemetry.todayWaterMl, telemetry.unit),
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            onClick = { onQuickLogWater(quickCupMl) },
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = "+${WaterCalculator.formatCupSize(quickCupMl, telemetry.unit)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                AscendCard(
                    modifier = Modifier
                        .weight(0.95f)
                        .height(116.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Block",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                TermInfoButton(
                                    term = "Mesocycle & Deload",
                                    explanation = "A Mesocycle tracks weeks inside a 4–6 week progressive block. Enabling Deload scales overload targets to ~75% load and ~70% reps for active recovery."
                                )
                            }
                            Text(
                                text = "Wk ${mesocycle.blockWeek}",
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = when {
                                mesocycle.deloadModeActive -> "Deload On"
                                mesocycle.deloadSuggested -> "Deload Due"
                                else -> "Ready"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (mesocycle.deloadModeActive || mesocycle.deloadSuggested) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (todayCompletedSession != null) {
            item(key = "completed_today", contentType = "completed_today") {
                val session = todayCompletedSession.session
                val endMillis = session.finishedAt ?: session.startedAt
                val durationSec = ((endMillis - session.startedAt) / 1000L).coerceAtLeast(0L)
                val completedSets = remember(todayCompletedSession.sets) {
                    todayCompletedSession.sets.count { it.set.isCompleted }
                }
                val prCount = remember(todayCompletedSession.sets) {
                    todayCompletedSession.sets.count { it.set.isCompleted && it.set.hasAnyPr }
                }
                val setLabel = pluralStringResource(R.plurals.set_count, completedSets, completedSets)
                AscendCard(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PillBadge(
                            text = "COMPLETED TODAY",
                            backgroundColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        if (prCount > 0) {
                            PillBadge(
                                text = "$prCount PR",
                                backgroundColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = session.name.ifBlank { "Workout" },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${WorkoutMath.formatDurationSeconds(durationSec)} • ${WorkoutMath.formatWeight(session.totalVolumeKg, telemetry.unit)} • $setLabel",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { onShareTodayWorkout(todayCompletedSession) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Share Picture",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        } else {
            item(key = "today_routine", contentType = "hero_card") {
                if (heroRoutine != null) {
                    val heroPreview = remember(heroRoutine.exercises) {
                        heroRoutine.exercises
                            .sortedBy { it.routineExercise.orderIndex }
                            .take(3)
                            .joinToString(" • ") { it.exercise.name }
                    }
                    AscendCard(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PillBadge(
                                text = "TODAY • ${heroRoutine.routine.splitTag}",
                                backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "${heroRoutine.exercises.size} exercises",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = heroRoutine.routine.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (heroPreview.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = heroPreview,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = { onStartRoutine(heroRoutine.routine.id) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Start Workout",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        FilledTonalButton(
                            onClick = onStartEmpty,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Start Empty Workout", fontWeight = FontWeight.Medium)
                        }
                    }
                } else {
                    AscendCard {
                        Text(
                            text = if (routines.isEmpty()) "Create a template in Routines or use AI Routine Builder."
                            else "No routine scheduled for today.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        FilledTonalButton(
                            onClick = onStartEmpty,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Start Empty Workout", fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }

        item(key = "metrics_heading", contentType = "section_heading") {
            Text("Today's Readiness & Metrics", style = MaterialTheme.typography.titleLarge)
        }

        item(key = "readiness_mesocycle", contentType = "readiness_card") {
            AscendCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Muscle Readiness",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            TermInfoButton(
                                term = "Mesocycle & Deload",
                                explanation = "Shows where you are in your current training block and lets you toggle Deload mode (~75% suggested load, ~70% reps) when fatigue accumulates."
                            )
                        }
                        Text(
                            text = mesocycle.summaryText,
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = if (mesocycle.deloadSuggested || mesocycle.deloadModeActive) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    FilterChip(
                        selected = mesocycle.deloadModeActive,
                        onClick = { onToggleDeload(!mesocycle.deloadModeActive) },
                        label = { Text(if (mesocycle.deloadModeActive) "Deload On" else "Deload") }
                    )
                }
                if (mesocycle.deloadSuggested || mesocycle.blockWeek >= 4) {
                    Spacer(Modifier.height(6.dp))
                    TextButton(
                        onClick = onResetMesocycle,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("Start New Mesocycle Block")
                    }
                }
                if (trainedMuscles.isEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Complete a workout to see muscle readiness.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                trainedMuscles.forEach { status ->
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(status.muscleGroup.displayName, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "${status.level.label} • ${status.readinessPercent}%",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { status.readinessPercent / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item(key = "weekly_momentum", contentType = "momentum_card") {
            AscendCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Weekly Momentum", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    PillBadge("${telemetry.weeklyStreakCount}w Streak")
                }
                val setLabel = if (telemetry.weeklyWorkingSets == 1) "working set" else "working sets"
                Text(
                    "This Week: ${WorkoutMath.formatWeight(telemetry.weeklyVolumeKg, telemetry.unit)} • ${telemetry.weeklyWorkingSets} $setLabel",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
                )
                Spacer(Modifier.height(8.dp))
                TrendLineChart(
                    points = telemetry.recentWeeklyVolumePoints,
                    unitSuffix = " ${telemetry.unit.label}",
                    plotHeight = 76.dp
                )
            }
        }

        item(key = "ai_banner", contentType = "ai_banner") {
            AscendCard(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "AI Routine Builder",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Build a template with your AI model.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = onOpenAiWizard,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text("Open")
                    }
                }
            }
        }
    }
}
