package io.github.volt997.healthcenter.data.automaticbackup

import android.content.Context
import androidx.core.content.edit
import java.time.Instant
import java.time.ZoneId

/** Persisted configuration and last-run state for automatic local backups. */
data class AutomaticBackupState(
    val enabled: Boolean = false,
    val folderUri: String? = null,
    val folderName: String? = null,
    val lastSuccessAt: Instant? = null,
    val lastAttemptAt: Instant? = null,
    val failureCount: Int = 0,
    val lastError: String? = null,
) {
    val hasFolder: Boolean get() = folderUri != null
}

class AutomaticBackupPreferences(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE,
    )

    fun state(): AutomaticBackupState = AutomaticBackupState(
        enabled = preferences.getBoolean(KEY_ENABLED, false),
        folderUri = preferences.getString(KEY_FOLDER_URI, null),
        folderName = preferences.getString(KEY_FOLDER_NAME, null),
        lastSuccessAt = preferences.getLong(KEY_LAST_SUCCESS, 0L)
            .takeIf { it > 0L }
            ?.let(Instant::ofEpochMilli),
        lastAttemptAt = preferences.getLong(KEY_LAST_ATTEMPT, 0L)
            .takeIf { it > 0L }
            ?.let(Instant::ofEpochMilli),
        failureCount = preferences.getInt(KEY_FAILURE_COUNT, 0),
        lastError = preferences.getString(KEY_LAST_ERROR, null),
    )

    fun setFolder(uri: String?, name: String?) {
        preferences.edit {
            if (uri == null) {
                remove(KEY_FOLDER_URI)
                remove(KEY_FOLDER_NAME)
            } else {
                putString(KEY_FOLDER_URI, uri)
                putString(KEY_FOLDER_NAME, name)
            }
        }
    }

    fun setEnabled(enabled: Boolean) {
        preferences.edit { putBoolean(KEY_ENABLED, enabled) }
    }

    fun recordSuccess(now: Instant) {
        preferences.edit {
            putLong(KEY_LAST_SUCCESS, now.toEpochMilli())
            putLong(KEY_LAST_ATTEMPT, now.toEpochMilli())
            putInt(KEY_FAILURE_COUNT, 0)
            remove(KEY_LAST_FAILURE_DAY)
            remove(KEY_LAST_ERROR)
        }
    }

    /**
     * Counts a failed day, not a failed WorkManager attempt. Retries within the same local date
     * update the error but do not accelerate the two-day notification/three-day disable rules.
     */
    fun recordFailure(now: Instant, error: String) {
        val today = now.atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
        val lastFailureDay = preferences.getLong(KEY_LAST_FAILURE_DAY, Long.MIN_VALUE)
        val failures = if (lastFailureDay == today) {
            preferences.getInt(KEY_FAILURE_COUNT, 0)
        } else {
            preferences.getInt(KEY_FAILURE_COUNT, 0) + 1
        }
        preferences.edit {
            putLong(KEY_LAST_ATTEMPT, now.toEpochMilli())
            putLong(KEY_LAST_FAILURE_DAY, today)
            putInt(KEY_FAILURE_COUNT, failures)
            putString(KEY_LAST_ERROR, error)
        }
    }

    fun resetFailures() {
        preferences.edit {
            putInt(KEY_FAILURE_COUNT, 0)
            remove(KEY_LAST_FAILURE_DAY)
            remove(KEY_LAST_ERROR)
        }
    }

    private companion object {
        const val PREFERENCES_NAME = "health-center-automatic-backup"
        const val KEY_ENABLED = "enabled"
        const val KEY_FOLDER_URI = "folder-uri"
        const val KEY_FOLDER_NAME = "folder-name"
        const val KEY_LAST_SUCCESS = "last-success"
        const val KEY_LAST_ATTEMPT = "last-attempt"
        const val KEY_FAILURE_COUNT = "failure-count"
        const val KEY_LAST_FAILURE_DAY = "last-failure-day"
        const val KEY_LAST_ERROR = "last-error"
    }
}
