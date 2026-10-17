package com.fitnessapp.core.data.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.ExerciseSegment
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.NutritionRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Energy
import com.fitnessapp.core.domain.calc.DailyHealth
import com.fitnessapp.core.domain.calc.Readiness
import com.fitnessapp.core.domain.calc.ReadinessCalculator
import com.fitnessapp.core.domain.repository.HealthAvailability
import com.fitnessapp.core.domain.repository.HealthRepository
import com.fitnessapp.core.domain.repository.HealthSyncResult
import com.fitnessapp.core.domain.repository.HealthWorkout
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId
import javax.inject.Inject
import kotlin.reflect.KClass

/** Reads the data Samsung Health (or any other app) writes to Health Connect, and writes finished workouts. */
internal class HealthConnectRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) : HealthRepository {

    private val sleepPermission = HealthPermission.getReadPermission(SleepSessionRecord::class)
    private val heartRatePermission = HealthPermission.getReadPermission(HeartRateRecord::class)
    private val restingHrPermission = HealthPermission.getReadPermission(RestingHeartRateRecord::class)
    private val stepsPermission = HealthPermission.getReadPermission(StepsRecord::class)
    private val nutritionPermission = HealthPermission.getReadPermission(NutritionRecord::class)

    private val readPermissions =
        setOf(sleepPermission, heartRatePermission, restingHrPermission, stepsPermission, nutritionPermission)

    private val writePermissions = setOf(
        HealthPermission.getWritePermission(ExerciseSessionRecord::class),
        HealthPermission.getWritePermission(ActiveCaloriesBurnedRecord::class),
    )

    // Total (active + resting) calories as well, which Samsung Health shows on the imported workout.
    // Optional: written only when granted.
    private val totalCaloriesPermission = HealthPermission.getWritePermission(TotalCaloriesBurnedRecord::class)

    override val permissions: Set<String> = readPermissions + writePermissions + totalCaloriesPermission

    private val client by lazy { HealthConnectClient.getOrCreate(context) }

    private fun sdkAvailable() = HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE

    override suspend fun availability(): HealthAvailability =
        when (HealthConnectClient.getSdkStatus(context)) {
            HealthConnectClient.SDK_AVAILABLE ->
                if ((grantedPermissions() intersect readPermissions).isEmpty()) HealthAvailability.NEEDS_PERMISSION
                else HealthAvailability.READY
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthAvailability.UPDATE_REQUIRED
            else -> HealthAvailability.UNAVAILABLE
        }

    private suspend fun grantedPermissions(): Set<String> =
        runCatching { client.permissionController.getGrantedPermissions() intersect permissions }.getOrDefault(emptySet())

    override suspend fun missingPermissions(): Set<String> =
        if (sdkAvailable()) permissions - grantedPermissions() else emptySet()

    override suspend fun writeWorkout(workout: HealthWorkout): HealthSyncResult {
        if (!sdkAvailable()) return HealthSyncResult.UNAVAILABLE
        val granted = grantedPermissions()
        if (!granted.containsAll(writePermissions)) return HealthSyncResult.NO_PERMISSION
        val writeTotal = totalCaloriesPermission in granted
        val zone = ZoneId.systemDefault()
        val start = Instant.ofEpochMilli(workout.startedAt)
        val end = Instant.ofEpochMilli(workout.endedAt)
        val startOffset = zone.rules.getOffset(start)
        val endOffset = zone.rules.getOffset(end)
        // Same client IDs with a newer version overwrite what was written before.
        val version = System.currentTimeMillis()
        val device = Device(type = Device.TYPE_PHONE)
        val records = buildList {
            add(
                ExerciseSessionRecord(
                    startTime = start,
                    startZoneOffset = startOffset,
                    endTime = end,
                    endZoneOffset = endOffset,
                    metadata = Metadata.manualEntry(sessionClientId(workout.sessionId), version, device),
                    exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING,
                    title = workout.title,
                    segments = workout.pauses.map {
                        ExerciseSegment(
                            startTime = Instant.ofEpochMilli(it.startedAt),
                            endTime = Instant.ofEpochMilli(it.endedAt!!),
                            segmentType = ExerciseSegment.EXERCISE_SEGMENT_TYPE_PAUSE,
                        )
                    },
                ),
            )
            workout.activeKcal?.let { kcal ->
                add(
                    ActiveCaloriesBurnedRecord(
                        startTime = start,
                        startZoneOffset = startOffset,
                        endTime = end,
                        endZoneOffset = endOffset,
                        energy = Energy.kilocalories(kcal),
                        metadata = Metadata.manualEntry(caloriesClientId(workout.sessionId), version, device),
                    ),
                )
            }
            workout.totalKcal?.takeIf { writeTotal }?.let { kcal ->
                add(
                    TotalCaloriesBurnedRecord(
                        startTime = start,
                        startZoneOffset = startOffset,
                        endTime = end,
                        endZoneOffset = endOffset,
                        energy = Energy.kilocalories(kcal),
                        metadata = Metadata.manualEntry(totalCaloriesClientId(workout.sessionId), version, device),
                    ),
                )
            }
        }
        return runCatching {
            client.insertRecords(records)
            if (workout.activeKcal == null) {
                client.deleteRecords(ActiveCaloriesBurnedRecord::class, emptyList(), listOf(caloriesClientId(workout.sessionId)))
            }
            if (workout.totalKcal == null && writeTotal) {
                client.deleteRecords(TotalCaloriesBurnedRecord::class, emptyList(), listOf(totalCaloriesClientId(workout.sessionId)))
            }
            HealthSyncResult.SYNCED
        }.getOrDefault(HealthSyncResult.FAILED)
    }

    override suspend fun deleteWorkout(sessionId: String) {
        if (!sdkAvailable()) return
        // Separately, so a missing permission for one type doesn't stop the others.
        runCatching { client.deleteRecords(ExerciseSessionRecord::class, emptyList(), listOf(sessionClientId(sessionId))) }
        runCatching { client.deleteRecords(ActiveCaloriesBurnedRecord::class, emptyList(), listOf(caloriesClientId(sessionId))) }
        runCatching { client.deleteRecords(TotalCaloriesBurnedRecord::class, emptyList(), listOf(totalCaloriesClientId(sessionId))) }
    }

    private fun sessionClientId(sessionId: String) = "workout-$sessionId"
    private fun caloriesClientId(sessionId: String) = "workout-calories-$sessionId"
    private fun totalCaloriesClientId(sessionId: String) = "workout-total-calories-$sessionId"

    override suspend fun readiness(at: Long): Readiness? {
        if (availability() != HealthAvailability.READY) return null
        val granted = grantedPermissions()
        val zone = ZoneId.systemDefault()
        val end = Instant.ofEpochMilli(at)
        val today = end.atZone(zone).toLocalDate()
        val firstDay = today.minusDays(ReadinessCalculator.BASELINE_DAYS.toLong())
        // Start the evening before so the first day's night of sleep is included.
        val start = firstDay.atStartOfDay(zone).minusHours(12).toInstant()

        val sleep = if (sleepPermission in granted) readAll(SleepSessionRecord::class, start, end) else emptyList()
        val sleepByDay = sleep.groupBy { it.endTime.atZone(zone).toLocalDate() }
        val sleepHrByDay = if (heartRatePermission in granted) {
            sleepByDay.mapValues { (_, sessions) ->
                sessions.flatMap { s -> readAll(HeartRateRecord::class, s.startTime, s.endTime).flatMap { it.samples } }
                    .map { it.beatsPerMinute.toDouble() }
                    .takeIf { it.isNotEmpty() }?.average()
            }
        } else {
            emptyMap()
        }
        val restingHrByDay = if (restingHrPermission in granted) {
            readAll(RestingHeartRateRecord::class, start, end)
                .groupBy { it.time.atZone(zone).toLocalDate() }
                .mapValues { (_, records) -> records.map { it.beatsPerMinute.toDouble() }.average() }
        } else {
            emptyMap()
        }
        val stepsByDay = if (stepsPermission in granted) readDailySteps(firstDay, today, zone) else emptyMap()

        // Calories each day before the same time of day as the workout, to compare like with like.
        val workoutTime = end.atZone(zone).toLocalTime()
        val caloriesByDay = if (nutritionPermission in granted) {
            readAll(NutritionRecord::class, firstDay.atStartOfDay(zone).toInstant(), end)
                .map { it.startTime.atZone(zone) to it }
                .filter { (time, _) -> time.toLocalTime() < workoutTime }
                .groupBy({ (time, _) -> time.toLocalDate() }, { (_, record) -> record.energy?.inKilocalories ?: 0.0 })
                .mapValues { (_, kcal) -> kcal.sum() }
        } else {
            emptyMap()
        }

        val days = generateSequence(firstDay) { it.plusDays(1) }.takeWhile { !it.isAfter(today) }.map { date ->
            DailyHealth(
                date = date,
                sleepMinutes = sleepByDay[date]?.sumOf { it.asleepMinutes() }?.takeIf { it > 0 },
                sleepingHr = sleepHrByDay[date] ?: restingHrByDay[date],
                steps = stepsByDay[date],
                caloriesBeforeWorkout = caloriesByDay[date],
            )
        }.toList()
        return ReadinessCalculator.assess(today = days.last(), history = days.dropLast(1))
    }

    override suspend fun sleepMinutesByDay(from: LocalDate, to: LocalDate): Map<LocalDate, Int> {
        if (!sdkAvailable() || sleepPermission !in grantedPermissions()) return emptyMap()
        val zone = ZoneId.systemDefault()
        // Start the evening before so the first day's night of sleep is included.
        val start = from.atStartOfDay(zone).minusHours(12).toInstant()
        val end = to.plusDays(1).atStartOfDay(zone).toInstant()
        return readAll(SleepSessionRecord::class, start, end)
            .groupBy { it.endTime.atZone(zone).toLocalDate() }
            .filterKeys { !it.isBefore(from) && !it.isAfter(to) }
            .mapValues { (_, sessions) -> sessions.sumOf { it.asleepMinutes() } }
            .filterValues { it > 0 }
    }

    private suspend fun readDailySteps(from: LocalDate, until: LocalDate, zone: ZoneId): Map<LocalDate, Long> =
        runCatching {
            client.aggregateGroupByPeriod(
                AggregateGroupByPeriodRequest(
                    metrics = setOf(StepsRecord.COUNT_TOTAL),
                    timeRangeFilter = TimeRangeFilter.between(from.atStartOfDay(), until.atStartOfDay()),
                    timeRangeSlicer = Period.ofDays(1),
                ),
            ).mapNotNull { group -> group.result[StepsRecord.COUNT_TOTAL]?.let { group.startTime.toLocalDate() to it } }
                .toMap()
        }.getOrDefault(emptyMap())

    /** Every record of [type] in the range, across pages; empty if reading fails. */
    private suspend fun <T : Record> readAll(type: KClass<T>, start: Instant, end: Instant): List<T> =
        runCatching {
            buildList {
                var pageToken: String? = null
                do {
                    val response = client.readRecords(
                        ReadRecordsRequest(type, TimeRangeFilter.between(start, end), pageToken = pageToken),
                    )
                    addAll(response.records)
                    pageToken = response.pageToken
                } while (pageToken != null)
            }
        }.getOrDefault(emptyList())

    private fun SleepSessionRecord.asleepMinutes(): Int {
        val awake = stages
            .filter { it.stage in AWAKE_STAGES }
            .sumOf { Duration.between(it.startTime, it.endTime).toMinutes() }
        return (Duration.between(startTime, endTime).toMinutes() - awake).toInt()
    }

    private companion object {
        val AWAKE_STAGES = setOf(
            SleepSessionRecord.STAGE_TYPE_AWAKE,
            SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED,
            SleepSessionRecord.STAGE_TYPE_OUT_OF_BED,
        )
    }
}
