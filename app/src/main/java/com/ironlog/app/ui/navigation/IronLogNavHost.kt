package com.ironlog.app.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ironlog.app.data.local.entity.ExerciseEntity
import com.ironlog.app.ui.screens.ActiveWorkoutScreen
import com.ironlog.app.ui.screens.ExerciseDetailBottomSheet
import com.ironlog.app.ui.screens.ExercisesScreen
import com.ironlog.app.ui.screens.HistoryScreen
import com.ironlog.app.ui.screens.StartWorkoutScreen
import com.ironlog.app.ui.screens.StatsScreen
import com.ironlog.app.ui.viewmodel.ActiveWorkoutViewModel
import com.ironlog.app.ui.viewmodel.ExercisesViewModel
import com.ironlog.app.ui.viewmodel.HistoryViewModel
import com.ironlog.app.ui.viewmodel.StatsViewModel

sealed class BottomDest(val route: String, val label: String, val icon: ImageVector) {
    data object Workout : BottomDest("workout", "Тренировка", Icons.Default.PlayArrow)
    data object History : BottomDest("history", "История", Icons.Default.History)
    data object Exercises : BottomDest("exercises", "Упражнения", Icons.Default.FitnessCenter)
    data object Stats : BottomDest("stats", "Прогресс", Icons.Default.BarChart)
}

private val bottomDestinations = listOf(
    BottomDest.Workout,
    BottomDest.History,
    BottomDest.Exercises,
    BottomDest.Stats
)

@Composable
fun IronLogApp(
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    activeWorkoutVm: ActiveWorkoutViewModel,
    exercisesVm: ExercisesViewModel,
    historyVm: HistoryViewModel,
    statsVm: StatsViewModel
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val activeState by activeWorkoutVm.uiState.collectAsStateWithLifecycle()

    var inspectedExercise by remember { mutableStateOf<ExerciseEntity?>(null) }

    // Полноэкранный режим активной тренировки
    if (activeState.isActive) {
        ActiveWorkoutScreen(
            viewModel = activeWorkoutVm,
            exercisesVm = exercisesVm,
            onInspectExercise = { inspectedExercise = it }
        )
    } else {
        Scaffold(
            bottomBar = {
                NavigationBar {
                    bottomDestinations.forEach { dest ->
                        val selected = currentRoute == dest.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(dest.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(dest.icon, contentDescription = dest.label) },
                            label = { Text(dest.label) }
                        )
                    }
                }
            }
        ) { padding ->
            NavHost(
                navController = navController,
                startDestination = BottomDest.Workout.route,
                modifier = Modifier.padding(padding)
            ) {
                composable(BottomDest.Workout.route) {
                    StartWorkoutScreen(
                        historyVm = historyVm,
                        activeWorkoutVm = activeWorkoutVm
                    )
                }
                composable(BottomDest.History.route) {
                    HistoryScreen(
                        historyVm = historyVm,
                        onInspectExercise = { inspectedExercise = it }
                    )
                }
                composable(BottomDest.Exercises.route) {
                    ExercisesScreen(
                        exercisesVm = exercisesVm,
                        onInspectExercise = { inspectedExercise = it }
                    )
                }
                composable(BottomDest.Stats.route) {
                    StatsScreen(
                        statsVm = statsVm,
                        isDarkTheme = isDarkTheme,
                        onToggleTheme = onToggleTheme
                    )
                }
            }
        }
    }

    inspectedExercise?.let { exercise ->
        val chartPoints by exercisesVm
            .observeExerciseChart(exercise.id)
            .collectAsStateWithLifecycle(initialValue = emptyList())
        ExerciseDetailBottomSheet(
            exercise = exercise,
            chartPoints = chartPoints,
            onDismiss = { inspectedExercise = null },
            onDeleteCustom = {
                exercisesVm.deleteCustomExercise(exercise.id)
                inspectedExercise = null
            }
        )
    }
}
