package com.ascend.workout.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ascend.workout.R
import com.ascend.workout.data.local.entity.WorkoutSessionWithSets
import com.ascend.workout.domain.model.ExerciseTrackingType
import com.ascend.workout.domain.model.WeightUnit
import com.ascend.workout.domain.util.WorkoutMath
import com.ascend.workout.ui.components.AscendCard
import com.ascend.workout.ui.components.PillBadge
import com.ascend.workout.ui.viewmodel.SessionHistoryItemUi
import androidx.compose.ui.res.pluralStringResource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun HistoryTab(
    sessionSummaries: List<SessionHistoryItemUi>,
    unit: WeightUnit,
    onInspectSession: (WorkoutSessionWithSets) -> Unit
) {
    val dateFormatter = remember { SimpleDateFormat("EEE, MMM d • h:mm a", Locale.US) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (sessionSummaries.isEmpty()) {
            item(key = "empty_history", contentType = "empty_history") {
                AscendCard {
                    Text(
                        "No completed workouts yet. Finish your first session in the Workout tab!",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(
                items = sessionSummaries,
                key = { it.sessionWithSets.session.id },
                contentType = { "session_history" }
            ) { item ->
                val sw = item.sessionWithSets
                val durationSec = item.durationSeconds
                val prCount = item.prCount
                val completedSets = item.completedSets
                AscendCard(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onInspectSession(sw) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sw.session.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = dateFormatter.format(Date(sw.session.startedAt)),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (prCount > 0) {
                            PillBadge(
                                text = "$prCount PR",
                                backgroundColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(
                            text = WorkoutMath.formatDurationSeconds(durationSec),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = WorkoutMath.formatWeight(sw.session.totalVolumeKg, unit),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = pluralStringResource(R.plurals.set_count, completedSets, completedSets),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SessionDetailSheet(
    sessionWithSets: WorkoutSessionWithSets,
    unit: WeightUnit,
    onShare: () -> Unit = {},
    onDelete: () -> Unit
) {
    val grouped = remember(sessionWithSets.sets) {
        sessionWithSets.sets
            .groupBy { it.set.exerciseOrder to it.exercise }
            .mapValues { (_, sets) -> sets.sortedBy { it.set.setNumber } }
            .entries
            .sortedBy { it.key.first }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(sessionWithSets.session.name, style = MaterialTheme.typography.titleLarge)
                Text(
                    "Volume: ${WorkoutMath.formatWeight(sessionWithSets.session.totalVolumeKg, unit)}",
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onShare) {
                    Icon(
                        Icons.Rounded.Share,
                        contentDescription = "Share workout picture",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete session",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
        if (sessionWithSets.session.notes.isNotBlank()) {
            Text(sessionWithSets.session.notes, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LazyColumn(
            modifier = Modifier.height(340.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(
                items = grouped,
                key = { "${it.key.first}_${it.key.second.id}" },
                contentType = { "session_exercise_detail" }
            ) { entry ->
                AscendCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Text(
                        entry.key.second.name,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(4.dp))
                    entry.value.forEachIndexed { idx, sw ->
                        val s = sw.set
                        val ex = sw.exercise
                        val prefix = if (s.isWarmup) "W" else "${idx + 1}"
                        val prTags = buildList {
                            if (s.isPr) add(if (ex.trackingType == ExerciseTrackingType.WEIGHT_REPS) "1RM" else "PR")
                            if (s.isRepPr) add("REP")
                            if (s.isVolumePr) add("VOL")
                        }
                        val prTag = if (prTags.isNotEmpty()) "  ★ ${prTags.joinToString("·")}" else ""
                        val metricDesc = when (ex.trackingType) {
                            ExerciseTrackingType.TIMED -> {
                                val load = if (s.weightKg > 0.0) "+${WorkoutMath.formatWeight(s.weightKg, unit)} · " else ""
                                "$load${s.durationSeconds ?: 0}s"
                            }
                            ExerciseTrackingType.CARDIO -> {
                                val dist = WorkoutMath.formatDistance(s.distanceMeters ?: 0.0, unit)
                                val dur = WorkoutMath.formatDurationSeconds((s.durationSeconds ?: 0).toLong())
                                "$dist · $dur"
                            }
                            ExerciseTrackingType.WEIGHT_REPS ->
                                "${WorkoutMath.formatWeight(s.weightKg, unit)} × ${s.reps} reps"
                        }
                        Text(
                            text = "Set $prefix: $metricDesc$prTag",
                            color = if (s.isCompleted) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
    }
}
