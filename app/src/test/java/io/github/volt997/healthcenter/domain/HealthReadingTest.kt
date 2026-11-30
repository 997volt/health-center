package io.github.volt997.healthcenter.domain

import java.time.Instant
import org.junit.Assert.assertThrows
import org.junit.Test

class HealthReadingTest {
    private val at = Instant.parse("2026-05-24T12:00:00Z")

    @Test
    fun eachMetricBuildsItsOwnShape() {
        HealthReading(metric = MetricType.BLOOD_PRESSURE, recordedAt = at, systolic = 118, diastolic = 76)
        HealthReading(metric = MetricType.BLOOD_GLUCOSE, recordedAt = at, glucoseMgDl = 96.0)
        HealthReading(metric = MetricType.WEIGHT, recordedAt = at, weightKg = 72.4)
        HealthReading(metric = MetricType.BODY_FAT, recordedAt = at, bodyFatPercent = 21.8)
    }

    @Test
    fun aBloodPressureReadingCannotCarryAnotherMetricsValue() {
        assertThrows(IllegalArgumentException::class.java) {
            HealthReading(
                metric = MetricType.BLOOD_PRESSURE,
                recordedAt = at,
                systolic = 118,
                diastolic = 76,
                glucoseMgDl = 96.0,
            )
        }
    }

    @Test
    fun aReadingCannotBeMissingItsOwnValue() {
        assertThrows(IllegalArgumentException::class.java) {
            HealthReading(metric = MetricType.BLOOD_GLUCOSE, recordedAt = at)
        }
    }

    @Test
    fun aNegativeIdIsRefused() {
        assertThrows(IllegalArgumentException::class.java) {
            HealthReading(id = -1, metric = MetricType.WEIGHT, recordedAt = at, weightKg = 72.4)
        }
    }
}
