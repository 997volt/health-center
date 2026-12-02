package io.github.volt997.healthcenter.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.volt997.healthcenter.domain.HealthReading
import io.github.volt997.healthcenter.domain.MealContext
import io.github.volt997.healthcenter.domain.MetricType
import io.github.volt997.healthcenter.ui.components.TestTags
import io.github.volt997.healthcenter.ui.format.LocalNow
import io.github.volt997.healthcenter.ui.theme.HealthCenterTheme
import io.github.volt997.healthcenter.ui.trends.TrendsScreen
import java.time.Instant
import java.util.Locale
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class TrendsScreenTest {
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

    private val now = Instant.parse("2026-05-24T12:00:00Z")
    private val readings = listOf(
        HealthReading(
            id = 1,
            metric = MetricType.BLOOD_GLUCOSE,
            recordedAt = now.minusSeconds(86_400),
            glucoseMgDl = 90.0,
            mealContext = MealContext.FASTING,
        ),
        HealthReading(
            id = 2,
            metric = MetricType.BLOOD_GLUCOSE,
            recordedAt = now.minusSeconds(172_800),
            glucoseMgDl = 180.0,
            mealContext = MealContext.AFTER_MEAL,
        ),
    )

    private fun bloodPressure(pulse: Int? = 72) = listOf(
        HealthReading(
            id = 10,
            metric = MetricType.BLOOD_PRESSURE,
            recordedAt = now.minusSeconds(86_400),
            systolic = 118,
            diastolic = 76,
            pulse = pulse,
        ),
        HealthReading(
            id = 11,
            metric = MetricType.BLOOD_PRESSURE,
            recordedAt = now.minusSeconds(172_800),
            systolic = 126,
            diastolic = 82,
            pulse = pulse?.let { it + 6 },
        ),
    )

    private fun trends(state: HealthUiState, metric: MetricType) {
        compose.setContent {
            HealthCenterTheme {
                CompositionLocalProvider(LocalNow provides now) {
                    TrendsScreen(
                        state = state,
                        selectedMetric = metric,
                        onSelectMetric = {},
                        onOpenReading = {},
                        onLog = {},
                    )
                }
            }
        }
    }

    @Test
    fun bloodPressureGetsASeparatePulseChart() {
        trends(HealthUiState(isLoading = false, readings = bloodPressure()), MetricType.BLOOD_PRESSURE)

        compose.onNodeWithTag(TestTags.TRENDS_LIST)
            .performScrollToNode(hasTestTag(TestTags.TREND_PULSE_CHART))
        compose.onNodeWithTag(TestTags.TREND_PULSE_CHART)
            .assertIsDisplayed()
            .assertContentDescriptionContains("Pulse over the last 30 days", substring = true)
    }

    @Test
    fun bloodPressureWithoutPulseSaysSo() {
        trends(
            HealthUiState(isLoading = false, readings = bloodPressure(pulse = null)),
            MetricType.BLOOD_PRESSURE,
        )

        compose.onNodeWithTag(TestTags.TRENDS_LIST)
            .performScrollToNode(hasText("No pulse recorded in this range."))
        compose.onNodeWithText("No pulse recorded in this range.").assertIsDisplayed()
        compose.onNodeWithTag(TestTags.TREND_PULSE_CHART).assertDoesNotExist()
    }

    @Test
    fun otherMetricsHaveNoPulseChart() {
        trends(HealthUiState(isLoading = false, readings = readings), MetricType.BLOOD_GLUCOSE)

        compose.onNodeWithTag(TestTags.TRENDS_LIST)
            .performScrollToNode(hasTestTag(TestTags.TREND_CHART))
        compose.onNodeWithTag(TestTags.TREND_PULSE_CHART).assertDoesNotExist()
    }

    @Test
    fun glucoseShowsItsRangeAndASeparateAverageAcrossContexts() {
        compose.setContent {
            HealthCenterTheme {
                CompositionLocalProvider(LocalNow provides now) {
                    TrendsScreen(
                        state = HealthUiState(isLoading = false, readings = readings),
                        selectedMetric = MetricType.BLOOD_GLUCOSE,
                        onSelectMetric = {},
                        onOpenReading = {},
                        onLog = {},
                    )
                }
            }
        }

        compose.onNodeWithText("Range").assertIsDisplayed()
        compose.onNodeWithText("90–180 mg/dL").assertIsDisplayed()

        compose.onNodeWithTag(TestTags.TRENDS_LIST)
            .performScrollToNode(hasText("Average 135 mg/dL across all meal contexts."))
        compose.onNodeWithText("Average 135 mg/dL across all meal contexts.").assertIsDisplayed()
    }
}
