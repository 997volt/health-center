package io.github.volt997.healthcenter.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.domain.FrequencyPeriod
import io.github.volt997.healthcenter.domain.Medication
import io.github.volt997.healthcenter.domain.MedicationIntake
import io.github.volt997.healthcenter.ui.components.TestTags
import io.github.volt997.healthcenter.ui.medications.MedicationHistoryScreen
import io.github.volt997.healthcenter.ui.theme.HealthCenterTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class MedicationHistoryScreenTest {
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
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val medication = Medication(
        id = 3L,
        name = "Amoxicillin",
        dosage = "500 mg",
        createdAt = Instant.parse("2026-11-01T00:00:00Z"),
        times = 2,
        period = FrequencyPeriod.DAILY,
        archivedAt = Instant.parse("2026-11-20T12:00:00Z"),
    )
    private val intakes = listOf(
        MedicationIntake(
            id = 1L,
            medicationId = medication.id,
            dueDate = LocalDate.of(2026, 11, 18).toEpochDay(),
            slotIndex = 0,
            takenAt = Instant.parse("2026-11-18T08:00:00Z"),
        ),
        MedicationIntake(
            id = 2L,
            medicationId = medication.id,
            dueDate = LocalDate.of(2026, 11, 18).toEpochDay(),
            slotIndex = 1,
            takenAt = Instant.parse("2026-11-18T20:00:00Z"),
        ),
    )

    private fun history(
        onBack: () -> Unit = {},
        onRestore: (() -> Unit)? = {},
        onChangeTime: ((MedicationIntake, Instant) -> Unit)? = null,
        onRemoveDose: ((MedicationIntake) -> Unit)? = null,
        intakes: List<MedicationIntake> = this.intakes,
    ) {
        compose.setContent {
            HealthCenterTheme {
                MedicationHistoryScreen(
                    medication = medication,
                    item = MedicationUiItem(
                        medication = medication,
                        intakesByDay = intakes.groupBy { it.dueDate },
                    ),
                    onBack = onBack,
                    onRestore = onRestore,
                    onChangeTime = onChangeTime,
                    onRemoveDose = onRemoveDose,
                )
            }
        }
    }

    @Test
    fun itListsEveryRecordedDose() {
        history()

        compose.onNodeWithText("2 doses recorded").assertIsDisplayed()
        val zone = ZoneId.systemDefault()
        val formatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
            .withLocale(Locale.US)
        compose.onNodeWithText(formatter.format(intakes[0].takenAt.atZone(zone)))
            .assertIsDisplayed()
        compose.onNodeWithText(formatter.format(intakes[1].takenAt.atZone(zone)))
            .assertIsDisplayed()
    }

    @Test
    fun restoreReportsTheMedication() {
        var restored = false
        history(onRestore = { restored = true })

        compose.onNodeWithTag(TestTags.MEDS_HISTORY_RESTORE).performClick()

        assertThat(restored).isTrue()
    }

    @Test
    fun anActiveHistoryOffersDoseActionsAndCanRemoveADose() {
        var removed: MedicationIntake? = null
        history(
            onRestore = null,
            onChangeTime = { _, _ -> },
            onRemoveDose = { removed = it },
        )

        compose.onNodeWithTag(TestTags.MEDS_HISTORY_RESTORE).assertDoesNotExist()
        compose.onNodeWithTag("${TestTags.MEDS_HISTORY_DOSE_MENU_PREFIX}${intakes[0].id}")
            .performClick()
        compose.onNodeWithText(
            compose.activity.getString(R.string.medication_history_delete_dose),
        ).performClick()
        compose.onNodeWithTag(TestTags.MEDS_HISTORY_DELETE_CONFIRM).performClick()

        assertThat(removed?.id).isEqualTo(intakes[0].id)
    }

    @Test
    fun anActiveHistoryCanChangeADoseTime() {
        var changed: Instant? = null
        history(
            onRestore = null,
            onChangeTime = { _, instant -> changed = instant },
            onRemoveDose = { },
        )

        compose.onNodeWithTag("${TestTags.MEDS_HISTORY_DOSE_MENU_PREFIX}${intakes[0].id}")
            .performClick()
        compose.onNodeWithText(
            compose.activity.getString(R.string.medication_change_time),
        ).performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.action_save)).performClick()

        assertThat(changed).isNotNull()
    }

    @Test
    fun aLateDoseShowsTheActualTakenDay() {
        val late = MedicationIntake(
            id = 3L,
            medicationId = medication.id,
            dueDate = LocalDate.of(2026, 11, 18).toEpochDay(),
            slotIndex = 0,
            takenAt = Instant.parse("2026-11-19T12:00:00Z"),
        )
        history(intakes = listOf(late))

        compose.onNodeWithText("Late · taken", substring = true).assertIsDisplayed()
    }

    @Test
    fun changingALateDosesTimeKeepsItsTakenDay() {
        var changed: Instant? = null
        val late = MedicationIntake(
            id = 4L,
            medicationId = medication.id,
            dueDate = LocalDate.of(2026, 11, 18).toEpochDay(),
            slotIndex = 0,
            takenAt = Instant.parse("2026-11-19T12:00:00Z"),
        )
        history(
            onRestore = null,
            onChangeTime = { _, instant -> changed = instant },
            onRemoveDose = { },
            intakes = listOf(late),
        )

        compose.onNodeWithTag("${TestTags.MEDS_HISTORY_DOSE_MENU_PREFIX}${late.id}").performClick()
        compose.onNodeWithText(
            compose.activity.getString(R.string.medication_change_time),
        ).performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.action_save)).performClick()

        val result = requireNotNull(changed)
        assertThat(result.atZone(ZoneId.systemDefault()).toLocalDate())
            .isEqualTo(late.takenAt.atZone(ZoneId.systemDefault()).toLocalDate())
        assertThat(result).isEqualTo(late.takenAt)
    }

    @Test
    fun systemBackClosesTheHistoryInsteadOfTheApp() {
        var backed = false
        history(onBack = { backed = true })

        compose.runOnUiThread {
            compose.activity.onBackPressedDispatcher.onBackPressed()
        }

        assertThat(backed).isTrue()
    }
}
