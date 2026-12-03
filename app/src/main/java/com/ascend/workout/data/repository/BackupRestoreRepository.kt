package com.ascend.workout.data.repository

import androidx.room.withTransaction
import com.ascend.workout.data.local.AscendDatabase
import com.ascend.workout.data.local.entity.BodyMetricEntity
import com.ascend.workout.data.local.entity.ExerciseEntity
import com.ascend.workout.data.local.entity.RoutineExerciseEntity
import com.ascend.workout.data.local.entity.RoutineTemplateEntity
import com.ascend.workout.data.local.entity.WaterIntakeEntity
import com.ascend.workout.data.local.entity.WorkoutSessionEntity
import com.ascend.workout.data.local.entity.WorkoutSetEntity
import com.ascend.workout.domain.export.AscendBackupSnapshot
import com.ascend.workout.domain.model.Equipment
import com.ascend.workout.domain.model.ExerciseTrackingType
import com.ascend.workout.domain.model.MuscleGroup
import com.ascend.workout.domain.model.RoutineSource
import com.ascend.workout.domain.model.SetType

internal class BackupRestoreRepository(
    private val db: AscendDatabase,
    private val workoutSessions: WorkoutSessionRepository
) {
    private val exerciseDao = db.exerciseDao()
    private val routineDao = db.routineDao()
    private val workoutDao = db.workoutDao()
    private val bodyMetricDao = db.bodyMetricDao()
    private val waterIntakeDao = db.waterIntakeDao()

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
            workoutSessions.recalculatePrFlagsForExerciseLocked(exId)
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
