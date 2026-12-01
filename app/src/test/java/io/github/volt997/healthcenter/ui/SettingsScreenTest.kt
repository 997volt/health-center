package io.github.volt997.healthcenter.ui

import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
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
import io.github.volt997.healthcenter.domain.AppLanguage
import io.github.volt997.healthcenter.domain.HealthReading
import io.github.volt997.healthcenter.domain.MetricType
import io.github.volt997.healthcenter.ui.components.TestTags
import io.github.volt997.healthcenter.ui.settings.SettingsScreen
import io.github.volt997.healthcenter.ui.theme.HealthCenterTheme
import java.time.Instant
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun screening(
        state: HealthUiState = HealthUiState(isLoading = false),
        onLanguage: (AppLanguage) -> Unit = {},
        onDeleteAll: () -> Unit = {},
        medicationCount: Int = 0,
        onExportMedications: (Uri) -> Unit = {},
        onImportMedications: (Uri) -> Unit = {},
        onDeleteAllMedications: () -> Unit = {},
    ) {
        compose.setContent {
            HealthCenterTheme {
                SettingsScreen(
                    state = state,
                    onLanguage = onLanguage,
                    onGlucoseUnit = {},
                    onWeightUnit = {},
                    onExport = {},
                    onImport = {},
                    onDeleteAll = onDeleteAll,
                    medicationCount = medicationCount,
                    onExportMedications = onExportMedications,
                    onImportMedications = onImportMedications,
                    onDeleteAllMedications = onDeleteAllMedications,
                )
            }
        }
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
    fun importingAsksForConfirmationFirst() {
        screening()

        compose.onNodeWithTag(TestTags.SETTINGS_LIST)
            .performScrollToNode(hasTestTag(TestTags.SETTINGS_IMPORT))
        compose.onNodeWithTag(TestTags.SETTINGS_IMPORT).performClick()

        compose.onNodeWithText(context.getString(R.string.settings_import_confirm_title)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.settings_import_confirm)).assertIsDisplayed()
    }

    @Test
    fun exportingSaysWhenThereIsNothingToExport() {
        screening()

        compose.onNodeWithTag(TestTags.SETTINGS_LIST)
            .performScrollToNode(hasTestTag(TestTags.SETTINGS_EXPORT))
        compose.onNodeWithText(context.getString(R.string.settings_export_empty)).assertIsDisplayed()
    }

    @Test
    fun deletingEverythingRequiresConfirmation() {
        var deleted = false
        val reading = HealthReading(
            id = 1,
            metric = MetricType.WEIGHT,
            recordedAt = Instant.parse("2026-05-24T08:00:00Z"),
            weightKg = 72.4,
        )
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
    fun importingMedicationsAsksForConfirmationFirst() {
        screening(medicationCount = 1)

        compose.onNodeWithTag(TestTags.SETTINGS_LIST)
            .performScrollToNode(hasTestTag(TestTags.SETTINGS_IMPORT_MEDICATIONS))
        compose.onNodeWithTag(TestTags.SETTINGS_IMPORT_MEDICATIONS).performClick()

        compose.onNodeWithText(
            context.getString(R.string.settings_import_medications_confirm_title),
        ).assertIsDisplayed()
    }

    @Test
    fun exportingMedicationsSaysWhenThereAreNone() {
        screening(medicationCount = 0)

        compose.onNodeWithTag(TestTags.SETTINGS_LIST)
            .performScrollToNode(hasTestTag(TestTags.SETTINGS_EXPORT_MEDICATIONS))
        compose.onNodeWithText(
            context.getString(R.string.settings_export_medications_empty),
        ).assertIsDisplayed()
    }

    @Test
    fun deletingAllMedicationsRequiresConfirmation() {
        var deleted = false
        screening(
            medicationCount = 2,
            onDeleteAllMedications = { deleted = true },
        )

        compose.onNodeWithTag(TestTags.SETTINGS_LIST)
            .performScrollToNode(hasTestTag(TestTags.SETTINGS_CLEAR_MEDICATIONS))
        compose.onNodeWithTag(TestTags.SETTINGS_CLEAR_MEDICATIONS).performClick()
        compose.onNodeWithText(
            context.getString(R.string.settings_delete_medications_dialog_title),
        ).assertIsDisplayed()
        compose.onNodeWithText(
            context.getString(R.string.settings_delete_medications_confirm),
        ).performClick()

        assertThat(deleted).isTrue()
    }

    @Test
    fun deletingAllMedicationsIsDisabledWhenTheListIsEmpty() {
        screening(medicationCount = 0)

        compose.onNodeWithTag(TestTags.SETTINGS_LIST)
            .performScrollToNode(hasTestTag(TestTags.SETTINGS_CLEAR_MEDICATIONS))
        compose.onNodeWithText(
            context.getString(R.string.settings_delete_medications_empty),
        ).assertIsDisplayed()
    }

    @Test
    fun loadingStateHidesTheCounts() {
        screening(state = HealthUiState(isLoading = true))

        compose.onNodeWithText(context.getString(R.string.loading_readings)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.settings_delete_all_empty)).assertDoesNotExist()
    }
}
