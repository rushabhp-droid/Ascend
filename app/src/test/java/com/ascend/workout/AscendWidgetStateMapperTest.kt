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
import com.ascend.workout.domain.model.WeightUnit
import com.ascend.workout.widget.AscendWidgetStateMapper
import com.ascend.workout.widget.WidgetDisplayMode
import com.ascend.workout.widget.WidgetMetricItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class AscendWidgetStateMapperTest {

    private val utcZone: ZoneId = ZoneId.of("UTC")
    private val thursday: LocalDate = LocalDate.of(2026, 12, 3)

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
    private val row = ExerciseEntity(
        id = 3L,
        name = "Barbell Row",
        muscleGroup = MuscleGroup.BACK,
        equipment = Equipment.BARBELL
    )
    private val curl = ExerciseEntity(
        id = 4L,
        name = "Dumbbell Curl",
        muscleGroup = MuscleGroup.BICEPS,
        equipment = Equipment.DUMBBELL
    )
    private val pullUp = ExerciseEntity(
        id = 5L,
        name = "Pull-Up",
        muscleGroup = MuscleGroup.BACK,
        equipment = Equipment.BODYWEIGHT
    )
    private val facePull = ExerciseEntity(
        id = 6L,
        name = "Face Pull",
        muscleGroup = MuscleGroup.SHOULDERS,
        equipment = Equipment.CABLE
    )
    private val plank = ExerciseEntity(
        id = 7L,
        name = "Plank",
        muscleGroup = MuscleGroup.CORE,
        equipment = Equipment.BODYWEIGHT,
        trackingType = ExerciseTrackingType.TIMED
    )
    private val treadmill = ExerciseEntity(
        id = 8L,
        name = "Treadmill Run",
        muscleGroup = MuscleGroup.CARDIO,
        equipment = Equipment.OTHER,
        trackingType = ExerciseTrackingType.CARDIO
    )

    private fun makeSet(
        id: Long,
        sessionId: Long,
        exercise: ExerciseEntity,
        exerciseOrder: Int,
        setNumber: Int,
        weightKg: Double = 80.0,
        reps: Int = 8,
        isCompleted: Boolean = true,
        isPr: Boolean = false,
        isRepPr: Boolean = false,
        isVolumePr: Boolean = false,
        durationSeconds: Int? = null
    ) = WorkoutSetWithExercise(
        set = WorkoutSetEntity(
            id = id,
            sessionId = sessionId,
            exerciseId = exercise.id,
            exerciseOrder = exerciseOrder,
            setNumber = setNumber,
            weightKg = weightKg,
            reps = reps,
            isCompleted = isCompleted,
            isPr = isPr,
            isRepPr = isRepPr,
            isVolumePr = isVolumePr,
            durationSeconds = durationSeconds
        ),
        exercise = exercise
    )

    private fun makeRoutine(
        id: Long,
        name: String,
        splitTag: String,
        exercises: List<Pair<Int, ExerciseEntity>>
    ): RoutineWithExercises {
        val template = RoutineTemplateEntity(
            id = id,
            name = name,
            splitTag = splitTag,
            createdAt = id * 100L,
            updatedAt = id * 100L
        )
        return RoutineWithExercises(
            routine = template,
            exercises = exercises.mapIndexed { idx, (orderIndex, exercise) ->
                RoutineExerciseWithDetails(
                    routineExercise = RoutineExerciseEntity(
                        id = id * 100 + idx,
                        routineId = id,
                        exerciseId = exercise.id,
                        orderIndex = orderIndex
                    ),
                    exercise = exercise
                )
            }
        )
    }

    @Test
    fun `locked mode hides active completed and routine session data`() {
        val activeSession = WorkoutSessionWithSets(
            session = WorkoutSessionEntity(id = 10L, name = "Secret Heavy Push", startedAt = 1_000L),
            sets = listOf(makeSet(1L, 10L, bench, exerciseOrder = 0, setNumber = 1, isCompleted = false))
        )
        val routine = makeRoutine(1L, "Private Upper", "Upper", listOf(0 to bench))

        val snapshot = AscendWidgetStateMapper.buildSnapshot(
            active = activeSession,
            routines = listOf(routine),
            completedSessions = emptyList(),
            unit = WeightUnit.KG,
            isLocked = true,
            today = thursday,
            zoneId = utcZone
        )

        assertEquals(WidgetDisplayMode.LOCKED, snapshot.mode)
        assertEquals("APP LOCKED", snapshot.eyebrow)
        assertEquals("Ascend Locked", snapshot.title)
        assertEquals("Unlock app to view workouts", snapshot.subtitle)
        assertNull(snapshot.detailLine)
        assertNull(snapshot.routineId)
        assertFalse(snapshot.hasPendingSet)
        assertTrue(snapshot.metrics.isEmpty())
    }

    @Test
    fun `active mode shows live workout progress next pending set target and exercise preview`() {
        val activeSession = WorkoutSessionWithSets(
            session = WorkoutSessionEntity(id = 20L, name = "Upper Strength", startedAt = 1_000L),
            sets = listOf(
                makeSet(1L, 20L, bench, exerciseOrder = 0, setNumber = 1, weightKg = 80.0, reps = 8, isCompleted = true),
                makeSet(2L, 20L, bench, exerciseOrder = 0, setNumber = 2, weightKg = 80.0, reps = 8, isCompleted = false),
                makeSet(3L, 20L, squat, exerciseOrder = 1, setNumber = 1, weightKg = 100.0, reps = 5, isCompleted = false),
                makeSet(4L, 20L, row, exerciseOrder = 2, setNumber = 1, weightKg = 70.0, reps = 10, isCompleted = false),
                makeSet(5L, 20L, curl, exerciseOrder = 3, setNumber = 1, weightKg = 15.0, reps = 12, isCompleted = false)
            )
        )

        val snapshot = AscendWidgetStateMapper.buildSnapshot(
            active = activeSession,
            routines = emptyList(),
            completedSessions = emptyList(),
            unit = WeightUnit.KG,
            isLocked = false,
            today = thursday,
            zoneId = utcZone
        )

        assertEquals(WidgetDisplayMode.ACTIVE, snapshot.mode)
        assertEquals("TODAY · LIVE WORKOUT", snapshot.eyebrow)
        assertEquals("Upper Strength", snapshot.title)
        assertEquals("1/5 · Next: Barbell Bench Press (80 kg × 8)", snapshot.subtitle)
        assertEquals("Barbell Bench Press • Back Squat • Barbell Row (+1)", snapshot.detailLine)
        assertNull(snapshot.routineId)
        assertTrue(snapshot.hasPendingSet)
    }

    @Test
    fun `active mode shows ready to finish when all sets are completed and formats timed cardio and lbs targets`() {
        val finishedSetsActive = WorkoutSessionWithSets(
            session = WorkoutSessionEntity(id = 21L, name = "Conditioning", startedAt = 1_000L),
            sets = listOf(
                makeSet(1L, 21L, plank, exerciseOrder = 0, setNumber = 1, weightKg = 0.0, reps = 0, isCompleted = true, durationSeconds = 60),
                makeSet(2L, 21L, treadmill, exerciseOrder = 1, setNumber = 1, weightKg = 0.0, reps = 0, isCompleted = true, durationSeconds = 1200)
            )
        )

        val finishedSnapshot = AscendWidgetStateMapper.buildSnapshot(
            active = finishedSetsActive,
            routines = emptyList(),
            completedSessions = emptyList(),
            unit = WeightUnit.LBS,
            isLocked = false,
            today = thursday,
            zoneId = utcZone
        )

        assertEquals(WidgetDisplayMode.ACTIVE, finishedSnapshot.mode)
        assertEquals("All 2 sets logged — ready to finish", finishedSnapshot.subtitle)
        assertEquals("Plank • Treadmill Run", finishedSnapshot.detailLine)
        assertFalse(finishedSnapshot.hasPendingSet)

        assertEquals(
            "60s",
            AscendWidgetStateMapper.formatNextSetTarget(
                trackingType = ExerciseTrackingType.TIMED,
                weightKg = 0.0,
                reps = 0,
                durationSeconds = 60,
                unit = WeightUnit.KG
            )
        )
        assertEquals(
            "20m",
            AscendWidgetStateMapper.formatNextSetTarget(
                trackingType = ExerciseTrackingType.CARDIO,
                weightKg = 0.0,
                reps = 0,
                durationSeconds = 1200,
                unit = WeightUnit.KG
            )
        )
        assertEquals(
            "220.5 lbs × 5",
            AscendWidgetStateMapper.formatNextSetTarget(
                trackingType = ExerciseTrackingType.WEIGHT_REPS,
                weightKg = 100.0,
                reps = 5,
                durationSeconds = null,
                unit = WeightUnit.LBS
            )
        )
    }

    @Test
    fun `completed today mode ignores older sessions and formats stats PRs and exercise preview`() {
        val yesterdayStart = ZonedDateTime.of(2026, 12, 2, 17, 0, 0, 0, utcZone).toInstant().toEpochMilli()
        val yesterdayEnd = yesterdayStart + 3_000_000L
        val todayStart = ZonedDateTime.of(2026, 12, 3, 9, 0, 0, 0, utcZone).toInstant().toEpochMilli()
        val todayEnd = todayStart + 2_700_000L // 45:00

        val yesterdaySession = WorkoutSessionWithSets(
            session = WorkoutSessionEntity(
                id = 30L,
                name = "Yesterday Legs",
                startedAt = yesterdayStart,
                finishedAt = yesterdayEnd,
                totalVolumeKg = 5000.0
            ),
            sets = listOf(makeSet(1L, 30L, squat, exerciseOrder = 0, setNumber = 1, isCompleted = true))
        )
        val todaySession = WorkoutSessionWithSets(
            session = WorkoutSessionEntity(
                id = 31L,
                name = "Push Power",
                startedAt = todayStart,
                finishedAt = todayEnd,
                totalVolumeKg = 2400.0
            ),
            sets = listOf(
                makeSet(2L, 31L, bench, exerciseOrder = 0, setNumber = 1, isCompleted = true, isPr = true),
                makeSet(3L, 31L, bench, exerciseOrder = 0, setNumber = 2, isCompleted = true, isRepPr = true),
                makeSet(4L, 31L, row, exerciseOrder = 1, setNumber = 1, isCompleted = true),
                makeSet(5L, 31L, curl, exerciseOrder = 2, setNumber = 1, isCompleted = false, isPr = true)
            )
        )

        val snapshot = AscendWidgetStateMapper.buildSnapshot(
            active = null,
            routines = emptyList(),
            completedSessions = listOf(yesterdaySession, todaySession),
            unit = WeightUnit.KG,
            isLocked = false,
            today = thursday,
            zoneId = utcZone
        )

        assertEquals(WidgetDisplayMode.COMPLETED_TODAY, snapshot.mode)
        assertEquals("TODAY'S WORKOUT · DONE ✓", snapshot.eyebrow)
        assertEquals("Push Power", snapshot.title)
        assertEquals("45:00 · 2400 kg · 3 sets · 2 PRs", snapshot.subtitle)
        assertEquals("Barbell Bench Press • Barbell Row • Dumbbell Curl", snapshot.detailLine)
        assertNull(snapshot.routineId)
        assertFalse(snapshot.hasPendingSet)
        assertEquals(
            listOf(
                WidgetMetricItem("WEEK", "2/4"),
                WidgetMetricItem("VOL", "7.4k kg"),
                WidgetMetricItem("WATER", "0 ml")
            ),
            snapshot.metrics
        )
    }

    @Test
    fun `today routine mode ignores yesterday completed session selects rotated routine and previews sorted exercises`() {
        val yesterdayStart = ZonedDateTime.of(2026, 12, 2, 17, 0, 0, 0, utcZone).toInstant().toEpochMilli()
        val yesterdayCompleted = WorkoutSessionWithSets(
            session = WorkoutSessionEntity(
                id = 40L,
                routineId = 1L,
                name = "Push Day",
                startedAt = yesterdayStart,
                finishedAt = yesterdayStart + 1_800_000L
            ),
            sets = listOf(makeSet(1L, 40L, bench, exerciseOrder = 0, setNumber = 1, isCompleted = true))
        )
        val pushRoutine = makeRoutine(
            id = 1L,
            name = "Push Day",
            splitTag = "Push",
            exercises = listOf(0 to bench)
        )
        val pullRoutine = makeRoutine(
            id = 2L,
            name = "Pull Day",
            splitTag = "Pull",
            exercises = listOf(
                3 to curl,
                1 to row,
                0 to pullUp,
                2 to facePull
            )
        )

        val snapshot = AscendWidgetStateMapper.buildSnapshot(
            active = null,
            routines = listOf(pullRoutine, pushRoutine),
            completedSessions = listOf(yesterdayCompleted),
            unit = WeightUnit.KG,
            isLocked = false,
            today = thursday,
            zoneId = utcZone
        )

        assertEquals(WidgetDisplayMode.TODAY_ROUTINE, snapshot.mode)
        assertEquals("TODAY'S WORKOUT · PULL", snapshot.eyebrow)
        assertEquals("Pull Day", snapshot.title)
        assertEquals("4 exercises", snapshot.subtitle)
        assertEquals("Pull-Up • Barbell Row • Face Pull (+1)", snapshot.detailLine)
        assertEquals(2L, snapshot.routineId)
        assertFalse(snapshot.hasPendingSet)
    }

    @Test
    fun `rest or quick mode distinguishes scheduled weekday rest day from empty routine list`() {
        val mondayOnly = makeRoutine(
            id = 1L,
            name = "Monday Upper",
            splitTag = "Upper",
            exercises = listOf(0 to bench)
        )

        val restDaySnapshot = AscendWidgetStateMapper.buildSnapshot(
            active = null,
            routines = listOf(mondayOnly),
            completedSessions = emptyList(),
            unit = WeightUnit.KG,
            isLocked = false,
            today = thursday,
            zoneId = utcZone
        )

        assertEquals(WidgetDisplayMode.REST_OR_QUICK, restDaySnapshot.mode)
        assertEquals("TODAY'S WORKOUT · REST DAY", restDaySnapshot.eyebrow)
        assertEquals("Recovery Day", restDaySnapshot.title)
        assertEquals("No routine scheduled today", restDaySnapshot.subtitle)
        assertEquals("Tap to start a quick workout", restDaySnapshot.detailLine)
        assertNull(restDaySnapshot.routineId)
        assertFalse(restDaySnapshot.hasPendingSet)

        val emptyRoutinesSnapshot = AscendWidgetStateMapper.buildSnapshot(
            active = null,
            routines = emptyList(),
            completedSessions = emptyList(),
            unit = WeightUnit.KG,
            isLocked = false,
            today = thursday,
            zoneId = utcZone
        )

        assertEquals(WidgetDisplayMode.REST_OR_QUICK, emptyRoutinesSnapshot.mode)
        assertEquals("TODAY'S WORKOUT", emptyRoutinesSnapshot.eyebrow)
        assertEquals("Quick Workout", emptyRoutinesSnapshot.title)
        assertEquals("Tap to log a training session", emptyRoutinesSnapshot.subtitle)
        assertNull(emptyRoutinesSnapshot.detailLine)
        assertNull(emptyRoutinesSnapshot.routineId)
        assertFalse(emptyRoutinesSnapshot.hasPendingSet)
    }

    @Test
    fun `zero completed set session finished today stays in today routine mode and does not advance rotation`() {
        val yesterdayStart = ZonedDateTime.of(2026, 12, 2, 17, 0, 0, 0, utcZone).toInstant().toEpochMilli()
        val todayStart = ZonedDateTime.of(2026, 12, 3, 9, 0, 0, 0, utcZone).toInstant().toEpochMilli()

        val yesterdayPush = WorkoutSessionWithSets(
            session = WorkoutSessionEntity(
                id = 50L,
                routineId = 1L,
                name = "Push Day",
                startedAt = yesterdayStart,
                finishedAt = yesterdayStart + 1_800_000L
            ),
            sets = listOf(makeSet(1L, 50L, bench, exerciseOrder = 0, setNumber = 1, isCompleted = true))
        )
        val emptyTodayPull = WorkoutSessionWithSets(
            session = WorkoutSessionEntity(
                id = 51L,
                routineId = 2L,
                name = "Pull Day",
                startedAt = todayStart,
                finishedAt = todayStart + 600_000L
            ),
            sets = listOf(makeSet(2L, 51L, row, exerciseOrder = 0, setNumber = 1, isCompleted = false))
        )
        val pushRoutine = makeRoutine(1L, "Push Day", "Push", listOf(0 to bench))
        val pullRoutine = makeRoutine(2L, "Pull Day", "Pull", listOf(0 to row))
        val legsRoutine = makeRoutine(3L, "Leg Day", "Legs", listOf(0 to squat))
        val routines = listOf(pushRoutine, pullRoutine, legsRoutine)

        val sameDaySnapshot = AscendWidgetStateMapper.buildSnapshot(
            active = null,
            routines = routines,
            completedSessions = listOf(emptyTodayPull, yesterdayPush),
            unit = WeightUnit.KG,
            isLocked = false,
            today = thursday,
            zoneId = utcZone
        )
        assertEquals(WidgetDisplayMode.TODAY_ROUTINE, sameDaySnapshot.mode)
        assertEquals(2L, sameDaySnapshot.routineId)

        val nextDaySnapshot = AscendWidgetStateMapper.buildSnapshot(
            active = null,
            routines = routines,
            completedSessions = listOf(emptyTodayPull, yesterdayPush),
            unit = WeightUnit.KG,
            isLocked = false,
            today = thursday.plusDays(1),
            zoneId = utcZone
        )
        assertEquals(WidgetDisplayMode.TODAY_ROUTINE, nextDaySnapshot.mode)
        assertEquals(2L, nextDaySnapshot.routineId)
    }

    @Test
    fun `locked mode returns empty metrics even when water and completed sessions exist`() {
        val todayStart = ZonedDateTime.of(2026, 12, 3, 9, 0, 0, 0, utcZone).toInstant().toEpochMilli()
        val completedToday = WorkoutSessionWithSets(
            session = WorkoutSessionEntity(
                id = 60L,
                name = "Private Push",
                startedAt = todayStart,
                finishedAt = todayStart + 2_400_000L,
                totalVolumeKg = 4800.0
            ),
            sets = listOf(makeSet(1L, 60L, bench, exerciseOrder = 0, setNumber = 1, isCompleted = true))
        )

        val snapshot = AscendWidgetStateMapper.buildSnapshot(
            active = null,
            routines = listOf(makeRoutine(1L, "Private Push", "Push", listOf(0 to bench))),
            completedSessions = listOf(completedToday),
            unit = WeightUnit.KG,
            isLocked = true,
            today = thursday,
            zoneId = utcZone,
            todayWaterMl = 1500,
            weeklyGoal = 4
        )

        assertEquals(WidgetDisplayMode.LOCKED, snapshot.mode)
        assertTrue(snapshot.metrics.isEmpty())
    }

    @Test
    fun `completed today mode populates week volume and water metrics in kg`() {
        val lastWeekStart = ZonedDateTime.of(2026, 11, 26, 10, 0, 0, 0, utcZone).toInstant().toEpochMilli()
        val tuesdayStart = ZonedDateTime.of(2026, 12, 1, 10, 0, 0, 0, utcZone).toInstant().toEpochMilli()
        val todayStart = ZonedDateTime.of(2026, 12, 3, 9, 0, 0, 0, utcZone).toInstant().toEpochMilli()

        val lastWeekSession = WorkoutSessionWithSets(
            session = WorkoutSessionEntity(
                id = 70L,
                name = "Last Week Legs",
                startedAt = lastWeekStart,
                finishedAt = lastWeekStart + 2_400_000L,
                totalVolumeKg = 9000.0
            ),
            sets = listOf(makeSet(1L, 70L, squat, exerciseOrder = 0, setNumber = 1, isCompleted = true))
        )
        val tuesdaySession = WorkoutSessionWithSets(
            session = WorkoutSessionEntity(
                id = 71L,
                name = "Pull Day",
                startedAt = tuesdayStart,
                finishedAt = tuesdayStart + 2_400_000L,
                totalVolumeKg = 2400.0
            ),
            sets = listOf(makeSet(2L, 71L, row, exerciseOrder = 0, setNumber = 1, isCompleted = true))
        )
        val todaySession = WorkoutSessionWithSets(
            session = WorkoutSessionEntity(
                id = 72L,
                name = "Push Day",
                startedAt = todayStart,
                finishedAt = todayStart + 2_700_000L,
                totalVolumeKg = 2400.0
            ),
            sets = listOf(makeSet(3L, 72L, bench, exerciseOrder = 0, setNumber = 1, isCompleted = true))
        )

        val snapshot = AscendWidgetStateMapper.buildSnapshot(
            active = null,
            routines = emptyList(),
            completedSessions = listOf(lastWeekSession, tuesdaySession, todaySession),
            unit = WeightUnit.KG,
            isLocked = false,
            today = thursday,
            zoneId = utcZone,
            todayWaterMl = 1500,
            weeklyGoal = 4
        )

        assertEquals(WidgetDisplayMode.COMPLETED_TODAY, snapshot.mode)
        assertEquals(3, snapshot.metrics.size)
        assertEquals(WidgetMetricItem("WEEK", "2/4"), snapshot.metrics[0])
        assertEquals(WidgetMetricItem("VOL", "4.8k kg"), snapshot.metrics[1])
        assertEquals("WATER", snapshot.metrics[2].label)
        assertTrue(
            "Expected 1.5 L or 1.50 L, got ${snapshot.metrics[2].value}",
            snapshot.metrics[2].value == "1.5 L" || snapshot.metrics[2].value == "1.50 L"
        )
    }

    @Test
    fun `today routine mode populates week volume and water metrics in lbs`() {
        val lastWeekStart = ZonedDateTime.of(2026, 11, 27, 10, 0, 0, 0, utcZone).toInstant().toEpochMilli()
        val mondayStart = ZonedDateTime.of(2026, 11, 30, 10, 0, 0, 0, utcZone).toInstant().toEpochMilli()
        val wednesdayStart = ZonedDateTime.of(2026, 12, 2, 10, 0, 0, 0, utcZone).toInstant().toEpochMilli()

        val lastWeekSession = WorkoutSessionWithSets(
            session = WorkoutSessionEntity(
                id = 80L,
                routineId = 2L,
                name = "Pull Day",
                startedAt = lastWeekStart,
                finishedAt = lastWeekStart + 2_400_000L,
                totalVolumeKg = 5000.0
            ),
            sets = listOf(makeSet(1L, 80L, row, exerciseOrder = 0, setNumber = 1, isCompleted = true))
        )
        val mondaySession = WorkoutSessionWithSets(
            session = WorkoutSessionEntity(
                id = 81L,
                routineId = 2L,
                name = "Pull Day",
                startedAt = mondayStart,
                finishedAt = mondayStart + 2_400_000L,
                totalVolumeKg = 1000.0
            ),
            sets = listOf(makeSet(2L, 81L, row, exerciseOrder = 0, setNumber = 1, isCompleted = true))
        )
        val wednesdaySession = WorkoutSessionWithSets(
            session = WorkoutSessionEntity(
                id = 82L,
                routineId = 1L,
                name = "Push Day",
                startedAt = wednesdayStart,
                finishedAt = wednesdayStart + 2_400_000L,
                totalVolumeKg = 1000.0
            ),
            sets = listOf(makeSet(3L, 82L, bench, exerciseOrder = 0, setNumber = 1, isCompleted = true))
        )
        val pushRoutine = makeRoutine(1L, "Push Day", "Push", listOf(0 to bench))
        val pullRoutine = makeRoutine(2L, "Pull Day", "Pull", listOf(0 to row))

        val snapshot = AscendWidgetStateMapper.buildSnapshot(
            active = null,
            routines = listOf(pushRoutine, pullRoutine),
            completedSessions = listOf(lastWeekSession, mondaySession, wednesdaySession),
            unit = WeightUnit.LBS,
            isLocked = false,
            today = thursday,
            zoneId = utcZone,
            todayWaterMl = 355,
            weeklyGoal = 4
        )

        assertEquals(WidgetDisplayMode.TODAY_ROUTINE, snapshot.mode)
        assertEquals(
            listOf(
                WidgetMetricItem("WEEK", "2/4"),
                WidgetMetricItem("VOL", "4.4k lbs"),
                WidgetMetricItem("WATER", "12 fl oz")
            ),
            snapshot.metrics
        )
    }

    @Test
    fun `formatCompactVolume formats sub thousand exact thousand and fractional thousand values`() {
        assertEquals("850 kg", AscendWidgetStateMapper.formatCompactVolume(850.0, WeightUnit.KG))
        assertEquals("5k kg", AscendWidgetStateMapper.formatCompactVolume(5000.0, WeightUnit.KG))
        assertEquals("4.8k kg", AscendWidgetStateMapper.formatCompactVolume(4800.0, WeightUnit.KG))
        assertEquals("4.4k lbs", AscendWidgetStateMapper.formatCompactVolume(2000.0, WeightUnit.LBS))
    }
}
