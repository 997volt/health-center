package io.github.volt997.healthcenter.data

import android.content.Context
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.domain.AppLanguage
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HealthPreferencesTest {
    private val context: Context = RuntimeEnvironment.getApplication()

    @Before
    fun clearPreferences() {
        context.getSharedPreferences(HealthPreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun languageStartsAsSystemFollowed() {
        assertThat(HealthPreferences(context).language.value).isEqualTo(AppLanguage.SYSTEM)
    }

    @Test
    fun chosenLanguageIsPersistedForTheNextActivity() {
        HealthPreferences(context).setLanguage(AppLanguage.POLISH)

        assertThat(HealthPreferences.readLanguage(context)).isEqualTo(AppLanguage.POLISH)
        assertThat(HealthPreferences(context).language.value).isEqualTo(AppLanguage.POLISH)
    }
}
