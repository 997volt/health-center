package io.github.volt997.healthcenter

import android.content.Context
import android.view.WindowManager
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.data.HealthPreferences
import io.github.volt997.healthcenter.domain.AppLanguage
import java.util.Locale
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MainActivityLocaleTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val originalLocale: Locale = Locale.getDefault()

    @After
    fun restoreProcessState() {
        Locale.setDefault(originalLocale)
        clearPreferences()
    }

    @Before
    fun clearPreferences() {
        context.getSharedPreferences(HealthPreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun theChosenLanguageIsAppliedBeforeTheContentIsCreated() {
        HealthPreferences(context).setLanguage(AppLanguage.POLISH)

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()

        assertThat(activity.resources.configuration.locales[0].language).isEqualTo("pl")
        assertThat(
            activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE,
        ).isNotEqualTo(0)

        controller.pause().stop().destroy()
    }
}
