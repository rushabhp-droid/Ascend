package com.ascend.workout.domain.util

import com.ascend.workout.data.local.entity.WorkoutSetEntity
import com.ascend.workout.domain.model.Equipment
import com.ascend.workout.domain.model.ExerciseTrackingType
import com.ascend.workout.domain.model.SetType
import java.util.TreeMap

data class PrEvaluationResult(
    val is1RmOrPeakPr: Boolean,
    val isRepPr: Boolean,
    val isVolumePr: Boolean
)

/**
 * Computes which [WorkoutSetEntity] rows should have `isPr`, `isRepPr`, and `isVolumePr` flags
 * given chronological sets for one exercise across sessions.
 */
object PrRecalculator {

    fun computeUpdatedPrSets(
        chronologicalSets: List<WorkoutSetEntity>,
        equipment: Equipment,
        latestBodyWeightKg: Double?,
        trackingType: ExerciseTrackingType = ExerciseTrackingType.WEIGHT_REPS
    ): List<WorkoutSetEntity> {
        if (chronologicalSets.isEmpty()) return emptyList()

        val updates = mutableListOf<WorkoutSetEntity>()
        val history = Records(equipment, latestBodyWeightKg, trackingType)

        // Group preserves insertion order (sessions are already sorted chronologically by startedAt ASC)
        val bySession = LinkedHashMap<Long, MutableList<WorkoutSetEntity>>()
        chronologicalSets.forEach { set ->
            bySession.getOrPut(set.sessionId) { mutableListOf() }.add(set)
        }

        for ((_, sessionSets) in bySession) {
            for (set in sessionSets) {
                val result = history.evaluate(set)
                if (set.isPr != result.is1RmOrPeakPr ||
                    set.isRepPr != result.isRepPr ||
                    set.isVolumePr != result.isVolumePr
                ) {
                    updates.add(
                        set.copy(
                            isPr = result.is1RmOrPeakPr,
                            isRepPr = result.isRepPr,
                            isVolumePr = result.isVolumePr
                        )
                    )
                }
            }
            sessionSets.forEach(history::record)
        }
        return updates
    }

    fun evaluateAgainstHistory(
        candidate: WorkoutSetEntity,
        priorWorkingSets: List<WorkoutSetEntity>,
        equipment: Equipment,
        latestBodyWeightKg: Double?,
        trackingType: ExerciseTrackingType = ExerciseTrackingType.WEIGHT_REPS
    ): PrEvaluationResult {
        if (!candidate.isCompleted || !isEligibleWorkingSet(candidate) || priorWorkingSets.isEmpty()) return noPr
        val load = WorkoutMath.effectiveLoadKg(candidate.weightKg, equipment, latestBodyWeightKg)
        val history = Records(equipment, latestBodyWeightKg, trackingType, targetLoad = load)
        priorWorkingSets.forEach(history::record)
        return history.evaluate(candidate)
    }

    private class Records(
        val equipment: Equipment,
        val bodyWeightKg: Double?,
        val trackingType: ExerciseTrackingType,
        val targetLoad: Double? = null
    ) {
        private var bestDuration = 0
        private var bestDistance = 0.0
        private var best1Rm = 0.0
        private var bestVolume = 0.0

        // Reps strictly decrease as load increases. The first qualifying load therefore
        // gives the best reps across all loads meeting the half-kilogram tolerance.
        private var bestTargetReps = 0
        private val repsByLoad = TreeMap<Double, Int>()

        fun record(set: WorkoutSetEntity) {
            if (!set.isCompleted || !isEligibleWorkingSet(set)) return
            when (trackingType) {
                ExerciseTrackingType.TIMED -> bestDuration = maxOf(bestDuration, set.durationSeconds ?: 0)
                ExerciseTrackingType.CARDIO -> bestDistance = maxOf(bestDistance, set.distanceMeters ?: 0.0)
                ExerciseTrackingType.WEIGHT_REPS -> {
                    val load = WorkoutMath.effectiveLoadKg(set.weightKg, equipment, bodyWeightKg)
                    if (load <= 0 || set.reps <= 0) return
                    best1Rm = maxOf(best1Rm, WorkoutMath.estimatedOneRepMaxKg(load, set.reps, set.rpe))
                    bestVolume = maxOf(bestVolume, load * set.reps)
                    if (targetLoad != null) {
                        if (load >= targetLoad - 0.5) bestTargetReps = maxOf(bestTargetReps, set.reps)
                        return
                    }
                    if ((repsByLoad.ceilingEntry(load)?.value ?: 0) >= set.reps) return
                    var lighter = repsByLoad.lowerEntry(load)
                    while (lighter != null && lighter.value <= set.reps) {
                        repsByLoad.remove(lighter.key)
                        lighter = repsByLoad.lowerEntry(load)
                    }
                    repsByLoad[load] = set.reps
                }
            }
        }

        fun evaluate(set: WorkoutSetEntity): PrEvaluationResult {
            if (!set.isCompleted || !isEligibleWorkingSet(set)) return noPr
            return when (trackingType) {
                ExerciseTrackingType.TIMED -> PrEvaluationResult(
                    bestDuration > 0 && (set.durationSeconds ?: 0) > bestDuration, false, false
                )
                ExerciseTrackingType.CARDIO -> PrEvaluationResult(
                    bestDistance > 0 && (set.distanceMeters ?: 0.0) > bestDistance + 1.0, false, false
                )
                ExerciseTrackingType.WEIGHT_REPS -> {
                    val load = WorkoutMath.effectiveLoadKg(set.weightKg, equipment, bodyWeightKg)
                    if (load <= 0 || set.reps <= 0) return noPr
                    val priorReps = if (targetLoad != null) bestTargetReps else repsByLoad.ceilingEntry(load - 0.5)?.value ?: 0
                    PrEvaluationResult(
                        best1Rm > 0 && WorkoutMath.estimatedOneRepMaxKg(load, set.reps, set.rpe) > best1Rm + 0.01,
                        priorReps > 0 && set.reps > priorReps,
                        bestVolume > 0 && load * set.reps > bestVolume + 0.5
                    )
                }
            }
        }
    }

    private val noPr = PrEvaluationResult(false, false, false)

    private fun isEligibleWorkingSet(set: WorkoutSetEntity): Boolean =
        !set.isWarmup && set.setType != SetType.WARMUP
}
