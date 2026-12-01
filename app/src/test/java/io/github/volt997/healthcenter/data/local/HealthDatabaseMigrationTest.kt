package io.github.volt997.healthcenter.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File
import androidx.room.Room
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * A real v1 database file is upgraded with the committed migration and then Room validates the
 * v2 schema. This catches a migration that drops the reading journal or forgets one of the new
 * tables/indexes without needing the Room testing artifact's schema JSON serialization.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HealthDatabaseMigrationTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val databaseName = "health-center-migration-test.db"

    @Before
    fun removeOldCopy() {
        context.deleteDatabase(databaseName)
    }

    @After
    fun cleanUp() {
        context.deleteDatabase(databaseName)
    }

    /**
     * The hand-built v1 fixture only proves what it claims while its identity hash matches the
     * committed v1 schema. Without this, editing 1.json or the fixture would leave the migration
     * test passing against a database shape no released build ever wrote.
     */
    @Test
    fun theFixtureMatchesTheCommittedVersion1Schema() {
        val schema = sequenceOf(
            File("schemas/io.github.volt997.healthcenter.data.local.HealthDatabase/1.json"),
            File("app/schemas/io.github.volt997.healthcenter.data.local.HealthDatabase/1.json"),
        ).first { it.exists() }

        val hash = Regex("\"identityHash\":\\s*\"([0-9a-f]+)\"")
            .find(schema.readText())
            ?.groupValues
            ?.get(1)

        assertThat(hash).isEqualTo(FIXTURE_IDENTITY_HASH)
    }

    @Test
    fun migrate1To2KeepsReadingsAndCreatesMedicationTables() = runTest {
        createVersion1Database()

        val database = Room.databaseBuilder(
            context,
            HealthDatabase::class.java,
            databaseName,
        )
            .addMigrations(HealthDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()
        try {
            val readings = database.readingDao().observeAll().first()
            assertThat(readings).hasSize(1)
            assertThat(readings.single().note).isEqualTo("kept")

            val medicationId = database.medicationDao().insertMedication(
                MedicationEntity(
                    name = "Metformin",
                    dosage = "500 mg",
                    frequency = "Twice daily",
                    createdAt = 1_000L,
                ),
            )
            assertThat(
                database.medicationDao().insertIntake(
                    MedicationIntakeEntity(
                        medicationId = medicationId,
                        epochDay = 20_000L,
                        takenAt = 2_000L,
                    ),
                ),
            ).isNotEqualTo(-1L)
            assertThat(database.medicationDao().observeIntakes().first()).hasSize(1)
        } finally {
            database.close()
        }
    }

    private fun createVersion1Database() {
        val file = context.getDatabasePath(databaseName)
        file.parentFile?.mkdirs()
        val database = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `readings` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`metric` TEXT NOT NULL, " +
                    "`recordedAt` INTEGER NOT NULL, " +
                    "`systolic` INTEGER, " +
                    "`diastolic` INTEGER, " +
                    "`pulse` INTEGER, " +
                    "`glucoseMgDl` REAL, " +
                    "`mealContext` TEXT, " +
                    "`weightKg` REAL, " +
                    "`bodyFatPercent` REAL, " +
                    "`note` TEXT)",
            )
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS room_master_table " +
                    "(id INTEGER PRIMARY KEY, identity_hash TEXT)",
            )
            database.execSQL(
                "INSERT OR REPLACE INTO room_master_table (id, identity_hash) " +
                    "VALUES (42, '$FIXTURE_IDENTITY_HASH')",
            )
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS android_metadata (locale TEXT)",
            )
            database.execSQL(
                "INSERT INTO android_metadata (locale) VALUES ('en_US')",
            )
            database.execSQL(
                "INSERT INTO readings " +
                    "(metric, recordedAt, systolic, diastolic, note) " +
                    "VALUES ('BLOOD_PRESSURE', 1000, 118, 76, 'kept')",
            )
            database.version = 1
        } finally {
            database.close()
        }
    }

    private companion object {
        /** Copied from the committed v1 schema; [theFixtureMatchesTheCommittedVersion1Schema]. */
        const val FIXTURE_IDENTITY_HASH = "1a5a9ab85601ee2a2dc5de33374da032"
    }
}
