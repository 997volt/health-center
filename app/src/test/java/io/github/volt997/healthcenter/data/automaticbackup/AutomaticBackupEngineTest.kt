package io.github.volt997.healthcenter.data.automaticbackup

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.domain.BackupContainer
import io.github.volt997.healthcenter.domain.BackupManifest
import io.github.volt997.healthcenter.domain.BackupPayload
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class AutomaticBackupEngineTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = AutomaticBackupPreferences(context)
    private val now = Instant.parse("2026-12-05T19:30:12Z")
    private val clock = Clock.fixed(now, ZoneId.of("UTC"))

    @Before
    fun reset() {
        preferences.setEnabled(false)
        preferences.setFolder("content://tree/backups", "Backups")
        preferences.resetFailures()
    }

    @Test
    fun successWritesAnEncryptedBackupAndClearsPriorFailures() = runBlocking {
        preferences.setEnabled(true)
        preferences.recordFailure(Instant.ofEpochMilli(1), "old")
        val folder = FakeFolder()
        val source = FakeSource()
        val notifier = FakeNotifier()
        val scheduler = FakeScheduler()

        val result = engine(folder, source, notifier, scheduler).run()

        assertThat(result).isEqualTo(AutomaticBackupResult.SUCCESS)
        assertThat(folder.files.map { it.name })
            .containsExactly("health-center-auto-2026-12-05-193012-000.hcb")
        assertThat(folder.contents.values.single()).isNotEmpty()
        assertThat(preferences.state().lastSuccessAt).isEqualTo(now)
        assertThat(preferences.state().failureCount).isEqualTo(0)
        assertThat(notifier.cancelled).isTrue()
        assertThat(scheduler.cancelled).isFalse()
    }

    @Test
    fun disabledBackupsAreSkippedUnlessForced() = runBlocking {
        val folder = FakeFolder()
        val source = FakeSource()

        assertThat(engine(folder, source).run()).isEqualTo(AutomaticBackupResult.SKIPPED)
        assertThat(folder.files).isEmpty()

        assertThat(engine(folder, source).run(force = true))
            .isEqualTo(AutomaticBackupResult.SUCCESS)
        assertThat(folder.files).hasSize(1)
    }

    @Test
    fun retriesWithinOneDayDoNotAccelerateDisabling() = runBlocking {
        preferences.setEnabled(true)
        val notifier = FakeNotifier()
        val failing = FakeSource(fail = true)
        val engine = engine(FakeFolder(), failing, notifier, FakeScheduler(), clock)

        repeat(3) { assertThat(engine.run()).isEqualTo(AutomaticBackupResult.RETRY) }

        assertThat(preferences.state().failureCount).isEqualTo(1)
        assertThat(preferences.state().enabled).isTrue()
        assertThat(notifier.messages).isEmpty()
    }

    @Test
    fun failuresOnSeparateDaysNotifyThenDisableAutomaticBackup() = runBlocking {
        preferences.setEnabled(true)
        val notifier = FakeNotifier()
        val scheduler = FakeScheduler()
        val failing = FakeSource(fail = true)
        val day1 = clockAt("2026-12-01T12:00:00Z")
        val day2 = clockAt("2026-12-02T12:00:00Z")
        val day3 = clockAt("2026-12-03T12:00:00Z")

        assertThat(engine(FakeFolder(), failing, notifier, scheduler, day1).run())
            .isEqualTo(AutomaticBackupResult.RETRY)
        assertThat(notifier.messages).isEmpty()
        assertThat(engine(FakeFolder(), failing, notifier, scheduler, day2).run())
            .isEqualTo(AutomaticBackupResult.RETRY)
        assertThat(notifier.messages).hasSize(1)
        assertThat(engine(FakeFolder(), failing, notifier, scheduler, day3).run())
            .isEqualTo(AutomaticBackupResult.PERMANENT_FAILURE)

        assertThat(preferences.state().enabled).isFalse()
        assertThat(scheduler.cancelled).isTrue()
        assertThat(preferences.state().failureCount).isEqualTo(3)
    }

    @Test
    fun aCorruptWrittenBackupIsRejectedBeforeRetention(): Unit = runBlocking {
        preferences.setEnabled(true)
        val folder = FakeFolder(corruptRead = true).apply {
            add("health-center-auto-2026-11-01-120000.hcb")
        }

        val result = engine(folder, FakeSource()).run()

        assertThat(result).isEqualTo(AutomaticBackupResult.RETRY)
        assertThat(folder.files.map { it.name })
            .containsExactly("health-center-auto-2026-11-01-120000.hcb")
    }

    @Test
    fun aMissingPassphraseNeverWrites() = runBlocking {
        preferences.setEnabled(true)
        val folder = FakeFolder()

        val result = AutomaticBackupEngine(
            context = context,
            preferences = preferences,
            passphrases = { null },
            folders = { folder },
            source = FakeSource(),
            notifier = FakeNotifier(),
            scheduler = FakeScheduler(),
            clock = clock,
        ).run()

        assertThat(result).isEqualTo(AutomaticBackupResult.PERMANENT_FAILURE)
        assertThat(folder.files).isEmpty()
        assertThat(preferences.state().enabled).isFalse()
    }

    @Test
    fun retentionRemovesOnlyTheOldestAutomaticFiles() = runBlocking {
        preferences.setEnabled(true)
        val folder = FakeFolder().apply {
            (1..9).forEach { day ->
                add("health-center-auto-2026-11-0$day-120000.hcb")
            }
            add("health-center-manual.hcb")
        }

        val result = engine(folder, FakeSource()).run()

        assertThat(result).isEqualTo(AutomaticBackupResult.SUCCESS)
        assertThat(folder.files.count { AutomaticBackupFiles.isAutomatic(it.name) }).isEqualTo(7)
        assertThat(folder.files.map { it.name }).contains("health-center-manual.hcb")
    }

    private fun engine(
        folder: FakeFolder,
        source: FakeSource,
        notifier: FakeNotifier = FakeNotifier(),
        scheduler: FakeScheduler = FakeScheduler(),
        clock: Clock = this.clock,
    ) = AutomaticBackupEngine(
        context = context,
        preferences = preferences,
        passphrases = { "a long backup passphrase".toCharArray() },
        folders = { folder },
        source = source,
        notifier = notifier,
        scheduler = scheduler,
        clock = clock,
    )

    private fun clockAt(instant: String): Clock =
        Clock.fixed(Instant.parse(instant), ZoneId.of("UTC"))

    private class FakeSource(private val fail: Boolean = false) : AutomaticBackupSource {
        override suspend fun write(output: OutputStream, passphrase: CharArray) {
            if (fail) throw IllegalStateException("boom")
            BackupContainer.write(
                output = output,
                payload = BackupPayload(
                    manifest = BackupManifest(
                        format = BackupContainer.FORMAT_VERSION,
                        appVersion = "test",
                        databaseVersion = 4,
                        createdAt = Instant.ofEpochSecond(1),
                        readings = 0,
                        medications = 0,
                        doses = 0,
                        archivedMedications = 0,
                    ),
                    readingsCsv = "",
                    medicationsCsv = "",
                ),
                passphrase = passphrase,
            )
        }
    }

    private class FakeFolder(private val corruptRead: Boolean = false) : AutomaticBackupFolder {
        val files = mutableListOf<AutomaticBackupFile>()
        val contents = mutableMapOf<String, ByteArray>()
        override val displayName: String = "Backups"

        override fun write(name: String, bytes: ByteArray): Uri {
            add(name)
            contents[name] = bytes
            return Uri.parse("content://test/$name")
        }

        override fun read(uri: Uri): ByteArray {
            if (corruptRead) return byteArrayOf(1)
            return contents[uri.toString().removePrefix("content://test/")]
                ?: throw IllegalStateException("missing test backup")
        }

        override fun listAutomaticBackups(): List<AutomaticBackupFile> = files.toList()

        override fun delete(file: AutomaticBackupFile) {
            files.removeAll { it.uri == file.uri }
        }

        fun add(name: String) {
            files += AutomaticBackupFile(Uri.parse("content://test/$name"), name, 0L)
        }
    }

    private class FakeNotifier : AutomaticBackupFailureNotifier {
        val messages = mutableListOf<String>()
        var cancelled = false
        override fun notifyFailure(message: String) {
            messages += message
        }

        override fun cancel() {
            cancelled = true
        }
    }

    private class FakeScheduler : AutomaticBackupScheduling {
        var periodic = false
        var cancelled = false
        var immediate = false
        override fun schedulePeriodic() { periodic = true }
        override fun cancelAll() { cancelled = true }
        override fun runNow() { immediate = true }
    }
}
