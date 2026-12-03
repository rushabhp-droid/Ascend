package com.ascend.workout.domain.analytics

import com.ascend.workout.data.local.entity.WorkoutSessionWithSets
import com.ascend.workout.domain.model.MuscleGroup
import com.ascend.workout.domain.model.SetType
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

data class HeatmapDay(
    val date: LocalDate,
    val workoutCount: Int,
    val totalVolumeKg: Double,
    val intensityLevel: Int // 0 = rest, 1 = light, 2 = moderate, 3 = high
)

data class ConsistencySummary(
    val weeklyGoal: Int = 4,
    val workoutsThisWeek: Int = 0,
    val weeklyStreakCount: Int = 0,
    val activeDaysLast84: Int = 0,
    val heatmapWeeks: List<List<HeatmapDay>> = emptyList()
)

enum class RecoveryLevel(val label: String) {
    READY("Ready"),
    RECOVERING("Recovering"),
    FATIGUED("Needs Rest")
}

data class MuscleRecoveryStatus(
    val muscleGroup: MuscleGroup,
    val readinessPercent: Int,
    val hoursSinceLastTrained: Int?,
    val recentHardSets: Int,
    val level: RecoveryLevel
)

data class MesocycleStatus(
    val blockWeek: Int = 1,
    val sessionsInBlock: Int = 0,
    val recentAvgRpe: Float? = null,
    val highRpeSessionCount: Int = 0,
    val deloadSuggested: Boolean = false,
    val deloadModeActive: Boolean = false,
    val summaryText: String = "Week 1 · Accumulation"
)

/**
 * Pure domain analytics for workout consistency heatmaps, muscle recovery readiness, and mesocycle fatigue.
 */
object TrainingAnalytics {

    private val trackableMuscles = listOf(
        MuscleGroup.CHEST,
        MuscleGroup.BACK,
        MuscleGroup.SHOULDERS,
        MuscleGroup.QUADS,
        MuscleGroup.HAMSTRINGS,
        MuscleGroup.GLUTES,
        MuscleGroup.BICEPS,
        MuscleGroup.TRICEPS,
        MuscleGroup.CORE,
        MuscleGroup.CALVES
    )

    fun computeConsistencySummary(
        sessions: List<WorkoutSessionWithSets>,
        weeklyGoal: Int,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ConsistencySummary {
        val safeGoal = weeklyGoal.coerceIn(1, 7)
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val currentWeekMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val gridStart = currentWeekMonday.minusWeeks(11) // 12 calendar columns x 7 rows

        val byDate = sessions.groupBy { sw ->
            Instant.ofEpochMilli(sw.session.startedAt).atZone(zoneId).toLocalDate()
        }

        val heatmapWeeks = (0 until 12).map { weekOffset ->
            val weekStart = gridStart.plusWeeks(weekOffset.toLong())
            (0 until 7).map { dayOffset ->
                val date = weekStart.plusDays(dayOffset.toLong())
                val daySessions = byDate[date].orEmpty()
                val vol = daySessions.sumOf { it.session.totalVolumeKg }
                val completedSets = daySessions.sumOf { sw -> sw.sets.count { it.set.isCompleted } }
                val level = when {
                    daySessions.isEmpty() -> 0
                    completedSets >= 16 || vol >= 6000.0 -> 3
                    completedSets >= 8 || vol >= 2500.0 -> 2
                    else -> 1
                }
                HeatmapDay(
                    date = date,
                    workoutCount = daySessions.size,
                    totalVolumeKg = vol,
                    intensityLevel = level
                )
            }
        }

        val sessionsByWeek = mutableMapOf<LocalDate, Int>()
        for ((date, daySessions) in byDate) {
            val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            sessionsByWeek[monday] = sessionsByWeek.getOrDefault(monday, 0) + daySessions.size
        }
        val workoutsThisWeek = sessionsByWeek.getOrDefault(currentWeekMonday, 0)
        var streak = if (workoutsThisWeek >= safeGoal) 1 else 0
        var checkWeek = currentWeekMonday.minusWeeks(1)
        // Walk backwards across consecutive completed weeks meeting the target frequency
        while (true) {
            val count = sessionsByWeek.getOrDefault(checkWeek, 0)
            if (count >= safeGoal) {
                streak++
                checkWeek = checkWeek.minusWeeks(1)
            } else {
                break
            }
        }

        val windowStart = today.minusDays(83)
        val activeDays = byDate.keys.count { !it.isBefore(windowStart) && !it.isAfter(today) }

        return ConsistencySummary(
            weeklyGoal = safeGoal,
            workoutsThisWeek = workoutsThisWeek,
            weeklyStreakCount = streak,
            activeDaysLast84 = activeDays,
            heatmapWeeks = heatmapWeeks
        )
    }

    fun computeMuscleReadiness(
        sessions: List<WorkoutSessionWithSets>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<MuscleRecoveryStatus> {
        val sevenDaysAgo = nowMillis - (7L * 24L * 3600L * 1000L)
        val grouped = sessions
            .asSequence()
            .filter { (it.session.finishedAt ?: it.session.startedAt) >= sevenDaysAgo }
            .flatMap { sw ->
                val sessionTime = sw.session.finishedAt ?: sw.session.startedAt
                sw.sets.asSequence()
                    .filter { it.set.isCompleted && !it.set.isWarmup && it.set.setType != SetType.WARMUP }
                    .map { setWithEx -> (setWithEx.set.completedAt ?: sessionTime) to setWithEx.exercise.muscleGroup }
            }
            .groupBy { it.second }

        return trackableMuscles.map { muscle ->
            val items = grouped[muscle].orEmpty()
            if (items.isEmpty()) {
                MuscleRecoveryStatus(
                    muscleGroup = muscle,
                    readinessPercent = 100,
                    hoursSinceLastTrained = null,
                    recentHardSets = 0,
                    level = RecoveryLevel.READY
                )
            } else {
                val latestTs = items.maxOf { it.first }
                val hoursAgo = (((nowMillis - latestTs).coerceAtLeast(0L)) / 3_600_000L).toInt()
                val baseRecoveryHours = when (muscle) {
                    MuscleGroup.BICEPS, MuscleGroup.TRICEPS, MuscleGroup.SHOULDERS,
                    MuscleGroup.CALVES, MuscleGroup.CORE -> 44.0
                    else -> 64.0
                }
                val recent72hSets = items.count { (nowMillis - it.first) <= 72L * 3_600_000L }
                val volumeFactorHours = ((recent72hSets - 4).coerceAtLeast(0)) * 2.5
                val requiredHours = baseRecoveryHours + volumeFactorHours
                val readiness = ((hoursAgo / requiredHours) * 100.0).roundToInt().coerceIn(15, 100)
                val level = when {
                    readiness >= 85 -> RecoveryLevel.READY
                    readiness >= 60 -> RecoveryLevel.RECOVERING
                    else -> RecoveryLevel.FATIGUED
                }
                MuscleRecoveryStatus(
                    muscleGroup = muscle,
                    readinessPercent = readiness,
                    hoursSinceLastTrained = hoursAgo,
                    recentHardSets = items.size,
                    level = level
                )
            }
        }
    }

    fun computeMesocycleStatus(
        sessions: List<WorkoutSessionWithSets>,
        blockStartMillis: Long,
        deloadModeActive: Boolean,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): MesocycleStatus {
        val sessionsInBlock = sessions.count { it.session.startedAt >= blockStartMillis }
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val effectiveStartDate = Instant.ofEpochMilli(blockStartMillis.coerceAtMost(nowMillis))
            .atZone(zoneId)
            .toLocalDate()
        val blockWeek = ((ChronoUnit.DAYS.between(effectiveStartDate, today).coerceAtLeast(0L) / 7L).toInt() + 1)
            .coerceAtLeast(1)

        val twoWeeksAgo = nowMillis - (14L * 24L * 3600L * 1000L)
        var totalRpe = 0.0
        var totalRatedSets = 0
        var highRpeSessionCount = 0
        for (session in sessions) {
            if (session.session.startedAt < twoWeeksAgo) continue
            var sessionRpe = 0.0
            var ratedSets = 0
            for ((set) in session.sets) {
                val rpe = set.rpe ?: continue
                if (!set.isCompleted || set.isWarmup || set.setType == SetType.WARMUP) continue
                sessionRpe += rpe
                ratedSets++
            }
            totalRpe += sessionRpe
            totalRatedSets += ratedSets
            if (ratedSets > 0 && sessionRpe / ratedSets >= 9.0) highRpeSessionCount++
        }
        val recentAvgRpe = if (totalRatedSets > 0) (totalRpe / totalRatedSets).toFloat() else null

        val deloadSuggested = !deloadModeActive && (
            (blockWeek >= 4 && sessionsInBlock >= 4) ||
                (recentAvgRpe != null && recentAvgRpe >= 9.0f && highRpeSessionCount >= 2)
            )

        val summaryText = when {
            deloadModeActive -> "Week $blockWeek · Deload active (~75% target load)"
            deloadSuggested && recentAvgRpe != null && recentAvgRpe >= 9.0f ->
                "Week $blockWeek · Avg RPE ${String.format(java.util.Locale.US, "%.1f", recentAvgRpe)} — Deload recommended"
            deloadSuggested ->
                "Week $blockWeek of block · Recovery deload recommended"
            else -> "Week $blockWeek · Accumulation (${sessionsInBlock} sessions)"
        }

        return MesocycleStatus(
            blockWeek = blockWeek,
            sessionsInBlock = sessionsInBlock,
            recentAvgRpe = recentAvgRpe,
            highRpeSessionCount = highRpeSessionCount,
            deloadSuggested = deloadSuggested,
            deloadModeActive = deloadModeActive,
            summaryText = summaryText
        )
    }
}
