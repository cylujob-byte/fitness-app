package com.fitnessapp.core.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.DeleteColumn
import androidx.room.RenameTable
import androidx.room.RoomDatabase
import androidx.room.migration.AutoMigrationSpec
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ExerciseEntity::class,
        SessionEntity::class,
        SessionExerciseEntity::class,
        LoggedSetEntity::class,
        ProgramEntity::class,
        ProgramDayEntity::class,
        PoolExerciseEntity::class,
        EquipmentSetupEntity::class,
        BodyPhotoEntity::class,
        BodyWeightEntity::class,
        WeeklyReviewEntity::class,
        SessionPauseEntity::class,
    ],
    version = FitnessDatabase.VERSION,
    exportSchema = true,
    autoMigrations = [
        // v2: programs, program days, planned exercises; program/target columns on sessions.
        AutoMigration(from = 1, to = 2),
        // v3: program days become exercise pools; periodization and per-exercise targets removed.
        AutoMigration(from = 2, to = 3, spec = FitnessDatabase.PoolsMigration::class),
        // v4: equipment setups per exercise; sets keep the load as entered (kg/lb, plates, level).
        AutoMigration(from = 3, to = 4, spec = FitnessDatabase.SetupsMigration::class),
        // v5: warm-up flag on sets.
        AutoMigration(from = 4, to = 5),
        // v6: body progress photos.
        AutoMigration(from = 5, to = 6),
        // v7: camera zoom on body photos.
        AutoMigration(from = 6, to = 7),
        // v8: body weights; Health Connect sync state on sessions.
        AutoMigration(from = 7, to = 8),
        // v9: saved weekly reviews.
        AutoMigration(from = 8, to = 9),
        // v10: pauses within a workout.
        AutoMigration(from = 9, to = 10),
        // v11: add sort_order to exercises.
        AutoMigration(from = 10, to = 11),
        // v12: phone angle on body photos.
        AutoMigration(from = 11, to = 12),
    ],
)
abstract class FitnessDatabase : RoomDatabase() {
    abstract fun exerciseDao(): ExerciseDao
    abstract fun sessionDao(): SessionDao
    abstract fun sessionExerciseDao(): SessionExerciseDao
    abstract fun loggedSetDao(): LoggedSetDao
    abstract fun programDao(): ProgramDao
    abstract fun setupDao(): SetupDao
    abstract fun photoDao(): PhotoDao
    abstract fun bodyWeightDao(): BodyWeightDao
    abstract fun weeklyReviewDao(): WeeklyReviewDao
    abstract fun pauseDao(): PauseDao

    companion object {
        const val NAME = "fitness.db"
        const val VERSION = 12

        /**
         * True when the database on disk was written by a newer build than this one. Room has
         * no way back from that and throws on first use, so the app checks before touching it.
         */
        fun isNewerThanApp(context: Context): Boolean {
            val file = context.getDatabasePath(NAME)
            if (!file.exists()) return false
            return runCatching {
                SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { it.version > VERSION }
            }.getOrDefault(false)
        }
    }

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

    /** Existing sessions use the default setup; existing sets were entered as kg. */
    class SetupsMigration : AutoMigrationSpec {
        override fun onPostMigrate(db: SupportSQLiteDatabase) {
            db.execSQL("UPDATE session_exercises SET setup_id = 'default-' || exercise_id")
            db.execSQL("UPDATE logged_sets SET load_value = weight_kg")
        }
    }
}
