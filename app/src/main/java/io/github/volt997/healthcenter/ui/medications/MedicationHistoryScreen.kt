package io.github.volt997.healthcenter.ui.medications

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.domain.Medication
import io.github.volt997.healthcenter.domain.MedicationIntake
import io.github.volt997.healthcenter.ui.MedicationUiItem
import io.github.volt997.healthcenter.ui.components.AppCard
import io.github.volt997.healthcenter.ui.components.SectionHeader
import io.github.volt997.healthcenter.ui.components.TestTags
import io.github.volt997.healthcenter.ui.components.TopBarTitle
import io.github.volt997.healthcenter.ui.format.currentLocale
import io.github.volt997.healthcenter.ui.format.rememberNow
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The full dose history of a medication. Archived histories are read-only and offer Restore;
 * active histories expose time correction and deletion for a recorded dose.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedicationHistoryScreen(
    medication: Medication,
    item: MedicationUiItem,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onRestore: (() -> Unit)? = null,
    onChangeTime: ((MedicationIntake, Instant) -> Unit)? = null,
    onRemoveDose: ((MedicationIntake) -> Unit)? = null,
) {
    val zone = ZoneId.systemDefault()
    val locale = currentLocale()
    val now = rememberNow()
    BackHandler(onBack = onBack)
    val doses = item.intakesByDay.values.flatten().sortedByDescending { it.takenAt }
    val byMonth = doses.groupBy { YearMonth.from(LocalDate.ofEpochDay(it.dueDate)) }
        .toSortedMap(reverseOrder())
    var timeTarget by remember { mutableStateOf<MedicationIntake?>(null) }
    var removeTarget by remember { mutableStateOf<MedicationIntake?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    TopBarTitle(text = stringResource(R.string.medication_history_title))
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.nav_back),
                        )
                    }
                },
                actions = {
                    onRestore?.let { restore ->
                        TextButton(
                            onClick = restore,
                            modifier = Modifier.testTag(TestTags.MEDS_HISTORY_RESTORE),
                        ) {
                            Text(stringResource(R.string.medication_restore))
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag(TestTags.MEDS_HISTORY_LIST),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "summary") {
                AppCard {
                    Text(
                        text = medication.name,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = scheduleLabel(medication, locale),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    medication.dosage?.let { dosage ->
                        Text(
                            text = dosage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    medication.archivedAt?.let { archivedAt ->
                        Text(
                            text = stringResource(
                                R.string.medication_archived_on,
                                DateTimeFormatter.ofPattern("d MMM yyyy", locale)
                                    .format(archivedAt.atZone(zone)),
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    Text(
                        text = pluralStringResource(
                            R.plurals.medication_doses_recorded,
                            item.doseCount,
                            item.doseCount,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }

            if (doses.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = stringResource(R.string.medication_history_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            byMonth.forEach { (month, monthDoses) ->
                item(key = "month-$month") {
                    SectionHeader(
                        text = DateTimeFormatter.ofPattern("LLLL yyyy", locale)
                            .format(month),
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                items(items = monthDoses, key = { intake -> "dose-${intake.id}" }) { intake ->
                    DoseHistoryRow(
                        medication = medication,
                        intake = intake,
                        zone = zone,
                        locale = locale,
                        onChangeTime = onChangeTime?.let { change ->
                            { timeTarget = intake }
                        },
                        onRemove = onRemoveDose?.let {
                            { removeTarget = intake }
                        },
                    )
                }
            }
        }
    }

    timeTarget?.let { intake ->
        DoseTimeDialog(
            // Use the actual taken day so correcting a late dose cannot silently move it back to
            // its scheduled day.
            date = intake.takenAt.atZone(zone).toLocalDate(),
            initial = intake.takenAt,
            now = now,
            title = stringResource(R.string.medication_change_time),
            onDismiss = { timeTarget = null },
            onConfirm = { instant ->
                timeTarget = null
                onChangeTime?.invoke(intake, instant)
            },
        )
    }

    removeTarget?.let { intake ->
        AlertDialog(
            onDismissRequest = { removeTarget = null },
            title = { Text(stringResource(R.string.medication_history_delete_title)) },
            text = { Text(stringResource(R.string.medication_history_delete_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        removeTarget = null
                        onRemoveDose?.invoke(intake)
                    },
                    modifier = Modifier.testTag(TestTags.MEDS_HISTORY_DELETE_CONFIRM),
                ) {
                    Text(stringResource(R.string.medication_history_delete_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { removeTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun DoseHistoryRow(
    medication: Medication,
    intake: MedicationIntake,
    zone: ZoneId,
    locale: Locale,
    onChangeTime: (() -> Unit)?,
    onRemove: (() -> Unit)?,
) {
    val dueDay = LocalDate.ofEpochDay(intake.dueDate)
    val takenDay = intake.takenAt.atZone(zone).toLocalDate()
    val late = takenDay.isAfter(dueDay)
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = DateTimeFormatter.ofPattern("EEE, d MMM", locale).format(dueDay),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(120.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (late) {
                stringResource(
                    R.string.medication_history_late_time,
                    DateTimeFormatter.ofPattern("EEE, d MMM", locale).format(takenDay),
                    timeLabel(intake.takenAt, zone, locale),
                )
            } else {
                timeLabel(intake.takenAt, zone, locale)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        if (medication.times > 1 && medication.period == io.github.volt997.healthcenter.domain.FrequencyPeriod.DAILY) {
            Text(
                text = stringResource(R.string.medication_dose_number, intake.slotIndex + 1),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (onChangeTime != null || onRemove != null) {
            Box {
                IconButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier.testTag(TestTags.MEDS_HISTORY_DOSE_MENU_PREFIX + intake.id),
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.medication_history_dose_options),
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                ) {
                    onChangeTime?.let { change ->
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.medication_change_time)) },
                            onClick = {
                                menuOpen = false
                                change()
                            },
                        )
                    }
                    onRemove?.let { remove ->
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.medication_history_delete_dose)) },
                            onClick = {
                                menuOpen = false
                                remove()
                            },
                        )
                    }
                }
            }
        }
    }
}
