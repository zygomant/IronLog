package com.ironlog.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ironlog.app.data.local.entity.ExerciseEntity
import com.ironlog.app.data.local.entity.SetType
import com.ironlog.app.data.local.entity.SupersetRestMode
import com.ironlog.app.ui.theme.CompletedGreen
import com.ironlog.app.ui.theme.CompletedGreenBgDark
import com.ironlog.app.ui.theme.DropSetViolet
import com.ironlog.app.ui.theme.FailureCrimson
import com.ironlog.app.ui.theme.SupersetPalette
import com.ironlog.app.ui.theme.WarmupAmber
import com.ironlog.app.ui.viewmodel.ActiveExerciseUi
import com.ironlog.app.ui.viewmodel.ActiveSetUi
import com.ironlog.app.ui.viewmodel.ActiveWorkoutViewModel
import com.ironlog.app.ui.viewmodel.ExercisesViewModel
import com.ironlog.app.ui.viewmodel.RestTimerUiState

private data class ExerciseBlock(
    val supersetGroupId: String?,
    val items: List<Pair<Int, ActiveExerciseUi>>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveWorkoutScreen(
    viewModel: ActiveWorkoutViewModel,
    exercisesVm: ExercisesViewModel,
    onInspectExercise: (ExerciseEntity) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val allExercises by exercisesVm.allExercises.collectAsStateWithLifecycle()

    var showAddPicker by remember { mutableStateOf(false) }
    var replaceTargetId by remember { mutableStateOf<String?>(null) }
    var supersetSourceId by remember { mutableStateOf<String?>(null) }
    var restDialogTarget by remember { mutableStateOf<ActiveExerciseUi?>(null) }
    var showFinishDialog by remember { mutableStateOf(false) }

    // Регистр FocusRequester для автоматического перехода фокуса внутри суперсета
    val focusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    LaunchedEffect(Unit) {
        viewModel.focusEvents.collect { evt ->
            focusRequesters["${evt.targetExerciseLocalId}_${evt.targetSetIndex}"]?.requestFocus()
        }
    }

    // Группировка последовательных упражнений с одинаковым supersetGroupId
    val blocks = remember(state.exercises) {
        val result = mutableListOf<ExerciseBlock>()
        state.exercises.forEachIndexed { idx, ex ->
            val last = result.lastOrNull()
            if (ex.supersetGroupId != null && last != null && last.supersetGroupId == ex.supersetGroupId) {
                result[result.lastIndex] = last.copy(items = last.items + (idx to ex))
            } else {
                result += ExerciseBlock(ex.supersetGroupId, listOf(idx to ex))
            }
        }
        result
    }
    val supersetIds = remember(state.exercises) {
        state.exercises.mapNotNull { it.supersetGroupId }.distinct()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = state.workoutName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = formatTimer(state.elapsedSeconds),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                actions = {
                    Button(
                        onClick = { showFinishDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = CompletedGreen),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Text("Завершить", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(blocks, key = { it.items.first().second.localId }) { block ->
                    val isSuperset = block.supersetGroupId != null && block.items.size > 1
                    val groupIndex = supersetIds.indexOf(block.supersetGroupId).coerceAtLeast(0)
                    val barColor = SupersetPalette[groupIndex % SupersetPalette.size]

                    if (isSuperset && block.supersetGroupId != null) {
                        val mode = block.items.first().second.supersetRestMode
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Суперсет ${('A' + groupIndex)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = barColor
                                )
                                Text(
                                    text = if (mode == SupersetRestMode.ROUND_END) "Отдых: после круга" else "Отдых: после подхода",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.clickable {
                                        viewModel.toggleSupersetRestMode(block.supersetGroupId)
                                    }
                                )
                            }

                            // Общая цветная вертикальная полоса слева от упражнений суперсета
                            Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                                Box(
                                    modifier = Modifier
                                        .width(5.dp)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(barColor)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    block.items.forEach { (flatIdx, ex) ->
                                        WorkoutExerciseCard(
                                            exerciseUi = ex,
                                            flatIndex = flatIdx,
                                            totalExercises = state.exercises.size,
                                            focusRequesters = focusRequesters,
                                            onInspect = { onInspectExercise(ex.exercise) },
                                            onCreateSuperset = { supersetSourceId = ex.localId },
                                            onUnlinkSuperset = { viewModel.unlinkFromSuperset(ex.localId) },
                                            onReplace = { replaceTargetId = ex.localId },
                                            onMoveUp = { viewModel.moveExercise(flatIdx, flatIdx - 1) },
                                            onMoveDown = { viewModel.moveExercise(flatIdx, flatIdx + 1) },
                                            onConfigureRest = { restDialogTarget = ex },
                                            onRemove = { viewModel.removeExercise(ex.localId) },
                                            onAddSet = { viewModel.addSet(ex.localId) },
                                            onDeleteSet = { setId -> viewModel.deleteSet(ex.localId, setId) },
                                            onCycleSetType = { setId -> viewModel.cycleSetType(ex.localId, setId) },
                                            onWeightChange = { setId, v -> viewModel.updateSetWeight(ex.localId, setId, v) },
                                            onRepsChange = { setId, v -> viewModel.updateSetReps(ex.localId, setId, v) },
                                            onToggleComplete = { setId -> viewModel.toggleSetCompleted(ex.localId, setId) }
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        val (flatIdx, ex) = block.items.first()
                        WorkoutExerciseCard(
                            exerciseUi = ex,
                            flatIndex = flatIdx,
                            totalExercises = state.exercises.size,
                            focusRequesters = focusRequesters,
                            onInspect = { onInspectExercise(ex.exercise) },
                            onCreateSuperset = { supersetSourceId = ex.localId },
                            onUnlinkSuperset = { viewModel.unlinkFromSuperset(ex.localId) },
                            onReplace = { replaceTargetId = ex.localId },
                            onMoveUp = { viewModel.moveExercise(flatIdx, flatIdx - 1) },
                            onMoveDown = { viewModel.moveExercise(flatIdx, flatIdx + 1) },
                            onConfigureRest = { restDialogTarget = ex },
                            onRemove = { viewModel.removeExercise(ex.localId) },
                            onAddSet = { viewModel.addSet(ex.localId) },
                            onDeleteSet = { setId -> viewModel.deleteSet(ex.localId, setId) },
                            onCycleSetType = { setId -> viewModel.cycleSetType(ex.localId, setId) },
                            onWeightChange = { setId, v -> viewModel.updateSetWeight(ex.localId, setId, v) },
                            onRepsChange = { setId, v -> viewModel.updateSetReps(ex.localId, setId, v) },
                            onToggleComplete = { setId -> viewModel.toggleSetCompleted(ex.localId, setId) }
                        )
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilledTonalButton(
                            onClick = { showAddPicker = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Text("  Добавить упражнение")
                        }
                        OutlinedButton(
                            onClick = { viewModel.cancelWorkout() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = FailureCrimson)
                        ) {
                            Text("Отменить тренировку")
                        }
                    }
                }
            }

            // Плавающий таймер отдыха поверх списка
            if (state.restTimer.isRunning) {
                FloatingRestTimerBar(
                    timer = state.restTimer,
                    onAdjust = viewModel::adjustRestTimer,
                    onSkip = viewModel::skipRestTimer,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(12.dp)
                )
            }
        }
    }

    // Выбор упражнения (добавление или замена)
    if (showAddPicker || replaceTargetId != null) {
        ModalBottomSheet(onDismissRequest = {
            showAddPicker = false
            replaceTargetId = null
        }) {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Text(
                        text = if (replaceTargetId != null) "Заменить упражнение" else "Добавить упражнение",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                items(allExercises, key = { it.id }) { ex ->
                    Surface(
                        onClick = {
                            val rId = replaceTargetId
                            if (rId != null) viewModel.replaceExercise(rId, ex)
                            else viewModel.addExercise(ex)
                            showAddPicker = false
                            replaceTargetId = null
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp)
                        ) {
                            Text(ex.name, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${ex.muscleGroup.titleRu} · ${ex.equipment.titleRu}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    // Диалог объединения в суперсет
    supersetSourceId?.let { srcId ->
        val candidates = state.exercises.filter { it.localId != srcId }
        AlertDialog(
            onDismissRequest = { supersetSourceId = null },
            title = { Text("Объединить в суперсет") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    candidates.forEach { cand ->
                        Surface(
                            onClick = {
                                viewModel.linkSuperset(srcId, cand.localId)
                                supersetSourceId = null
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = cand.exercise.name,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { supersetSourceId = null }) { Text("Закрыть") }
            }
        )
    }

    // Диалог настройки таймера отдыха для конкретного упражнения
    restDialogTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { restDialogTarget = null },
            title = { Text("Таймер отдыха: ${target.exercise.name}") },
            text = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(60, 90, 120, 150).forEach { sec ->
                        FilledTonalButton(
                            onClick = {
                                viewModel.updateRestSeconds(target.localId, sec)
                                restDialogTarget = null
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(4.dp)
                        ) {
                            Text("${sec}с", fontSize = 12.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { restDialogTarget = null }) { Text("Готово") }
            }
        )
    }

    if (showFinishDialog) {
        AlertDialog(
            onDismissRequest = { showFinishDialog = false },
            title = { Text("Завершить тренировку?") },
            text = { Text("Тоннаж и личные рекорды (1ПМ и макс. вес) будут рассчитаны автоматически.") },
            confirmButton = {
                Button(onClick = {
                    showFinishDialog = false
                    viewModel.finishWorkout()
                }) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { showFinishDialog = false }) { Text("Продолжить") }
            }
        )
    }
}

@Composable
private fun WorkoutExerciseCard(
    exerciseUi: ActiveExerciseUi,
    flatIndex: Int,
    totalExercises: Int,
    focusRequesters: MutableMap<String, FocusRequester>,
    onInspect: () -> Unit,
    onCreateSuperset: () -> Unit,
    onUnlinkSuperset: () -> Unit,
    onReplace: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onConfigureRest: () -> Unit,
    onRemove: () -> Unit,
    onAddSet: () -> Unit,
    onDeleteSet: (String) -> Unit,
    onCycleSetType: (String) -> Unit,
    onWeightChange: (String, String) -> Unit,
    onRepsChange: (String, String) -> Unit,
    onToggleComplete: (String) -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onInspect)
                ) {
                    Text(
                        text = exerciseUi.exercise.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${exerciseUi.exercise.muscleGroup.titleRu} · Отдых ${exerciseUi.restSeconds}с",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Меню упражнения")
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        if (totalExercises > 1) {
                            DropdownMenuItem(
                                text = { Text("Создать / добавить в суперсет") },
                                onClick = { menuExpanded = false; onCreateSuperset() }
                            )
                        }
                        if (exerciseUi.supersetGroupId != null) {
                            DropdownMenuItem(
                                text = { Text("Убрать из суперсета") },
                                onClick = { menuExpanded = false; onUnlinkSuperset() }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Таймер отдыха (${exerciseUi.restSeconds}с)") },
                            onClick = { menuExpanded = false; onConfigureRest() }
                        )
                        DropdownMenuItem(
                            text = { Text("Заменить упражнение") },
                            onClick = { menuExpanded = false; onReplace() }
                        )
                        if (flatIndex > 0) {
                            DropdownMenuItem(
                                text = { Text("Переместить выше") },
                                onClick = { menuExpanded = false; onMoveUp() }
                            )
                        }
                        if (flatIndex < totalExercises - 1) {
                            DropdownMenuItem(
                                text = { Text("Переместить ниже") },
                                onClick = { menuExpanded = false; onMoveDown() }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Удалить упражнение", color = FailureCrimson) },
                            onClick = { menuExpanded = false; onRemove() }
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Заголовок таблицы подходов
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Сет", Modifier.width(40.dp), textAlign = TextAlign.Center, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Пред.", Modifier.weight(1f), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Кг", Modifier.width(68.dp), textAlign = TextAlign.Center, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Повт.", Modifier.width(58.dp), textAlign = TextAlign.Center, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("✓", Modifier.width(42.dp), textAlign = TextAlign.Center, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            var normalCounter = 0
            exerciseUi.sets.forEachIndexed { setIndex, setUi ->
                if (setUi.setType == SetType.NORMAL) normalCounter++
                val badgeText = if (setUi.setType == SetType.NORMAL) normalCounter.toString() else setUi.setType.shortCode
                val requester = remember(exerciseUi.localId, setIndex) {
                    FocusRequester().also { focusRequesters["${exerciseUi.localId}_$setIndex"] = it }
                }

                SwipeableSetRow(
                    setUi = setUi,
                    badgeText = badgeText,
                    canDelete = exerciseUi.sets.size > 1,
                    focusRequester = requester,
                    onCycleType = { onCycleSetType(setUi.localId) },
                    onWeightChange = { onWeightChange(setUi.localId, it) },
                    onRepsChange = { onRepsChange(setUi.localId, it) },
                    onToggleComplete = { onToggleComplete(setUi.localId) },
                    onDelete = { onDeleteSet(setUi.localId) }
                )
            }

            Spacer(Modifier.height(8.dp))
            FilledTonalButton(
                onClick = onAddSet,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(0.dp)
            ) {
                Text("+ Добавить подход", fontSize = 13.sp)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableSetRow(
    setUi: ActiveSetUi,
    badgeText: String,
    canDelete: Boolean,
    focusRequester: FocusRequester,
    onCycleType: () -> Unit,
    onWeightChange: (String) -> Unit,
    onRepsChange: (String) -> Unit,
    onToggleComplete: () -> Unit,
    onDelete: () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart && canDelete) {
                onDelete()
                true
            } else false
        }
    )

    val rowBg by animateColorAsState(
        targetValue = if (setUi.isCompleted) CompletedGreenBgDark else Color.Transparent,
        label = "setCompletedBg"
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = canDelete,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(10.dp))
                    .background(FailureCrimson)
                    .padding(end = 16.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(Icons.Default.Delete, contentDescription = "Удалить", tint = Color.White)
            }
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(rowBg)
                .padding(horizontal = 4.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val typeTint = when (setUi.setType) {
                SetType.WARMUP -> WarmupAmber
                SetType.DROP -> DropSetViolet
                SetType.FAILURE -> FailureCrimson
                SetType.NORMAL -> MaterialTheme.colorScheme.onSurface
            }

            // Кнопка переключения типа подхода (1 / W / D / F)
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable(onClick = onCycleType),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = badgeText,
                    color = typeTint,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }

            // Previous
            val prevText = if (setUi.previousWeight != null && setUi.previousReps != null) {
                "${setUi.previousWeight.toString().removeSuffix(".0")} × ${setUi.previousReps}"
            } else "—"
            Text(
                text = prevText,
                modifier = Modifier.weight(1f),
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )

            // Кг
            CompactNumericField(
                value = setUi.weightText,
                placeholder = setUi.previousWeight?.toString()?.removeSuffix(".0") ?: "0",
                onValueChange = onWeightChange,
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier
                    .width(64.dp)
                    .focusRequester(focusRequester)
            )

            // Повт.
            CompactNumericField(
                value = setUi.repsText,
                placeholder = setUi.previousReps?.toString() ?: "0",
                onValueChange = onRepsChange,
                keyboardType = KeyboardType.Number,
                modifier = Modifier.width(54.dp)
            )

            // Чекбокс выполнения
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (setUi.isCompleted) CompletedGreen else MaterialTheme.colorScheme.surfaceVariant)
                    .clickable(onClick = onToggleComplete),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Выполнено",
                    tint = if (setUi.isCompleted) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun CompactNumericField(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType,
    modifier: Modifier = Modifier
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    Box(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                fontFamily = FontFamily.Monospace,
                fontSize = 14.sp
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            textStyle = TextStyle(
                color = textColor,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun FloatingRestTimerBar(
    timer: RestTimerUiState,
    onAdjust: (Int) -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = if (timer.totalSeconds > 0) {
        timer.remainingSeconds.toFloat() / timer.totalSeconds.toFloat()
    } else 0f

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 8.dp,
        shadowElevation = 10.dp,
        color = Color(0xFF1B2230)
    ) {
        Column {
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = formatTimer(timer.remainingSeconds.toLong()),
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Text(
                            text = timer.label,
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { onAdjust(-15) }) { Text("-15с", color = Color.White) }
                    TextButton(onClick = { onAdjust(+15) }) { Text("+15с", color = Color.White) }
                    IconButton(onClick = onSkip) {
                        Icon(Icons.Default.Close, contentDescription = "Пропустить", tint = Color.White)
                    }
                }
            }
        }
    }
}

private fun formatTimer(totalSec: Long): String {
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
