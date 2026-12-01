package io.github.volt997.healthcenter.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ReadingEntity::class,
        MedicationEntity::class,
        MedicationIntakeEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class HealthDatabase : RoomDatabase() {
    abstract fun readingDao(): ReadingDao
    abstract fun medicationDao(): MedicationDao

    companion object {
        /**
         * v1 → v2: add the medication list and its one-mark-per-day intake table.
         *
         * The readings table is untouched. There is deliberately no destructive fallback: a
         * journal that needs a migration must migrate, never reset.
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

        fun create(context: Context): HealthDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                HealthDatabase::class.java,
                "health-center.db",
            )
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
