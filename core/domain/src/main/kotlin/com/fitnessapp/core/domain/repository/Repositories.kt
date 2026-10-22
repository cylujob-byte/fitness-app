package com.fitnessapp.core.domain.repository

import com.fitnessapp.core.domain.calc.HistorySet
import com.fitnessapp.core.domain.calc.Readiness
import com.fitnessapp.core.domain.calc.ReviewText
import com.fitnessapp.core.domain.calc.WeeklyStats
import com.fitnessapp.core.domain.calc.WorkoutReview
import com.fitnessapp.core.domain.model.BodyWeight
import com.fitnessapp.core.domain.model.BodyPhoto
import com.fitnessapp.core.domain.model.Equipment
import com.fitnessapp.core.domain.model.EquipmentSetup
import com.fitnessapp.core.domain.model.Exercise
import com.fitnessapp.core.domain.model.MuscleGroup
import com.fitnessapp.core.domain.model.PausePeriod
import com.fitnessapp.core.domain.model.PhoneTilt
import com.fitnessapp.core.domain.model.Program
import com.fitnessapp.core.domain.model.ProgramDay
import com.fitnessapp.core.domain.model.ProgramTemplate
import com.fitnessapp.core.domain.model.SessionDetail
import com.fitnessapp.core.domain.model.SessionSummary
import com.fitnessapp.core.domain.model.WeightUnit
import com.fitnessapp.core.domain.model.WorkoutSession
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface ExerciseRepository {
    fun observeAll(): Flow<List<Exercise>>
    suspend fun add(name: String, muscleGroup: MuscleGroup, equipment: Equipment): Exercise
    suspend fun delete(id: String)
    suspend fun rename(id: String, name: String)

    /** The exercise's equipment setups, the default one first. */
    fun observeSetups(exerciseId: String): Flow<List<EquipmentSetup>>

    /** Creates the setup when its ID is blank, otherwise updates it; returns the ID. */
    suspend fun saveSetup(setup: EquipmentSetup): String

    /**
     * Deletes a setup that has no logged sets; exercises currently on it move to the default
     * setup. Returns false, deleting nothing, when sets were logged on it or it is the default.
     */
    suspend fun deleteSetup(setup: EquipmentSetup): Boolean

    /** Inserts any built-in exercises, and default setups, that aren't in the database yet. */
    suspend fun ensureSeeded()

    /** Exercises removed from the library; their history is kept and they can be restored. */
    fun observeDeleted(): Flow<List<Exercise>>

    /** Puts a deleted exercise back in the library, with its history. */
    suspend fun restore(id: String)

    /** Saves the order of one muscle group's exercises as dragged; [ids] are in their new order. */
    suspend fun reorder(ids: List<String>)
}

interface WorkoutRepository {
    fun observeSummaries(): Flow<List<SessionSummary>>
    fun observeActiveSession(): Flow<WorkoutSession?>
    fun observeSessionDetail(sessionId: String): Flow<SessionDetail?>

    /** Returns the in-progress session if there is one, otherwise starts a new free-form session. */
    suspend fun startOrResumeSession(): String

    /**
     * Returns the in-progress session if there is one, otherwise starts an empty session for [day];
     * exercises are then added one at a time from the day's pool as the gym allows.
     */
    suspend fun startDayWorkout(day: ProgramDay): String

    /** Start time of the most recent session per program day ID. */
    fun observeLastTrainedByDay(): Flow<Map<String, Long>>

    /** Every logged working set (no warm-ups) of the exercise across all its setups, oldest first. */
    fun observeExerciseHistory(exerciseId: String): Flow<List<HistorySet>>

    /** Closes a pause still running at the finish, so the time after it doesn't count. */
    suspend fun finishSession(sessionId: String, note: String)

    /** Stops the workout clock, e.g. while waiting for equipment; does nothing if already paused. */
    suspend fun pauseSession(sessionId: String)
    suspend fun resumeSession(sessionId: String)
    suspend fun saveNote(sessionId: String, note: String)

    /**
     * Each exercise's best set against the last time: the previous session of the same program
     * day, or for a free workout (or a day's first session) the exercise's previous session.
     */
    fun observeReview(sessionId: String): Flow<WorkoutReview?>
    suspend fun deleteSession(sessionId: String)

    /** Adds the exercise on the setup it was last done on. */
    suspend fun addExercise(sessionId: String, exerciseId: String)
    suspend fun changeSetup(sessionExerciseId: String, setupId: String)
    suspend fun removeSessionExercise(sessionExerciseId: String)

    /** Moves an exercise within its session by [delta] positions (negative = earlier). */
    suspend fun moveSessionExercise(sessionExerciseId: String, delta: Int)

    /**
     * [value] is entered the way the exercise's setup records it: a weight, plates per side
     * (the setup's base weight is added), or a level; [unit] is ignored for levels.
     * Logging a set resumes a paused workout.
     */
    suspend fun addSet(sessionExerciseId: String, value: Double, unit: WeightUnit, reps: Int, rpe: Double?, isWarmup: Boolean)

    /** Keeps the set's mode and base weight. */
    suspend fun updateSet(setId: String, value: Double, unit: WeightUnit, reps: Int, rpe: Double?, isWarmup: Boolean)
    suspend fun deleteSet(setId: String)
}

interface ProgramRepository {
    fun observePrograms(): Flow<List<Program>>
    fun observeProgram(programId: String): Flow<Program?>
    fun observeActiveProgram(): Flow<Program?>

    val templates: List<ProgramTemplate>
    suspend fun createFromTemplate(templateId: String): String

    /** Creates a program with one empty training day and an empty shared 核心 pool. */
    suspend fun createProgram(name: String): String
    suspend fun renameProgram(programId: String, name: String)
    suspend fun setActive(programId: String, active: Boolean)
    suspend fun deleteProgram(programId: String)

    suspend fun addDay(programId: String, name: String, isShared: Boolean = false)
    suspend fun renameDay(dayId: String, name: String)
    suspend fun deleteDay(dayId: String)

    /** Adds [exerciseId] to the pool unless it's already there. */
    suspend fun addToPool(dayId: String, exerciseId: String)
    suspend fun removeFromPool(poolExerciseId: String)
}

enum class HealthAvailability {
    /** Health Connect isn't supported on this device. */
    UNAVAILABLE,

    /** The Health Connect app needs to be installed or updated. */
    UPDATE_REQUIRED,

    /** None of the read permissions has been granted yet. */
    NEEDS_PERMISSION,
    READY,
}

enum class HealthSyncResult { SYNCED, UNAVAILABLE, NO_PERMISSION, FAILED }

/** A finished workout as written to Health Connect. Times are epoch milliseconds. */
data class HealthWorkout(
    val sessionId: String,
    val title: String,
    val startedAt: Long,
    val endedAt: Long,
    /** Paused stretches within [startedAt, endedAt], all closed. */
    val pauses: List<PausePeriod> = emptyList(),
    /** Null leaves calories out (and removes ones written before); same for [totalKcal]. */
    val activeKcal: Double?,
    /** Active plus resting calories over the workout. */
    val totalKcal: Double?,
)

interface HealthRepository {
    /** Every Health Connect permission to request: reads for readiness, writes for workouts. */
    val permissions: Set<String>

    suspend fun availability(): HealthAvailability

    /** Which of [permissions] are not granted; empty when Health Connect isn't available. */
    suspend fun missingPermissions(): Set<String>

    /** Writes, or overwrites, the workout and its calories. */
    suspend fun writeWorkout(workout: HealthWorkout): HealthSyncResult

    /** Removes what [writeWorkout] wrote for the session, if anything. */
    suspend fun deleteWorkout(sessionId: String)

    /** Minutes asleep per day in [from, to], by the day the night ended on; days without data are left out. */
    suspend fun sleepMinutesByDay(from: LocalDate, to: LocalDate): Map<LocalDate, Int>

    /** Readiness for a workout starting at [at] (epoch millis); null when Health Connect isn't ready. */
    suspend fun readiness(at: Long): Readiness?
}

/** Keeps Health Connect in step with the app's finished workouts. */
interface WorkoutHealthSync {
    /** Writes the finished session, with calories from the latest body weight on or before its day. */
    suspend fun sync(sessionId: String): HealthSyncResult

    /** Syncs again only if the session was synced before, e.g. after its sets were edited. */
    suspend fun resyncIfSynced(sessionId: String)

    suspend fun remove(sessionId: String)
}

interface BodyWeightRepository {
    fun observeLatest(): Flow<BodyWeight?>
    suspend fun add(value: Double, unit: WeightUnit)
}

interface PhotoRepository {
    /** Newest first. */
    fun observePhotos(): Flow<List<BodyPhoto>>

    suspend fun add(uri: String, takenAt: Long, sessionId: String?, zoomRatio: Float, tilt: PhoneTilt?)

    /** Removes the photo from the app and deletes the image from the gallery. */
    suspend fun delete(photo: BodyPhoto)

    /**
     * Re-creates photos the app can no longer read. Android only lets an app open images it
     * created itself, which is lost when the app's data is cleared or it is reinstalled. Each
     * `<photo id>.jpg` placed in the app's `files/photo-restore` folder is saved to the gallery
     * again as the app's own image and its record repointed. Returns how many were restored.
     */
    suspend fun restoreFromFiles(): Int
}

/** A week's review wording as last generated. */
data class SavedReview(val text: ReviewText, val byAi: Boolean, val generatedAt: Long)

interface WeeklyReviewRepository {
    /** The numbers for the week starting on [weekStart] (a Monday), computed fresh. */
    suspend fun stats(weekStart: LocalDate): WeeklyStats

    fun observeSaved(weekStart: LocalDate): Flow<SavedReview?>
    suspend fun save(weekStart: LocalDate, text: ReviewText, byAi: Boolean)
}
