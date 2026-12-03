package com.ascend.workout

import com.ascend.workout.data.local.entity.ExerciseEntity
import com.ascend.workout.data.local.entity.WorkoutSessionEntity
import com.ascend.workout.data.local.entity.WorkoutSessionWithSets
import com.ascend.workout.data.local.entity.WorkoutSetEntity
import com.ascend.workout.data.local.entity.WorkoutSetWithExercise
import com.ascend.workout.domain.model.Equipment
import com.ascend.workout.domain.model.ExerciseTrackingType
import com.ascend.workout.domain.model.MuscleGroup
import com.ascend.workout.domain.model.SetType
import com.ascend.workout.domain.model.WeightUnit
import com.ascend.workout.ui.share.buildShareSummaryModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class WorkoutShareModelTest {

    private val utcZone: ZoneId = ZoneId.of("UTC")

    private val bench = ExerciseEntity(
        id = 1L,
        name = "Barbell Bench Press",
        muscleGroup = MuscleGroup.CHEST,
        equipment = Equipment.BARBELL,
        trackingType = ExerciseTrackingType.WEIGHT_REPS
    )
    private val squat = ExerciseEntity(
        id = 2L,
        name = "Back Squat",
        muscleGroup = MuscleGroup.QUADS,
        equipment = Equipment.BARBELL,
        trackingType = ExerciseTrackingType.WEIGHT_REPS
    )
    private val fly = ExerciseEntity(
        id = 3L,
        name = "Cable Fly",
        muscleGroup = MuscleGroup.CHEST,
        equipment = Equipment.CABLE,
        trackingType = ExerciseTrackingType.WEIGHT_REPS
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
        sessionId: Long = 1L,
        exercise: ExerciseEntity,
        exerciseOrder: Int,
        setNumber: Int,
        weightKg: Double = 0.0,
        reps: Int = 0,
        rpe: Float? = null,
        isWarmup: Boolean = false,
        setType: SetType = if (isWarmup) SetType.WARMUP else SetType.WORKING,
        isCompleted: Boolean = true,
        isPr: Boolean = false,
        isRepPr: Boolean = false,
        isVolumePr: Boolean = false,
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
            isPr = isPr,
            setType = setType,
            durationSeconds = durationSeconds,
            distanceMeters = distanceMeters,
            isRepPr = isRepPr,
            isVolumePr = isVolumePr
        ),
        exercise = exercise
    )

    @Test
    fun `buildShareSummaryModel covers WEIGHT_REPS TIMED CARDIO completed sets and PR badges`() {
        val startedAt = ZonedDateTime.of(2026, 12, 3, 10, 0, 0, 0, utcZone).toInstant().toEpochMilli()
        val finishedAt = startedAt + 3_930_000L // 1:05:30
        val session = WorkoutSessionWithSets(
            session = WorkoutSessionEntity(
                id = 1L,
                name = "Hybrid Strength & Conditioning",
                startedAt = startedAt,
                finishedAt = finishedAt,
                totalVolumeKg = 1000.0
            ),
            sets = listOf(
                makeSet(
                    id = 1L,
                    exercise = bench,
                    exerciseOrder = 0,
                    setNumber = 1,
                    weightKg = 60.0,
                    reps = 10,
                    isWarmup = true,
                    isCompleted = true
                ),
                makeSet(
                    id = 2L,
                    exercise = bench,
                    exerciseOrder = 0,
                    setNumber = 2,
                    weightKg = 100.0,
                    reps = 3,
                    isCompleted = true,
                    isPr = true
                ),
                makeSet(
                    id = 3L,
                    exercise = bench,
                    exerciseOrder = 0,
                    setNumber = 3,
                    weightKg = 90.0,
                    reps = 10,
                    isCompleted = true
                ),
                makeSet(
                    id = 4L,
                    exercise = bench,
                    exerciseOrder = 0,
                    setNumber = 4,
                    weightKg = 120.0,
                    reps = 5,
                    isCompleted = false,
                    isPr = true
                ),
                makeSet(
                    id = 5L,
                    exercise = plank,
                    exerciseOrder = 1,
                    setNumber = 1,
                    weightKg = 0.0,
                    isWarmup = true,
                    isCompleted = true,
                    durationSeconds = 90
                ),
                makeSet(
                    id = 6L,
                    exercise = plank,
                    exerciseOrder = 1,
                    setNumber = 2,
                    weightKg = 0.0,
                    isCompleted = true,
                    durationSeconds = 45
                ),
                makeSet(
                    id = 7L,
                    exercise = plank,
                    exerciseOrder = 1,
                    setNumber = 3,
                    weightKg = 10.0,
                    isCompleted = true,
                    isRepPr = true,
                    durationSeconds = 60
                ),
                makeSet(
                    id = 8L,
                    exercise = treadmill,
                    exerciseOrder = 2,
                    setNumber = 1,
                    isCompleted = true,
                    durationSeconds = 900,
                    distanceMeters = 3000.0
                ),
                makeSet(
                    id = 9L,
                    exercise = treadmill,
                    exerciseOrder = 2,
                    setNumber = 2,
                    isCompleted = true,
                    isVolumePr = true,
                    durationSeconds = 1500,
                    distanceMeters = 5000.0
                ),
                makeSet(
                    id = 10L,
                    exercise = squat,
                    exerciseOrder = 3,
                    setNumber = 1,
                    weightKg = 140.0,
                    reps = 5,
                    isCompleted = false
                )
            )
        )

        val model = buildShareSummaryModel(
            sessionWithSets = session,
            unit = WeightUnit.KG,
            zoneId = utcZone
        )

        assertEquals("Hybrid Strength & Conditioning", model.title)
        assertEquals("Thu, Dec 3, 2026", model.dateLabel)
        assertEquals("1:05:30", model.durationLabel)
        assertEquals("1000 kg", model.volumeLabel)
        assertEquals(8, model.completedSetsCount)
        assertEquals(3, model.prCount)
        assertEquals(3, model.exercises.size)

        val benchRow = model.exercises[0]
        assertEquals("Barbell Bench Press", benchRow.name)
        assertEquals(2, benchRow.workingSetCount)
        assertEquals("90 kg × 10", benchRow.bestSetLabel)
        assertTrue(benchRow.hasPr)

        val plankRow = model.exercises[1]
        assertEquals("Plank", plankRow.name)
        assertEquals(2, plankRow.workingSetCount)
        assertEquals("+10 kg · 60s", plankRow.bestSetLabel)
        assertTrue(plankRow.hasPr)

        val cardioRow = model.exercises[2]
        assertEquals("Treadmill Run", cardioRow.name)
        assertEquals(2, cardioRow.workingSetCount)
        assertEquals("5 km · 25:00", cardioRow.bestSetLabel)
        assertTrue(cardioRow.hasPr)
    }

    @Test
    fun `buildShareSummaryModel excludes warmups from working set count and falls back when only warmups exist`() {
        val session = WorkoutSessionWithSets(
            session = WorkoutSessionEntity(
                id = 2L,
                name = "",
                startedAt = 1_000L,
                finishedAt = 1_801_000L,
                totalVolumeKg = 1200.0
            ),
            sets = listOf(
                makeSet(
                    id = 1L,
                    sessionId = 2L,
                    exercise = squat,
                    exerciseOrder = 0,
                    setNumber = 1,
                    weightKg = 140.0,
                    reps = 8,
                    isWarmup = true,
                    setType = SetType.WARMUP,
                    isCompleted = true
                ),
                makeSet(
                    id = 2L,
                    sessionId = 2L,
                    exercise = squat,
                    exerciseOrder = 0,
                    setNumber = 2,
                    weightKg = 100.0,
                    reps = 5,
                    isWarmup = false,
                    setType = SetType.WORKING,
                    isCompleted = true
                ),
                makeSet(
                    id = 3L,
                    sessionId = 2L,
                    exercise = squat,
                    exerciseOrder = 0,
                    setNumber = 3,
                    weightKg = 100.0,
                    reps = 5,
                    isWarmup = false,
                    setType = SetType.WORKING,
                    isCompleted = true
                ),
                makeSet(
                    id = 4L,
                    sessionId = 2L,
                    exercise = fly,
                    exerciseOrder = 1,
                    setNumber = 1,
                    weightKg = 30.0,
                    reps = 12,
                    isWarmup = false,
                    setType = SetType.WARMUP,
                    isCompleted = true
                ),
                makeSet(
                    id = 5L,
                    sessionId = 2L,
                    exercise = fly,
                    exerciseOrder = 1,
                    setNumber = 2,
                    weightKg = 25.0,
                    reps = 10,
                    isWarmup = false,
                    setType = SetType.WORKING,
                    isCompleted = true
                ),
                makeSet(
                    id = 6L,
                    sessionId = 2L,
                    exercise = plank,
                    exerciseOrder = 2,
                    setNumber = 1,
                    isWarmup = true,
                    setType = SetType.WARMUP,
                    isCompleted = true,
                    durationSeconds = 30
                ),
                makeSet(
                    id = 7L,
                    sessionId = 2L,
                    exercise = plank,
                    exerciseOrder = 2,
                    setNumber = 2,
                    isWarmup = true,
                    setType = SetType.WARMUP,
                    isCompleted = true,
                    durationSeconds = 45
                )
            )
        )

        val model = buildShareSummaryModel(sessionWithSets = session, unit = WeightUnit.KG, zoneId = utcZone)

        assertEquals("Workout", model.title)
        assertEquals(7, model.completedSetsCount)
        assertEquals(3, model.exercises.size)

        assertEquals(2, model.exercises[0].workingSetCount)
        assertEquals("100 kg × 5", model.exercises[0].bestSetLabel)

        assertEquals(1, model.exercises[1].workingSetCount)
        assertEquals("25 kg × 10", model.exercises[1].bestSetLabel)

        assertEquals(2, model.exercises[2].workingSetCount)
        assertEquals("45s", model.exercises[2].bestSetLabel)
    }

    @Test
    fun `buildShareSummaryModel picks highest estimated 1RM set as top set`() {
        val session = WorkoutSessionWithSets(
            session = WorkoutSessionEntity(
                id = 3L,
                name = "Bench Peak",
                startedAt = 1_000L,
                finishedAt = 601_000L,
                totalVolumeKg = 1085.0
            ),
            sets = listOf(
                makeSet(
                    id = 1L,
                    sessionId = 3L,
                    exercise = bench,
                    exerciseOrder = 0,
                    setNumber = 1,
                    weightKg = 110.0,
                    reps = 1,
                    rpe = null,
                    isCompleted = true
                ),
                makeSet(
                    id = 2L,
                    sessionId = 3L,
                    exercise = bench,
                    exerciseOrder = 0,
                    setNumber = 2,
                    weightKg = 100.0,
                    reps = 5,
                    rpe = 10.0f,
                    isCompleted = true
                ),
                makeSet(
                    id = 3L,
                    sessionId = 3L,
                    exercise = bench,
                    exerciseOrder = 0,
                    setNumber = 3,
                    weightKg = 95.0,
                    reps = 5,
                    rpe = 6.0f,
                    isCompleted = true
                )
            )
        )

        val model = buildShareSummaryModel(sessionWithSets = session, unit = WeightUnit.KG, zoneId = utcZone)

        assertEquals(1, model.exercises.size)
        assertEquals("95 kg × 5", model.exercises[0].bestSetLabel)
    }

    @Test
    fun `buildShareSummaryModel formats volume and sets in both KG and LBS`() {
        val session = WorkoutSessionWithSets(
            session = WorkoutSessionEntity(
                id = 4L,
                name = "Mixed Units",
                startedAt = 1_000L,
                finishedAt = 1_501_000L,
                totalVolumeKg = 1000.0
            ),
            sets = listOf(
                makeSet(
                    id = 1L,
                    sessionId = 4L,
                    exercise = bench,
                    exerciseOrder = 0,
                    setNumber = 1,
                    weightKg = 100.0,
                    reps = 5,
                    isCompleted = true
                ),
                makeSet(
                    id = 2L,
                    sessionId = 4L,
                    exercise = plank,
                    exerciseOrder = 1,
                    setNumber = 1,
                    weightKg = 20.0,
                    isCompleted = true,
                    durationSeconds = 45
                ),
                makeSet(
                    id = 3L,
                    sessionId = 4L,
                    exercise = treadmill,
                    exerciseOrder = 2,
                    setNumber = 1,
                    isCompleted = true,
                    durationSeconds = 1500,
                    distanceMeters = 5000.0
                )
            )
        )

        val kgModel = buildShareSummaryModel(sessionWithSets = session, unit = WeightUnit.KG, zoneId = utcZone)
        assertEquals("1000 kg", kgModel.volumeLabel)
        assertEquals("100 kg × 5", kgModel.exercises[0].bestSetLabel)
        assertEquals("+20 kg · 45s", kgModel.exercises[1].bestSetLabel)
        assertEquals("5 km · 25:00", kgModel.exercises[2].bestSetLabel)

        val lbsModel = buildShareSummaryModel(sessionWithSets = session, unit = WeightUnit.LBS, zoneId = utcZone)
        assertEquals("2204.5 lbs", lbsModel.volumeLabel)
        assertEquals("220.5 lbs × 5", lbsModel.exercises[0].bestSetLabel)
        assertEquals("+44 lbs · 45s", lbsModel.exercises[1].bestSetLabel)
        assertEquals("3.11 mi · 25:00", lbsModel.exercises[2].bestSetLabel)
    }
}
