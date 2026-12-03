package com.ascend.workout.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Mass
import com.ascend.workout.data.local.entity.WorkoutSessionEntity
import com.ascend.workout.data.preferences.UserPreferences
import com.ascend.workout.data.repository.AscendRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

enum class HealthConnectStatus {
    AVAILABLE,
    UPDATE_REQUIRED,
    UNAVAILABLE
}

data class HealthSyncSummary(
    val exportedWorkouts: Int = 0,
    val exportedWeights: Int = 0,
    val importedWeights: Int = 0,
    val externalWorkoutsSeen: Int = 0,
    val message: String
)

class HealthConnectSyncManager(
    private val context: Context,
    private val preferences: UserPreferences,
    private val repository: AscendRepository
) {
    val permissions: Set<String> = setOf(
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getWritePermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(WeightRecord::class),
        HealthPermission.getWritePermission(WeightRecord::class)
    )

    fun getAvailability(): HealthConnectStatus {
        return when (HealthConnectClient.getSdkStatus(context)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectStatus.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectStatus.UPDATE_REQUIRED
            else -> HealthConnectStatus.UNAVAILABLE
        }
    }

    suspend fun hasAllPermissions(): Boolean = withContext(Dispatchers.IO) {
        if (getAvailability() != HealthConnectStatus.AVAILABLE) return@withContext false
        runCatching {
            val client = HealthConnectClient.getOrCreate(context)
            client.permissionController.getGrantedPermissions().containsAll(permissions)
        }.getOrDefault(false)
    }

    suspend fun syncSessionIfAutoEnabled(session: WorkoutSessionEntity) {
        if (!preferences.settings.value.healthConnectAutoSync) return
        if (!hasAllPermissions()) return
        runCatching {
            val client = HealthConnectClient.getOrCreate(context)
            client.insertRecords(listOf(buildExerciseRecord(session)))
            preferences.setLastHealthSyncAt(System.currentTimeMillis())
        }
    }

    suspend fun syncBodyWeightIfAutoEnabled(metricId: Long, weightKg: Double, recordedAtMillis: Long) {
        if (!preferences.settings.value.healthConnectAutoSync) return
        if (weightKg <= 0.0) return
        if (!hasAllPermissions()) return
        runCatching {
            val client = HealthConnectClient.getOrCreate(context)
            client.insertRecords(listOf(buildWeightRecord(metricId, weightKg, recordedAtMillis)))
            preferences.setLastHealthSyncAt(System.currentTimeMillis())
        }
    }

    suspend fun syncAllNow(): HealthSyncSummary = withContext(Dispatchers.IO) {
        when (getAvailability()) {
            HealthConnectStatus.UNAVAILABLE -> return@withContext HealthSyncSummary(
                message = "Health Connect is unavailable on this device."
            )
            HealthConnectStatus.UPDATE_REQUIRED -> return@withContext HealthSyncSummary(
                message = "Health Connect provider needs to be installed or updated."
            )
            HealthConnectStatus.AVAILABLE -> Unit
        }

        val client = HealthConnectClient.getOrCreate(context)
        val granted = client.permissionController.getGrantedPermissions()
        val canWriteWorkout = HealthPermission.getWritePermission(ExerciseSessionRecord::class) in granted
        val canReadWorkout = HealthPermission.getReadPermission(ExerciseSessionRecord::class) in granted
        val canWriteWeight = HealthPermission.getWritePermission(WeightRecord::class) in granted
        val canReadWeight = HealthPermission.getReadPermission(WeightRecord::class) in granted

        if (!canWriteWorkout && !canReadWorkout && !canWriteWeight && !canReadWeight) {
            return@withContext HealthSyncSummary(
                message = "Grant Health Connect permissions to sync workouts and watch metrics."
            )
        }

        var exportedWorkouts = 0
        var exportedWeights = 0
        var importedWeights = 0
        var externalWorkouts = 0

        if (canWriteWorkout) {
            val finished = repository.getCompletedSessionsOnce()
                .filter { (it.session.finishedAt ?: 0L) > it.session.startedAt }
                .take(40)
            if (finished.isNotEmpty()) {
                val records = finished.map { buildExerciseRecord(it.session) }
                client.insertRecords(records)
                exportedWorkouts = records.size
            }
        }

        if (canWriteWeight) {
            val weights = repository.getBodyMetricsOnce().filter { (it.weightKg ?: 0.0) > 0.0 }.take(50)
            if (weights.isNotEmpty()) {
                val records = weights.mapNotNull { metric ->
                    val w = metric.weightKg ?: return@mapNotNull null
                    buildWeightRecord(metric.id, w, metric.recordedAt)
                }
                if (records.isNotEmpty()) {
                    client.insertRecords(records)
                    exportedWeights = records.size
                }
            }
        }

        val now = Instant.now()
        if (canReadWeight) {
            val thirtyDaysAgo = now.minus(30, ChronoUnit.DAYS)
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = WeightRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(thirtyDaysAgo, now)
                )
            )
            val existingTimestamps = repository.getBodyMetricsOnce().map { it.recordedAt }
            response.records.forEach { rec ->
                if (rec.metadata.dataOrigin.packageName != context.packageName) {
                    val ts = rec.time.toEpochMilli()
                    val alreadyLoggedNearby = existingTimestamps.any { kotlin.math.abs(it - ts) < 300_000L }
                    if (!alreadyLoggedNearby && rec.weight.inKilograms > 0.0) {
                        repository.logBodyMetric(
                            weightKg = rec.weight.inKilograms,
                            bodyFatPercent = null,
                            waistCm = null,
                            chestCm = null,
                            armCm = null,
                            thighCm = null,
                            notes = "Synced from Health Connect / Watch",
                            recordedAtMillis = ts
                        )
                        importedWeights++
                    }
                }
            }
        }

        if (canReadWorkout) {
            val twoWeeksAgo = now.minus(14, ChronoUnit.DAYS)
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = ExerciseSessionRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(twoWeeksAgo, now)
                )
            )
            externalWorkouts = response.records.count {
                it.metadata.dataOrigin.packageName != context.packageName
            }
        }

        preferences.setLastHealthSyncAt(System.currentTimeMillis())
        HealthSyncSummary(
            exportedWorkouts = exportedWorkouts,
            exportedWeights = exportedWeights,
            importedWeights = importedWeights,
            externalWorkoutsSeen = externalWorkouts,
            message = "Synced $exportedWorkouts workout(s), $exportedWeights weight(s) out; $importedWeights weight(s) & $externalWorkouts smartwatch session(s) read."
        )
    }

    private fun buildExerciseRecord(session: WorkoutSessionEntity): ExerciseSessionRecord {
        val zone = ZoneId.systemDefault()
        val start = Instant.ofEpochMilli(session.startedAt)
        val endMillis = (session.finishedAt ?: session.startedAt).coerceAtLeast(session.startedAt + 60_000L)
        val end = Instant.ofEpochMilli(endMillis)
        return ExerciseSessionRecord(
            startTime = start,
            startZoneOffset = zone.rules.getOffset(start),
            endTime = end,
            endZoneOffset = zone.rules.getOffset(end),
            exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
            title = session.name,
            notes = session.notes.ifBlank { null },
            metadata = Metadata.manualEntry(
                clientRecordId = "ascend_session_${session.id}",
                clientRecordVersion = session.finishedAt ?: session.startedAt
            )
        )
    }

    private fun buildWeightRecord(
        metricId: Long,
        weightKg: Double,
        recordedAtMillis: Long
    ): WeightRecord {
        val instant = Instant.ofEpochMilli(recordedAtMillis)
        val offset = ZoneId.systemDefault().rules.getOffset(instant)
        return WeightRecord(
            weight = Mass.kilograms(weightKg),
            time = instant,
            zoneOffset = offset,
            metadata = Metadata.manualEntry(
                clientRecordId = "ascend_weight_${metricId}",
                clientRecordVersion = recordedAtMillis
            )
        )
    }
}
