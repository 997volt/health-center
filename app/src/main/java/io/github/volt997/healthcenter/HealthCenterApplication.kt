package io.github.volt997.healthcenter

import android.app.Application
import io.github.volt997.healthcenter.data.HealthPreferences
import io.github.volt997.healthcenter.data.ReadingRepository
import io.github.volt997.healthcenter.data.local.HealthDatabase

class HealthCenterApplication : Application() {
    val database: HealthDatabase by lazy { HealthDatabase.create(this) }
    val readings: ReadingRepository by lazy { ReadingRepository(database.readingDao()) }
    val preferences: HealthPreferences by lazy { HealthPreferences(this) }
}
