package com.ironlog.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ironlog.app.data.local.entity.EquipmentType
import com.ironlog.app.data.local.entity.ExerciseEntity
import com.ironlog.app.data.local.entity.MuscleGroup
import com.ironlog.app.data.repository.ExerciseChartPoint
import com.ironlog.app.ui.theme.CobaltPrimary
import com.ironlog.app.ui.theme.CompletedGreen
import com.ironlog.app.ui.theme.FailureCrimson
import com.ironlog.app.ui.theme.WarmupAmber
import com.ironlog.app.ui.viewmodel.ExercisesViewModel

enum class ExerciseMetric(val titleRu: String, val color: Color) {
    ESTIMATED_1RM("Расчетный 1ПМ", CobaltPrimary),
    MAX_WEIGHT("Макс. вес", CompletedGreen),
    VOLUME("Объем", WarmupAmber)
}

@Composable
fun ExercisesScreen(
    exercisesVm: ExercisesViewModel,
    onInspectExercise: (ExerciseEntity) -> Unit
) {
    val query by exercisesVm.searchQuery.collectAsStateWithLifecycle()
    val muscle by exercisesVm.selectedMuscle.collectAsStateWithLifecycle()
    val equipment by exercisesVm.selectedEquipment.collectAsStateWithLifecycle()
    val exercises by exercisesVm.filteredExercises.collectAsStateWithLifecycle()

    var showCreateDialog by remember { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showCreateDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Создать упражнение")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = "Упражнения (${exercises.size})",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(top = 12.dp, bottom = 8.dp)
            )

            OutlinedTextField(
                value = query,
                onValueChange = { exercisesVm.searchQuery.value = it },
                placeholder = { Text("Поиск упражнения...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))

            // Фильтр по группе мышц
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = muscle == null,
                        onClick = { exercisesVm.selectedMuscle.value = null },
                        label = { Text("Все мышцы") }
                    )
                }
                items(MuscleGroup.entries) { mg ->
                    FilterChip(
                        selected = muscle == mg,
                        onClick = { exercisesVm.selectedMuscle.value = if (muscle == mg) null else mg },
                        label = { Text(mg.titleRu) }
                    )
                }
            }

            // Фильтр по оборудованию
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = equipment == null,
                        onClick = { exercisesVm.selectedEquipment.value = null },
                        label = { Text("Все оборудование") }
                    )
                }
                items(EquipmentType.entries) { eq ->
                    FilterChip(
                        selected = equipment == eq,
                        onClick = { exercisesVm.selectedEquipment.value = if (equipment == eq) null else eq },
                        label = { Text(eq.titleRu) }
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 84.dp)
            ) {
                items(exercises, key = { it.id }) { ex ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onInspectExercise(ex) }
                            .padding(vertical = 12.dp)
                    ) {
                        Text(ex.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${ex.muscleGroup.titleRu} · ${ex.equipment.titleRu} · Отдых ${ex.defaultRestSeconds}с",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateExerciseDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { name, mg, eq, rest ->
                exercisesVm.saveCustomExercise(name, mg, eq, rest)
                showCreateDialog = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseDetailBottomSheet(
    exercise: ExerciseEntity,
    chartPoints: List<ExerciseChartPoint>,
    onDismiss: () -> Unit,
    onDeleteCustom: () -> Unit
) {
    var metric by remember { mutableStateOf(ExerciseMetric.ESTIMATED_1RM) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(exercise.name, style = MaterialTheme.typography.headlineSmall)
            Text(
                "${exercise.muscleGroup.titleRu} · ${exercise.equipment.titleRu}",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExerciseMetric.entries.forEach { m ->
                    FilterChip(
                        selected = metric == m,
                        onClick = { metric = m },
                        label = { Text(m.titleRu) }
                    )
                }
            }

            ExerciseLineChartCanvas(
                points = chartPoints,
                metric = metric,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
            )

            if (exercise.isCustom) {
                TextButton(onClick = onDeleteCustom) {
                    Text("Удалить кастомное упражнение", color = FailureCrimson)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/**
 * Легковесный кастомный график прогресса на Jetpack Compose Canvas (0 внешних зависимостей).
 */
@Composable
fun ExerciseLineChartCanvas(
    points: List<ExerciseChartPoint>,
    metric: ExerciseMetric,
    modifier: Modifier = Modifier
) {
    if (points.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text(
                "Завершите тренировку с этим упражнением для построения графика",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val values = points.map {
        when (metric) {
            ExerciseMetric.ESTIMATED_1RM -> it.estimated1RM
            ExerciseMetric.MAX_WEIGHT -> it.maxWeight
            ExerciseMetric.VOLUME -> it.totalVolume
        }
    }
    val bestValue = values.maxOrNull() ?: 0.0
    val minVal = (values.minOrNull() ?: 0.0) * 0.9
    val maxVal = ((values.maxOrNull() ?: 1.0) * 1.1).coerceAtLeast(minVal + 1.0)
    val lineColor = metric.color
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "${metric.titleRu}: рекорд ${bestValue} кг",
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = lineColor
        )
        Canvas(modifier = modifier.padding(vertical = 8.dp)) {
            val w = size.width
            val h = size.height
            val range = (maxVal - minVal).coerceAtLeast(1.0)

            // Горизонтальная сетка
            for (i in 0..3) {
                val y = h * (i / 3f)
                drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
            }

            val coords = values.mapIndexed { idx, v ->
                val x = if (values.size == 1) w / 2f else (idx.toFloat() / (values.size - 1)) * w
                val y = h - (((v - minVal) / range).toFloat() * h)
                Offset(x, y)
            }

            if (coords.size > 1) {
                val linePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    coords.drop(1).forEach { lineTo(it.x, it.y) }
                }
                val areaPath = Path().apply {
                    addPath(linePath)
                    lineTo(coords.last().x, h)
                    lineTo(coords.first().x, h)
                    close()
                }
                drawPath(
                    path = areaPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent)
                    )
                )
                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            coords.forEach { pt ->
                drawCircle(color = lineColor, radius = 5.dp.toPx(), center = pt)
            }
        }
    }
}

@Composable
private fun CreateExerciseDialog(
    onDismiss: () -> Unit,
    onSave: (String, MuscleGroup, EquipmentType, Int) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var muscle by remember { mutableStateOf(MuscleGroup.CHEST) }
    var equipment by remember { mutableStateOf(EquipmentType.BARBELL) }
    var rest by remember { mutableStateOf("90") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новое упражнение") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Название") },
                    singleLine = true
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MuscleGroup.entries) { mg ->
                        FilterChip(selected = muscle == mg, onClick = { muscle = mg }, label = { Text(mg.titleRu) })
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(EquipmentType.entries) { eq ->
                        FilterChip(selected = equipment == eq, onClick = { equipment = eq }, label = { Text(eq.titleRu) })
                    }
                }
                OutlinedTextField(
                    value = rest,
                    onValueChange = { rest = it.filter(Char::isDigit) },
                    label = { Text("Отдых (сек)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = { onSave(name, muscle, equipment, rest.toIntOrNull() ?: 90) }
            ) { Text("Создать") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}
