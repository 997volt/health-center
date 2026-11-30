package io.github.volt997.healthcenter.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import io.github.volt997.healthcenter.domain.HealthReading
import io.github.volt997.healthcenter.domain.MealContext
import io.github.volt997.healthcenter.domain.MetricType
import java.time.Instant

@Entity(tableName = "readings")
data class ReadingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val metric: String,
    val recordedAt: Long,
    val systolic: Int? = null,
    val diastolic: Int? = null,
    val pulse: Int? = null,
    val glucoseMgDl: Double? = null,
    val mealContext: String? = null,
    val weightKg: Double? = null,
    val bodyFatPercent: Double? = null,
    val note: String? = null,
)

/**
 * A row that cannot be understood is skipped rather than allowed to throw inside the readings
 * flow.
 *
 * The metric is stored by enum name, so an old/newer build or a hand-edited database could
 * contain a value this build does not know. One unreadable row must not take the whole journal
 * down with it. An unknown meal context is downgraded to "no context" because the measurement
 * itself is still meaningful; an unknown metric has no sensible display, so the row is left in
 * the database but not shown.
 */
fun ReadingEntity.toDomain(): HealthReading? {
    val metricType = MetricType.entries.firstOrNull { it.name == metric } ?: return null
    val meal = mealContext?.let { stored ->
        MealContext.entries.firstOrNull { it.name == stored }
    }
    return runCatching {
        HealthReading(
            id = id,
            metric = metricType,
            recordedAt = Instant.ofEpochMilli(recordedAt),
            systolic = systolic,
            diastolic = diastolic,
            pulse = pulse,
            glucoseMgDl = glucoseMgDl,
            mealContext = meal,
            weightKg = weightKg,
            bodyFatPercent = bodyFatPercent,
            note = note,
        )
    }.getOrNull()
}

fun HealthReading.toEntity(): ReadingEntity = ReadingEntity(
    id = id,
    metric = metric.name,
    recordedAt = recordedAt.toEpochMilli(),
    systolic = systolic,
    diastolic = diastolic,
    pulse = pulse,
    glucoseMgDl = glucoseMgDl,
    mealContext = mealContext?.name,
    weightKg = weightKg,
    bodyFatPercent = bodyFatPercent,
    note = note,
)
