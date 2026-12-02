package io.github.volt997.healthcenter.ui.medications

import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import org.junit.Test

class MedicationFormatTest {
    @Test
    fun aDoseTimeFollowsTheCurrentTimeZone() {
        val instant = Instant.parse("2026-05-24T12:00:00Z")

        val utc = timeLabel(instant, ZoneId.of("UTC"), Locale.US)
        val warsaw = timeLabel(instant, ZoneId.of("Europe/Warsaw"), Locale.US)

        assertThat(utc).isNotEqualTo(warsaw)
        assertThat(warsaw).contains("2:00")
    }
}
