package io.github.volt997.healthcenter.ui

import android.Manifest
import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.domain.FrequencyPeriod
import io.github.volt997.healthcenter.domain.MAX_MEDICATION_NAME_LENGTH
import io.github.volt997.healthcenter.domain.Medication
import io.github.volt997.healthcenter.data.reminders.ReminderNotifications
import io.github.volt997.healthcenter.domain.MedicationSchedule
import io.github.volt997.healthcenter.ui.components.TestTags
import io.github.volt997.healthcenter.ui.medications.MedicationEditorScreen
import io.github.volt997.healthcenter.ui.theme.HealthCenterTheme
import java.time.Instant
import java.time.LocalTime
import java.util.Locale
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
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
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val initialMedication = Medication(
        id = 11L,
        name = "Metformin",
        dosage = "500 mg",
        createdAt = Instant.parse("2026-01-01T00:00:00Z"),
        times = 2,
    )

    private fun editor(
        initial: Medication? = null,
        isSaving: Boolean = false,
        saveError: String? = null,
        doseCount: Int = 0,
        onBack: () -> Unit = {},
        onSave: (Medication) -> Unit = {},
        onArchive: (Medication) -> Unit = {},
        onDelete: (Medication) -> Unit = {},
        onNotificationAvailabilityChanged: (Boolean) -> Unit = {},
    ) {
        compose.setContent {
            HealthCenterTheme {
                MedicationEditorScreen(
                    initial = initial,
                    isSaving = isSaving,
                    saveError = saveError,
                    doseCount = doseCount,
                    onBack = onBack,
                    onSave = onSave,
                    onArchive = onArchive,
                    onDelete = onDelete,
                    onNotificationAvailabilityChanged = onNotificationAvailabilityChanged,
                )
            }
        }
    }

    @Test
    fun savingANewMedicationKeepsTheDefaultSchedule() {
        var saved: Medication? = null
        editor(onSave = { saved = it })

        compose.onNodeWithTag(TestTags.MEDS_EDITOR_NAME).performTextInput("Metformin")
        compose.onNodeWithTag(TestTags.EDITOR_SAVE).performClick()

        assertThat(saved?.id).isEqualTo(0L)
        assertThat(saved?.name).isEqualTo("Metformin")
        assertThat(saved?.times).isEqualTo(1)
        assertThat(saved?.period).isEqualTo(FrequencyPeriod.DAILY)
        assertThat(saved?.days).isEmpty()
        assertThat(saved?.dosage).isNull()
    }

    @Test
    fun anEmptyNameIsRejected() {
        var saved: Medication? = null
        editor(onSave = { saved = it })

        compose.onNodeWithTag(TestTags.EDITOR_SAVE).performClick()

        compose.onNodeWithText(context.getString(R.string.medication_error_name_required))
            .assertIsDisplayed()
        assertThat(saved).isNull()
    }

    @Test
    fun clearingTheTimesShowsTheRequiredError() {
        editor()

        compose.onNodeWithTag(TestTags.MEDS_EDITOR_TIMES).performTextReplacement("")
        compose.onNodeWithTag(TestTags.EDITOR_SAVE).performClick()

        compose.onNodeWithText(context.getString(R.string.medication_error_times_required))
            .assertIsDisplayed()
    }

    @Test
    fun weeklyAutoAssignsTheDaysAndSavesThem() {
        var saved: Medication? = null
        editor(onSave = { saved = it })

        compose.onNodeWithTag(TestTags.MEDS_EDITOR_NAME).performTextInput("Metformin")
        compose.onNodeWithTag(TestTags.MEDS_EDITOR_TIMES).performTextReplacement("2")
        compose.onNodeWithTag(TestTags.MEDS_EDITOR_LIST).performScrollToNode(
            hasTestTag(TestTags.MEDS_EDITOR_PERIOD_PREFIX + FrequencyPeriod.WEEKLY.name),
        )
        compose.onNodeWithTag(TestTags.MEDS_EDITOR_PERIOD_PREFIX + FrequencyPeriod.WEEKLY.name)
            .performClick()
        compose.onNodeWithTag(TestTags.EDITOR_SAVE).performClick()

        assertThat(saved?.period).isEqualTo(FrequencyPeriod.WEEKLY)
        assertThat(saved?.times).isEqualTo(2)
        assertThat(saved?.days).isEqualTo(MedicationSchedule.defaultDays(FrequencyPeriod.WEEKLY, 2))
    }

    @Test
    fun enablingRemindersStoresOneTimePerDose() {
        var saved: Medication? = null
        editor(onSave = { saved = it })

        compose.onNodeWithTag(TestTags.MEDS_EDITOR_NAME).performTextInput("Metformin")
        compose.onNodeWithTag(TestTags.MEDS_EDITOR_TIMES).performTextReplacement("2")
        compose.onNodeWithTag(TestTags.MEDS_EDITOR_LIST).performScrollToNode(
            hasTestTag(TestTags.MEDS_EDITOR_REMINDERS_SWITCH),
        )
        compose.onNodeWithTag(TestTags.MEDS_EDITOR_REMINDERS_SWITCH).performClick()

        compose.onNodeWithTag(TestTags.MEDS_EDITOR_LIST).performScrollToNode(
            hasTestTag(TestTags.MEDS_EDITOR_REMINDER_TIME_PREFIX + 1),
        )
        compose.onNodeWithTag(TestTags.MEDS_EDITOR_REMINDER_TIME_PREFIX + 1)
            .assertIsDisplayed()
        compose.onNodeWithTag(TestTags.MEDS_EDITOR_REMINDER_TIME_PREFIX + 1).performClick()
        compose.onNodeWithText(context.getString(R.string.action_save)).performClick()

        compose.onNodeWithTag(TestTags.EDITOR_SAVE).performClick()

        assertThat(saved?.remindersEnabled).isTrue()
        assertThat(saved?.reminderTimes).hasSize(2)
        assertThat(saved?.reminderTimes?.distinct()).hasSize(2)
    }

    @Test
    fun missingNotificationPermissionIsShownWhenRemindersAreEnabled() {
        var availability: Boolean? = null
        editor(
            initial = initialMedication.copy(
                remindersEnabled = true,
                reminderTimes = listOf(LocalTime.of(8, 0), LocalTime.of(20, 0)),
            ),
            onNotificationAvailabilityChanged = { availability = it },
        )

        val warning = context.getString(R.string.medication_reminders_notifications_off)
        compose.onNodeWithTag(TestTags.MEDS_EDITOR_LIST)
            .performScrollToNode(hasText(warning))
        compose.onNodeWithText(warning).assertIsDisplayed()
        compose.onNodeWithTag(TestTags.MEDS_EDITOR_NOTIFICATION_SETTINGS)
            .assertIsDisplayed()
        assertThat(availability).isFalse()
    }

    @Test
    fun notificationAvailabilityUpdatesWhenPermissionChanges() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        ReminderNotifications.ensureChannel(application)
        shadowOf(application).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        var available: Boolean? = null
        editor(
            initial = initialMedication.copy(
                remindersEnabled = true,
                reminderTimes = listOf(LocalTime.of(8, 0), LocalTime.of(20, 0)),
            ),
            onNotificationAvailabilityChanged = { available = it },
        )
        compose.waitForIdle()
        assertThat(available).isFalse()

        shadowOf(application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()

        assertThat(available).isTrue()
    }

    @Test
    fun choosingAMonthlyDayUpdatesTheCount() {
        var saved: Medication? = null
        editor(onSave = { saved = it })

        compose.onNodeWithTag(TestTags.MEDS_EDITOR_NAME).performTextInput("Metformin")
        compose.onNodeWithTag(TestTags.MEDS_EDITOR_TIMES).performTextReplacement("2")
        compose.onNodeWithTag(TestTags.MEDS_EDITOR_LIST).performScrollToNode(
            hasTestTag(TestTags.MEDS_EDITOR_PERIOD_PREFIX + FrequencyPeriod.MONTHLY.name),
        )
        compose.onNodeWithTag(TestTags.MEDS_EDITOR_PERIOD_PREFIX + FrequencyPeriod.MONTHLY.name)
            .performClick()
        compose.onNodeWithTag(TestTags.MEDS_EDITOR_LIST)
            .performScrollToNode(hasTestTag(TestTags.MEDS_EDITOR_DAY_PREFIX + 2))
        compose.onNodeWithTag(TestTags.MEDS_EDITOR_DAY_PREFIX + 2).performClick()
        compose.onNodeWithTag(TestTags.EDITOR_SAVE).performClick()

        assertThat(saved?.period).isEqualTo(FrequencyPeriod.MONTHLY)
        assertThat(saved?.times).isEqualTo(3)
        assertThat(saved?.days).containsExactly(1, 2, 15).inOrder()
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
    fun aMedicationWithDosesIsArchivedNotDeleted() {
        var archived: Medication? = null
        editor(
            initial = initialMedication,
            doseCount = 4,
            onArchive = { archived = it },
        )

        compose.onNodeWithTag(TestTags.MEDS_EDITOR_DELETE).performClick()
        compose.onNodeWithText(context.getString(R.string.medication_archive_title))
            .assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.action_archive)).performClick()

        assertThat(archived).isEqualTo(initialMedication)
    }

    @Test
    fun aMedicationWithoutDosesCanBeDeleted() {
        var deleted: Medication? = null
        editor(initial = initialMedication, doseCount = 0, onDelete = { deleted = it })

        compose.onNodeWithTag(TestTags.MEDS_EDITOR_DELETE).performClick()
        compose.onNodeWithText(context.getString(R.string.medication_delete_title))
            .assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.action_delete)).performClick()

        assertThat(deleted).isEqualTo(initialMedication)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun thePeriodChipsStayVisibleOnANarrowPhone() {
        editor()

        compose.onNodeWithTag(TestTags.MEDS_EDITOR_LIST).performScrollToNode(
            hasTestTag(TestTags.MEDS_EDITOR_PERIOD_PREFIX + FrequencyPeriod.MONTHLY.name),
        )
        compose.onNodeWithTag(TestTags.MEDS_EDITOR_PERIOD_PREFIX + FrequencyPeriod.MONTHLY.name)
            .assertIsDisplayed()
    }

    @Test
    fun theDayCountErrorNamesTheRequestedNumberOfDays() {
        editor(
            initial = initialMedication.copy(
                times = 2,
                period = FrequencyPeriod.WEEKLY,
                days = listOf(1),
            ),
        )

        compose.onNodeWithTag(TestTags.EDITOR_SAVE).performClick()

        val message = context.resources.getQuantityString(R.plurals.medication_error_days, 2, 2)
        compose.onNodeWithTag(TestTags.MEDS_EDITOR_LIST)
            .performScrollToNode(hasText(message))
        compose.onNodeWithText(message).assertIsDisplayed()
    }

    @Test
    fun archivingADirtyFormWarnsThatEditsAreLost() {
        editor(initial = initialMedication, doseCount = 4)

        compose.onNodeWithTag(TestTags.MEDS_EDITOR_NAME).performTextInput(" SR")
        compose.onNodeWithTag(TestTags.MEDS_EDITOR_DELETE).performClick()

        compose.onNodeWithText(context.getString(R.string.medication_unsaved_note))
            .assertIsDisplayed()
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
    fun aRestoredOverlongNameIsRejectedWithTheLengthError() {
        var saved: Medication? = null
        editor(
            initial = initialMedication.copy(name = "n".repeat(MAX_MEDICATION_NAME_LENGTH + 1)),
            onSave = { saved = it },
        )

        compose.onNodeWithTag(TestTags.EDITOR_SAVE).performClick()

        compose.onNodeWithText(context.getString(R.string.medication_error_name_too_long))
            .assertIsDisplayed()
        assertThat(saved).isNull()
    }
}
