package io.github.volt997.healthcenter.domain

import java.time.LocalDate
import java.time.ZoneId

/** One medication with at least one scheduled dose left unrecorded on a day. */
data class MissingDose(
    val medicationId: Long,
    val medicationName: String,
    val missing: Int,
    val scheduled: Int,
)

/**
 * What a day's medication record is missing.
 *
 * [total] is the number of unrecorded **doses**, not the number of medications: a 3 × daily
 * medication with one dose recorded contributes two. The list is ordered by the largest number of
 * missing doses first, then by name, so a notification's most actionable line comes first.
 */
data class DaySummary(
    val date: LocalDate,
    val medications: List<MissingDose>,
) {
    val total: Int get() = medications.sumOf { it.missing }
    val isEmpty: Boolean get() = total == 0
}

/**
 * Pure end-of-day calculation, shared by the notification and the UI.
 *
 * Only active medications that existed on [date] and are scheduled that day can contribute. A
 * recorded dose fills its scheduled slot even when it was taken later (a late dose); an extra or
 * out-of-range mark does not fill a slot. The medication's *current* schedule defines the slots,
 * matching the 30-day strip and the progress line.
 */
object DaySummaryCalculator {
    fun summarize(
        medications: List<Medication>,
        intakes: List<MedicationIntake>,
        date: LocalDate,
        zone: ZoneId,
    ): DaySummary {
        val epochDay = date.toEpochDay()
        val recordedByMedication = intakes
            .filter { it.dueDate == epochDay }
            .groupBy { it.medicationId }

        val missing = medications.mapNotNull { medication ->
            if (medication.isArchived) return@mapNotNull null
            val createdAtDate = medication.createdAt.atZone(zone).toLocalDate()
            if (createdAtDate.isAfter(date)) return@mapNotNull null
            val scheduled = medication.dosesOn(date)
            if (scheduled <= 0) return@mapNotNull null
            val recorded = recordedByMedication[medication.id].orEmpty()
                .count { it.slotIndex in 0 until scheduled }
            val unrecorded = (scheduled - recorded).coerceAtLeast(0)
            if (unrecorded == 0) {
                null
            } else {
                MissingDose(
                    medicationId = medication.id,
                    medicationName = medication.name,
                    missing = unrecorded,
                    scheduled = scheduled,
                )
            }
        }.sortedWith(
            compareByDescending<MissingDose> { it.missing }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.medicationName },
        )

        return DaySummary(date = date, medications = missing)
    }
}
