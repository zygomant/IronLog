package com.ironlog.app.data.repository

import com.ironlog.app.data.local.entity.EquipmentType
import com.ironlog.app.data.local.entity.ExerciseEntity
import com.ironlog.app.data.local.entity.MuscleGroup
import com.ironlog.app.data.local.entity.SetType
import com.ironlog.app.data.local.entity.SupersetRestMode
import kotlinx.coroutines.flow.first
import org.json.JSONObject

data class ImportResult(
    val importedWorkoutsCount: Int,
    val createdExercisesCount: Int
)

/**
 * Оффлайн-импортер тренировок из Strong CSV, JSON и текстовых заметок ("Жим лежа: 80x8, 82.5x6").
 */
class WorkoutImporter(private val repository: WorkoutRepository) {

    suspend fun importRawText(rawContent: String): ImportResult {
        val trimmed = rawContent.trim()
        require(trimmed.isNotEmpty()) { "Файл пустой" }

        val existing = repository.observeAllExercises().first().toMutableList()
        var createdExercises = 0

        suspend fun resolveExercise(name: String): ExerciseEntity {
            val clean = name.trim()
            val found = existing.firstOrNull { it.name.equals(clean, ignoreCase = true) }
                ?: existing.firstOrNull { it.name.contains(clean, ignoreCase = true) }
            if (found != null) return found

            val newEntity = ExerciseEntity(
                name = clean.ifBlank { "Импортированное упражнение" },
                muscleGroup = MuscleGroup.CHEST,
                equipment = EquipmentType.BARBELL,
                defaultRestSeconds = 90,
                isCustom = true
            )
            val newId = repository.saveExercise(newEntity)
            val saved = newEntity.copy(id = newId)
            existing += saved
            createdExercises++
            return saved
        }

        // 1. JSON (IronLog backup)
        if (trimmed.startsWith("{")) {
            val root = JSONObject(trimmed)
            val workoutsArr = root.optJSONArray("workouts")
                ?: throw IllegalArgumentException("В JSON отсутствует массив workouts")
            var imported = 0
            for (i in 0 until workoutsArr.length()) {
                val wkObj = workoutsArr.getJSONObject(i)
                val exArr = wkObj.optJSONArray("exercises") ?: continue
                val drafts = mutableListOf<DraftExerciseInput>()
                for (j in 0 until exArr.length()) {
                    val exObj = exArr.getJSONObject(j)
                    val ex = resolveExercise(exObj.optString("name", "Упражнение"))
                    val setsArr = exObj.optJSONArray("sets") ?: continue
                    val sets = mutableListOf<DraftSetInput>()
                    for (k in 0 until setsArr.length()) {
                        val sObj = setsArr.getJSONObject(k)
                        val type = when (sObj.optString("type").uppercase()) {
                            "W", "WARMUP" -> SetType.WARMUP
                            "D", "DROP" -> SetType.DROP
                            "F", "FAILURE" -> SetType.FAILURE
                            else -> SetType.NORMAL
                        }
                        sets += DraftSetInput(
                            setType = type,
                            weightKg = sObj.optDouble("weight", 0.0),
                            reps = sObj.optInt("reps", 0),
                            isCompleted = true
                        )
                    }
                    if (sets.isNotEmpty()) {
                        drafts += DraftExerciseInput(
                            exerciseId = ex.id,
                            restSeconds = exObj.optInt("restSeconds", ex.defaultRestSeconds),
                            supersetGroupId = exObj.optString("supersetGroupId").takeIf { it.isNotBlank() && it != "null" },
                            supersetRestMode = SupersetRestMode.ROUND_END,
                            sets = sets
                        )
                    }
                }
                if (drafts.isNotEmpty()) {
                    val finished = System.currentTimeMillis() - i * 60_000L
                    val durationSec = wkObj.optLong("durationMinutes", 45L) * 60L
                    repository.finishAndSaveWorkout(
                        name = wkObj.optString("name", "Импорт #${i + 1}"),
                        routineId = null,
                        startedAt = finished - durationSec * 1000L,
                        finishedAt = finished,
                        exercises = drafts
                    )
                    imported++
                }
            }
            return ImportResult(imported, createdExercises)
        }

        // 2. Strong CSV
        val lines = trimmed.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.size >= 2 && lines.first().contains("Exercise", ignoreCase = true)) {
            val delimiter = if (lines.first().contains(';')) ';' else ','
            val header = lines.first().split(delimiter).map { it.trim().lowercase() }
            val idxWorkout = header.indexOfFirst { it.contains("workout") }
            val idxExercise = header.indexOfFirst { it.contains("exercise") }
            val idxWeight = header.indexOfFirst { it.contains("weight") }
            val idxReps = header.indexOfFirst { it.contains("rep") }

            val byWorkout = linkedMapOf<String, LinkedHashMap<String, MutableList<DraftSetInput>>>()
            for (line in lines.drop(1)) {
                val cols = line.split(delimiter).map { it.trim().trim('"') }
                val wkName = cols.getOrNull(idxWorkout).orEmpty().ifBlank { "Импорт CSV" }
                val exName = cols.getOrNull(idxExercise).orEmpty()
                if (exName.isBlank()) continue
                val w = cols.getOrNull(idxWeight)?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
                val r = cols.getOrNull(idxReps)?.toIntOrNull() ?: 0
                val wkMap = byWorkout.getOrPut(wkName) { linkedMapOf() }
                wkMap.getOrPut(exName) { mutableListOf() } += DraftSetInput(SetType.NORMAL, w, r, true)
            }

            var imported = 0
            byWorkout.forEach { (wkName, exMap) ->
                val drafts = exMap.map { (exName, sets) ->
                    val ex = resolveExercise(exName)
                    DraftExerciseInput(ex.id, ex.defaultRestSeconds, null, SupersetRestMode.ROUND_END, sets)
                }
                if (drafts.isNotEmpty()) {
                    val now = System.currentTimeMillis()
                    repository.finishAndSaveWorkout(wkName, null, now - 45 * 60_000L, now, drafts)
                    imported++
                }
            }
            return ImportResult(imported, createdExercises)
        }

        // 3. Текстовый формат: "Жим штанги лежа: 80x8, 82.5x6"
        val title = if (!lines.first().contains(':')) lines.first() else "Импортированная тренировка"
        val regex = Regex("""(d+(?:[.,]d+)?)s*[xх×*]s*(d+)""", RegexOption.IGNORE_CASE)
        val drafts = mutableListOf<DraftExerciseInput>()
        lines.forEach { line ->
            val colon = line.indexOf(':')
            if (colon <= 0) return@forEach
            val ex = resolveExercise(line.substring(0, colon))
            val sets = regex.findAll(line.substring(colon + 1)).map { m ->
                DraftSetInput(
                    setType = SetType.NORMAL,
                    weightKg = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: 0.0,
                    reps = m.groupValues[2].toIntOrNull() ?: 0,
                    isCompleted = true
                )
            }.toList()
            if (sets.isNotEmpty()) {
                drafts += DraftExerciseInput(ex.id, ex.defaultRestSeconds, null, SupersetRestMode.ROUND_END, sets)
            }
        }
        require(drafts.isNotEmpty()) { "Не удалось распознать формат тренировки" }
        val now = System.currentTimeMillis()
        repository.finishAndSaveWorkout(title, null, now - 45 * 60_000L, now, drafts)
        return ImportResult(1, createdExercises)
    }
}
