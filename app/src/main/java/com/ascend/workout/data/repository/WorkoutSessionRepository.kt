package com.ascend.workout.data.repository

import androidx.room.withTransaction
import com.ascend.workout.data.local.AscendDatabase
import com.ascend.workout.data.local.entity.ExerciseEntity
import com.ascend.workout.data.local.entity.RoutineExerciseEntity
import com.ascend.workout.data.local.entity.WorkoutSessionEntity
import com.ascend.workout.data.local.entity.WorkoutSessionWithSets
import com.ascend.workout.data.local.entity.WorkoutSetEntity
import com.ascend.workout.domain.model.ExerciseTrackingType
import com.ascend.workout.domain.model.SetType
import com.ascend.workout.domain.util.PrEvaluationResult
import com.ascend.workout.domain.util.PrRecalculator
import com.ascend.workout.domain.util.WarmupSetPlan
import kotlinx.coroutines.flow.Flow

internal class WorkoutSessionRepository(private val db: AscendDatabase) {
    private val exerciseDao = db.exerciseDao()
    private val routineDao = db.routineDao()
    private val workoutDao = db.workoutDao()
    private val bodyMetricDao = db.bodyMetricDao()

    suspend fun getActiveSessionOnce(): WorkoutSessionWithSets? = workoutDao.getActiveSessionOnce()

    suspend fun getCompletedSessionsOnce(): List<WorkoutSessionWithSets> =
        workoutDao.getCompletedSessionsOnce()

    fun observeActiveSession(): Flow<WorkoutSessionWithSets?> = workoutDao.observeActiveSession()

    fun observeCompletedSessions(): Flow<List<WorkoutSessionWithSets>> =
        workoutDao.observeCompletedSessions()

    fun observeCompletedSetsForExercise(exerciseId: Long): Flow<List<WorkoutSetEntity>> =
        workoutDao.observeCompletedSetsForExercise(exerciseId)

    suspend fun startEmptyWorkout(name: String = "Quick Workout"): Long = db.withTransaction {
        workoutDao.getActiveSessionOnce()?.let { return@withTransaction it.session.id }
        workoutDao.insertSession(
            WorkoutSessionEntity(
                routineId = null,
                name = name.trim().ifBlank { "Quick Workout" },
                startedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun startWorkoutFromRoutine(routineId: Long): Long = db.withTransaction {
        workoutDao.getActiveSessionOnce()?.let { return@withTransaction it.session.id }
        val routineWithExercises = routineDao.getRoutineWithExercises(routineId)
            ?: return@withTransaction startEmptyWorkout()

        val sessionId = workoutDao.insertSession(
            WorkoutSessionEntity(
                routineId = routineWithExercises.routine.id,
                name = routineWithExercises.routine.name,
                startedAt = System.currentTimeMillis()
            )
        )

        val orderedExercises = routineWithExercises.exercises.sortedBy { it.routineExercise.orderIndex }
        val setsToInsert = mutableListOf<WorkoutSetEntity>()

        orderedExercises.forEachIndexed { orderIdx, item ->
            val prevSets = getLastSessionSetsForExercise(item.exercise.id, excludeSessionId = sessionId)
            val targetCount = item.routineExercise.targetSets.coerceAtLeast(1)
            for (setIdx in 1..targetCount) {
                val prevMatch = prevSets.getOrNull(setIdx - 1) ?: prevSets.lastOrNull()
                setsToInsert.add(
                    buildInitialSetForExercise(
                        sessionId = sessionId,
                        exercise = item.exercise,
                        exerciseOrder = orderIdx,
                        setNumber = setIdx,
                        prevMatch = prevMatch,
                        defaultReps = item.routineExercise.targetRepMin,
                        supersetGroup = item.routineExercise.supersetGroup
                    )
                )
            }
        }
        if (setsToInsert.isNotEmpty()) {
            workoutDao.insertSets(setsToInsert)
        }
        sessionId
    }

    suspend fun getLastSessionSetsForExercise(
        exerciseId: Long,
        excludeSessionId: Long = -1L
    ): List<WorkoutSetEntity> = workoutDao.getLastSessionSetsForExercise(exerciseId, excludeSessionId)

    suspend fun addExerciseToActiveSession(sessionId: Long, exerciseId: Long) = db.withTransaction {
        val nextOrder = workoutDao.getMaxExerciseOrder(sessionId) + 1
        val exercise = exerciseDao.getById(exerciseId)
        val prevSets = getLastSessionSetsForExercise(exerciseId, excludeSessionId = sessionId)
        val firstPrev = prevSets.firstOrNull()
        val set = if (exercise != null) {
            buildInitialSetForExercise(
                sessionId = sessionId,
                exercise = exercise,
                exerciseOrder = nextOrder,
                setNumber = 1,
                prevMatch = firstPrev,
                defaultReps = 8,
                supersetGroup = null
            )
        } else {
            WorkoutSetEntity(
                sessionId = sessionId,
                exerciseId = exerciseId,
                exerciseOrder = nextOrder,
                setNumber = 1,
                weightKg = firstPrev?.weightKg ?: 0.0,
                reps = firstPrev?.reps ?: 8
            )
        }
        workoutDao.insertSet(set)
    }

    suspend fun swapExerciseInSession(
        sessionId: Long,
        oldExerciseId: Long,
        exerciseOrder: Int,
        newExerciseId: Long
    ) = db.withTransaction {
        if (oldExerciseId == newExerciseId) return@withTransaction
        val targetSets = workoutDao.getSetsForSession(sessionId)
            .filter { it.exerciseId == oldExerciseId && it.exerciseOrder == exerciseOrder }
            .sortedBy { it.setNumber }
        if (targetSets.isEmpty()) return@withTransaction

        val newExercise = exerciseDao.getById(newExerciseId) ?: return@withTransaction
        val prevSets = getLastSessionSetsForExercise(newExerciseId, excludeSessionId = sessionId)
        val hadCompletedOld = targetSets.any { it.isCompleted || it.hasAnyPr }

        targetSets.forEachIndexed { idx, oldSet ->
            val prevMatch = prevSets.getOrNull(idx) ?: prevSets.lastOrNull()
            val updated = when (newExercise.trackingType) {
                ExerciseTrackingType.TIMED -> oldSet.copy(
                    exerciseId = newExerciseId,
                    weightKg = prevMatch?.weightKg ?: 0.0,
                    reps = 0,
                    durationSeconds = prevMatch?.durationSeconds ?: 45,
                    distanceMeters = null,
                    isCompleted = false,
                    completedAt = null,
                    isPr = false,
                    isRepPr = false,
                    isVolumePr = false
                )
                ExerciseTrackingType.CARDIO -> oldSet.copy(
                    exerciseId = newExerciseId,
                    weightKg = 0.0,
                    reps = 0,
                    durationSeconds = prevMatch?.durationSeconds ?: 900,
                    distanceMeters = prevMatch?.distanceMeters ?: 2000.0,
                    isCompleted = false,
                    completedAt = null,
                    isPr = false,
                    isRepPr = false,
                    isVolumePr = false
                )
                ExerciseTrackingType.WEIGHT_REPS -> oldSet.copy(
                    exerciseId = newExerciseId,
                    weightKg = prevMatch?.weightKg ?: 0.0,
                    reps = prevMatch?.reps ?: oldSet.reps.takeIf { it > 0 } ?: 8,
                    durationSeconds = null,
                    distanceMeters = null,
                    isCompleted = false,
                    completedAt = null,
                    isPr = false,
                    isRepPr = false,
                    isVolumePr = false
                )
            }
            workoutDao.updateSet(updated)
        }

        if (hadCompletedOld) {
            recalculatePrFlagsForExerciseLocked(oldExerciseId)
        }
    }

    suspend fun moveExerciseInSession(
        sessionId: Long,
        fromOrder: Int,
        toOrder: Int
    ) = db.withTransaction {
        if (fromOrder == toOrder) return@withTransaction
        val allSets = workoutDao.getSetsForSession(sessionId)
        val distinctOrders = allSets.map { it.exerciseOrder }.distinct().sorted()
        val fromIdx = distinctOrders.indexOf(fromOrder)
        val toIdx = distinctOrders.indexOf(toOrder)
        if (fromIdx == -1 || toIdx == -1) return@withTransaction

        val reordered = distinctOrders.toMutableList().apply {
            val moved = removeAt(fromIdx)
            add(toIdx, moved)
        }
        val orderMap = reordered.withIndex().associate { (newIdx, oldOrder) -> oldOrder to newIdx }
        allSets.forEach { set ->
            val newOrder = orderMap[set.exerciseOrder] ?: set.exerciseOrder
            if (newOrder != set.exerciseOrder) {
                workoutDao.updateSet(set.copy(exerciseOrder = newOrder))
            }
        }
    }

    suspend fun syncSessionStructureToRoutine(sessionId: Long, routineId: Long) = db.withTransaction {
        val routineWithExercises = routineDao.getRoutineWithExercises(routineId) ?: return@withTransaction
        val sessionWithSets = workoutDao.getSessionWithSets(sessionId) ?: return@withTransaction

        val existingByExercise = routineWithExercises.exercises.associateBy { it.exercise.id }
        val grouped = sessionWithSets.sets
            .groupBy { it.set.exerciseOrder to it.exercise }
            .entries
            .sortedBy { it.key.first }

        val updatedItems = grouped.mapIndexed { newIdx, (_, sets) ->
            val exercise = sets.first().exercise
            val existingMeta = existingByExercise[exercise.id]?.routineExercise
            val workingSetsCount = sets.count { !it.set.isWarmup && it.set.setType != SetType.WARMUP }
                .coerceAtLeast(1)
            val supersetGroup = sets.firstOrNull()?.set?.supersetGroup
            RoutineExerciseEntity(
                routineId = routineId,
                exerciseId = exercise.id,
                orderIndex = newIdx,
                targetSets = workingSetsCount.coerceIn(1, 20),
                targetRepMin = existingMeta?.targetRepMin ?: 8,
                targetRepMax = existingMeta?.targetRepMax ?: 12,
                restSeconds = existingMeta?.restSeconds ?: exercise.defaultRestSeconds.coerceIn(15, 600),
                notes = existingMeta?.notes.orEmpty(),
                supersetGroup = supersetGroup
            )
        }

        routineDao.updateRoutine(routineWithExercises.routine.copy(updatedAt = System.currentTimeMillis()))
        routineDao.deleteRoutineExercises(routineId)
        if (updatedItems.isNotEmpty()) {
            routineDao.insertRoutineExercises(updatedItems)
        }
    }

    private fun buildInitialSetForExercise(
        sessionId: Long,
        exercise: ExerciseEntity,
        exerciseOrder: Int,
        setNumber: Int,
        prevMatch: WorkoutSetEntity?,
        defaultReps: Int,
        supersetGroup: Int?
    ): WorkoutSetEntity = when (exercise.trackingType) {
        ExerciseTrackingType.TIMED -> WorkoutSetEntity(
            sessionId = sessionId,
            exerciseId = exercise.id,
            exerciseOrder = exerciseOrder,
            setNumber = setNumber,
            weightKg = prevMatch?.weightKg ?: 0.0,
            reps = 0,
            durationSeconds = prevMatch?.durationSeconds ?: 45,
            isWarmup = false,
            isCompleted = false,
            setType = SetType.WORKING,
            supersetGroup = supersetGroup
        )
        ExerciseTrackingType.CARDIO -> WorkoutSetEntity(
            sessionId = sessionId,
            exerciseId = exercise.id,
            exerciseOrder = exerciseOrder,
            setNumber = setNumber,
            weightKg = 0.0,
            reps = 0,
            durationSeconds = prevMatch?.durationSeconds ?: 900,
            distanceMeters = prevMatch?.distanceMeters ?: 2000.0,
            isWarmup = false,
            isCompleted = false,
            setType = SetType.WORKING,
            supersetGroup = supersetGroup
        )
        ExerciseTrackingType.WEIGHT_REPS -> WorkoutSetEntity(
            sessionId = sessionId,
            exerciseId = exercise.id,
            exerciseOrder = exerciseOrder,
            setNumber = setNumber,
            weightKg = prevMatch?.weightKg ?: 0.0,
            reps = prevMatch?.reps ?: defaultReps,
            isWarmup = false,
            isCompleted = false,
            setType = SetType.WORKING,
            supersetGroup = supersetGroup
        )
    }

    suspend fun addSetToExerciseInSession(
        sessionId: Long,
        exerciseId: Long,
        exerciseOrder: Int,
        setType: SetType = SetType.WORKING
    ) = db.withTransaction {
        val existingSets = workoutDao.getSetsForSession(sessionId)
            .filter { it.exerciseId == exerciseId && it.exerciseOrder == exerciseOrder }
        val nextSetNumber = (existingSets.maxOfOrNull { it.setNumber } ?: 0) + 1
        val templateSet = existingSets.lastOrNull()
        val initialWeightKg = if (setType == SetType.DROP_SET && (templateSet?.weightKg ?: 0.0) > 0.0) {
            kotlin.math.round((templateSet!!.weightKg * 0.8) * 2.0) / 2.0
        } else {
            templateSet?.weightKg ?: 0.0
        }
        workoutDao.insertSet(
            WorkoutSetEntity(
                sessionId = sessionId,
                exerciseId = exerciseId,
                exerciseOrder = exerciseOrder,
                setNumber = nextSetNumber,
                weightKg = initialWeightKg,
                reps = templateSet?.reps ?: 8,
                isWarmup = setType == SetType.WARMUP,
                setType = setType,
                supersetGroup = templateSet?.supersetGroup,
                durationSeconds = templateSet?.durationSeconds,
                distanceMeters = templateSet?.distanceMeters
            )
        )
    }

    suspend fun insertWarmupSets(
        sessionId: Long,
        exerciseId: Long,
        exerciseOrder: Int,
        warmups: List<WarmupSetPlan>
    ) = db.withTransaction {
        if (warmups.isEmpty()) return@withTransaction
        val existing = workoutDao.getSetsForSession(sessionId)
            .filter { it.exerciseId == exerciseId && it.exerciseOrder == exerciseOrder }
            .sortedBy { it.setNumber }
        val supersetGroup = existing.firstOrNull()?.supersetGroup

        // Remove existing uncompleted warmups so re-generating doesn't stack stale warmups
        val (warmupSets, nonWarmups) = existing.partition { it.isWarmup || it.setType == SetType.WARMUP }
        val (completedWarmups, pendingWarmups) = warmupSets.partition { it.isCompleted }
        pendingWarmups.forEach { workoutDao.deleteSetById(it.id) }

        val baseSetNum = completedWarmups.size
        val warmupEntities = warmups.mapIndexed { idx, plan ->
            WorkoutSetEntity(
                sessionId = sessionId,
                exerciseId = exerciseId,
                exerciseOrder = exerciseOrder,
                setNumber = baseSetNum + idx + 1,
                weightKg = plan.weightKg.coerceAtLeast(0.0),
                reps = plan.reps.coerceAtLeast(1),
                isWarmup = true,
                setType = SetType.WARMUP,
                supersetGroup = supersetGroup
            )
        }
        if (warmupEntities.isNotEmpty()) {
            workoutDao.insertSets(warmupEntities)
        }
        val shiftStart = baseSetNum + warmupEntities.size
        nonWarmups.forEachIndexed { idx, set ->
            val targetNumber = shiftStart + idx + 1
            if (set.setNumber != targetNumber) {
                workoutDao.updateSet(set.copy(setNumber = targetNumber))
            }
        }
    }

    suspend fun applyOverloadToUncompletedSets(
        sessionId: Long,
        exerciseId: Long,
        exerciseOrder: Int,
        suggestedWeightKg: Double,
        suggestedReps: Int
    ) = db.withTransaction {
        val sets = workoutDao.getSetsForSession(sessionId).filter {
            it.exerciseId == exerciseId &&
                it.exerciseOrder == exerciseOrder &&
                !it.isCompleted &&
                !it.isWarmup &&
                it.setType == SetType.WORKING
        }
        sets.forEach { set ->
            workoutDao.updateSet(
                set.copy(
                    weightKg = suggestedWeightKg.coerceAtLeast(0.0),
                    reps = suggestedReps.coerceAtLeast(1)
                )
            )
        }
    }

    suspend fun setExerciseSupersetGroup(
        sessionId: Long,
        exerciseOrder: Int,
        supersetGroup: Int?
    ) = db.withTransaction {
        workoutDao.updateExerciseSupersetGroup(sessionId, exerciseOrder, supersetGroup)
    }

    suspend fun updateSetValues(
        set: WorkoutSetEntity,
        weightKg: Double,
        reps: Int,
        rpe: Float?,
        setType: SetType,
        durationSeconds: Int? = set.durationSeconds,
        distanceMeters: Double? = set.distanceMeters
    ) = db.withTransaction {
        val stored = workoutDao.getSetById(set.id) ?: return@withTransaction
        val updated = stored.copy(
            weightKg = weightKg.coerceAtLeast(0.0),
            reps = reps.coerceAtLeast(0),
            rpe = rpe?.coerceIn(5.0f, 10.0f),
            isWarmup = setType == SetType.WARMUP,
            setType = setType,
            durationSeconds = durationSeconds?.coerceAtLeast(0),
            distanceMeters = distanceMeters?.coerceAtLeast(0.0)
        )
        workoutDao.updateSet(updated)
        if (updated.isCompleted || stored.hasAnyPr) {
            recalculatePrFlagsForExerciseLocked(updated.exerciseId)
        }
    }

    suspend fun toggleSetCompleted(set: WorkoutSetEntity): Boolean = db.withTransaction {
        val nowCompleted = !set.isCompleted
        val stored = workoutDao.getSetById(set.id) ?: return@withTransaction false
        val candidate = stored.copy(
            isCompleted = nowCompleted,
            completedAt = if (nowCompleted) System.currentTimeMillis() else null
        )

        val exercise = if (nowCompleted && !stored.isWarmup && stored.setType != SetType.WARMUP) {
            exerciseDao.getById(stored.exerciseId)
        } else null
        val prResult = if (exercise != null) {
            PrRecalculator.evaluateAgainstHistory(
                candidate = candidate,
                priorWorkingSets = workoutDao.getPreviousWorkingSetsForExercise(stored.exerciseId, stored.sessionId),
                equipment = exercise.equipment,
                latestBodyWeightKg = bodyMetricDao.getLatestWeightKg(),
                trackingType = exercise.trackingType
            )
        } else {
            PrEvaluationResult(false, false, false)
        }

        workoutDao.updateSet(
            candidate.copy(
                isPr = prResult.is1RmOrPeakPr,
                isRepPr = prResult.isRepPr,
                isVolumePr = prResult.isVolumePr
            )
        )
        if (!nowCompleted && stored.hasAnyPr) {
            recalculatePrFlagsForExerciseLocked(set.exerciseId)
        }
        nowCompleted
    }

    suspend fun deleteSet(setId: Long) = db.withTransaction {
        val existing = workoutDao.getSetById(setId) ?: return@withTransaction
        workoutDao.deleteSetById(setId)
        if (existing.hasAnyPr || existing.isCompleted) {
            recalculatePrFlagsForExerciseLocked(existing.exerciseId)
        }
    }

    suspend fun removeExerciseFromSession(sessionId: Long, exerciseId: Long, exerciseOrder: Int) =
        db.withTransaction {
            workoutDao.deleteExerciseFromSession(sessionId, exerciseId, exerciseOrder)
            recalculatePrFlagsForExerciseLocked(exerciseId)
        }

    suspend fun updateActiveSessionMeta(session: WorkoutSessionEntity, name: String, notes: String) {
        workoutDao.updateSession(
            session.copy(
                name = name.trim().ifBlank { session.name },
                notes = notes
            )
        )
    }

    suspend fun finishActiveWorkout(sessionId: Long, notes: String): WorkoutSessionEntity? =
        db.withTransaction {
            val sessionWithSets = workoutDao.getSessionWithSets(sessionId) ?: return@withTransaction null
            val completedVolume = sessionWithSets.sets
                .filter { it.set.isCompleted && !it.set.isWarmup }
                .sumOf { it.set.weightKg * it.set.reps }

            val finished = sessionWithSets.session.copy(
                finishedAt = System.currentTimeMillis(),
                notes = notes.trim(),
                totalVolumeKg = completedVolume
            )
            workoutDao.updateSession(finished)
            sessionWithSets.sets.map { it.exercise.id }.distinct().forEach { exId ->
                recalculatePrFlagsForExerciseLocked(exId)
            }
            finished
        }

    suspend fun discardActiveWorkout(sessionId: Long) {
        workoutDao.deleteSessionById(sessionId)
    }

    suspend fun deleteCompletedSession(sessionId: Long) = db.withTransaction {
        val affectedExerciseIds = workoutDao.getExerciseIdsForSession(sessionId)
        workoutDao.deleteSessionById(sessionId)
        affectedExerciseIds.forEach { exId ->
            recalculatePrFlagsForExerciseLocked(exId)
        }
    }

    /**
     * Re-inserts a previously deleted completed session snapshot and recalculates
     * personal records across every exercise in that session.
     */
    suspend fun restoreCompletedSession(snapshot: WorkoutSessionWithSets): Long = db.withTransaction {
        val newSessionId = workoutDao.insertSession(snapshot.session.copy(id = 0L))
        if (snapshot.sets.isNotEmpty()) {
            val copiedSets = snapshot.sets.map { item ->
                item.set.copy(id = 0L, sessionId = newSessionId)
            }
            workoutDao.insertSets(copiedSets)
            snapshot.sets.map { it.exercise.id }.distinct().forEach { exId ->
                recalculatePrFlagsForExerciseLocked(exId)
            }
        }
        newSessionId
    }

    internal suspend fun recalculatePrFlagsForExerciseLocked(exerciseId: Long) {
        val exercise = exerciseDao.getById(exerciseId) ?: return
        val latestBodyWeightKg = bodyMetricDao.getLatestWeightKg()
        val orderedSets = workoutDao.getSetsForExerciseChronological(exerciseId)
        val updates = PrRecalculator.computeUpdatedPrSets(
            chronologicalSets = orderedSets,
            equipment = exercise.equipment,
            latestBodyWeightKg = latestBodyWeightKg,
            trackingType = exercise.trackingType
        )
        updates.forEach { workoutDao.updateSet(it) }
    }
}
