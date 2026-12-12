package io.github.volt997.healthcenter.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.platform.LocalContext
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.data.reminders.ReminderNotifications
import io.github.volt997.healthcenter.domain.Medication
import io.github.volt997.healthcenter.domain.MedicationIntake
import io.github.volt997.healthcenter.domain.MetricType
import io.github.volt997.healthcenter.ui.components.HealthSnackbarHost
import io.github.volt997.healthcenter.ui.components.TestTags
import io.github.volt997.healthcenter.ui.components.TopBarTitle
import io.github.volt997.healthcenter.ui.editor.ReadingEditorScreen
import io.github.volt997.healthcenter.ui.format.LocalNow
import io.github.volt997.healthcenter.ui.format.rememberNow
import io.github.volt997.healthcenter.ui.history.HistoryScreen
import io.github.volt997.healthcenter.ui.medications.MedicationEditorScreen
import io.github.volt997.healthcenter.ui.medications.MedicationHistoryScreen
import io.github.volt997.healthcenter.ui.medications.MedicationsScreen
import io.github.volt997.healthcenter.ui.navigation.AppTab
import io.github.volt997.healthcenter.ui.navigation.HealthTabBar
import io.github.volt997.healthcenter.ui.settings.SettingsScreen
import io.github.volt997.healthcenter.ui.today.TodayScreen
import io.github.volt997.healthcenter.ui.trends.TrendsScreen
import kotlinx.coroutines.launch

/**
 * The single activity's content: one scaffold, five tab roots, and the services that every
 * tab shares. There is no navigation graph yet because there is exactly one level of
 * navigation; pushing a detail route should be a deliberate decision, not a default.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HealthCenterApp(
    viewModel: HealthViewModel = viewModel(),
    onLanguageChanged: () -> Unit = {},
    initialTab: AppTab = AppTab.TODAY,
    openMedsRequest: Int = 0,
    openSettingsRequest: Int = 0,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val editorOperation by viewModel.editorOperation.collectAsStateWithLifecycle()
    val medicationsState by viewModel.medicationsUiState.collectAsStateWithLifecycle()
    val medicationOperation by viewModel.medicationEditorOperation.collectAsStateWithLifecycle()
    val pendingMedicationIds by viewModel.pendingMedicationIds.collectAsStateWithLifecycle()
    val medicationActionFailed by viewModel.medicationActionFailed.collectAsStateWithLifecycle()
    val automaticBackup by viewModel.automaticBackup.collectAsStateWithLifecycle()
    val daySummary by viewModel.daySummary.collectAsStateWithLifecycle()
    var selectedTabName by rememberSaveable { mutableStateOf(initialTab.name) }
    var handledOpenMedsRequest by rememberSaveable { mutableIntStateOf(0) }
    var handledOpenSettingsRequest by rememberSaveable { mutableIntStateOf(0) }
    val selectedTab = AppTab.valueOf(selectedTabName)
    val tabStateHolder = rememberSaveableStateHolder()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    val context = LocalContext.current
    var notificationsAvailable by remember { mutableStateOf(ReminderNotifications.canPost(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsAvailable = ReminderNotifications.canPost(context)
                viewModel.refreshAutomaticBackup()
                viewModel.refreshDaySummary()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val readingSaved = stringResource(R.string.message_reading_saved)
    val saveFailed = stringResource(R.string.message_save_failed)
    val readingDeleted = stringResource(R.string.message_reading_deleted)
    val deleteFailed = stringResource(R.string.message_delete_failed)
    val allDeleted = stringResource(R.string.message_all_readings_deleted)
    val clearFailed = stringResource(R.string.message_clear_failed)
    val backupExported = stringResource(R.string.settings_backup_exported)
    val backupExportFailed = stringResource(R.string.settings_backup_export_failed)
    val backupImportFailed = stringResource(R.string.settings_backup_import_failed)
    val medicationSaved = stringResource(R.string.message_medication_saved)
    val medicationDeleted = stringResource(R.string.message_medication_deleted)
    val medicationSaveFailed = stringResource(R.string.message_medication_save_failed)
    val medicationDeleteFailed = stringResource(R.string.message_medication_delete_failed)
    val medicationArchiveFailed = stringResource(R.string.message_medication_archive_failed)
    val medicationArchived = stringResource(R.string.message_medication_archived)
    val medicationRestored = stringResource(R.string.message_medication_restored)
    val medicationActionFailedMessage = stringResource(R.string.message_medication_action_failed)
    val medicationDoseRemoved = stringResource(R.string.medication_dose_removed)
    val pastDoseRecorded = stringResource(R.string.past_dose_recorded)
    val undoLabel = stringResource(R.string.action_undo)

    var historyFilterName by rememberSaveable { mutableStateOf<String?>(null) }
    var trendMetricName by rememberSaveable { mutableStateOf(MetricType.BLOOD_PRESSURE.name) }
    var newMetricName by rememberSaveable { mutableStateOf<String?>(null) }
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var addingMedication by rememberSaveable { mutableStateOf(false) }
    var editingMedicationId by rememberSaveable { mutableStateOf<Long?>(null) }
    var historyId by rememberSaveable { mutableStateOf<Long?>(null) }
    val editingReading = editingId?.let { id -> state.readings.firstOrNull { it.id == id } }
    val defaultMetric = state.readings.firstOrNull()?.metric ?: MetricType.BLOOD_PRESSURE
    val editorOpen = newMetricName != null || editingReading != null
    val editingMedicationItem = editingMedicationId?.let { id -> medicationsState.itemFor(id) }
    val editingMedication = editingMedicationItem?.medication
    val medicationEditorOpen = addingMedication || editingMedication != null
    val historyItem = historyId?.let { id -> medicationsState.itemFor(id) }

    fun closeEditor() {
        newMetricName = null
        editingId = null
        viewModel.clearEditorOperation()
    }

    fun showMessage(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    fun removeDoseWithUndo(medication: Medication, intake: MedicationIntake) {
        viewModel.removeDose(medication, intake) { removed ->
            scope.launch {
                val result = snackbarHostState.showSnackbar(
                    message = medicationDoseRemoved,
                    actionLabel = undoLabel,
                    duration = SnackbarDuration.Short,
                )
                if (result == SnackbarResult.ActionPerformed) {
                    viewModel.restoreRemovedDose(removed)
                }
            }
        }
    }

    fun openNewReading(metric: MetricType = defaultMetric) {
        newMetricName = metric.name
        editingId = null
    }

    fun openReading(reading: io.github.volt997.healthcenter.domain.HealthReading) {
        editingId = reading.id
        newMetricName = null
    }

    fun openNewMedication() {
        addingMedication = true
        editingMedicationId = null
        viewModel.clearMedicationOperation()
    }

    fun openMedication(medication: Medication) {
        editingMedicationId = medication.id
        addingMedication = false
        viewModel.clearMedicationOperation()
    }

    fun closeMedicationEditor() {
        addingMedication = false
        editingMedicationId = null
        viewModel.clearMedicationOperation()
    }

    // A warm notification tap arrives through onNewIntent. Consume it once and dismiss any
    // detail screen that would otherwise stay in front of the Meds tab. Do not interrupt an
    // in-flight save.
    LaunchedEffect(openMedsRequest) {
        if (openMedsRequest > handledOpenMedsRequest) {
            handledOpenMedsRequest = openMedsRequest
            if (!editorOperation.inProgress) closeEditor()
            if (!medicationOperation.inProgress) closeMedicationEditor()
            historyId = null
            selectedTabName = AppTab.MEDICATIONS.name
        }
    }

    LaunchedEffect(automaticBackup.enabled) {
        if (automaticBackup.enabled) viewModel.ensureAutomaticBackupScheduled()
    }

    LaunchedEffect(openSettingsRequest) {
        if (openSettingsRequest > handledOpenSettingsRequest) {
            handledOpenSettingsRequest = openSettingsRequest
            if (!editorOperation.inProgress) closeEditor()
            if (!medicationOperation.inProgress) closeMedicationEditor()
            historyId = null
            selectedTabName = AppTab.SETTINGS.name
            viewModel.refreshAutomaticBackup()
        }
    }

    LaunchedEffect(editorOperation.completion) {
        when (editorOperation.completion) {
            EditorCompletion.SAVED -> {
                closeEditor()
                showMessage(readingSaved)
            }

            EditorCompletion.DELETED -> {
                closeEditor()
                showMessage(readingDeleted)
            }

            EditorCompletion.ARCHIVED -> Unit
            null -> Unit
        }
    }

    LaunchedEffect(editingId, state.isLoading) {
        if (!state.isLoading && editingId != null && editingReading == null) {
            closeEditor()
        }
    }

    LaunchedEffect(medicationOperation.completion) {
        when (medicationOperation.completion) {
            EditorCompletion.SAVED -> {
                closeMedicationEditor()
                showMessage(medicationSaved)
            }

            EditorCompletion.DELETED -> {
                closeMedicationEditor()
                showMessage(medicationDeleted)
            }

            EditorCompletion.ARCHIVED -> {
                closeMedicationEditor()
                showMessage(medicationArchived)
            }

            null -> Unit
        }
    }

    LaunchedEffect(medicationActionFailed) {
        if (medicationActionFailed) {
            showMessage(medicationActionFailedMessage)
            viewModel.clearMedicationActionError()
        }
    }

    LaunchedEffect(editingMedicationId, medicationsState.isLoading, editingMedication) {
        if (
            !medicationsState.isLoading &&
            editingMedicationId != null &&
            editingMedication == null
        ) {
            closeMedicationEditor()
        }
    }

    LaunchedEffect(historyId, medicationsState.isLoading, historyItem) {
        if (
            !medicationsState.isLoading &&
            historyId != null &&
            historyItem == null
        ) {
            historyId = null
        }
    }

    if (editorOpen) {
        ReadingEditorScreen(
            initial = editingReading,
            initialMetric = newMetricName?.let(MetricType::valueOf) ?: defaultMetric,
            units = state.units,
            isSaving = editorOperation.inProgress,
            saveError = when (editorOperation.error) {
                EditorError.SAVE -> saveFailed
                EditorError.DELETE -> deleteFailed
                EditorError.ARCHIVE -> null
                null -> null
            },
            onBack = { if (!editorOperation.inProgress) closeEditor() },
            onSave = viewModel::save,
            onDelete = viewModel::delete,
        )
        return
    }

    if (medicationEditorOpen) {
        MedicationEditorScreen(
            initial = editingMedication,
            isSaving = medicationOperation.inProgress,
            saveError = when (medicationOperation.error) {
                EditorError.SAVE -> medicationSaveFailed
                EditorError.DELETE -> medicationDeleteFailed
                EditorError.ARCHIVE -> medicationArchiveFailed
                null -> null
            },
            doseCount = editingMedicationItem?.doseCount ?: 0,
            onBack = { if (!medicationOperation.inProgress) closeMedicationEditor() },
            onSave = viewModel::saveMedication,
            onArchive = viewModel::archiveMedication,
            onDelete = viewModel::deleteMedication,
            onNotificationAvailabilityChanged = { notificationsAvailable = it },
        )
        return
    }

    if (historyId != null && historyItem != null) {
        val archived = historyItem.medication.isArchived
        MedicationHistoryScreen(
            medication = historyItem.medication,
            item = historyItem,
            onBack = { historyId = null },
            onRestore = if (archived) {
                {
                    viewModel.restoreMedication(
                        medication = historyItem.medication,
                        onRestored = {
                            historyId = null
                            showMessage(medicationRestored)
                        },
                        onFailed = { showMessage(medicationActionFailedMessage) },
                    )
                }
            } else {
                null
            },
            onChangeTime = if (archived) {
                null
            } else {
                { intake, instant ->
                    viewModel.changeDoseTime(historyItem.medication, intake, instant)
                }
            },
            onRemoveDose = if (archived) {
                null
            } else {
                { intake -> removeDoseWithUndo(historyItem.medication, intake) }
            },
        )
        return
    }

    BackHandler(enabled = selectedTab != AppTab.TODAY) {
        selectedTabName = AppTab.TODAY.name
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { HealthSnackbarHost(snackbarHostState) },
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    TopBarTitle(text = stringResource(selectedTab.labelRes))
                },
                actions = {
                    when (selectedTab) {
                        AppTab.HISTORY, AppTab.TRENDS -> {
                            IconButton(
                                onClick = {
                                    openNewReading(
                                        if (selectedTab == AppTab.TRENDS) {
                                            MetricType.valueOf(trendMetricName)
                                        } else {
                                            defaultMetric
                                        },
                                    )
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = stringResource(
                                        R.string.action_log_reading,
                                    ),
                                )
                            }
                        }

                        AppTab.MEDICATIONS -> {
                            IconButton(
                                onClick = ::openNewMedication,
                                modifier = Modifier.testTag(TestTags.MEDS_ADD),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = stringResource(
                                        R.string.action_add_medication,
                                    ),
                                )
                            }
                        }

                        else -> Unit
                    }
                },
            )
        },
        bottomBar = {
            HealthTabBar(
                selected = selectedTab,
                onSelect = { selectedTabName = it.name },
            )
        },
    ) { innerPadding ->
        CompositionLocalProvider(LocalNow provides rememberNow()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            tabStateHolder.SaveableStateProvider(selectedTab.name) {
            when (selectedTab) {
                AppTab.TODAY -> TodayScreen(
                    state = state,
                    onLog = { openNewReading() },
                    onOpenTrend = {
                        trendMetricName = it.name
                        selectedTabName = AppTab.TRENDS.name
                    },
                )
                AppTab.HISTORY -> HistoryScreen(
                    state = state,
                    selectedMetric = historyFilterName?.let(MetricType::valueOf),
                    onSelectMetric = { historyFilterName = it?.name },
                    onOpenReading = { openReading(it) },
                )
                AppTab.TRENDS -> TrendsScreen(
                    state = state,
                    selectedMetric = MetricType.valueOf(trendMetricName),
                    onSelectMetric = { trendMetricName = it.name },
                    onOpenReading = { openReading(it) },
                    onLog = { openNewReading(it) },
                )
                AppTab.MEDICATIONS -> MedicationsScreen(
                    state = medicationsState,
                    pendingMedicationIds = pendingMedicationIds,
                    onAdd = ::openNewMedication,
                    onEdit = { openMedication(it) },
                    onOpenArchived = { historyId = it.id },
                    onOpenHistory = { historyId = it.id },
                    notificationsAvailable = notificationsAvailable,
                    onMark = viewModel::markDose,
                    onChangeTime = viewModel::changeDoseTime,
                    onRemoveDose = ::removeDoseWithUndo,
                    onMarkPastDose = { medication, date, slot, instant ->
                        viewModel.markPastDose(medication, date, slot, instant) {
                            showMessage(pastDoseRecorded)
                        }
                    },
                )
                AppTab.SETTINGS -> SettingsScreen(
                    state = state,
                    onLanguage = { language ->
                        if (language != state.language) {
                            viewModel.setLanguage(language)
                            onLanguageChanged()
                        }
                    },
                    onGlucoseUnit = viewModel::setGlucoseUnit,
                    onWeightUnit = viewModel::setWeightUnit,
                    onExportBackup = { uri, passphrase ->
                        viewModel.exportBackup(
                            uri = uri,
                            passphrase = passphrase,
                            onExported = { showMessage(backupExported) },
                            onFailed = { showMessage(backupExportFailed) },
                        )
                    },
                    onImportBackup = { uri, passphrase ->
                        viewModel.importBackup(
                            uri = uri,
                            passphrase = passphrase,
                            onImported = { counts ->
                                val imported = resources.getString(
                                    R.string.settings_backup_imported,
                                    counts.readingsAdded,
                                    counts.medicationsAdded,
                                    counts.dosesAdded,
                                )
                                showMessage(
                                    if (
                                        counts.medicationsWithReminders > 0 &&
                                        !ReminderNotifications.canPost(context)
                                    ) {
                                        imported + " " + resources.getString(
                                            R.string.settings_backup_reminders_notifications_off,
                                        )
                                    } else {
                                        imported
                                    },
                                )
                            },
                            onFailed = { showMessage(backupImportFailed) },
                        )
                    },
                    automaticBackup = automaticBackup,
                    onAutomaticBackupFolder = viewModel::setAutomaticBackupFolder,
                    onAutomaticBackupPassphrase = viewModel::saveAutomaticBackupPassphrase,
                    onAutomaticBackupEnabled = viewModel::setAutomaticBackupEnabled,
                    onAutomaticBackupNow = viewModel::runAutomaticBackupNow,
                    scrollToAutomaticBackupRequest = openSettingsRequest,
                    onDeleteAll = {
                        viewModel.clearAll(
                            onCleared = {
                                showMessage(allDeleted)
                            },
                            onFailed = {
                                showMessage(clearFailed)
                            },
                        )
                    },
                    medicationCount = medicationsState.active.size +
                        medicationsState.archived.size,
                    daySummary = daySummary,
                    onDaySummaryEnabled = viewModel::setDaySummaryEnabled,
                    onDaySummaryTime = viewModel::setDaySummaryTime,
                )
            }
            }
        }
        }
    }
}
