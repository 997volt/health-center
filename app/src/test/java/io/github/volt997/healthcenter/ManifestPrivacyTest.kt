package io.github.volt997.healthcenter

import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Test

/**
 * The privacy promise is only real if it is in the package, not just the README.
 *
 * The app needs no permissions and asks Android to keep the database out of both cloud
 * backup and device-to-device transfer.
 */
class ManifestPrivacyTest {
    private val appDir: File = sequenceOf(
        File("src/main"),
        File("app/src/main"),
    ).first { it.exists() }

    @Test
    fun theAppDeclaresNoPermissions() {
        val manifest = File(appDir, "AndroidManifest.xml").readText()

        assertThat(manifest).doesNotContain("<uses-permission")
    }

    @Test
    fun theDatabaseIsExcludedFromBackupAndTransfer() {
        val manifest = File(appDir, "AndroidManifest.xml").readText()
        val extractionRules = File(appDir, "res/xml/data_extraction_rules.xml").readText()
        val backupRules = File(appDir, "res/xml/backup_rules.xml").readText()

        assertThat(manifest).contains("android:allowBackup=\"false\"")
        assertThat(extractionRules).contains("<cloud-backup>")
        assertThat(extractionRules).contains("<device-transfer>")
        assertThat(backupRules).contains("<full-backup-content>")
        assertThat(backupRules).contains("<exclude domain=\"database\" path=\".\" />")
    }
}
