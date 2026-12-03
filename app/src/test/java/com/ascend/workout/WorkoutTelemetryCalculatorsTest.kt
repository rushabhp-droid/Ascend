package com.ascend.workout

import com.ascend.workout.data.local.entity.ExerciseEntity
import com.ascend.workout.data.local.entity.RoutineExerciseEntity
import com.ascend.workout.data.local.entity.RoutineExerciseWithDetails
import com.ascend.workout.data.local.entity.RoutineTemplateEntity
import com.ascend.workout.data.local.entity.RoutineWithExercises
import com.ascend.workout.data.local.entity.WorkoutSessionEntity
import com.ascend.workout.data.local.entity.WorkoutSessionWithSets
import com.ascend.workout.data.local.entity.WorkoutSetEntity
import com.ascend.workout.data.local.entity.WorkoutSetWithExercise
import com.ascend.workout.domain.model.Equipment
import com.ascend.workout.domain.model.ExerciseTrackingType
import com.ascend.workout.domain.model.MuscleGroup
import com.ascend.workout.domain.model.SetType
import com.ascend.workout.domain.model.WeightUnit
import com.ascend.workout.domain.overload.OverloadAction
import com.ascend.workout.ui.viewmodel.WorkoutTelemetryCalculators
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class WorkoutTelemetryCalculatorsTest {

    private val bench = ExerciseEntity(
        id = 1L,
        name = "Barbell Bench Press",
        muscleGroup = MuscleGroup.CHEST,
        equipment = Equipment.BARBELL
    )

    private val squat = ExerciseEntity(
        id = 2L,
        name = "Back Squat",
        muscleGroup = MuscleGroup.QUADS,
        equipment = Equipment.BARBELL
    )

    private val pullup = ExerciseEntity(
        id = 3L,
        name = "Pull-Up",
        muscleGroup = MuscleGroup.BACK,
        equipment = Equipment.BODYWEIGHT
    )

    private val plank = ExerciseEntity(
        id = 4L,
        name = "Plank",
        muscleGroup = MuscleGroup.CORE,
        equipment = Equipment.BODYWEIGHT,
        trackingType = ExerciseTrackingType.TIMED
    )

    private val treadmill = ExerciseEntity(
        id = 5L,
        name = "Treadmill Run",
        muscleGroup = MuscleGroup.CARDIO,
        equipment = Equipment.OTHER,
        trackingType = ExerciseTrackingType.CARDIO
    )

    private fun makeSet(
        id: Long,
        sessionId: Long = 100L,
        exercise: ExerciseEntity = bench,
        exerciseOrder: Int = 0,
        setNumber: Int = 1,
        weightKg: Double = 80.0,
        reps: Int = 8,
        rpe: Float? = 8.0f,
        isWarmup: Boolean = false,
        setType: SetType = if (isWarmup) SetType.WARMUP else SetType.WORKING,
        isCompleted: Boolean = true,
        supersetGroup: Int? = null,
        durationSeconds: Int? = null,
        distanceMeters: Double? = null
    ) = WorkoutSetWithExercise(
        set = WorkoutSetEntity(
            id = id,
            sessionId = sessionId,
            exerciseId = exercise.id,
            exerciseOrder = exerciseOrder,
            setNumber = setNumber,
            weightKg = weightKg,
            reps = reps,
            rpe = rpe,
            isWarmup = isWarmup,
            isCompleted = isCompleted,
            setType = setType,
            supersetGroup = supersetGroup,
            durationSeconds = durationSeconds,
            distanceMeters = distanceMeters
        ),
        exercise = exercise
    )

    private fun makeRoutine(
        id: Long,
        name: String,
        splitTag: String = "Custom",
        items: List<Triple<ExerciseEntity, Int, Int?>> = emptyList(),
        repMin: Int = 8,
        repMax: Int = 12
    ): RoutineWithExercises {
        return RoutineWithExercises(
            routine = RoutineTemplateEntity(
                id = id,
                name = name,
                splitTag = splitTag,
                createdAt = id * 1000L,
                updatedAt = id * 1000L
            ),
            exercises = items.mapIndexed { index, (exercise, targetSets, supersetGroup) ->
                RoutineExerciseWithDetails(
                    routineExercise = RoutineExerciseEntity(
                        id = id * 100 + index,
                        routineId = id,
                        exerciseId = exercise.id,
                        orderIndex = index,
                        targetSets = targetSets,
                        targetRepMin = repMin,
                        targetRepMax = repMax,
                        supersetGroup = supersetGroup
                    ),
                    exercise = exercise
                )
            }
        )
    }

    private fun makeSession(
        id: Long,
        routineId: Long? = null,
        startedAt: Long = 1_750_000_000_000L,
        finishedAt: Long? = startedAt + 3_600_000L,
        totalVolumeKg: Double = 0.0,
        sets: List<WorkoutSetWithExercise> = emptyList()
    ) = WorkoutSessionWithSets(
        session = WorkoutSessionEntity(
            id = id,
            routineId = routineId,
            name = "Session $id",
            startedAt = startedAt,
            finishedAt = finishedAt,
            totalVolumeKg = totalVolumeKg
        ),
        sets = sets
    )

    // region buildActiveWorkoutUiState

    @Test
    fun `buildActiveWorkoutUiState returns null for null session`() {
        assertNull(WorkoutTelemetryCalculators.buildActiveWorkoutUiState(null))
    }

    @Test
    fun `buildActiveWorkoutUiState counts completed sets and excludes warmups from liveVolumeKg`() {
        val session = makeSession(
            id = 1L,
            finishedAt = null,
            sets = listOf(
                makeSet(id = 1L, setNumber = 1, weightKg = 60.0, reps = 10, isWarmup = true, isCompleted = true),
                makeSet(id = 2L, setNumber = 2, weightKg = 100.0, reps = 5, isWarmup = false, isCompleted = true),
                makeSet(id = 3L, setNumber = 3, weightKg = 80.0, reps = 8, isWarmup = false, setType = SetType.DROP_SET, isCompleted = true),
                makeSet(id = 4L, setNumber = 4, weightKg = 100.0, reps = 5, isWarmup = false, isCompleted = false)
            )
        )

        val state = WorkoutTelemetryCalculators.buildActiveWorkoutUiState(session)

        assertNotNull(state)
        assertEquals(4, state!!.totalSetCount)
        assertEquals(3, state.completedCount)
        assertEquals(100.0 * 5 + 80.0 * 8, state.liveVolumeKg, 0.001)
    }

    @Test
    fun `buildActiveWorkoutUiState groups and sorts by exerciseOrder and setNumber`() {
        val session = makeSession(
            id = 2L,
            finishedAt = null,
            sets = listOf(
                makeSet(id = 202L, exercise = squat, exerciseOrder = 1, setNumber = 2, weightKg = 120.0, reps = 5),
                makeSet(id = 103L, exercise = bench, exerciseOrder = 0, setNumber = 3, weightKg = 80.0, reps = 8),
                makeSet(id = 101L, exercise = bench, exerciseOrder = 0, setNumber = 1, weightKg = 70.0, reps = 8),
                makeSet(id = 201L, exercise = squat, exerciseOrder = 1, setNumber = 1, weightKg = 110.0, reps = 5),
                makeSet(id = 102L, exercise = bench, exerciseOrder = 0, setNumber = 2, weightKg = 80.0, reps = 8)
            )
        )

        val state = WorkoutTelemetryCalculators.buildActiveWorkoutUiState(session)!!

        assertEquals(listOf(0, 1), state.groups.map { it.order })
        assertEquals(bench.id, state.groups[0].exercise.id)
        assertEquals(101L, state.groups[0].firstSetId)
        assertEquals(listOf(1, 2, 3), state.groups[0].sets.map { it.set.setNumber })

        assertEquals(squat.id, state.groups[1].exercise.id)
        assertEquals(201L, state.groups[1].firstSetId)
        assertEquals(listOf(1, 2), state.groups[1].sets.map { it.set.setNumber })
    }

    @Test
    fun `buildActiveWorkoutUiState picks first positive working weight for activeWeightKg`() {
        val session = makeSession(
            id = 3L,
            finishedAt = null,
            sets = listOf(
                // Group 0: warmup has positive weight, first working has 0.0, second working has 85.0, third has 90.0
                makeSet(id = 1L, exercise = bench, exerciseOrder = 0, setNumber = 1, weightKg = 60.0, isWarmup = true),
                makeSet(id = 2L, exercise = bench, exerciseOrder = 0, setNumber = 2, weightKg = 0.0, isWarmup = false),
                makeSet(id = 3L, exercise = bench, exerciseOrder = 0, setNumber = 3, weightKg = 85.0, isWarmup = false),
                makeSet(id = 4L, exercise = bench, exerciseOrder = 0, setNumber = 4, weightKg = 90.0, isWarmup = false),
                // Group 1: no positive working weight, falls back to max set weight (40.0 from warmup)
                makeSet(id = 5L, exercise = squat, exerciseOrder = 1, setNumber = 1, weightKg = 40.0, isWarmup = true),
                makeSet(id = 6L, exercise = squat, exerciseOrder = 1, setNumber = 2, weightKg = 0.0, isWarmup = false),
                // Group 2: all zero weights -> 0.0
                makeSet(id = 7L, exercise = pullup, exerciseOrder = 2, setNumber = 1, weightKg = 0.0, isWarmup = false)
            )
        )

        val state = WorkoutTelemetryCalculators.buildActiveWorkoutUiState(session)!!

        assertEquals(85.0, state.groups[0].activeWeightKg, 0.001)
        assertEquals(40.0, state.groups[1].activeWeightKg, 0.001)
        assertEquals(0.0, state.groups[2].activeWeightKg, 0.001)
    }

    // endregion

    // region buildHomeTrainingTelemetry

    @Test
    fun `buildHomeTrainingTelemetry prioritizes weekday matching routine over rotation`() {
        val wednesday = LocalDate.of(2026, 12, 2) // DayOfWeek.WEDNESDAY (3)
        val zone = ZoneId.systemDefault()
        val push = makeRoutine(id = 1L, name = "Push")
        val pull = makeRoutine(id = 2L, name = "Pull")
        val wednesdayLegs = makeRoutine(id = 3L, name = "Wednesday Legs", splitTag = "Wed")

        val sessions = listOf(
            makeSession(
                id = 10L,
                routineId = 1L,
                startedAt = wednesday.minusDays(1).atTime(10, 0).atZone(zone).toInstant().toEpochMilli(),
                sets = listOf(makeSet(id = 101L, sessionId = 10L, isCompleted = true))
            )
        )

        val telemetry = WorkoutTelemetryCalculators.buildHomeTrainingTelemetry(
            sessions = sessions,
            today = wednesday,
            routineList = listOf(push, pull, wednesdayLegs),
            unit = WeightUnit.KG,
            weeklyGoal = 4
        )

        assertEquals(3L, telemetry.todayRoutineId)
    }

    @Test
    fun `buildHomeTrainingTelemetry advances rotation when no routine matches today weekday`() {
        val thursday = LocalDate.of(2026, 12, 3) // DayOfWeek.THURSDAY (4)
        val zone = ZoneId.systemDefault()
        val push = makeRoutine(id = 10L, name = "Push")
        val mondayUpper = makeRoutine(id = 11L, name = "Monday Upper")
        val pull = makeRoutine(id = 12L, name = "Pull")
        val legs = makeRoutine(id = 13L, name = "Legs")
        val routines = listOf(push, mondayUpper, pull, legs)

        // No prior routine-linked sessions -> starts at first non-weekday routine
        val initial = WorkoutTelemetryCalculators.buildHomeTrainingTelemetry(
            sessions = emptyList(),
            today = thursday,
            routineList = routines,
            unit = WeightUnit.KG,
            weeklyGoal = 4
        )
        assertEquals(10L, initial.todayRoutineId)

        // Most recent session is ad-hoc (routineId = null), preceded by Push (10L) -> advances to Pull (12L)
        val afterPushAndAdHoc = WorkoutTelemetryCalculators.buildHomeTrainingTelemetry(
            sessions = listOf(
                makeSession(
                    id = 202L,
                    routineId = null,
                    startedAt = thursday.atTime(9, 0).atZone(zone).toInstant().toEpochMilli(),
                    sets = listOf(makeSet(id = 2021L, sessionId = 202L, isCompleted = true))
                ),
                makeSession(
                    id = 201L,
                    routineId = 10L,
                    startedAt = thursday.minusDays(2).atTime(9, 0).atZone(zone).toInstant().toEpochMilli(),
                    sets = listOf(makeSet(id = 2011L, sessionId = 201L, isCompleted = true))
                )
            ),
            today = thursday,
            routineList = routines,
            unit = WeightUnit.KG,
            weeklyGoal = 4
        )
        assertEquals(12L, afterPushAndAdHoc.todayRoutineId)

        // Last session was final rotation item (Legs, 13L) -> wraps around to Push (10L)
        val wrapAround = WorkoutTelemetryCalculators.buildHomeTrainingTelemetry(
            sessions = listOf(
                makeSession(
                    id = 203L,
                    routineId = 13L,
                    startedAt = thursday.minusDays(1).atTime(9, 0).atZone(zone).toInstant().toEpochMilli(),
                    sets = listOf(makeSet(id = 2031L, sessionId = 203L, isCompleted = true))
                )
            ),
            today = thursday,
            routineList = routines,
            unit = WeightUnit.KG,
            weeklyGoal = 4
        )
        assertEquals(10L, wrapAround.todayRoutineId)

        // Completing Pull (12L) on Thursday keeps todayRoutineId at 12L same day and flips to Legs (13L) after midnight
        val yesterdayPush = makeSession(
            id = 204L,
            routineId = 10L,
            startedAt = thursday.minusDays(1).atTime(10, 0).atZone(zone).toInstant().toEpochMilli(),
            sets = listOf(makeSet(id = 2041L, sessionId = 204L, isCompleted = true))
        )
        val todayPullCompleted = makeSession(
            id = 205L,
            routineId = 12L,
            startedAt = thursday.atTime(22, 30).atZone(zone).toInstant().toEpochMilli(),
            sets = listOf(makeSet(id = 2051L, sessionId = 205L, isCompleted = true))
        )
        val sameDayAfterCompletion = WorkoutTelemetryCalculators.buildHomeTrainingTelemetry(
            sessions = listOf(todayPullCompleted, yesterdayPush),
            today = thursday,
            routineList = routines,
            unit = WeightUnit.KG,
            weeklyGoal = 4
        )
        assertEquals(12L, sameDayAfterCompletion.todayRoutineId)

        val nextDayAfterCompletion = WorkoutTelemetryCalculators.buildHomeTrainingTelemetry(
            sessions = listOf(todayPullCompleted, yesterdayPush),
            today = thursday.plusDays(1),
            routineList = routines,
            unit = WeightUnit.KG,
            weeklyGoal = 4
        )
        assertEquals(13L, nextDayAfterCompletion.todayRoutineId)

        // Finishing Pull (12L) today with 0 completed sets does not advance rotation even after midnight
        val todayPullEmpty = makeSession(
            id = 206L,
            routineId = 12L,
            startedAt = thursday.atTime(18, 0).atZone(zone).toInstant().toEpochMilli(),
            sets = listOf(makeSet(id = 2061L, sessionId = 206L, isCompleted = false))
        )
        val nextDayAfterEmpty = WorkoutTelemetryCalculators.buildHomeTrainingTelemetry(
            sessions = listOf(todayPullEmpty, yesterdayPush),
            today = thursday.plusDays(1),
            routineList = routines,
            unit = WeightUnit.KG,
            weeklyGoal = 4
        )
        assertEquals(12L, nextDayAfterEmpty.todayRoutineId)

        // Only weekday-scheduled routines (none matching Thursday) -> null
        val weekdayOnly = WorkoutTelemetryCalculators.buildHomeTrainingTelemetry(
            sessions = emptyList(),
            today = thursday,
            routineList = listOf(mondayUpper),
            unit = WeightUnit.KG,
            weeklyGoal = 4
        )
        assertNull(weekdayOnly.todayRoutineId)
    }

    @Test
    fun `buildHomeTrainingTelemetry counts working sets within current week`() {
        val thursday = LocalDate.of(2026, 12, 3) // Current week: Mon 2026-11-30 .. Thu 2026-12-03
        val monday = LocalDate.of(2026, 11, 30)
        val lastSunday = LocalDate.of(2026, 11, 29)
        val zone = ZoneId.systemDefault()

        val mondaySession = makeSession(
            id = 1L,
            startedAt = monday.atTime(10, 0).atZone(zone).toInstant().toEpochMilli(),
            totalVolumeKg = 1000.0,
            sets = listOf(
                makeSet(id = 1L, sessionId = 1L, setNumber = 1, isWarmup = true, isCompleted = true),
                makeSet(id = 2L, sessionId = 1L, setNumber = 2, isWarmup = false, setType = SetType.WORKING, isCompleted = true),
                makeSet(id = 3L, sessionId = 1L, setNumber = 3, isWarmup = false, setType = SetType.DROP_SET, isCompleted = true),
                makeSet(id = 4L, sessionId = 1L, setNumber = 4, isWarmup = false, setType = SetType.WORKING, isCompleted = false)
            )
        )
        val thursdaySession = makeSession(
            id = 2L,
            startedAt = thursday.atTime(8, 30).atZone(zone).toInstant().toEpochMilli(),
            totalVolumeKg = 800.0,
            sets = listOf(
                makeSet(id = 5L, sessionId = 2L, setNumber = 1, isWarmup = false, setType = SetType.WORKING, isCompleted = true),
                makeSet(id = 6L, sessionId = 2L, setNumber = 2, isWarmup = false, setType = SetType.FAILURE, isCompleted = true)
            )
        )
        val priorWeekSession = makeSession(
            id = 3L,
            startedAt = lastSunday.atTime(18, 0).atZone(zone).toInstant().toEpochMilli(),
            totalVolumeKg = 1500.0,
            sets = listOf(
                makeSet(id = 7L, sessionId = 3L, setNumber = 1, isWarmup = false, isCompleted = true),
                makeSet(id = 8L, sessionId = 3L, setNumber = 2, isWarmup = false, isCompleted = true)
            )
        )

        val telemetry = WorkoutTelemetryCalculators.buildHomeTrainingTelemetry(
            sessions = listOf(thursdaySession, mondaySession, priorWeekSession),
            today = thursday,
            routineList = emptyList(),
            unit = WeightUnit.KG,
            weeklyGoal = 3
        )

        assertEquals(2, telemetry.workoutsThisWeek)
        assertEquals(3, telemetry.weeklyGoal)
        assertEquals(4, telemetry.weeklyWorkingSets)
        assertEquals(1800.0, telemetry.weeklyVolumeKg, 0.001)
        assertEquals(8, telemetry.recentWeeklyVolumePoints.size)
        assertEquals(WeightUnit.KG, telemetry.unit)
    }

    // endregion

    // region hasUnsyncedRoutineStructure

    @Test
    fun `hasUnsyncedRoutineStructure returns false for null or ad-hoc or unmatched session`() {
        val routine = makeRoutine(
            id = 10L,
            name = "Push",
            items = listOf(Triple(bench, 3, null))
        )

        assertFalse(WorkoutTelemetryCalculators.hasUnsyncedRoutineStructure(null, listOf(routine)))

        val adHocSession = makeSession(
            id = 1L,
            routineId = null,
            sets = listOf(makeSet(id = 1L, exercise = bench, exerciseOrder = 0, setNumber = 1))
        )
        assertFalse(WorkoutTelemetryCalculators.hasUnsyncedRoutineStructure(adHocSession, listOf(routine)))

        val missingRoutineSession = makeSession(
            id = 2L,
            routineId = 999L,
            sets = listOf(makeSet(id = 2L, exercise = bench, exerciseOrder = 0, setNumber = 1))
        )
        assertFalse(WorkoutTelemetryCalculators.hasUnsyncedRoutineStructure(missingRoutineSession, listOf(routine)))
    }

    @Test
    fun `hasUnsyncedRoutineStructure returns false when session matches template ignoring warmups`() {
        val routine = makeRoutine(
            id = 10L,
            name = "Upper Superset",
            items = listOf(
                Triple(bench, 2, 1),
                Triple(pullup, 1, 1)
            )
        )

        val session = makeSession(
            id = 1L,
            routineId = 10L,
            sets = listOf(
                makeSet(id = 1L, exercise = bench, exerciseOrder = 0, setNumber = 1, isWarmup = true, supersetGroup = 1),
                makeSet(id = 2L, exercise = bench, exerciseOrder = 0, setNumber = 2, isWarmup = false, supersetGroup = 1),
                makeSet(id = 3L, exercise = bench, exerciseOrder = 0, setNumber = 3, isWarmup = false, supersetGroup = 1),
                makeSet(id = 4L, exercise = pullup, exerciseOrder = 1, setNumber = 1, isWarmup = false, supersetGroup = 1)
            )
        )

        assertFalse(WorkoutTelemetryCalculators.hasUnsyncedRoutineStructure(session, listOf(routine)))
    }

    @Test
    fun `hasUnsyncedRoutineStructure returns true when working set count order or supersetGroup diverges`() {
        val routine = makeRoutine(
            id = 10L,
            name = "Upper Superset",
            items = listOf(
                Triple(bench, 2, 1),
                Triple(pullup, 2, 1)
            )
        )

        // Diverging working set count (3 instead of 2 on bench)
        val extraSetSession = makeSession(
            id = 1L,
            routineId = 10L,
            sets = listOf(
                makeSet(id = 1L, exercise = bench, exerciseOrder = 0, setNumber = 1, supersetGroup = 1),
                makeSet(id = 2L, exercise = bench, exerciseOrder = 0, setNumber = 2, supersetGroup = 1),
                makeSet(id = 3L, exercise = bench, exerciseOrder = 0, setNumber = 3, supersetGroup = 1),
                makeSet(id = 4L, exercise = pullup, exerciseOrder = 1, setNumber = 1, supersetGroup = 1),
                makeSet(id = 5L, exercise = pullup, exerciseOrder = 1, setNumber = 2, supersetGroup = 1)
            )
        )
        assertTrue(WorkoutTelemetryCalculators.hasUnsyncedRoutineStructure(extraSetSession, listOf(routine)))

        // Diverging exercise order (pullup first, bench second)
        val reorderedSession = makeSession(
            id = 2L,
            routineId = 10L,
            sets = listOf(
                makeSet(id = 1L, exercise = pullup, exerciseOrder = 0, setNumber = 1, supersetGroup = 1),
                makeSet(id = 2L, exercise = pullup, exerciseOrder = 0, setNumber = 2, supersetGroup = 1),
                makeSet(id = 3L, exercise = bench, exerciseOrder = 1, setNumber = 1, supersetGroup = 1),
                makeSet(id = 4L, exercise = bench, exerciseOrder = 1, setNumber = 2, supersetGroup = 1)
            )
        )
        assertTrue(WorkoutTelemetryCalculators.hasUnsyncedRoutineStructure(reorderedSession, listOf(routine)))

        // Diverging supersetGroup (null instead of 1 on bench)
        val ungroupedSession = makeSession(
            id = 3L,
            routineId = 10L,
            sets = listOf(
                makeSet(id = 1L, exercise = bench, exerciseOrder = 0, setNumber = 1, supersetGroup = null),
                makeSet(id = 2L, exercise = bench, exerciseOrder = 0, setNumber = 2, supersetGroup = null),
                makeSet(id = 3L, exercise = pullup, exerciseOrder = 1, setNumber = 1, supersetGroup = 1),
                makeSet(id = 4L, exercise = pullup, exerciseOrder = 1, setNumber = 2, supersetGroup = 1)
            )
        )
        assertTrue(WorkoutTelemetryCalculators.hasUnsyncedRoutineStructure(ungroupedSession, listOf(routine)))
    }

    // endregion

    // region buildOverloadSuggestions

    @Test
    fun `buildOverloadSuggestions applies template rep targets when matched and falls back to 8 to 12 when unlinked`() {
        val routine = makeRoutine(
            id = 10L,
            name = "Strength Day",
            items = listOf(Triple(bench, 3, null)),
            repMin = 3,
            repMax = 5
        )
        val benchHistory = listOf(
            WorkoutSetEntity(
                sessionId = 1L,
                exerciseId = bench.id,
                exerciseOrder = 0,
                setNumber = 1,
                weightKg = 80.0,
                reps = 5,
                rpe = 8.0f,
                isCompleted = true
            )
        )
        val hints = mapOf(bench.id to benchHistory)

        // Matched routine uses 3..5 target -> 5 reps hits cap cleanly -> increase weight to 82.5 kg x 3
        val matchedSuggestions = WorkoutTelemetryCalculators.buildOverloadSuggestions(
            routineId = 10L,
            seenExercises = listOf(bench),
            hints = hints,
            routineList = listOf(routine),
            unit = WeightUnit.KG,
            deloadActive = false
        )
        val matched = matchedSuggestions[bench.id]
        assertNotNull(matched)
        assertEquals(OverloadAction.INCREASE_WEIGHT, matched!!.action)
        assertEquals(82.5, matched.suggestedWeightKg, 0.01)
        assertEquals(3, matched.suggestedReps)

        // Unlinked session (routineId = null) falls back to 8..12 -> 5 reps is below 12 -> increase reps to 6
        val unlinkedSuggestions = WorkoutTelemetryCalculators.buildOverloadSuggestions(
            routineId = null,
            seenExercises = listOf(bench),
            hints = hints,
            routineList = listOf(routine),
            unit = WeightUnit.KG,
            deloadActive = false
        )
        val unlinked = unlinkedSuggestions[bench.id]
        assertNotNull(unlinked)
        assertEquals(OverloadAction.INCREASE_REPS, unlinked!!.action)
        assertEquals(80.0, unlinked.suggestedWeightKg, 0.01)
        assertEquals(6, unlinked.suggestedReps)
    }

    @Test
    fun `buildOverloadSuggestions skips exercises without history or non-WEIGHT_REPS tracking`() {
        val hints = mapOf(
            bench.id to listOf(
                WorkoutSetEntity(
                    sessionId = 1L,
                    exerciseId = bench.id,
                    exerciseOrder = 0,
                    setNumber = 1,
                    weightKg = 80.0,
                    reps = 10,
                    rpe = 8.0f,
                    isCompleted = true
                )
            ),
            squat.id to emptyList(),
            plank.id to listOf(
                WorkoutSetEntity(
                    sessionId = 1L,
                    exerciseId = plank.id,
                    exerciseOrder = 1,
                    setNumber = 1,
                    durationSeconds = 60,
                    isCompleted = true
                )
            ),
            treadmill.id to listOf(
                WorkoutSetEntity(
                    sessionId = 1L,
                    exerciseId = treadmill.id,
                    exerciseOrder = 2,
                    setNumber = 1,
                    durationSeconds = 1200,
                    distanceMeters = 3000.0,
                    isCompleted = true
                )
            )
        )

        val suggestions = WorkoutTelemetryCalculators.buildOverloadSuggestions(
            routineId = null,
            seenExercises = listOf(bench, squat, pullup, plank, treadmill),
            hints = hints,
            routineList = emptyList(),
            unit = WeightUnit.KG,
            deloadActive = false
        )

        assertEquals(setOf(bench.id), suggestions.keys)
    }

    @Test
    fun `buildOverloadSuggestions respects deloadActive`() {
        val hints = mapOf(
            bench.id to listOf(
                WorkoutSetEntity(
                    sessionId = 1L,
                    exerciseId = bench.id,
                    exerciseOrder = 0,
                    setNumber = 1,
                    weightKg = 100.0,
                    reps = 10,
                    rpe = 8.5f,
                    isCompleted = true
                )
            )
        )

        val suggestions = WorkoutTelemetryCalculators.buildOverloadSuggestions(
            routineId = null,
            seenExercises = listOf(bench),
            hints = hints,
            routineList = emptyList(),
            unit = WeightUnit.KG,
            deloadActive = true
        )

        val deload = suggestions[bench.id]
        assertNotNull(deload)
        assertEquals(OverloadAction.HOLD_CONSOLIDATE, deload!!.action)
        assertEquals(75.0, deload.suggestedWeightKg, 0.01)
        assertEquals(7, deload.suggestedReps)
    }

    // endregion
}
