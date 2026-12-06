package io.github.volt997.healthcenter.data.automaticbackup

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

class AutomaticBackupScheduler(context: Context) : AutomaticBackupScheduling {
    private val appContext = context.applicationContext
    private val workManager = WorkManager.getInstance(appContext)

    override fun schedulePeriodic() {
        workManager.enqueueUniquePeriodicWork(
            PERIODIC_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            periodicRequest(),
        )
    }

    /** Recreates work lost across a process death/update without resetting an existing delay. */
    fun ensurePeriodicIfEnabled() {
        if (!AutomaticBackupPreferences(appContext).state().enabled) return
        workManager.enqueueUniquePeriodicWork(
            PERIODIC_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            periodicRequest(),
        )
    }

    private fun periodicRequest() =
        PeriodicWorkRequestBuilder<AutomaticBackupWorker>(1, TimeUnit.DAYS)
            // The immediate request covers the first day; otherwise some devices run the first
            // periodic occurrence right away and write a duplicate backup.
            .setInitialDelay(1, TimeUnit.DAYS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
            .addTag(TAG)
            .build()

    override fun cancelAll() {
        workManager.cancelUniqueWork(PERIODIC_NAME)
        workManager.cancelUniqueWork(IMMEDIATE_NAME)
    }

    override fun runNow() {
        val request = OneTimeWorkRequestBuilder<AutomaticBackupWorker>()
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
            .setInputData(workDataOf(AutomaticBackupWorker.KEY_FORCE to true))
            .addTag(TAG)
            .build()
        workManager.enqueueUniqueWork(IMMEDIATE_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    companion object {
        const val PERIODIC_NAME = "automatic-backup-periodic"
        const val IMMEDIATE_NAME = "automatic-backup-now"
        const val TAG = "automatic-backup"
    }
}
