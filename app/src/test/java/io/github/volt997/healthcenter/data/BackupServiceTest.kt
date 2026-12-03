package io.github.volt997.healthcenter.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.data.local.HealthDatabase
import io.github.volt997.healthcenter.data.local.MedicationEntity
import io.github.volt997.healthcenter.data.local.toEntity
import io.github.volt997.healthcenter.domain.BackupContainer
import io.github.volt997.healthcenter.domain.FrequencyPeriod
import io.github.volt997.healthcenter.domain.HealthReading
import io.github.volt997.healthcenter.domain.Medication
import io.github.volt997.healthcenter.domain.MetricType
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.Clock
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class BackupServiceTest {
    private lateinit var database: HealthDatabase
    private lateinit var service: BackupService

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, HealthDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        service = BackupService(
            database = database,
            medications = MedicationRepository(database.medicationDao()),
            appVersion = "0.5.0",
            clock = Clock.fixed(java.time.Instant.parse("2026-12-02T16:00:00Z"), ZoneOffset.UTC),
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun seed() {
        val readings = listOf(
            HealthReading(
                id = 0,
                metric = MetricType.BLOOD_PRESSURE,
                recordedAt = java.time.Instant.parse("2026-12-01T08:00:00Z"),
                systolic = 120,
                diastolic = 80,
                pulse = 70,
            ),
            HealthReading(
                id = 0,
                metric = MetricType.WEIGHT,
                recordedAt = java.time.Instant.parse("2026-12-01T08:05:00Z"),
                weightKg = 72.4,
            ),
        )
        database.readingDao().insertAll(
            readings.map { it.toEntity() },
        )
        val id = database.medicationDao().insertMedication(
            MedicationEntity(
                name = "Metformin",
                dosage = "500 mg",
                createdAt = 1_000,
                times = 2,
                period = FrequencyPeriod.DAILY.name,
                days = "",
            ),
        )
        database.medicationDao().insertIntake(
            io.github.volt997.healthcenter.data.local.MedicationIntakeEntity(
                medicationId = id,
                dueDate = 20_000,
                slotIndex = 0,
                takenAt = 2_000,
            ),
        )
    }

    private fun exported(passphrase: CharArray? = null): ByteArray {
        val payload = kotlinx.coroutines.runBlocking { service.snapshot() }
        val out = ByteArrayOutputStream()
        BackupContainer.write(out, payload, passphrase)
        return out.toByteArray()
    }

    @Test
    fun aSnapshotRoundTripsIntoAFreshDatabase() = runTest {
        seed()
        val bytes = exported()
        val fresh = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            HealthDatabase::class.java,
        ).allowMainThreadQueries().build()
        try {
            val freshService = BackupService(
                fresh,
                MedicationRepository(fresh.medicationDao()),
                "0.5.0",
            )
            val payload = BackupContainer.read(ByteArrayInputStream(bytes), null)
            val preview = freshService.preview(payload)
            assertThat(preview.readings).isEqualTo(2)
            assertThat(preview.medications).isEqualTo(1)
            assertThat(preview.doses).isEqualTo(1)

            val counts = freshService.import(payload)
            assertThat(counts.readingsAdded).isEqualTo(2)
            assertThat(counts.medicationsAdded).isEqualTo(1)
            assertThat(counts.dosesAdded).isEqualTo(1)
            assertThat(fresh.readingDao().all()).hasSize(2)
            assertThat(fresh.medicationDao().allIntakes()).hasSize(1)
        } finally {
            fresh.close()
        }
    }

    @Test
    fun importingTheSameBackupTwiceAddsNothing() = runTest {
        seed()
        val payload = BackupContainer.read(ByteArrayInputStream(exported()), null)
        val fresh = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            HealthDatabase::class.java,
        ).allowMainThreadQueries().build()
        try {
            val freshService = BackupService(
                fresh,
                MedicationRepository(fresh.medicationDao()),
                "0.5.0",
            )
            val first = freshService.import(payload)
            val second = freshService.import(payload)

            assertThat(first.readingsAdded).isEqualTo(2)
            assertThat(second.readingsAdded).isEqualTo(0)
            assertThat(second.medicationsAdded).isEqualTo(0)
            assertThat(second.dosesAdded).isEqualTo(0)
            assertThat(fresh.readingDao().all()).hasSize(2)
            assertThat(fresh.medicationDao().allIntakes()).hasSize(1)
        } finally {
            fresh.close()
        }
    }

    @Test
    fun anUnprotectedBackupIsReadableWithoutAPassphrase() = runTest {
        seed()
        val bytes = exported(passphrase = null)
        val payload = BackupContainer.read(ByteArrayInputStream(bytes), null)
        assertThat(payload.manifest.readings).isEqualTo(2)
    }

    @Test
    fun aProtectedBackupRequiresItsPassphrase() = runTest {
        seed()
        val bytes = exported("a long backup passphrase".toCharArray())
        try {
            BackupContainer.read(ByteArrayInputStream(bytes), null)
        } catch (expected: io.github.volt997.healthcenter.domain.BackupPassphraseRequiredException) {
            return@runTest
        }
        throw AssertionError("The backup should have required a passphrase")
    }
}
