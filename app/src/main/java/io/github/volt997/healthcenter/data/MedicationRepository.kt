package io.github.volt997.healthcenter.data

import io.github.volt997.healthcenter.data.local.MedicationDao
import io.github.volt997.healthcenter.data.local.MedicationIntakeEntity
import io.github.volt997.healthcenter.data.local.toDomain
import io.github.volt997.healthcenter.data.local.toEntity
import io.github.volt997.healthcenter.domain.Medication
import io.github.volt997.healthcenter.domain.MedicationCsv
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class MedicationRepository(private val dao: MedicationDao) {
    val medications: Flow<List<Medication>> =
        dao.observeAll().map { rows -> rows.map { it.toDomain() } }

    /**
     * Every medication's marked days, keyed by medication id.
     *
     * Intake rows are tiny and a personal journal has only a few years of them, so the whole map
     * is kept in memory. Keeping all days also lets the UI show any window without a new query.
     */
    val takenDays: Flow<Map<Long, Set<Long>>> = dao.observeIntakes().map { rows ->
        rows.groupBy({ it.medicationId }, { it.epochDay })
            .mapValues { (_, days) -> days.toSet() }
    }

    suspend fun save(medication: Medication) {
        if (medication.id == 0L) {
            val inserted = dao.insertMedication(medication.toEntity())
            check(inserted != -1L) { "Could not insert ${medication.name}" }
        } else {
            val updated = dao.updateMedication(medication.toEntity())
            check(updated == 1) { "Medication ${medication.id} no longer exists" }
        }
    }

    suspend fun delete(id: Long) = dao.deleteMedication(id)

    /** Removes every medication and, by cascade, every daily mark. */
    suspend fun clear() = dao.deleteAllMedications()

    /** Marks today taken, or removes the mark; returns the new state. */
    suspend fun toggleTaken(
        medicationId: Long,
        epochDay: Long,
        takenAt: Long = System.currentTimeMillis(),
    ): Boolean = dao.toggleIntake(medicationId, epochDay, takenAt)

    /**
     * Everything the medication CSV needs, read in one snapshot.
     *
     * The UI only keeps marked days; the export also carries the wall-clock time, so it queries
     * the rows rather than the displayed map.
     */
    suspend fun exportSnapshot(): MedicationCsv.Export {
        val rows = dao.allMedications()
        val names = rows.associate { it.id to it.name }
        val marks = dao.allIntakes().mapNotNull { intake ->
            val name = names[intake.medicationId] ?: return@mapNotNull null
            MedicationCsv.Mark(
                medicationName = name,
                epochDay = intake.epochDay,
                takenAt = Instant.ofEpochMilli(intake.takenAt),
            )
        }
        return MedicationCsv.Export(
            medications = rows.map { it.toDomain() },
            marks = marks,
        )
    }

    /**
     * Merges a decoded file into this device.
     *
     * A medication is matched by exact name and created only when it is missing; a mark already
     * present for that medication and day is left alone. Re-importing a file is therefore safe,
     * and a partially failed import can simply be run again.
     */
    suspend fun import(decoded: MedicationCsv.Decoded): MedicationCsv.ImportCounts {
        // One name -> id map instead of a lookup per row: a file can carry thousands of marks.
        // Names are matched exactly; keep the first row by id when a name is duplicated.
        val byName = linkedMapOf<String, Long>()
        dao.allMedications().sortedBy { it.id }.forEach { byName.putIfAbsent(it.name, it.id) }

        var medications = 0
        decoded.medications.forEach { medication ->
            if (byName.containsKey(medication.name)) return@forEach
            val id = dao.insertMedication(medication.toEntity())
            check(id != -1L) { "Could not insert ${medication.name}" }
            byName[medication.name] = id
            medications++
        }

        var marks = 0
        decoded.marks.forEach { mark ->
            val medicationId = byName[mark.medicationName] ?: return@forEach
            val inserted = dao.insertIntake(
                MedicationIntakeEntity(
                    medicationId = medicationId,
                    epochDay = mark.epochDay,
                    takenAt = mark.takenAt.toEpochMilli(),
                ),
            )
            if (inserted != -1L) marks++
        }
        return MedicationCsv.ImportCounts(
            medications = medications,
            marks = marks,
            skipped = decoded.skipped,
        )
    }
}
