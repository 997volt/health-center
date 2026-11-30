package io.github.volt997.healthcenter.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.volt997.healthcenter.HealthCenterApplication
import io.github.volt997.healthcenter.domain.AppLanguage
import io.github.volt997.healthcenter.domain.GlucoseUnit
import io.github.volt997.healthcenter.domain.HealthReading
import io.github.volt997.healthcenter.domain.HealthUnits
import io.github.volt997.healthcenter.domain.ReadingCsv
import io.github.volt997.healthcenter.domain.WeightUnit
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

    /** Writes a CSV copy through the Storage Access Framework. No storage permission is needed. */
    fun exportCsv(
        uri: Uri,
        readings: List<HealthReading>,
        onExported: () -> Unit,
        onFailed: (Throwable) -> Unit,
    ) {
        viewModelScope.launch {
            try {
                val csv = ReadingCsv.encode(readings)
                withContext(Dispatchers.IO) { writeText(uri, csv) }
                onExported()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                onFailed(error)
            }
        }
    }

    /** Reads a CSV copy and adds its valid rows; malformed rows are counted and skipped. */
    fun importCsv(
        uri: Uri,
        onImported: (ReadingCsv.CsvImportResult) -> Unit,
        onFailed: (Throwable) -> Unit,
    ) {
        viewModelScope.launch {
            try {
                val text = withContext(Dispatchers.IO) { readText(uri) }
                val result = withContext(Dispatchers.Default) { ReadingCsv.decode(text) }
                withContext(Dispatchers.IO) { app.readings.saveAll(result.readings) }
                onImported(result)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                onFailed(error)
            }
        }
    }

    private fun writeText(uri: Uri, text: String) {
        val resolver = getApplication<Application>().contentResolver
        val output = resolver.openOutputStream(uri, "wt")
            ?: throw IOException("Could not open the selected file for writing")
        output.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }

    private fun readText(uri: Uri): String {
        val resolver = getApplication<Application>().contentResolver
        val input = resolver.openInputStream(uri)
            ?: throw IOException("Could not open the selected file for reading")
        return input.use { stream ->
            val bytes = ByteArrayOutputStream()
            val buffer = ByteArray(BUFFER_SIZE)
            var total = 0
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                total += read
                require(total <= MAX_IMPORT_BYTES) { "The selected file is too large" }
                bytes.write(buffer, 0, read)
            }
            bytes.toString(Charsets.UTF_8.name())
        }
    }

    private companion object {
        const val BUFFER_SIZE = 8 * 1024
        const val MAX_IMPORT_BYTES = 2 * 1024 * 1024
    }
}
