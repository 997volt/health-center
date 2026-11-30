package io.github.volt997.healthcenter.data

import android.content.Context
import androidx.core.content.edit
import io.github.volt997.healthcenter.domain.AppLanguage
import io.github.volt997.healthcenter.domain.GlucoseUnit
import io.github.volt997.healthcenter.domain.HealthUnits
import io.github.volt997.healthcenter.domain.WeightUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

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
    }
}

private const val KEY_GLUCOSE_UNIT = "glucose-unit"
private const val KEY_WEIGHT_UNIT = "weight-unit"
private const val KEY_LANGUAGE = "language"
