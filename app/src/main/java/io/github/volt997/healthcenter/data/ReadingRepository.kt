package io.github.volt997.healthcenter.data

import io.github.volt997.healthcenter.data.local.ReadingDao
import io.github.volt997.healthcenter.data.local.toDomain
import io.github.volt997.healthcenter.data.local.toEntity
import io.github.volt997.healthcenter.domain.HealthReading
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ReadingRepository(private val dao: ReadingDao) {
    val readings: Flow<List<HealthReading>> =
        dao.observeAll().map { rows -> rows.mapNotNull { it.toDomain() } }

    /**
     * Inserts a new reading (id 0) or updates the existing row.
     *
     * An update that matches no row is a failure, not a success: the editor was opened on a
     * reading that no longer exists, and telling the user "saved" would be a lie.
     */
    suspend fun save(reading: HealthReading) {
        if (reading.id == 0L) {
            dao.insert(reading.toEntity())
        } else {
            val updated = dao.update(reading.toEntity())
            check(updated == 1) { "Reading ${reading.id} no longer exists" }
        }
    }

    /** Inserts a batch of new readings atomically (used by the CSV import). */
    suspend fun saveAll(readings: List<HealthReading>) {
        if (readings.isEmpty()) return
        dao.insertAll(readings.map { it.toEntity() })
    }

    suspend fun delete(id: Long) = dao.deleteById(id)

    suspend fun clear() = dao.deleteAll()
}
