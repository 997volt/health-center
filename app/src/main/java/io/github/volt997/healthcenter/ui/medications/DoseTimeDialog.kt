package io.github.volt997.healthcenter.ui.medications

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.volt997.healthcenter.R
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Picks a time on [date] and refuses an instant after [now]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DoseTimeDialog(
    date: LocalDate,
    initial: Instant?,
    now: Instant,
    title: String,
    onDismiss: () -> Unit,
    onConfirm: (Instant) -> Unit,
) {
    val zone = ZoneId.systemDefault()
    val initialLocal = (initial ?: now).atZone(zone).toLocalTime()
    val context = LocalContext.current
    val state = rememberTimePickerState(
        initialHour = initialLocal.hour,
        initialMinute = initialLocal.minute,
        is24Hour = DateFormat.is24HourFormat(context),
    )
    var error by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                TimePicker(state = state)
                if (error) {
                    Text(
                        text = stringResource(R.string.error_time_in_future),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val chosen = date.atTime(LocalTime.of(state.hour, state.minute))
                        .atZone(zone)
                        .toInstant()
                    if (chosen.isAfter(now)) {
                        error = true
                    } else {
                        onConfirm(chosen)
                    }
                },
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
