package com.ascend.workout

import com.ascend.workout.data.local.entity.BodyMetricEntity
import com.ascend.workout.data.local.entity.ExerciseEntity
import com.ascend.workout.data.local.entity.WorkoutSessionEntity
import com.ascend.workout.data.local.entity.WorkoutSessionWithSets
import com.ascend.workout.data.local.entity.WorkoutSetEntity
import com.ascend.workout.data.local.entity.WorkoutSetWithExercise
import com.ascend.workout.data.preferences.PhysiqueProfile
import com.ascend.workout.domain.model.BiologicalSex
import com.ascend.workout.domain.model.Equipment
import com.ascend.workout.domain.model.MuscleGroup
import com.ascend.workout.domain.model.SetType
import com.ascend.workout.domain.model.WeightUnit
import com.ascend.workout.domain.util.WorkoutMath
import com.ascend.workout.ui.viewmodel.MuscleWeeklySetCount
import com.ascend.workout.ui.viewmodel.ProgressCalculators
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

class ProgressCalculatorsTest {
    private val bench = ExerciseEntity(
        id = 1L,
        name = "Barbell Bench Press",
        muscleGroup = MuscleGroup.CHEST,
        equipment = Equipment.BARBELL
    )
    private val row = ExerciseEntity(
        id = 2L,
        name = "Barbell Row",
        muscleGroup = MuscleGroup.BACK,
        equipment = Equipment.BARBELL
    )
    private val squat = ExerciseEntity(
        id = 3L,
        name = "Back Squat",
        muscleGroup = MuscleGroup.QUADS,
        equipment = Equipment.BARBELL
    )

    private fun makeSetWithExercise(
        id: Long,
        sessionId: Long,
        exercise: ExerciseEntity = bench,
        weightKg: Double = 80.0,
        reps: Int = 8,
        rpe: Float? = null,
        isWarmup: Boolean = false,
        setType: SetType = SetType.WORKING,
        isCompleted: Boolean = true,
        completedAt: Long? = null,
        isPr: Boolean = false,
        isRepPr: Boolean = false,
        isVolumePr: Boolean = false
    ): WorkoutSetWithExercise {
        return WorkoutSetWithExercise(
            set = WorkoutSetEntity(
                id = id,
                sessionId = sessionId,
                exerciseId = exercise.id,
                exerciseOrder = 0,
                setNumber = id.toInt(),
                weightKg = weightKg,
                reps = reps,
                rpe = rpe,
                isWarmup = isWarmup,
                isCompleted = isCompleted,
                completedAt = completedAt,
                isPr = isPr,
                setType = setType,
                isRepPr = isRepPr,
                isVolumePr = isVolumePr
            ),
            exercise = exercise
        )
    }

    private fun makeSession(
        id: Long,
        startedAt: Long,
        finishedAt: Long? = startedAt + 3_600_000L,
        totalVolumeKg: Double = 1000.0,
        sets: List<WorkoutSetWithExercise> = emptyList()
    ): WorkoutSessionWithSets {
        return WorkoutSessionWithSets(
            session = WorkoutSessionEntity(
                id = id,
                name = "Session $id",
                startedAt = startedAt,
                finishedAt = finishedAt,
                totalVolumeKg = totalVolumeKg
            ),
            sets = sets
        )
    }

    // --- buildSessionHistoryItems ---

    @Test
    fun `buildSessionHistoryItems counts completedSets and PRs via hasAnyPr`() {
        val now = System.currentTimeMillis()
        val session = makeSession(
            id = 1L,
            startedAt = now - 3_600_000L,
            finishedAt = now,
            sets = listOf(
                makeSetWithExercise(1L, 1L, isCompleted = true, isPr = true),
                makeSetWithExercise(2L, 1L, isCompleted = true, isRepPr = true),
                makeSetWithExercise(3L, 1L, isCompleted = true, isVolumePr = true),
                // Multiple PR flags on one set still count as 1 PR set via hasAnyPr
                makeSetWithExercise(4L, 1L, isCompleted = true, isPr = true, isRepPr = true, isVolumePr = true),
                // Completed without PR
                makeSetWithExercise(5L, 1L, isCompleted = true),
                // Incomplete set with no PR
                makeSetWithExercise(6L, 1L, isCompleted = false)
            )
        )

        val items = ProgressCalculators.buildSessionHistoryItems(listOf(session))

        assertEquals(1, items.size)
        val item = items.single()
        assertEquals(session, item.sessionWithSets)
        assertEquals(5, item.completedSets)
        assertEquals(4, item.prCount)
        assertEquals(3600L, item.durationSeconds)
    }

    @Test
    fun `buildSessionHistoryItems clamps durationSeconds to non-negative values`() {
        val base = 1_750_000_000_000L
        val normalSession = makeSession(id = 1L, startedAt = base, finishedAt = base + 2_700_000L)
        val activeSession = makeSession(id = 2L, startedAt = base, finishedAt = null)
        val invertedSession = makeSession(id = 3L, startedAt = base + 10_000L, finishedAt = base)

        val items = ProgressCalculators.buildSessionHistoryItems(
            listOf(normalSession, activeSession, invertedSession)
        )

        assertEquals(3, items.size)
        assertEquals(2700L, items[0].durationSeconds)
        assertEquals(0L, items[1].durationSeconds)
        assertEquals(0L, items[2].durationSeconds)
    }

    @Test
    fun `buildSessionHistoryItems returns empty list for empty input`() {
        assertEquals(emptyList<Any>(), ProgressCalculators.buildSessionHistoryItems(emptyList()))
    }

    // --- buildBodyStatsSummary ---

    @Test
    fun `buildBodyStatsSummary falls back to profile weight when metrics empty or unweighted`() {
        val profile = PhysiqueProfile(
            weightKg = 78.0,
            heightCm = 182.0,
            age = 27,
            biologicalSex = BiologicalSex.MALE
        )

        val emptyResult = ProgressCalculators.buildBodyStatsSummary(emptyList(), profile)
        assertEquals(78.0, emptyResult.startingWeightKg!!, 0.001)
        assertEquals(78.0, emptyResult.currentWeightKg!!, 0.001)
        assertNull(emptyResult.weightDeltaKg)
        assertEquals(182.0, emptyResult.heightCm!!, 0.001)
        assertNotNull(emptyResult.bmi)
        assertEquals(23.55, emptyResult.bmi!!, 0.05)
        assertEquals("Normal", emptyResult.bmiCategory)
        assertEquals(1788, emptyResult.estimatedBmrKcal)

        // Metrics without weightKg should also fall back to profile.weightKg
        val unweightedMetrics = listOf(
            BodyMetricEntity(id = 1L, recordedAt = 1_000L, weightKg = null, waistCm = 80.0),
            BodyMetricEntity(id = 2L, recordedAt = 2_000L, weightKg = null, bodyFatPercent = 14.5f)
        )
        val unweightedResult = ProgressCalculators.buildBodyStatsSummary(unweightedMetrics, profile)
        assertEquals(78.0, unweightedResult.startingWeightKg!!, 0.001)
        assertEquals(78.0, unweightedResult.currentWeightKg!!, 0.001)
        assertNull(unweightedResult.weightDeltaKg)
    }

    @Test
    fun `buildBodyStatsSummary requires at least two weighted entries for weightDeltaKg`() {
        val profile = PhysiqueProfile(
            weightKg = 80.0,
            heightCm = 175.0,
            age = 30,
            biologicalSex = BiologicalSex.FEMALE
        )

        val singleWeighted = listOf(
            BodyMetricEntity(id = 1L, recordedAt = 1_000L, weightKg = 65.0),
            BodyMetricEntity(id = 2L, recordedAt = 2_000L, weightKg = null, waistCm = 70.0)
        )
        val singleResult = ProgressCalculators.buildBodyStatsSummary(singleWeighted, profile)
        assertEquals(65.0, singleResult.startingWeightKg!!, 0.001)
        assertEquals(65.0, singleResult.currentWeightKg!!, 0.001)
        assertNull(singleResult.weightDeltaKg)

        // Unsorted weighted entries should be ordered by recordedAt
        val multiWeighted = listOf(
            BodyMetricEntity(id = 3L, recordedAt = 3_000L, weightKg = 63.5),
            BodyMetricEntity(id = 1L, recordedAt = 1_000L, weightKg = 66.0),
            BodyMetricEntity(id = 2L, recordedAt = 2_000L, weightKg = 64.5),
            BodyMetricEntity(id = 4L, recordedAt = 4_000L, weightKg = null, waistCm = 68.0)
        )
        val multiResult = ProgressCalculators.buildBodyStatsSummary(multiWeighted, profile)
        assertEquals(66.0, multiResult.startingWeightKg!!, 0.001)
        assertEquals(63.5, multiResult.currentWeightKg!!, 0.001)
        assertEquals(-2.5, multiResult.weightDeltaKg!!, 0.001)
        // BMR for 63.5 kg, 175 cm, age 30, FEMALE: 10*63.5 + 6.25*175 - 5*30 - 161 = 1417.75 -> 1418
        assertEquals(1418, multiResult.estimatedBmrKcal)
        assertEquals("Normal", multiResult.bmiCategory)
    }

    @Test
    fun `buildBodyStatsSummary returns null bmi and bmr when profile missing height or age`() {
        val sparseProfile = PhysiqueProfile(weightKg = null, heightCm = null, age = null)
        val result = ProgressCalculators.buildBodyStatsSummary(emptyList(), sparseProfile)
        assertNull(result.startingWeightKg)
        assertNull(result.currentWeightKg)
        assertNull(result.weightDeltaKg)
        assertNull(result.bmi)
        assertNull(result.bmiCategory)
        assertNull(result.estimatedBmrKcal)
    }

    // --- buildExerciseStats ---

    @Test
    fun `buildExerciseStats ignores warmup and zero-rep sets and keeps best metrics`() {
        val t1 = 1_750_000_000_000L
        val t2 = t1 + DAY_MS
        val sets = listOf(
            // Ignored: legacy warmup flag
            WorkoutSetEntity(
                id = 1L, sessionId = 10L, exerciseId = 1L, exerciseOrder = 0, setNumber = 1,
                weightKg = 140.0, reps = 5, isWarmup = true, completedAt = t1
            ),
            // Ignored: SetType.WARMUP
            WorkoutSetEntity(
                id = 2L, sessionId = 10L, exerciseId = 1L, exerciseOrder = 0, setNumber = 2,
                weightKg = 130.0, reps = 5, setType = SetType.WARMUP, completedAt = t1
            ),
            // Ignored: zero reps
            WorkoutSetEntity(
                id = 3L, sessionId = 10L, exerciseId = 1L, exerciseOrder = 0, setNumber = 3,
                weightKg = 150.0, reps = 0, setType = SetType.WORKING, completedAt = t1
            ),
            // Ignored: zero load on non-bodyweight equipment
            WorkoutSetEntity(
                id = 4L, sessionId = 10L, exerciseId = 1L, exerciseOrder = 0, setNumber = 4,
                weightKg = 0.0, reps = 10, setType = SetType.WORKING, completedAt = t1
            ),
            // Valid set 1 in session 10: 100 kg x 5 -> 1RM = 116.67
            WorkoutSetEntity(
                id = 5L, sessionId = 10L, exerciseId = 1L, exerciseOrder = 0, setNumber = 5,
                weightKg = 100.0, reps = 5, setType = SetType.WORKING, completedAt = t1
            ),
            // Valid set 2 in session 10 (peak for session 10): 110 kg x 5 -> 1RM = 128.33
            WorkoutSetEntity(
                id = 6L, sessionId = 10L, exerciseId = 1L, exerciseOrder = 0, setNumber = 6,
                weightKg = 110.0, reps = 5, setType = SetType.WORKING, completedAt = t1 + 60_000L
            ),
            // Valid drop set in session 11: 90 kg x 10 -> 1RM = 120.0
            WorkoutSetEntity(
                id = 7L, sessionId = 11L, exerciseId = 1L, exerciseOrder = 0, setNumber = 7,
                weightKg = 90.0, reps = 10, setType = SetType.DROP_SET, completedAt = t2
            )
        )

        val stats = ProgressCalculators.buildExerciseStats(
            sets = sets,
            equipment = Equipment.BARBELL,
            unit = WeightUnit.KG,
            currentBwKg = 80.0
        )

        assertEquals(3, stats.totalCompletedSets)
        assertEquals(110.0, stats.bestWeightKg, 0.001)
        assertEquals(WorkoutMath.estimatedOneRepMaxKg(110.0, 5), stats.bestEstimated1RmKg, 0.001)
        assertEquals(2, stats.trendPoints.size)
        assertEquals(WorkoutMath.estimatedOneRepMaxKg(110.0, 5), stats.trendPoints[0].value, 0.001)
        assertEquals(WorkoutMath.estimatedOneRepMaxKg(90.0, 10), stats.trendPoints[1].value, 0.001)
    }

    @Test
    fun `buildExerciseStats applies bodyweight effectiveLoadKg for Equipment BODYWEIGHT`() {
        val timestamp = 1_750_000_000_000L
        val sets = listOf(
            // Unweighted pull-up -> effective load = 75.0 kg
            WorkoutSetEntity(
                id = 1L, sessionId = 1L, exerciseId = 1L, exerciseOrder = 0, setNumber = 1,
                weightKg = 0.0, reps = 10, completedAt = timestamp
            ),
            // Weighted pull-up (+15 kg) -> effective load = 90.0 kg
            WorkoutSetEntity(
                id = 2L, sessionId = 2L, exerciseId = 1L, exerciseOrder = 0, setNumber = 1,
                weightKg = 15.0, reps = 5, completedAt = timestamp + DAY_MS
            )
        )

        val stats = ProgressCalculators.buildExerciseStats(
            sets = sets,
            equipment = Equipment.BODYWEIGHT,
            unit = WeightUnit.KG,
            currentBwKg = 75.0
        )

        assertEquals(2, stats.totalCompletedSets)
        assertEquals(90.0, stats.bestWeightKg, 0.001)
        val expectedSession1Rm = WorkoutMath.estimatedOneRepMaxKg(75.0, 10)
        val expectedSession2Rm = WorkoutMath.estimatedOneRepMaxKg(90.0, 5)
        assertEquals(maxOf(expectedSession1Rm, expectedSession2Rm), stats.bestEstimated1RmKg, 0.001)
        assertEquals(expectedSession1Rm, stats.trendPoints[0].value, 0.001)
        assertEquals(expectedSession2Rm, stats.trendPoints[1].value, 0.001)
    }

    @Test
    fun `buildExerciseStats caps trendPoints at 12 sessions and converts to LBS`() {
        val zone = ZoneId.systemDefault()
        val fmt = DateTimeFormatter.ofPattern("MM/dd", Locale.US)
        val baseTime = 1_750_000_000_000L

        val sets = (1..15).map { idx ->
            WorkoutSetEntity(
                id = idx.toLong(),
                sessionId = idx.toLong(),
                exerciseId = 1L,
                exerciseOrder = 0,
                setNumber = 1,
                weightKg = 60.0 + idx * 2.5,
                reps = 5,
                completedAt = baseTime + idx * DAY_MS
            )
        }

        val stats = ProgressCalculators.buildExerciseStats(
            sets = sets,
            equipment = Equipment.BARBELL,
            unit = WeightUnit.LBS,
            currentBwKg = null
        )

        assertEquals(15, stats.totalCompletedSets)
        // Canonical best metrics stay in kg
        assertEquals(60.0 + 15 * 2.5, stats.bestWeightKg, 0.001)
        assertEquals(12, stats.trendPoints.size)

        // Trend points cover sessions 4..15 converted to LBS
        val firstKeptTimestamp = baseTime + 4 * DAY_MS
        val expectedFirstLabel = Instant.ofEpochMilli(firstKeptTimestamp).atZone(zone).toLocalDate().format(fmt)
        val expectedFirstLbs = WorkoutMath.toDisplayWeight(
            WorkoutMath.estimatedOneRepMaxKg(60.0 + 4 * 2.5, 5),
            WeightUnit.LBS
        )
        assertEquals(expectedFirstLabel, stats.trendPoints.first().label)
        assertEquals(expectedFirstLbs, stats.trendPoints.first().value, 0.01)

        val lastKeptTimestamp = baseTime + 15 * DAY_MS
        val expectedLastLabel = Instant.ofEpochMilli(lastKeptTimestamp).atZone(zone).toLocalDate().format(fmt)
        val expectedLastLbs = WorkoutMath.toDisplayWeight(
            WorkoutMath.estimatedOneRepMaxKg(60.0 + 15 * 2.5, 5),
            WeightUnit.LBS
        )
        assertEquals(expectedLastLabel, stats.trendPoints.last().label)
        assertEquals(expectedLastLbs, stats.trendPoints.last().value, 0.01)
    }

    // --- buildProgressOverview ---

    @Test
    fun `buildProgressOverview tallies PR types and last-7-day hard sets by MuscleGroup`() {
        val now = System.currentTimeMillis()
        val recentTwoDaysAgo = now - 2L * DAY_MS
        val recentFiveDaysAgo = now - 5L * DAY_MS
        val oldEightDaysAgo = now - 8L * DAY_MS

        val recentSessionA = makeSession(
            id = 1L,
            startedAt = recentTwoDaysAgo,
            finishedAt = recentTwoDaysAgo + 3_000_000L,
            totalVolumeKg = 2400.0,
            sets = listOf(
                // Counts as 1RM PR, Rep PR, and 1 CHEST hard set
                makeSetWithExercise(1L, 1L, bench, isCompleted = true, isPr = true, isRepPr = true),
                // Counts as Volume PR and 1 CHEST hard set
                makeSetWithExercise(2L, 1L, bench, isCompleted = true, isVolumePr = true, setType = SetType.FAILURE),
                // Warmup via flag -> excluded from hard sets
                makeSetWithExercise(3L, 1L, bench, isCompleted = true, isWarmup = true),
                // Warmup via SetType -> excluded from hard sets
                makeSetWithExercise(4L, 1L, bench, isCompleted = true, setType = SetType.WARMUP),
                // Incomplete -> excluded from hard sets
                makeSetWithExercise(5L, 1L, bench, isCompleted = false),
                // Drop set completed -> counts as 1 BACK hard set
                makeSetWithExercise(6L, 1L, row, isCompleted = true, setType = SetType.DROP_SET)
            )
        )

        // Session with finishedAt == null uses startedAt for the 7-day window
        val recentSessionB = makeSession(
            id = 2L,
            startedAt = recentFiveDaysAgo,
            finishedAt = null,
            totalVolumeKg = 1600.0,
            sets = listOf(
                makeSetWithExercise(7L, 2L, squat, isCompleted = true, isPr = true),
                makeSetWithExercise(8L, 2L, squat, isCompleted = true),
                makeSetWithExercise(9L, 2L, squat, isCompleted = true),
                makeSetWithExercise(10L, 2L, row, isCompleted = true)
            )
        )

        // Older than 7 days: contributes to totals & PRs, excluded from weeklyHardSetsByMuscle
        val olderSession = makeSession(
            id = 3L,
            startedAt = oldEightDaysAgo,
            finishedAt = oldEightDaysAgo + 3_600_000L,
            totalVolumeKg = 3000.0,
            sets = listOf(
                makeSetWithExercise(11L, 3L, bench, isCompleted = true, isRepPr = true, isVolumePr = true),
                makeSetWithExercise(12L, 3L, squat, isCompleted = true)
            )
        )

        val overview = ProgressCalculators.buildProgressOverview(
            sessions = listOf(recentSessionA, recentSessionB, olderSession),
            unit = WeightUnit.KG,
            blockStartMillis = now - 14L * DAY_MS,
            deloadModeActive = false,
            weeklyGoal = 3
        )

        assertEquals(3, overview.totalWorkouts)
        assertEquals(7000.0, overview.totalVolumeKg, 0.001)
        assertEquals(2, overview.oneRmPrs) // sets 1, 7
        assertEquals(2, overview.repPrs)   // sets 1, 11
        assertEquals(2, overview.volumePrs) // sets 2, 11
        assertEquals(4, overview.totalPrs) // sets 1, 2, 7, 11

        // QUADS: 3, CHEST: 2, BACK: 2 (sorted descending by setCount)
        assertEquals(3, overview.weeklyHardSetsByMuscle.size)
        assertEquals(MuscleWeeklySetCount(MuscleGroup.QUADS, 3), overview.weeklyHardSetsByMuscle[0])
        assertTrue(
            overview.weeklyHardSetsByMuscle.drop(1).toSet() == setOf(
                MuscleWeeklySetCount(MuscleGroup.CHEST, 2),
                MuscleWeeklySetCount(MuscleGroup.BACK, 2)
            )
        )
    }

    @Test
    fun `buildProgressOverview limits weeklyVolumePoints to 8 weeks and converts to LBS`() {
        val zone = ZoneId.systemDefault()
        val weekFmt = DateTimeFormatter.ofPattern("MMM d", Locale.US)
        val currentMonday = LocalDate.now(zone).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

        // Create 10 weekly buckets (9 weeks ago .. current week), with 2 sessions in the current week
        val sessions = (9 downTo 0).flatMap { weeksAgo ->
            val mondayDate = currentMonday.minusWeeks(weeksAgo.toLong())
            val mondayNoonMillis = mondayDate.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
            if (weeksAgo == 0) {
                listOf(
                    makeSession(id = 100L, startedAt = mondayNoonMillis, totalVolumeKg = 500.0),
                    makeSession(id = 101L, startedAt = mondayNoonMillis + DAY_MS, totalVolumeKg = 750.0)
                )
            } else {
                val vol = (10 - weeksAgo) * 1000.0
                listOf(makeSession(id = (10 - weeksAgo).toLong(), startedAt = mondayNoonMillis, totalVolumeKg = vol))
            }
        }

        val overview = ProgressCalculators.buildProgressOverview(
            sessions = sessions,
            unit = WeightUnit.LBS,
            blockStartMillis = currentMonday.minusWeeks(2).atStartOfDay(zone).toInstant().toEpochMilli(),
            deloadModeActive = false,
            weeklyGoal = 4
        )

        assertEquals(8, overview.weeklyVolumePoints.size)

        // Oldest 2 weeks (9 and 8 weeks ago) are dropped; first kept week is 7 weeks ago (vol = 3000 kg)
        val firstKeptMonday = currentMonday.minusWeeks(7)
        assertEquals(firstKeptMonday.format(weekFmt), overview.weeklyVolumePoints.first().label)
        assertEquals(WorkoutMath.toDisplayWeight(3000.0, WeightUnit.LBS), overview.weeklyVolumePoints.first().value, 0.01)

        // Current week sums both sessions (500 + 750 = 1250 kg)
        assertEquals(currentMonday.format(weekFmt), overview.weeklyVolumePoints.last().label)
        assertEquals(WorkoutMath.toDisplayWeight(1250.0, WeightUnit.LBS), overview.weeklyVolumePoints.last().value, 0.01)

        // Consistency & mesocycle fields are populated
        assertEquals(4, overview.consistency.weeklyGoal)
        assertEquals(2, overview.consistency.workoutsThisWeek)
        assertTrue(overview.muscleReadiness.isNotEmpty())
    }

    private companion object {
        const val DAY_MS = 24L * 3600L * 1000L
    }
}
