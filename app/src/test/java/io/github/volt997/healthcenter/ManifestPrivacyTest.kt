package io.github.volt997.healthcenter

import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Test

/**
 * The privacy promise is only real if it is in the package, not just the README.
 *
 * The source manifest asks only for local-reminder permissions (notifications and reboot
 * rescheduling) and keeps the database out of both cloud backup and device-to-device transfer. When the build output exists, the merged manifest
 * is checked too; the authoritative check of the final APK is
 * `tools/verify-release-permissions.sh`, run in CI.
 */
class ManifestPrivacyTest {
    private val appDir: File = sequenceOf(
        File("src/main"),
        File("app/src/main"),
    ).first { it.exists() }

    @Test
    fun theSourceManifestDeclaresOnlyLocalReminderPermissions() {
        val manifest = File(appDir, "AndroidManifest.xml").readText()
        val permissions = Regex("""<uses-permission[^>]*>""")
            .findAll(manifest)
            .filterNot { it.value.contains("tools:node=\"remove\"") }
            .mapNotNull {
                Regex("""android:name="([^"]+)""").find(it.value)?.groupValues?.get(1)
            }
            .toSet()

        assertThat(permissions).containsExactly(
            "android.permission.POST_NOTIFICATIONS",
            "android.permission.RECEIVE_BOOT_COMPLETED",
        )
        assertThat(manifest).doesNotContain("android.permission.INTERNET")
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

    @Test
    fun theApplicationWiresTheBackupRules() {
        val manifest = File(appDir, "AndroidManifest.xml").readText()

        assertThat(manifest).contains("android:dataExtractionRules=\"@xml/data_extraction_rules\"")
        assertThat(manifest).contains("android:fullBackupContent=\"@xml/backup_rules\"")
    }

    @Test
    fun theMergedManifestAddsOnlyTheAndroidXSelfPermission() {
        val merged = sequenceOf(
            File("build/intermediates/merged_manifest/debug/processDebugMainManifest/AndroidManifest.xml"),
            File("app/build/intermediates/merged_manifest/debug/processDebugMainManifest/AndroidManifest.xml"),
        ).firstOrNull { it.exists() } ?: return

        val manifest = merged.readText()
        assertThat(manifest).doesNotContain("android.permission.INTERNET")

        val permissions = Regex("""<uses-permission[^>]*android:name="([^"]+)""")
            .findAll(manifest)
            .map { it.groupValues[1] }
            .toSet()
        assertThat(permissions).containsExactly(
            "io.github.volt997.healthcenter.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
            "android.permission.POST_NOTIFICATIONS",
            "android.permission.RECEIVE_BOOT_COMPLETED",
            "android.permission.WAKE_LOCK",
        )
    }
}
