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
import io.github.volt997.healthcenter.domain.Medication
import io.github.volt997.healthcenter.domain.MedicationCsv
import io.github.volt997.healthcenter.domain.ReadingCsv
import io.github.volt997.healthcenter.domain.WeightUnit
import java.io.ByteArrayOutputStream
import java.text.Collator
import java.time.Clock
import java.time.LocalDate
import java.util.Locale
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class HealthUiState(
    val isLoading: Boolean = true,
    val readings: List<HealthReading> = emptyList(),
    val units: HealthUnits = HealthUnits(),
    val language: AppLanguage = AppLanguage.SYSTEM,
)

/** One medication plus every local day on which the user marked it taken. */
data class MedicationUiItem(
    val medication: Medication,
    val takenDays: Set<Long>,
)

data class MedicationsUiState(
    val isLoading: Boolean = true,
    val medications: List<MedicationUiItem> = emptyList(),
)

/**
 * Medication order for the list: the display language's collation, then the row id.
 *
 * "Żelazo" belongs with Z and "Łosoś" before M in Polish, but SQLite's `NOCASE` folds ASCII
 * only and would sort both after "Zzz". Keeping this pure also keeps it testable without a
 * database or a Main dispatcher.
 */
internal fun orderMedications(
    medications: List<Medication>,
    language: AppLanguage,
    systemLocale: Locale,
): List<Medication> {
    val collator = Collator.getInstance(language.effectiveLocale(systemLocale))
    val byName = Comparator<Medication> { first, second ->
        collator.compare(first.name, second.name)
    }
    return medications.sortedWith(byName.thenBy { it.id })
}

/** The operation the editor is waiting on, if any. */
enum class EditorOperation {
    NONE,
    SAVING,
    DELETING,
}

enum class EditorError {
    SAVE,
    DELETE,
}

enum class EditorCompletion {
    SAVED,
    DELETED,
}

/**
 * Save/delete progress lives in the ViewModel, not in the composition.
 *
 * A configuration change recreates the composition but keeps this state, so a save that finishes
 * after a rotation still closes the restored editor instead of leaving it open with Save enabled.
 * Each editor owns its own instance, so a completion can never close the wrong form.
 */
data class EditorOperationState(
    val operation: EditorOperation = EditorOperation.NONE,
    val error: EditorError? = null,
    val completion: EditorCompletion? = null,
) {
    val inProgress: Boolean get() = operation != EditorOperation.NONE
}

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
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val uiState: StateFlow<HealthUiState> =
        combine(readings, app.preferences.units, app.preferences.language) { rows, units, language ->
            HealthUiState(
                isLoading = rows == null,
                readings = rows.orEmpty(),
                units = units,
                language = language,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), HealthUiState())

    private val _editorOperation = MutableStateFlow(EditorOperationState())
    val editorOperation: StateFlow<EditorOperationState> = _editorOperation.asStateFlow()

    val medicationsUiState: StateFlow<MedicationsUiState> =
        combine(
            app.medications.medications,
            app.medications.takenDays,
            app.preferences.language,
        ) { medications, takenDays, language ->
            MedicationsUiState(
                isLoading = false,
                medications = orderMedications(medications, language, Locale.getDefault())
                    .map { medication ->
                        MedicationUiItem(
                            medication = medication,
                            takenDays = takenDays[medication.id].orEmpty(),
                        )
                    },
            )
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            MedicationsUiState(),
        )

    private val _medicationEditorOperation = MutableStateFlow(EditorOperationState())
    val medicationEditorOperation: StateFlow<EditorOperationState> =
        _medicationEditorOperation.asStateFlow()

    /** Medication ids with a database write in flight; their daily chip is disabled. */
    private val _pendingMedicationIds = MutableStateFlow<Set<Long>>(emptySet())
    val pendingMedicationIds: StateFlow<Set<Long>> = _pendingMedicationIds.asStateFlow()

    private val _medicationToggleFailed = MutableStateFlow(false)
    val medicationToggleFailed: StateFlow<Boolean> = _medicationToggleFailed.asStateFlow()

    /** The device clock; tests replace it to pin the day a tap belongs to. */
    internal var clock: Clock = Clock.systemDefaultZone()

    fun save(reading: HealthReading) = runEditorOperation(
        state = _editorOperation,
        operation = EditorOperation.SAVING,
        error = EditorError.SAVE,
        completion = EditorCompletion.SAVED,
    ) { app.readings.save(reading) }

    fun delete(reading: HealthReading) = runEditorOperation(
        state = _editorOperation,
        operation = EditorOperation.DELETING,
        error = EditorError.DELETE,
        completion = EditorCompletion.DELETED,
    ) { app.readings.delete(reading.id) }

    /** Called when the editor closes, so a stale error or completion cannot leak into the next one. */
    fun clearEditorOperation() {
        _editorOperation.value = EditorOperationState()
    }

    fun saveMedication(medication: Medication) = runEditorOperation(
        state = _medicationEditorOperation,
        operation = EditorOperation.SAVING,
        error = EditorError.SAVE,
        completion = EditorCompletion.SAVED,
    ) { app.medications.save(medication) }

    fun deleteMedication(medication: Medication) = runEditorOperation(
        state = _medicationEditorOperation,
        operation = EditorOperation.DELETING,
        error = EditorError.DELETE,
        completion = EditorCompletion.DELETED,
    ) { app.medications.delete(medication.id) }

    fun clearMedicationOperation() {
        _medicationEditorOperation.value = EditorOperationState()
    }

    /**
     * Runs one editor write and publishes its progress, refusing a second write while one is in
     * flight. Each editor passes its own state flow, so two forms can never observe each other.
     */
    private fun runEditorOperation(
        state: MutableStateFlow<EditorOperationState>,
        operation: EditorOperation,
        error: EditorError,
        completion: EditorCompletion,
        block: suspend () -> Unit,
    ) {
        if (state.value.inProgress) return
        state.value = EditorOperationState(operation = operation)
        viewModelScope.launch {
            try {
                block()
                state.value = EditorOperationState(completion = completion)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                state.value = EditorOperationState(error = error)
            }
        }
    }

    /**
     * Marks today taken, or removes the mark. A second tap while the first write is in flight is
     * ignored, so a fast double tap cannot toggle twice.
     *
     * The day is read here, at write time, not captured when the list composed: a screen left
     * open across midnight must not mark yesterday. Tests substitute [clock].
     */
    fun toggleMedicationTaken(medicationId: Long) {
        if (!claimMedicationToggle(medicationId)) return
        val epochDay = LocalDate.now(clock).toEpochDay()
        viewModelScope.launch {
            try {
                app.medications.toggleTaken(medicationId, epochDay)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _medicationToggleFailed.value = true
            } finally {
                releaseMedicationToggle(medicationId)
            }
        }
    }

    /**
     * Claims the write slot for one medication. Split out so the double-tap guard can be tested
     * without waiting on a database transaction.
     */
    internal fun claimMedicationToggle(medicationId: Long): Boolean {
        if (medicationId in _pendingMedicationIds.value) return false
        _pendingMedicationIds.update { it + medicationId }
        return true
    }

    internal fun releaseMedicationToggle(medicationId: Long) {
        _pendingMedicationIds.update { it - medicationId }
    }

    fun clearMedicationToggleError() {
        _medicationToggleFailed.value = false
    }

    fun clearAll(
        onCleared: () -> Unit,
        onFailed: (Throwable) -> Unit,
    ) {
        viewModelScope.launch {
            try {
                app.readings.clear()
                onCleared()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                onFailed(error)
            }
        }
    }

    /** Removes every medication and its daily marks; readings are untouched. */
    fun clearAllMedications(
        onCleared: () -> Unit,
        onFailed: (Throwable) -> Unit,
    ) {
        viewModelScope.launch {
            try {
                app.medications.clear()
                onCleared()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                onFailed(error)
            }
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

    /** Writes the medication list and its daily marks as a CSV through the system picker. */
    fun exportMedicationsCsv(
        uri: Uri,
        onExported: () -> Unit,
        onFailed: (Throwable) -> Unit,
    ) {
        viewModelScope.launch {
            try {
                val snapshot = app.medications.exportSnapshot()
                val csv = withContext(Dispatchers.Default) { MedicationCsv.encode(snapshot) }
                withContext(Dispatchers.IO) { writeText(uri, csv) }
                onExported()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                onFailed(error)
            }
        }
    }

    /** Reads a medication CSV and merges it into this device, counting what was skipped. */
    fun importMedicationsCsv(
        uri: Uri,
        onImported: (MedicationCsv.ImportCounts) -> Unit,
        onFailed: (Throwable) -> Unit,
    ) {
        viewModelScope.launch {
            try {
                val text = withContext(Dispatchers.IO) { readText(uri) }
                val decoded = withContext(Dispatchers.Default) { MedicationCsv.decode(text) }
                val counts = withContext(Dispatchers.IO) { app.medications.import(decoded) }
                onImported(counts)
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
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
