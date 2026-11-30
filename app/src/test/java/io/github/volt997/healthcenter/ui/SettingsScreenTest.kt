package io.github.volt997.healthcenter.ui

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.domain.AppLanguage
import io.github.volt997.healthcenter.ui.components.TestTags
import io.github.volt997.healthcenter.ui.settings.SettingsScreen
import io.github.volt997.healthcenter.ui.theme.HealthCenterTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun choosingPolishReportsTheSelection() {
        var chosen: AppLanguage? = null

        compose.setContent {
            HealthCenterTheme {
                SettingsScreen(
                    state = HealthUiState(isLoading = false),
                    onLanguage = { chosen = it },
                    onGlucoseUnit = {},
                    onWeightUnit = {},
                    onDeleteAll = {},
                )
            }
        }

        compose.onNodeWithTag(TestTags.SETTINGS_LANGUAGE_PREFIX + AppLanguage.POLISH.name)
            .performClick()

        assertThat(chosen).isEqualTo(AppLanguage.POLISH)
    }
}
