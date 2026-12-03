package com.ascend.workout.data.repository

import androidx.room.withTransaction
import com.ascend.workout.data.local.AscendDatabase
import com.ascend.workout.data.local.SeedData
import com.ascend.workout.data.local.entity.BodyMetricEntity
import com.ascend.workout.data.local.entity.ExerciseEntity
import com.ascend.workout.data.local.entity.RoutineExerciseEntity
import com.ascend.workout.data.local.entity.RoutineTemplateEntity
import com.ascend.workout.data.local.entity.RoutineWithExercises
import com.ascend.workout.data.local.entity.WaterIntakeEntity
import com.ascend.workout.data.local.entity.WorkoutSessionEntity
import com.ascend.workout.data.local.entity.WorkoutSessionWithSets
import com.ascend.workout.data.local.entity.WorkoutSetEntity
import com.ascend.workout.domain.ai.ParsedRoutineDraft
import com.ascend.workout.domain.export.AscendBackupSnapshot
import com.ascend.workout.domain.model.Equipment
import com.ascend.workout.domain.model.ExerciseTrackingType
import com.ascend.workout.domain.model.MuscleGroup
import com.ascend.workout.domain.model.RoutineSource
import com.ascend.workout.domain.model.SetType
import com.ascend.workout.domain.util.PrRecalculator
import com.ascend.workout.domain.util.WarmupSetPlan
import com.ascend.workout.domain.util.WaterCalculator
import com.ascend.workout.domain.util.WorkoutMath
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class RoutineExerciseInput(
    val exerciseId: Long,
    val targetSets: Int,
    val targetRepMin: Int,
    val targetRepMax: Int,
    val restSeconds: Int,
    val notes: String = "",
    val supersetGroup: Int? = null
)

data class BackupRestoreSummary(
    val exercises: Int,
    val routines: Int,
    val sessions: Int,
    val bodyMetrics: Int,
    val waterLogs: Int = 0
)

class AscendRepository(private val db: AscendDatabase) {
    private val exerciseDao = db.exerciseDao()
    private val routineDao = db.routineDao()
    private val workoutDao = db.workoutDao()
    private val bodyMetricDao = db.bodyMetricDao()
    private val waterIntakeDao = db.waterIntakeDao()

    private val seedMutex = Mutex()
    @Volatile
    private var seeded = false

    suspend fun ensureSeeded() {
        if (seeded) return
        seedMutex.withLock {
            if (seeded) return
            db.withTransaction {
                if (exerciseDao.count() == 0) {
                    exerciseDao.insertAll(SeedData.defaultExercises)
                }
                if (routineDao.count() == 0) {
                    val baseTime = System.currentTimeMillis()
                    val allExercises = exerciseDao.getAllOnce().associateBy { it.name.lowercase() }
                    SeedData.defaultRoutines.forEachIndexed { rIndex, preset ->
                        val routineId = routineDao.insertRoutine(
                            RoutineTemplateEntity(
                                name = preset.name,
                                description = preset.description,
                                splitTag = preset.splitTag,
                                source = RoutineSource.PRESET,
                                createdAt = baseTime + rIndex,
                                updatedAt = baseTime + rIndex
                            )
                        )
                        val routineExercises = preset.exercises.mapIndexedNotNull { index, spec ->
                            val ex = allExercises[spec.exerciseName.lowercase()] ?: return@mapIndexedNotNull null
                            RoutineExerciseEntity(
                                routineId = routineId,
                                exerciseId = ex.id,
                                orderIndex = index,
                                targetSets = spec.sets,
                                targetRepMin = spec.repMin,
                                targetRepMax = spec.repMax,
                                restSeconds = spec.restSeconds
                            )
                        }
                        if (routineExercises.isNotEmpty()) {
                            routineDao.insertRoutineExercises(routineExercises)
                        }
                    }
                }
            }
            seeded = true
        }
    }

    fun observeExercises(): Flow<List<ExerciseEntity>> = exerciseDao.observeAll()

    suspend fun getAllExercisesOnce(): List<ExerciseEntity> = exerciseDao.getAllOnce()

    suspend fun createCustomExercise(
        name: String,
        muscleGroup: MuscleGroup,
        equipment: Equipment,
        instructions: String,
        defaultRestSeconds: Int,
        cueNotes: String = "",
        trackingType: ExerciseTrackingType = ExerciseTrackingType.WEIGHT_REPS
    ): Long {
        return exerciseDao.insert(
            ExerciseEntity(
                name = name.trim(),
                muscleGroup = muscleGroup,
                equipment = equipment,
                instructions = instructions.trim(),
                isCustom = true,
                defaultRestSeconds = defaultRestSeconds.coerceIn(15, 600),
                cueNotes = cueNotes.trim(),
                trackingType = trackingType
            )
        )
    }

    suspend fun updateExerciseCueNotes(exerciseId: Long, cueNotes: String) = db.withTransaction {
        val existing = exerciseDao.getById(exerciseId) ?: return@withTransaction
        exerciseDao.update(existing.copy(cueNotes = cueNotes.trim()))
    }

    suspend fun deleteExercise(exercise: ExerciseEntity) {
        if (exercise.isCustom) {
            exerciseDao.delete(exercise)
        }
    }

    fun observeRoutines(): Flow<List<RoutineWithExercises>> = routineDao.observeRoutinesWithExercises()

    suspend fun getRoutinesOnce(): List<RoutineWithExercises> = routineDao.getRoutinesOnce()

    suspend fun getActiveSessionOnce(): WorkoutSessionWithSets? = workoutDao.getActiveSessionOnce()

    suspend fun getCompletedSessionsOnce(): List<WorkoutSessionWithSets> =
        workoutDao.getCompletedSessionsOnce()

    suspend fun getRoutineById(routineId: Long): RoutineWithExercises? =
        routineDao.getRoutineWithExercises(routineId)

    suspend fun saveRoutine(
        routineId: Long?,
        name: String,
        description: String,
        splitTag: String,
        source: RoutineSource,
        items: List<RoutineExerciseInput>
    ): Long = db.withTransaction {
        val now = System.currentTimeMillis()
        val id = if (routineId == null) {
            routineDao.insertRoutine(
                RoutineTemplateEntity(
                    name = name.trim(),
                    description = description.trim(),
                    splitTag = splitTag.trim().ifBlank { "Custom" },
                    source = source,
                    createdAt = now,
                    updatedAt = now
                )
            )
        } else {
            val existing = routineDao.getRoutineWithExercises(routineId)?.routine
            routineDao.updateRoutine(
                RoutineTemplateEntity(
                    id = routineId,
                    name = name.trim(),
                    description = description.trim(),
                    splitTag = splitTag.trim().ifBlank { "Custom" },
                    source = existing?.source ?: source,
                    createdAt = existing?.createdAt ?: now,
                    updatedAt = now
                )
            )
            routineDao.deleteRoutineExercises(routineId)
            routineId
        }

        val entities = items.mapIndexed { index, item ->
            RoutineExerciseEntity(
                routineId = id,
                exerciseId = item.exerciseId,
                orderIndex = index,
                targetSets = item.targetSets.coerceIn(1, 20),
                targetRepMin = item.targetRepMin.coerceIn(1, 100),
                targetRepMax = item.targetRepMax.coerceAtLeast(item.targetRepMin).coerceIn(1, 100),
                restSeconds = item.restSeconds.coerceIn(15, 600),
                notes = item.notes.trim(),
                supersetGroup = item.supersetGroup
            )
        }
        routineDao.insertRoutineExercises(entities)
        id
    }

    suspend fun deleteRoutine(routineId: Long) {
        routineDao.deleteRoutineById(routineId)
    }

    suspend fun importAiRoutines(drafts: List<ParsedRoutineDraft>): List<Long> = db.withTransaction {
        val existingByName = exerciseDao.getAllOnce().associateBy { it.name.trim().lowercase() }.toMutableMap()
        val createdIds = mutableListOf<Long>()
        val baseTime = System.currentTimeMillis()

        drafts.forEachIndexed { rIndex, draft ->
            val routineId = routineDao.insertRoutine(
                RoutineTemplateEntity(
                    name = draft.name.trim(),
                    description = draft.description.trim(),
                    splitTag = draft.splitTag.trim().ifBlank { "AI Plan" },
                    source = RoutineSource.AI_JSON,
                    createdAt = baseTime + rIndex,
                    updatedAt = baseTime + rIndex
                )
            )
            val routineExercises = draft.exercises.mapIndexed { index, exDraft ->
                val lookupKey = exDraft.name.trim().lowercase()
                val existing = existingByName[lookupKey]
                val exerciseId = if (existing != null) {
                    existing.id
                } else {
                    val created = ExerciseEntity(
                        name = exDraft.name.trim(),
                        muscleGroup = exDraft.muscleGroup,
                        equipment = exDraft.equipment,
                        instructions = exDraft.notes.trim(),
                        isCustom = true,
                        defaultRestSeconds = exDraft.restSeconds,
                        trackingType = exDraft.trackingType
                    )
                    val newId = exerciseDao.insert(created)
                    existingByName[lookupKey] = created.copy(id = newId)
                    newId
                }
                RoutineExerciseEntity(
                    routineId = routineId,
                    exerciseId = exerciseId,
                    orderIndex = index,
                    targetSets = exDraft.targetSets,
                    targetRepMin = exDraft.targetRepMin,
                    targetRepMax = exDraft.targetRepMax,
                    restSeconds = exDraft.restSeconds,
                    notes = exDraft.notes.trim(),
                    supersetGroup = exDraft.supersetGroup
                )
            }
            routineDao.insertRoutineExercises(routineExercises)
            createdIds.add(routineId)
        }
        createdIds
    }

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
    ): List<WorkoutSetEntity> {
        val allPrev = workoutDao.getPreviousWorkingSetsForExercise(exerciseId, excludeSessionId)
        val latestSessionId = allPrev.firstOrNull()?.sessionId ?: return emptyList()
        return allPrev.filter { it.sessionId == latestSessionId }.sortedBy { it.setNumber }
    }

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
        existing.filter { (it.isWarmup || it.setType == SetType.WARMUP) && !it.isCompleted }
            .forEach { workoutDao.deleteSetById(it.id) }

        val remaining = workoutDao.getSetsForSession(sessionId)
            .filter { it.exerciseId == exerciseId && it.exerciseOrder == exerciseOrder }
            .sortedBy { it.setNumber }

        val completedWarmups = remaining.filter { it.isWarmup || it.setType == SetType.WARMUP }
        val nonWarmups = remaining.filterNot { it.isWarmup || it.setType == SetType.WARMUP }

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
        val updated = set.copy(
            weightKg = weightKg.coerceAtLeast(0.0),
            reps = reps.coerceAtLeast(0),
            rpe = rpe?.coerceIn(5.0f, 10.0f),
            isWarmup = setType == SetType.WARMUP,
            setType = setType,
            durationSeconds = durationSeconds?.coerceAtLeast(0),
            distanceMeters = distanceMeters?.coerceAtLeast(0.0)
        )
        workoutDao.updateSet(updated)
        if (updated.isCompleted || set.hasAnyPr) {
            recalculatePrFlagsForExerciseLocked(updated.exerciseId)
        }
    }

    suspend fun toggleSetCompleted(set: WorkoutSetEntity): Boolean = db.withTransaction {
        val nowCompleted = !set.isCompleted
        val exercise = exerciseDao.getById(set.exerciseId)
        val latestBodyWeightKg = bodyMetricDao.getLatestWeightKg()
        val candidate = set.copy(
            isCompleted = nowCompleted,
            completedAt = if (nowCompleted) System.currentTimeMillis() else null
        )

        val prResult = if (nowCompleted && exercise != null) {
            val historical = workoutDao.getPreviousWorkingSetsForExercise(
                exerciseId = set.exerciseId,
                excludeSessionId = set.sessionId
            )
            PrRecalculator.evaluateAgainstHistory(
                candidate = candidate,
                priorWorkingSets = historical,
                equipment = exercise.equipment,
                latestBodyWeightKg = latestBodyWeightKg,
                trackingType = exercise.trackingType
            )
        } else {
            com.ascend.workout.domain.util.PrEvaluationResult(
                is1RmOrPeakPr = false,
                isRepPr = false,
                isVolumePr = false
            )
        }

        workoutDao.updateSet(
            candidate.copy(
                isPr = prResult.is1RmOrPeakPr,
                isRepPr = prResult.isRepPr,
                isVolumePr = prResult.isVolumePr
            )
        )
        if (!nowCompleted && set.hasAnyPr) {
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

    private suspend fun recalculatePrFlagsForExerciseLocked(exerciseId: Long) {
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

    fun observeBodyMetrics(): Flow<List<BodyMetricEntity>> = bodyMetricDao.observeAll()

    suspend fun getBodyMetricsOnce(): List<BodyMetricEntity> = bodyMetricDao.getAllOnce()

    fun observeWaterIntakeForRange(
        startInclusive: Long,
        endExclusive: Long
    ): Flow<List<WaterIntakeEntity>> = waterIntakeDao.observeForRange(startInclusive, endExclusive)

    suspend fun getWaterLogsOnce(): List<WaterIntakeEntity> = waterIntakeDao.getAllOnce()

    suspend fun logWaterIntake(
        amountMl: Int,
        recordedAtMillis: Long = System.currentTimeMillis()
    ): Long {
        val clamped = amountMl.coerceIn(
            WaterCalculator.MIN_LOG_AMOUNT_ML,
            WaterCalculator.MAX_LOG_AMOUNT_ML
        )
        return waterIntakeDao.insert(
            WaterIntakeEntity(
                recordedAt = recordedAtMillis,
                amountMl = clamped
            )
        )
    }

    suspend fun deleteWaterIntake(id: Long) {
        waterIntakeDao.deleteById(id)
    }

    suspend fun logBodyMetric(
        weightKg: Double?,
        bodyFatPercent: Float?,
        waistCm: Double?,
        chestCm: Double?,
        armCm: Double?,
        thighCm: Double?,
        notes: String,
        recordedAtMillis: Long = System.currentTimeMillis()
    ): Long {
        return bodyMetricDao.insert(
            BodyMetricEntity(
                recordedAt = recordedAtMillis,
                weightKg = weightKg,
                bodyFatPercent = bodyFatPercent,
                waistCm = waistCm,
                chestCm = chestCm,
                armCm = armCm,
                thighCm = thighCm,
                notes = notes.trim()
            )
        )
    }

    suspend fun deleteBodyMetric(id: Long) {
        bodyMetricDao.deleteById(id)
    }

    suspend fun seedBaselineBodyWeightIfEmpty(weightKg: Double) {
        if (weightKg <= 0.0) return
        val existingWithWeight = bodyMetricDao.getAllOnce().any { it.weightKg != null }
        if (!existingWithWeight) {
            bodyMetricDao.insert(
                BodyMetricEntity(
                    recordedAt = System.currentTimeMillis(),
                    weightKg = weightKg,
                    notes = "Starting baseline"
                )
            )
        }
    }

    suspend fun restoreBackupSnapshot(
        snapshot: AscendBackupSnapshot,
        replaceAll: Boolean
    ): BackupRestoreSummary = db.withTransaction {
        if (replaceAll) {
            workoutDao.deleteAllSessions()
            routineDao.deleteAllRoutines()
            bodyMetricDao.deleteAll()
            waterIntakeDao.deleteAll()
            exerciseDao.deleteAll()
        }

        val exercisesByKey = exerciseDao.getAllOnce()
            .associateBy { it.name.trim().lowercase() }
            .toMutableMap()
        var insertedExercises = 0

        snapshot.exercises.forEach { ex ->
            val key = ex.name.trim().lowercase()
            if (key.isNotBlank() && key !in exercisesByKey) {
                val entity = ExerciseEntity(
                    name = ex.name.trim(),
                    muscleGroup = MuscleGroup.fromFlexible(ex.muscleGroup),
                    equipment = Equipment.fromFlexible(ex.equipment),
                    isCustom = ex.isCustom,
                    cueNotes = ex.cueNotes.trim(),
                    trackingType = ExerciseTrackingType.fromRaw(ex.trackingType)
                )
                val newId = exerciseDao.insert(entity)
                exercisesByKey[key] = entity.copy(id = newId)
                insertedExercises++
            }
        }

        suspend fun resolveOrCreateExerciseId(name: String): Long {
            val trimmed = name.trim()
            val key = trimmed.lowercase()
            exercisesByKey[key]?.let { return it.id }
            val created = ExerciseEntity(
                name = trimmed,
                muscleGroup = MuscleGroup.FULL_BODY,
                equipment = Equipment.OTHER,
                isCustom = true
            )
            val newId = exerciseDao.insert(created)
            exercisesByKey[key] = created.copy(id = newId)
            insertedExercises++
            return newId
        }

        val existingRoutines = routineDao.getRoutinesOnce()
            .map { it.routine.name.trim().lowercase() to it.routine.splitTag.trim().lowercase() }
            .toMutableSet()
        var insertedRoutines = 0
        val baseTime = System.currentTimeMillis()

        snapshot.routines.forEachIndexed { rIdx, r ->
            val routineKey = r.name.trim().lowercase() to r.splitTag.trim().lowercase()
            if (!replaceAll && routineKey in existingRoutines) {
                return@forEachIndexed
            }
            val routineId = routineDao.insertRoutine(
                RoutineTemplateEntity(
                    name = r.name.trim(),
                    description = r.description.trim(),
                    splitTag = r.splitTag.trim().ifBlank { "Custom" },
                    source = RoutineSource.entries.firstOrNull { it.name == r.source } ?: RoutineSource.MANUAL,
                    createdAt = baseTime + rIdx,
                    updatedAt = baseTime + rIdx
                )
            )
            val routineExercises = r.exercises.mapIndexed { idx, re ->
                val exId = resolveOrCreateExerciseId(re.exerciseName)
                RoutineExerciseEntity(
                    routineId = routineId,
                    exerciseId = exId,
                    orderIndex = idx,
                    targetSets = re.targetSets,
                    targetRepMin = re.targetRepMin,
                    targetRepMax = re.targetRepMax,
                    restSeconds = re.restSeconds,
                    supersetGroup = re.supersetGroup
                )
            }
            if (routineExercises.isNotEmpty()) {
                routineDao.insertRoutineExercises(routineExercises)
            }
            existingRoutines.add(routineKey)
            insertedRoutines++
        }

        val existingMetrics = bodyMetricDao.getAllOnce().map { it.recordedAt }.toMutableList()
        var insertedMetrics = 0
        snapshot.bodyMetrics.forEach { m ->
            val isDuplicate = !replaceAll && existingMetrics.any { kotlin.math.abs(it - m.recordedAt) <= 1000L }
            if (!isDuplicate) {
                bodyMetricDao.insert(
                    BodyMetricEntity(
                        recordedAt = m.recordedAt,
                        weightKg = m.weightKg,
                        bodyFatPercent = m.bodyFatPercent,
                        waistCm = m.waistCm,
                        chestCm = m.chestCm,
                        armCm = m.armCm,
                        thighCm = m.thighCm,
                        notes = m.notes.trim()
                    )
                )
                existingMetrics.add(m.recordedAt)
                insertedMetrics++
            }
        }

        val existingSessions = workoutDao.getCompletedSessionsOnce()
            .map { it.session.startedAt to it.session.name.trim().lowercase() }
            .toMutableSet()
        var insertedSessions = 0
        val affectedExerciseIds = mutableSetOf<Long>()

        snapshot.workoutSessions.forEach { s ->
            val sessionKey = s.startedAt to s.name.trim().lowercase()
            if (!replaceAll && sessionKey in existingSessions) {
                return@forEach
            }
            val sessionId = workoutDao.insertSession(
                WorkoutSessionEntity(
                    routineId = null,
                    name = s.name.trim(),
                    startedAt = s.startedAt,
                    finishedAt = s.finishedAt ?: s.startedAt,
                    notes = s.notes.trim(),
                    totalVolumeKg = s.totalVolumeKg
                )
            )
            var currentOrder = -1
            var lastExerciseName = ""
            val sets = s.sets.map { st ->
                val normalized = st.exerciseName.trim()
                if (!normalized.equals(lastExerciseName, ignoreCase = true)) {
                    currentOrder++
                    lastExerciseName = normalized
                }
                val exId = resolveOrCreateExerciseId(normalized)
                affectedExerciseIds.add(exId)
                val parsedType = SetType.fromRaw(st.setType)
                val isWarmup = st.isWarmup || parsedType == SetType.WARMUP
                WorkoutSetEntity(
                    sessionId = sessionId,
                    exerciseId = exId,
                    exerciseOrder = currentOrder,
                    setNumber = st.setNumber,
                    weightKg = st.weightKg,
                    reps = st.reps,
                    rpe = st.rpe,
                    isWarmup = isWarmup,
                    isCompleted = st.isCompleted,
                    completedAt = if (st.isCompleted) (s.finishedAt ?: s.startedAt) else null,
                    isPr = st.isPr,
                    setType = if (isWarmup) SetType.WARMUP else parsedType,
                    supersetGroup = st.supersetGroup,
                    durationSeconds = st.durationSeconds,
                    distanceMeters = st.distanceMeters,
                    isRepPr = st.isRepPr,
                    isVolumePr = st.isVolumePr
                )
            }
            if (sets.isNotEmpty()) {
                workoutDao.insertSets(sets)
            }
            existingSessions.add(sessionKey)
            insertedSessions++
        }

        affectedExerciseIds.forEach { exId ->
            recalculatePrFlagsForExerciseLocked(exId)
        }

        val existingWaterTimes = waterIntakeDao.getAllOnce().map { it.recordedAt }.toMutableList()
        var insertedWaterLogs = 0
        snapshot.waterLogs.forEach { wl ->
            val isDuplicate = !replaceAll && existingWaterTimes.any { kotlin.math.abs(it - wl.recordedAt) <= 1000L }
            if (!isDuplicate && wl.amountMl > 0) {
                waterIntakeDao.insert(
                    WaterIntakeEntity(
                        recordedAt = wl.recordedAt,
                        amountMl = wl.amountMl.coerceIn(50, 5000)
                    )
                )
                existingWaterTimes.add(wl.recordedAt)
                insertedWaterLogs++
            }
        }

        BackupRestoreSummary(
            exercises = insertedExercises,
            routines = insertedRoutines,
            sessions = insertedSessions,
            bodyMetrics = insertedMetrics,
            waterLogs = insertedWaterLogs
        )
    }
}
