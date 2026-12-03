package io.github.volt997.healthcenter.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.data.crypto.DatabaseIssue
import io.github.volt997.healthcenter.ui.theme.HealthCenterTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.core.app.ApplicationProvider

@RunWith(AndroidJUnit4::class)
class DatabaseUnavailableScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test
    fun retryAndConfirmedEraseAreBothReachable() {
        var retried = false
        var erased = false
        compose.setContent {
            HealthCenterTheme {
                DatabaseUnavailableScreen(
                    issue = DatabaseIssue.MIGRATION_FAILED,
                    onRetry = { retried = true },
                    onErase = { erased = true },
                )
            }
        }

        compose.onNodeWithText(context.getString(R.string.database_unavailable_title))
            .assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.database_unavailable_retry))
            .performClick()
        assertThat(retried).isTrue()

        compose.onNodeWithText(context.getString(R.string.database_unavailable_erase))
            .performClick()
        compose.onNodeWithText(context.getString(R.string.database_unavailable_erase_title))
            .assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.database_unavailable_erase_confirm))
            .performClick()
        assertThat(erased).isTrue()
    }
}
