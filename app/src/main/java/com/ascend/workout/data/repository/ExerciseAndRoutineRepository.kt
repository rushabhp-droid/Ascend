package com.ascend.workout.data.repository

import androidx.room.withTransaction
import com.ascend.workout.data.local.AscendDatabase
import com.ascend.workout.data.local.SeedData
import com.ascend.workout.data.local.entity.ExerciseEntity
import com.ascend.workout.data.local.entity.RoutineExerciseEntity
import com.ascend.workout.data.local.entity.RoutineTemplateEntity
import com.ascend.workout.data.local.entity.RoutineWithExercises
import com.ascend.workout.domain.ai.ParsedRoutineDraft
import com.ascend.workout.domain.model.Equipment
import com.ascend.workout.domain.model.ExerciseTrackingType
import com.ascend.workout.domain.model.MuscleGroup
import com.ascend.workout.domain.model.RoutineSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class ExerciseAndRoutineRepository(private val db: AscendDatabase) {
    private val exerciseDao = db.exerciseDao()
    private val routineDao = db.routineDao()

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
}
