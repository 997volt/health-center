package io.github.volt997.healthcenter.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import io.github.volt997.healthcenter.domain.FrequencyPeriod
import io.github.volt997.healthcenter.domain.Medication
import io.github.volt997.healthcenter.domain.MedicationIntake
import java.time.Instant
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Entity(tableName = "medications")
data class MedicationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val dosage: String? = null,
    val notes: String? = null,
    val createdAt: Long,
    val times: Int = 1,
    val period: String = FrequencyPeriod.DAILY.name,
    val days: String = "",
    val archivedAt: Long? = null,
    val remindersEnabled: Boolean = false,
    val reminderTimes: String = "",
)

/**
 * One recorded dose: a scheduled local day plus its dose number.
 *
 * The unique index makes a duplicated dose impossible. `dueDate` is the scheduled local
 * calendar day (epoch day), so a weekly or monthly schedule can be matched without guessing;
 * `takenAt` is the instant the dose was taken and is what the UI displays in the current zone.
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
        Index(value = ["medicationId", "dueDate", "slotIndex"], unique = true),
    ],
)
data class MedicationIntakeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val medicationId: Long,
    val dueDate: Long,
    val slotIndex: Int,
    val takenAt: Long,
)

fun MedicationEntity.toDomain(): Medication = Medication(
    id = id,
    name = name,
    dosage = dosage,
    notes = notes,
    createdAt = Instant.ofEpochMilli(createdAt),
    times = times,
    period = FrequencyPeriod.entries.firstOrNull { it.name == period } ?: FrequencyPeriod.DAILY,
    days = days.split(',').mapNotNull { it.trim().toIntOrNull() }.distinct().sorted(),
    archivedAt = archivedAt?.let(Instant::ofEpochMilli),
    remindersEnabled = remindersEnabled,
    reminderTimes = if (remindersEnabled) {
        reminderTimes.split(',').mapNotNull { stored ->
            runCatching { LocalTime.parse(stored.trim()) }.getOrNull()
        }
    } else {
        emptyList()
    },
)

fun Medication.toEntity(): MedicationEntity = MedicationEntity(
    id = id,
    name = name,
    dosage = dosage,
    notes = notes,
    createdAt = createdAt.toEpochMilli(),
    times = times,
    period = period.name,
    days = days.joinToString(","),
    archivedAt = archivedAt?.toEpochMilli(),
    remindersEnabled = remindersEnabled,
    reminderTimes = if (remindersEnabled) {
        reminderTimes.joinToString(",") { it.format(REMINDER_TIME_FORMAT) }
    } else {
        ""
    },
)

fun MedicationIntakeEntity.toDomain(): MedicationIntake = MedicationIntake(
    id = id,
    medicationId = medicationId,
    dueDate = dueDate,
    slotIndex = slotIndex,
    takenAt = Instant.ofEpochMilli(takenAt),
)

fun MedicationIntake.toEntity(): MedicationIntakeEntity = MedicationIntakeEntity(
    id = id,
    medicationId = medicationId,
    dueDate = dueDate,
    slotIndex = slotIndex,
    takenAt = takenAt.toEpochMilli(),
)

private val REMINDER_TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
