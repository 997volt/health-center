package io.github.volt997.healthcenter.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MedicationDao {
    /** Unordered on purpose: SQLite's NOCASE folds ASCII only, so the UI sorts by locale. */
    @Query("SELECT * FROM medications")
    fun observeAll(): Flow<List<MedicationEntity>>

    @Query("SELECT * FROM medications")
    suspend fun allMedications(): List<MedicationEntity>

    @Query("SELECT * FROM medications WHERE name = :name ORDER BY id LIMIT 1")
    suspend fun findByName(name: String): MedicationEntity?

    @Query("SELECT * FROM medication_intakes")
    fun observeIntakes(): Flow<List<MedicationIntakeEntity>>

    @Query("SELECT * FROM medication_intakes ORDER BY medicationId, epochDay")
    suspend fun allIntakes(): List<MedicationIntakeEntity>

    @Insert
    suspend fun insertMedication(medication: MedicationEntity): Long

    @Update
    suspend fun updateMedication(medication: MedicationEntity): Int

    @Query("DELETE FROM medications WHERE id = :id")
    suspend fun deleteMedication(id: Long)

    /** Removes every medication; the intake rows go with them through the foreign key. */
    @Query("DELETE FROM medications")
    suspend fun deleteAllMedications()

    @Query(
        "SELECT * FROM medication_intakes " +
            "WHERE medicationId = :medicationId AND epochDay = :epochDay LIMIT 1",
    )
    suspend fun intakeOn(medicationId: Long, epochDay: Long): MedicationIntakeEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIntake(intake: MedicationIntakeEntity): Long

    @Query(
        "DELETE FROM medication_intakes " +
            "WHERE medicationId = :medicationId AND epochDay = :epochDay",
    )
    suspend fun deleteIntake(medicationId: Long, epochDay: Long): Int

    /**
     * Marks a day taken, or removes the mark if it already exists.
     *
     * The read and write stay in one transaction; the unique `(medicationId, epochDay)` index is
     * the final guard against a double insert.
     */
    @Transaction
    suspend fun toggleIntake(medicationId: Long, epochDay: Long, takenAt: Long): Boolean {
        val existing = intakeOn(medicationId, epochDay)
        return if (existing == null) {
            insertIntake(
                MedicationIntakeEntity(
                    medicationId = medicationId,
                    epochDay = epochDay,
                    takenAt = takenAt,
                ),
            ) != -1L
        } else {
            deleteIntake(medicationId, epochDay)
            false
        }
    }
}
