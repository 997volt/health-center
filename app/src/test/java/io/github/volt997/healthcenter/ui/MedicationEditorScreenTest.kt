package io.github.volt997.healthcenter.ui

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.domain.MAX_MEDICATION_NAME_LENGTH
import io.github.volt997.healthcenter.domain.Medication
import io.github.volt997.healthcenter.ui.components.TestTags
import io.github.volt997.healthcenter.ui.medications.MedicationEditorScreen
import io.github.volt997.healthcenter.ui.theme.HealthCenterTheme
import java.time.Instant
import java.util.Locale
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MedicationEditorScreenTest {
    private val originalLocale: Locale = Locale.getDefault()

    @Before
    fun pinDisplayLocale() {
        Locale.setDefault(Locale.US)
    }

    @After
    fun restoreDisplayLocale() {
        Locale.setDefault(originalLocale)
    }

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val initialMedication = Medication(
        id = 11L,
        name = "Metformin",
        dosage = "500 mg",
        frequency = "Twice daily",
        createdAt = Instant.parse("2026-01-01T00:00:00Z"),
    )

    private fun editor(
        initial: Medication? = null,
        isSaving: Boolean = false,
        saveError: String? = null,
        onBack: () -> Unit = {},
        onSave: (Medication) -> Unit = {},
        onDelete: (Medication) -> Unit = {},
    ) {
        compose.setContent {
            HealthCenterTheme {
                MedicationEditorScreen(
                    initial = initial,
                    isSaving = isSaving,
                    saveError = saveError,
                    onBack = onBack,
                    onSave = onSave,
                    onDelete = onDelete,
                )
            }
        }
    }

    @Test
    fun savingANewMedicationTrimsAndKeepsOptionalFieldsEmpty() {
        var saved: Medication? = null
        editor(onSave = { saved = it })

        compose.onNodeWithTag(TestTags.MEDS_EDITOR_NAME).performTextInput("  Metformin  ")
        compose.onNodeWithTag(TestTags.MEDS_EDITOR_FREQUENCY).performTextInput("  twice daily  ")
        compose.onNodeWithTag(TestTags.EDITOR_SAVE).performClick()

        assertThat(saved?.id).isEqualTo(0L)
        assertThat(saved?.name).isEqualTo("Metformin")
        assertThat(saved?.frequency).isEqualTo("twice daily")
        assertThat(saved?.dosage).isNull()
    }

    @Test
    fun anEmptyFormShowsTheRequiredFields() {
        var saved: Medication? = null
        editor(onSave = { saved = it })

        compose.onNodeWithTag(TestTags.EDITOR_SAVE).performClick()

        compose.onNodeWithText(context.getString(R.string.medication_error_name_required))
            .assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.medication_error_frequency_required))
            .assertIsDisplayed()
        assertThat(saved).isNull()
    }

    @Test
    fun closingADirtyFormAsksBeforeDiscarding() {
        var backed = false
        editor(onBack = { backed = true })

        compose.onNodeWithTag(TestTags.MEDS_EDITOR_NAME).performTextInput("Metformin")
        compose.onNodeWithContentDescription(context.getString(R.string.nav_back)).performClick()

        compose.onNodeWithText(context.getString(R.string.editor_discard_title))
            .assertIsDisplayed()
        assertThat(backed).isFalse()

        compose.onNodeWithText(context.getString(R.string.editor_discard_confirm)).performClick()

        assertThat(backed).isTrue()
    }

    @Test
    fun aRestoredOverlongNameIsRejectedWithTheLengthError() {
        var saved: Medication? = null
        editor(
            initial = initialMedication.copy(name = "n".repeat(MAX_MEDICATION_NAME_LENGTH + 1)),
            onSave = { saved = it },
        )

        compose.onNodeWithTag(TestTags.EDITOR_SAVE).performClick()

        compose.onNodeWithText(
            context.getString(R.string.medication_error_name_too_long),
        ).assertIsDisplayed()
        assertThat(saved).isNull()
    }

    @Test
    fun aSaveInFlightDisablesTheForm() {
        editor(initial = initialMedication, isSaving = true)

        compose.onNodeWithTag(TestTags.MEDS_EDITOR_NAME).assertIsNotEnabled()
        compose.onNodeWithTag(TestTags.EDITOR_SAVE).assertIsNotEnabled()
        compose.onNodeWithTag(TestTags.MEDS_EDITOR_DELETE).assertIsNotEnabled()
    }

    @Test
    fun aSaveFailureIsReportedInTheSaveBar() {
        editor(saveError = "Could not save the medication")

        compose.onNodeWithText("Could not save the medication").assertIsDisplayed()
    }

    @Test
    fun deleteConfirmationPassesTheMedication() {
        var deleted: Medication? = null
        editor(initial = initialMedication, onDelete = { deleted = it })

        compose.onNodeWithTag(TestTags.MEDS_EDITOR_DELETE).performClick()
        compose.onNodeWithText(context.getString(R.string.medication_delete_title))
            .assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.action_delete)).performClick()

        assertThat(deleted).isEqualTo(initialMedication)
    }
}
