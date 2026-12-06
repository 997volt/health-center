package io.github.volt997.healthcenter.data.automaticbackup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Exercises the real Android Keystore wrapper, which Robolectric cannot create. */
@RunWith(AndroidJUnit4::class)
class BackupPassphraseStoreInstrumentationTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val store = BackupPassphraseStore(
        context = context,
        cipher = KeystorePassphraseCipher("test-health-center-automatic-backup-key"),
        fileName = "test-automatic-backup-passphrase",
    )

    @Before
    @After
    fun clear() {
        store.clear()
    }

    @Test
    fun theRealKeystoreWrapsAndUnwrapsThePassphrase() {
        store.save("a long backup passphrase".toCharArray())

        assertThat(store.hasStoredPassphrase()).isTrue()
        val loaded = store.load()
        assertThat(loaded?.concatToString()).isEqualTo("a long backup passphrase")
        loaded?.fill('\u0000')
        val wrapped = File(context.noBackupFilesDir, "test-automatic-backup-passphrase").readBytes()
        assertThat(wrapped.toString(Charsets.UTF_8))
            .doesNotContain("a long backup passphrase")
    }
}
