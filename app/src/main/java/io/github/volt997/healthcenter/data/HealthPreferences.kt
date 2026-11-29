package io.github.volt997.healthcenter.data

import android.content.Context
import androidx.core.content.edit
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
        context.applicationContext.getSharedPreferences("health-center-settings", Context.MODE_PRIVATE)

    private val _units = MutableStateFlow(readUnits())
    val units: StateFlow<HealthUnits> = _units.asStateFlow()

    fun setGlucoseUnit(unit: GlucoseUnit) {
        preferences.edit { putString(KEY_GLUCOSE_UNIT, unit.name) }
        _units.update { it.copy(glucose = unit) }
    }

    fun setWeightUnit(unit: WeightUnit) {
        preferences.edit { putString(KEY_WEIGHT_UNIT, unit.name) }
        _units.update { it.copy(weight = unit) }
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

    private companion object {
        const val KEY_GLUCOSE_UNIT = "glucose-unit"
        const val KEY_WEIGHT_UNIT = "weight-unit"
    }
}
