package io.github.volt997.healthcenter.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.volt997.healthcenter.HealthCenterApplication
import io.github.volt997.healthcenter.domain.AppLanguage
import io.github.volt997.healthcenter.domain.GlucoseUnit
import io.github.volt997.healthcenter.domain.HealthReading
import io.github.volt997.healthcenter.domain.HealthUnits
import io.github.volt997.healthcenter.domain.WeightUnit
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HealthUiState(
    val isLoading: Boolean = true,
    val readings: List<HealthReading> = emptyList(),
    val units: HealthUnits = HealthUnits(),
    val language: AppLanguage = AppLanguage.SYSTEM,
)

/**
 * The single owner of the dashboard's data.
 *
 * The repository emits the whole timeline; the lists are small (personal readings, not a
 * service feed), so the latest value per metric and every summary are derived in the UI from
 * one already-sorted list instead of adding queries that can disagree with each other.
 */
class HealthViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as HealthCenterApplication

    private val readings: StateFlow<List<HealthReading>?> = app.readings.readings
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val uiState: StateFlow<HealthUiState> =
        combine(readings, app.preferences.units, app.preferences.language) { rows, units, language ->
            HealthUiState(
                isLoading = rows == null,
                readings = rows.orEmpty(),
                units = units,
                language = language,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, HealthUiState())

    fun save(
        reading: HealthReading,
        onSaved: () -> Unit,
        onFailed: (Throwable) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching { app.readings.save(reading) }
                .onSuccess { onSaved() }
                .onFailure(onFailed)
        }
    }

    fun delete(
        reading: HealthReading,
        onDeleted: () -> Unit,
        onFailed: (Throwable) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching { app.readings.delete(reading.id) }
                .onSuccess { onDeleted() }
                .onFailure(onFailed)
        }
    }

    fun clearAll(
        onCleared: () -> Unit,
        onFailed: (Throwable) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching { app.readings.clear() }
                .onSuccess { onCleared() }
                .onFailure(onFailed)
        }
    }

    fun setGlucoseUnit(unit: GlucoseUnit) {
        app.preferences.setGlucoseUnit(unit)
    }

    fun setWeightUnit(unit: WeightUnit) {
        app.preferences.setWeightUnit(unit)
    }

    fun setLanguage(language: AppLanguage) {
        app.preferences.setLanguage(language)
    }
}
