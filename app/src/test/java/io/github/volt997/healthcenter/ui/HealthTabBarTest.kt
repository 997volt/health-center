package io.github.volt997.healthcenter.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.ui.navigation.AppTab
import io.github.volt997.healthcenter.ui.navigation.HealthTabBar
import io.github.volt997.healthcenter.ui.theme.HealthCenterTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Five tabs leave roughly 72 dp each on a 360 dp phone. A label that wraps would grow past the
 * bar's fixed height, so the labels must stay on one line even at the largest font scales.
 */
@RunWith(AndroidJUnit4::class)
class HealthTabBarTest {
    @get:Rule
    val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Config(qualifiers = "pl-rPL")
    @Test
    fun theLongestPolishLabelRendersAtALargeFontScale() {
        compose.setContent {
            HealthCenterTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(density.density, fontScale = 2f),
                ) {
                    HealthTabBar(selected = AppTab.SETTINGS, onSelect = {})
                }
            }
        }

        AppTab.entries.forEach { tab ->
            compose.onNodeWithText(context.getString(tab.labelRes)).assertIsDisplayed()
        }
    }

    @Test
    fun theBarOrderIsHistoryTrendsTodayMedsSettings() {
        assertThat(AppTab.entries.map { it.name }).containsExactly(
            "HISTORY",
            "TRENDS",
            "TODAY",
            "MEDICATIONS",
            "SETTINGS",
        ).inOrder()
    }

    @Test
    fun everyTabLabelRendersAtALargeFontScale() {
        compose.setContent {
            HealthCenterTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(density.density, fontScale = 2f),
                ) {
                    HealthTabBar(selected = AppTab.MEDICATIONS, onSelect = {})
                }
            }
        }

        AppTab.entries.forEach { tab ->
            compose.onNodeWithText(context.getString(tab.labelRes)).assertIsDisplayed()
        }
    }
}
