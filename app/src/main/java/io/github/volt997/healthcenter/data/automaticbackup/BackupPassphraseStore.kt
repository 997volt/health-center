package io.github.volt997.healthcenter.data.automaticbackup

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.security.keystore.KeyPermanentlyInvalidatedException
import io.github.volt997.healthcenter.domain.BackupContainer
import java.io.File
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.security.KeyStore
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores the automatic-backup passphrase wrapped by a non-exportable Android Keystore key.
 *
 * The passphrase itself is never written in plaintext. It remains portable knowledge the user
 * must remember: the wrapped copy only lets this installation run backups without prompting.
 */
internal interface PassphraseCipher {
    fun wrap(plain: ByteArray): ByteArray
    fun unwrap(wrapped: ByteArray): ByteArray
}

internal class KeystorePassphraseCipher(
    private val keyAlias: String = KEY_ALIAS,
) : PassphraseCipher {
    override fun wrap(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keystoreKey())
        cipher.updateAAD(AAD)
        return cipher.iv + cipher.doFinal(plain)
    }

    override fun unwrap(wrapped: ByteArray): ByteArray {
        require(wrapped.size > IV_SIZE) { "The wrapped backup passphrase is invalid" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            keystoreKey(),
            GCMParameterSpec(GCM_TAG_BITS, wrapped.copyOfRange(0, IV_SIZE)),
        )
        cipher.updateAAD(AAD)
        return cipher.doFinal(wrapped.copyOfRange(IV_SIZE, wrapped.size))
    }

    private fun keystoreKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getKey(keyAlias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    fun clearKey() {
        runCatching {
            KeyStore.getInstance(KEYSTORE).apply { load(null) }.deleteEntry(keyAlias)
        }
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "health-center-automatic-backup-key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
        const val GCM_TAG_BITS = 128
        val AAD = "health-center-automatic-backup".toByteArray(Charsets.UTF_8)
    }
}

class BackupPassphraseStore internal constructor(
    context: Context,
    private val cipher: PassphraseCipher,
    fileName: String = FILE_NAME,
) {
    constructor(context: Context) : this(context, KeystorePassphraseCipher())

    private val appContext = context.applicationContext
    private val file = File(appContext.noBackupFilesDir, fileName)

    fun hasStoredPassphrase(): Boolean = file.exists()

    fun save(passphrase: CharArray) {
        require(passphrase.size >= BackupContainer.MIN_PASSPHRASE_LENGTH) {
            "The backup passphrase is too short"
        }
        val encoded = Charsets.UTF_8.encode(CharBuffer.wrap(passphrase))
        val bytes = ByteArray(encoded.remaining())
        encoded.get(bytes)
        if (encoded.hasArray()) encoded.array().fill(0)
        val temporary = File(file.parentFile, "$FILE_NAME.tmp")
        try {
            val wrapped = cipher.wrap(bytes)
            temporary.writeBytes(wrapped)
            check(temporary.renameTo(file)) { "Could not persist the wrapped backup passphrase" }
        } finally {
            bytes.fill(0)
            if (temporary.exists()) temporary.delete()
        }
    }

    fun load(): CharArray? {
        if (!file.exists()) return null
        val wrapped = runCatching { file.readBytes() }.getOrElse {
            // A transient read error must not destroy the only wrapped copy.
            return null
        }
        val plain = try {
            cipher.unwrap(wrapped)
        } catch (error: Exception) {
            // Only a cryptographic mismatch or an invalidated key proves the wrapped copy is
            // unusable. Transient Keystore/IO errors should be retried, not erase the passphrase.
            if (error is AEADBadTagException || error is KeyPermanentlyInvalidatedException) {
                file.delete()
            }
            return null
        } finally {
            wrapped.fill(0)
        }
        return try {
            val decoded = Charsets.UTF_8.decode(ByteBuffer.wrap(plain))
            val chars = CharArray(decoded.remaining())
            decoded.get(chars)
            if (decoded.hasArray()) decoded.array().fill('\u0000')
            chars
        } finally {
            plain.fill(0)
        }
    }

    fun clear() {
        file.delete()
        (cipher as? KeystorePassphraseCipher)?.clearKey()
    }

    private companion object {
        const val FILE_NAME = "automatic-backup-passphrase"
    }
}
