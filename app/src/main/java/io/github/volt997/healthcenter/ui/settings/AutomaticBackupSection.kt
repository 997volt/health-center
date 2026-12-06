package io.github.volt997.healthcenter.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.documentfile.provider.DocumentFile
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.data.automaticbackup.BackupFailureNotifier
import io.github.volt997.healthcenter.domain.BackupContainer
import io.github.volt997.healthcenter.ui.AutomaticBackupUiState
import io.github.volt997.healthcenter.ui.components.AppCard
import io.github.volt997.healthcenter.ui.components.AppRow
import io.github.volt997.healthcenter.ui.components.IconTile
import io.github.volt997.healthcenter.ui.components.TestTags
import io.github.volt997.healthcenter.ui.theme.TileAccent
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AutomaticBackupSection(
    state: AutomaticBackupUiState,
    onFolder: (Uri, String?) -> Unit,
    onPassphrase: suspend (CharArray) -> Boolean,
    onEnabled: (Boolean) -> Unit,
    onBackupNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var folderError by rememberSaveable { mutableStateOf(false) }
    var showPassphraseDialog by rememberSaveable { mutableStateOf(false) }
    var failureNotificationsAllowed by remember {
        mutableStateOf(BackupFailureNotifier(context).canNotify())
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                failureNotificationsAllowed = BackupFailureNotifier(context).canNotify()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        failureNotificationsAllowed = BackupFailureNotifier(context).canNotify()
    }
    fun requestFailureNotificationsIfNeeded() {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            runCatching {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
    fun updateEnabled(enabled: Boolean) {
        onEnabled(enabled)
        if (enabled) requestFailureNotificationsIfNeeded()
    }
    val folderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val permission = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or
                            Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                    )
                    DocumentFile.fromTreeUri(context, uri)?.takeIf { it.canWrite() }
                }.getOrNull()
            }
            if (permission == null) {
                folderError = true
            } else {
                folderError = false
                onFolder(uri, permission.name)
            }
        }
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_automatic_backup),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.settings_automatic_backup_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                Switch(
                    checked = state.enabled,
                    onCheckedChange = ::updateEnabled,
                    enabled = state.enabled || (state.hasFolder && state.hasPassphrase),
                    modifier = Modifier.testTag(TestTags.SETTINGS_AUTOMATIC_BACKUP_TOGGLE),
                )
            }
            if (!state.hasFolder || !state.hasPassphrase) {
                Text(
                    text = stringResource(R.string.settings_automatic_backup_prerequisites),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 12.dp),
            )
            Text(
                text = state.lastSuccessAt?.let {
                    stringResource(
                        R.string.settings_automatic_backup_last,
                        formatLocalInstant(it),
                    )
                } ?: stringResource(R.string.settings_automatic_backup_never),
                style = MaterialTheme.typography.bodyMedium,
            )
            state.lastError?.let { error ->
                Text(
                    text = stringResource(R.string.settings_automatic_backup_failed, error),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (state.enabled && !failureNotificationsAllowed) {
                Text(
                    text = stringResource(
                        R.string.settings_automatic_backup_notifications_off,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
                TextButton(
                    onClick = {
                        runCatching {
                            context.startActivity(BackupFailureNotifier(context).settingsIntent())
                        }
                    },
                ) {
                    Text(
                        stringResource(
                            R.string.settings_automatic_backup_notifications_settings,
                        ),
                    )
                }
            }
            Text(
                text = stringResource(R.string.settings_automatic_backup_retention),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
            Text(
                text = stringResource(R.string.settings_automatic_backup_background),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }

        AppRow(
            headline = stringResource(R.string.settings_automatic_backup_folder),
            supporting = state.folderName
                ?: stringResource(R.string.settings_automatic_backup_folder_unset),
            note = stringResource(R.string.settings_automatic_backup_folder_hint),
            leading = { IconTile(Icons.Filled.Folder, accent = TileAccent.Sky) },
            trailing = { Chevron() },
            onClick = { folderLauncher.launch(null) },
            onClickLabel = stringResource(R.string.settings_automatic_backup_folder),
            testTag = TestTags.SETTINGS_AUTOMATIC_FOLDER,
        )
        if (folderError) {
            Text(
                text = stringResource(R.string.settings_automatic_backup_folder_error),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        AppRow(
            headline = stringResource(R.string.settings_automatic_backup_passphrase),
            supporting = when {
                !state.hasPassphrase -> stringResource(
                    R.string.settings_automatic_backup_passphrase_missing,
                )
                state.enabled -> stringResource(
                    R.string.settings_automatic_backup_passphrase_locked,
                )
                else -> stringResource(
                    R.string.settings_automatic_backup_passphrase_set,
                )
            },
            leading = {
                IconTile(
                    icon = if (state.hasPassphrase) Icons.Filled.Lock else Icons.Filled.Key,
                    accent = TileAccent.Indigo,
                )
            },
            trailing = if (state.enabled) null else {
                {
                    Chevron()
                }
            },
            onClick = if (state.enabled) null else {
                { showPassphraseDialog = true }
            },
            onClickLabel = stringResource(R.string.settings_automatic_backup_passphrase),
            testTag = TestTags.SETTINGS_AUTOMATIC_PASSPHRASE,
        )

        Text(
            text = stringResource(R.string.settings_automatic_backup_encrypted),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.settings_automatic_backup_passphrase_warning),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (state.hasPassphrase && !state.enabled) {
            Text(
                text = stringResource(
                    R.string.settings_automatic_backup_passphrase_change_warning,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = stringResource(R.string.settings_automatic_backup_cloud_warning),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.settings_automatic_backup_device_warning),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
            onClick = onBackupNow,
            enabled = state.hasFolder && state.hasPassphrase,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(TestTags.SETTINGS_AUTOMATIC_NOW),
        ) {
            Text(stringResource(R.string.settings_automatic_backup_now))
        }
        Text(
            text = stringResource(R.string.settings_automatic_backup_now_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (showPassphraseDialog) {
        PassphraseDialog(
            onDismiss = { showPassphraseDialog = false },
            onConfirm = onPassphrase,
        )
    }
}

@Composable
private fun Chevron() {
    Icon(
        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun PassphraseDialog(
    onDismiss: () -> Unit,
    onConfirm: suspend (CharArray) -> Boolean,
) {
    val scope = rememberCoroutineScope()
    var passphrase by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf(false) }
    var saveError by rememberSaveable { mutableStateOf(false) }
    var saving by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_automatic_backup_passphrase_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = {
                        passphrase = it
                        error = false
                    },
                    label = { Text(stringResource(R.string.settings_automatic_backup_passphrase)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    isError = error || saveError,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = confirmation,
                    onValueChange = {
                        confirmation = it
                        error = false
                    },
                    label = {
                        Text(stringResource(R.string.settings_automatic_backup_passphrase_confirm))
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    isError = error || saveError,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = stringResource(R.string.settings_automatic_backup_passphrase_dialog_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.settings_automatic_backup_passphrase_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                if (error) {
                    Text(
                        text = stringResource(R.string.settings_automatic_backup_passphrase_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (saveError) {
                    Text(
                        text = stringResource(
                            R.string.settings_automatic_backup_passphrase_save_error,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (
                        passphrase.length < BackupContainer.MIN_PASSPHRASE_LENGTH ||
                        passphrase != confirmation
                    ) {
                        error = true
                    } else {
                        val chars = passphrase.toCharArray()
                        scope.launch {
                            saving = true
                            saveError = false
                            val saved = try {
                                onConfirm(chars)
                            } catch (_: Exception) {
                                false
                            } finally {
                                chars.fill('\u0000')
                            }
                            saving = false
                            if (saved) {
                                passphrase = ""
                                confirmation = ""
                                onDismiss()
                            } else {
                                saveError = true
                            }
                        }
                    }
                },
                enabled = !saving,
            ) {
                Text(stringResource(R.string.settings_automatic_backup_passphrase_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

private fun formatLocalInstant(instant: Instant): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withLocale(Locale.getDefault())
        .format(instant.atZone(ZoneId.systemDefault()))
