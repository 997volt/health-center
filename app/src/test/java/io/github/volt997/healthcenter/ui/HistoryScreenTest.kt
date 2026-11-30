package io.github.volt997.healthcenter.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.domain.HealthReading
import io.github.volt997.healthcenter.domain.MetricType
import io.github.volt997.healthcenter.ui.components.TestTags
import io.github.volt997.healthcenter.ui.history.HistoryScreen
import io.github.volt997.healthcenter.ui.theme.HealthCenterTheme
import java.time.Instant
import java.util.Locale
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HistoryScreenTest {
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

    private val readings = listOf(
        HealthReading(
            id = 1,
            metric = MetricType.WEIGHT,
            recordedAt = Instant.parse("2026-05-24T08:00:00Z"),
            weightKg = 72.4,
        ),
        HealthReading(
            id = 2,
            metric = MetricType.BLOOD_GLUCOSE,
            recordedAt = Instant.parse("2026-05-23T08:00:00Z"),
            glucoseMgDl = 96.0,
        ),
    )

    private val state = HealthUiState(isLoading = false, readings = readings)

    @Test
    fun aMetricFilterNarrowsTheTimeline() {
        compose.setContent {
            HealthCenterTheme {
                HistoryScreen(
                    state = state,
                    selectedMetric = MetricType.WEIGHT,
                    onSelectMetric = {},
                    onOpenReading = {},
                )
            }
        }

        compose.onNodeWithText("72.4 kg").assertIsDisplayed()
        compose.onNodeWithText("96 mg/dL").assertDoesNotExist()
    }

    @Test
    fun aFilterChipReportsTheChosenMetric() {
        var chosen: MetricType? = null
        compose.setContent {
            HealthCenterTheme {
                HistoryScreen(
                    state = state,
                    selectedMetric = null,
                    onSelectMetric = { chosen = it },
                    onOpenReading = {},
                )
            }
        }

        compose.onNodeWithTag(TestTags.HISTORY_FILTER_PREFIX + MetricType.WEIGHT.name)
            .performClick()

        assertThat(chosen).isEqualTo(MetricType.WEIGHT)
    }
}
