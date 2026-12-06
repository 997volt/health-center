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
import org.junit.Assert.assertThrows
import java.security.KeyStoreException
import javax.crypto.AEADBadTagException
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class BackupPassphraseStoreTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val cipher = object : PassphraseCipher {
        override fun wrap(plain: ByteArray): ByteArray =
            byteArrayOf(0x55, 0x66) + plain.map { (it.toInt() xor 0x5A).toByte() }.toByteArray()

        override fun unwrap(wrapped: ByteArray): ByteArray {
            if (wrapped.size <= 2 || wrapped[0] != 0x55.toByte() || wrapped[1] != 0x66.toByte()) {
                throw AEADBadTagException("corrupt")
            }
            return wrapped.copyOfRange(2, wrapped.size)
                .map { (it.toInt() xor 0x5A).toByte() }
                .toByteArray()
        }
    }
    private val store = BackupPassphraseStore(context, cipher)

    @Before
    @After
    fun clear() {
        store.clear()
    }

    @Test
    fun aPassphraseRoundTripsWithoutPlaintextOnDisk() {
        assertThat(store.hasStoredPassphrase()).isFalse()

        store.save("a long backup passphrase".toCharArray())

        assertThat(store.hasStoredPassphrase()).isTrue()
        val loaded = store.load()
        assertThat(loaded?.concatToString()).isEqualTo("a long backup passphrase")
        loaded?.fill('\u0000')
        val file = File(context.noBackupFilesDir, "automatic-backup-passphrase")
        assertThat(file.readBytes().toString(Charsets.UTF_8))
            .doesNotContain("a long backup passphrase")
    }

    @Test
    fun shortPassphrasesAreRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            store.save("short".toCharArray())
        }
        assertThat(store.hasStoredPassphrase()).isFalse()
    }

    @Test
    fun aTransientKeystoreFailureDoesNotEraseTheWrappedCopy() {
        val transient = object : PassphraseCipher {
            override fun wrap(plain: ByteArray): ByteArray = byteArrayOf(0x55, 0x66) + plain

            override fun unwrap(wrapped: ByteArray): ByteArray =
                throw KeyStoreException("temporarily unavailable")
        }
        val transientStore = BackupPassphraseStore(context, transient)
        transientStore.save("a long backup passphrase".toCharArray())

        assertThat(transientStore.load()).isNull()
        assertThat(transientStore.hasStoredPassphrase()).isTrue()
        transientStore.clear()
    }

    @Test
    fun corruptWrappedDataIsForgottenInsteadOfCrashing() {
        store.save("a long backup passphrase".toCharArray())
        File(context.noBackupFilesDir, "automatic-backup-passphrase").writeBytes(ByteArray(32))

        assertThat(store.load()).isNull()
        assertThat(store.hasStoredPassphrase()).isFalse()
    }
}
