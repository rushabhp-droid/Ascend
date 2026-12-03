package com.ascend.workout.widget

import com.ascend.workout.data.local.entity.RoutineWithExercises
import com.ascend.workout.data.local.entity.WorkoutSessionWithSets
import com.ascend.workout.domain.model.ExerciseTrackingType
import com.ascend.workout.domain.model.WeightUnit
import com.ascend.workout.domain.util.RoutineSorter
import com.ascend.workout.domain.util.WorkoutMath
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal enum class WidgetDisplayMode {
    LOCKED,
    ACTIVE,
    COMPLETED_TODAY,
    TODAY_ROUTINE,
    REST_OR_QUICK
}

internal data class AscendWidgetSnapshot(
    val mode: WidgetDisplayMode,
    val eyebrow: String,
    val title: String,
    val subtitle: String,
    val detailLine: String?,
    val routineId: Long?,
    val hasPendingSet: Boolean
)

internal object AscendWidgetStateMapper {

    fun findTodayCompletedSession(
        completedSessions: List<WorkoutSessionWithSets>,
        today: LocalDate,
        zoneId: ZoneId
    ): WorkoutSessionWithSets? = completedSessions
        .asSequence()
        .filter { item ->
            val finishedAt = item.session.finishedAt ?: return@filter false
            item.sets.any { it.set.isCompleted } &&
                Instant.ofEpochMilli(finishedAt).atZone(zoneId).toLocalDate() == today
        }
        .maxByOrNull { it.session.finishedAt ?: it.session.startedAt }

    fun formatExercisePreview(exercises: List<String>, maxNames: Int = 3): String {
        if (maxNames <= 0) return ""
        val filtered = exercises.map { it.trim() }.filter { it.isNotEmpty() }
        if (filtered.isEmpty()) return ""
        val shown = filtered.take(maxNames).joinToString(" • ")
        val remaining = filtered.size - maxNames
        return if (remaining > 0) "$shown (+$remaining)" else shown
    }

    fun formatNextSetTarget(
        trackingType: ExerciseTrackingType,
        weightKg: Double,
        reps: Int,
        durationSeconds: Int?,
        unit: WeightUnit
    ): String = when (trackingType) {
        ExerciseTrackingType.TIMED -> "${durationSeconds ?: 45}s"
        ExerciseTrackingType.CARDIO -> "${((durationSeconds ?: 900) / 60).coerceAtLeast(1)}m"
        ExerciseTrackingType.WEIGHT_REPS -> "${WorkoutMath.formatWeight(weightKg, unit)} × $reps"
    }

    fun buildSnapshot(
        active: WorkoutSessionWithSets?,
        routines: List<RoutineWithExercises>,
        completedSessions: List<WorkoutSessionWithSets>,
        unit: WeightUnit,
        isLocked: Boolean,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): AscendWidgetSnapshot {
        if (isLocked) {
            return AscendWidgetSnapshot(
                mode = WidgetDisplayMode.LOCKED,
                eyebrow = "APP LOCKED",
                title = "Ascend Locked",
                subtitle = "Unlock app to view workouts",
                detailLine = null,
                routineId = null,
                hasPendingSet = false
            )
        }

        if (active != null) {
            val nextSet = active.sets
                .sortedWith(compareBy({ it.set.exerciseOrder }, { it.set.setNumber }))
                .firstOrNull { !it.set.isCompleted }
            val doneSets = active.sets.count { it.set.isCompleted }
            val subtitle = if (nextSet != null) {
                val targetDesc = formatNextSetTarget(
                    trackingType = nextSet.exercise.trackingType,
                    weightKg = nextSet.set.weightKg,
                    reps = nextSet.set.reps,
                    durationSeconds = nextSet.set.durationSeconds,
                    unit = unit
                )
                "$doneSets/${active.sets.size} · Next: ${nextSet.exercise.name} ($targetDesc)"
            } else {
                "All ${active.sets.size} sets logged — ready to finish"
            }
            val detailLine = formatExercisePreview(
                active.sets.sortedBy { it.set.exerciseOrder }.map { it.exercise.name }.distinct()
            ).ifBlank { null }
            return AscendWidgetSnapshot(
                mode = WidgetDisplayMode.ACTIVE,
                eyebrow = "TODAY · LIVE WORKOUT",
                title = active.session.name,
                subtitle = subtitle,
                detailLine = detailLine,
                routineId = null,
                hasPendingSet = nextSet != null
            )
        }

        val todayCompleted = findTodayCompletedSession(completedSessions, today, zoneId)
        if (todayCompleted != null) {
            val endMillis = todayCompleted.session.finishedAt ?: todayCompleted.session.startedAt
            val duration = ((endMillis - todayCompleted.session.startedAt) / 1000L).coerceAtLeast(0L)
            val completedSets = todayCompleted.sets.count { it.set.isCompleted }
            val prCount = todayCompleted.sets.count { it.set.isCompleted && it.set.hasAnyPr }
            val prSuffix = when {
                prCount == 1 -> " · 1 PR"
                prCount > 1 -> " · $prCount PRs"
                else -> ""
            }
            val subtitle = "${WorkoutMath.formatDurationSeconds(duration)} · " +
                "${WorkoutMath.formatWeight(todayCompleted.session.totalVolumeKg, unit)} · " +
                "$completedSets sets$prSuffix"
            val detailLine = formatExercisePreview(
                todayCompleted.sets.sortedBy { it.set.exerciseOrder }.map { it.exercise.name }.distinct()
            ).ifBlank { null }
            return AscendWidgetSnapshot(
                mode = WidgetDisplayMode.COMPLETED_TODAY,
                eyebrow = "TODAY'S WORKOUT · DONE ✓",
                title = todayCompleted.session.name,
                subtitle = subtitle,
                detailLine = detailLine,
                routineId = null,
                hasPendingSet = false
            )
        }

        val sortedRoutines = RoutineSorter.sortByDay(routines)
        val todayRoutine = RoutineSorter.selectTodayRoutine(sortedRoutines, completedSessions, today, zoneId)
        return when {
            todayRoutine != null -> AscendWidgetSnapshot(
                mode = WidgetDisplayMode.TODAY_ROUTINE,
                eyebrow = "TODAY'S WORKOUT · ${todayRoutine.routine.splitTag.uppercase()}",
                title = todayRoutine.routine.name,
                subtitle = "${todayRoutine.exercises.size} exercises",
                detailLine = formatExercisePreview(
                    todayRoutine.exercises.sortedBy { it.routineExercise.orderIndex }.map { it.exercise.name }
                ).ifBlank { null },
                routineId = todayRoutine.routine.id,
                hasPendingSet = false
            )
            sortedRoutines.isNotEmpty() -> AscendWidgetSnapshot(
                mode = WidgetDisplayMode.REST_OR_QUICK,
                eyebrow = "TODAY'S WORKOUT · REST DAY",
                title = "Recovery Day",
                subtitle = "No routine scheduled today",
                detailLine = "Tap to start a quick workout",
                routineId = null,
                hasPendingSet = false
            )
            else -> AscendWidgetSnapshot(
                mode = WidgetDisplayMode.REST_OR_QUICK,
                eyebrow = "TODAY'S WORKOUT",
                title = "Quick Workout",
                subtitle = "Tap to log a training session",
                detailLine = null,
                routineId = null,
                hasPendingSet = false
            )
        }
    }
}
