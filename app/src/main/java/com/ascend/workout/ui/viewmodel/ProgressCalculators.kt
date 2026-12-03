package com.ascend.workout.ui.viewmodel

import com.ascend.workout.data.local.entity.BodyMetricEntity
import com.ascend.workout.data.local.entity.WorkoutSessionWithSets
import com.ascend.workout.data.local.entity.WorkoutSetEntity
import com.ascend.workout.data.preferences.PhysiqueProfile
import com.ascend.workout.domain.analytics.ConsistencySummary
import com.ascend.workout.domain.analytics.MesocycleStatus
import com.ascend.workout.domain.analytics.MuscleRecoveryStatus
import com.ascend.workout.domain.analytics.TrainingAnalytics
import com.ascend.workout.domain.model.Equipment
import com.ascend.workout.domain.model.MuscleGroup
import com.ascend.workout.domain.model.SetType
import com.ascend.workout.domain.model.WeightUnit
import com.ascend.workout.domain.util.WorkoutMath
import com.ascend.workout.ui.components.ChartPoint
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private data class SessionPeak(val timestamp: Long, var oneRepMaxKg: Double)

data class ExerciseStatsUi(
    val bestWeightKg: Double = 0.0,
    val bestEstimated1RmKg: Double = 0.0,
    val totalCompletedSets: Int = 0,
    val trendPoints: List<ChartPoint> = emptyList()
)

data class BodyStatsSummaryUi(
    val startingWeightKg: Double? = null,
    val currentWeightKg: Double? = null,
    val weightDeltaKg: Double? = null,
    val heightCm: Double? = null,
    val bmi: Double? = null,
    val bmiCategory: String? = null,
    val estimatedBmrKcal: Int? = null
)

data class MuscleWeeklySetCount(
    val muscleGroup: MuscleGroup,
    val setCount: Int
)

data class SessionHistoryItemUi(
    val sessionWithSets: WorkoutSessionWithSets,
    val durationSeconds: Long,
    val prCount: Int,
    val completedSets: Int
)

data class ProgressOverviewUi(
    val totalWorkouts: Int = 0,
    val totalVolumeKg: Double = 0.0,
    val totalPrs: Int = 0,
    val oneRmPrs: Int = 0,
    val repPrs: Int = 0,
    val volumePrs: Int = 0,
    val weeklyVolumePoints: List<ChartPoint> = emptyList(),
    val weeklyHardSetsByMuscle: List<MuscleWeeklySetCount> = emptyList(),
    val consistency: ConsistencySummary = ConsistencySummary(),
    val mesocycleStatus: MesocycleStatus = MesocycleStatus(),
    val muscleReadiness: List<MuscleRecoveryStatus> = emptyList()
)

internal object ProgressCalculators {
    private val SHORT_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("MM/dd", Locale.US)
    private val WEEK_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.US)

    fun buildSessionHistoryItems(sessions: List<WorkoutSessionWithSets>): List<SessionHistoryItemUi> {
        return sessions.map { sw ->
            var prCount = 0
            var completedSets = 0
            sw.sets.forEach { item ->
                if (item.set.hasAnyPr) prCount++
                if (item.set.isCompleted) completedSets++
            }
            SessionHistoryItemUi(
                sessionWithSets = sw,
                durationSeconds = (((sw.session.finishedAt ?: sw.session.startedAt) - sw.session.startedAt) / 1000L).coerceAtLeast(0L),
                prCount = prCount,
                completedSets = completedSets
            )
        }
    }

    fun buildBodyStatsSummary(metrics: List<BodyMetricEntity>, profile: PhysiqueProfile): BodyStatsSummaryUi {
        val weightEntries = metrics
            .filter { it.weightKg != null }
            .sortedBy { it.recordedAt }
        val starting = weightEntries.firstOrNull()?.weightKg ?: profile.weightKg
        val current = weightEntries.lastOrNull()?.weightKg ?: profile.weightKg
        val delta = if (starting != null && current != null && weightEntries.size >= 2) {
            current - starting
        } else null
        val bmi = WorkoutMath.calculateBmi(current, profile.heightCm)
        val bmr = WorkoutMath.estimatedBmrKcal(
            weightKg = current,
            heightCm = profile.heightCm,
            age = profile.age,
            sex = profile.biologicalSex
        )
        return BodyStatsSummaryUi(
            startingWeightKg = starting,
            currentWeightKg = current,
            weightDeltaKg = delta,
            heightCm = profile.heightCm,
            bmi = bmi,
            bmiCategory = bmi?.let { WorkoutMath.bmiCategory(it) },
            estimatedBmrKcal = bmr
        )
    }

    fun buildExerciseStats(
        sets: List<WorkoutSetEntity>,
        equipment: Equipment,
        unit: WeightUnit,
        currentBwKg: Double?
    ): ExerciseStatsUi {
        var bestWeight = 0.0
        var best1Rm = 0.0
        var completedSets = 0
        val peaks = linkedMapOf<Long, SessionPeak>()
        for (set in sets) {
            if (set.isWarmup || set.setType == SetType.WARMUP || set.reps <= 0) continue
            val load = WorkoutMath.effectiveLoadKg(set.weightKg, equipment, currentBwKg)
            if (load <= 0.0) continue
            val oneRm = WorkoutMath.estimatedOneRepMaxKg(load, set.reps, set.rpe)
            completedSets++
            bestWeight = maxOf(bestWeight, load)
            best1Rm = maxOf(best1Rm, oneRm)
            val peak = peaks.getOrPut(set.sessionId) {
                SessionPeak(set.completedAt ?: System.currentTimeMillis(), oneRm)
            }
            peak.oneRepMaxKg = maxOf(peak.oneRepMaxKg, oneRm)
        }

        val zone = ZoneId.systemDefault()
        val perSessionBest = peaks.values.toList().takeLast(12).map { peak ->
            ChartPoint(
                label = Instant.ofEpochMilli(peak.timestamp).atZone(zone).toLocalDate().format(SHORT_DATE_FMT),
                value = WorkoutMath.toDisplayWeight(peak.oneRepMaxKg, unit)
            )
        }
        return ExerciseStatsUi(
            bestWeightKg = bestWeight,
            bestEstimated1RmKg = best1Rm,
            totalCompletedSets = completedSets,
            trendPoints = perSessionBest
        )
    }

    fun buildProgressOverview(
        sessions: List<WorkoutSessionWithSets>,
        unit: WeightUnit,
        blockStartMillis: Long,
        deloadModeActive: Boolean,
        weeklyGoal: Int
    ): ProgressOverviewUi {
        val totalVol = sessions.sumOf { it.session.totalVolumeKg }
        var oneRmPrs = 0
        var repPrs = 0
        var volumePrs = 0
        var totalPrs = 0
        sessions.forEach { session ->
            session.sets.forEach { (set) ->
                if (set.isPr) oneRmPrs++
                if (set.isRepPr) repPrs++
                if (set.isVolumePr) volumePrs++
                if (set.hasAnyPr) totalPrs++
            }
        }

        val zone = ZoneId.systemDefault()
        val byWeek = sessions
            .groupBy { s ->
                Instant.ofEpochMilli(s.session.startedAt)
                    .atZone(zone)
                    .toLocalDate()
                    .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            }
            .entries
            .sortedBy { it.key }
            .takeLast(8)
            .map { (weekStartDate, weekSessions) ->
                val sumKg = weekSessions.sumOf { it.session.totalVolumeKg }
                ChartPoint(
                    label = weekStartDate.format(WEEK_DATE_FMT),
                    value = WorkoutMath.toDisplayWeight(sumKg, unit)
                )
            }

        val sevenDaysAgoMillis = System.currentTimeMillis() - (7L * 24L * 3600L * 1000L)
        val hardSetsByMuscle = sessions.asSequence()
            .filter { (it.session.finishedAt ?: it.session.startedAt) >= sevenDaysAgoMillis }
            .flatMap { it.sets }
            .filter {
                it.set.isCompleted &&
                    !it.set.isWarmup &&
                    it.set.setType != SetType.WARMUP
            }
            .groupingBy { it.exercise.muscleGroup }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { MuscleWeeklySetCount(it.key, it.value) }

        val consistency = TrainingAnalytics.computeConsistencySummary(
            sessions = sessions,
            weeklyGoal = weeklyGoal,
            zoneId = zone
        )
        val mesocycle = TrainingAnalytics.computeMesocycleStatus(
            sessions = sessions,
            blockStartMillis = blockStartMillis,
            deloadModeActive = deloadModeActive,
            zoneId = zone
        )
        val readiness = TrainingAnalytics.computeMuscleReadiness(sessions = sessions)

        return ProgressOverviewUi(
            totalWorkouts = sessions.size,
            totalVolumeKg = totalVol,
            totalPrs = totalPrs,
            oneRmPrs = oneRmPrs,
            repPrs = repPrs,
            volumePrs = volumePrs,
            weeklyVolumePoints = byWeek,
            weeklyHardSetsByMuscle = hardSetsByMuscle,
            consistency = consistency,
            mesocycleStatus = mesocycle,
            muscleReadiness = readiness
        )
    }
}
