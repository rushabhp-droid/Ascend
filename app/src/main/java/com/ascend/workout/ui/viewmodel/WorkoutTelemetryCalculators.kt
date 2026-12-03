package com.ascend.workout.ui.viewmodel

import com.ascend.workout.data.local.entity.ExerciseEntity
import com.ascend.workout.data.local.entity.RoutineWithExercises
import com.ascend.workout.data.local.entity.WorkoutSessionEntity
import com.ascend.workout.data.local.entity.WorkoutSessionWithSets
import com.ascend.workout.data.local.entity.WorkoutSetEntity
import com.ascend.workout.data.local.entity.WorkoutSetWithExercise
import com.ascend.workout.domain.analytics.TrainingAnalytics
import com.ascend.workout.domain.model.SetType
import com.ascend.workout.domain.model.WeightUnit
import com.ascend.workout.domain.overload.OverloadAdvisor
import com.ascend.workout.domain.overload.OverloadSuggestion
import com.ascend.workout.domain.util.RoutineSorter
import com.ascend.workout.domain.util.WorkoutMath
import com.ascend.workout.ui.components.ChartPoint
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class ExerciseGroupUi(
    val order: Int,
    val firstSetId: Long,
    val exercise: ExerciseEntity,
    val sets: List<WorkoutSetWithExercise>,
    val activeWeightKg: Double
)

data class ActiveWorkoutUiState(
    val session: WorkoutSessionEntity,
    val totalSetCount: Int,
    val completedCount: Int,
    val liveVolumeKg: Double,
    val groups: List<ExerciseGroupUi>
)

data class FinishedWorkoutSummary(
    val name: String,
    val durationSeconds: Long,
    val totalVolumeKg: Double,
    val completedSets: Int,
    val prCount: Int
)

data class HomeTelemetryUi(
    val workoutsThisWeek: Int = 0,
    val weeklyGoal: Int = 4,
    val todayWaterMl: Int = 0,
    val unit: WeightUnit = WeightUnit.KG,
    val todayRoutineId: Long? = null,
    val weeklyVolumeKg: Double = 0.0,
    val weeklyWorkingSets: Int = 0,
    val weeklyStreakCount: Int = 0,
    val recentWeeklyVolumePoints: List<ChartPoint> = emptyList()
)

internal object WorkoutTelemetryCalculators {
    private val weekLabelFormat = DateTimeFormatter.ofPattern("MMM d")

    fun buildActiveWorkoutUiState(session: WorkoutSessionWithSets?): ActiveWorkoutUiState? {
        val current = session ?: return null
        var completedCount = 0
        var liveVolumeKg = 0.0
        current.sets.forEach { item ->
            if (item.set.isCompleted) {
                completedCount++
                if (!item.set.isWarmup) {
                    liveVolumeKg += item.set.weightKg * item.set.reps
                }
            }
        }
        val groups = current.sets
            .groupBy { it.set.exerciseOrder to it.exercise }
            .entries
            .sortedBy { it.key.first }
            .map { (key, setList) ->
                val sortedSets = setList.sortedBy { it.set.setNumber }
                val activeWeightKg = sortedSets
                    .firstOrNull { !it.set.isWarmup && it.set.setType != SetType.WARMUP && it.set.weightKg > 0.0 }
                    ?.set?.weightKg
                    ?: sortedSets.maxOfOrNull { it.set.weightKg }
                    ?: 0.0
                ExerciseGroupUi(
                    order = key.first,
                    firstSetId = sortedSets.first().set.id,
                    exercise = key.second,
                    sets = sortedSets,
                    activeWeightKg = activeWeightKg
                )
            }
        return ActiveWorkoutUiState(
            session = current.session,
            totalSetCount = current.sets.size,
            completedCount = completedCount,
            liveVolumeKg = liveVolumeKg,
            groups = groups
        )
    }

    fun buildHomeTrainingTelemetry(
        sessions: List<WorkoutSessionWithSets>,
        today: LocalDate,
        routineList: List<RoutineWithExercises>,
        unit: WeightUnit,
        weeklyGoal: Int
    ): HomeTelemetryUi {
        val zone = ZoneId.systemDefault()
        val consistency = TrainingAnalytics.computeConsistencySummary(
            sessions, weeklyGoal, today.atStartOfDay(zone).toInstant().toEpochMilli(), zone
        )
        val weeks = consistency.heatmapWeeks.takeLast(8)
        val monday = weeks.last().first().date
        val workingSets = sessions.sumOf { session ->
            val date = Instant.ofEpochMilli(session.session.startedAt).atZone(zone).toLocalDate()
            if (date in monday..today) session.sets.count {
                it.set.isCompleted && !it.set.isWarmup && it.set.setType != SetType.WARMUP
            } else 0
        }
        val todayRoutine = routineList.firstOrNull { RoutineSorter.scheduledWeekday(it) == today.dayOfWeek.value }
            ?: run {
                val rotation = routineList.filter { RoutineSorter.scheduledWeekday(it) == null }
                val lastId = sessions.firstOrNull { it.session.routineId != null }?.session?.routineId
                val previous = rotation.indexOfFirst { it.routine.id == lastId }
                if (rotation.isEmpty()) null else rotation[(previous + 1) % rotation.size]
            }
        return HomeTelemetryUi(
            workoutsThisWeek = consistency.workoutsThisWeek,
            weeklyGoal = consistency.weeklyGoal,
            unit = unit,
            todayRoutineId = todayRoutine?.routine?.id,
            weeklyWorkingSets = workingSets,
            weeklyStreakCount = consistency.weeklyStreakCount,
            weeklyVolumeKg = weeks.last().filter { it.date <= today }.sumOf { it.totalVolumeKg },
            recentWeeklyVolumePoints = weeks.map { week ->
                ChartPoint(
                    week.first().date.format(weekLabelFormat),
                    WorkoutMath.toDisplayWeight(
                        week.filter { it.date <= today }.sumOf { it.totalVolumeKg },
                        unit
                    )
                )
            }
        )
    }

    fun hasUnsyncedRoutineStructure(
        session: WorkoutSessionWithSets?,
        routineList: List<RoutineWithExercises>
    ): Boolean {
        val s = session ?: return false
        val rid = s.session.routineId ?: return false
        val template = routineList.firstOrNull { it.routine.id == rid } ?: return false
        val sessionStructure = s.sets
            .groupBy { it.set.exerciseOrder }
            .entries
            .sortedBy { it.key }
            .map { (_, items) ->
                val exId = items.first().exercise.id
                val workingCount = items.count { !it.set.isWarmup && it.set.setType != SetType.WARMUP }.coerceAtLeast(1)
                val ss = items.firstOrNull()?.set?.supersetGroup
                Triple(exId, workingCount, ss)
            }
        val templateStructure = template.exercises
            .sortedBy { it.routineExercise.orderIndex }
            .map {
                Triple(
                    it.exercise.id,
                    it.routineExercise.targetSets.coerceAtLeast(1),
                    it.routineExercise.supersetGroup
                )
            }
        return sessionStructure != templateStructure
    }

    fun buildOverloadSuggestions(
        routineId: Long?,
        seenExercises: List<ExerciseEntity>,
        hints: Map<Long, List<WorkoutSetEntity>>,
        routineList: List<RoutineWithExercises>,
        unit: WeightUnit,
        deloadActive: Boolean
    ): Map<Long, OverloadSuggestion> {
        val matchedRoutine = routineId?.let { rid ->
            routineList.firstOrNull { it.routine.id == rid }
        }
        val targetsByExercise = matchedRoutine?.exercises
            ?.associateBy({ it.exercise.id }, { it.routineExercise })
            .orEmpty()

        return buildMap {
            seenExercises.forEach { exercise ->
                val prev = hints[exercise.id].orEmpty()
                if (prev.isNotEmpty()) {
                    val target = targetsByExercise[exercise.id]
                    val suggestion = OverloadAdvisor.suggest(
                        exercise = exercise,
                        previousWorkingSets = prev,
                        targetRepMin = target?.targetRepMin ?: 8,
                        targetRepMax = target?.targetRepMax ?: 12,
                        unit = unit,
                        deloadMode = deloadActive
                    )
                    if (suggestion != null) {
                        put(exercise.id, suggestion)
                    }
                }
            }
        }
    }
}
