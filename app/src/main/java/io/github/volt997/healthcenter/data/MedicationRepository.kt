package io.github.volt997.healthcenter.data

import io.github.volt997.healthcenter.data.local.MedicationDao
import io.github.volt997.healthcenter.data.local.MedicationIntakeEntity
import io.github.volt997.healthcenter.data.local.toDomain
import io.github.volt997.healthcenter.data.local.toEntity
import io.github.volt997.healthcenter.domain.Medication
import io.github.volt997.healthcenter.domain.MedicationCsv
import io.github.volt997.healthcenter.domain.MedicationIntake
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class MedicationRepository(private val dao: MedicationDao) {
    /** Every medication, archived ones included; the UI splits the two lists. */
    val medications: Flow<List<Medication>> =
        dao.observeAll().map { rows -> rows.map { it.toDomain() } }

    /** Every recorded dose. Small enough for a personal journal to keep in memory. */
    val intakes: Flow<List<MedicationIntake>> =
        dao.observeIntakes().map { rows -> rows.map { it.toDomain() } }

    suspend fun save(medication: Medication): Medication {
        if (medication.id == 0L) {
            val inserted = dao.insertMedication(medication.toEntity())
            check(inserted != -1L) { "Could not insert ${medication.name}" }
            return medication.copy(id = inserted)
        }
        val updated = dao.updateMedication(medication.toEntity())
        check(updated == 1) { "Medication ${medication.id} no longer exists" }
        return medication
    }

    /** Hides a medication from the active list; every recorded dose is kept. */
    suspend fun archive(id: Long, at: Instant = Instant.now()) {
        check(dao.setArchivedAt(id, at.toEpochMilli()) == 1) { "Medication $id no longer exists" }
    }

    suspend fun restore(id: Long) {
        check(dao.setArchivedAt(id, null) == 1) { "Medication $id no longer exists" }
    }

    /** Only called for a medication with no recorded doses; history is never deleted here. */
    suspend fun delete(id: Long) {
        check(dao.countIntakes(id) == 0) { "Medication $id has recorded doses" }
        dao.deleteMedication(id)
    }

    /** Records one dose; false when that dose was already marked. */
    suspend fun mark(
        medicationId: Long,
        dueDate: Long,
        slotIndex: Int,
        takenAt: Instant = Instant.now(),
    ): Boolean = dao.insertIntake(
        MedicationIntakeEntity(
            medicationId = medicationId,
            dueDate = dueDate,
            slotIndex = slotIndex,
            takenAt = takenAt.toEpochMilli(),
        ),
    ) != -1L

    suspend fun unmark(medicationId: Long, dueDate: Long, slotIndex: Int): Boolean =
        dao.deleteIntake(medicationId, dueDate, slotIndex) == 1

    suspend fun changeTime(
        medicationId: Long,
        dueDate: Long,
        slotIndex: Int,
        takenAt: Instant,
    ): Boolean = dao.updateIntakeTime(
        medicationId,
        dueDate,
        slotIndex,
        takenAt.toEpochMilli(),
    ) == 1

    /**
     * Everything the medication CSV needs, read in one snapshot.
     */
    suspend fun exportSnapshot(): MedicationCsv.Export {
        val medicationRows = dao.allMedications()
        val names = medicationRows.associate { it.id to it.name }
        val intakes = dao.allIntakes().mapNotNull { intake ->
            names[intake.medicationId]?.let { name ->
                MedicationIntake(
                    id = intake.id,
                    medicationId = intake.medicationId,
                    dueDate = intake.dueDate,
                    slotIndex = intake.slotIndex,
                    takenAt = Instant.ofEpochMilli(intake.takenAt),
                )
            }
        }
        return MedicationCsv.Export(
            medications = medicationRows.map { it.toDomain() },
            intakes = intakes,
        )
    }

    /**
     * Merges a decoded file into this device.
     *
     * A medication is matched by exact name and created only when missing (keeping its archived
     * state); a dose already recorded for that medication, day and dose number is left alone.
     * A partially failed import can be re-run safely.
     */
    suspend fun import(decoded: MedicationCsv.Decoded): MedicationCsv.ImportCounts {
        val byName = linkedMapOf<String, Medication>()
        dao.allMedications().sortedBy { it.id }.forEach { entity ->
            byName.putIfAbsent(entity.name, entity.toDomain())
        }

        var medications = 0
        var withReminders = 0
        decoded.medications.forEach { medication ->
            if (byName.containsKey(medication.name)) return@forEach
            val id = dao.insertMedication(medication.toEntity())
            check(id != -1L) { "Could not insert ${medication.name}" }
            byName[medication.name] = medication.copy(id = id)
            medications++
            if (medication.remindersEnabled) withReminders++
        }

        var marks = 0
        var skipped = decoded.skipped
        decoded.marks.forEach { mark ->
            val medication = byName[mark.medicationName]
            if (medication == null) {
                skipped++
                return@forEach
            }
            // A dose only exists on a day and slot the schedule actually covers. A hand-edited
            // or stale file must not create an invisible mark the card can never show.
            val slotsThatDay = medication.dosesOn(LocalDate.ofEpochDay(mark.dueDate))
            if (mark.slotIndex !in 0 until slotsThatDay) {
                skipped++
                return@forEach
            }
            val inserted = dao.insertIntake(
                MedicationIntakeEntity(
                    medicationId = medication.id,
                    dueDate = mark.dueDate,
                    slotIndex = mark.slotIndex,
                    takenAt = mark.takenAt.toEpochMilli(),
                ),
            )
            if (inserted != -1L) marks++
        }

        return MedicationCsv.ImportCounts(
            medications = medications,
            marks = marks,
            skipped = skipped,
            medicationsWithReminders = withReminders,
        )
    }
}
