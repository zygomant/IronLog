package com.ironlog.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ironlog.app.ui.viewmodel.ActiveWorkoutViewModel
import com.ironlog.app.ui.viewmodel.HistoryViewModel

@Composable
fun StartWorkoutScreen(
    historyVm: HistoryViewModel,
    activeWorkoutVm: ActiveWorkoutViewModel
) {
    val routines by historyVm.routines.collectAsStateWithLifecycle()
    val activeState by activeWorkoutVm.uiState.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Тренировка",
                style = MaterialTheme.typography.headlineSmall
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { activeWorkoutVm.startEmptyWorkout() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text("  Начать пустую тренировку", fontWeight = FontWeight.SemiBold)
            }
        }

        item {
            Text(
                text = "Шаблоны тренировок",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        items(routines, key = { it.routine.id }) { routineWithEx ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = routineWithEx.routine.name,
                                style = MaterialTheme.typography.titleMedium
                            )
                            if (routineWithEx.routine.description.isNotBlank()) {
                                Text(
                                    text = routineWithEx.routine.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = { historyVm.deleteRoutine(routineWithEx.routine) }) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Удалить шаблон",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    routineWithEx.items
                        .sortedBy { it.routineExercise.orderIndex }
                        .forEach { item ->
                            val ssTag = if (item.routineExercise.supersetGroupId != null) " (суперсет)" else ""
                            Text(
                                text = "${item.routineExercise.defaultSets} × ${item.exercise.name}$ssTag",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                    Spacer(Modifier.height(4.dp))
                    FilledTonalButton(
                        onClick = { activeWorkoutVm.startFromRoutine(routineWithEx) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Text("  Начать по шаблону")
                    }
                }
            }
        }
    }

    // Итоговый диалог после завершения тренировки (тоннаж и PR)
    activeState.lastSummary?.let { summary ->
        AlertDialog(
            onDismissRequest = { activeWorkoutVm.dismissSummary() },
            title = { Text("Тренировка завершена") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Длительность: ${summary.durationSeconds / 60} мин")
                    Text("Общий тоннаж: ${summary.totalTonnage.toInt()} кг")
                    Text("Рабочих подходов: ${summary.completedSets}")
                    Text("Личных рекордов (PR): ${summary.prCount}", fontWeight = FontWeight.Bold)
                }
            },
            confirmButton = {
                TextButton(onClick = { activeWorkoutVm.dismissSummary() }) {
                    Text("Отлично")
                }
            }
        )
    }
}
