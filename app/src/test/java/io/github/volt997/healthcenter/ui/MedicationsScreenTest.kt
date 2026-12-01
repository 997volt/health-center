package io.github.volt997.healthcenter.ui

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.domain.Medication
import io.github.volt997.healthcenter.ui.components.TestTags
import io.github.volt997.healthcenter.ui.format.LocalNow
import io.github.volt997.healthcenter.ui.medications.MedicationsScreen
import io.github.volt997.healthcenter.ui.theme.HealthCenterTheme
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MedicationsScreenTest {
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
    private val now = Instant.parse("2026-05-24T08:00:00Z")
    private val todayEpochDay = now.atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
    private val medication = Medication(
        id = 7L,
        name = "Metformin",
        dosage = "500 mg",
        frequency = "Twice daily",
        createdAt = Instant.parse("2026-01-01T00:00:00Z"),
    )

    private fun content(
        state: MedicationsUiState,
        pending: Set<Long> = emptySet(),
        onAdd: () -> Unit = {},
        onEdit: (Medication) -> Unit = {},
        onToggle: (Long) -> Unit = {},
    ) {
        compose.setContent {
            HealthCenterTheme {
                CompositionLocalProvider(LocalNow provides now) {
                    MedicationsScreen(
                        state = state,
                        pendingMedicationIds = pending,
                        onAdd = onAdd,
                        onEdit = onEdit,
                        onToggleTaken = onToggle,
                    )
                }
            }
        }
    }

    @Test
    fun emptyStateOffersAddingTheFirstMedication() {
        var added = false
        content(
            state = MedicationsUiState(isLoading = false),
            onAdd = { added = true },
        )

        compose.onNodeWithText(context.getString(R.string.medications_empty_title))
            .assertIsDisplayed()
        compose.onNodeWithTag(TestTags.MEDS_EMPTY_ADD).performClick()

        assertThat(added).isTrue()
    }

    @Test
    fun takenMedicationShowsTheDailyStateAndTogglesOff() {
        var toggled: Long? = null
        content(
            state = MedicationsUiState(
                isLoading = false,
                medications = listOf(
                    MedicationUiItem(
                        medication = medication,
                        takenDays = setOf(todayEpochDay),
                    ),
                ),
            ),
            onToggle = { toggled = it },
        )

        compose.onNodeWithText(context.getString(R.string.medication_taken_today))
            .assertIsDisplayed()
        compose.onNodeWithText(
            context.resources.getQuantityString(R.plurals.medications_summary, 1, 1, 1),
        ).assertIsDisplayed()
        compose.onNodeWithTag(TestTags.MEDS_TAKEN_PREFIX + medication.id).performClick()

        assertThat(toggled).isEqualTo(medication.id)
    }

    @Test
    fun untakenMedicationOffersMarkingItTaken() {
        var toggled: Long? = null
        content(
            state = MedicationsUiState(
                isLoading = false,
                medications = listOf(
                    MedicationUiItem(medication = medication, takenDays = emptySet()),
                ),
            ),
            onToggle = { toggled = it },
        )

        compose.onNodeWithText(context.getString(R.string.medication_mark_taken))
            .assertIsDisplayed()
        compose.onNodeWithTag(TestTags.MEDS_TAKEN_PREFIX + medication.id).performClick()

        assertThat(toggled).isEqualTo(medication.id)
    }

    @Test
    fun theStripDescribesHowManyDaysWereMarked() {
        content(
            state = MedicationsUiState(
                isLoading = false,
                medications = listOf(
                    MedicationUiItem(
                        medication = medication,
                        takenDays = setOf(todayEpochDay),
                    ),
                ),
            ),
        )

        compose.onNodeWithContentDescription(
            context.resources.getQuantityString(
                R.plurals.medications_strip_description,
                1,
                1,
            ),
        ).assertIsDisplayed()
    }

    @Test
    fun notesAreShownOnTheCard() {
        content(
            state = MedicationsUiState(
                isLoading = false,
                medications = listOf(
                    MedicationUiItem(
                        medication = medication.copy(notes = "Take with breakfast"),
                        takenDays = emptySet(),
                    ),
                ),
            ),
        )

        compose.onNodeWithText("Take with breakfast").assertIsDisplayed()
    }

    @Test
    fun aPendingWriteDisablesTheDailyChip() {
        content(
            state = MedicationsUiState(
                isLoading = false,
                medications = listOf(
                    MedicationUiItem(medication = medication, takenDays = emptySet()),
                ),
            ),
            pending = setOf(medication.id),
        )

        compose.onNodeWithTag(TestTags.MEDS_TAKEN_PREFIX + medication.id).assertIsNotEnabled()
    }

    @Test
    fun editActionPassesTheMedication() {
        var edited: Medication? = null
        content(
            state = MedicationsUiState(
                isLoading = false,
                medications = listOf(
                    MedicationUiItem(medication = medication, takenDays = emptySet()),
                ),
            ),
            onEdit = { edited = it },
        )

        compose.onNodeWithTag(TestTags.MEDS_EDIT_PREFIX + medication.id).performClick()

        assertThat(edited).isEqualTo(medication)
    }
}
