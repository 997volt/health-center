package io.github.volt997.healthcenter.data.automaticbackup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.Instant
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class AutomaticBackupPreferencesTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = AutomaticBackupPreferences(context)

    @Before
    fun reset() {
        preferences.setEnabled(false)
        preferences.setFolder(null, null)
        preferences.resetFailures()
    }

    @Test
    fun stateRoundTripsFolderAndSuccess() {
        preferences.setFolder("content://tree/backups", "Backups")
        preferences.setEnabled(true)
        preferences.recordSuccess(Instant.ofEpochMilli(50_000))

        val state = preferences.state()

        assertThat(state.enabled).isTrue()
        assertThat(state.folderUri).isEqualTo("content://tree/backups")
        assertThat(state.folderName).isEqualTo("Backups")
        assertThat(state.lastSuccessAt).isEqualTo(Instant.ofEpochMilli(50_000))
        assertThat(state.failureCount).isEqualTo(0)
        assertThat(state.lastError).isNull()
    }

    @Test
    fun failuresAccumulateUntilSuccessResetsThem() {
        preferences.recordFailure(Instant.parse("2026-12-01T12:00:00Z"), "folder missing")
        preferences.recordFailure(Instant.parse("2026-12-02T12:00:00Z"), "write failed")

        assertThat(preferences.state().failureCount).isEqualTo(2)
        assertThat(preferences.state().lastError).isEqualTo("write failed")

        preferences.recordSuccess(Instant.parse("2026-12-03T12:00:00Z"))

        assertThat(preferences.state().failureCount).isEqualTo(0)
        assertThat(preferences.state().lastError).isNull()
    }
}
