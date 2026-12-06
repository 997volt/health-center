package io.github.volt997.healthcenter.data.automaticbackup

import android.content.Context
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.data.reminders.ReminderNotifications
import io.github.volt997.healthcenter.domain.BackupContainer
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class AutomaticBackupResult { SUCCESS, SKIPPED, RETRY, PERMANENT_FAILURE }

fun interface AutomaticBackupSource {
    suspend fun write(output: OutputStream, passphrase: CharArray)
}

fun interface AutomaticBackupFolderProvider {
    fun open(uri: String): AutomaticBackupFolder?
}

fun interface BackupPassphraseProvider {
    fun load(): CharArray?
}

interface AutomaticBackupFailureNotifier {
    fun notifyFailure(message: String)
    fun cancel()
}

interface AutomaticBackupScheduling {
    fun schedulePeriodic()
    fun cancelAll()
    fun runNow()
}

/**
 * One backup attempt. Kept independent of WorkManager so the daily/success/failure/retention
 * rules can be tested without a background scheduler.
 */
class AutomaticBackupEngine(
    private val context: Context,
    private val preferences: AutomaticBackupPreferences,
    private val passphrases: BackupPassphraseProvider,
    private val folders: AutomaticBackupFolderProvider,
    private val source: AutomaticBackupSource,
    private val notifier: AutomaticBackupFailureNotifier,
    private val scheduler: AutomaticBackupScheduling,
    private val clock: Clock = Clock.systemDefaultZone(),
) {
    suspend fun run(force: Boolean = false): AutomaticBackupResult =
        AutomaticBackupLock.mutex.withLock { runLocked(force) }

    private suspend fun runLocked(force: Boolean): AutomaticBackupResult {
        val state = preferences.state()
        if (!state.enabled && !force) return AutomaticBackupResult.SKIPPED
        val passphrase = runCatching { passphrases.load() }.getOrNull()
            ?: return configurationFailure(message(R.string.automatic_backup_error_passphrase))
        return try {
            val folder = state.folderUri?.let(folders::open)
                ?: return configurationFailure(message(R.string.automatic_backup_error_folder))
            val bytes = ByteArrayOutputStream()
            source.write(bytes, passphrase)
            val now = clock.instant()
            val name = AutomaticBackupFiles.name(now, clock.zone)
            val writtenUri = folder.write(name, bytes.toByteArray())
            try {
                // A provider can report success after a truncated write. Validate the complete
                // container before the new file is allowed to replace any older backup.
                val written = folder.read(writtenUri)
                BackupContainer.read(ByteArrayInputStream(written), passphrase)
            } catch (error: Exception) {
                runCatching {
                    folder.delete(AutomaticBackupFile(writtenUri, name, 0L))
                }
                throw error
            }
            AutomaticBackupFiles.expired(folder.listAutomaticBackups()).forEach(folder::delete)
            preferences.recordSuccess(now)
            notifier.cancel()
            AutomaticBackupResult.SUCCESS
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failure(message(R.string.automatic_backup_error_write))
        } finally {
            passphrase.fill('\u0000')
        }
    }

    private fun message(resource: Int): String =
        ReminderNotifications.localizedContext(context).getString(resource)

    private fun failure(message: String): AutomaticBackupResult {
        preferences.recordFailure(clock.instant(), message)
        val failures = preferences.state().failureCount
        if (failures >= FAILURE_NOTIFICATION_THRESHOLD) {
            notifier.notifyFailure(message)
        }
        if (failures >= FAILURE_DISABLE_THRESHOLD) {
            preferences.setEnabled(false)
            scheduler.cancelAll()
            return AutomaticBackupResult.PERMANENT_FAILURE
        }
        return AutomaticBackupResult.RETRY
    }

    /** A missing folder/passphrase cannot be fixed by retrying; tell the user and stop. */
    private fun configurationFailure(message: String): AutomaticBackupResult {
        preferences.recordFailure(clock.instant(), message)
        notifier.notifyFailure(message)
        preferences.setEnabled(false)
        scheduler.cancelAll()
        return AutomaticBackupResult.PERMANENT_FAILURE
    }

    companion object {
        const val FAILURE_NOTIFICATION_THRESHOLD = 2
        const val FAILURE_DISABLE_THRESHOLD = 3
    }
}

/** Serialises the periodic run and a user-triggered run inside the app process. */
private object AutomaticBackupLock {
    val mutex = Mutex()
}
