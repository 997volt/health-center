package io.github.volt997.healthcenter.domain

import com.google.common.truth.Truth.assertThat
import java.util.Locale
import org.junit.Test

class AppLanguageTest {
    private val polish = Locale.forLanguageTag("pl-PL")
    private val britishEnglish = Locale.forLanguageTag("en-GB")
    private val german = Locale.GERMANY

    @Test
    fun systemKeepsASupportedDeviceLocale() {
        assertThat(AppLanguage.SYSTEM.effectiveLocale(polish)).isEqualTo(polish)
        assertThat(AppLanguage.SYSTEM.effectiveLocale(britishEnglish)).isEqualTo(britishEnglish)
    }

    @Test
    fun unsupportedSystemLanguageFallsBackToEnglish() {
        val locale = AppLanguage.SYSTEM.effectiveLocale(german)

        assertThat(locale).isEqualTo(Locale.ENGLISH)
    }

    @Test
    fun explicitLanguageOverridesTheSystem() {
        assertThat(AppLanguage.POLISH.effectiveLocale(britishEnglish).language).isEqualTo("pl")
        assertThat(AppLanguage.ENGLISH.effectiveLocale(polish)).isEqualTo(Locale.ENGLISH)
    }

    @Test
    fun anUnknownStoredValueMeansSystem() {
        assertThat(AppLanguage.fromStored("KLINGON")).isEqualTo(AppLanguage.SYSTEM)
        assertThat(AppLanguage.fromStored(null)).isEqualTo(AppLanguage.SYSTEM)
    }
}
