package io.github.volt997.healthcenter.ui

import android.Manifest
import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.data.DaySummarySettings
import io.github.volt997.healthcenter.domain.AppLanguage
import io.github.volt997.healthcenter.domain.HealthReading
import io.github.volt997.healthcenter.domain.MetricType
import io.github.volt997.healthcenter.ui.components.TestTags
import io.github.volt997.healthcenter.ui.settings.SettingsScreen
import io.github.volt997.healthcenter.ui.theme.HealthCenterTheme
import java.time.Instant
import java.time.LocalTime
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun grantNotificationPermission() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>())
            .grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun screening(
        state: HealthUiState = HealthUiState(isLoading = false),
        onLanguage: (AppLanguage) -> Unit = {},
        onDeleteAll: () -> Unit = {},
        medicationCount: Int = 0,
        onExportBackup: (Uri, CharArray?) -> Unit = { _, _ -> },
        onImportBackup: (Uri, CharArray?) -> Unit = { _, _ -> },
        automaticBackup: AutomaticBackupUiState = AutomaticBackupUiState(),
        onAutomaticBackupEnabled: (Boolean) -> Unit = {},
        onAutomaticBackupNow: () -> Unit = {},
        daySummary: DaySummarySettings = DaySummarySettings(),
        onDaySummaryEnabled: (Boolean) -> Unit = {},
        onDaySummaryTime: (LocalTime) -> Unit = {},
    ) {
        compose.setContent {
            HealthCenterTheme {
                SettingsScreen(
                    state = state,
                    onLanguage = onLanguage,
                    onGlucoseUnit = {},
                    onWeightUnit = {},
                    onExportBackup = onExportBackup,
                    onImportBackup = onImportBackup,
                    automaticBackup = automaticBackup,
                    onAutomaticBackupFolder = { _, _ -> },
                    onAutomaticBackupPassphrase = { _ -> true },
                    onAutomaticBackupEnabled = onAutomaticBackupEnabled,
                    onAutomaticBackupNow = onAutomaticBackupNow,
                    onDeleteAll = onDeleteAll,
                    medicationCount = medicationCount,
                    daySummary = daySummary,
                    onDaySummaryEnabled = onDaySummaryEnabled,
                    onDaySummaryTime = onDaySummaryTime,
                )
            }
        }
    }

    private val reading = HealthReading(
        id = 1,
        metric = MetricType.WEIGHT,
        recordedAt = Instant.parse("2026-05-24T08:00:00Z"),
        weightKg = 72.4,
    )

    @Test
    fun automaticBackupCannotBeEnabledUntilAFolderAndPassphraseExist() {
        screening()

        compose.onNodeWithTag(TestTags.SETTINGS_LIST)
            .performScrollToNode(hasTestTag(TestTags.SETTINGS_AUTOMATIC_BACKUP_TOGGLE))
        compose.onNodeWithTag(TestTags.SETTINGS_AUTOMATIC_BACKUP_TOGGLE)
            .assertIsNotEnabled()
        compose.onNodeWithText(
            context.getString(R.string.settings_automatic_backup_prerequisites),
        ).assertIsDisplayed()
    }

    @Test
    fun automaticBackupCanBeEnabledAndBackedUpImmediatelyWhenConfigured() {
        var enabled: Boolean? = null
        var backedUp = false
        screening(
            automaticBackup = AutomaticBackupUiState(
                folderName = "Backups",
                hasFolder = true,
                hasPassphrase = true,
            ),
            onAutomaticBackupEnabled = { enabled = it },
            onAutomaticBackupNow = { backedUp = true },
        )

        compose.onNodeWithTag(TestTags.SETTINGS_LIST)
            .performScrollToNode(hasTestTag(TestTags.SETTINGS_AUTOMATIC_BACKUP_TOGGLE))
        compose.onNodeWithTag(TestTags.SETTINGS_AUTOMATIC_BACKUP_TOGGLE)
            .assertIsEnabled()
            .performClick()
        assertThat(enabled).isTrue()

        compose.onNodeWithTag(TestTags.SETTINGS_LIST)
            .performScrollToNode(hasTestTag(TestTags.SETTINGS_AUTOMATIC_NOW))
        compose.onNodeWithTag(TestTags.SETTINGS_AUTOMATIC_NOW).performClick()
        assertThat(backedUp).isTrue()
    }

    @Test
    fun automaticBackupSaysWhenFailureNotificationsAreOff() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>())
            .denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        screening(
            automaticBackup = AutomaticBackupUiState(
                enabled = true,
                folderName = "Backups",
                hasFolder = true,
                hasPassphrase = true,
            ),
        )

        compose.onNodeWithTag(TestTags.SETTINGS_LIST)
            .performScrollToNode(hasTestTag(TestTags.SETTINGS_AUTOMATIC_BACKUP_TOGGLE))
        compose.onNodeWithText(
            context.getString(R.string.settings_automatic_backup_notifications_off),
        ).assertIsDisplayed()
    }

    @Test
    fun choosingPolishReportsTheSelection() {
        var chosen: AppLanguage? = null
        screening(onLanguage = { chosen = it })

        compose.onNodeWithTag(TestTags.SETTINGS_LANGUAGE_PREFIX + AppLanguage.POLISH.name)
            .performClick()

        assertThat(chosen).isEqualTo(AppLanguage.POLISH)
    }

    @Test
    fun theOnlyBackupActionsAreWholeDataExportAndImport() {
        screening(state = HealthUiState(isLoading = false, readings = listOf(reading)))

        compose.onNodeWithTag(TestTags.SETTINGS_LIST)
            .performScrollToNode(hasTestTag(TestTags.SETTINGS_EXPORT))
        compose.onNodeWithTag(TestTags.SETTINGS_EXPORT).assertIsDisplayed()
        compose.onNodeWithTag(TestTags.SETTINGS_LIST)
            .performScrollToNode(hasTestTag(TestTags.SETTINGS_IMPORT))
        compose.onNodeWithTag(TestTags.SETTINGS_IMPORT).assertIsDisplayed()
        compose.onNodeWithText("Export medications").assertDoesNotExist()
        compose.onNodeWithText("Import medications").assertDoesNotExist()
    }

    @Test
    fun exportIsProtectedByDefaultAndCanBeTurnedOff() {
        screening(state = HealthUiState(isLoading = false, readings = listOf(reading)))

        compose.onNodeWithTag(TestTags.SETTINGS_LIST)
            .performScrollToNode(hasTestTag(TestTags.SETTINGS_EXPORT))
        compose.onNodeWithTag(TestTags.SETTINGS_EXPORT).performClick()

        compose.onNodeWithText(context.getString(R.string.settings_export_dialog_title))
            .assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.settings_export_protect)).performClick()
        compose.onNodeWithText(context.getString(R.string.settings_export_unprotected_warning))
            .assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.settings_export_unprotected_confirm))
            .assertIsDisplayed()
    }

    @Test
    fun exportingSaysWhenThereIsNothingToExport() {
        screening()

        compose.onNodeWithTag(TestTags.SETTINGS_LIST)
            .performScrollToNode(hasTestTag(TestTags.SETTINGS_EXPORT))
        compose.onNodeWithText(context.getString(R.string.settings_export_data_empty))
            .assertIsDisplayed()
    }

    @Test
    fun deletingEverythingRequiresConfirmation() {
        var deleted = false
        screening(
            state = HealthUiState(isLoading = false, readings = listOf(reading)),
            onDeleteAll = { deleted = true },
        )

        compose.onNodeWithTag(TestTags.SETTINGS_LIST)
            .performScrollToNode(hasTestTag(TestTags.SETTINGS_CLEAR))
        compose.onNodeWithTag(TestTags.SETTINGS_CLEAR).performClick()
        compose.onNodeWithText(context.getString(R.string.settings_delete_dialog_title)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.settings_delete_confirm)).performClick()

        assertThat(deleted).isTrue()
    }

    @Test
    fun theDaySummaryIsOffByDefaultAndCanBeEnabled() {
        var enabled: Boolean? = null
        screening(onDaySummaryEnabled = { enabled = it })

        compose.onNodeWithTag(TestTags.SETTINGS_LIST)
            .performScrollToNode(hasTestTag(TestTags.SETTINGS_DAY_SUMMARY_TOGGLE))
        compose.onNodeWithTag(TestTags.SETTINGS_DAY_SUMMARY_TOGGLE)
            .assertIsDisplayed()
            .performClick()

        assertThat(enabled).isTrue()
    }

    @Test
    fun theDaySummarySwitchHasAnAccessibleLabel() {
        screening()

        compose.onNodeWithTag(TestTags.SETTINGS_LIST)
            .performScrollToNode(hasTestTag(TestTags.SETTINGS_DAY_SUMMARY_TOGGLE))
        compose.onNodeWithTag(TestTags.SETTINGS_DAY_SUMMARY_TOGGLE)
            .assertContentDescriptionEquals(context.getString(R.string.settings_day_summary))
    }

    @Test
    fun theDaySummaryTimeOpensAPickerAndReportsTheChoice() {
        var chosen: LocalTime? = null
        screening(
            daySummary = DaySummarySettings(enabled = true, time = LocalTime.of(22, 0)),
            onDaySummaryTime = { chosen = it },
        )

        compose.onNodeWithTag(TestTags.SETTINGS_LIST)
            .performScrollToNode(hasTestTag(TestTags.SETTINGS_DAY_SUMMARY_TIME))
        compose.onNodeWithTag(TestTags.SETTINGS_DAY_SUMMARY_TIME).performClick()
        compose.onNodeWithText(context.getString(R.string.action_save)).performClick()

        assertThat(chosen).isEqualTo(LocalTime.of(22, 0))
    }

    @Test
    fun theDaySummarySaysWhenNotificationsAreOff() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>())
            .denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        screening(daySummary = DaySummarySettings(enabled = true))

        compose.onNodeWithTag(TestTags.SETTINGS_LIST)
            .performScrollToNode(hasTestTag(TestTags.SETTINGS_DAY_SUMMARY_NOTIFICATIONS))
        compose.onNodeWithText(context.getString(R.string.settings_day_summary_notifications_off))
            .assertIsDisplayed()
        compose.onNodeWithTag(TestTags.SETTINGS_DAY_SUMMARY_NOTIFICATIONS)
            .assertIsDisplayed()
    }

    @Test
    fun loadingStateHidesTheCounts() {
        screening(state = HealthUiState(isLoading = true))

        compose.onNodeWithText(context.getString(R.string.loading_readings)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.settings_delete_all_empty)).assertDoesNotExist()
    }
}
