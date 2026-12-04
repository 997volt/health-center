package io.github.volt997.healthcenter.data

import androidx.room.withTransaction
import io.github.volt997.healthcenter.data.local.HealthDatabase
import io.github.volt997.healthcenter.data.local.toDomain
import io.github.volt997.healthcenter.data.local.toEntity
import io.github.volt997.healthcenter.domain.BackupContainer
import io.github.volt997.healthcenter.domain.BackupFormatException
import io.github.volt997.healthcenter.domain.BackupHeader
import io.github.volt997.healthcenter.domain.BackupManifest
import io.github.volt997.healthcenter.domain.BackupPayload
import io.github.volt997.healthcenter.domain.MedicationCsv
import io.github.volt997.healthcenter.domain.ReadingCsv
import java.io.InputStream
import java.io.OutputStream
import java.time.Clock
import java.time.Instant

data class BackupPreview(
    val encrypted: Boolean,
    val readings: Int,
    val medications: Int,
    val doses: Int,
    val archivedMedications: Int,
    val appVersion: String,
    val createdAt: Instant,
)

data class BackupImportCounts(
    val readingsAdded: Int,
    val medicationsAdded: Int,
    val dosesAdded: Int,
    val rowsSkipped: Int,
    val medicationsWithReminders: Int = 0,
)

/**
 * The whole-data backup boundary: one snapshot in, one `.hcb` out, and a merge back in.
 *
 * The container, not this class, owns the file format and the optional encryption. Import is
 * always additive: readings are deduplicated by recorded time + metric, medications by exact
 * name, and doses by the database's unique (medication, due date, dose number) key.
 */
class BackupService(
    private val database: HealthDatabase,
    private val medications: MedicationRepository,
    private val appVersion: String,
    private val clock: Clock = Clock.systemUTC(),
) {
    suspend fun snapshot(): BackupPayload {
        val readingRows = database.readingDao().all()
        val readingList = readingRows.mapNotNull { it.toDomain() }
        val medicationExport = medications.exportSnapshot()
        val manifest = BackupManifest(
            format = BackupContainer.FORMAT_VERSION,
            appVersion = appVersion,
            databaseVersion = 4,
            createdAt = Instant.now(clock),
            readings = readingList.size,
            medications = medicationExport.medications.size,
            doses = medicationExport.intakes.size,
            archivedMedications = medicationExport.medications.count { it.archivedAt != null },
        )
        return BackupPayload(
            manifest = manifest,
            readingsCsv = ReadingCsv.encode(readingList),
            medicationsCsv = MedicationCsv.encode(medicationExport),
        )
    }

    fun inspect(input: InputStream): BackupHeader = BackupContainer.readHeader(input)

    fun read(input: InputStream, passphrase: CharArray?): BackupPayload =
        BackupContainer.read(input, passphrase)

    fun write(output: OutputStream, payload: BackupPayload, passphrase: CharArray?) =
        BackupContainer.write(output, payload, passphrase)

    fun preview(payload: BackupPayload): BackupPreview {
        val readings = decodeReadings(payload)
        val medications = decodeMedications(payload)
        verifyManifest(payload.manifest, readings, medications)
        return BackupPreview(
            encrypted = false,
            readings = payload.manifest.readings,
            medications = payload.manifest.medications,
            doses = payload.manifest.doses,
            archivedMedications = payload.manifest.archivedMedications,
            appVersion = payload.manifest.appVersion,
            createdAt = payload.manifest.createdAt,
        )
    }

    suspend fun import(payload: BackupPayload): BackupImportCounts {
        val decodedReadings = decodeReadings(payload)
        val decodedMedications = decodeMedications(payload)
        verifyManifest(payload.manifest, decodedReadings, decodedMedications)

        return database.withTransaction {
            val existingKeys = database.readingDao().all()
                .mapTo(mutableSetOf()) { it.recordedAt to it.metric }
            val toInsert = decodedReadings.readings.filter { reading ->
                existingKeys.add(reading.recordedAt.toEpochMilli() to reading.metric.name)
            }
            if (toInsert.isNotEmpty()) {
                database.readingDao().insertAll(toInsert.map { it.toEntity() })
            }
            val medicationCounts = medications.import(decodedMedications)
            BackupImportCounts(
                readingsAdded = toInsert.size,
                medicationsAdded = medicationCounts.medications,
                dosesAdded = medicationCounts.marks,
                rowsSkipped = decodedReadings.skipped +
                    (decodedReadings.readings.size - toInsert.size) +
                    medicationCounts.skipped,
                medicationsWithReminders = medicationCounts.medicationsWithReminders,
            )
        }
    }

    private fun decodeReadings(payload: BackupPayload): ReadingCsv.CsvImportResult =
        ReadingCsv.decode(payload.readingsCsv)

    private fun decodeMedications(payload: BackupPayload): MedicationCsv.Decoded =
        MedicationCsv.decode(payload.medicationsCsv)

    private fun verifyManifest(
        manifest: BackupManifest,
        readings: ReadingCsv.CsvImportResult,
        medications: MedicationCsv.Decoded,
    ) {
        val bad = manifest.format > BackupContainer.FORMAT_VERSION ||
            manifest.readings != readings.readings.size + readings.skipped ||
            manifest.medications != medications.medications.size ||
            manifest.doses != medications.marks.size ||
            manifest.archivedMedications != medications.medications.count { it.archivedAt != null }
        if (bad) {
            throw BackupFormatException("The backup manifest does not match its data")
        }
    }
}
