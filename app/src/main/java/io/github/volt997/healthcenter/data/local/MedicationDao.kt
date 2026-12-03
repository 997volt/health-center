package io.github.volt997.healthcenter.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MedicationDao {
    /** Unordered on purpose: SQLite's NOCASE folds ASCII only, so the UI sorts by locale. */
    @Query("SELECT * FROM medications")
    fun observeAll(): Flow<List<MedicationEntity>>

    @Query("SELECT * FROM medication_intakes")
    fun observeIntakes(): Flow<List<MedicationIntakeEntity>>

    @Query("SELECT * FROM medications")
    suspend fun allMedications(): List<MedicationEntity>

    @Query("SELECT * FROM medications WHERE id = :id")
    suspend fun medicationById(id: Long): MedicationEntity?

    @Query("SELECT * FROM medication_intakes ORDER BY medicationId, dueDate, slotIndex")
    suspend fun allIntakes(): List<MedicationIntakeEntity>

    @Query(
        "SELECT * FROM medication_intakes WHERE medicationId = :medicationId " +
            "ORDER BY dueDate, slotIndex",
    )
    suspend fun intakesForMedication(medicationId: Long): List<MedicationIntakeEntity>

    @Insert
    suspend fun insertMedication(medication: MedicationEntity): Long

    @Update
    suspend fun updateMedication(medication: MedicationEntity): Int

    @Query("UPDATE medications SET archivedAt = :archivedAt WHERE id = :id")
    suspend fun setArchivedAt(id: Long, archivedAt: Long?): Int

    @Query("DELETE FROM medications WHERE id = :id")
    suspend fun deleteMedication(id: Long)

    @Query("SELECT COUNT(*) FROM medication_intakes WHERE medicationId = :medicationId")
    suspend fun countIntakes(medicationId: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIntake(intake: MedicationIntakeEntity): Long

    @Query(
        "UPDATE medication_intakes SET takenAt = :takenAt " +
            "WHERE medicationId = :medicationId AND dueDate = :dueDate " +
            "AND slotIndex = :slotIndex",
    )
    suspend fun updateIntakeTime(
        medicationId: Long,
        dueDate: Long,
        slotIndex: Int,
        takenAt: Long,
    ): Int

    @Query(
        "DELETE FROM medication_intakes " +
            "WHERE medicationId = :medicationId AND dueDate = :dueDate " +
            "AND slotIndex = :slotIndex",
    )
    suspend fun deleteIntake(medicationId: Long, dueDate: Long, slotIndex: Int): Int
}
