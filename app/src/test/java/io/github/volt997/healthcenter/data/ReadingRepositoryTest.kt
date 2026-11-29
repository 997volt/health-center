package io.github.volt997.healthcenter.data

import androidx.room.Room
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.data.local.HealthDatabase
import io.github.volt997.healthcenter.domain.HealthReading
import io.github.volt997.healthcenter.domain.MealContext
import io.github.volt997.healthcenter.domain.MetricType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReadingRepositoryTest {
    private lateinit var database: HealthDatabase
    private lateinit var repository: ReadingRepository

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            HealthDatabase::class.java,
        )
            .allowMainThreadQueries()
            .build()
        repository = ReadingRepository(database.readingDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun readingsComeBackNewestFirst() = runTest {
        repository.save(
            reading(
                metric = MetricType.WEIGHT,
                at = "2026-05-22T08:00:00Z",
                weightKg = 72.4,
            ),
        )
        repository.save(
            reading(
                metric = MetricType.BLOOD_GLUCOSE,
                at = "2026-05-24T08:00:00Z",
                glucoseMgDl = 96.0,
                mealContext = MealContext.FASTING,
            ),
        )

        val rows = repository.readings.first()

        assertThat(rows.map { it.metric })
            .containsExactly(MetricType.BLOOD_GLUCOSE, MetricType.WEIGHT)
            .inOrder()
        assertThat(rows.first().mealContext).isEqualTo(MealContext.FASTING)
        assertThat(rows.last().weightKg).isEqualTo(72.4)
    }

    @Test
    fun savingAnExistingReadingUpdatesIt() = runTest {
        repository.save(
            reading(
                metric = MetricType.BLOOD_PRESSURE,
                at = "2026-05-24T08:00:00Z",
                systolic = 118,
                diastolic = 76,
                note = "first",
            ),
        )
        val original = repository.readings.first().single()

        repository.save(original.copy(note = "edited"))

        val updated = repository.readings.first().single()
        assertThat(updated.id).isEqualTo(original.id)
        assertThat(updated.note).isEqualTo("edited")
    }

    @Test
    fun deleteRemovesOnlyTheNamedReading() = runTest {
        repository.save(
            reading(
                metric = MetricType.WEIGHT,
                at = "2026-05-22T08:00:00Z",
                weightKg = 72.4,
            ),
        )
        repository.save(
            reading(
                metric = MetricType.BODY_FAT,
                at = "2026-05-24T08:00:00Z",
                bodyFat = 21.8,
            ),
        )
        val toDelete = repository.readings.first().first { it.metric == MetricType.WEIGHT }

        repository.delete(toDelete.id)

        assertThat(repository.readings.first().map { it.metric })
            .containsExactly(MetricType.BODY_FAT)
    }

    @Test
    fun clearRemovesTheWholeTimeline() = runTest {
        repository.save(
            reading(
                metric = MetricType.BLOOD_PRESSURE,
                at = "2026-05-24T08:00:00Z",
                systolic = 118,
                diastolic = 76,
            ),
        )

        repository.clear()

        assertThat(repository.readings.first()).isEmpty()
    }

    private fun reading(
        metric: MetricType,
        at: String,
        systolic: Int? = null,
        diastolic: Int? = null,
        pulse: Int? = null,
        glucoseMgDl: Double? = null,
        mealContext: MealContext? = null,
        weightKg: Double? = null,
        bodyFat: Double? = null,
        note: String? = null,
    ) = HealthReading(
        metric = metric,
        recordedAt = Instant.parse(at),
        systolic = systolic,
        diastolic = diastolic,
        pulse = pulse,
        glucoseMgDl = glucoseMgDl,
        mealContext = mealContext,
        weightKg = weightKg,
        bodyFatPercent = bodyFat,
        note = note,
    )
}
