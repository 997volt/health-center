package io.github.volt997.healthcenter.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.volt997.healthcenter.BuildConfig
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.domain.AppLanguage
import io.github.volt997.healthcenter.domain.GlucoseUnit
import io.github.volt997.healthcenter.domain.WeightUnit
import io.github.volt997.healthcenter.ui.HealthUiState
import io.github.volt997.healthcenter.ui.components.AppCard
import io.github.volt997.healthcenter.ui.components.AppFilterChip
import io.github.volt997.healthcenter.ui.components.AppRow
import io.github.volt997.healthcenter.ui.components.CenteredMessage
import io.github.volt997.healthcenter.ui.components.IconTile
import io.github.volt997.healthcenter.ui.components.SectionHeader
import io.github.volt997.healthcenter.ui.components.TestTags
import io.github.volt997.healthcenter.ui.theme.Crimson
import io.github.volt997.healthcenter.ui.theme.TileAccent
import java.time.LocalDate

/**
 * The narrow settings surface: units, the record's local ownership, and deletion.
 *
 * There is no account toggle and no cloud switch to fill the screen. The whole privacy
 * model is that there is nowhere for the data to go, and this screen says so once.
 */
@Composable
fun SettingsScreen(
    state: HealthUiState,
    onLanguage: (AppLanguage) -> Unit,
    onGlucoseUnit: (GlucoseUnit) -> Unit,
    onWeightUnit: (WeightUnit) -> Unit,
    onExport: (Uri) -> Unit,
    onImport: (Uri) -> Unit,
    onDeleteAll: () -> Unit,
    medicationCount: Int,
    onExportMedications: (Uri) -> Unit,
    onImportMedications: (Uri) -> Unit,
    onDeleteAllMedications: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.isLoading) {
        CenteredMessage(
            text = stringResource(R.string.loading_readings),
            modifier = modifier,
            showSpinner = true,
        )
        return
    }

    var confirmingDelete by rememberSaveable { mutableStateOf(false) }
    var confirmingDeleteMedications by rememberSaveable { mutableStateOf(false) }
    var confirmingImportMedications by rememberSaveable { mutableStateOf(false) }
    var confirmingImport by rememberSaveable { mutableStateOf(false) }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(CSV_MIME_TYPE),
    ) { uri -> if (uri != null) onExport(uri) }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) onImport(uri) }
    val medicationExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(CSV_MIME_TYPE),
    ) { uri -> if (uri != null) onExportMedications(uri) }
    val medicationImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) onImportMedications(uri) }

    if (confirmingImport) {
        AlertDialog(
            onDismissRequest = { confirmingImport = false },
            title = { Text(stringResource(R.string.settings_import_confirm_title)) },
            text = { Text(stringResource(R.string.settings_import_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingImport = false
                        importLauncher.launch(CSV_MIME_TYPES)
                    },
                ) {
                    Text(stringResource(R.string.settings_import_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingImport = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (confirmingDelete) {
        DeleteAllDialog(
            title = stringResource(R.string.settings_delete_dialog_title),
            body = pluralStringResource(
                R.plurals.settings_delete_dialog_body,
                state.readings.size,
                state.readings.size,
            ),
            confirmLabel = stringResource(R.string.settings_delete_confirm),
            onDismiss = { confirmingDelete = false },
            onConfirm = {
                confirmingDelete = false
                onDeleteAll()
            },
        )
    }

    if (confirmingImportMedications) {
        AlertDialog(
            onDismissRequest = { confirmingImportMedications = false },
            title = { Text(stringResource(R.string.settings_import_medications_confirm_title)) },
            text = { Text(stringResource(R.string.settings_import_medications_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingImportMedications = false
                        medicationImportLauncher.launch(CSV_MIME_TYPES)
                    },
                ) {
                    Text(stringResource(R.string.settings_import_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingImportMedications = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (confirmingDeleteMedications) {
        DeleteAllDialog(
            title = stringResource(R.string.settings_delete_medications_dialog_title),
            body = pluralStringResource(
                R.plurals.settings_delete_medications_dialog_body,
                medicationCount,
                medicationCount,
            ),
            confirmLabel = stringResource(R.string.settings_delete_medications_confirm),
            onDismiss = { confirmingDeleteMedications = false },
            onConfirm = {
                confirmingDeleteMedications = false
                onDeleteAllMedications()
            },
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag(TestTags.SETTINGS_LIST),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "language_header") {
            SectionHeader(
                text = stringResource(R.string.settings_language),
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        item(key = "language") {
            ChoiceCard(
                title = stringResource(R.string.settings_language_choice),
                hint = stringResource(R.string.settings_language_hint),
            ) {
                AppLanguage.entries.forEach { language ->
                    AppFilterChip(
                        selected = state.language == language,
                        onClick = { onLanguage(language) },
                        label = language.label(),
                        testTag = language.testTag(),
                    )
                }
            }
        }

        item(key = "units_header") {
            SectionHeader(text = stringResource(R.string.settings_units), modifier = Modifier.padding(top = 8.dp))
        }
        item(key = "glucose_unit") {
            ChoiceCard(
                title = stringResource(R.string.metric_blood_glucose),
                hint = stringResource(R.string.settings_glucose_hint),
            ) {
                GlucoseUnit.entries.forEach { unit ->
                    AppFilterChip(
                        selected = state.units.glucose == unit,
                        onClick = { onGlucoseUnit(unit) },
                        label = unit.label,
                    )
                }
            }
        }
        item(key = "weight_unit") {
            ChoiceCard(
                title = stringResource(R.string.metric_weight),
                hint = stringResource(R.string.settings_weight_hint),
            ) {
                WeightUnit.entries.forEach { unit ->
                    AppFilterChip(
                        selected = state.units.weight == unit,
                        onClick = { onWeightUnit(unit) },
                        label = unit.label,
                    )
                }
            }
        }

        item(key = "data_header") {
            SectionHeader(text = stringResource(R.string.settings_data))
        }
        item(key = "ownership") {
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(
                        icon = Icons.Filled.Lock,
                        accent = TileAccent.Teal,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.settings_on_device),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = stringResource(R.string.settings_on_device_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.padding(vertical = 14.dp),
                )
                Text(
                    text = pluralStringResource(
                        R.plurals.settings_saved_count,
                        state.readings.size,
                        state.readings.size,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        item(key = "export") {
            val hasReadings = state.readings.isNotEmpty()
            AppRow(
                headline = stringResource(R.string.settings_export),
                supporting = if (hasReadings) {
                    stringResource(R.string.settings_export_hint)
                } else {
                    stringResource(R.string.settings_export_empty)
                },
                leading = {
                    IconTile(
                        icon = Icons.Filled.FileDownload,
                        accent = TileAccent.Sky,
                    )
                },
                trailing = if (hasReadings) {
                    {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    null
                },
                onClick = if (hasReadings) {
                    { exportLauncher.launch("health-center-${LocalDate.now()}.csv") }
                } else {
                    null
                },
                onClickLabel = stringResource(R.string.settings_export),
                testTag = TestTags.SETTINGS_EXPORT,
            )
        }
        item(key = "import") {
            AppRow(
                headline = stringResource(R.string.settings_import),
                supporting = stringResource(R.string.settings_import_hint),
                leading = {
                    IconTile(
                        icon = Icons.Filled.FileUpload,
                        accent = TileAccent.Teal,
                    )
                },
                trailing = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                onClick = { confirmingImport = true },
                onClickLabel = stringResource(R.string.settings_import),
                testTag = TestTags.SETTINGS_IMPORT,
            )
        }
        item(key = "delete_all") {
            val hasReadings = state.readings.isNotEmpty()
            AppRow(
                headline = stringResource(R.string.settings_delete_all),
                supporting = if (hasReadings) {
                    stringResource(R.string.settings_delete_all_hint)
                } else {
                    stringResource(R.string.settings_delete_all_empty)
                },
                leading = {
                    IconTile(
                        icon = Icons.Filled.DeleteForever,
                        accent = TileAccent.Coral,
                    )
                },
                trailing = if (hasReadings) {
                    {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = Crimson,
                        )
                    }
                } else {
                    null
                },
                onClick = if (hasReadings) {
                    { confirmingDelete = true }
                } else {
                    null
                },
                onClickLabel = stringResource(R.string.settings_delete_all),
                headlineColor = if (hasReadings) Crimson else MaterialTheme.colorScheme.onSurface,
                testTag = TestTags.SETTINGS_CLEAR,
            )
        }
        item(key = "medications_header") {
            SectionHeader(
                text = stringResource(R.string.settings_medications),
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        item(key = "export_medications") {
            val hasMedications = medicationCount > 0
            AppRow(
                headline = stringResource(R.string.settings_export_medications),
                supporting = if (hasMedications) {
                    stringResource(R.string.settings_export_medications_hint)
                } else {
                    stringResource(R.string.settings_export_medications_empty)
                },
                leading = {
                    IconTile(
                        icon = Icons.Filled.FileDownload,
                        accent = TileAccent.Teal,
                    )
                },
                trailing = if (hasMedications) {
                    {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    null
                },
                onClick = if (hasMedications) {
                    {
                        medicationExportLauncher.launch(
                            "health-center-medications-${LocalDate.now()}.csv",
                        )
                    }
                } else {
                    null
                },
                onClickLabel = stringResource(R.string.settings_export_medications),
                testTag = TestTags.SETTINGS_EXPORT_MEDICATIONS,
            )
        }
        item(key = "import_medications") {
            AppRow(
                headline = stringResource(R.string.settings_import_medications),
                supporting = stringResource(R.string.settings_import_medications_hint),
                leading = {
                    IconTile(
                        icon = Icons.Filled.FileUpload,
                        accent = TileAccent.Teal,
                    )
                },
                trailing = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                onClick = { confirmingImportMedications = true },
                onClickLabel = stringResource(R.string.settings_import_medications),
                testTag = TestTags.SETTINGS_IMPORT_MEDICATIONS,
            )
        }
        item(key = "delete_all_medications") {
            val hasMedications = medicationCount > 0
            AppRow(
                headline = stringResource(R.string.settings_delete_medications),
                supporting = if (hasMedications) {
                    stringResource(R.string.settings_delete_medications_hint)
                } else {
                    stringResource(R.string.settings_delete_medications_empty)
                },
                leading = {
                    IconTile(
                        icon = Icons.Filled.Medication,
                        accent = TileAccent.Coral,
                    )
                },
                trailing = if (hasMedications) {
                    {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = Crimson,
                        )
                    }
                } else {
                    null
                },
                onClick = if (hasMedications) {
                    { confirmingDeleteMedications = true }
                } else {
                    null
                },
                onClickLabel = stringResource(R.string.settings_delete_medications),
                headlineColor = if (hasMedications) Crimson else MaterialTheme.colorScheme.onSurface,
                testTag = TestTags.SETTINGS_CLEAR_MEDICATIONS,
            )
        }

        item(key = "about_header") {
            SectionHeader(text = stringResource(R.string.settings_about))
        }
        item(key = "about") {
            AppCard {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Text(
                    text = stringResource(R.string.settings_about_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
                Text(
                    text = stringResource(R.string.settings_no_network),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChoiceCard(
    title: String,
    hint: String,
    chips: @Composable () -> Unit,
) {
    AppCard {
        Text(text = title, style = MaterialTheme.typography.titleMedium)
        Text(
            text = hint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp),
        )
        FlowRow(
            modifier = Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            chips()
        }
    }
}

@Composable
private fun AppLanguage.label(): String = stringResource(
    when (this) {
        AppLanguage.SYSTEM -> R.string.language_system
        AppLanguage.ENGLISH -> R.string.language_english
        AppLanguage.POLISH -> R.string.language_polish
    },
)

private fun AppLanguage.testTag(): String = TestTags.SETTINGS_LANGUAGE_PREFIX + name

@Composable
private fun DeleteAllDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = confirmLabel,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

private const val CSV_MIME_TYPE = "text/csv"

private val CSV_MIME_TYPES = arrayOf(
    "text/csv",
    "text/comma-separated-values",
    "text/plain",
    "application/octet-stream",
)
