package io.github.volt997.healthcenter

import android.app.Application
import io.github.volt997.healthcenter.data.BackupService
import io.github.volt997.healthcenter.data.crypto.DatabaseBootstrap
import io.github.volt997.healthcenter.data.crypto.DatabaseState
import io.github.volt997.healthcenter.data.reminders.ReminderNotifications
import io.github.volt997.healthcenter.data.reminders.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import io.github.volt997.healthcenter.data.HealthPreferences
import io.github.volt997.healthcenter.data.MedicationRepository
import io.github.volt997.healthcenter.data.ReadingRepository
import io.github.volt997.healthcenter.data.local.HealthDatabase

open class HealthCenterApplication : Application() {
    private var cachedDatabaseState: DatabaseState? = null
    private var remindersScheduled = false
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val reminders: ReminderScheduler by lazy {
        ReminderScheduler(this) { databaseOrNull() }
    }

    override fun onCreate() {
        super.onCreate()
        ReminderNotifications.ensureChannel(this)
    }

    /** Opens (and, on the first 0.5.0 launch, encrypts) the database. */
    open fun databaseState(): DatabaseState = cachedDatabaseState
        ?: DatabaseBootstrap.open(this).also {
            cachedDatabaseState = it
            scheduleRemindersWhenReady(it)
        }

    fun retryDatabase(): DatabaseState = DatabaseBootstrap.open(this).also {
        cachedDatabaseState = it
        scheduleRemindersWhenReady(it)
    }

    fun databaseOrNull(): HealthDatabase? =
        (databaseState() as? DatabaseState.Ready)?.database

    private fun scheduleRemindersWhenReady(state: DatabaseState) {
        if (state is DatabaseState.Ready && !remindersScheduled) {
            remindersScheduled = true
            applicationScope.launch {
                runCatching { reminders.rescheduleAll() }
            }
        }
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
