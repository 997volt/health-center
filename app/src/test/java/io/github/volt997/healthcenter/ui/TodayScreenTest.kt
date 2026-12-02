package io.github.volt997.healthcenter.ui

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.domain.GlucoseUnit
import io.github.volt997.healthcenter.domain.HealthReading
import io.github.volt997.healthcenter.domain.HealthUnits
import io.github.volt997.healthcenter.domain.MetricType
import io.github.volt997.healthcenter.ui.components.TestTags
import io.github.volt997.healthcenter.ui.theme.HealthCenterTheme
import io.github.volt997.healthcenter.ui.today.TodayScreen
import java.time.Instant
import java.util.Locale
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
// Tall enough that the cards, log button and date line all compose without scrolling.
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class TodayScreenTest {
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

    private fun today(state: HealthUiState, onLog: () -> Unit = {}) {
        compose.setContent {
            HealthCenterTheme {
                TodayScreen(
                    state = state,
                    onLog = onLog,
                    onOpenTrend = {},
                )
            }
        }
    }

    @Test
    fun emptyDashboardShowsTheFourCardsAndTheLogAction() {
        today(HealthUiState(isLoading = false))

        compose.onNodeWithText(context.getString(R.string.today_latest_readings))
            .assertIsDisplayed()
        compose.onAllNodesWithText(context.getString(R.string.today_not_logged))
            .assertCountEquals(4)
        compose.onNodeWithText(context.getString(R.string.empty_readings_hint))
            .assertIsDisplayed()
        compose.onNodeWithTag(TestTags.TODAY_LOG).assertIsDisplayed()
    }

    @Test
    fun latestValuesFollowTheChosenUnits() {
        val reading = HealthReading(
            id = 1,
            metric = MetricType.BLOOD_GLUCOSE,
            recordedAt = Instant.parse("2026-05-24T08:00:00Z"),
            glucoseMgDl = 96.0,
        )
        today(
            HealthUiState(
                isLoading = false,
                readings = listOf(reading),
                units = HealthUnits(glucose = GlucoseUnit.MMOL_L),
            ),
        )

        compose.onNodeWithText("5.3").assertIsDisplayed()
        compose.onNodeWithText("mmol/L").assertIsDisplayed()
    }

    @Test
    fun theReadingCardsComeFirstThenTheLogButtonThenTheSnapshot() {
        val reading = HealthReading(
            id = 1,
            metric = MetricType.WEIGHT,
            recordedAt = Instant.parse("2026-05-24T08:00:00Z"),
            weightKg = 72.4,
        )
        today(HealthUiState(isLoading = false, readings = listOf(reading)))

        val latestHeader = compose
            .onNodeWithText(context.getString(R.string.today_latest_readings))
            .getUnclippedBoundsInRoot()
        val logButton = compose
            .onNodeWithTag(TestTags.TODAY_LOG)
            .getUnclippedBoundsInRoot()
        val snapshot = compose
            .onNode(hasText("SNAPSHOT", substring = true))
            .getUnclippedBoundsInRoot()

        assertThat(latestHeader.top < logButton.top).isTrue()
        assertThat(logButton.top < snapshot.top).isTrue()
    }

    @Test
    fun theRecentSectionIsGone() {
        val reading = HealthReading(
            id = 1,
            metric = MetricType.WEIGHT,
            recordedAt = Instant.parse("2026-05-24T08:00:00Z"),
            weightKg = 72.4,
            note = "after a walk",
        )
        today(HealthUiState(isLoading = false, readings = listOf(reading)))

        compose.onNodeWithText("Recent").assertDoesNotExist()
        compose.onNodeWithText("after a walk").assertDoesNotExist()
        compose.onNodeWithText("View all readings").assertDoesNotExist()
    }

    @Test
    fun theLogButtonIsClickable() {
        var logged = false
        today(HealthUiState(isLoading = false), onLog = { logged = true })

        compose.onNodeWithTag(TestTags.TODAY_LOG).performClick()

        assertThat(logged).isTrue()
    }
}
