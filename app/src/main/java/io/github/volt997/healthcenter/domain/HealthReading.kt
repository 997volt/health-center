package io.github.volt997.healthcenter.domain

import java.time.Instant

/**
 * One saved health reading.
 *
 * Every metric lives in the same record so the history is one timeline. The fields that do not
 * belong to [metric] are null; [ReadingInput.validate] is what upholds that shape for new writes.
 */
data class HealthReading(
    val id: Long = 0L,
    val metric: MetricType,
    val recordedAt: Instant,
    val systolic: Int? = null,
    val diastolic: Int? = null,
    val pulse: Int? = null,
    val glucoseMgDl: Double? = null,
    val mealContext: MealContext? = null,
    val weightKg: Double? = null,
    val bodyFatPercent: Double? = null,
    val note: String? = null,
)
