package io.github.volt997.healthcenter.data.automaticbackup

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.ZoneId
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class AutomaticBackupFilesTest {
    @Test
    fun namesUseTheAutomaticPrefixAndLocalTimestamp() {
        val name = AutomaticBackupFiles.name(
            Instant.parse("2026-12-05T19:30:12Z"),
            ZoneId.of("UTC"),
        )

        assertThat(name).isEqualTo("health-center-auto-2026-12-05-193012-000.hcb")
        assertThat(AutomaticBackupFiles.isAutomatic(name)).isTrue()
    }

    @Test
    fun manualAndTemporaryFilesAreNotAutomatic() {
        assertThat(AutomaticBackupFiles.isAutomatic("manual-backup.hcb")).isFalse()
        assertThat(AutomaticBackupFiles.isAutomatic("health-center-auto-2026-12-05-193012-000.hcb.part"))
            .isFalse()
    }

    @Test
    fun retentionKeepsSevenNewestAutomaticFilesAndIgnoresManualOnes() {
        val files = (1..9).map { day ->
            AutomaticBackupFile(
                uri = Uri.parse("content://test/$day"),
                name = "health-center-auto-2026-12-0$day-120000.hcb",
                lastModified = day.toLong(),
            )
        } + AutomaticBackupFile(Uri.parse("content://manual"), "health-center-manual.hcb", 0)

        val expired = AutomaticBackupFiles.expired(files)

        assertThat(expired.map { it.name }).containsExactly(
            "health-center-auto-2026-12-01-120000.hcb",
            "health-center-auto-2026-12-02-120000.hcb",
        )
    }
}
