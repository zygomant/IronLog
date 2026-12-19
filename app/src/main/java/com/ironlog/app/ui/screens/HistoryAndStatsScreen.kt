package com.ironlog.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ironlog.app.data.local.entity.ExerciseEntity
import com.ironlog.app.data.local.entity.WorkoutWithDetails
import com.ironlog.app.ui.theme.CobaltPrimary
import com.ironlog.app.ui.theme.CompletedGreen
import com.ironlog.app.ui.theme.WarmupAmber
import com.ironlog.app.ui.viewmodel.HistoryViewModel
import com.ironlog.app.ui.viewmodel.StatsViewModel
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    historyVm: HistoryViewModel,
    onInspectExercise: (ExerciseEntity) -> Unit
) {
    val workouts by historyVm.workouts.collectAsStateWithLifecycle()
    val importStatus by historyVm.importStatus.collectAsStateWithLifecycle()
    var selectedWorkout by remember { mutableStateOf<WorkoutWithDetails?>(null) }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale("ru")) }
    val context = LocalContext.current

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (!content.isNullOrBlank()) {
                historyVm.importWorkoutsFromText(content)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("История тренировок", style = MaterialTheme.typography.headlineSmall)
                FilledTonalButton(
                    onClick = { importLauncher.launch(arrayOf("application/json", "text/csv", "text/plain", "*/*")) },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.FileUpload, contentDescription = null)
                    Text("  Импорт")
                }
            }
            importStatus?.let { status ->
                Spacer(Modifier.height(6.dp))
                Text(
                    text = status,
                    style = MaterialTheme.typography.bodySmall,
                    color = CompletedGreen,
                    modifier = Modifier.clickable { historyVm.clearImportStatus() }
                )
            }
        }
        items(workouts, key = { it.workout.id }) { item ->
            val w = item.workout
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { selectedWorkout = item }
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(w.name, style = MaterialTheme.typography.titleMedium)
                    val dateStr = dateFmt.format(Date(w.finishedAt ?: w.startedAt))
                    Text(
                        text = "$dateStr · ${w.durationSeconds / 60} мин · ${w.totalTonnage.toInt()} кг · ${w.prCount} PR",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    item.exercises.sortedBy { it.workoutExercise.orderIndex }.take(3).forEach { ex ->
                        Text(
                            text = "${ex.sets.size} × ${ex.exercise.name}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    selectedWorkout?.let { detail ->
        ModalBottomSheet(onDismissRequest = { selectedWorkout = null }) {
            LazyColumn(
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text(detail.workout.name, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "Тоннаж: ${detail.workout.totalTonnage.toInt()} кг · Рекордов: ${detail.workout.prCount}",
                        color = WarmupAmber,
                        fontFamily = FontFamily.Monospace
                    )
                }
                items(detail.exercises.sortedBy { it.workoutExercise.orderIndex }) { ex ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = ex.exercise.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { onInspectExercise(ex.exercise) }
                        )
                        ex.sets.sortedBy { it.setOrder }.forEachIndexed { idx, s ->
                            val prSuffix = if (s.isWeightPr || s.isOneRmPr) "  [PR]" else ""
                            Text(
                                text = "${idx + 1}. ${s.weightKg} кг × ${s.reps}$prSuffix",
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatsScreen(
    statsVm: StatsViewModel,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit
) {
    val workouts by statsVm.workouts.collectAsStateWithLifecycle()
    val exercises by statsVm.exercises.collectAsStateWithLifecycle()
    var selectedExId by remember(exercises) { mutableStateOf(exercises.firstOrNull()?.id ?: 1L) }
    var selectedMetric by remember { mutableStateOf(ExerciseMetric.ESTIMATED_1RM) }

    val chartPoints by statsVm.observeChart(selectedExId)
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val workoutDates = remember(workouts) {
        workouts.mapNotNull { it.workout.finishedAt }.map { ts ->
            Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()).toLocalDate()
        }.toSet()
    }

    val currentMonth = remember { YearMonth.now() }
    val weeklyCounts = remember(workouts) {
        val today = LocalDate.now()
        (7 downTo 0).map { weeksAgo ->
            val start = today.minusWeeks(weeksAgo.toLong()).with(java.time.DayOfWeek.MONDAY)
            val end = start.plusDays(7)
            workouts.count { w ->
                val d = Instant.ofEpochMilli(w.workout.finishedAt ?: w.workout.startedAt)
                    .atZone(ZoneId.systemDefault()).toLocalDate()
                !d.isBefore(start) && d.isBefore(end)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Прогресс", style = MaterialTheme.typography.headlineSmall)
                IconButton(onClick = onToggleTheme) {
                    Icon(
                        imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                        contentDescription = "Переключить тему"
                    )
                }
            }
        }

        // Календарь текущего месяца
        item {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Календарь тренировок (${currentMonth.monthValue}/${currentMonth.year})", style = MaterialTheme.typography.titleMedium)
                    val daysInMonth = currentMonth.lengthOfMonth()
                    val firstDayOffset = (currentMonth.atDay(1).dayOfWeek.value - 1)
                    val totalCells = firstDayOffset + daysInMonth
                    val rows = (totalCells + 6) / 7
                    for (r in 0 until rows) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (c in 0 until 7) {
                                val dayNum = r * 7 + c - firstDayOffset + 1
                                if (dayNum in 1..daysInMonth) {
                                    val date = currentMonth.atDay(dayNum)
                                    val trained = date in workoutDates
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(34.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (trained) CobaltPrimary else MaterialTheme.colorScheme.surfaceVariant),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = dayNum.toString(),
                                            fontFamily = FontFamily.Monospace,
                                            color = if (trained) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Тренировок в неделю (Canvas Bar Chart)
        item {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Тренировок в неделю (8 недель)", style = MaterialTheme.typography.titleMedium)
                    val maxBar = (weeklyCounts.maxOrNull() ?: 1).coerceAtLeast(4)
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                    ) {
                        val barSlot = size.width / weeklyCounts.size
                        val barW = barSlot * 0.55f
                        weeklyCounts.forEachIndexed { idx, count ->
                            val frac = count.toFloat() / maxBar.toFloat()
                            val barH = (size.height * frac).coerceAtLeast(6.dp.toPx())
                            drawRoundRect(
                                color = if (count >= 4) CompletedGreen else CobaltPrimary,
                                topLeft = Offset(idx * barSlot + (barSlot - barW) / 2f, size.height - barH),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(8.dp.toPx())
                            )
                        }
                    }
                }
            }
        }

        // График прогресса по выбранному упражнению
        item {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("График упражнения", style = MaterialTheme.typography.titleMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(exercises.take(12), key = { it.id }) { ex ->
                            FilterChip(
                                selected = selectedExId == ex.id,
                                onClick = { selectedExId = ex.id },
                                label = { Text(ex.name) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ExerciseMetric.entries.forEach { m ->
                            FilterChip(
                                selected = selectedMetric == m,
                                onClick = { selectedMetric = m },
                                label = { Text(m.titleRu) }
                            )
                        }
                    }
                    ExerciseLineChartCanvas(
                        points = chartPoints,
                        metric = selectedMetric,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                    )
                }
            }
        }
    }
}
