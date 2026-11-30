package io.github.volt997.healthcenter.ui.components

import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.volt997.healthcenter.ui.theme.HealthCenterTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppFilterChipTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theVisualChipStillMeetsTheMinimumTouchTarget() {
        compose.setContent {
            HealthCenterTheme {
                AppFilterChip(
                    selected = false,
                    onClick = {},
                    label = "Filter",
                    testTag = "chip-under-test",
                )
            }
        }

        compose.onNodeWithTag("chip-under-test").assertTouchHeightIsEqualTo(48.dp)
    }
}
