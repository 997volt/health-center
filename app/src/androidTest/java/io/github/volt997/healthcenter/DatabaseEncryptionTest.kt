package io.github.volt997.healthcenter

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.data.BackupService
import io.github.volt997.healthcenter.data.MedicationRepository
import io.github.volt997.healthcenter.data.crypto.DatabaseBootstrap
import io.github.volt997.healthcenter.data.crypto.DatabaseState
import io.github.volt997.healthcenter.data.local.HealthDatabase
import io.github.volt997.healthcenter.data.local.MedicationEntity
import io.github.volt997.healthcenter.data.local.MedicationIntakeEntity
import io.github.volt997.healthcenter.data.local.ReadingEntity
import io.github.volt997.healthcenter.domain.BackupContainer
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseEncryptionTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val databaseName = "health-center-encryption-test.db"
    private val databaseFile: File get() = context.getDatabasePath(databaseName)

    @Before
    fun cleanBefore() = dispose()

    @After
    fun cleanAfter() = dispose()

    private fun dispose() {
        (DatabaseBootstrap.open(context, databaseName) as? DatabaseState.Ready)?.database?.close()
        DatabaseBootstrap.erase(context, databaseName, deleteKey = false)
    }

    private fun assertEncrypted() {
        val header = ByteArray(16)
        databaseFile.inputStream().use { it.read(header) }
        assertThat(String(header, Charsets.ISO_8859_1))
            .isNotEqualTo("SQLite format 3\u0000")
    }

    private fun openReady(): HealthDatabase {
        val state = DatabaseBootstrap.open(context, databaseName)
        if (state is DatabaseState.Failed) {
            throw AssertionError(
                "Database failed: ${state.issue}\n${state.cause?.stackTraceToString()}",
            )
        }
        return (state as DatabaseState.Ready).database
    }

    @Test
    fun aFreshDatabaseIsEncryptedAndSurvivesReopening() = runBlocking {
        val database = openReady()
        database.readingDao().insert(
            ReadingEntity(
                metric = "WEIGHT",
                recordedAt = Instant.parse("2026-12-02T08:00:00Z").toEpochMilli(),
                weightKg = 72.4,
            ),
        )
        database.close()
        assertEncrypted()

        val reopened = openReady()
        assertThat(reopened.readingDao().all()).hasSize(1)
        reopened.close()
    }

    @Test
    fun aPlaintextDatabaseIsMigratedWithoutLosingRows() = runBlocking {
        val plaintext = HealthDatabase.create(context, databaseName = databaseName)
        plaintext.openHelper.writableDatabase
        plaintext.readingDao().insert(
            ReadingEntity(
                metric = "BLOOD_PRESSURE",
                recordedAt = Instant.parse("2026-12-01T08:00:00Z").toEpochMilli(),
                systolic = 120,
                diastolic = 80,
                pulse = 70,
            ),
        )
        val medicationId = plaintext.medicationDao().insertMedication(
            MedicationEntity(
                name = "Metformin",
                createdAt = 1_000,
                times = 2,
                period = "DAILY",
                days = "",
            ),
        )
        plaintext.medicationDao().insertIntake(
            MedicationIntakeEntity(
                medicationId = medicationId,
                dueDate = 20_000,
                slotIndex = 1,
                takenAt = 2_000,
            ),
        )
        plaintext.close()
        assertThat(String(databaseFile.readBytes().copyOfRange(0, 16), Charsets.ISO_8859_1))
            .isEqualTo("SQLite format 3\u0000")

        val migrated = openReady()
        assertThat(migrated.readingDao().all()).hasSize(1)
        assertThat(migrated.medicationDao().allMedications()).hasSize(1)
        assertThat(migrated.medicationDao().allIntakes()).hasSize(1)
        migrated.close()
        assertEncrypted()
        assertThat(File(databaseFile.path + ".plaintext").exists()).isFalse()
    }

    @Test
    fun aBackupRoundTripsThroughTheEncryptedDatabase() = runBlocking {
        val database = openReady()
        database.readingDao().insert(
            ReadingEntity(
                metric = "WEIGHT",
                recordedAt = 1_000,
                weightKg = 70.0,
            ),
        )
        val service = BackupService(
            database,
            MedicationRepository(database.medicationDao()),
            "0.5.0",
        )
        val passphrase = "a long backup passphrase".toCharArray()
        val bytes = ByteArrayOutputStream().also {
            BackupContainer.write(it, service.snapshot(), passphrase)
        }.toByteArray()
        database.close()

        DatabaseBootstrap.erase(context, databaseName, deleteKey = false)
        val fresh = openReady()
        val freshService = BackupService(
            fresh,
            MedicationRepository(fresh.medicationDao()),
            "0.5.0",
        )
        val decoded = BackupContainer.read(ByteArrayInputStream(bytes), passphrase)
        val counts = freshService.import(decoded)

        assertThat(counts.readingsAdded).isEqualTo(1)
        assertThat(fresh.readingDao().all()).hasSize(1)
        fresh.close()
        assertEncrypted()
    }

    @Test
    fun anInterruptedSwapIsRecoveredFromThePlaintextCopy() = runBlocking {
        val database = openReady()
        database.readingDao().insert(
            ReadingEntity(
                metric = "WEIGHT",
                recordedAt = 1_000,
                weightKg = 70.0,
            ),
        )
        database.close()
        val backup = File(databaseFile.path + ".plaintext")
        assertThat(databaseFile.renameTo(backup)).isTrue()

        val recovered = openReady()
        assertThat(recovered.readingDao().all()).hasSize(1)
        recovered.close()
        assertEncrypted()
    }
}
