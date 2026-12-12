package io.github.volt997.healthcenter.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import io.github.volt997.healthcenter.domain.AppLanguage
import io.github.volt997.healthcenter.domain.GlucoseUnit
import io.github.volt997.healthcenter.domain.HealthUnits
import io.github.volt997.healthcenter.domain.WeightUnit
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** The optional end-of-day summary is local to this device, like the units and language. */
data class DaySummarySettings(
    val enabled: Boolean = false,
    val time: LocalTime = LocalTime.of(22, 0),
)

/** The few preferences the app needs; there is no account to attach them to. */
class HealthPreferences(context: Context) {
    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    private val _units = MutableStateFlow(readUnits())
    val units: StateFlow<HealthUnits> = _units.asStateFlow()

    private val _language = MutableStateFlow(
        AppLanguage.fromStored(preferences.getString(KEY_LANGUAGE, null)),
    )
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private val _daySummary = MutableStateFlow(preferences.daySummarySettings())
    val daySummary: StateFlow<DaySummarySettings> = _daySummary.asStateFlow()

    fun setGlucoseUnit(unit: GlucoseUnit) {
        preferences.edit { putString(KEY_GLUCOSE_UNIT, unit.name) }
        _units.update { it.copy(glucose = unit) }
    }

    fun setWeightUnit(unit: WeightUnit) {
        preferences.edit { putString(KEY_WEIGHT_UNIT, unit.name) }
        _units.update { it.copy(weight = unit) }
    }

    /** The activity is recreated immediately after this, so the write must already be durable. */
    fun setLanguage(language: AppLanguage) {
        preferences.edit(commit = true) { putString(KEY_LANGUAGE, language.name) }
        _language.value = language
    }

    fun setDaySummaryEnabled(enabled: Boolean) {
        preferences.edit { putBoolean(KEY_DAY_SUMMARY_ENABLED, enabled) }
        _daySummary.update { it.copy(enabled = enabled) }
    }

    fun setDaySummaryTime(time: LocalTime) {
        preferences.edit { putInt(KEY_DAY_SUMMARY_MINUTE, time.hour * 60 + time.minute) }
        _daySummary.update { it.copy(time = time) }
    }

    private fun readUnits(): HealthUnits {
        val glucose = preferences.getString(KEY_GLUCOSE_UNIT, null)
            ?.let { runCatching { GlucoseUnit.valueOf(it) }.getOrNull() }
            ?: GlucoseUnit.MG_DL
        val weight = preferences.getString(KEY_WEIGHT_UNIT, null)
            ?.let { runCatching { WeightUnit.valueOf(it) }.getOrNull() }
            ?: WeightUnit.KG
        return HealthUnits(glucose = glucose, weight = weight)
    }

    companion object {
        const val PREFERENCES_NAME = "health-center-settings"

        /**
         * Read before an Activity exists, so [MainActivity.attachBaseContext] can create a context
         * whose resources already use the chosen language.
         */
        fun readLanguage(context: Context): AppLanguage =
            AppLanguage.fromStored(
                context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
                    .getString(KEY_LANGUAGE, null),
            )

        fun readDaySummarySettings(context: Context): DaySummarySettings =
            context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
                .daySummarySettings()

        /** The day the last summary was posted for, or null when none is showing. */
        fun readDaySummaryPostedDay(context: Context): LocalDate? =
            context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
                .getLong(KEY_DAY_SUMMARY_POSTED_DAY, NO_DAY_SUMMARY_POSTED)
                .takeIf { it != NO_DAY_SUMMARY_POSTED }
                ?.let(LocalDate::ofEpochDay)

        fun markDaySummaryPosted(context: Context, day: LocalDate) {
            context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
                .edit { putLong(KEY_DAY_SUMMARY_POSTED_DAY, day.toEpochDay()) }
        }

        fun clearDaySummaryPosted(context: Context) {
            context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
                .edit { remove(KEY_DAY_SUMMARY_POSTED_DAY) }
        }
    }
}

private fun SharedPreferences.daySummarySettings(): DaySummarySettings {
    val minute = getInt(KEY_DAY_SUMMARY_MINUTE, DEFAULT_DAY_SUMMARY_MINUTE).coerceIn(0, 1439)
    return DaySummarySettings(
        enabled = getBoolean(KEY_DAY_SUMMARY_ENABLED, false),
        time = LocalTime.of(minute / 60, minute % 60),
    )
}

private const val KEY_GLUCOSE_UNIT = "glucose-unit"
private const val KEY_WEIGHT_UNIT = "weight-unit"
private const val KEY_LANGUAGE = "language"
private const val KEY_DAY_SUMMARY_ENABLED = "day-summary-enabled"
private const val KEY_DAY_SUMMARY_MINUTE = "day-summary-minute"
private const val KEY_DAY_SUMMARY_POSTED_DAY = "day-summary-posted-day"
private const val NO_DAY_SUMMARY_POSTED = -1L
private const val DEFAULT_DAY_SUMMARY_MINUTE = 22 * 60
