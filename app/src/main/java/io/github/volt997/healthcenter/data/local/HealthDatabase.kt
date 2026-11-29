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
        fun create(context: Context): HealthDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                HealthDatabase::class.java,
                "health-center.db",
            ).build()
    }
}
