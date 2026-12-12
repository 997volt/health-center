package io.github.volt997.healthcenter.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.Observer
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import io.github.volt997.healthcenter.HealthCenterApplication
import io.github.volt997.healthcenter.data.BackupImportCounts
import io.github.volt997.healthcenter.data.BackupPreview
import io.github.volt997.healthcenter.data.DaySummarySettings
import io.github.volt997.healthcenter.data.HealthPreferences
import io.github.volt997.healthcenter.data.automaticbackup.AutomaticBackupPreferences
import io.github.volt997.healthcenter.data.automaticbackup.AutomaticBackupScheduler
import io.github.volt997.healthcenter.data.automaticbackup.BackupFailureNotifier
import io.github.volt997.healthcenter.data.automaticbackup.BackupPassphraseStore
import io.github.volt997.healthcenter.data.reminders.DaySummaryNotifications
import io.github.volt997.healthcenter.data.reminders.DaySummaryRefresher
import io.github.volt997.healthcenter.data.reminders.DaySummaryScheduler
import io.github.volt997.healthcenter.data.reminders.ReminderNotifications
import io.github.volt997.healthcenter.domain.AppLanguage
import io.github.volt997.healthcenter.domain.BackupContainer
import io.github.volt997.healthcenter.domain.BackupPayload
import io.github.volt997.healthcenter.domain.GlucoseUnit
import io.github.volt997.healthcenter.domain.HealthReading
import io.github.volt997.healthcenter.domain.HealthUnits
import io.github.volt997.healthcenter.domain.Medication
import io.github.volt997.healthcenter.domain.MedicationIntake
import io.github.volt997.healthcenter.domain.WeightUnit
import java.io.IOException
import java.text.Collator
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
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

data class AutomaticBackupUiState(
    val enabled: Boolean = false,
    val folderName: String? = null,
    val hasFolder: Boolean = false,
    val hasPassphrase: Boolean = false,
    val lastSuccessAt: Instant? = null,
    val lastAttemptAt: Instant? = null,
    val failureCount: Int = 0,
    val lastError: String? = null,
)

data class HealthUiState(
    val isLoading: Boolean = true,
    val readings: List<HealthReading> = emptyList(),
    val units: HealthUnits = HealthUnits(),
    val language: AppLanguage = AppLanguage.SYSTEM,
)

/** One medication plus every recorded dose, keyed by the scheduled local day. */
data class MedicationUiItem(
    val medication: Medication,
    val intakesByDay: Map<Long, List<MedicationIntake>>,
) {
    fun intakesOn(day: Long): List<MedicationIntake> = intakesByDay[day].orEmpty()

    fun intakeOn(day: Long, slotIndex: Int): MedicationIntake? =
        intakesOn(day).firstOrNull { it.slotIndex == slotIndex }

    val doseCount: Int get() = intakesByDay.values.sumOf { it.size }

    val lastTaken: Instant? get() = intakesByDay.values.flatten().maxOfOrNull { it.takenAt }
}

data class MedicationsUiState(
    val isLoading: Boolean = true,
    val active: List<MedicationUiItem> = emptyList(),
    val archived: List<MedicationUiItem> = emptyList(),
) {
    fun itemFor(id: Long): MedicationUiItem? =
        (active + archived).firstOrNull { it.medication.id == id }
}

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
    ARCHIVING,
}

enum class EditorError {
    SAVE,
    DELETE,
    ARCHIVE,
}

enum class EditorCompletion {
    SAVED,
    DELETED,
    ARCHIVED,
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
    private val automaticBackupPreferences: AutomaticBackupPreferences = app.automaticBackupPreferences
    private val automaticBackupScheduler by lazy { AutomaticBackupScheduler(app) }
    private val automaticBackupPassphrases = BackupPassphraseStore(app)
    private val backupWorkObservers = mutableMapOf<String, Observer<List<WorkInfo>>>()
    private var automaticBackupRefresh: Job? = null

    private val _automaticBackup = MutableStateFlow(
        readAutomaticBackup(automaticBackupPassphrases.hasStoredPassphrase()),
    )
    val automaticBackup: StateFlow<AutomaticBackupUiState> = _automaticBackup.asStateFlow()

    /** The device-local end-of-day summary toggle and time. */
    val daySummary: StateFlow<DaySummarySettings> = app.preferences.daySummary

    init {
        refreshAutomaticBackup()
        if (automaticBackupPreferences.state().enabled) observeBackupWork()
    }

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
            app.medications.intakes,
            app.preferences.language,
        ) { medications, intakes, language ->
            val byDay = intakes.groupBy { it.medicationId }
                .mapValues { (_, rows) -> rows.groupBy { it.dueDate } }
            val items = orderMedications(medications, language, Locale.getDefault())
                .map { medication ->
                    MedicationUiItem(
                        medication = medication,
                        intakesByDay = byDay[medication.id].orEmpty(),
                    )
                }
            MedicationsUiState(
                isLoading = false,
                active = items.filterNot { it.medication.isArchived },
                archived = items.filter { it.medication.isArchived },
            )
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            MedicationsUiState(),
        )

    private val _medicationEditorOperation = MutableStateFlow(EditorOperationState())
    val medicationEditorOperation: StateFlow<EditorOperationState> =
        _medicationEditorOperation.asStateFlow()

    /** Medication ids with a dose write in flight; their dose controls are disabled. */
    private val _pendingMedicationIds = MutableStateFlow<Set<Long>>(emptySet())
    val pendingMedicationIds: StateFlow<Set<Long>> = _pendingMedicationIds.asStateFlow()

    /** Set when a dose write fails; the app shows one message and clears it. */
    private val _medicationActionFailed = MutableStateFlow(false)
    val medicationActionFailed: StateFlow<Boolean> = _medicationActionFailed.asStateFlow()

    /** The device clock; tests replace it to pin the day a dose belongs to. */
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
    ) {
        val saved = app.medications.save(medication)
        app.reminders.reschedule(saved.id)
        refreshDaySummaryNow()
    }

    /** Hard delete is only offered when no dose was ever recorded. */
    fun deleteMedication(medication: Medication) = runEditorOperation(
        state = _medicationEditorOperation,
        operation = EditorOperation.DELETING,
        error = EditorError.DELETE,
        completion = EditorCompletion.DELETED,
    ) {
        app.medications.delete(medication.id)
        app.reminders.cancel(medication.id)
        refreshDaySummaryNow()
    }

    fun archiveMedication(medication: Medication) = runEditorOperation(
        state = _medicationEditorOperation,
        operation = EditorOperation.ARCHIVING,
        error = EditorError.ARCHIVE,
        completion = EditorCompletion.ARCHIVED,
    ) {
        app.medications.archive(medication.id)
        app.reminders.cancel(medication.id)
        refreshDaySummaryNow()
    }

    fun restoreMedication(
        medication: Medication,
        onRestored: () -> Unit,
        onFailed: (Throwable) -> Unit,
    ) {
        viewModelScope.launch {
            try {
                app.medications.restore(medication.id)
                app.reminders.reschedule(medication.id)
                refreshDaySummaryNow()
                onRestored()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                onFailed(error)
            }
        }
    }

    /**
     * Records one dose of [medication] at [takenAt], on the local day read here at write time.
     * A second write for the same medication while one is in flight is ignored.
     */
    fun markDose(medication: Medication, slotIndex: Int, takenAt: Instant) {
        if (!claimMedicationWrite(medication.id)) return
        val dueDate = LocalDate.now(clock).toEpochDay()
        viewModelScope.launch {
            try {
                app.medications.mark(medication.id, dueDate, slotIndex, takenAt)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _medicationActionFailed.value = true
            } finally {
                releaseMedicationWrite(medication.id)
            }
            runCatching { app.reminders.reschedule(medication.id) }
            refreshDaySummaryNow()
        }
    }

    /**
     * Records a dose for a scheduled day. The due day must not be in the future and the slot must
     * exist on that day's schedule. The taken instant may be on the due day or later — a late
     * dose — but not before the due day and not in the future. This is separate from [markDose],
     * which always uses the day read at write time.
     */
    fun markPastDose(
        medication: Medication,
        dueDate: LocalDate,
        slotIndex: Int,
        takenAt: Instant,
        onRecorded: () -> Unit = {},
    ) {
        if (!claimMedicationWrite(medication.id)) return
        val now = Instant.now(clock)
        val today = now.atZone(clock.zone).toLocalDate()
        val takenDate = takenAt.atZone(clock.zone).toLocalDate()
        val valid = !dueDate.isAfter(today) &&
            slotIndex in 0 until medication.dosesOn(dueDate) &&
            !takenDate.isBefore(dueDate) &&
            !takenAt.isAfter(now)
        if (!valid) {
            releaseMedicationWrite(medication.id)
            _medicationActionFailed.value = true
            return
        }
        viewModelScope.launch {
            try {
                if (app.medications.mark(medication.id, dueDate.toEpochDay(), slotIndex, takenAt)) {
                    onRecorded()
                } else {
                    _medicationActionFailed.value = true
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _medicationActionFailed.value = true
            } finally {
                releaseMedicationWrite(medication.id)
            }
            runCatching { app.reminders.reschedule(medication.id) }
            refreshDaySummaryNow()
        }
    }

    /** Removes one dose after the UI has confirmed it; the caller receives it so it can be undone. */
    fun removeDose(
        medication: Medication,
        intake: MedicationIntake,
        onRemoved: (MedicationIntake) -> Unit,
    ) {
        if (!claimMedicationWrite(medication.id)) return
        viewModelScope.launch {
            try {
                if (app.medications.unmark(medication.id, intake.dueDate, intake.slotIndex)) {
                    onRemoved(intake)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _medicationActionFailed.value = true
            } finally {
                releaseMedicationWrite(medication.id)
            }
            runCatching { app.reminders.reschedule(medication.id) }
            refreshDaySummaryNow()
        }
    }

    /** Puts a removed dose back exactly as it was, including its time. */
    fun restoreRemovedDose(intake: MedicationIntake) {
        if (!claimMedicationWrite(intake.medicationId)) {
            // Never leave Undo looking like it worked when the write was refused.
            _medicationActionFailed.value = true
            return
        }
        viewModelScope.launch {
            try {
                app.medications.mark(
                    intake.medicationId,
                    intake.dueDate,
                    intake.slotIndex,
                    intake.takenAt,
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _medicationActionFailed.value = true
            } finally {
                releaseMedicationWrite(intake.medicationId)
            }
            runCatching { app.reminders.reschedule(intake.medicationId) }
            refreshDaySummaryNow()
        }
    }

    /**
     * Corrects the time of an existing dose. A late dose keeps its actual taken day; the new
     * instant may not be in the future. A record that already displays before its due day — an
     * import or a westward time-zone shift — may keep that day and only change its time, so its
     * history stays correctable; moving it to a different day before the due day is rejected.
     */
    fun changeDoseTime(medication: Medication, intake: MedicationIntake, takenAt: Instant) {
        if (!claimMedicationWrite(medication.id)) return
        val now = Instant.now(clock)
        val dueDate = LocalDate.ofEpochDay(intake.dueDate)
        val takenDate = takenAt.atZone(clock.zone).toLocalDate()
        val existingTakenDate = intake.takenAt.atZone(clock.zone).toLocalDate()
        val movedBeforeDue = takenDate.isBefore(dueDate) && takenDate != existingTakenDate
        if (takenAt.isAfter(now) || movedBeforeDue) {
            releaseMedicationWrite(medication.id)
            _medicationActionFailed.value = true
            return
        }
        viewModelScope.launch {
            try {
                app.medications.changeTime(
                    medication.id,
                    intake.dueDate,
                    intake.slotIndex,
                    takenAt,
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _medicationActionFailed.value = true
            } finally {
                releaseMedicationWrite(medication.id)
            }
            runCatching { app.reminders.reschedule(medication.id) }
            refreshDaySummaryNow()
        }
    }

    /**
     * Claims the write slot for one medication. Split out so the double-tap guard can be tested
     * without waiting on a database transaction.
     */
    internal fun claimMedicationWrite(medicationId: Long): Boolean {
        if (medicationId in _pendingMedicationIds.value) return false
        _pendingMedicationIds.update { it + medicationId }
        return true
    }

    internal fun releaseMedicationWrite(medicationId: Long) {
        _pendingMedicationIds.update { it - medicationId }
    }

    fun clearMedicationActionError() {
        _medicationActionFailed.value = false
    }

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

    fun setGlucoseUnit(unit: GlucoseUnit) {
        app.preferences.setGlucoseUnit(unit)
    }

    fun setWeightUnit(unit: WeightUnit) {
        app.preferences.setWeightUnit(unit)
    }

    fun setAutomaticBackupFolder(uri: Uri, name: String?) {
        if (uri.scheme.isNullOrBlank()) return
        automaticBackupPreferences.setFolder(uri.toString(), name)
        automaticBackupPreferences.resetFailures()
        BackupFailureNotifier(app).cancel()
        if (automaticBackupPreferences.state().enabled) {
            automaticBackupScheduler.runNow()
            observeBackupWork()
        }
        refreshAutomaticBackup()
    }

    /** Only available while automatic backup is off, so old files never silently change keys. */
    suspend fun saveAutomaticBackupPassphrase(passphrase: CharArray): Boolean {
        var saved = false
        try {
            if (!automaticBackupPreferences.state().enabled) {
                saved = withContext(Dispatchers.IO) {
                    runCatching { automaticBackupPassphrases.save(passphrase) }.isSuccess
                }
                if (saved) {
                    automaticBackupPreferences.resetFailures()
                    BackupFailureNotifier(app).cancel()
                }
            }
        } finally {
            passphrase.fill('\u0000')
        }
        refreshAutomaticBackup()
        return saved
    }

    fun setAutomaticBackupEnabled(enabled: Boolean) {
        val state = _automaticBackup.value
        if (enabled && (!state.hasFolder || !state.hasPassphrase)) return
        automaticBackupPreferences.setEnabled(enabled)
        if (enabled) {
            automaticBackupPreferences.resetFailures()
            BackupFailureNotifier(app).cancel()
            automaticBackupScheduler.schedulePeriodic()
            automaticBackupScheduler.runNow()
            observeBackupWork()
        } else {
            automaticBackupScheduler.cancelAll()
            BackupFailureNotifier(app).cancel()
            automaticBackupPreferences.resetFailures()
        }
        refreshAutomaticBackup()
    }

    fun runAutomaticBackupNow() {
        automaticBackupScheduler.runNow()
        observeBackupWork()
    }

    fun ensureAutomaticBackupScheduled() {
        if (automaticBackupPreferences.state().enabled) {
            automaticBackupScheduler.ensurePeriodicIfEnabled()
            observeBackupWork()
        }
    }

    private fun observeBackupWork() {
        listOf(
            AutomaticBackupScheduler.IMMEDIATE_NAME,
            AutomaticBackupScheduler.PERIODIC_NAME,
        ).filterNot(backupWorkObservers::containsKey).forEach { name ->
            val observer = Observer<List<WorkInfo>> { infos ->
                if (infos.isNotEmpty()) refreshAutomaticBackup()
            }
            backupWorkObservers[name] = observer
            WorkManager.getInstance(app)
                .getWorkInfosForUniqueWorkLiveData(name)
                .observeForever(observer)
        }
    }

    private fun clearBackupWorkObservers() {
        if (backupWorkObservers.isEmpty()) return
        val workManager = WorkManager.getInstance(app)
        backupWorkObservers.forEach { (name, observer) ->
            workManager.getWorkInfosForUniqueWorkLiveData(name).removeObserver(observer)
        }
        backupWorkObservers.clear()
    }

    override fun onCleared() {
        clearBackupWorkObservers()
    }

    fun refreshAutomaticBackup() {
        automaticBackupRefresh?.cancel()
        automaticBackupRefresh = viewModelScope.launch(Dispatchers.IO) {
            val passphrase = runCatching { automaticBackupPassphrases.load() }.getOrNull()
            val hasPassphrase = passphrase != null
            passphrase?.fill('\u0000')
            ensureActive()
            _automaticBackup.value = readAutomaticBackup(hasPassphrase)
        }
    }

    private fun readAutomaticBackup(hasPassphrase: Boolean): AutomaticBackupUiState {
        val stored = automaticBackupPreferences.state()
        return AutomaticBackupUiState(
            enabled = stored.enabled,
            folderName = stored.folderName,
            hasFolder = stored.hasFolder,
            hasPassphrase = hasPassphrase,
            lastSuccessAt = stored.lastSuccessAt,
            lastAttemptAt = stored.lastAttemptAt,
            failureCount = stored.failureCount,
            lastError = stored.lastError,
        )
    }

    fun setDaySummaryEnabled(enabled: Boolean) {
        app.preferences.setDaySummaryEnabled(enabled)
        if (enabled) {
            scheduleDaySummary()
        } else {
            cancelDaySummaryAlarm()
            DaySummaryNotifications.cancel(app)
            HealthPreferences.clearDaySummaryPosted(app)
        }
    }

    fun setDaySummaryTime(time: LocalTime) {
        app.preferences.setDaySummaryTime(time)
        if (app.preferences.daySummary.value.enabled) {
            scheduleDaySummary()
        }
    }

    private fun scheduleDaySummary() {
        runCatching { DaySummaryScheduler(app).schedule() }
            .onFailure {
                Log.e("HealthViewModel", "Could not schedule the end-of-day summary", it)
            }
    }

    private fun cancelDaySummaryAlarm() {
        runCatching { DaySummaryScheduler(app).cancel() }
            .onFailure {
                Log.e("HealthViewModel", "Could not cancel the end-of-day summary", it)
            }
    }

    /** Re-evaluates today's summary after the app returns to the foreground. */
    fun refreshDaySummary() {
        viewModelScope.launch { refreshDaySummaryNow() }
    }

    private suspend fun refreshDaySummaryNow() {
        runCatching { DaySummaryRefresher.refresh(app, app, LocalDate.now(clock)) }
            .onFailure { Log.e("HealthViewModel", "Could not refresh the day summary", it) }
    }

    fun setLanguage(language: AppLanguage) {
        app.preferences.setLanguage(language)
        // Notification channels and content are built outside the activity, so refresh the
        // channel's localized name/description after the preference is durable.
        ReminderNotifications.ensureChannel(app)
        DaySummaryNotifications.ensureChannel(app)
    }

    /** Writes one whole-data `.hcb` backup. A null passphrase means an unprotected file. */
    fun exportBackup(
        uri: Uri,
        passphrase: CharArray?,
        onExported: (BackupPreview) -> Unit,
        onFailed: (Throwable) -> Unit,
    ) {
        viewModelScope.launch {
            try {
                val payload = withContext(Dispatchers.IO) { app.backup.snapshot() }
                withContext(Dispatchers.IO) {
                    val output = getApplication<Application>().contentResolver
                        .openOutputStream(uri, "wt")
                        ?: throw IOException("Could not open the selected file for writing")
                    output.use { app.backup.write(it, payload, passphrase) }
                }
                val preview = app.backup.preview(payload).copy(encrypted = passphrase != null)
                onExported(preview)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                onFailed(error)
            } finally {
                passphrase?.fill('\u0000')
            }
        }
    }

    /** Reads only the header, so the import dialog knows whether to ask for a passphrase. */
    fun inspectBackup(
        uri: Uri,
        onInspected: (Boolean) -> Unit,
        onFailed: (Throwable) -> Unit,
    ) {
        viewModelScope.launch {
            try {
                val encrypted = withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use {
                        app.backup.inspect(it).encrypted
                    } ?: throw IOException("Could not open the selected file")
                }
                onInspected(encrypted)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                onFailed(error)
            }
        }
    }

    /**
     * Decrypts and validates a backup and returns its counts without changing the database.
     */
    fun previewBackup(
        uri: Uri,
        passphrase: CharArray?,
        onPreview: (BackupPreview) -> Unit,
        onFailed: (Throwable) -> Unit,
    ) {
        viewModelScope.launch {
            try {
                val preview = withContext(Dispatchers.IO) {
                    val resolver = getApplication<Application>().contentResolver
                    val encrypted = resolver.openInputStream(uri)?.use {
                        app.backup.inspect(it).encrypted
                    } ?: throw IOException("Could not open the selected file")
                    val payload = resolver.openInputStream(uri)?.use {
                        app.backup.read(it, passphrase)
                    } ?: throw IOException("Could not open the selected file")
                    app.backup.preview(payload).copy(encrypted = encrypted)
                }
                onPreview(preview)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                onFailed(error)
            } finally {
                passphrase?.fill('\u0000')
            }
        }
    }

    /** Reads the whole file and merges it into this device in one transaction. */
    fun importBackup(
        uri: Uri,
        passphrase: CharArray?,
        onImported: (BackupImportCounts) -> Unit,
        onFailed: (Throwable) -> Unit,
    ) {
        viewModelScope.launch {
            try {
                val counts = withContext(Dispatchers.IO) {
                    val input = getApplication<Application>().contentResolver.openInputStream(uri)
                        ?: throw IOException("Could not open the selected file")
                    val payload = input.use { app.backup.read(it, passphrase) }
                    val imported = app.backup.import(payload)
                    // The import transaction has committed. Rebuild the alarm set for every
                    // imported medication; a failure must not turn a successful data import
                    // into a failed one.
                    runCatching { app.reminders.rescheduleAll() }
                        .onFailure { Log.e("HealthViewModel", "Could not reschedule reminders", it) }
                    refreshDaySummaryNow()
                    imported
                }
                onImported(counts)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                onFailed(error)
            } finally {
                passphrase?.fill('\u0000')
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
