package io.github.volt997.healthcenter.ui

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.domain.GlucoseUnit
import io.github.volt997.healthcenter.domain.HealthReading
import io.github.volt997.healthcenter.domain.HealthUnits
import io.github.volt997.healthcenter.domain.MetricType
import io.github.volt997.healthcenter.ui.theme.HealthCenterTheme
import io.github.volt997.healthcenter.ui.today.TodayScreen
import java.util.Locale
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

@RunWith(AndroidJUnit4::class)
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

    private val emptyTitle = context.getString(R.string.empty_readings_title)
    private val emptyHint = context.getString(R.string.empty_readings_hint)

    @Test
    fun emptyDashboardExplainsWhereToStart() {
        compose.setContent {
            HealthCenterTheme {
                TodayScreen(
                    state = HealthUiState(isLoading = false),
                    onLog = {},
                    onOpenTrend = {},
                    onOpenReading = {},
                    onOpenHistory = {},
                )
            }
        }

        compose.onNodeWithTag("today-list")
            .performScrollToNode(hasText(emptyTitle))
        compose.onNodeWithText(emptyTitle).assertIsDisplayed()
        compose.onNodeWithText(emptyHint).assertIsDisplayed()
    }

    @Test
    fun latestValuesFollowTheChosenUnits() {
        val reading = HealthReading(
            id = 1,
            metric = MetricType.BLOOD_GLUCOSE,
            recordedAt = Instant.parse("2026-05-24T08:00:00Z"),
            glucoseMgDl = 96.0,
        )
        compose.setContent {
            HealthCenterTheme {
                TodayScreen(
                    state = HealthUiState(
                        isLoading = false,
                        readings = listOf(reading),
                        units = HealthUnits(glucose = GlucoseUnit.MMOL_L),
                    ),
                    onLog = {},
                    onOpenTrend = {},
                    onOpenReading = {},
                    onOpenHistory = {},
                )
            }
        }

        compose.onNodeWithText("5.3").assertIsDisplayed()
        compose.onNodeWithText("mmol/L").assertIsDisplayed()
    }

    @Test
    fun recentRowsShowTheNote() {
        val reading = HealthReading(
            id = 1,
            metric = MetricType.WEIGHT,
            recordedAt = Instant.parse("2026-05-24T08:00:00Z"),
            weightKg = 72.4,
            note = "after a walk",
        )
        compose.setContent {
            HealthCenterTheme {
                TodayScreen(
                    state = HealthUiState(
                        isLoading = false,
                        readings = listOf(reading),
                    ),
                    onLog = {},
                    onOpenTrend = {},
                    onOpenReading = {},
                    onOpenHistory = {},
                )
            }
        }

        compose.onNodeWithTag("today-list")
            .performScrollToNode(hasText("after a walk"))
        compose.onNodeWithText("after a walk").assertIsDisplayed()
    }
}
