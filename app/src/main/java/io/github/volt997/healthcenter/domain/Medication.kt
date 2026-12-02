package io.github.volt997.healthcenter.domain

import java.time.Instant
import java.time.LocalDate

/** How often a medication is taken: a number of doses per day, week or month. */
enum class FrequencyPeriod {
    DAILY,
    WEEKLY,
    MONTHLY,
}

/**
 * Schedule helpers shared by validation, the editor and the dose calculations.
 *
 * A daily schedule carries its count in [Medication.times] and has no day list. Weekly and
 * monthly schedules assign the dose to specific days, so the count and the day list agree.
 */
object MedicationSchedule {
    const val MAX_DAILY_DOSES = 12

    fun maxTimes(period: FrequencyPeriod): Int = when (period) {
        FrequencyPeriod.DAILY -> MAX_DAILY_DOSES
        FrequencyPeriod.WEEKLY -> 7
        FrequencyPeriod.MONTHLY -> 28
    }

    /**
     * Evenly spread days for a count: 2 × weekly is Monday and Thursday, 3 × monthly is the
     * 1st, 10th and 19th. Weekly days are 1..7 (Monday..Sunday), monthly days 1..28 so every
     * month has them.
     */
    fun defaultDays(period: FrequencyPeriod, count: Int): List<Int> {
        if (period == FrequencyPeriod.DAILY) return emptyList()
        val span = if (period == FrequencyPeriod.WEEKLY) 7 else 28
        val safeCount = count.coerceIn(1, span)
        return (0 until safeCount).map { index -> 1 + index * span / safeCount }
    }

    fun isValidDay(period: FrequencyPeriod, day: Int): Boolean = when (period) {
        FrequencyPeriod.DAILY -> false
        FrequencyPeriod.WEEKLY -> day in 1..7
        FrequencyPeriod.MONTHLY -> day in 1..28
    }

    /**
     * Keeps the days that fit the period, de-duplicates and sorts them, then fills up to
     * [count] with the default spread. The editor uses this after every edit so the count and
     * the day list can never disagree.
     */
    fun normalizeDays(period: FrequencyPeriod, count: Int, days: List<Int>): List<Int> {
        if (period == FrequencyPeriod.DAILY) return emptyList()
        val limit = maxTimes(period)
        val kept = days.filter { it in 1..limit }.distinct().sorted().take(count)
        val fill = defaultDays(period, count).filterNot { it in kept }.take(count - kept.size)
        return (kept + fill).sorted()
    }
}

/**
 * One medication the user takes, with its schedule and archive state.
 *
 * [days] is empty for a daily schedule and holds weekdays (1 = Monday) or month days
 * (1..28) for the other periods.
 */
data class Medication(
    val id: Long = 0L,
    val name: String,
    val dosage: String? = null,
    val notes: String? = null,
    val createdAt: Instant,
    val times: Int = 1,
    val period: FrequencyPeriod = FrequencyPeriod.DAILY,
    val days: List<Int> = emptyList(),
    val archivedAt: Instant? = null,
) {
    val isArchived: Boolean get() = archivedAt != null

    /** How many doses this schedule puts on [date]; zero when the day is not scheduled. */
    fun dosesOn(date: LocalDate): Int = when (period) {
        FrequencyPeriod.DAILY -> times
        FrequencyPeriod.WEEKLY -> if (date.dayOfWeek.value in days) 1 else 0
        FrequencyPeriod.MONTHLY -> if (date.dayOfMonth in days) 1 else 0
    }

    fun isScheduledOn(date: LocalDate): Boolean = dosesOn(date) > 0

    /** The first scheduled day on or after [from], or null when nothing is scheduled. */
    fun nextScheduledOn(from: LocalDate): LocalDate? {
        if (period == FrequencyPeriod.DAILY) return from
        var day = from
        repeat(366) {
            if (isScheduledOn(day)) return day
            day = day.plusDays(1)
        }
        return null
    }
}

/** One recorded dose: the scheduled local day, its dose number, and when it was taken. */
data class MedicationIntake(
    val id: Long = 0L,
    val medicationId: Long,
    val dueDate: Long,
    val slotIndex: Int,
    val takenAt: Instant,
)
