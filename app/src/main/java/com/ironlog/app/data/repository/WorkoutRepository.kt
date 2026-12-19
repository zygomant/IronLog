package com.ironlog.app.data.repository

import com.ironlog.app.data.local.dao.ExerciseDao
import com.ironlog.app.data.local.dao.RoutineDao
import com.ironlog.app.data.local.dao.WorkoutDao
import com.ironlog.app.data.local.entity.EquipmentType
import com.ironlog.app.data.local.entity.ExerciseEntity
import com.ironlog.app.data.local.entity.MuscleGroup
import com.ironlog.app.data.local.entity.RoutineEntity
import com.ironlog.app.data.local.entity.RoutineWithExercises
import com.ironlog.app.data.local.entity.SetEntity
import com.ironlog.app.data.local.entity.SetType
import com.ironlog.app.data.local.entity.SupersetRestMode
import com.ironlog.app.data.local.entity.WorkoutEntity
import com.ironlog.app.data.local.entity.WorkoutExerciseEntity
import com.ironlog.app.data.local.entity.WorkoutWithDetails
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.math.round

data class ExerciseChartPoint(
    val workoutId: Long,
    val workoutName: String,
    val timestamp: Long,
    val estimated1RM: Double,
    val maxWeight: Double,
    val totalVolume: Double
)

data class FinishedWorkoutSummary(
    val workoutId: Long,
    val durationSeconds: Long,
    val totalTonnage: Double,
    val prCount: Int,
    val completedSets: Int
)

data class DraftSetInput(
    val setType: SetType,
    val weightKg: Double,
    val reps: Int,
    val isCompleted: Boolean
)

data class DraftExerciseInput(
    val exerciseId: Long,
    val restSeconds: Int,
    val supersetGroupId: String?,
    val supersetRestMode: SupersetRestMode,
    val sets: List<DraftSetInput>
)

class WorkoutRepository(
    private val exerciseDao: ExerciseDao,
    private val workoutDao: WorkoutDao,
    private val routineDao: RoutineDao
) {
    fun observeAllExercises(): Flow<List<ExerciseEntity>> = exerciseDao.observeAll()

    fun searchExercises(
        query: String,
        muscle: MuscleGroup?,
        equipment: EquipmentType?
    ): Flow<List<ExerciseEntity>> = exerciseDao.searchExercises(query, muscle, equipment)

    fun observeCompletedWorkouts(): Flow<List<WorkoutWithDetails>> =
        workoutDao.observeCompletedWorkouts()

    fun observeRoutines(): Flow<List<RoutineWithExercises>> = routineDao.observeRoutines()

    suspend fun getExerciseById(id: Long): ExerciseEntity? = exerciseDao.getById(id)

    suspend fun saveExercise(exercise: ExerciseEntity): Long = exerciseDao.insert(exercise)

    suspend fun deleteCustomExercise(id: Long) = exerciseDao.deleteCustom(id)

    suspend fun deleteWorkout(id: Long) = workoutDao.deleteWorkout(id)

    suspend fun deleteRoutine(routine: RoutineEntity) = routineDao.deleteRoutine(routine)

    suspend fun getLastSetsForExercise(exerciseId: Long): List<SetEntity> =
        workoutDao.getLastCompletedSetsForExercise(exerciseId)

    fun observeExerciseProgress(exerciseId: Long): Flow<List<ExerciseChartPoint>> {
        return workoutDao.observeExerciseHistoryRows(exerciseId).map { rows ->
            rows.groupBy { it.workoutId }.map { (workoutId, sessionRows) ->
                val first = sessionRows.first()
                var max1RM = 0.0
                var maxW = 0.0
                var volume = 0.0
                sessionRows.forEach { row ->
                    val rm = calculateEpley1RM(row.weightKg, row.reps)
                    if (rm > max1RM) max1RM = rm
                    if (row.weightKg > maxW) maxW = row.weightKg
                    volume += row.weightKg * row.reps
                }
                ExerciseChartPoint(
                    workoutId = workoutId,
                    workoutName = first.workoutName,
                    timestamp = first.finishedAt,
                    estimated1RM = round1(max1RM),
                    maxWeight = round1(maxW),
                    totalVolume = round1(volume)
                )
            }.sortedBy { it.timestamp }
        }
    }

    /**
     * Сохранение завершенной тренировки с автоматическим расчетом тоннажа
     * и проверкой личных рекордов (новый макс. вес или новый расчетный 1ПМ).
     */
    suspend fun finishAndSaveWorkout(
        name: String,
        routineId: Long?,
        startedAt: Long,
        finishedAt: Long,
        exercises: List<DraftExerciseInput>
    ): FinishedWorkoutSummary {
        var totalTonnage = 0.0
        var prCount = 0
        var completedWorkingSets = 0

        val histBestWeight = mutableMapOf<Long, Double>()
        val histBest1RM = mutableMapOf<Long, Double>()

        exercises.map { it.exerciseId }.distinct().forEach { exId ->
            val past = workoutDao.getExerciseHistoryRowsOnce(exId)
            histBestWeight[exId] = past.maxOfOrNull { it.weightKg } ?: 0.0
            histBest1RM[exId] = past.maxOfOrNull { calculateEpley1RM(it.weightKg, it.reps) } ?: 0.0
        }

        // Предварительный расчет PR и тоннажа
        val evaluated = exercises.map { ex ->
            var bestW = histBestWeight[ex.exerciseId] ?: 0.0
            var best1RM = histBest1RM[ex.exerciseId] ?: 0.0
            val hadPriorHistory = bestW > 0.0
            var weightPrLogged = false
            var oneRmPrLogged = false

            val computedSets = ex.sets.filter { it.isCompleted }.mapIndexed { idx, s ->
                val isWorking = s.setType != SetType.WARMUP && s.reps > 0
                var isWPr = false
                var isRmPr = false
                if (isWorking) {
                    completedWorkingSets++
                    totalTonnage += s.weightKg * s.reps
                    val rm = calculateEpley1RM(s.weightKg, s.reps)
                    if (s.weightKg > bestW) {
                        bestW = s.weightKg
                        isWPr = true
                        if (hadPriorHistory && !weightPrLogged) {
                            prCount++
                            weightPrLogged = true
                        }
                    }
                    if (rm > best1RM) {
                        best1RM = rm
                        isRmPr = true
                        if (hadPriorHistory && !oneRmPrLogged) {
                            prCount++
                            oneRmPrLogged = true
                        }
                    }
                }
                SetEntity(
                    workoutExerciseId = 0,
                    setOrder = idx,
                    setType = s.setType,
                    weightKg = s.weightKg,
                    reps = s.reps,
                    isCompleted = true,
                    isWeightPr = isWPr,
                    isOneRmPr = isRmPr
                )
            }
            histBestWeight[ex.exerciseId] = bestW
            histBest1RM[ex.exerciseId] = best1RM
            ex to computedSets
        }.filter { it.second.isNotEmpty() }

        val durationSec = ((finishedAt - startedAt) / 1000L).coerceAtLeast(60L)
        val workoutId = workoutDao.insertWorkout(
            WorkoutEntity(
                name = name.ifBlank { "Тренировка" },
                routineId = routineId,
                startedAt = startedAt,
                finishedAt = finishedAt,
                durationSeconds = durationSec,
                totalTonnage = round1(totalTonnage),
                prCount = prCount
            )
        )

        evaluated.forEachIndexed { orderIdx, (ex, sets) ->
            val weId = workoutDao.insertWorkoutExercise(
                WorkoutExerciseEntity(
                    workoutId = workoutId,
                    exerciseId = ex.exerciseId,
                    orderIndex = orderIdx,
                    restSeconds = ex.restSeconds,
                    supersetGroupId = ex.supersetGroupId,
                    supersetRestMode = ex.supersetRestMode
                )
            )
            workoutDao.insertSets(sets.map { it.copy(workoutExerciseId = weId) })
        }

        if (routineId != null) {
            routineDao.updateLastPerformed(routineId, finishedAt)
        }

        return FinishedWorkoutSummary(
            workoutId = workoutId,
            durationSeconds = durationSec,
            totalTonnage = round1(totalTonnage),
            prCount = prCount,
            completedSets = completedWorkingSets
        )
    }

    companion object {
        /** Формула Эпли: 1RM = weight * (1 + reps / 30.0) */
        fun calculateEpley1RM(weightKg: Double, reps: Int): Double {
            if (weightKg <= 0.0 || reps <= 0) return 0.0
            if (reps == 1) return round1(weightKg)
            return round1(weightKg * (1.0 + reps / 30.0))
        }

        private fun round1(value: Double): Double = round(value * 10.0) / 10.0
    }
}
