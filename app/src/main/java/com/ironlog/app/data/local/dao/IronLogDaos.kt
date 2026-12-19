package com.ironlog.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.ironlog.app.data.local.entity.EquipmentType
import com.ironlog.app.data.local.entity.ExerciseEntity
import com.ironlog.app.data.local.entity.MuscleGroup
import com.ironlog.app.data.local.entity.RoutineEntity
import com.ironlog.app.data.local.entity.RoutineExerciseEntity
import com.ironlog.app.data.local.entity.RoutineWithExercises
import com.ironlog.app.data.local.entity.SetEntity
import com.ironlog.app.data.local.entity.WorkoutEntity
import com.ironlog.app.data.local.entity.WorkoutExerciseEntity
import com.ironlog.app.data.local.entity.WorkoutWithDetails
import kotlinx.coroutines.flow.Flow

data class ExerciseSessionSetRow(
    val workoutId: Long,
    val workoutName: String,
    val finishedAt: Long,
    val weightKg: Double,
    val reps: Int,
    val setType: String
)

@Dao
interface ExerciseDao {
    @Query("SELECT * FROM exercises ORDER BY isCustom DESC, name ASC")
    fun observeAll(): Flow<List<ExerciseEntity>>

    @Query(
        """
        SELECT * FROM exercises
        WHERE (:muscle IS NULL OR muscleGroup = :muscle)
          AND (:equipment IS NULL OR equipment = :equipment)
          AND (:query = '' OR name LIKE '%' || :query || '%')
        ORDER BY name ASC
        """
    )
    fun searchExercises(
        query: String,
        muscle: MuscleGroup?,
        equipment: EquipmentType?
    ): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises WHERE id = :id")
    suspend fun getById(id: Long): ExerciseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(exercise: ExerciseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(exercises: List<ExerciseEntity>)

    @Update
    suspend fun update(exercise: ExerciseEntity)

    @Query("DELETE FROM exercises WHERE id = :id AND isCustom = 1")
    suspend fun deleteCustom(id: Long)
}

@Dao
interface WorkoutDao {
    @Transaction
    @Query("SELECT * FROM workouts WHERE finishedAt IS NOT NULL ORDER BY finishedAt DESC")
    fun observeCompletedWorkouts(): Flow<List<WorkoutWithDetails>>

    @Transaction
    @Query("SELECT * FROM workouts WHERE id = :workoutId")
    suspend fun getWorkoutWithDetails(workoutId: Long): WorkoutWithDetails?

    @Insert
    suspend fun insertWorkout(workout: WorkoutEntity): Long

    @Insert
    suspend fun insertWorkoutExercise(item: WorkoutExerciseEntity): Long

    @Insert
    suspend fun insertSets(sets: List<SetEntity>)

    @Query("DELETE FROM workouts WHERE id = :workoutId")
    suspend fun deleteWorkout(workoutId: Long)

    /**
     * Подтягивает подходы из самой последней завершенной тренировки для столбца Previous.
     */
    @Query(
        """
        SELECT s.* FROM workout_sets s
        INNER JOIN workout_exercises we ON s.workoutExerciseId = we.id
        INNER JOIN workouts w ON we.workoutId = w.id
        WHERE we.exerciseId = :exerciseId
          AND w.finishedAt IS NOT NULL
          AND s.isCompleted = 1
          AND w.id = (
              SELECT w2.id FROM workouts w2
              INNER JOIN workout_exercises we2 ON we2.workoutId = w2.id
              WHERE we2.exerciseId = :exerciseId AND w2.finishedAt IS NOT NULL
              ORDER BY w2.finishedAt DESC
              LIMIT 1
          )
        ORDER BY s.setOrder ASC
        """
    )
    suspend fun getLastCompletedSetsForExercise(exerciseId: Long): List<SetEntity>

    /**
     * История всех завершенных рабочих подходов упражнения для графиков 1ПМ, макс. веса и объема.
     */
    @Query(
        """
        SELECT w.id AS workoutId,
               w.name AS workoutName,
               w.finishedAt AS finishedAt,
               s.weightKg AS weightKg,
               s.reps AS reps,
               s.setType AS setType
        FROM workout_sets s
        INNER JOIN workout_exercises we ON s.workoutExerciseId = we.id
        INNER JOIN workouts w ON we.workoutId = w.id
        WHERE we.exerciseId = :exerciseId
          AND w.finishedAt IS NOT NULL
          AND s.isCompleted = 1
          AND s.setType != 'WARMUP'
        ORDER BY w.finishedAt ASC, s.setOrder ASC
        """
    )
    fun observeExerciseHistoryRows(exerciseId: Long): Flow<List<ExerciseSessionSetRow>>

    @Query(
        """
        SELECT w.id AS workoutId,
               w.name AS workoutName,
               w.finishedAt AS finishedAt,
               s.weightKg AS weightKg,
               s.reps AS reps,
               s.setType AS setType
        FROM workout_sets s
        INNER JOIN workout_exercises we ON s.workoutExerciseId = we.id
        INNER JOIN workouts w ON we.workoutId = w.id
        WHERE we.exerciseId = :exerciseId
          AND w.finishedAt IS NOT NULL
          AND s.isCompleted = 1
          AND s.setType != 'WARMUP'
        """
    )
    suspend fun getExerciseHistoryRowsOnce(exerciseId: Long): List<ExerciseSessionSetRow>
}

@Dao
interface RoutineDao {
    @Transaction
    @Query("SELECT * FROM routines ORDER BY id DESC")
    fun observeRoutines(): Flow<List<RoutineWithExercises>>

    @Insert
    suspend fun insertRoutine(routine: RoutineEntity): Long

    @Insert
    suspend fun insertRoutineExercises(items: List<RoutineExerciseEntity>)

    @Query("UPDATE routines SET lastPerformedAt = :timestamp WHERE id = :routineId")
    suspend fun updateLastPerformed(routineId: Long, timestamp: Long)

    @Delete
    suspend fun deleteRoutine(routine: RoutineEntity)
}
