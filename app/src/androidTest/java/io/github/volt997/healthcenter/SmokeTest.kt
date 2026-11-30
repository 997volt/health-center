package io.github.volt997.healthcenter

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The smallest possible device smoke test: the app launches, resolves its theme and reaches the
 * empty Today screen. The Robolectric suite covers logic; this covers the real Activity.
 */
@RunWith(AndroidJUnit4::class)
class SmokeTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun theAppLaunchesOnTheEmptyTodayScreen() {
        compose.onNodeWithText("Log a reading").assertIsDisplayed()
    }
}
