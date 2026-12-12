package io.github.volt997.healthcenter

import android.app.Application
import android.util.Log
import io.github.volt997.healthcenter.data.BackupService
import io.github.volt997.healthcenter.data.automaticbackup.AutomaticBackupPreferences
import io.github.volt997.healthcenter.data.automaticbackup.AutomaticBackupScheduler
import io.github.volt997.healthcenter.data.automaticbackup.BackupFailureNotifier
import io.github.volt997.healthcenter.data.automaticbackup.BackupPassphraseStore
import io.github.volt997.healthcenter.data.crypto.DatabaseBootstrap
import io.github.volt997.healthcenter.data.crypto.DatabaseState
import io.github.volt997.healthcenter.data.reminders.DaySummaryNotifications
import io.github.volt997.healthcenter.data.reminders.DaySummaryScheduler
import io.github.volt997.healthcenter.data.reminders.ReminderNotifications
import io.github.volt997.healthcenter.data.reminders.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import io.github.volt997.healthcenter.data.HealthPreferences
import io.github.volt997.healthcenter.data.MedicationRepository
import io.github.volt997.healthcenter.data.ReadingRepository
import io.github.volt997.healthcenter.data.local.HealthDatabase

open class HealthCenterApplication : Application() {
    private val databaseLock = Any()
    private var cachedDatabaseState: DatabaseState? = null
    private var remindersScheduled = false
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val reminders: ReminderScheduler by lazy {
        ReminderScheduler(this) { databaseOrNull() }
    }

    override fun onCreate() {
        super.onCreate()
        ReminderNotifications.ensureChannel(this)
        DaySummaryNotifications.ensureChannel(this)
        BackupFailureNotifier(this).ensureChannel()
        if (HealthPreferences.readDaySummarySettings(this).enabled) {
            runCatching { DaySummaryScheduler(this).schedule() }
                .onFailure {
                    Log.e("HealthCenterApplication", "Could not schedule the end-of-day summary", it)
                }
        }
    }

    /**
     * Opens (and, on the first launch, encrypts) the database.
     *
     * Broadcast receivers now open the database from a worker thread at the same time as the
     * activity can open it on the main thread. DatabaseBootstrap is not re-entrant (it can migrate
     * and swap files), so every cache read/open goes through this lock. The scheduler itself runs
     * after the lock is released.
     */
    open fun databaseState(): DatabaseState = synchronized(databaseLock) {
        cachedDatabaseState ?: DatabaseBootstrap.open(this).also {
            cachedDatabaseState = it
            scheduleRemindersWhenReady(it)
        }
    }

    fun retryDatabase(): DatabaseState = synchronized(databaseLock) {
        DatabaseBootstrap.open(this).also {
            cachedDatabaseState = it
            scheduleRemindersWhenReady(it)
        }
    }

    fun databaseOrNull(): HealthDatabase? =
        (databaseState() as? DatabaseState.Ready)?.database

    private fun scheduleRemindersWhenReady(state: DatabaseState) {
        val shouldSchedule = synchronized(databaseLock) {
            if (state is DatabaseState.Ready && !remindersScheduled) {
                remindersScheduled = true
                true
            } else {
                false
            }
        }
        if (!shouldSchedule) return
        applicationScope.launch {
            repeat(3) { attempt ->
                try {
                    reminders.rescheduleAll()
                    return@launch
                } catch (error: Exception) {
                    Log.e("HealthCenterApplication", "Could not schedule reminders", error)
                    if (attempt == 2) {
                        synchronized(databaseLock) { remindersScheduled = false }
                    } else {
                        delay(15_000)
                    }
                }
            }
        }
    }

    fun eraseDatabase() = synchronized(databaseLock) {
        reminders.cancelAllKnown()
        DaySummaryScheduler(this).cancel()
        DaySummaryNotifications.cancel(this)
        HealthPreferences.clearDaySummaryPosted(this)
        // An empty database must not become the newest automatic backup and prune the real files.
        // WorkManager may not be initialised in tests or when automatic backup was never enabled.
        runCatching { AutomaticBackupScheduler(this).cancelAll() }
        automaticBackupPreferences.setEnabled(false)
        automaticBackupPreferences.setFolder(null, null)
        automaticBackupPreferences.resetFailures()
        BackupPassphraseStore(this).clear()
        BackupFailureNotifier(this).cancel()
        (cachedDatabaseState as? DatabaseState.Ready)?.database?.close()
        DatabaseBootstrap.erase(this)
        cachedDatabaseState = null
        remindersScheduled = false
    }

    val database: HealthDatabase
        get() = (databaseState() as? DatabaseState.Ready)?.database
            ?: error("The database is not available")
    val readings: ReadingRepository by lazy { ReadingRepository(database.readingDao()) }
    val medications: MedicationRepository by lazy { MedicationRepository(database.medicationDao()) }
    val backup: BackupService by lazy { BackupService(database, medications, BuildConfig.VERSION_NAME) }
    val preferences: HealthPreferences by lazy { HealthPreferences(this) }
    val automaticBackupPreferences: AutomaticBackupPreferences by lazy {
        AutomaticBackupPreferences(this)
    }
}
