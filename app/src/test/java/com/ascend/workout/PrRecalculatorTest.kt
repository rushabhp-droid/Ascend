package com.ascend.workout

import com.ascend.workout.data.local.entity.WorkoutSetEntity
import com.ascend.workout.domain.model.Equipment
import com.ascend.workout.domain.model.ExerciseTrackingType
import com.ascend.workout.domain.model.SetType
import com.ascend.workout.domain.util.PrRecalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrRecalculatorTest {

    @Test
    fun `rep records compare all qualifying loads from earlier sessions only`() {
        val baseline = WorkoutSetEntity(
            id = 1, sessionId = 1, exerciseId = 1, exerciseOrder = 0,
            setNumber = 1, weightKg = 100.0, reps = 8, isCompleted = true
        )
        val history = listOf(
            baseline,
            baseline.copy(id = 2, weightKg = 105.0, reps = 10),
            baseline.copy(id = 3, weightKg = 95.0, reps = 15)
        )
        val candidates = listOf(
            baseline.copy(id = 4, sessionId = 2, weightKg = 100.5, reps = 12),
            baseline.copy(id = 5, sessionId = 2, weightKg = 105.5, reps = 11),
            baseline.copy(id = 6, sessionId = 2, weightKg = 105.51, reps = 20),
            baseline.copy(id = 7, sessionId = 2, weightKg = 95.0, reps = 14)
        )
        val updates = PrRecalculator.computeUpdatedPrSets(history + candidates, Equipment.BARBELL, null)
        val expected = listOf(true, true, false, false)
        assertEquals(expected, candidates.map { set -> updates.find { it.id == set.id }?.isRepPr ?: false })
        assertEquals(expected, candidates.map {
            PrRecalculator.evaluateAgainstHistory(it, history, Equipment.BARBELL, null).isRepPr
        })
    }

    @Test
    fun `recalculates historical PR badges after top set edits or deletions`() {
        // Session 1 baseline: 100kg x 5 (~116.67 1RM)
        // Session 2: 105kg x 5 (~122.5 1RM) -> should be PR
        // Session 3: 102.5kg x 5 (~119.58 1RM) -> falsely marked PR if Session 2 was added/edited higher
        val s1 = WorkoutSetEntity(id = 1, sessionId = 1, exerciseId = 1, exerciseOrder = 0, setNumber = 1, weightKg = 100.0, reps = 5, isCompleted = true, isPr = false)
        val s2 = WorkoutSetEntity(id = 2, sessionId = 2, exerciseId = 1, exerciseOrder = 0, setNumber = 1, weightKg = 105.0, reps = 5, isCompleted = true, isPr = false)
        val s3 = WorkoutSetEntity(id = 3, sessionId = 3, exerciseId = 1, exerciseOrder = 0, setNumber = 1, weightKg = 102.5, reps = 5, isCompleted = true, isPr = true)

        val updates = PrRecalculator.computeUpdatedPrSets(
            chronologicalSets = listOf(s1, s2, s3),
            equipment = Equipment.BARBELL,
            latestBodyWeightKg = null
        ).associateBy { it.id }

        assertTrue(updates[2L]?.isPr == true)
        assertTrue(updates[3L]?.isPr == false)

        // If Session 2 is later deleted, Session 3 becomes a valid PR over Session 1
        val afterDelete = PrRecalculator.computeUpdatedPrSets(
            chronologicalSets = listOf(s1, s3.copy(isPr = false)),
            equipment = Equipment.BARBELL,
            latestBodyWeightKg = null
        ).associateBy { it.id }
        assertTrue(afterDelete[3L]?.isPr == true)
    }

    @Test
    fun `detects bodyweight PR using latest body weight plus added load`() {
        val warmup = WorkoutSetEntity(id = 10, sessionId = 1, exerciseId = 2, exerciseOrder = 0, setNumber = 1, weightKg = 0.0, reps = 12, isWarmup = true, setType = SetType.WARMUP, isCompleted = true)
        val s1 = WorkoutSetEntity(id = 11, sessionId = 1, exerciseId = 2, exerciseOrder = 0, setNumber = 2, weightKg = 0.0, reps = 8, isCompleted = true)
        val s2 = WorkoutSetEntity(id = 12, sessionId = 2, exerciseId = 2, exerciseOrder = 0, setNumber = 1, weightKg = 0.0, reps = 10, isCompleted = true, isPr = false)

        val updates = PrRecalculator.computeUpdatedPrSets(
            chronologicalSets = listOf(warmup, s1, s2),
            equipment = Equipment.BODYWEIGHT,
            latestBodyWeightKg = 80.0
        ).associateBy { it.id }

        assertFalse(updates.containsKey(10L))
        assertEquals(true, updates[12L]?.isPr)
    }

    @Test
    fun `detects separate Rep PR and Volume PR independently of 1RM PR`() {
        // Session 1: 120kg x 1 (1RM = 120, Vol = 120) and 80kg x 8 (1RM = 101.33, Vol = 640)
        // Session 2: 80kg x 10 (1RM = 106.67 < 120 -> NOT 1RM PR, IS Rep PR (10 > 8 at >=80kg), IS Volume PR (800 > 640))
        val s1Heavy = WorkoutSetEntity(id = 1, sessionId = 1, exerciseId = 1, exerciseOrder = 0, setNumber = 1, weightKg = 120.0, reps = 1, isCompleted = true)
        val s1Backoff = WorkoutSetEntity(id = 2, sessionId = 1, exerciseId = 1, exerciseOrder = 0, setNumber = 2, weightKg = 80.0, reps = 8, isCompleted = true)
        val s2Hypertrophy = WorkoutSetEntity(id = 3, sessionId = 2, exerciseId = 1, exerciseOrder = 0, setNumber = 1, weightKg = 80.0, reps = 10, isCompleted = true)

        val updates = PrRecalculator.computeUpdatedPrSets(
            chronologicalSets = listOf(s1Heavy, s1Backoff, s2Hypertrophy),
            equipment = Equipment.BARBELL,
            latestBodyWeightKg = null
        ).associateBy { it.id }

        val updated = updates[3L]
        assertTrue(updated != null)
        assertFalse(updated!!.isPr)
        assertTrue(updated.isRepPr)
        assertTrue(updated.isVolumePr)
    }

    @Test
    fun `detects timed hold PR when duration exceeds prior best`() {
        val s1 = WorkoutSetEntity(id = 21, sessionId = 1, exerciseId = 3, exerciseOrder = 0, setNumber = 1, weightKg = 0.0, reps = 0, durationSeconds = 45, isCompleted = true)
        val s2 = WorkoutSetEntity(id = 22, sessionId = 2, exerciseId = 3, exerciseOrder = 0, setNumber = 1, weightKg = 0.0, reps = 0, durationSeconds = 60, isCompleted = true)

        val updates = PrRecalculator.computeUpdatedPrSets(
            chronologicalSets = listOf(s1, s2),
            equipment = Equipment.BODYWEIGHT,
            latestBodyWeightKg = 80.0,
            trackingType = ExerciseTrackingType.TIMED
        ).associateBy { it.id }

        assertTrue(updates[22L]?.isPr == true)
        assertFalse(updates[22L]?.isRepPr == true)
    }
}
