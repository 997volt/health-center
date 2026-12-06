package io.github.volt997.healthcenter.data.automaticbackup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class AutomaticBackupSchedulerTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var workManager: WorkManager
    private lateinit var scheduler: AutomaticBackupScheduler

    @Before
    fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().build(),
        )
        workManager = WorkManager.getInstance(context)
        scheduler = AutomaticBackupScheduler(context)
    }

    @After
    fun tearDown() {
        workManager.cancelAllWork()
    }

    @Test
    fun ensureScheduledKeepsExistingWorkAndRecreatesOnlyWhenEnabled() {
        val prefs = AutomaticBackupPreferences(context)
        prefs.setEnabled(true)
        try {
            scheduler.schedulePeriodic()
            val first = workManager
                .getWorkInfosForUniqueWork(AutomaticBackupScheduler.PERIODIC_NAME)
                .get()
                .single()
            scheduler.ensurePeriodicIfEnabled()
            val second = workManager
                .getWorkInfosForUniqueWork(AutomaticBackupScheduler.PERIODIC_NAME)
                .get()
                .single()
            assertThat(second.id).isEqualTo(first.id)
        } finally {
            prefs.setEnabled(false)
        }
    }

    @Test
    fun periodicWorkIsUniqueAndHasNoNetworkOrChargingConstraint() {
        scheduler.schedulePeriodic()
        scheduler.schedulePeriodic()

        val infos = workManager
            .getWorkInfosForUniqueWork(AutomaticBackupScheduler.PERIODIC_NAME)
            .get()

        assertThat(infos).hasSize(1)
        assertThat(infos.single().state).isEqualTo(WorkInfo.State.ENQUEUED)
        assertThat(infos.single().constraints.requiredNetworkType)
            .isEqualTo(NetworkType.NOT_REQUIRED)
        assertThat(infos.single().constraints.requiresCharging()).isFalse()
    }

    @Test
    fun backUpNowEnqueuesAOneTimeRequestAndCancelClearsEverything() {
        scheduler.schedulePeriodic()
        scheduler.runNow()

        val infos = workManager
            .getWorkInfosForUniqueWork(AutomaticBackupScheduler.IMMEDIATE_NAME)
            .get()
        assertThat(infos).hasSize(1)

        scheduler.cancelAll()

        val periodic = workManager
            .getWorkInfosForUniqueWork(AutomaticBackupScheduler.PERIODIC_NAME)
            .get()
        val immediate = workManager
            .getWorkInfosForUniqueWork(AutomaticBackupScheduler.IMMEDIATE_NAME)
            .get()
        assertThat(periodic.none { it.state != WorkInfo.State.CANCELLED }).isTrue()
        assertThat(immediate.none { it.state != WorkInfo.State.CANCELLED }).isTrue()
    }
}
