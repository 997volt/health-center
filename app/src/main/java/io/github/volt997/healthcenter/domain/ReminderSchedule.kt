package io.github.volt997.healthcenter.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

/** The next time a scheduled dose should produce a reminder. */
data class ReminderOccurrence(
    val medicationId: Long,
    val slotIndex: Int,
    val dueDate: LocalDate,
    val time: LocalTime,
    val triggerAt: Instant,
)

/**
 * Pure "what is the next reminder" calculation.
 *
 * One occurrence is produced per active dose slot. A slot whose dose is already taken is skipped;
 * daily schedules use the reminder time at the same index, weekly/monthly schedules use the first
 * time on each assigned day. Reminders are local wall-clock times, so a time-zone change keeps
 * 08:00 at 08:00.
 */
object ReminderSchedule {
    private const val HORIZON_DAYS = 366

    fun nextOccurrences(
        medication: Medication,
        taken: Set<Pair<Long, Int>>,
        now: ZonedDateTime,
        horizonDays: Int = HORIZON_DAYS,
    ): List<ReminderOccurrence> {
        if (!medication.remindersEnabled || medication.isArchived) return emptyList()
        val slots = medication.reminderSlots
        if (slots <= 0 || medication.reminderTimes.isEmpty()) return emptyList()

        return (0 until slots).mapNotNull { slot ->
            val time = medication.reminderTimes.getOrNull(
                if (medication.period == FrequencyPeriod.DAILY) slot else 0,
            ) ?: return@mapNotNull null
            nextForSlot(
                medication = medication,
                slot = slot,
                time = time,
                taken = taken,
                now = now,
                horizonDays = horizonDays,
            )
        }.sortedBy { it.triggerAt }
    }

    private fun nextForSlot(
        medication: Medication,
        slot: Int,
        time: LocalTime,
        taken: Set<Pair<Long, Int>>,
        now: ZonedDateTime,
        horizonDays: Int,
    ): ReminderOccurrence? {
        for (offset in 0..horizonDays) {
            val date = now.toLocalDate().plusDays(offset.toLong())
            if (slot >= medication.dosesOn(date)) continue
            if (date.toEpochDay() to slot in taken) continue
            val candidate = date.atTime(time).atZone(now.zone)
            if (candidate.isAfter(now)) {
                return ReminderOccurrence(
                    medicationId = medication.id,
                    slotIndex = slot,
                    dueDate = date,
                    time = time,
                    triggerAt = candidate.toInstant(),
                )
            }
        }
        return null
    }
}
