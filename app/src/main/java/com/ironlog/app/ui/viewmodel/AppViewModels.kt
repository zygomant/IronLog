package com.ironlog.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ironlog.app.data.local.entity.EquipmentType
import com.ironlog.app.data.local.entity.ExerciseEntity
import com.ironlog.app.data.local.entity.MuscleGroup
import com.ironlog.app.data.local.entity.RoutineEntity
import com.ironlog.app.data.local.entity.RoutineWithExercises
import com.ironlog.app.data.local.entity.WorkoutWithDetails
import com.ironlog.app.data.repository.ExerciseChartPoint
import com.ironlog.app.data.repository.WorkoutRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ExercisesViewModel(private val repository: WorkoutRepository) : ViewModel() {
    val searchQuery = MutableStateFlow("")
    val selectedMuscle = MutableStateFlow<MuscleGroup?>(null)
    val selectedEquipment = MutableStateFlow<EquipmentType?>(null)

    val filteredExercises: StateFlow<List<ExerciseEntity>> = combine(
        searchQuery, selectedMuscle, selectedEquipment
    ) { q, m, e -> Triple(q, m, e) }
        .flatMapLatest { (q, m, e) -> repository.searchExercises(q.trim(), m, e) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allExercises: StateFlow<List<ExerciseEntity>> = repository.observeAllExercises()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun observeExerciseChart(exerciseId: Long): Flow<List<ExerciseChartPoint>> =
        repository.observeExerciseProgress(exerciseId)

    fun saveCustomExercise(
        name: String,
        muscle: MuscleGroup,
        equipment: EquipmentType,
        restSeconds: Int
    ) {
        viewModelScope.launch {
            repository.saveExercise(
                ExerciseEntity(
                    name = name.trim(),
                    muscleGroup = muscle,
                    equipment = equipment,
                    defaultRestSeconds = restSeconds.coerceAtLeast(15),
                    isCustom = true
                )
            )
        }
    }

    fun deleteCustomExercise(id: Long) {
        viewModelScope.launch { repository.deleteCustomExercise(id) }
    }
}

class HistoryViewModel(private val repository: WorkoutRepository) : ViewModel() {
    private val importer = com.ironlog.app.data.repository.WorkoutImporter(repository)

    val workouts: StateFlow<List<WorkoutWithDetails>> = repository.observeCompletedWorkouts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val routines: StateFlow<List<RoutineWithExercises>> = repository.observeRoutines()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val importStatus = MutableStateFlow<String?>(null)

    fun importWorkoutsFromText(rawContent: String) {
        viewModelScope.launch {
            runCatching { importer.importRawText(rawContent) }
                .onSuccess { res ->
                    importStatus.value = "Импортировано тренировок: ${res.importedWorkoutsCount}"
                }
                .onFailure { err ->
                    importStatus.value = "Ошибка импорта: ${err.message}"
                }
        }
    }

    fun clearImportStatus() {
        importStatus.value = null
    }

    fun deleteWorkout(workoutId: Long) {
        viewModelScope.launch { repository.deleteWorkout(workoutId) }
    }

    fun deleteRoutine(routine: RoutineEntity) {
        viewModelScope.launch { repository.deleteRoutine(routine) }
    }
}

class StatsViewModel(private val repository: WorkoutRepository) : ViewModel() {
    val workouts: StateFlow<List<WorkoutWithDetails>> = repository.observeCompletedWorkouts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val exercises: StateFlow<List<ExerciseEntity>> = repository.observeAllExercises()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun observeChart(exerciseId: Long): Flow<List<ExerciseChartPoint>> =
        repository.observeExerciseProgress(exerciseId)
}

class IronLogViewModelFactory(
    private val repository: WorkoutRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(ActiveWorkoutViewModel::class.java) -> ActiveWorkoutViewModel(repository) as T
        modelClass.isAssignableFrom(ExercisesViewModel::class.java) -> ExercisesViewModel(repository) as T
        modelClass.isAssignableFrom(HistoryViewModel::class.java) -> HistoryViewModel(repository) as T
        modelClass.isAssignableFrom(StatsViewModel::class.java) -> StatsViewModel(repository) as T
        else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
