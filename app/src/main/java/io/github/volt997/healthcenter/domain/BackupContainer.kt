package io.github.volt997.healthcenter.domain

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.time.Instant
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import org.json.JSONObject

/** Metadata carried inside a `.hcb` archive. */
data class BackupManifest(
    val format: Int,
    val appVersion: String,
    val databaseVersion: Int,
    val createdAt: Instant,
    val readings: Int,
    val medications: Int,
    val doses: Int,
    val archivedMedications: Int,
)

/** The decoded logical contents of a backup. */
data class BackupPayload(
    val manifest: BackupManifest,
    val readingsCsv: String,
    val medicationsCsv: String,
)

/** What a backup's header says before it is decrypted. */
data class BackupHeader(
    val encrypted: Boolean,
    val salt: ByteArray,
    val iv: ByteArray,
    val bytes: ByteArray,
)

class BackupPassphraseRequiredException : IOException("This backup is protected by a passphrase")
class BackupFormatException(message: String, cause: Throwable? = null) : IOException(message, cause)

/**
 * The one-file health backup: a small authenticated header followed by a ZIP of
 * `manifest.json`, `readings.csv` and `medications.csv`.
 *
 * The passphrase is optional. With one, the payload is AES-256-GCM encrypted with a
 * PBKDF2-HMAC-SHA256 key; the header is authenticated as AAD. Without one, the ZIP is written
 * directly after the header, and the user has been warned that the file is readable by anyone.
 */
object BackupContainer {
    const val EXTENSION = "hcb"
    const val MIME_TYPE = "application/octet-stream"
    const val FORMAT_VERSION = 1
    const val MIN_PASSPHRASE_LENGTH = 10

    private val MAGIC = byteArrayOf('H'.code.toByte(), 'C'.code.toByte(), 'B'.code.toByte(), '1'.code.toByte())
    private const val VERSION = 1
    private const val FLAG_ENCRYPTED = 0x01
    private const val KDF_NONE = 0
    private const val KDF_PBKDF2_SHA256 = 1
    private const val CIPHER_NONE = 0
    private const val CIPHER_AES_GCM = 1
    private const val SALT_SIZE = 16
    private const val IV_SIZE = 12
    private const val GCM_TAG_BITS = 128
    private const val PBKDF2_ITERATIONS = 600_000
    private const val HEADER_SIZE = 4 + 1 + 1 + 1 + 1 + 1 + SALT_SIZE + IV_SIZE
    private const val MAX_ENTRY_BYTES = 64 * 1024 * 1024
    private const val MAX_TOTAL_BYTES = 128 * 1024 * 1024

    private const val MANIFEST_ENTRY = "manifest.json"
    private const val READINGS_ENTRY = "readings.csv"
    private const val MEDICATIONS_ENTRY = "medications.csv"

    /** True when the stream starts with this container's magic; leaves the stream positioned after
     *  the header, so callers that only inspect should open a fresh stream afterwards. */
    fun readHeader(input: InputStream): BackupHeader {
        val bytes = ByteArray(HEADER_SIZE)
        try {
            readFully(input, bytes)
        } catch (incomplete: EOFException) {
            throw BackupFormatException("The backup file is incomplete", incomplete)
        }
        val buffer = ByteBuffer.wrap(bytes)
        val magic = ByteArray(4).also { buffer.get(it) }
        if (!magic.contentEquals(MAGIC)) {
            throw BackupFormatException("This is not a Health Center backup")
        }
        val version = buffer.get().toInt() and 0xFF
        if (version != VERSION) {
            throw BackupFormatException("This backup needs a newer version of Health Center")
        }
        val flags = buffer.get().toInt() and 0xFF
        val kdf = buffer.get().toInt() and 0xFF
        val cipher = buffer.get().toInt() and 0xFF
        buffer.get() // reserved
        val encrypted = flags and FLAG_ENCRYPTED != 0
        if (flags and FLAG_ENCRYPTED.inv() != 0) throw BackupFormatException("Unsupported backup flags")
        val expectedKdf = if (encrypted) KDF_PBKDF2_SHA256 else KDF_NONE
        val expectedCipher = if (encrypted) CIPHER_AES_GCM else CIPHER_NONE
        if (kdf != expectedKdf || cipher != expectedCipher) {
            throw BackupFormatException("Unsupported backup encryption parameters")
        }
        val salt = ByteArray(SALT_SIZE).also { buffer.get(it) }
        val iv = ByteArray(IV_SIZE).also { buffer.get(it) }
        return BackupHeader(encrypted = encrypted, salt = salt, iv = iv, bytes = bytes)
    }

    /**
     * Writes a complete backup to [output]. [passphrase] is null for an unprotected file; the
     * caller is responsible for warning the user first. The output stream is closed.
     */
    fun write(output: OutputStream, payload: BackupPayload, passphrase: CharArray?) {
        val encrypted = passphrase != null
        val random = SecureRandom()
        val salt = if (encrypted) ByteArray(SALT_SIZE).also(random::nextBytes) else ByteArray(SALT_SIZE)
        val iv = if (encrypted) ByteArray(IV_SIZE).also(random::nextBytes) else ByteArray(IV_SIZE)
        val header = buildHeader(encrypted, salt, iv)
        output.write(header.bytes)
        val zipStream = if (encrypted) {
            val cipher = cipher(Cipher.ENCRYPT_MODE, passphrase!!, salt, iv, header.bytes)
            CipherOutputStream(output, cipher)
        } else {
            output
        }
        ZipOutputStream(zipStream).use { zip ->
            writeEntry(zip, MANIFEST_ENTRY, manifestJson(payload.manifest))
            writeEntry(zip, READINGS_ENTRY, payload.readingsCsv)
            writeEntry(zip, MEDICATIONS_ENTRY, payload.medicationsCsv)
        }
    }

    /**
     * Reads a complete backup. A protected backup without a passphrase throws
     * [BackupPassphraseRequiredException]; a wrong passphrase or damaged file throws
     * [BackupFormatException] with one non-oracle message.
     */
    fun read(input: InputStream, passphrase: CharArray?): BackupPayload {
        val header = readHeader(input)
        if (header.encrypted && passphrase == null) throw BackupPassphraseRequiredException()
        val payloadStream = if (header.encrypted) {
            val cipher = cipher(Cipher.DECRYPT_MODE, passphrase!!, header.salt, header.iv, header.bytes)
            CipherInputStream(input, cipher)
        } else {
            input
        }
        val entries = readEntries(payloadStream)
        val manifest = parseManifest(entries[MANIFEST_ENTRY] ?: throw BackupFormatException("The backup has no manifest"))
        val readings = entries[READINGS_ENTRY] ?: throw BackupFormatException("The backup has no readings")
        val medications = entries[MEDICATIONS_ENTRY] ?: throw BackupFormatException("The backup has no medications")
        return BackupPayload(
            manifest = manifest,
            readingsCsv = readings.toString(StandardCharsets.UTF_8),
            medicationsCsv = medications.toString(StandardCharsets.UTF_8),
        )
    }

    private fun readEntries(input: InputStream): Map<String, ByteArray> {
        val entries = linkedMapOf<String, ByteArray>()
        var total = 0
        try {
            ZipInputStream(input).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.isDirectory) throw BackupFormatException("The backup contains a directory")
                    val name = entry.name
                    if (name !in setOf(MANIFEST_ENTRY, READINGS_ENTRY, MEDICATIONS_ENTRY)) {
                        throw BackupFormatException("The backup contains an unexpected file")
                    }
                    if (entries.containsKey(name)) throw BackupFormatException("The backup contains a duplicate file")
                    val bytes = readBounded(zip, MAX_ENTRY_BYTES - total.coerceAtMost(MAX_ENTRY_BYTES))
                    total += bytes.size
                    if (total > MAX_TOTAL_BYTES) throw BackupFormatException("The backup is too large")
                    entries[name] = bytes
                }
            }
        } catch (format: BackupFormatException) {
            throw format
        } catch (error: IOException) {
            throw BackupFormatException("The passphrase is wrong or the file is damaged", error)
        } catch (error: RuntimeException) {
            throw BackupFormatException("The passphrase is wrong or the file is damaged", error)
        }
        return entries
    }

    private fun readBounded(input: InputStream, max: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > max) throw BackupFormatException("The backup is too large")
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun writeEntry(zip: ZipOutputStream, name: String, text: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(text.toByteArray(StandardCharsets.UTF_8))
        zip.closeEntry()
    }

    private fun manifestJson(manifest: BackupManifest): String = JSONObject()
        .put("format", manifest.format)
        .put("appVersion", manifest.appVersion)
        .put("databaseVersion", manifest.databaseVersion)
        .put("createdAt", manifest.createdAt.toString())
        .put("readings", manifest.readings)
        .put("medications", manifest.medications)
        .put("doses", manifest.doses)
        .put("archivedMedications", manifest.archivedMedications)
        .toString(2)

    private fun parseManifest(bytes: ByteArray): BackupManifest {
        try {
            val json = JSONObject(bytes.toString(StandardCharsets.UTF_8))
            val format = json.getInt("format")
            if (format > FORMAT_VERSION) {
                throw BackupFormatException("This backup needs a newer version of Health Center")
            }
            return BackupManifest(
                format = format,
                appVersion = json.optString("appVersion", ""),
                databaseVersion = json.optInt("databaseVersion", 0),
                createdAt = Instant.parse(json.getString("createdAt")),
                readings = json.optInt("readings", 0),
                medications = json.optInt("medications", 0),
                doses = json.optInt("doses", 0),
                archivedMedications = json.optInt("archivedMedications", 0),
            )
        } catch (format: BackupFormatException) {
            throw format
        } catch (error: Exception) {
            throw BackupFormatException("The backup manifest is invalid", error)
        }
    }

    private fun buildHeader(encrypted: Boolean, salt: ByteArray, iv: ByteArray): BackupHeader {
        val buffer = ByteBuffer.allocate(HEADER_SIZE)
        buffer.put(MAGIC)
        buffer.put(VERSION.toByte())
        buffer.put((if (encrypted) FLAG_ENCRYPTED else 0).toByte())
        buffer.put((if (encrypted) KDF_PBKDF2_SHA256 else KDF_NONE).toByte())
        buffer.put((if (encrypted) CIPHER_AES_GCM else CIPHER_NONE).toByte())
        buffer.put(0.toByte())
        buffer.put(salt)
        buffer.put(iv)
        return BackupHeader(encrypted, salt, iv, buffer.array())
    }

    private fun cipher(
        mode: Int,
        passphrase: CharArray,
        salt: ByteArray,
        iv: ByteArray,
        header: ByteArray,
    ): Cipher {
        val keySpec = PBEKeySpec(passphrase, salt, PBKDF2_ITERATIONS, 256)
        try {
            val keyBytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(keySpec)
                .encoded
            val key = SecretKeySpec(keyBytes, "AES")
            return Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(mode, key, GCMParameterSpec(GCM_TAG_BITS, iv))
                updateAAD(header)
            }
        } finally {
            keySpec.clearPassword()
        }
    }

    private fun readFully(input: InputStream, bytes: ByteArray) {
        var offset = 0
        while (offset < bytes.size) {
            val read = input.read(bytes, offset, bytes.size - offset)
            if (read < 0) throw EOFException("The backup header is incomplete")
            offset += read
        }
    }
}
