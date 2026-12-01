package io.github.volt997.healthcenter.data

import io.github.volt997.healthcenter.data.local.MedicationDao
import io.github.volt997.healthcenter.data.local.toDomain
import io.github.volt997.healthcenter.data.local.toEntity
import io.github.volt997.healthcenter.domain.Medication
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
}
