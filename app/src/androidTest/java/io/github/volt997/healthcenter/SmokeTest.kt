package io.github.volt997.healthcenter

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.volt997.healthcenter.ui.components.TestTags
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
        // The selected tab is saved across process death, so a previous run may have left the
        // app on another tab. Start from Today explicitly.
        compose.onNodeWithTag(TestTags.TAB_TODAY).performClick()
        // The cards come first by design, so on a short screen the action is below the fold.
        compose.onNodeWithTag(TestTags.TODAY_LIST)
            .performScrollToNode(hasTestTag(TestTags.TODAY_LOG))
        compose.onNodeWithText("Log a reading").assertIsDisplayed()
    }
}
