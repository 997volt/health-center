package io.github.volt997.healthcenter.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import io.github.volt997.healthcenter.domain.Medication
import java.time.Instant

@Entity(tableName = "medications")
data class MedicationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val dosage: String? = null,
    val frequency: String,
    val notes: String? = null,
    val createdAt: Long,
)

/**
 * One "taken" mark per medication and local calendar day.
 *
 * `epochDay` is the local date's epoch day, not a timestamp, so a day stays the same date even
 * if the stored instant crosses a DST boundary. The unique index makes a duplicated mark
 * impossible; the toggle reads and writes inside one transaction in the repository.
 */
@Entity(
    tableName = "medication_intakes",
    foreignKeys = [
        ForeignKey(
            entity = MedicationEntity::class,
            parentColumns = ["id"],
            childColumns = ["medicationId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("medicationId"),
        Index(value = ["medicationId", "epochDay"], unique = true),
    ],
)
data class MedicationIntakeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val medicationId: Long,
    val epochDay: Long,
    val takenAt: Long,
)

fun MedicationEntity.toDomain(): Medication = Medication(
    id = id,
    name = name,
    dosage = dosage,
    frequency = frequency,
    notes = notes,
    createdAt = Instant.ofEpochMilli(createdAt),
)

fun Medication.toEntity(): MedicationEntity = MedicationEntity(
    id = id,
    name = name,
    dosage = dosage,
    frequency = frequency,
    notes = notes,
    createdAt = createdAt.toEpochMilli(),
)
