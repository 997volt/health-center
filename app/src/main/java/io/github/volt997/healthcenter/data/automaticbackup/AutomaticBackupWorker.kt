package io.github.volt997.healthcenter.data.automaticbackup

import android.content.Context
import androidx.core.net.toUri
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import io.github.volt997.healthcenter.HealthCenterApplication
import java.io.OutputStream

class AutomaticBackupWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? HealthCenterApplication
            ?: return Result.failure()
        val notifier = BackupFailureNotifier(applicationContext)
        val engine = AutomaticBackupEngine(
            context = applicationContext,
            preferences = AutomaticBackupPreferences(applicationContext),
            passphrases = { BackupPassphraseStore(applicationContext).load() },
            folders = { uri ->
                runCatching {
                    SafBackupFolder(applicationContext, uri.toUri())
                }.getOrNull()
            },
            source = ApplicationBackupSource(app),
            notifier = notifier,
            scheduler = AutomaticBackupScheduler(applicationContext),
        )
        return when (engine.run(force = inputData.getBoolean(KEY_FORCE, false))) {
            AutomaticBackupResult.SUCCESS,
            AutomaticBackupResult.SKIPPED,
            -> Result.success()

            AutomaticBackupResult.RETRY -> Result.retry()
            AutomaticBackupResult.PERMANENT_FAILURE -> Result.failure()
        }
    }

    companion object {
        const val KEY_FORCE = "force"
    }
}

private class ApplicationBackupSource(
    private val app: HealthCenterApplication,
) : AutomaticBackupSource {
    override suspend fun write(output: OutputStream, passphrase: CharArray) {
        val payload = app.backup.snapshot()
        app.backup.write(output, payload, passphrase)
    }
}
