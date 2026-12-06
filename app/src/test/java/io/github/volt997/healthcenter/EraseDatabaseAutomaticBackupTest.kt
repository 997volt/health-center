package io.github.volt997.healthcenter

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.data.automaticbackup.AutomaticBackupPreferences
import io.github.volt997.healthcenter.data.automaticbackup.BackupPassphraseStore
import java.io.File
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class EraseDatabaseAutomaticBackupTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = AutomaticBackupPreferences(context)

    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<HealthCenterApplication>()
        app.eraseDatabase()
    }

    @Test
    fun erasingTheDatabaseForgetsTheBackupConfiguration() {
        preferences.setFolder("content://tree/backups", "Backups")
        preferences.setEnabled(true)
        preferences.recordFailure(java.time.Instant.ofEpochMilli(1), "failed")
        File(context.noBackupFilesDir, "automatic-backup-passphrase").writeBytes(byteArrayOf(1, 2, 3))

        ApplicationProvider.getApplicationContext<HealthCenterApplication>().eraseDatabase()

        val state = preferences.state()
        assertThat(state.enabled).isFalse()
        assertThat(state.folderUri).isNull()
        assertThat(state.folderName).isNull()
        assertThat(state.failureCount).isEqualTo(0)
        assertThat(state.lastError).isNull()
        assertThat(File(context.noBackupFilesDir, "automatic-backup-passphrase").exists()).isFalse()
    }
}
