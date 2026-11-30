package io.github.volt997.healthcenter.domain

import com.google.common.truth.Truth.assertThat
import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertThrows
import org.junit.Test

class ReadingCsvTest {
    private val at = Instant.parse("2026-05-24T08:00:00Z")
    private val later = at.plus(Duration.ofDays(30))

    private fun row(
        recordedAt: String,
        metric: String,
        systolic: String = "",
        diastolic: String = "",
        pulse: String = "",
        glucose: String = "",
        mealContext: String = "",
        weight: String = "",
        bodyFat: String = "",
        note: String = "",
    ): String = listOf(
        recordedAt,
        metric,
        systolic,
        diastolic,
        pulse,
        glucose,
        mealContext,
        weight,
        bodyFat,
        note,
    ).joinToString(",")

    private fun csvWithHeader(vararg rows: String): String = ReadingCsv.BOM +
        "recorded_at,metric,systolic,diastolic,pulse,glucose_mg_dl,meal_context," +
        "weight_kg,body_fat_percent,note\n" +
        rows.joinToString("\n")

    @Test
    fun roundTripsAllFourMetricsAndQuotedNotes() {
        val readings = listOf(
            HealthReading(
                metric = MetricType.BLOOD_PRESSURE,
                recordedAt = at,
                systolic = 118,
                diastolic = 76,
                pulse = 72,
                note = "Café, \"best\" line\nnext line",
            ),
            HealthReading(
                metric = MetricType.BLOOD_GLUCOSE,
                recordedAt = at.plusSeconds(60),
                glucoseMgDl = 96.4,
                mealContext = MealContext.FASTING,
            ),
            HealthReading(
                metric = MetricType.WEIGHT,
                recordedAt = at.plusSeconds(120),
                weightKg = 72.44,
            ),
            HealthReading(
                metric = MetricType.BODY_FAT,
                recordedAt = at.plusSeconds(180),
                bodyFatPercent = 21.84,
            ),
        )

        val csv = ReadingCsv.encode(readings)
        val result = ReadingCsv.decode(csv, now = later)

        assertThat(result.skipped).isEqualTo(0)
        assertThat(result.readings).containsExactlyElementsIn(readings).inOrder()
    }

    @Test
    fun theExportIsTaggedAndSelfDescribing() {
        val csv = ReadingCsv.encode(
            listOf(
                HealthReading(
                    metric = MetricType.WEIGHT,
                    recordedAt = at,
                    weightKg = 72.4,
                ),
            ),
        )

        assertThat(csv).startsWith(ReadingCsv.BOM)
        assertThat(csv).contains(
            "recorded_at,metric,systolic,diastolic,pulse,glucose_mg_dl,meal_context," +
                "weight_kg,body_fat_percent,note",
        )
        assertThat(csv).contains(
            row("2026-05-24T08:00:00Z", "WEIGHT", weight = "72.4"),
        )
    }

    @Test
    fun aBadRowIsSkippedWithoutLosingTheRest() {
        val csv = ReadingCsv.encode(
            listOf(
                HealthReading(
                    metric = MetricType.WEIGHT,
                    recordedAt = at,
                    weightKg = 72.4,
                ),
            ),
        ) + "\n" + listOf(
            row("not-a-date", "WEIGHT"),
            row("2026-05-24T08:00:00Z", "ALIEN"),
            row("2026-05-24T08:00:00Z", "WEIGHT", weight = "not-a-number"),
        ).joinToString("\n")

        val result = ReadingCsv.decode(csv, now = later)

        assertThat(result.imported).isEqualTo(1)
        assertThat(result.skipped).isEqualTo(3)
    }

    @Test
    fun aFutureRowIsSkipped() {
        val csv = ReadingCsv.encode(
            listOf(
                HealthReading(
                    metric = MetricType.WEIGHT,
                    recordedAt = at,
                    weightKg = 72.4,
                ),
            ),
        )

        val result = ReadingCsv.decode(csv, now = at.minus(Duration.ofDays(1)))

        assertThat(result.imported).isEqualTo(0)
        assertThat(result.skipped).isEqualTo(1)
    }

    @Test
    fun anUnknownMealContextDropsTheContextButKeepsTheReading() {
        val csv = csvWithHeader(
            row(
                recordedAt = "2026-05-24T08:00:00Z",
                metric = "BLOOD_GLUCOSE",
                glucose = "96.0",
                mealContext = "BRUNCH",
            ),
        )

        val result = ReadingCsv.decode(csv, now = later)

        assertThat(result.imported).isEqualTo(1)
        assertThat(result.readings.single().mealContext).isNull()
    }

    @Test
    fun anExtraColumnIsSkipped() {
        val csv = csvWithHeader(
            row(
                recordedAt = "2026-05-24T08:00:00Z",
                metric = "WEIGHT",
                weight = "72.4",
                note = "extra",
            ) + ",unexpected",
        )

        val result = ReadingCsv.decode(csv, now = later)

        assertThat(result.imported).isEqualTo(0)
        assertThat(result.skipped).isEqualTo(1)
    }

    @Test
    fun anEmptyFileOrAStrangerHeaderIsRefused() {
        assertThrows(IllegalArgumentException::class.java) {
            ReadingCsv.decode("", now = later)
        }
        assertThrows(IllegalArgumentException::class.java) {
            ReadingCsv.decode("a,b,c\n1,2,3\n", now = later)
        }
    }

    @Test
    fun aHeaderOnlyFileImportsNothingAndSucceeds() {
        val result = ReadingCsv.decode(ReadingCsv.encode(emptyList()), now = later)

        assertThat(result.imported).isEqualTo(0)
        assertThat(result.skipped).isEqualTo(0)
    }
}
