package io.github.volt997.healthcenter.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(
    entities = [
        ReadingEntity::class,
        MedicationEntity::class,
        MedicationIntakeEntity::class,
    ],
    version = 4,
    exportSchema = true,
)
abstract class HealthDatabase : RoomDatabase() {
    abstract fun readingDao(): ReadingDao
    abstract fun medicationDao(): MedicationDao

    companion object {
        /**
         * v1 → v2: add the medication list and its one-mark-per-day intake table.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `medications` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`dosage` TEXT, " +
                        "`frequency` TEXT NOT NULL, " +
                        "`notes` TEXT, " +
                        "`createdAt` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `medication_intakes` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`medicationId` INTEGER NOT NULL, " +
                        "`epochDay` INTEGER NOT NULL, " +
                        "`takenAt` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`medicationId`) REFERENCES `medications`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_medication_intakes_medicationId` " +
                        "ON `medication_intakes` (`medicationId`)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS " +
                        "`index_medication_intakes_medicationId_epochDay` " +
                        "ON `medication_intakes` (`medicationId`, `epochDay`)",
                )
            }
        }

        /**
         * v2 → v3: a medication gains a structured schedule (times, period, assigned days) and an
         * archive timestamp; a dose gains a scheduled day and a dose number instead of the old
         * one-mark-per-day epoch column.
         *
         * The tables are rebuilt, not altered: SQLite cannot drop the old unique index or change
         * the primary shape in place. Every existing mark becomes dose 1 on its recorded day, and
         * every existing free-text frequency becomes 1 × daily, because there are no released
         * users whose text would need parsing. The readings table is untouched.
         *
         * The old marks are copied into a temporary backup before the parent table is dropped.
         * Room disables foreign keys until after migrations, but the copy makes the rebuild safe
         * even if a connection has them on, where dropping `medications` would cascade the old
         * marks away before they could be copied.
         */
        /** v3 → v4: opt-in local dose reminders with their local wall-clock times. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `medications` ADD COLUMN `remindersEnabled` INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "ALTER TABLE `medications` ADD COLUMN `reminderTimes` TEXT NOT NULL DEFAULT ''",
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TEMP TABLE IF NOT EXISTS `medication_intakes_backup` (" +
                        "`id` INTEGER NOT NULL, `medicationId` INTEGER NOT NULL, " +
                        "`epochDay` INTEGER NOT NULL, `takenAt` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "INSERT INTO `medication_intakes_backup` " +
                        "(`id`, `medicationId`, `epochDay`, `takenAt`) " +
                        "SELECT `id`, `medicationId`, `epochDay`, `takenAt` " +
                        "FROM `medication_intakes`",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `medications_new` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`dosage` TEXT, " +
                        "`notes` TEXT, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`times` INTEGER NOT NULL, " +
                        "`period` TEXT NOT NULL, " +
                        "`days` TEXT NOT NULL, " +
                        "`archivedAt` INTEGER)",
                )
                db.execSQL(
                    "INSERT INTO `medications_new` " +
                        "(`id`, `name`, `dosage`, `notes`, `createdAt`, `times`, `period`, " +
                        "`days`, `archivedAt`) " +
                        "SELECT `id`, `name`, `dosage`, `notes`, `createdAt`, 1, 'DAILY', '', " +
                        "NULL FROM `medications`",
                )
                db.execSQL("DROP TABLE `medications`")
                db.execSQL("ALTER TABLE `medications_new` RENAME TO `medications`")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `medication_intakes_new` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`medicationId` INTEGER NOT NULL, " +
                        "`dueDate` INTEGER NOT NULL, " +
                        "`slotIndex` INTEGER NOT NULL, " +
                        "`takenAt` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`medicationId`) REFERENCES `medications`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
                db.execSQL(
                    "INSERT INTO `medication_intakes_new` " +
                        "(`id`, `medicationId`, `dueDate`, `slotIndex`, `takenAt`) " +
                        "SELECT `id`, `medicationId`, `epochDay`, 0, `takenAt` " +
                        "FROM `medication_intakes_backup`",
                )
                db.execSQL("DROP TABLE `medication_intakes`")
                db.execSQL(
                    "ALTER TABLE `medication_intakes_new` RENAME TO `medication_intakes`",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_medication_intakes_medicationId` " +
                        "ON `medication_intakes` (`medicationId`)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS " +
                        "`index_medication_intakes_medicationId_dueDate_slotIndex` " +
                        "ON `medication_intakes` (`medicationId`, `dueDate`, `slotIndex`)",
                )
                db.execSQL("DROP TABLE IF EXISTS `medication_intakes_backup`")
            }
        }

        /**
         * Opens the database. A null [passphrase] is the plaintext path used by unit tests and by
         * the one-time encryption migration; the app always passes a SQLCipher passphrase.
         */
        fun create(
            context: Context,
            passphrase: ByteArray? = null,
            databaseName: String = "health-center.db",
        ): HealthDatabase {
            val builder = Room.databaseBuilder(
                context.applicationContext,
                HealthDatabase::class.java,
                databaseName,
            ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
            if (passphrase != null) {
                System.loadLibrary("sqlcipher")
                builder.openHelperFactory(SupportOpenHelperFactory(passphrase))
            }
            return builder.build()
        }
    }
}
