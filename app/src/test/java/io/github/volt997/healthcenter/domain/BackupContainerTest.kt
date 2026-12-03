package io.github.volt997.healthcenter.domain

import com.google.common.truth.Truth.assertThat
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.Instant
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupContainerTest {
    private val manifest = BackupManifest(
        format = BackupContainer.FORMAT_VERSION,
        appVersion = "0.5.0",
        databaseVersion = 3,
        createdAt = Instant.parse("2026-12-02T16:00:00Z"),
        readings = 2,
        medications = 1,
        doses = 1,
        archivedMedications = 0,
    )
    private val payload = BackupPayload(
        manifest = manifest,
        readingsCsv = "recorded_at,metric\n2026-12-01T08:00:00Z,BLOOD_PRESSURE\n",
        medicationsCsv = "kind,name\nmedication,Metformin\n",
    )
    private val passphrase = "a long backup passphrase".toCharArray()

    private fun write(passphrase: CharArray?): ByteArray {
        val bytes = ByteArrayOutputStream()
        BackupContainer.write(bytes, payload, passphrase)
        return bytes.toByteArray()
    }

    @Test
    fun anEncryptedBackupRoundTripsAndHidesTheCsv() {
        val bytes = write(passphrase)

        val header = BackupContainer.readHeader(ByteArrayInputStream(bytes))
        assertThat(header.encrypted).isTrue()
        assertThat(String(bytes, Charsets.ISO_8859_1)).doesNotContain("Metformin")

        val decoded = BackupContainer.read(ByteArrayInputStream(bytes), passphrase)
        assertThat(decoded.manifest).isEqualTo(manifest)
        assertThat(decoded.readingsCsv).isEqualTo(payload.readingsCsv)
        assertThat(decoded.medicationsCsv).isEqualTo(payload.medicationsCsv)
    }

    @Test
    fun anUnprotectedBackupRoundTripsWithoutAPassphrase() {
        val bytes = write(passphrase = null)

        val header = BackupContainer.readHeader(ByteArrayInputStream(bytes))
        assertThat(header.encrypted).isFalse()

        val decoded = BackupContainer.read(ByteArrayInputStream(bytes), passphrase = null)
        assertThat(decoded.manifest).isEqualTo(manifest)
        assertThat(decoded.readingsCsv).isEqualTo(payload.readingsCsv)
    }

    @Test
    fun anEncryptedBackupNeedsAPassphrase() {
        val bytes = write(passphrase)

        assertThrows(BackupPassphraseRequiredException::class.java) {
            BackupContainer.read(ByteArrayInputStream(bytes), passphrase = null)
        }
    }

    @Test
    fun theWrongPassphraseFailsWithTheFormatMessage() {
        val bytes = write(passphrase)

        val error = assertThrows(BackupFormatException::class.java) {
            BackupContainer.read(ByteArrayInputStream(bytes), "not the passphrase".toCharArray())
        }
        assertThat(error).hasMessageThat().contains("wrong")
    }

    @Test
    fun aTamperedHeaderIsRejected() {
        val bytes = write(passphrase)
        bytes[5] = 9

        assertThrows(BackupFormatException::class.java) {
            BackupContainer.read(ByteArrayInputStream(bytes), passphrase)
        }
    }

    @Test
    fun aPlantedFileIsRejected() {
        val bytes = "SQLite format 3\u0000".toByteArray()
        assertThrows(BackupFormatException::class.java) {
            BackupContainer.readHeader(ByteArrayInputStream(bytes))
        }
    }
}
