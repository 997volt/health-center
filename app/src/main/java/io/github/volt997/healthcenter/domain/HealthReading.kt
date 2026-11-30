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
) {
    init {
        require(id >= 0L) { "A reading id cannot be negative" }
        val shapeMatchesMetric = when (metric) {
            MetricType.BLOOD_PRESSURE ->
                systolic != null && diastolic != null &&
                    glucoseMgDl == null && weightKg == null && bodyFatPercent == null &&
                    mealContext == null

            MetricType.BLOOD_GLUCOSE ->
                glucoseMgDl != null &&
                    systolic == null && diastolic == null && pulse == null &&
                    weightKg == null && bodyFatPercent == null

            MetricType.WEIGHT ->
                weightKg != null &&
                    systolic == null && diastolic == null && pulse == null &&
                    glucoseMgDl == null && bodyFatPercent == null && mealContext == null

            MetricType.BODY_FAT ->
                bodyFatPercent != null &&
                    systolic == null && diastolic == null && pulse == null &&
                    glucoseMgDl == null && weightKg == null && mealContext == null
        }
        require(shapeMatchesMetric) {
            "$metric reading has a field from another metric or is missing its value"
        }
        require(glucoseMgDl == null || glucoseMgDl.isFinite()) { "Glucose must be finite" }
        require(weightKg == null || weightKg.isFinite()) { "Weight must be finite" }
        require(bodyFatPercent == null || bodyFatPercent.isFinite()) { "Body fat must be finite" }
    }
}
