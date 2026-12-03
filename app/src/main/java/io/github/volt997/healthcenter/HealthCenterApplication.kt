package io.github.volt997.healthcenter

import android.app.Application
import io.github.volt997.healthcenter.data.BackupService
import io.github.volt997.healthcenter.data.crypto.DatabaseBootstrap
import io.github.volt997.healthcenter.data.crypto.DatabaseState
import io.github.volt997.healthcenter.data.HealthPreferences
import io.github.volt997.healthcenter.data.MedicationRepository
import io.github.volt997.healthcenter.data.ReadingRepository
import io.github.volt997.healthcenter.data.local.HealthDatabase

open class HealthCenterApplication : Application() {
    private var cachedDatabaseState: DatabaseState? = null

    /** Opens (and, on the first 0.5.0 launch, encrypts) the database. */
    open fun databaseState(): DatabaseState = cachedDatabaseState
        ?: DatabaseBootstrap.open(this).also { cachedDatabaseState = it }

    fun retryDatabase(): DatabaseState = DatabaseBootstrap.open(this).also {
        cachedDatabaseState = it
    }

    fun eraseDatabase() {
        (cachedDatabaseState as? DatabaseState.Ready)?.database?.close()
        DatabaseBootstrap.erase(this)
        cachedDatabaseState = null
    }

    val database: HealthDatabase
        get() = (databaseState() as? DatabaseState.Ready)?.database
            ?: error("The database is not available")
    val readings: ReadingRepository by lazy { ReadingRepository(database.readingDao()) }
    val medications: MedicationRepository by lazy { MedicationRepository(database.medicationDao()) }
    val backup: BackupService by lazy { BackupService(database, medications, BuildConfig.VERSION_NAME) }
    val preferences: HealthPreferences by lazy { HealthPreferences(this) }
}
