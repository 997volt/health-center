package io.github.volt997.healthcenter.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.domain.HealthReading
import io.github.volt997.healthcenter.domain.HealthUnits
import io.github.volt997.healthcenter.domain.MetricType
import io.github.volt997.healthcenter.ui.components.TestTags
import io.github.volt997.healthcenter.ui.editor.ReadingEditorScreen
import io.github.volt997.healthcenter.ui.theme.HealthCenterTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReadingEditorScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private fun editor(
        onBack: () -> Unit = {},
        onSave: (HealthReading) -> Unit = {},
    ) {
        compose.setContent {
            HealthCenterTheme {
                ReadingEditorScreen(
                    initial = null,
                    initialMetric = MetricType.BLOOD_PRESSURE,
                    units = HealthUnits(),
                    isSaving = false,
                    saveError = null,
                    onBack = onBack,
                    onSave = onSave,
                    onDelete = {},
                )
            }
        }
    }

    @Test
    fun anUntouchedEditorClosesWithoutAPrompt() {
        var closed = false
        editor(onBack = { closed = true })

        compose.onNodeWithContentDescription("Back").performClick()

        assertThat(closed).isTrue()
    }

    @Test
    fun unsavedInputAsksBeforeClosing() {
        var closed = false
        editor(onBack = { closed = true })

        compose.onNodeWithTag(TestTags.EDITOR_FIELD_SYSTOLIC).performTextInput("120")
        compose.onNodeWithContentDescription("Back").performClick()

        compose.onNodeWithText("Discard changes?").assertIsDisplayed()
        assertThat(closed).isFalse()

        compose.onNodeWithText("Discard").performClick()

        assertThat(closed).isTrue()
    }

    @Test
    fun savingAnEmptyFormKeepsTheEditorOpenAndShowsTheErrorSummary() {
        var saved: HealthReading? = null
        editor(onSave = { saved = it })

        compose.onNodeWithTag(TestTags.EDITOR_SAVE).performClick()

        compose.onNodeWithTag(TestTags.EDITOR_LIST)
            .performScrollToNode(hasText("Check the highlighted fields."))
        compose.onNodeWithText("Check the highlighted fields.").assertIsDisplayed()
        assertThat(saved).isNull()
    }
}
