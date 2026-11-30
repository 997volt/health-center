package io.github.volt997.healthcenter.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ReadingEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class HealthDatabase : RoomDatabase() {
    abstract fun readingDao(): ReadingDao

    companion object {
        /**
         * Room enforces an exact schema.
         *
         * When [version] becomes 2, add the `Migration` here (and a migration test) in the same
         * change that bumps it. Do not add a destructive fallback: losing a health record is
         * worse than refusing to open a database that needs a migration.
         */
        fun create(context: Context): HealthDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                HealthDatabase::class.java,
                "health-center.db",
            ).build()
    }
}
