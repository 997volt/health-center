package io.github.volt997.healthcenter.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.domain.FrequencyPeriod
import java.io.File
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
 * Real database files are upgraded with the committed migrations and then Room validates the
 * current schema. This catches a migration that drops the reading journal, forgets one of the
 * medication tables, or loses a recorded dose without needing the Room testing artifact.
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

    private fun openDatabase(): HealthDatabase = Room.databaseBuilder(
        context,
        HealthDatabase::class.java,
        databaseName,
    )
        .addMigrations(
            HealthDatabase.MIGRATION_1_2,
            HealthDatabase.MIGRATION_2_3,
            HealthDatabase.MIGRATION_3_4,
        )
        .allowMainThreadQueries()
        .build()

    @Test
    fun theVersion1FixtureMatchesTheCommittedSchema() {
        assertThat(schemaHash(1)).isEqualTo(FIXTURE_V1_IDENTITY_HASH)
    }

    @Test
    fun theVersion2FixtureMatchesTheCommittedSchema() {
        assertThat(schemaHash(2)).isEqualTo(FIXTURE_V2_IDENTITY_HASH)
    }

    @Test
    fun theVersion3FixtureMatchesTheCommittedSchema() {
        assertThat(schemaHash(3)).isEqualTo(FIXTURE_V3_IDENTITY_HASH)
    }

    @Test
    fun migratingVersion3KeepsTheMedicationAndAddsReminderDefaults() = runTest {
        createVersion3Database()

        val database = openDatabase()
        try {
            val medication = database.medicationDao().allMedications().single()
            assertThat(medication.name).isEqualTo("Metformin")
            assertThat(medication.remindersEnabled).isFalse()
            assertThat(medication.reminderTimes).isEmpty()
            assertThat(database.medicationDao().allIntakes()).hasSize(1)
            assertThat(database.readingDao().observeAll().first()).hasSize(1)
        } finally {
            database.close()
        }
    }

    @Test
    fun migratingVersion1KeepsReadingsAndCreatesTheMedicationTables() = runTest {
        createVersion1Database()

        val database = openDatabase()
        try {
            val readings = database.readingDao().observeAll().first()
            assertThat(readings).hasSize(1)
            assertThat(readings.single().note).isEqualTo("kept")

            val medicationId = database.medicationDao().insertMedication(
                MedicationEntity(
                    name = "Metformin",
                    dosage = "500 mg",
                    createdAt = 1_000L,
                    times = 3,
                ),
            )
            assertThat(
                database.medicationDao().insertIntake(
                    MedicationIntakeEntity(
                        medicationId = medicationId,
                        dueDate = 20_000L,
                        slotIndex = 2,
                        takenAt = 2_000L,
                    ),
                ),
            ).isNotEqualTo(-1L)
            assertThat(database.medicationDao().observeIntakes().first()).hasSize(1)
        } finally {
            database.close()
        }
    }

    /**
     * Room keeps foreign keys disabled until after a migration, but a connection that enables
     * them must not turn `DROP TABLE medications` into a cascade that eats the old doses. The
     * temporary backup makes the rebuild safe either way.
     */
    @Test
    fun theVersion2MigrationKeepsDosesEvenWhenForeignKeysAreOn() {
        createVersion2Database()
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(databaseName)
            .callback(
                object : SupportSQLiteOpenHelper.Callback(2) {
                    override fun onCreate(db: SupportSQLiteDatabase) = Unit
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                },
            )
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(configuration)
        try {
            val db = helper.writableDatabase
            db.execSQL("PRAGMA foreign_keys = ON")
            db.query("PRAGMA foreign_keys").use { cursor ->
                cursor.moveToFirst()
                assertThat(cursor.getInt(0)).isEqualTo(1)
            }

            HealthDatabase.MIGRATION_2_3.migrate(db)

            db.query("SELECT `dueDate`, `slotIndex`, `takenAt` FROM `medication_intakes`").use { cursor ->
                assertThat(cursor.count).isEqualTo(1)
                cursor.moveToFirst()
                assertThat(cursor.getLong(0)).isEqualTo(20_000L)
                assertThat(cursor.getInt(1)).isEqualTo(0)
                assertThat(cursor.getLong(2)).isEqualTo(2_000L)
            }
        } finally {
            helper.close()
        }
    }

    @Test
    fun migratingVersion2KeepsTheMedicationAndItsDoseAsSlotZero() = runTest {
        createVersion2Database()

        val database = openDatabase()
        try {
            val medication = database.medicationDao().allMedications().single()
            assertThat(medication.name).isEqualTo("Metformin")
            assertThat(medication.times).isEqualTo(1)
            assertThat(medication.period).isEqualTo(FrequencyPeriod.DAILY.name)
            assertThat(medication.days).isEmpty()
            assertThat(medication.archivedAt).isNull()
            assertThat(medication.remindersEnabled).isFalse()
            assertThat(medication.reminderTimes).isEmpty()

            val intake = database.medicationDao().allIntakes().single()
            assertThat(intake.dueDate).isEqualTo(20_000L)
            assertThat(intake.slotIndex).isEqualTo(0)
            assertThat(intake.takenAt).isEqualTo(2_000L)

            val readings = database.readingDao().observeAll().first()
            assertThat(readings).hasSize(1)
            assertThat(readings.single().note).isEqualTo("kept")
        } finally {
            database.close()
        }
    }

    private fun schemaHash(version: Int): String? {
        val schema = sequenceOf(
            File("schemas/io.github.volt997.healthcenter.data.local.HealthDatabase/$version.json"),
            File("app/schemas/io.github.volt997.healthcenter.data.local.HealthDatabase/$version.json"),
        ).first { it.exists() }
        return Regex("\"identityHash\":\\s*\"([0-9a-f]+)\"")
            .find(schema.readText())
            ?.groupValues
            ?.get(1)
    }

    private fun createVersion1Database() {
        withDatabase { database ->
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
                "CREATE TABLE IF NOT EXISTS `android_metadata` (locale TEXT)",
            )
            database.execSQL("INSERT INTO android_metadata (locale) VALUES ('en_US')")
            database.execSQL(
                "INSERT INTO readings (metric, recordedAt, systolic, diastolic, note) " +
                    "VALUES ('BLOOD_PRESSURE', 1000, 118, 76, 'kept')",
            )
            database.version = 1
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS room_master_table " +
                    "(id INTEGER PRIMARY KEY, identity_hash TEXT)",
            )
            database.execSQL(
                "INSERT OR REPLACE INTO room_master_table (id, identity_hash) " +
                    "VALUES (42, '$FIXTURE_V1_IDENTITY_HASH')",
            )
        }
    }

    private fun createVersion2Database() {
        withDatabase { database ->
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
                "CREATE TABLE IF NOT EXISTS `medications` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, " +
                    "`dosage` TEXT, " +
                    "`frequency` TEXT NOT NULL, " +
                    "`notes` TEXT, " +
                    "`createdAt` INTEGER NOT NULL)",
            )
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `medication_intakes` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`medicationId` INTEGER NOT NULL, " +
                    "`epochDay` INTEGER NOT NULL, " +
                    "`takenAt` INTEGER NOT NULL, " +
                    "FOREIGN KEY(`medicationId`) REFERENCES `medications`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE CASCADE)",
            )
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_medication_intakes_medicationId` " +
                    "ON `medication_intakes` (`medicationId`)",
            )
            database.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS " +
                    "`index_medication_intakes_medicationId_epochDay` " +
                    "ON `medication_intakes` (`medicationId`, `epochDay`)",
            )
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `android_metadata` (locale TEXT)",
            )
            database.execSQL("INSERT INTO android_metadata (locale) VALUES ('en_US')")
            database.execSQL(
                "INSERT INTO readings (metric, recordedAt, systolic, diastolic, note) " +
                    "VALUES ('BLOOD_PRESSURE', 1000, 118, 76, 'kept')",
            )
            database.execSQL(
                "INSERT INTO medications " +
                    "(name, dosage, frequency, notes, createdAt) " +
                    "VALUES ('Metformin', '500 mg', 'Twice daily', NULL, 1000)",
            )
            database.execSQL(
                "INSERT INTO medication_intakes " +
                    "(medicationId, epochDay, takenAt) VALUES (1, 20000, 2000)",
            )
            database.version = 2
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS room_master_table " +
                    "(id INTEGER PRIMARY KEY, identity_hash TEXT)",
            )
            database.execSQL(
                "INSERT OR REPLACE INTO room_master_table (id, identity_hash) " +
                    "VALUES (42, '$FIXTURE_V2_IDENTITY_HASH')",
            )
        }
    }

    private fun createVersion3Database() {
        createVersion2Database()
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(databaseName)
            .callback(
                object : SupportSQLiteOpenHelper.Callback(3) {
                    override fun onCreate(db: SupportSQLiteDatabase) = Unit
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                },
            )
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(configuration)
        try {
            val db = helper.writableDatabase
            HealthDatabase.MIGRATION_2_3.migrate(db)
            db.execSQL("PRAGMA user_version = 3")
        } finally {
            helper.close()
        }
    }

    private fun withDatabase(block: (SQLiteDatabase) -> Unit) {
        val file = context.getDatabasePath(databaseName)
        file.parentFile?.mkdirs()
        val database = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            block(database)
        } finally {
            database.close()
        }
    }

    private companion object {
        const val FIXTURE_V1_IDENTITY_HASH = "1a5a9ab85601ee2a2dc5de33374da032"
        const val FIXTURE_V2_IDENTITY_HASH = "562497bce34e5e3260ee98ee941bdf3c"
        const val FIXTURE_V3_IDENTITY_HASH = "e21c79c3a5d1085e78157e59cfa718c7"
    }
}
