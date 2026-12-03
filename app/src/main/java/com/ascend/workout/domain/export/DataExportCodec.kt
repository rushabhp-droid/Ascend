package com.ascend.workout.domain.export

import com.ascend.workout.data.local.entity.BodyMetricEntity
import com.ascend.workout.data.local.entity.ExerciseEntity
import com.ascend.workout.data.local.entity.RoutineWithExercises
import com.ascend.workout.data.local.entity.WaterIntakeEntity
import com.ascend.workout.data.local.entity.WorkoutSessionWithSets
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class AscendBackupSnapshot(
    val schemaVersion: Int = DataExportCodec.CURRENT_SCHEMA_VERSION,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val appVersion: String = "",
    val exercises: List<ExportExercise> = emptyList(),
    val routines: List<ExportRoutine> = emptyList(),
    val workoutSessions: List<ExportSession> = emptyList(),
    val bodyMetrics: List<ExportBodyMetric> = emptyList(),
    val waterLogs: List<ExportWaterLog> = emptyList()
)

sealed interface BackupDecodeResult {
    data class Success(val snapshot: AscendBackupSnapshot) : BackupDecodeResult
    data class Error(val message: String) : BackupDecodeResult
}

@Serializable
data class ExportExercise(
    val id: Long,
    val name: String,
    val muscleGroup: String,
    val equipment: String,
    val isCustom: Boolean,
    val cueNotes: String = "",
    val trackingType: String = "WEIGHT_REPS"
)

@Serializable
data class ExportRoutine(
    val name: String,
    val splitTag: String,
    val description: String,
    val source: String,
    val exercises: List<ExportRoutineExercise>
)

@Serializable
data class ExportRoutineExercise(
    val exerciseName: String,
    val targetSets: Int,
    val targetRepMin: Int,
    val targetRepMax: Int,
    val restSeconds: Int,
    val supersetGroup: Int? = null
)

@Serializable
data class ExportSession(
    val name: String,
    val startedAt: Long,
    val finishedAt: Long?,
    val totalVolumeKg: Double,
    val notes: String,
    val sets: List<ExportSet>
)

@Serializable
data class ExportSet(
    val exerciseName: String,
    val setNumber: Int,
    val weightKg: Double,
    val reps: Int,
    val rpe: Float?,
    val isWarmup: Boolean,
    val isCompleted: Boolean,
    val isPr: Boolean,
    val setType: String = "WORKING",
    val supersetGroup: Int? = null,
    val durationSeconds: Int? = null,
    val distanceMeters: Double? = null,
    val isRepPr: Boolean = false,
    val isVolumePr: Boolean = false
)

@Serializable
data class ExportBodyMetric(
    val recordedAt: Long,
    val weightKg: Double?,
    val bodyFatPercent: Float?,
    val waistCm: Double?,
    val chestCm: Double?,
    val armCm: Double?,
    val thighCm: Double?,
    val notes: String
)

@Serializable
data class ExportWaterLog(
    val recordedAt: Long,
    val amountMl: Int
)

object DataExportCodec {
    const val CURRENT_SCHEMA_VERSION = 1
    private const val MAX_BACKUP_CHARS = 10_000_000

    private val prettyJson = Json { prettyPrint = true }
    private val lenientJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    fun encodeSnapshot(
        appVersion: String,
        exercises: List<ExerciseEntity>,
        routines: List<RoutineWithExercises>,
        sessions: List<WorkoutSessionWithSets>,
        bodyMetrics: List<BodyMetricEntity>,
        waterLogs: List<WaterIntakeEntity> = emptyList()
    ): String {
        val snapshot = AscendBackupSnapshot(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            exportedAtMillis = System.currentTimeMillis(),
            appVersion = appVersion,
            exercises = exercises.map {
                ExportExercise(
                    id = it.id,
                    name = it.name,
                    muscleGroup = it.muscleGroup.name,
                    equipment = it.equipment.name,
                    isCustom = it.isCustom,
                    cueNotes = it.cueNotes,
                    trackingType = it.trackingType.name
                )
            },
            routines = routines.map { rw ->
                ExportRoutine(
                    name = rw.routine.name,
                    splitTag = rw.routine.splitTag,
                    description = rw.routine.description,
                    source = rw.routine.source.name,
                    exercises = rw.exercises.sortedBy { it.routineExercise.orderIndex }.map {
                        ExportRoutineExercise(
                            exerciseName = it.exercise.name,
                            targetSets = it.routineExercise.targetSets,
                            targetRepMin = it.routineExercise.targetRepMin,
                            targetRepMax = it.routineExercise.targetRepMax,
                            restSeconds = it.routineExercise.restSeconds,
                            supersetGroup = it.routineExercise.supersetGroup
                        )
                    }
                )
            },
            workoutSessions = sessions.map { sw ->
                ExportSession(
                    name = sw.session.name,
                    startedAt = sw.session.startedAt,
                    finishedAt = sw.session.finishedAt,
                    totalVolumeKg = sw.session.totalVolumeKg,
                    notes = sw.session.notes,
                    sets = sw.sets
                        .sortedWith(compareBy({ it.set.exerciseOrder }, { it.set.setNumber }))
                        .map {
                            ExportSet(
                                exerciseName = it.exercise.name,
                                setNumber = it.set.setNumber,
                                weightKg = it.set.weightKg,
                                reps = it.set.reps,
                                rpe = it.set.rpe,
                                isWarmup = it.set.isWarmup,
                                isCompleted = it.set.isCompleted,
                                isPr = it.set.isPr,
                                setType = it.set.setType.name,
                                supersetGroup = it.set.supersetGroup,
                                durationSeconds = it.set.durationSeconds,
                                distanceMeters = it.set.distanceMeters,
                                isRepPr = it.set.isRepPr,
                                isVolumePr = it.set.isVolumePr
                            )
                        }
                )
            },
            bodyMetrics = bodyMetrics.map {
                ExportBodyMetric(
                    recordedAt = it.recordedAt,
                    weightKg = it.weightKg,
                    bodyFatPercent = it.bodyFatPercent,
                    waistCm = it.waistCm,
                    chestCm = it.chestCm,
                    armCm = it.armCm,
                    thighCm = it.thighCm,
                    notes = it.notes
                )
            },
            waterLogs = waterLogs.map {
                ExportWaterLog(
                    recordedAt = it.recordedAt,
                    amountMl = it.amountMl
                )
            }
        )
        return prettyJson.encodeToString(snapshot)
    }

    fun decodeAndValidate(rawJson: String): BackupDecodeResult {
        if (rawJson.length > MAX_BACKUP_CHARS) {
            return BackupDecodeResult.Error("Backup file exceeds the 10 MB size limit.")
        }
        val trimmed = rawJson.trim()
        if (trimmed.isBlank()) {
            return BackupDecodeResult.Error("Backup file is empty.")
        }
        val parsed = try {
            lenientJson.decodeFromString<AscendBackupSnapshot>(trimmed)
        } catch (e: Exception) {
            return BackupDecodeResult.Error("Invalid Ascend backup JSON: ${e.localizedMessage ?: "parse error"}")
        }
        if (parsed.schemaVersion !in 1..CURRENT_SCHEMA_VERSION) {
            return BackupDecodeResult.Error("Unsupported backup schema version: ${parsed.schemaVersion}.")
        }
        val validExercises = parsed.exercises
            .filter { it.name.isNotBlank() }
            .map { it.copy(name = it.name.trim()) }
        val validRoutines = parsed.routines
            .filter { it.name.isNotBlank() }
            .map { routine ->
                routine.copy(
                    name = routine.name.trim(),
                    exercises = routine.exercises.filter { it.exerciseName.isNotBlank() }.map { ex ->
                        val minR = ex.targetRepMin.coerceIn(1, 100)
                        ex.copy(
                            exerciseName = ex.exerciseName.trim(),
                            targetSets = ex.targetSets.coerceIn(1, 20),
                            targetRepMin = minR,
                            targetRepMax = ex.targetRepMax.coerceAtLeast(minR).coerceIn(1, 100),
                            restSeconds = ex.restSeconds.coerceIn(15, 600),
                            supersetGroup = ex.supersetGroup?.takeIf { it in 1..6 }
                        )
                    }
                )
            }
        val validSessions = parsed.workoutSessions
            .filter { it.name.isNotBlank() && it.startedAt > 0L }
            .map { session ->
                session.copy(
                    name = session.name.trim(),
                    totalVolumeKg = session.totalVolumeKg.coerceAtLeast(0.0),
                    sets = session.sets.filter { it.exerciseName.isNotBlank() }.map { set ->
                        set.copy(
                            exerciseName = set.exerciseName.trim(),
                            setNumber = set.setNumber.coerceAtLeast(1),
                            weightKg = set.weightKg.coerceAtLeast(0.0),
                            reps = set.reps.coerceAtLeast(0),
                            rpe = set.rpe?.coerceIn(5.0f, 10.0f),
                            supersetGroup = set.supersetGroup?.takeIf { it in 1..6 },
                            durationSeconds = set.durationSeconds?.takeIf { it >= 0 },
                            distanceMeters = set.distanceMeters?.takeIf { it >= 0.0 }
                        )
                    }
                )
            }
        val validMetrics = parsed.bodyMetrics
            .filter { it.recordedAt > 0L }
            .map { metric ->
                metric.copy(
                    weightKg = metric.weightKg?.takeIf { it > 0.0 },
                    bodyFatPercent = metric.bodyFatPercent?.takeIf { it in 1f..75f },
                    waistCm = metric.waistCm?.takeIf { it > 0.0 },
                    chestCm = metric.chestCm?.takeIf { it > 0.0 },
                    armCm = metric.armCm?.takeIf { it > 0.0 },
                    thighCm = metric.thighCm?.takeIf { it > 0.0 }
                )
            }
        val validWaterLogs = parsed.waterLogs
            .filter { it.recordedAt > 0L && it.amountMl > 0 }
            .map { it.copy(amountMl = it.amountMl.coerceIn(1, 5000)) }
        val totalItems = validExercises.size + validRoutines.size + validSessions.size + validMetrics.size + validWaterLogs.size
        if (totalItems == 0) {
            return BackupDecodeResult.Error("Backup contains no restorable exercises, routines, workouts, or body logs.")
        }
        return BackupDecodeResult.Success(
            parsed.copy(
                exercises = validExercises,
                routines = validRoutines,
                workoutSessions = validSessions,
                bodyMetrics = validMetrics,
                waterLogs = validWaterLogs
            )
        )
    }
}
