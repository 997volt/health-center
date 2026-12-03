package io.github.volt997.healthcenter.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.data.crypto.DatabaseIssue

/**
 * Shown instead of the journal when the encrypted database cannot be opened. It never opens an
 * empty database in its place: the user must choose to retry or erase.
 */
@Composable
fun DatabaseUnavailableScreen(
    issue: DatabaseIssue,
    onRetry: () -> Unit,
    onErase: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmingErase by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Filled.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(48.dp),
        )
        Text(
            text = stringResource(R.string.database_unavailable_title),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 16.dp),
        )
        Text(
            text = stringResource(
                when (issue) {
                    DatabaseIssue.KEY_UNAVAILABLE -> R.string.database_unavailable_key
                    DatabaseIssue.CORRUPT -> R.string.database_unavailable_corrupt
                    DatabaseIssue.MIGRATION_FAILED -> R.string.database_unavailable_migration
                },
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
        Button(
            onClick = onRetry,
            modifier = Modifier.padding(top = 28.dp),
        ) {
            Text(stringResource(R.string.database_unavailable_retry))
        }
        OutlinedButton(
            onClick = { confirmingErase = true },
            modifier = Modifier.padding(top = 8.dp),
        ) {
            Text(stringResource(R.string.database_unavailable_erase))
        }
    }

    if (confirmingErase) {
        AlertDialog(
            onDismissRequest = { confirmingErase = false },
            title = { Text(stringResource(R.string.database_unavailable_erase_title)) },
            text = { Text(stringResource(R.string.database_unavailable_erase_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingErase = false
                        onErase()
                    },
                ) {
                    Text(stringResource(R.string.database_unavailable_erase_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingErase = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
