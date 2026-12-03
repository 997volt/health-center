package io.github.volt997.healthcenter

import androidx.room.Room
import io.github.volt997.healthcenter.data.crypto.DatabaseState
import io.github.volt997.healthcenter.data.local.HealthDatabase

/**
 * Robolectric tests run on the JVM and cannot load SQLCipher's Android native libraries, so the
 * app's database is replaced with a plaintext in-memory one. Instrumentation tests exercise the
 * encrypted path on a device.
 */
class TestHealthCenterApplication : HealthCenterApplication() {
    val testDatabase: HealthDatabase by lazy {
        Room.inMemoryDatabaseBuilder(this, HealthDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    override fun databaseState(): DatabaseState = DatabaseState.Ready(testDatabase)
}
