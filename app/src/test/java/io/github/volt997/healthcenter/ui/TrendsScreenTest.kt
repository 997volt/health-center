package io.github.volt997.healthcenter.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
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

@RunWith(AndroidJUnit4::class)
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
