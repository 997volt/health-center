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

fun ReadingEntity.toDomain(): HealthReading = HealthReading(
    id = id,
    metric = MetricType.valueOf(metric),
    recordedAt = Instant.ofEpochMilli(recordedAt),
    systolic = systolic,
    diastolic = diastolic,
    pulse = pulse,
    glucoseMgDl = glucoseMgDl,
    mealContext = mealContext?.let(MealContext::valueOf),
    weightKg = weightKg,
    bodyFatPercent = bodyFatPercent,
    note = note,
)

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
