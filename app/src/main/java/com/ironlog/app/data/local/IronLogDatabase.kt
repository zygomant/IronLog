package com.ironlog.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.ironlog.app.data.local.dao.ExerciseDao
import com.ironlog.app.data.local.dao.RoutineDao
import com.ironlog.app.data.local.dao.WorkoutDao
import com.ironlog.app.data.local.entity.EquipmentType
import com.ironlog.app.data.local.entity.ExerciseEntity
import com.ironlog.app.data.local.entity.MuscleGroup
import com.ironlog.app.data.local.entity.RoutineEntity
import com.ironlog.app.data.local.entity.RoutineExerciseEntity
import com.ironlog.app.data.local.entity.SetEntity
import com.ironlog.app.data.local.entity.SetType
import com.ironlog.app.data.local.entity.SupersetRestMode
import com.ironlog.app.data.local.entity.WorkoutEntity
import com.ironlog.app.data.local.entity.WorkoutExerciseEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class IronLogConverters {
    @TypeConverter fun fromMuscle(v: MuscleGroup): String = v.name
    @TypeConverter fun toMuscle(v: String): MuscleGroup = MuscleGroup.valueOf(v)

    @TypeConverter fun fromEquipment(v: EquipmentType): String = v.name
    @TypeConverter fun toEquipment(v: String): EquipmentType = EquipmentType.valueOf(v)

    @TypeConverter fun fromSetType(v: SetType): String = v.name
    @TypeConverter fun toSetType(v: String): SetType = SetType.valueOf(v)

    @TypeConverter fun fromSupersetRestMode(v: SupersetRestMode): String = v.name
    @TypeConverter fun toSupersetRestMode(v: String): SupersetRestMode = SupersetRestMode.valueOf(v)
}

@Database(
    entities = [
        ExerciseEntity::class,
        WorkoutEntity::class,
        WorkoutExerciseEntity::class,
        SetEntity::class,
        RoutineEntity::class,
        RoutineExerciseEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(IronLogConverters::class)
abstract class IronLogDatabase : RoomDatabase() {
    abstract fun exerciseDao(): ExerciseDao
    abstract fun workoutDao(): WorkoutDao
    abstract fun routineDao(): RoutineDao

    companion object {
        @Volatile
        private var INSTANCE: IronLogDatabase? = null

        fun getInstance(context: Context): IronLogDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): IronLogDatabase {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            return Room.databaseBuilder(
                context.applicationContext,
                IronLogDatabase::class.java,
                "ironlog_offline.db"
            )
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        scope.launch {
                            val instance = getInstance(context)
                            seedInitialData(instance)
                        }
                    }
                })
                .build()
        }

        private suspend fun seedInitialData(db: IronLogDatabase) {
            val exercises = listOf(
                // Грудь (6)
                ExerciseEntity(name = "Жим штанги лежа", muscleGroup = MuscleGroup.CHEST, equipment = EquipmentType.BARBELL, defaultRestSeconds = 120),
                ExerciseEntity(name = "Жим гантелей на наклонной скамье", muscleGroup = MuscleGroup.CHEST, equipment = EquipmentType.DUMBBELL, defaultRestSeconds = 90),
                ExerciseEntity(name = "Разведение гантелей лежа", muscleGroup = MuscleGroup.CHEST, equipment = EquipmentType.DUMBBELL, defaultRestSeconds = 75),
                ExerciseEntity(name = "Сведение рук в кроссовере", muscleGroup = MuscleGroup.CHEST, equipment = EquipmentType.MACHINE, defaultRestSeconds = 60),
                ExerciseEntity(name = "Отжимания на брусьях", muscleGroup = MuscleGroup.CHEST, equipment = EquipmentType.BODYWEIGHT, defaultRestSeconds = 90),
                ExerciseEntity(name = "Жим от груди в тренажере", muscleGroup = MuscleGroup.CHEST, equipment = EquipmentType.MACHINE, defaultRestSeconds = 90),

                // Спина (6)
                ExerciseEntity(name = "Становая тяга", muscleGroup = MuscleGroup.BACK, equipment = EquipmentType.BARBELL, defaultRestSeconds = 150),
                ExerciseEntity(name = "Подтягивания широким хватом", muscleGroup = MuscleGroup.BACK, equipment = EquipmentType.BODYWEIGHT, defaultRestSeconds = 120),
                ExerciseEntity(name = "Тяга штанги в наклоне", muscleGroup = MuscleGroup.BACK, equipment = EquipmentType.BARBELL, defaultRestSeconds = 120),
                ExerciseEntity(name = "Тяга верхнего блока к груди", muscleGroup = MuscleGroup.BACK, equipment = EquipmentType.MACHINE, defaultRestSeconds = 90),
                ExerciseEntity(name = "Тяга горизонтального блока", muscleGroup = MuscleGroup.BACK, equipment = EquipmentType.MACHINE, defaultRestSeconds = 90),
                ExerciseEntity(name = "Тяга гантели одной рукой в наклоне", muscleGroup = MuscleGroup.BACK, equipment = EquipmentType.DUMBBELL, defaultRestSeconds = 75),

                // Ноги (7)
                ExerciseEntity(name = "Приседания со штангой", muscleGroup = MuscleGroup.LEGS, equipment = EquipmentType.BARBELL, defaultRestSeconds = 150),
                ExerciseEntity(name = "Жим ногами в тренажере", muscleGroup = MuscleGroup.LEGS, equipment = EquipmentType.MACHINE, defaultRestSeconds = 120),
                ExerciseEntity(name = "Румынская тяга", muscleGroup = MuscleGroup.LEGS, equipment = EquipmentType.BARBELL, defaultRestSeconds = 120),
                ExerciseEntity(name = "Выпады с гантелями", muscleGroup = MuscleGroup.LEGS, equipment = EquipmentType.DUMBBELL, defaultRestSeconds = 90),
                ExerciseEntity(name = "Разгибание ног в тренажере", muscleGroup = MuscleGroup.LEGS, equipment = EquipmentType.MACHINE, defaultRestSeconds = 75),
                ExerciseEntity(name = "Сгибание ног лежа", muscleGroup = MuscleGroup.LEGS, equipment = EquipmentType.MACHINE, defaultRestSeconds = 75),
                ExerciseEntity(name = "Подъем на носки стоя", muscleGroup = MuscleGroup.LEGS, equipment = EquipmentType.MACHINE, defaultRestSeconds = 60),

                // Плечи (6)
                ExerciseEntity(name = "Армейский жим штанги стоя", muscleGroup = MuscleGroup.SHOULDERS, equipment = EquipmentType.BARBELL, defaultRestSeconds = 120),
                ExerciseEntity(name = "Жим гантелей сидя", muscleGroup = MuscleGroup.SHOULDERS, equipment = EquipmentType.DUMBBELL, defaultRestSeconds = 90),
                ExerciseEntity(name = "Махи гантелями в стороны", muscleGroup = MuscleGroup.SHOULDERS, equipment = EquipmentType.DUMBBELL, defaultRestSeconds = 60),
                ExerciseEntity(name = "Тяга к лицу в кроссовере", muscleGroup = MuscleGroup.SHOULDERS, equipment = EquipmentType.MACHINE, defaultRestSeconds = 60),
                ExerciseEntity(name = "Махи гантелями в наклоне", muscleGroup = MuscleGroup.SHOULDERS, equipment = EquipmentType.DUMBBELL, defaultRestSeconds = 60),
                ExerciseEntity(name = "Шраги со штангой", muscleGroup = MuscleGroup.SHOULDERS, equipment = EquipmentType.BARBELL, defaultRestSeconds = 75),

                // Руки (6)
                ExerciseEntity(name = "Подъем штанги на бицепс", muscleGroup = MuscleGroup.ARMS, equipment = EquipmentType.BARBELL, defaultRestSeconds = 75),
                ExerciseEntity(name = "Молотковые сгибания с гантелями", muscleGroup = MuscleGroup.ARMS, equipment = EquipmentType.DUMBBELL, defaultRestSeconds = 60),
                ExerciseEntity(name = "Концентрированный подъем на бицепс", muscleGroup = MuscleGroup.ARMS, equipment = EquipmentType.DUMBBELL, defaultRestSeconds = 60),
                ExerciseEntity(name = "Французский жим лежа", muscleGroup = MuscleGroup.ARMS, equipment = EquipmentType.BARBELL, defaultRestSeconds = 75),
                ExerciseEntity(name = "Разгибание рук на блоке с канатом", muscleGroup = MuscleGroup.ARMS, equipment = EquipmentType.MACHINE, defaultRestSeconds = 60),
                ExerciseEntity(name = "Жим штанги узким хватом", muscleGroup = MuscleGroup.ARMS, equipment = EquipmentType.BARBELL, defaultRestSeconds = 90),

                // Пресс (5)
                ExerciseEntity(name = "Скручивания на полу", muscleGroup = MuscleGroup.ABS, equipment = EquipmentType.BODYWEIGHT, defaultRestSeconds = 45),
                ExerciseEntity(name = "Подъем ног в висе", muscleGroup = MuscleGroup.ABS, equipment = EquipmentType.BODYWEIGHT, defaultRestSeconds = 60),
                ExerciseEntity(name = "Планка", muscleGroup = MuscleGroup.ABS, equipment = EquipmentType.BODYWEIGHT, defaultRestSeconds = 60),
                ExerciseEntity(name = "Скручивания на верхнем блоке", muscleGroup = MuscleGroup.ABS, equipment = EquipmentType.MACHINE, defaultRestSeconds = 60),
                ExerciseEntity(name = "Русский твист с диском", muscleGroup = MuscleGroup.ABS, equipment = EquipmentType.DUMBBELL, defaultRestSeconds = 45)
            )
            db.exerciseDao().insertAll(exercises)

            // Готовый шаблон «Круговая на всё тело» (5 упражнений в одной связке, отдых после круга)
            val circuitId = db.routineDao().insertRoutine(
                RoutineEntity(
                    name = "Круговая на всё тело",
                    description = "4 круга подряд без пауз внутри круга, отдых 120с после круга"
                )
            )
            db.routineDao().insertRoutineExercises(
                listOf(
                    RoutineExerciseEntity(routineId = circuitId, exerciseId = 13, orderIndex = 0, defaultSets = 4, restSeconds = 120, supersetGroupId = "ss_circuit_fullbody"),
                    RoutineExerciseEntity(routineId = circuitId, exerciseId = 5, orderIndex = 1, defaultSets = 4, restSeconds = 120, supersetGroupId = "ss_circuit_fullbody"),
                    RoutineExerciseEntity(routineId = circuitId, exerciseId = 8, orderIndex = 2, defaultSets = 4, restSeconds = 120, supersetGroupId = "ss_circuit_fullbody"),
                    RoutineExerciseEntity(routineId = circuitId, exerciseId = 20, orderIndex = 3, defaultSets = 4, restSeconds = 120, supersetGroupId = "ss_circuit_fullbody"),
                    RoutineExerciseEntity(routineId = circuitId, exerciseId = 33, orderIndex = 4, defaultSets = 4, restSeconds = 120, supersetGroupId = "ss_circuit_fullbody")
                )
            )

            // Стартовый шаблон «Верх тела — Сила» с суперсетом на руки
            val upperId = db.routineDao().insertRoutine(
                RoutineEntity(
                    name = "Верх тела — Сила",
                    description = "База на грудь и спину + суперсет на бицепс/трицепс"
                )
            )
            db.routineDao().insertRoutineExercises(
                listOf(
                    RoutineExerciseEntity(routineId = upperId, exerciseId = 1, orderIndex = 0, defaultSets = 4, restSeconds = 120),
                    RoutineExerciseEntity(routineId = upperId, exerciseId = 9, orderIndex = 1, defaultSets = 4, restSeconds = 120),
                    RoutineExerciseEntity(routineId = upperId, exerciseId = 2, orderIndex = 2, defaultSets = 3, restSeconds = 90),
                    RoutineExerciseEntity(routineId = upperId, exerciseId = 26, orderIndex = 3, defaultSets = 3, restSeconds = 75, supersetGroupId = "ss_arms"),
                    RoutineExerciseEntity(routineId = upperId, exerciseId = 30, orderIndex = 4, defaultSets = 3, restSeconds = 75, supersetGroupId = "ss_arms")
                )
            )

            val legsId = db.routineDao().insertRoutine(
                RoutineEntity(
                    name = "Ноги и пресс",
                    description = "Присед, румынская тяга и суперсет изоляции"
                )
            )
            db.routineDao().insertRoutineExercises(
                listOf(
                    RoutineExerciseEntity(routineId = legsId, exerciseId = 13, orderIndex = 0, defaultSets = 4, restSeconds = 150),
                    RoutineExerciseEntity(routineId = legsId, exerciseId = 15, orderIndex = 1, defaultSets = 3, restSeconds = 120),
                    RoutineExerciseEntity(routineId = legsId, exerciseId = 17, orderIndex = 2, defaultSets = 3, restSeconds = 75, supersetGroupId = "ss_legs"),
                    RoutineExerciseEntity(routineId = legsId, exerciseId = 18, orderIndex = 3, defaultSets = 3, restSeconds = 75, supersetGroupId = "ss_legs")
                )
            )
        }
    }
}
