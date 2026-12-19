package com.ironlog.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ironlog.app.data.local.entity.ExerciseEntity
import com.ironlog.app.data.local.entity.RoutineWithExercises
import com.ironlog.app.data.local.entity.SetType
import com.ironlog.app.data.local.entity.SupersetRestMode
import com.ironlog.app.data.repository.DraftExerciseInput
import com.ironlog.app.data.repository.DraftSetInput
import com.ironlog.app.data.repository.FinishedWorkoutSummary
import com.ironlog.app.data.repository.WorkoutRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class ActiveSetUi(
    val localId: String = UUID.randomUUID().toString(),
    val setType: SetType = SetType.NORMAL,
    val weightText: String = "",
    val repsText: String = "",
    val previousWeight: Double? = null,
    val previousReps: Int? = null,
    val isCompleted: Boolean = false
)

data class ActiveExerciseUi(
    val localId: String = UUID.randomUUID().toString(),
    val exercise: ExerciseEntity,
    val restSeconds: Int,
    val supersetGroupId: String? = null,
    val supersetRestMode: SupersetRestMode = SupersetRestMode.ROUND_END,
    val sets: List<ActiveSetUi>
)

data class RestTimerUiState(
    val isRunning: Boolean = false,
    val label: String = "",
    val totalSeconds: Int = 90,
    val remainingSeconds: Int = 0
)

data class ActiveWorkoutUiState(
    val isActive: Boolean = false,
    val workoutName: String = "Тренировка",
    val routineId: Long? = null,
    val startedAt: Long = 0L,
    val elapsedSeconds: Long = 0L,
    val exercises: List<ActiveExerciseUi> = emptyList(),
    val restTimer: RestTimerUiState = RestTimerUiState(),
    val lastSummary: FinishedWorkoutSummary? = null
)

data class SupersetFocusEvent(
    val targetExerciseLocalId: String,
    val targetSetIndex: Int
)

class ActiveWorkoutViewModel(
    private val repository: WorkoutRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ActiveWorkoutUiState())
    val uiState: StateFlow<ActiveWorkoutUiState> = _uiState.asStateFlow()

    private val _focusEvents = MutableSharedFlow<SupersetFocusEvent>(extraBufferCapacity = 4)
    val focusEvents: SharedFlow<SupersetFocusEvent> = _focusEvents.asSharedFlow()

    private var stopwatchJob: Job? = null
    private var restTimerJob: Job? = null

    fun startEmptyWorkout() {
        val now = System.currentTimeMillis()
        _uiState.value = ActiveWorkoutUiState(
            isActive = true,
            workoutName = "Новая тренировка",
            startedAt = now,
            elapsedSeconds = 0L
        )
        startStopwatch(now)
    }

    fun startFromRoutine(routine: RoutineWithExercises) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val built = routine.items
                .sortedBy { it.routineExercise.orderIndex }
                .map { item ->
                    val prev = repository.getLastSetsForExercise(item.exercise.id)
                    val sets = List(item.routineExercise.defaultSets.coerceAtLeast(1)) { idx ->
                        ActiveSetUi(
                            previousWeight = prev.getOrNull(idx)?.weightKg,
                            previousReps = prev.getOrNull(idx)?.reps
                        )
                    }
                    ActiveExerciseUi(
                        exercise = item.exercise,
                        restSeconds = item.routineExercise.restSeconds,
                        supersetGroupId = item.routineExercise.supersetGroupId,
                        sets = sets
                    )
                }

            _uiState.value = ActiveWorkoutUiState(
                isActive = true,
                workoutName = routine.routine.name,
                routineId = routine.routine.id,
                startedAt = now,
                exercises = built
            )
            startStopwatch(now)
        }
    }

    fun updateWorkoutName(name: String) {
        _uiState.update { it.copy(workoutName = name) }
    }

    fun addExercise(exercise: ExerciseEntity) {
        viewModelScope.launch {
            val prev = repository.getLastSetsForExercise(exercise.id)
            val sets = List(3) { idx ->
                ActiveSetUi(
                    previousWeight = prev.getOrNull(idx)?.weightKg,
                    previousReps = prev.getOrNull(idx)?.reps
                )
            }
            val item = ActiveExerciseUi(
                exercise = exercise,
                restSeconds = exercise.defaultRestSeconds,
                sets = sets
            )
            _uiState.update { it.copy(exercises = it.exercises + item) }
        }
    }

    fun replaceExercise(targetLocalId: String, replacement: ExerciseEntity) {
        viewModelScope.launch {
            val prev = repository.getLastSetsForExercise(replacement.id)
            _uiState.update { state ->
                state.copy(
                    exercises = state.exercises.map { ex ->
                        if (ex.localId != targetLocalId) ex
                        else ex.copy(
                            exercise = replacement,
                            restSeconds = replacement.defaultRestSeconds,
                            sets = ex.sets.mapIndexed { idx, oldSet ->
                                oldSet.copy(
                                    weightText = "",
                                    repsText = "",
                                    isCompleted = false,
                                    previousWeight = prev.getOrNull(idx)?.weightKg,
                                    previousReps = prev.getOrNull(idx)?.reps
                                )
                            }
                        )
                    }
                )
            }
        }
    }

    fun removeExercise(localId: String) {
        _uiState.update { state ->
            val remaining = state.exercises.filterNot { it.localId == localId }
            val counts = remaining.mapNotNull { it.supersetGroupId }.groupingBy { it }.eachCount()
            val cleaned = remaining.map {
                if (it.supersetGroupId != null && (counts[it.supersetGroupId] ?: 0) < 2) {
                    it.copy(supersetGroupId = null)
                } else it
            }
            state.copy(exercises = cleaned)
        }
    }

    fun moveExercise(fromIndex: Int, toIndex: Int) {
        _uiState.update { state ->
            val list = state.exercises.toMutableList()
            if (fromIndex !in list.indices || toIndex !in list.indices) return@update state
            val moved = list.removeAt(fromIndex)
            list.add(toIndex, moved)
            state.copy(exercises = list)
        }
    }

    fun updateRestSeconds(localId: String, seconds: Int) {
        _uiState.update { state ->
            state.copy(
                exercises = state.exercises.map {
                    if (it.localId == localId) it.copy(restSeconds = seconds.coerceAtLeast(15)) else it
                }
            )
        }
    }

    /**
     * Объединение 2+ упражнений в суперсет и автоматическая группировка рядом в списке.
     */
    fun linkSuperset(sourceLocalId: String, targetLocalId: String) {
        _uiState.update { state ->
            val source = state.exercises.find { it.localId == sourceLocalId } ?: return@update state
            val target = state.exercises.find { it.localId == targetLocalId } ?: return@update state
            val groupId = target.supersetGroupId ?: source.supersetGroupId ?: "ss_${UUID.randomUUID().toString().take(6)}"
            val mode = target.supersetRestMode

            val tagged = state.exercises.map { ex ->
                if (ex.localId == sourceLocalId || ex.localId == targetLocalId) {
                    ex.copy(supersetGroupId = groupId, supersetRestMode = mode)
                } else ex
            }

            // Группируем участников суперсета подряд для единой вертикальной полосы
            val firstIdx = tagged.indexOfFirst { it.supersetGroupId == groupId }
            val members = tagged.filter { it.supersetGroupId == groupId }
            val others = tagged.filter { it.supersetGroupId != groupId }
            val reordered = buildList {
                var inserted = false
                others.forEachIndexed { idx, item ->
                    if (!inserted && idx == firstIdx) {
                        addAll(members)
                        inserted = true
                    }
                    add(item)
                }
                if (!inserted) addAll(members)
            }
            state.copy(exercises = reordered)
        }
    }

    fun unlinkFromSuperset(localId: String) {
        _uiState.update { state ->
            val oldGroup = state.exercises.find { it.localId == localId }?.supersetGroupId ?: return@update state
            val remainingInGroup = state.exercises.count { it.supersetGroupId == oldGroup && it.localId != localId }
            state.copy(
                exercises = state.exercises.map { ex ->
                    when {
                        ex.localId == localId -> ex.copy(supersetGroupId = null)
                        remainingInGroup < 2 && ex.supersetGroupId == oldGroup -> ex.copy(supersetGroupId = null)
                        else -> ex
                    }
                }
            )
        }
    }

    fun toggleSupersetRestMode(groupId: String) {
        _uiState.update { state ->
            val current = state.exercises.firstOrNull { it.supersetGroupId == groupId }?.supersetRestMode
                ?: SupersetRestMode.ROUND_END
            val next = if (current == SupersetRestMode.ROUND_END) SupersetRestMode.EVERY_SET else SupersetRestMode.ROUND_END
            state.copy(
                exercises = state.exercises.map {
                    if (it.supersetGroupId == groupId) it.copy(supersetRestMode = next) else it
                }
            )
        }
    }

    fun addSet(exerciseLocalId: String) {
        viewModelScope.launch {
            val target = _uiState.value.exercises.find { it.localId == exerciseLocalId } ?: return@launch
            val prev = repository.getLastSetsForExercise(target.exercise.id)
            val nextIdx = target.sets.size
            val lastSet = target.sets.lastOrNull()
            val newSet = ActiveSetUi(
                weightText = lastSet?.weightText.orEmpty(),
                repsText = lastSet?.repsText.orEmpty(),
                previousWeight = prev.getOrNull(nextIdx)?.weightKg,
                previousReps = prev.getOrNull(nextIdx)?.reps
            )
            _uiState.update { state ->
                state.copy(
                    exercises = state.exercises.map {
                        if (it.localId == exerciseLocalId) it.copy(sets = it.sets + newSet) else it
                    }
                )
            }
        }
    }

    fun deleteSet(exerciseLocalId: String, setLocalId: String) {
        _uiState.update { state ->
            state.copy(
                exercises = state.exercises.map { ex ->
                    if (ex.localId != exerciseLocalId || ex.sets.size <= 1) ex
                    else ex.copy(sets = ex.sets.filterNot { it.localId == setLocalId })
                }
            )
        }
    }

    fun updateSetWeight(exerciseLocalId: String, setLocalId: String, value: String) {
        _uiState.update { state ->
            state.copy(
                exercises = state.exercises.map { ex ->
                    if (ex.localId != exerciseLocalId) ex
                    else ex.copy(sets = ex.sets.map { if (it.localId == setLocalId) it.copy(weightText = value) else it })
                }
            )
        }
    }

    fun updateSetReps(exerciseLocalId: String, setLocalId: String, value: String) {
        _uiState.update { state ->
            state.copy(
                exercises = state.exercises.map { ex ->
                    if (ex.localId != exerciseLocalId) ex
                    else ex.copy(sets = ex.sets.map { if (it.localId == setLocalId) it.copy(repsText = value) else it })
                }
            )
        }
    }

    fun cycleSetType(exerciseLocalId: String, setLocalId: String) {
        _uiState.update { state ->
            state.copy(
                exercises = state.exercises.map { ex ->
                    if (ex.localId != exerciseLocalId) ex
                    else ex.copy(sets = ex.sets.map { if (it.localId == setLocalId) it.copy(setType = it.setType.next()) else it })
                }
            )
        }
    }

    /**
     * Отметка подхода выполненным:
     * - Если упражнение в суперсете, переносит фокус на следующее упражнение связки.
     * - Таймер отдыха запускается по завершении всего круга суперсета (или после каждого подхода, если выбран EVERY_SET).
     */
    fun toggleSetCompleted(exerciseLocalId: String, setLocalId: String) {
        val current = _uiState.value
        val targetEx = current.exercises.find { it.localId == exerciseLocalId } ?: return
        val setIdx = targetEx.sets.indexOfFirst { it.localId == setLocalId }
        if (setIdx < 0) return
        val set = targetEx.sets[setIdx]
        val willComplete = !set.isCompleted

        val filledWeight = if (willComplete && set.weightText.isBlank() && set.previousWeight != null) {
            set.previousWeight.toString().removeSuffix(".0")
        } else set.weightText
        val filledReps = if (willComplete && set.repsText.isBlank() && set.previousReps != null) {
            set.previousReps.toString()
        } else set.repsText

        val updatedExercises = current.exercises.map { ex ->
            if (ex.localId != exerciseLocalId) ex
            else ex.copy(
                sets = ex.sets.map {
                    if (it.localId == setLocalId) {
                        it.copy(weightText = filledWeight, repsText = filledReps, isCompleted = willComplete)
                    } else it
                }
            )
        }
        _uiState.update { it.copy(exercises = updatedExercises) }

        if (!willComplete) return

        val groupId = targetEx.supersetGroupId
        if (groupId != null) {
            val groupMembers = updatedExercises.filter { it.supersetGroupId == groupId }
            val currentPos = groupMembers.indexOfFirst { it.localId == exerciseLocalId }
            var nextMember: ActiveExerciseUi? = null
            for (offset in 1 until groupMembers.size) {
                val candidate = groupMembers[(currentPos + offset) % groupMembers.size]
                if (candidate.sets.getOrNull(setIdx)?.isCompleted == false) {
                    nextMember = candidate
                    break
                }
            }

            if (nextMember != null) {
                _focusEvents.tryEmit(SupersetFocusEvent(nextMember.localId, setIdx))
                if (targetEx.supersetRestMode == SupersetRestMode.EVERY_SET) {
                    startRestTimer(targetEx.restSeconds, targetEx.exercise.name)
                }
            } else {
                // Весь круг суперсета завершен -> запускаем таймер отдыха
                val restSec = groupMembers.maxOf { it.restSeconds }
                startRestTimer(restSec, "Суперсет · ${targetEx.exercise.name}")
                val firstNextRound = groupMembers.firstOrNull()
                if (firstNextRound?.sets?.getOrNull(setIdx + 1)?.isCompleted == false) {
                    _focusEvents.tryEmit(SupersetFocusEvent(firstNextRound.localId, setIdx + 1))
                }
            }
        } else {
            startRestTimer(targetEx.restSeconds, targetEx.exercise.name)
        }
    }

    fun startRestTimer(seconds: Int, label: String) {
        restTimerJob?.cancel()
        val safeSec = seconds.coerceAtLeast(10)
        _uiState.update {
            it.copy(
                restTimer = RestTimerUiState(
                    isRunning = true,
                    label = label,
                    totalSeconds = safeSec,
                    remainingSeconds = safeSec
                )
            )
        }
        restTimerJob = viewModelScope.launch {
            while (_uiState.value.restTimer.isRunning && _uiState.value.restTimer.remainingSeconds > 0) {
                delay(1000L)
                _uiState.update { state ->
                    val nextRem = (state.restTimer.remainingSeconds - 1).coerceAtLeast(0)
                    state.copy(
                        restTimer = state.restTimer.copy(
                            remainingSeconds = nextRem,
                            isRunning = nextRem > 0
                        )
                    )
                }
            }
        }
    }

    fun adjustRestTimer(deltaSeconds: Int) {
        _uiState.update { state ->
            if (!state.restTimer.isRunning) return@update state
            val next = (state.restTimer.remainingSeconds + deltaSeconds).coerceAtLeast(5)
            state.copy(
                restTimer = state.restTimer.copy(
                    remainingSeconds = next,
                    totalSeconds = maxOf(state.restTimer.totalSeconds, next)
                )
            )
        }
    }

    fun skipRestTimer() {
        restTimerJob?.cancel()
        _uiState.update { it.copy(restTimer = RestTimerUiState()) }
    }

    fun finishWorkout() {
        val state = _uiState.value
        if (!state.isActive) return
        viewModelScope.launch {
            val drafts = state.exercises.map { ex ->
                DraftExerciseInput(
                    exerciseId = ex.exercise.id,
                    restSeconds = ex.restSeconds,
                    supersetGroupId = ex.supersetGroupId,
                    supersetRestMode = ex.supersetRestMode,
                    sets = ex.sets.map { s ->
                        DraftSetInput(
                            setType = s.setType,
                            weightKg = s.weightText.replace(',', '.').toDoubleOrNull() ?: 0.0,
                            reps = s.repsText.toIntOrNull() ?: 0,
                            isCompleted = s.isCompleted
                        )
                    }
                )
            }
            val summary = repository.finishAndSaveWorkout(
                name = state.workoutName,
                routineId = state.routineId,
                startedAt = state.startedAt,
                finishedAt = System.currentTimeMillis(),
                exercises = drafts
            )
            stopwatchJob?.cancel()
            restTimerJob?.cancel()
            _uiState.value = ActiveWorkoutUiState(lastSummary = summary)
        }
    }

    fun cancelWorkout() {
        stopwatchJob?.cancel()
        restTimerJob?.cancel()
        _uiState.value = ActiveWorkoutUiState()
    }

    fun dismissSummary() {
        _uiState.update { it.copy(lastSummary = null) }
    }

    private fun startStopwatch(startedAt: Long) {
        stopwatchJob?.cancel()
        stopwatchJob = viewModelScope.launch {
            while (true) {
                val elapsed = ((System.currentTimeMillis() - startedAt) / 1000L).coerceAtLeast(0L)
                _uiState.update { it.copy(elapsedSeconds = elapsed) }
                delay(1000L)
            }
        }
    }
}
