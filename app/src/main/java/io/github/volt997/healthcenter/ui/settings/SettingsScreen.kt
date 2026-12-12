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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.volt997.healthcenter.BuildConfig
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.data.DaySummarySettings
import io.github.volt997.healthcenter.domain.AppLanguage
import io.github.volt997.healthcenter.domain.BackupContainer
import io.github.volt997.healthcenter.domain.GlucoseUnit
import io.github.volt997.healthcenter.domain.WeightUnit
import io.github.volt997.healthcenter.ui.AutomaticBackupUiState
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
import java.time.LocalTime

/**
 * The narrow settings surface: units, the record's local ownership, and deletion.
 *
 * There is no account toggle and no cloud switch to fill the screen. Health Center itself
 * exposes no network path; the optional automatic backup writes only to a folder the user
 * chooses, which a cloud provider may synchronize.
 */
@Composable
fun SettingsScreen(
    state: HealthUiState,
    onLanguage: (AppLanguage) -> Unit,
    onGlucoseUnit: (GlucoseUnit) -> Unit,
    onWeightUnit: (WeightUnit) -> Unit,
    onExportBackup: (Uri, CharArray?) -> Unit,
    onImportBackup: (Uri, CharArray?) -> Unit,
    automaticBackup: AutomaticBackupUiState,
    onAutomaticBackupFolder: (Uri, String?) -> Unit,
    onAutomaticBackupPassphrase: suspend (CharArray) -> Boolean,
    onAutomaticBackupEnabled: (Boolean) -> Unit,
    onAutomaticBackupNow: () -> Unit,
    onDeleteAll: () -> Unit,
    medicationCount: Int,
    modifier: Modifier = Modifier,
    daySummary: DaySummarySettings = DaySummarySettings(),
    onDaySummaryEnabled: (Boolean) -> Unit = {},
    onDaySummaryTime: (LocalTime) -> Unit = {},
    scrollToAutomaticBackupRequest: Int = 0,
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
    var showExportDialog by rememberSaveable { mutableStateOf(false) }
    var exportProtect by rememberSaveable { mutableStateOf(true) }
    var exportPassphrase by remember { mutableStateOf("") }
    var exportConfirmation by remember { mutableStateOf("") }
    var exportRiskAccepted by rememberSaveable { mutableStateOf(false) }
    var exportError by rememberSaveable { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<Uri?>(null) }
    var importPassphrase by remember { mutableStateOf("") }
    var pendingExportPassphrase by remember { mutableStateOf<CharArray?>(null) }
    val settingsListState = rememberLazyListState()
    LaunchedEffect(scrollToAutomaticBackupRequest) {
        if (scrollToAutomaticBackupRequest > 0) {
            // Items before the automatic section: language header/item, units header,
            // glucose item, weight item, notifications header and the day summary card.
            settingsListState.animateScrollToItem(AUTOMATIC_BACKUP_HEADER_INDEX)
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(BackupContainer.MIME_TYPE),
    ) { uri ->
        val passphrase = pendingExportPassphrase
        pendingExportPassphrase = null
        if (uri != null) {
            onExportBackup(uri, passphrase)
        } else {
            passphrase?.fill('\u0000')
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            importPassphrase = ""
            pendingImport = uri
        }
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text(stringResource(R.string.settings_export_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.toggleable(
                            value = exportProtect,
                            role = Role.Checkbox,
                            onValueChange = {
                                exportProtect = it
                                exportError = false
                            },
                        ),
                    ) {
                        Checkbox(checked = exportProtect, onCheckedChange = null)
                        Text(stringResource(R.string.settings_export_protect))
                    }
                    if (exportProtect) {
                        OutlinedTextField(
                            value = exportPassphrase,
                            onValueChange = {
                                exportPassphrase = it
                                exportError = false
                            },
                            label = { Text(stringResource(R.string.settings_export_passphrase)) },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            isError = exportError,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = exportConfirmation,
                            onValueChange = {
                                exportConfirmation = it
                                exportError = false
                            },
                            label = {
                                Text(stringResource(R.string.settings_export_passphrase_confirm))
                            },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            isError = exportError,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = stringResource(R.string.settings_export_passphrase_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (exportError) {
                            Text(
                                text = stringResource(R.string.settings_export_passphrase_error),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.settings_export_unprotected_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.toggleable(
                                value = exportRiskAccepted,
                                role = Role.Checkbox,
                                onValueChange = { exportRiskAccepted = it },
                            ),
                        ) {
                            Checkbox(checked = exportRiskAccepted, onCheckedChange = null)
                            Text(
                                text = stringResource(R.string.settings_export_unprotected_confirm),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (exportProtect) {
                            if (
                                exportPassphrase.length < BackupContainer.MIN_PASSPHRASE_LENGTH ||
                                exportPassphrase != exportConfirmation
                            ) {
                                exportError = true
                            } else {
                                pendingExportPassphrase = exportPassphrase.toCharArray()
                                showExportDialog = false
                                exportLauncher.launch("health-center-backup-${LocalDate.now()}.hcb")
                                exportPassphrase = ""
                                exportConfirmation = ""
                            }
                        } else if (exportRiskAccepted) {
                            pendingExportPassphrase = null
                            showExportDialog = false
                            exportLauncher.launch("health-center-backup-${LocalDate.now()}.hcb")
                        }
                    },
                ) {
                    Text(stringResource(R.string.settings_export_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showExportDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    pendingImport?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text(stringResource(R.string.settings_import_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.settings_import_dialog_body))
                    OutlinedTextField(
                        value = importPassphrase,
                        onValueChange = { importPassphrase = it },
                        label = { Text(stringResource(R.string.settings_import_passphrase)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = stringResource(R.string.settings_import_passphrase_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val passphrase = importPassphrase
                            .takeIf { it.isNotEmpty() }
                            ?.toCharArray()
                        pendingImport = null
                        importPassphrase = ""
                        onImportBackup(uri, passphrase)
                    },
                ) {
                    Text(stringResource(R.string.settings_import_data_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImport = null }) {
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

    LazyColumn(
        state = settingsListState,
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

        item(key = "notifications_header") {
            SectionHeader(
                text = stringResource(R.string.settings_notifications),
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        item(key = "day_summary") {
            DaySummarySection(
                settings = daySummary,
                onEnabled = onDaySummaryEnabled,
                onTime = onDaySummaryTime,
            )
        }

        item(key = "automatic_backup_header") {
            SectionHeader(
                text = stringResource(R.string.settings_automatic_backup),
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        item(key = "automatic_backup") {
            AutomaticBackupSection(
                state = automaticBackup,
                onFolder = onAutomaticBackupFolder,
                onPassphrase = onAutomaticBackupPassphrase,
                onEnabled = onAutomaticBackupEnabled,
                onBackupNow = onAutomaticBackupNow,
            )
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
            val hasData = state.readings.isNotEmpty() || medicationCount > 0
            AppRow(
                headline = stringResource(R.string.settings_export_data),
                supporting = if (hasData) {
                    stringResource(R.string.settings_export_data_hint)
                } else {
                    stringResource(R.string.settings_export_data_empty)
                },
                leading = {
                    IconTile(
                        icon = Icons.Filled.FileDownload,
                        accent = TileAccent.Sky,
                    )
                },
                trailing = if (hasData) {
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
                onClick = if (hasData) {
                    { showExportDialog = true }
                } else {
                    null
                },
                onClickLabel = stringResource(R.string.settings_export_data),
                testTag = TestTags.SETTINGS_EXPORT,
            )
        }
        item(key = "import") {
            AppRow(
                headline = stringResource(R.string.settings_import_data),
                supporting = stringResource(R.string.settings_import_data_hint),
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
                onClick = {
                    importLauncher.launch(arrayOf(BackupContainer.MIME_TYPE, "*/*"))
                },
                onClickLabel = stringResource(R.string.settings_import_data),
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

private const val AUTOMATIC_BACKUP_HEADER_INDEX = 7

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

