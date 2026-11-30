package io.github.volt997.healthcenter.ui.format

import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import org.junit.Test

class ReadingFormatTest {
    private val zone = ZoneId.of("Europe/Warsaw")
    private val now = Instant.parse("2026-05-24T12:00:00Z")
    private val polish = Locale.forLanguageTag("pl-PL")

    @Test
    fun polishOlderDatesUseTheGenitiveMonth() {
        val older = Instant.parse("2026-05-20T08:00:00Z")

        assertThat(shortDateLabel(older, polish, zone, now)).isEqualTo("20 maja")
        assertThat(fullTimestampText(older, polish, zone)).startsWith("20 maja 2026")
    }

    @Test
    fun englishOlderDatesUseTheMonthName() {
        val older = Instant.parse("2026-05-20T08:00:00Z")

        assertThat(shortDateLabel(older, Locale.UK, zone, now)).isEqualTo("20 May")
    }

    @Test
    fun aDateFromAnotherYearShowsTheYear() {
        val older = Instant.parse("2025-05-20T08:00:00Z")

        assertThat(shortDateLabel(older, polish, zone, now)).isEqualTo("20 maja 2025")
        assertThat(shortDateLabel(older, Locale.UK, zone, now)).isEqualTo("20 May 2025")
    }
}
