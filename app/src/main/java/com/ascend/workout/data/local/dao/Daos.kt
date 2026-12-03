package com.ascend.workout.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.ascend.workout.data.local.entity.BodyMetricEntity
import com.ascend.workout.data.local.entity.ExerciseEntity
import com.ascend.workout.data.local.entity.RoutineExerciseEntity
import com.ascend.workout.data.local.entity.RoutineTemplateEntity
import com.ascend.workout.data.local.entity.RoutineWithExercises
import com.ascend.workout.data.local.entity.WaterIntakeEntity
import com.ascend.workout.data.local.entity.WorkoutSessionEntity
import com.ascend.workout.data.local.entity.WorkoutSessionWithSets
import com.ascend.workout.data.local.entity.WorkoutSetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDao {
    @Query("SELECT * FROM exercises ORDER BY isCustom DESC, name ASC")
    fun observeAll(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises ORDER BY name ASC")
    suspend fun getAllOnce(): List<ExerciseEntity>

    @Query("SELECT * FROM exercises WHERE id = :id")
    suspend fun getById(id: Long): ExerciseEntity?

    @Query("SELECT COUNT(*) FROM exercises")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(exercise: ExerciseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(exercises: List<ExerciseEntity>): List<Long>

    @Update
    suspend fun update(exercise: ExerciseEntity)

    @Delete
    suspend fun delete(exercise: ExerciseEntity)

    @Query("DELETE FROM exercises")
    suspend fun deleteAll()
}

@Dao
interface RoutineDao {
    @Transaction
    @Query("SELECT * FROM routine_templates ORDER BY createdAt ASC, id ASC")
    fun observeRoutinesWithExercises(): Flow<List<RoutineWithExercises>>

    @Transaction
    @Query("SELECT * FROM routine_templates ORDER BY createdAt ASC, id ASC")
    suspend fun getRoutinesOnce(): List<RoutineWithExercises>

    @Transaction
    @Query("SELECT * FROM routine_templates WHERE id = :routineId")
    suspend fun getRoutineWithExercises(routineId: Long): RoutineWithExercises?

    @Query("SELECT COUNT(*) FROM routine_templates")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutine(routine: RoutineTemplateEntity): Long

    @Update
    suspend fun updateRoutine(routine: RoutineTemplateEntity)

    @Query("DELETE FROM routine_templates WHERE id = :routineId")
    suspend fun deleteRoutineById(routineId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutineExercises(exercises: List<RoutineExerciseEntity>)

    @Query("DELETE FROM routine_exercises WHERE routineId = :routineId")
    suspend fun deleteRoutineExercises(routineId: Long)

    @Query("DELETE FROM routine_templates")
    suspend fun deleteAllRoutines()
}

@Dao
interface WorkoutDao {
    @Transaction
    @Query("SELECT * FROM workout_sessions WHERE finishedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    fun observeActiveSession(): Flow<WorkoutSessionWithSets?>

    @Transaction
    @Query("SELECT * FROM workout_sessions WHERE finishedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    suspend fun getActiveSessionOnce(): WorkoutSessionWithSets?

    @Transaction
    @Query("SELECT * FROM workout_sessions WHERE finishedAt IS NOT NULL ORDER BY startedAt DESC")
    fun observeCompletedSessions(): Flow<List<WorkoutSessionWithSets>>

    @Transaction
    @Query("SELECT * FROM workout_sessions WHERE id = :sessionId")
    suspend fun getSessionWithSets(sessionId: Long): WorkoutSessionWithSets?

    @Query("SELECT * FROM workout_sets WHERE sessionId = :sessionId ORDER BY exerciseOrder ASC, setNumber ASC")
    suspend fun getSetsForSession(sessionId: Long): List<WorkoutSetEntity>

    @Query(
        """
        SELECT ws.* FROM workout_sets ws
        INNER JOIN workout_sessions s ON ws.sessionId = s.id
        WHERE ws.exerciseId = :exerciseId
          AND s.finishedAt IS NOT NULL
          AND ws.isCompleted = 1
        ORDER BY s.startedAt ASC, ws.setNumber ASC
        """
    )
    fun observeCompletedSetsForExercise(exerciseId: Long): Flow<List<WorkoutSetEntity>>

    @Query(
        """
        SELECT * FROM workout_sets
        WHERE exerciseId = :exerciseId AND isCompleted = 1 AND isWarmup = 0
          AND sessionId = (
              SELECT s.id FROM workout_sessions s
              JOIN workout_sets ws ON ws.sessionId = s.id
              WHERE ws.exerciseId = :exerciseId AND ws.isCompleted = 1 AND ws.isWarmup = 0
                AND s.finishedAt IS NOT NULL AND s.id != :excludeSessionId
              ORDER BY s.startedAt DESC, s.id DESC LIMIT 1
          )
        ORDER BY setNumber ASC
        """
    )
    suspend fun getLastSessionSetsForExercise(exerciseId: Long, excludeSessionId: Long): List<WorkoutSetEntity>

    @Query(
        """
        SELECT ws.* FROM workout_sets ws
        INNER JOIN workout_sessions s ON ws.sessionId = s.id
        WHERE ws.exerciseId = :exerciseId
          AND s.finishedAt IS NOT NULL
          AND ws.isCompleted = 1
          AND ws.isWarmup = 0
          AND s.id != :excludeSessionId
        ORDER BY s.startedAt DESC
        """
    )
    suspend fun getPreviousWorkingSetsForExercise(
        exerciseId: Long,
        excludeSessionId: Long
    ): List<WorkoutSetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: WorkoutSessionEntity): Long

    @Update
    suspend fun updateSession(session: WorkoutSessionEntity)

    @Query("DELETE FROM workout_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSet(set: WorkoutSetEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSets(sets: List<WorkoutSetEntity>): List<Long>

    @Update
    suspend fun updateSet(set: WorkoutSetEntity)

    @Query("DELETE FROM workout_sets WHERE id = :setId")
    suspend fun deleteSetById(setId: Long)

    @Query("DELETE FROM workout_sets WHERE sessionId = :sessionId AND exerciseId = :exerciseId AND exerciseOrder = :exerciseOrder")
    suspend fun deleteExerciseFromSession(sessionId: Long, exerciseId: Long, exerciseOrder: Int)

    @Query("UPDATE workout_sets SET supersetGroup = :supersetGroup WHERE sessionId = :sessionId AND exerciseOrder = :exerciseOrder")
    suspend fun updateExerciseSupersetGroup(sessionId: Long, exerciseOrder: Int, supersetGroup: Int?)

    @Query("SELECT COALESCE(MAX(exerciseOrder), -1) FROM workout_sets WHERE sessionId = :sessionId")
    suspend fun getMaxExerciseOrder(sessionId: Long): Int

    @Transaction
    @Query("SELECT * FROM workout_sessions WHERE finishedAt IS NOT NULL ORDER BY startedAt DESC")
    suspend fun getCompletedSessionsOnce(): List<WorkoutSessionWithSets>

    @Query("SELECT * FROM workout_sets WHERE id = :setId LIMIT 1")
    suspend fun getSetById(setId: Long): WorkoutSetEntity?

    @Query("SELECT DISTINCT exerciseId FROM workout_sets WHERE sessionId = :sessionId")
    suspend fun getExerciseIdsForSession(sessionId: Long): List<Long>

    @Query(
        """
        SELECT ws.* FROM workout_sets ws
        INNER JOIN workout_sessions s ON ws.sessionId = s.id
        WHERE ws.exerciseId = :exerciseId
        ORDER BY s.startedAt ASC, ws.exerciseOrder ASC, ws.setNumber ASC
        """
    )
    suspend fun getSetsForExerciseChronological(exerciseId: Long): List<WorkoutSetEntity>

    @Query("DELETE FROM workout_sessions")
    suspend fun deleteAllSessions()
}

@Dao
interface BodyMetricDao {
    @Query("SELECT * FROM body_metrics ORDER BY recordedAt DESC")
    fun observeAll(): Flow<List<BodyMetricEntity>>

    @Query("SELECT * FROM body_metrics ORDER BY recordedAt DESC")
    suspend fun getAllOnce(): List<BodyMetricEntity>

    @Query("SELECT weightKg FROM body_metrics WHERE weightKg IS NOT NULL AND weightKg > 0 ORDER BY recordedAt DESC LIMIT 1")
    suspend fun getLatestWeightKg(): Double?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(metric: BodyMetricEntity): Long

    @Query("DELETE FROM body_metrics WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM body_metrics")
    suspend fun deleteAll()
}

@Dao
interface WaterIntakeDao {
    @Query("SELECT COALESCE(SUM(amountMl), 0) FROM water_intake_logs WHERE recordedAt >= :start AND recordedAt < :end")
    fun observeTotal(start: Long, end: Long): Flow<Int>

    @Query(
        "SELECT * FROM water_intake_logs WHERE recordedAt >= :startInclusive AND recordedAt < :endExclusive ORDER BY recordedAt DESC"
    )
    fun observeForRange(startInclusive: Long, endExclusive: Long): Flow<List<WaterIntakeEntity>>

    @Query("SELECT * FROM water_intake_logs ORDER BY recordedAt DESC")
    suspend fun getAllOnce(): List<WaterIntakeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: WaterIntakeEntity): Long

    @Query("DELETE FROM water_intake_logs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM water_intake_logs")
    suspend fun deleteAll()
}
