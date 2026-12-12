package io.github.volt997.healthcenter.ui

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.domain.FrequencyPeriod
import io.github.volt997.healthcenter.domain.Medication
import io.github.volt997.healthcenter.domain.MedicationIntake
import io.github.volt997.healthcenter.ui.components.TestTags
import io.github.volt997.healthcenter.ui.format.LocalNow
import io.github.volt997.healthcenter.ui.medications.MedicationsScreen
import io.github.volt997.healthcenter.ui.theme.HealthCenterTheme
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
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
    private val today = now.atZone(ZoneId.systemDefault()).toLocalDate()
    private val todayEpochDay = today.toEpochDay()
    private val medication = Medication(
        id = 7L,
        name = "Metformin",
        dosage = "500 mg",
        createdAt = Instant.parse("2026-01-01T00:00:00Z"),
        times = 3,
        period = FrequencyPeriod.DAILY,
    )
    private val intake = MedicationIntake(
        id = 1L,
        medicationId = medication.id,
        dueDate = todayEpochDay,
        slotIndex = 0,
        takenAt = now.minusSeconds(600),
    )

    private fun content(
        state: MedicationsUiState,
        pending: Set<Long> = emptySet(),
        onAdd: () -> Unit = {},
        onEdit: (Medication) -> Unit = {},
        onOpenArchived: (Medication) -> Unit = {},
        onMark: (Medication, Int, Instant) -> Unit = { _, _, _ -> },
        onChangeTime: (Medication, MedicationIntake, Instant) -> Unit = { _, _, _ -> },
        onRemoveDose: (Medication, MedicationIntake) -> Unit = { _, _ -> },
        onMarkPastDose: (Medication, LocalDate, Int, Instant) -> Unit = { _, _, _, _ -> },
        onOpenHistory: (Medication) -> Unit = {},
        notificationsAvailable: Boolean = true,
        fontScale: Float = 1f,
    ) {
        compose.setContent {
            HealthCenterTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(
                    LocalNow provides now,
                    LocalDensity provides Density(density.density, fontScale),
                ) {
                    MedicationsScreen(
                        state = state,
                        pendingMedicationIds = pending,
                        onAdd = onAdd,
                        onEdit = onEdit,
                        onOpenArchived = onOpenArchived,
                        onMark = onMark,
                        onChangeTime = onChangeTime,
                        onRemoveDose = onRemoveDose,
                        onMarkPastDose = onMarkPastDose,
                        onOpenHistory = onOpenHistory,
                        notificationsAvailable = notificationsAvailable,
                    )
                }
            }
        }
    }

    private fun item(
        medication: Medication = this.medication,
        intakes: List<MedicationIntake> = emptyList(),
    ) = MedicationUiItem(
        medication = medication,
        intakesByDay = intakes.groupBy { it.dueDate },
    )

    @Test
    fun theSummaryCountsDosesNotMedications() {
        content(
            MedicationsUiState(
                isLoading = false,
                active = listOf(item(intakes = listOf(intake))),
            ),
        )

        compose.onNodeWithText("1 of 3 doses taken today").assertIsDisplayed()
    }

    @Test
    fun markingADosePassesItsNumberAndTheChosenTime() {
        var marked: Triple<Medication, Int, Instant>? = null
        content(
            state = MedicationsUiState(isLoading = false, active = listOf(item())),
            onMark = { med, slot, at -> marked = Triple(med, slot, at) },
        )

        compose.onNodeWithTag(TestTags.MEDS_LIST)
            .performScrollToNode(hasTestTag("${TestTags.MEDS_DOSE_PREFIX}${medication.id}-1"))
        compose.onNodeWithTag("${TestTags.MEDS_DOSE_PREFIX}${medication.id}-1").performClick()
        compose.onNodeWithText(context.getString(R.string.action_save)).performClick()

        assertThat(marked?.first).isEqualTo(medication)
        assertThat(marked?.second).isEqualTo(1)
        assertThat(marked?.third).isNotNull()
    }

    @Test
    fun removingAMarkedDoseNeedsTheMenuAndTheConfirmation() {
        var removed: MedicationIntake? = null
        content(
            state = MedicationsUiState(
                isLoading = false,
                active = listOf(item(intakes = listOf(intake))),
            ),
            onRemoveDose = { _, intake -> removed = intake },
        )

        compose.onNodeWithTag(TestTags.MEDS_LIST)
            .performScrollToNode(hasTestTag("${TestTags.MEDS_DOSE_PREFIX}${medication.id}-0"))
        compose.onNodeWithTag("${TestTags.MEDS_DOSE_PREFIX}${medication.id}-0").performClick()
        compose.onNodeWithText(context.getString(R.string.medication_remove_mark))
            .performClick()
        compose.onNodeWithText(context.getString(R.string.medication_remove_title))
            .assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.action_remove)).performClick()

        assertThat(removed).isEqualTo(intake)
    }

    @Test
    fun changingTheTimeGoesThroughTheMenuAndThePicker() {
        var changed: MedicationIntake? = null
        content(
            state = MedicationsUiState(
                isLoading = false,
                active = listOf(item(intakes = listOf(intake))),
            ),
            onChangeTime = { _, current, _ -> changed = current },
        )

        compose.onNodeWithTag(TestTags.MEDS_LIST)
            .performScrollToNode(hasTestTag("${TestTags.MEDS_DOSE_PREFIX}${medication.id}-0"))
        compose.onNodeWithTag("${TestTags.MEDS_DOSE_PREFIX}${medication.id}-0").performClick()
        compose.onNodeWithText(context.getString(R.string.medication_change_time)).performClick()
        compose.onNodeWithText(context.getString(R.string.action_save)).performClick()

        assertThat(changed).isEqualTo(intake)
    }

    @Test
    fun anOffDaySaysThereIsNoDoseToday() {
        val weekly = medication.copy(
            times = 1,
            period = FrequencyPeriod.WEEKLY,
            days = listOf(((today.dayOfWeek.value % 7) + 1)),
        )
        content(MedicationsUiState(isLoading = false, active = listOf(item(weekly))))

        compose.onNodeWithText(
            context.getString(R.string.medication_no_dose_today),
            substring = true,
        ).assertIsDisplayed()
    }

    @Test
    fun theArchivedSectionExpandsAndOpensTheHistory() {
        var opened: Medication? = null
        val archived = medication.copy(
            archivedAt = Instant.parse("2026-06-01T00:00:00Z"),
        )
        content(
            state = MedicationsUiState(isLoading = false, archived = listOf(item(archived))),
            onOpenArchived = { opened = it },
        )

        compose.onNodeWithTag(TestTags.MEDS_ARCHIVED_TOGGLE).performClick()
        compose.onNodeWithTag(TestTags.MEDS_ARCHIVED_PREFIX + archived.id).performClick()

        assertThat(opened).isEqualTo(archived)
    }

    @Test
    fun aDoseAboveTheCurrentScheduleStaysVisibleAsExtra() {
        val extra = MedicationIntake(
            id = 3L,
            medicationId = medication.id,
            dueDate = todayEpochDay,
            slotIndex = 2,
            takenAt = now.minusSeconds(120),
        )
        content(
            MedicationsUiState(
                isLoading = false,
                active = listOf(
                    item(
                        medication = medication.copy(times = 2),
                        intakes = listOf(extra),
                    ),
                ),
            ),
        )

        compose.onNodeWithTag(TestTags.MEDS_LIST)
            .performScrollToNode(hasTestTag("${TestTags.MEDS_DOSE_PREFIX}${medication.id}-2"))
        compose.onNodeWithTag("${TestTags.MEDS_DOSE_PREFIX}${medication.id}-2")
            .assertTextContains("Extra dose 3", substring = true)
        compose.onNodeWithText("Taken 0 of 2 today").assertIsDisplayed()
    }

    @Test
    fun offDayProgressStillShowsThePeriodCount() {
        val monday = today.with(java.time.DayOfWeek.MONDAY)
        val weekly = medication.copy(
            times = 1,
            period = FrequencyPeriod.WEEKLY,
            days = listOf(1),
        )
        val earlier = MedicationIntake(
            id = 4L,
            medicationId = weekly.id,
            dueDate = monday.toEpochDay(),
            slotIndex = 0,
            takenAt = now.minusSeconds(86_400),
        )
        content(
            MedicationsUiState(
                isLoading = false,
                active = listOf(item(medication = weekly, intakes = listOf(earlier))),
            ),
        )

        compose.onNodeWithText("Taken 1 of 1 this week").assertIsDisplayed()
    }

    @Test
    fun notesAreShownOnTheCard() {
        content(
            MedicationsUiState(
                isLoading = false,
                active = listOf(item(medication.copy(notes = "Take with breakfast"))),
            ),
        )

        compose.onNodeWithText("Take with breakfast").assertIsDisplayed()
    }

    @Test
    fun openingActiveHistoryReportsTheMedication() {
        var opened: Medication? = null
        content(
            state = MedicationsUiState(isLoading = false, active = listOf(item())),
            onOpenHistory = { opened = it },
        )

        compose.onNodeWithTag(TestTags.MEDS_LIST)
            .performScrollToNode(hasTestTag("${TestTags.MEDS_HISTORY_PREFIX}${medication.id}"))
        compose.onNodeWithTag("${TestTags.MEDS_HISTORY_PREFIX}${medication.id}").performClick()

        assertThat(opened?.id).isEqualTo(medication.id)
    }

    @Test
    fun remindersShowWhenNotificationsAreUnavailable() {
        content(
            state = MedicationsUiState(
                isLoading = false,
                active = listOf(
                    item(
                        medication.copy(
                            remindersEnabled = true,
                            reminderTimes = listOf(LocalTime.of(8, 0)),
                        ),
                    ),
                ),
            ),
            notificationsAvailable = false,
        )

        compose.onNodeWithTag(TestTags.MEDS_LIST)
            .performScrollToNode(hasText("Notifications off"))
        compose.onNodeWithText("Notifications off").assertIsDisplayed()
    }

    @Test
    fun aPastDoseDefaultsToYesterdayAndCanBeSaved() {
        var savedDate: LocalDate? = null
        var savedSlot: Int? = null
        var savedInstant: Instant? = null
        content(
            state = MedicationsUiState(
                isLoading = false,
                active = listOf(item()),
            ),
            onMarkPastDose = { _, date, slot, instant ->
                savedDate = date
                savedSlot = slot
                savedInstant = instant
            },
        )

        compose.onNodeWithTag(TestTags.MEDS_LIST)
            .performScrollToNode(hasTestTag("${TestTags.MEDS_PAST_DOSE_PREFIX}${medication.id}"))
        compose.onNodeWithTag("${TestTags.MEDS_PAST_DOSE_PREFIX}${medication.id}").performClick()
        compose.onNodeWithText(context.getString(R.string.past_dose_title)).assertIsDisplayed()
        compose.onNodeWithTag(TestTags.PAST_DOSE_SAVE).performClick()

        assertThat(savedDate).isEqualTo(today.minusDays(1))
        assertThat(savedSlot).isEqualTo(0)
        assertThat(savedInstant?.atZone(ZoneId.systemDefault())?.toLocalDate())
            .isEqualTo(today.minusDays(1))
    }

    @Test
    fun aPastDoseCanBeRecordedAsTakenToday() {
        var savedDate: LocalDate? = null
        var savedInstant: Instant? = null
        content(
            state = MedicationsUiState(
                isLoading = false,
                active = listOf(item()),
            ),
            onMarkPastDose = { _, date, _, instant ->
                savedDate = date
                savedInstant = instant
            },
        )

        compose.onNodeWithTag(TestTags.MEDS_LIST)
            .performScrollToNode(hasTestTag("${TestTags.MEDS_PAST_DOSE_PREFIX}${medication.id}"))
        compose.onNodeWithTag("${TestTags.MEDS_PAST_DOSE_PREFIX}${medication.id}").performClick()
        compose.onNodeWithTag(TestTags.PAST_DOSE_TAKEN_DATE).assertExists()
        compose.onNodeWithTag(TestTags.PAST_DOSE_TODAY).performClick()
        compose.onNodeWithTag(TestTags.PAST_DOSE_LATE_HINT).assertExists()
        compose.onNodeWithTag(TestTags.PAST_DOSE_SAVE).performClick()

        assertThat(savedDate).isEqualTo(today.minusDays(1))
        assertThat(savedInstant?.atZone(ZoneId.systemDefault())?.toLocalDate())
            .isEqualTo(today)
    }

    @Test
    fun thePastDoseDialogKeepsTheTodayActionAtLargeText() {
        content(
            state = MedicationsUiState(isLoading = false, active = listOf(item())),
            fontScale = 2f,
        )

        compose.onNodeWithTag(TestTags.MEDS_LIST)
            .performScrollToNode(hasTestTag("${TestTags.MEDS_PAST_DOSE_PREFIX}${medication.id}"))
        compose.onNodeWithTag("${TestTags.MEDS_PAST_DOSE_PREFIX}${medication.id}").performClick()

        compose.onNodeWithTag(TestTags.PAST_DOSE_TODAY)
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithTag(TestTags.PAST_DOSE_TAKEN_DATE)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun aDoseFromAPreviousDayTakenTodayIsShownOnTheCard() {
        val late = MedicationIntake(
            id = 11L,
            medicationId = medication.id,
            dueDate = today.minusDays(1).toEpochDay(),
            slotIndex = 0,
            takenAt = now.minusSeconds(60),
        )
        content(
            MedicationsUiState(
                isLoading = false,
                active = listOf(item(intakes = listOf(late))),
            ),
        )

        compose.onNodeWithTag(TestTags.MEDS_LIST)
            .performScrollToNode(hasText("Taken late today", substring = true))
        compose.onNodeWithText("Taken late today", substring = true).assertIsDisplayed()
    }

    @Test
    fun aDayWithNoScheduledDoseCannotBeSavedAsPast() {
        // The only scheduled day in the window is already recorded, so the dialog falls back to
        // yesterday — an unscheduled day for a monthly medication.
        val monthly = medication.copy(
            times = 1,
            period = FrequencyPeriod.MONTHLY,
            days = listOf(1),
        )
        val recordedOnSchedule = MedicationIntake(
            id = 21L,
            medicationId = monthly.id,
            dueDate = today.withDayOfMonth(1).toEpochDay(),
            slotIndex = 0,
            takenAt = Instant.parse("2026-05-14T08:00:00Z"),
        )
        content(
            state = MedicationsUiState(
                isLoading = false,
                active = listOf(item(medication = monthly, intakes = listOf(recordedOnSchedule))),
            ),
        )

        compose.onNodeWithTag(TestTags.MEDS_LIST)
            .performScrollToNode(hasTestTag("${TestTags.MEDS_PAST_DOSE_PREFIX}${medication.id}"))
        compose.onNodeWithTag("${TestTags.MEDS_PAST_DOSE_PREFIX}${medication.id}").performClick()

        compose.onNodeWithText(context.getString(R.string.past_dose_no_schedule))
            .assertIsDisplayed()
        compose.onNodeWithTag(TestTags.PAST_DOSE_SAVE).assertIsNotEnabled()
    }

    @Test
    fun aPendingWriteDisablesThePastDoseAction() {
        content(
            state = MedicationsUiState(isLoading = false, active = listOf(item())),
            pending = setOf(medication.id),
        )

        compose.onNodeWithTag(TestTags.MEDS_LIST)
            .performScrollToNode(hasTestTag("${TestTags.MEDS_PAST_DOSE_PREFIX}${medication.id}"))
        compose.onNodeWithTag("${TestTags.MEDS_PAST_DOSE_PREFIX}${medication.id}")
            .assertIsNotEnabled()
    }

    @Test
    fun remindersAreShownOnTheCard() {
        content(
            MedicationsUiState(
                isLoading = false,
                active = listOf(
                    item(
                        medication.copy(
                            times = 2,
                            remindersEnabled = true,
                            reminderTimes = listOf(LocalTime.of(8, 0), LocalTime.of(20, 0)),
                        ),
                    ),
                ),
            ),
        )

        compose.onNodeWithText("Reminders ·", substring = true).assertIsDisplayed()
    }

    @Test
    fun aPendingWriteDisablesTheDoseControls() {
        content(
            state = MedicationsUiState(isLoading = false, active = listOf(item())),
            pending = setOf(medication.id),
        )

        compose.onNodeWithTag(TestTags.MEDS_LIST)
            .performScrollToNode(hasTestTag("${TestTags.MEDS_DOSE_PREFIX}${medication.id}-0"))
        compose.onNodeWithTag("${TestTags.MEDS_DOSE_PREFIX}${medication.id}-0").assertIsNotEnabled()
    }

    @Test
    fun anEmptyListOffersAddingTheFirstMedication() {
        var added = false
        content(MedicationsUiState(isLoading = false), onAdd = { added = true })

        compose.onNodeWithText(context.getString(R.string.medications_empty_title))
            .assertIsDisplayed()
        compose.onNodeWithTag(TestTags.MEDS_EMPTY_ADD).performClick()

        assertThat(added).isTrue()
    }

    @Test
    fun editActionPassesTheMedication() {
        var edited: Medication? = null
        content(
            state = MedicationsUiState(isLoading = false, active = listOf(item())),
            onEdit = { edited = it },
        )

        compose.onNodeWithTag(TestTags.MEDS_EDIT_PREFIX + medication.id).performClick()

        assertThat(edited).isEqualTo(medication)
    }
}
