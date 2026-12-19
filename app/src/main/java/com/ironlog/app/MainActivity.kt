package com.ironlog.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ironlog.app.data.local.IronLogDatabase
import com.ironlog.app.data.repository.WorkoutRepository
import com.ironlog.app.ui.navigation.IronLogApp
import com.ironlog.app.ui.theme.IronLogTheme
import com.ironlog.app.ui.viewmodel.ActiveWorkoutViewModel
import com.ironlog.app.ui.viewmodel.ExercisesViewModel
import com.ironlog.app.ui.viewmodel.HistoryViewModel
import com.ironlog.app.ui.viewmodel.IronLogViewModelFactory
import com.ironlog.app.ui.viewmodel.StatsViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = IronLogDatabase.getInstance(applicationContext)
        val repository = WorkoutRepository(
            exerciseDao = database.exerciseDao(),
            workoutDao = database.workoutDao(),
            routineDao = database.routineDao()
        )
        val factory = IronLogViewModelFactory(repository)

        setContent {
            // Темная контрастная тема по умолчанию
            var isDarkTheme by rememberSaveable { mutableStateOf(true) }

            IronLogTheme(darkTheme = isDarkTheme) {
                val activeWorkoutVm: ActiveWorkoutViewModel = viewModel(factory = factory)
                val exercisesVm: ExercisesViewModel = viewModel(factory = factory)
                val historyVm: HistoryViewModel = viewModel(factory = factory)
                val statsVm: StatsViewModel = viewModel(factory = factory)

                IronLogApp(
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = { isDarkTheme = !isDarkTheme },
                    activeWorkoutVm = activeWorkoutVm,
                    exercisesVm = exercisesVm,
                    historyVm = historyVm,
                    statsVm = statsVm
                )
            }
        }
    }
}
