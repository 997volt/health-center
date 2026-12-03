package io.github.volt997.healthcenter.data.crypto

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class DatabaseKeyException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Owns the database passphrase.
 *
 * A random 256-bit value is generated once, wrapped with a non-exportable AES-256-GCM key in the
 * Android Keystore, and stored in `noBackupFilesDir`. The wrapped blob is useless without the
 * Keystore entry, and the Keystore entry is not part of cloud backup or device transfer. The
 * passphrase itself is only read into memory to open SQLCipher.
 */
class DatabaseKeyManager(context: Context) {
    private val appContext = context.applicationContext
    private val keyFile = File(appContext.noBackupFilesDir, KEY_FILE_NAME)

    fun hasStoredKey(): Boolean = keyFile.exists()

    fun getOrCreate(): ByteArray {
        if (keyFile.exists()) {
            val wrapped = runCatching { keyFile.readBytes() }.getOrElse {
                throw DatabaseKeyException("The wrapped database key could not be read", it)
            }
            return unwrap(wrapped)
        }
        val passphrase = randomPassphrase()
        writeAtomically(wrap(passphrase))
        return passphrase
    }

    fun delete() {
        keyFile.delete()
        runCatching {
            KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }.deleteEntry(KEY_ALIAS)
        }
    }

    private fun randomPassphrase(): ByteArray {
        val random = ByteArray(32)
        SecureRandom().nextBytes(random)
        // SQLCipher's SupportOpenHelperFactory accepts a passphrase byte[]. Using a hex string
        // keeps the same value usable in the ATTACH ... KEY statement during the plaintext
        // migration. Entropy is still the 32 random bytes.
        return random.toHex().toByteArray(Charsets.UTF_8)
    }

    private fun wrap(passphrase: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keystoreKey())
        cipher.updateAAD(WRAP_AAD)
        val ciphertext = cipher.doFinal(passphrase)
        return cipher.iv + ciphertext
    }

    private fun unwrap(wrapped: ByteArray): ByteArray {
        if (wrapped.size <= IV_SIZE) throw DatabaseKeyException("The wrapped database key is invalid")
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                keystoreKey(),
                GCMParameterSpec(GCM_TAG_BITS, wrapped.copyOfRange(0, IV_SIZE)),
            )
            cipher.updateAAD(WRAP_AAD)
            cipher.doFinal(wrapped.copyOfRange(IV_SIZE, wrapped.size))
        } catch (error: Exception) {
            throw DatabaseKeyException("The database key cannot be unwrapped on this device", error)
        }
    }

    private fun keystoreKey(): SecretKey {
        val store = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = store.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey
        return try {
            KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE).apply {
                init(
                    KeyGenParameterSpec.Builder(
                        KEY_ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                    )
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256)
                        .setRandomizedEncryptionRequired(true)
                        .build(),
                )
            }.generateKey()
        } catch (error: Exception) {
            throw DatabaseKeyException("Could not create the database key", error)
        }
    }

    private fun writeAtomically(bytes: ByteArray) {
        val temp = File(keyFile.parentFile, "${keyFile.name}.tmp")
        try {
            temp.writeBytes(bytes)
            if (!temp.renameTo(keyFile)) {
                keyFile.writeBytes(bytes)
                temp.delete()
            }
        } catch (error: Exception) {
            temp.delete()
            throw DatabaseKeyException("Could not store the wrapped database key", error)
        }
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "health-center-db-key-v1"
        const val KEY_FILE_NAME = "health-center.key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_TAG_BITS = 128
        const val IV_SIZE = 12
        val WRAP_AAD = "health-center-db-key-v1".toByteArray(Charsets.UTF_8)
    }
}
