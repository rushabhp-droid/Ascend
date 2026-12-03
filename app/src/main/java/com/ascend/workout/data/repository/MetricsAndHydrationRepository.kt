package com.ascend.workout.data.repository

import com.ascend.workout.data.local.AscendDatabase
import com.ascend.workout.data.local.entity.BodyMetricEntity
import com.ascend.workout.data.local.entity.WaterIntakeEntity
import com.ascend.workout.domain.util.WaterCalculator
import kotlinx.coroutines.flow.Flow

internal class MetricsAndHydrationRepository(private val db: AscendDatabase) {
    private val bodyMetricDao = db.bodyMetricDao()
    private val waterIntakeDao = db.waterIntakeDao()

    fun observeBodyMetrics(): Flow<List<BodyMetricEntity>> = bodyMetricDao.observeAll()

    suspend fun getBodyMetricsOnce(): List<BodyMetricEntity> = bodyMetricDao.getAllOnce()

    fun observeWaterTotal(start: Long, end: Long): Flow<Int> = waterIntakeDao.observeTotal(start, end)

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
}
