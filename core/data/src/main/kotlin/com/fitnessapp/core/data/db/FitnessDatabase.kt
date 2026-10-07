package com.fitnessapp.core.data.db

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.DeleteColumn
import androidx.room.RenameTable
import androidx.room.RoomDatabase
import androidx.room.migration.AutoMigrationSpec

@Database(
    entities = [
        ExerciseEntity::class,
        SessionEntity::class,
        SessionExerciseEntity::class,
        LoggedSetEntity::class,
        ProgramEntity::class,
        ProgramDayEntity::class,
        PoolExerciseEntity::class,
    ],
    version = 3,
    exportSchema = true,
    autoMigrations = [
        // v2: programs, program days, planned exercises; program/target columns on sessions.
        AutoMigration(from = 1, to = 2),
        // v3: program days become exercise pools; periodization and per-exercise targets removed.
        AutoMigration(from = 2, to = 3, spec = FitnessDatabase.PoolsMigration::class),
    ],
)
abstract class FitnessDatabase : RoomDatabase() {
    abstract fun exerciseDao(): ExerciseDao
    abstract fun sessionDao(): SessionDao
    abstract fun sessionExerciseDao(): SessionExerciseDao
    abstract fun loggedSetDao(): LoggedSetDao
    abstract fun programDao(): ProgramDao

    @RenameTable(fromTableName = "planned_exercises", toTableName = "pool_exercises")
    @DeleteColumn.Entries(
        DeleteColumn(tableName = "programs", columnName = "goal"),
        DeleteColumn(tableName = "programs", columnName = "periodization"),
        DeleteColumn(tableName = "programs", columnName = "cycle_weeks"),
        DeleteColumn(tableName = "planned_exercises", columnName = "sets"),
        DeleteColumn(tableName = "planned_exercises", columnName = "reps_min"),
        DeleteColumn(tableName = "planned_exercises", columnName = "reps_max"),
        DeleteColumn(tableName = "planned_exercises", columnName = "target_rpe"),
        DeleteColumn(tableName = "workout_sessions", columnName = "week_index"),
        DeleteColumn(tableName = "workout_sessions", columnName = "is_deload"),
        DeleteColumn(tableName = "session_exercises", columnName = "target_sets"),
        DeleteColumn(tableName = "session_exercises", columnName = "target_reps_min"),
        DeleteColumn(tableName = "session_exercises", columnName = "target_reps_max"),
        DeleteColumn(tableName = "session_exercises", columnName = "target_rpe"),
    )
    class PoolsMigration : AutoMigrationSpec
}
