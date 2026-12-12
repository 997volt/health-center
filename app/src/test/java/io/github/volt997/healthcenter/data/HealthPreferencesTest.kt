package io.github.volt997.healthcenter.data

import android.content.Context
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.domain.AppLanguage
import io.github.volt997.healthcenter.domain.GlucoseUnit
import io.github.volt997.healthcenter.domain.HealthUnits
import io.github.volt997.healthcenter.domain.WeightUnit
import java.time.LocalDate
import java.time.LocalTime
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

    @Test
    fun unitsStartAtTheCanonicalDefaults() {
        assertThat(HealthPreferences(context).units.value).isEqualTo(HealthUnits())
    }

    @Test
    fun unitChoicesArePersisted() {
        HealthPreferences(context).apply {
            setGlucoseUnit(GlucoseUnit.MMOL_L)
            setWeightUnit(WeightUnit.LB)
        }

        assertThat(HealthPreferences(context).units.value)
            .isEqualTo(HealthUnits(glucose = GlucoseUnit.MMOL_L, weight = WeightUnit.LB))
    }

    @Test
    fun theDaySummaryStartsOffAt2200() {
        val settings = HealthPreferences(context).daySummary.value

        assertThat(settings.enabled).isFalse()
        assertThat(settings.time).isEqualTo(LocalTime.of(22, 0))
    }

    @Test
    fun daySummaryChoicesArePersistedAcrossInstances() {
        HealthPreferences(context).apply {
            setDaySummaryEnabled(true)
            setDaySummaryTime(LocalTime.of(20, 30))
        }

        val expected = DaySummarySettings(enabled = true, time = LocalTime.of(20, 30))
        assertThat(HealthPreferences.readDaySummarySettings(context)).isEqualTo(expected)
        assertThat(HealthPreferences(context).daySummary.value).isEqualTo(expected)
    }

    @Test
    fun thePostedSummaryDayIsStoredAndCleared() {
        assertThat(HealthPreferences.readDaySummaryPostedDay(context)).isNull()

        HealthPreferences.markDaySummaryPosted(context, LocalDate.of(2026, 12, 7))
        assertThat(HealthPreferences.readDaySummaryPostedDay(context))
            .isEqualTo(LocalDate.of(2026, 12, 7))

        HealthPreferences.clearDaySummaryPosted(context)
        assertThat(HealthPreferences.readDaySummaryPostedDay(context)).isNull()
    }
}
