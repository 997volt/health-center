package io.github.volt997.healthcenter.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.domain.MetricType
import io.github.volt997.healthcenter.domain.ReadingCsv
import io.github.volt997.healthcenter.ui.components.HealthSnackbarHost
import io.github.volt997.healthcenter.ui.components.TopBarTitle
import io.github.volt997.healthcenter.ui.editor.ReadingEditorScreen
import io.github.volt997.healthcenter.ui.format.LocalNow
import io.github.volt997.healthcenter.ui.format.rememberNow
import io.github.volt997.healthcenter.ui.history.HistoryScreen
import io.github.volt997.healthcenter.ui.navigation.AppTab
import io.github.volt997.healthcenter.ui.navigation.HealthTabBar
import io.github.volt997.healthcenter.ui.settings.SettingsScreen
import io.github.volt997.healthcenter.ui.today.TodayScreen
import io.github.volt997.healthcenter.ui.trends.TrendsScreen
import kotlinx.coroutines.launch

/**
 * The single activity's content: one scaffold, four tab roots, and the services that every
 * tab shares. There is no navigation graph yet because there is exactly one level of
 * navigation; pushing a detail route should be a deliberate decision, not a default.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HealthCenterApp(
    viewModel: HealthViewModel = viewModel(),
    onLanguageChanged: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val editorOperation by viewModel.editorOperation.collectAsStateWithLifecycle()
    var selectedTabName by rememberSaveable { mutableStateOf(AppTab.TODAY.name) }
    val selectedTab = AppTab.valueOf(selectedTabName)
    val tabStateHolder = rememberSaveableStateHolder()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val readingSaved = stringResource(R.string.message_reading_saved)
    val saveFailed = stringResource(R.string.message_save_failed)
    val readingDeleted = stringResource(R.string.message_reading_deleted)
    val deleteFailed = stringResource(R.string.message_delete_failed)
    val allDeleted = stringResource(R.string.message_all_readings_deleted)
    val clearFailed = stringResource(R.string.message_clear_failed)
    val readingsExported = stringResource(R.string.message_exported)
    val exportFailed = stringResource(R.string.message_export_failed)
    val importFailed = stringResource(R.string.message_import_failed)

    var historyFilterName by rememberSaveable { mutableStateOf<String?>(null) }
    var trendMetricName by rememberSaveable { mutableStateOf(MetricType.BLOOD_PRESSURE.name) }
    var newMetricName by rememberSaveable { mutableStateOf<String?>(null) }
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var importResult by remember { mutableStateOf<ReadingCsv.CsvImportResult?>(null) }
    val editingReading = editingId?.let { id -> state.readings.firstOrNull { it.id == id } }
    val defaultMetric = state.readings.firstOrNull()?.metric ?: MetricType.BLOOD_PRESSURE
    val editorOpen = newMetricName != null || editingReading != null

    fun closeEditor() {
        newMetricName = null
        editingId = null
        viewModel.clearEditorOperation()
    }

    fun showMessage(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    fun openNewReading(metric: MetricType = defaultMetric) {
        newMetricName = metric.name
        editingId = null
    }

    fun openReading(reading: io.github.volt997.healthcenter.domain.HealthReading) {
        editingId = reading.id
        newMetricName = null
    }

    val importMessage = importResult?.let { result ->
        val base = pluralStringResource(
            R.plurals.message_imported,
            result.imported,
            result.imported,
        )
        if (result.skipped > 0) {
            "$base ${pluralStringResource(R.plurals.message_import_skipped, result.skipped, result.skipped)}"
        } else {
            base
        }
    }
    LaunchedEffect(importMessage) {
        if (importMessage != null) {
            showMessage(importMessage)
            importResult = null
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

            null -> Unit
        }
    }

    LaunchedEffect(editingId, state.isLoading) {
        if (!state.isLoading && editingId != null && editingReading == null) {
            closeEditor()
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
                null -> null
            },
            onBack = { if (!editorOperation.inProgress) closeEditor() },
            onSave = viewModel::save,
            onDelete = viewModel::delete,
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
                    if (selectedTab == AppTab.HISTORY || selectedTab == AppTab.TRENDS) {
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
                                contentDescription = stringResource(R.string.action_log_reading),
                            )
                        }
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
                    onOpenReading = { openReading(it) },
                    onOpenHistory = { selectedTabName = AppTab.HISTORY.name },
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
                    onExport = { uri ->
                        viewModel.exportCsv(
                            uri = uri,
                            readings = state.readings,
                            onExported = { showMessage(readingsExported) },
                            onFailed = { showMessage(exportFailed) },
                        )
                    },
                    onImport = { uri ->
                        viewModel.importCsv(
                            uri = uri,
                            onImported = { importResult = it },
                            onFailed = { showMessage(importFailed) },
                        )
                    },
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
                )
            }
            }
        }
        }
    }
}
