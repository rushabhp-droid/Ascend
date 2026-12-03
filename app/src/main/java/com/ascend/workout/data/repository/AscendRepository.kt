package com.ascend.workout.data.repository

import com.ascend.workout.data.local.AscendDatabase
import com.ascend.workout.data.local.entity.BodyMetricEntity
import com.ascend.workout.data.local.entity.ExerciseEntity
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
import com.ascend.workout.domain.util.WarmupSetPlan
import kotlinx.coroutines.flow.Flow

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

class AscendRepository(db: AscendDatabase) {
    private val exerciseAndRoutine = ExerciseAndRoutineRepository(db)
    private val workoutSessions = WorkoutSessionRepository(db)
    private val metricsAndHydration = MetricsAndHydrationRepository(db)
    private val backupRestore = BackupRestoreRepository(db, workoutSessions)

    suspend fun ensureSeeded() = exerciseAndRoutine.ensureSeeded()

    fun observeExercises(): Flow<List<ExerciseEntity>> = exerciseAndRoutine.observeExercises()

    suspend fun getAllExercisesOnce(): List<ExerciseEntity> = exerciseAndRoutine.getAllExercisesOnce()

    suspend fun createCustomExercise(
        name: String,
        muscleGroup: MuscleGroup,
        equipment: Equipment,
        instructions: String,
        defaultRestSeconds: Int,
        cueNotes: String = "",
        trackingType: ExerciseTrackingType = ExerciseTrackingType.WEIGHT_REPS
    ): Long = exerciseAndRoutine.createCustomExercise(
        name = name,
        muscleGroup = muscleGroup,
        equipment = equipment,
        instructions = instructions,
        defaultRestSeconds = defaultRestSeconds,
        cueNotes = cueNotes,
        trackingType = trackingType
    )

    suspend fun updateExerciseCueNotes(exerciseId: Long, cueNotes: String) =
        exerciseAndRoutine.updateExerciseCueNotes(exerciseId, cueNotes)

    suspend fun deleteExercise(exercise: ExerciseEntity) =
        exerciseAndRoutine.deleteExercise(exercise)

    fun observeRoutines(): Flow<List<RoutineWithExercises>> = exerciseAndRoutine.observeRoutines()

    suspend fun getRoutinesOnce(): List<RoutineWithExercises> = exerciseAndRoutine.getRoutinesOnce()

    suspend fun getActiveSessionOnce(): WorkoutSessionWithSets? =
        workoutSessions.getActiveSessionOnce()

    suspend fun getCompletedSessionsOnce(): List<WorkoutSessionWithSets> =
        workoutSessions.getCompletedSessionsOnce()

    suspend fun saveRoutine(
        routineId: Long?,
        name: String,
        description: String,
        splitTag: String,
        source: RoutineSource,
        items: List<RoutineExerciseInput>
    ): Long = exerciseAndRoutine.saveRoutine(
        routineId = routineId,
        name = name,
        description = description,
        splitTag = splitTag,
        source = source,
        items = items
    )

    suspend fun deleteRoutine(routineId: Long) = exerciseAndRoutine.deleteRoutine(routineId)

    suspend fun importAiRoutines(drafts: List<ParsedRoutineDraft>): List<Long> =
        exerciseAndRoutine.importAiRoutines(drafts)

    fun observeActiveSession(): Flow<WorkoutSessionWithSets?> =
        workoutSessions.observeActiveSession()

    fun observeCompletedSessions(): Flow<List<WorkoutSessionWithSets>> =
        workoutSessions.observeCompletedSessions()

    fun observeCompletedSetsForExercise(exerciseId: Long): Flow<List<WorkoutSetEntity>> =
        workoutSessions.observeCompletedSetsForExercise(exerciseId)

    suspend fun startEmptyWorkout(name: String = "Quick Workout"): Long =
        workoutSessions.startEmptyWorkout(name)

    suspend fun startWorkoutFromRoutine(routineId: Long): Long =
        workoutSessions.startWorkoutFromRoutine(routineId)

    suspend fun getLastSessionSetsForExercise(
        exerciseId: Long,
        excludeSessionId: Long = -1L
    ): List<WorkoutSetEntity> = workoutSessions.getLastSessionSetsForExercise(exerciseId, excludeSessionId)

    suspend fun addExerciseToActiveSession(sessionId: Long, exerciseId: Long) =
        workoutSessions.addExerciseToActiveSession(sessionId, exerciseId)

    suspend fun swapExerciseInSession(
        sessionId: Long,
        oldExerciseId: Long,
        exerciseOrder: Int,
        newExerciseId: Long
    ) = workoutSessions.swapExerciseInSession(
        sessionId = sessionId,
        oldExerciseId = oldExerciseId,
        exerciseOrder = exerciseOrder,
        newExerciseId = newExerciseId
    )

    suspend fun moveExerciseInSession(
        sessionId: Long,
        fromOrder: Int,
        toOrder: Int
    ) = workoutSessions.moveExerciseInSession(sessionId, fromOrder, toOrder)

    suspend fun syncSessionStructureToRoutine(sessionId: Long, routineId: Long) =
        workoutSessions.syncSessionStructureToRoutine(sessionId, routineId)

    suspend fun addSetToExerciseInSession(
        sessionId: Long,
        exerciseId: Long,
        exerciseOrder: Int,
        setType: SetType = SetType.WORKING
    ) = workoutSessions.addSetToExerciseInSession(
        sessionId = sessionId,
        exerciseId = exerciseId,
        exerciseOrder = exerciseOrder,
        setType = setType
    )

    suspend fun insertWarmupSets(
        sessionId: Long,
        exerciseId: Long,
        exerciseOrder: Int,
        warmups: List<WarmupSetPlan>
    ) = workoutSessions.insertWarmupSets(
        sessionId = sessionId,
        exerciseId = exerciseId,
        exerciseOrder = exerciseOrder,
        warmups = warmups
    )

    suspend fun applyOverloadToUncompletedSets(
        sessionId: Long,
        exerciseId: Long,
        exerciseOrder: Int,
        suggestedWeightKg: Double,
        suggestedReps: Int
    ) = workoutSessions.applyOverloadToUncompletedSets(
        sessionId = sessionId,
        exerciseId = exerciseId,
        exerciseOrder = exerciseOrder,
        suggestedWeightKg = suggestedWeightKg,
        suggestedReps = suggestedReps
    )

    suspend fun setExerciseSupersetGroup(
        sessionId: Long,
        exerciseOrder: Int,
        supersetGroup: Int?
    ) = workoutSessions.setExerciseSupersetGroup(sessionId, exerciseOrder, supersetGroup)

    suspend fun updateSetValues(
        set: WorkoutSetEntity,
        weightKg: Double,
        reps: Int,
        rpe: Float?,
        setType: SetType,
        durationSeconds: Int? = set.durationSeconds,
        distanceMeters: Double? = set.distanceMeters
    ) = workoutSessions.updateSetValues(
        set = set,
        weightKg = weightKg,
        reps = reps,
        rpe = rpe,
        setType = setType,
        durationSeconds = durationSeconds,
        distanceMeters = distanceMeters
    )

    suspend fun toggleSetCompleted(set: WorkoutSetEntity): Boolean =
        workoutSessions.toggleSetCompleted(set)

    suspend fun deleteSet(setId: Long) = workoutSessions.deleteSet(setId)

    suspend fun removeExerciseFromSession(sessionId: Long, exerciseId: Long, exerciseOrder: Int) =
        workoutSessions.removeExerciseFromSession(sessionId, exerciseId, exerciseOrder)

    suspend fun updateActiveSessionMeta(session: WorkoutSessionEntity, name: String, notes: String) =
        workoutSessions.updateActiveSessionMeta(session, name, notes)

    suspend fun finishActiveWorkout(sessionId: Long, notes: String): WorkoutSessionEntity? =
        workoutSessions.finishActiveWorkout(sessionId, notes)

    suspend fun discardActiveWorkout(sessionId: Long) =
        workoutSessions.discardActiveWorkout(sessionId)

    suspend fun deleteCompletedSession(sessionId: Long) =
        workoutSessions.deleteCompletedSession(sessionId)

    /**
     * Re-inserts a previously deleted completed session snapshot and recalculates
     * personal records across every exercise in that session.
     */
    suspend fun restoreCompletedSession(snapshot: WorkoutSessionWithSets): Long =
        workoutSessions.restoreCompletedSession(snapshot)

    fun observeBodyMetrics(): Flow<List<BodyMetricEntity>> =
        metricsAndHydration.observeBodyMetrics()

    suspend fun getBodyMetricsOnce(): List<BodyMetricEntity> =
        metricsAndHydration.getBodyMetricsOnce()

    fun observeWaterTotal(start: Long, end: Long): Flow<Int> =
        metricsAndHydration.observeWaterTotal(start, end)

    fun observeWaterIntakeForRange(
        startInclusive: Long,
        endExclusive: Long
    ): Flow<List<WaterIntakeEntity>> =
        metricsAndHydration.observeWaterIntakeForRange(startInclusive, endExclusive)

    suspend fun getWaterLogsOnce(): List<WaterIntakeEntity> =
        metricsAndHydration.getWaterLogsOnce()

    suspend fun logWaterIntake(
        amountMl: Int,
        recordedAtMillis: Long = System.currentTimeMillis()
    ): Long = metricsAndHydration.logWaterIntake(amountMl, recordedAtMillis)

    suspend fun deleteWaterIntake(id: Long) = metricsAndHydration.deleteWaterIntake(id)

    suspend fun logBodyMetric(
        weightKg: Double?,
        bodyFatPercent: Float?,
        waistCm: Double?,
        chestCm: Double?,
        armCm: Double?,
        thighCm: Double?,
        notes: String,
        recordedAtMillis: Long = System.currentTimeMillis()
    ): Long = metricsAndHydration.logBodyMetric(
        weightKg = weightKg,
        bodyFatPercent = bodyFatPercent,
        waistCm = waistCm,
        chestCm = chestCm,
        armCm = armCm,
        thighCm = thighCm,
        notes = notes,
        recordedAtMillis = recordedAtMillis
    )

    suspend fun deleteBodyMetric(id: Long) = metricsAndHydration.deleteBodyMetric(id)

    suspend fun seedBaselineBodyWeightIfEmpty(weightKg: Double) =
        metricsAndHydration.seedBaselineBodyWeightIfEmpty(weightKg)

    suspend fun restoreBackupSnapshot(
        snapshot: AscendBackupSnapshot,
        replaceAll: Boolean
    ): BackupRestoreSummary = backupRestore.restoreBackupSnapshot(snapshot, replaceAll)
}
