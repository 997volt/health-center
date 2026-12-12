package io.github.volt997.healthcenter.ui.medications

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.domain.FrequencyPeriod
import io.github.volt997.healthcenter.domain.Medication
import io.github.volt997.healthcenter.domain.MedicationIntake
import io.github.volt997.healthcenter.ui.MedicationUiItem
import io.github.volt997.healthcenter.ui.MedicationsUiState
import io.github.volt997.healthcenter.ui.components.AppCard
import io.github.volt997.healthcenter.ui.components.CenteredMessage
import io.github.volt997.healthcenter.ui.components.IconTile
import io.github.volt997.healthcenter.ui.components.PrimaryActionButton
import io.github.volt997.healthcenter.ui.components.TestTags
import io.github.volt997.healthcenter.ui.format.LocalNow
import io.github.volt997.healthcenter.ui.format.currentLocale
import io.github.volt997.healthcenter.ui.theme.EyebrowStyle
import io.github.volt997.healthcenter.ui.theme.TileAccent
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.min

/**
 * The medication list, its doses and the archive.
 *
 * A dose is the unit of record, not a medication-day: a 3 × daily medication shows three controls
 * today and marking one leaves the other two open. Weekly and monthly schedules show their
 * assigned days and only offer a control on a scheduled day.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MedicationsScreen(
    state: MedicationsUiState,
    pendingMedicationIds: Set<Long>,
    onAdd: () -> Unit,
    onEdit: (Medication) -> Unit,
    onOpenArchived: (Medication) -> Unit,
    onMark: (Medication, Int, Instant) -> Unit,
    onChangeTime: (Medication, MedicationIntake, Instant) -> Unit,
    onRemoveDose: (Medication, MedicationIntake) -> Unit,
    onMarkPastDose: (Medication, LocalDate, Int, Instant) -> Unit,
    onOpenHistory: (Medication) -> Unit,
    notificationsAvailable: Boolean,
    modifier: Modifier = Modifier,
) {
    if (state.isLoading) {
        CenteredMessage(
            text = stringResource(R.string.loading_medications),
            modifier = modifier,
            showSpinner = true,
        )
        return
    }

    val now = LocalNow.current
    val zone = ZoneId.systemDefault()
    val today = now.atZone(zone).toLocalDate()
    val locale = currentLocale()
    var archivedExpanded by rememberSaveable { mutableStateOf(false) }
    var timeTarget by remember { mutableStateOf<TimeTarget?>(null) }
    var removeTarget by remember { mutableStateOf<RemoveTarget?>(null) }
    var pastDoseTarget by remember { mutableStateOf<Medication?>(null) }

    val totalDoses = state.active.sumOf { it.medication.dosesOn(today) }
    val takenDoses = state.active.sumOf { item ->
        val doses = item.medication.dosesOn(today)
        item.intakesOn(today.toEpochDay()).count { it.slotIndex in 0 until doses }
    }

    timeTarget?.let { target ->
        DoseTimeDialog(
            date = target.dueDate,
            initial = target.existing?.takenAt,
            now = now,
            title = if (target.existing == null) {
                stringResource(R.string.medication_mark_taken)
            } else {
                stringResource(R.string.medication_change_time)
            },
            onDismiss = { timeTarget = null },
            onConfirm = { instant ->
                timeTarget = null
                val existing = target.existing
                if (existing == null) {
                    onMark(target.medication, target.slotIndex, instant)
                } else {
                    onChangeTime(target.medication, existing, instant)
                }
            },
        )
    }

    removeTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { removeTarget = null },
            title = { Text(stringResource(R.string.medication_remove_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.medication_remove_body,
                        target.medication.name,
                        timeLabel(target.intake.takenAt, zone, locale),
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        removeTarget = null
                        onRemoveDose(target.medication, target.intake)
                    },
                ) {
                    Text(
                        text = stringResource(R.string.action_remove),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { removeTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    val date = stringResource(
        R.string.medications_today_date,
        DateTimeFormatter.ofPattern("EEEE, d MMMM", locale).format(today),
    ).uppercase(locale)

    pastDoseTarget?.let { medication ->
        PastDoseDialog(
            medication = medication,
            intakes = state.itemFor(medication.id)
                ?.intakesByDay?.values?.flatten().orEmpty(),
            today = today,
            now = now,
            zone = zone,
            locale = locale,
            onDismiss = { pastDoseTarget = null },
            onSave = { date, slot, instant ->
                pastDoseTarget = null
                onMarkPastDose(medication, date, slot, instant)
            },
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag(TestTags.MEDS_LIST),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "date") {
            Text(
                text = date,
                style = EyebrowStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
            )
        }

        if (state.active.isEmpty() && state.archived.isEmpty()) {
            item(key = "empty") {
                AppCard {
                    Text(
                        text = stringResource(R.string.medications_empty_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.medications_empty_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    PrimaryActionButton(
                        text = stringResource(R.string.action_add_medication),
                        icon = Icons.Filled.Add,
                        onClick = onAdd,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp)
                            .testTag(TestTags.MEDS_EMPTY_ADD),
                    )
                }
            }
        } else {
            if (totalDoses > 0) {
                item(key = "summary") {
                    Text(
                        text = pluralStringResource(
                            R.plurals.medications_summary,
                            totalDoses,
                            takenDoses,
                            totalDoses,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            } else {
                item(key = "summary") {
                    Text(
                        text = stringResource(R.string.medications_nothing_scheduled),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }

            items(items = state.active, key = { it.medication.id }) { item ->
                MedicationCard(
                    item = item,
                    today = today,
                    zone = zone,
                    locale = locale,
                    isPending = item.medication.id in pendingMedicationIds,
                    onEdit = { onEdit(item.medication) },
                    onMark = { slot -> timeTarget = TimeTarget(item.medication, today, slot, null) },
                    onChangeTime = { intake ->
                        timeTarget = TimeTarget(item.medication, today, intake.slotIndex, intake)
                    },
                    onRemove = { intake -> removeTarget = RemoveTarget(item.medication, intake) },
                    onAddPastDose = { pastDoseTarget = item.medication },
                    onOpenHistory = { onOpenHistory(item.medication) },
                    notificationsAvailable = notificationsAvailable,
                )
            }

            if (state.active.isEmpty()) {
                item(key = "no_active") {
                    Text(
                        text = stringResource(R.string.medications_no_active),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (state.archived.isNotEmpty()) {
            item(key = "archived_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(TestTags.MEDS_ARCHIVED_TOGGLE)
                        .clickable(
                            role = Role.Button,
                            onClickLabel = stringResource(
                                if (archivedExpanded) {
                                    R.string.medications_archived_collapse
                                } else {
                                    R.string.medications_archived_expand
                                },
                            ),
                        ) { archivedExpanded = !archivedExpanded }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.medications_archived),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = state.archived.size.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = if (archivedExpanded) {
                            Icons.Filled.ExpandLess
                        } else {
                            Icons.Filled.ExpandMore
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            if (archivedExpanded) {
                items(items = state.archived, key = { "archived-${it.medication.id}" }) { item ->
                    ArchivedCard(
                        item = item,
                        zone = zone,
                        locale = locale,
                        onClick = { onOpenArchived(item.medication) },
                    )
                }
            }
        }

        item(key = "privacy") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.today_privacy),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private data class TimeTarget(
    val medication: Medication,
    val dueDate: LocalDate,
    val slotIndex: Int,
    val existing: MedicationIntake?,
)

private data class RemoveTarget(
    val medication: Medication,
    val intake: MedicationIntake,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MedicationCard(
    item: MedicationUiItem,
    today: LocalDate,
    zone: ZoneId,
    locale: Locale,
    isPending: Boolean,
    onEdit: () -> Unit,
    onMark: (Int) -> Unit,
    onChangeTime: (MedicationIntake) -> Unit,
    onRemove: (MedicationIntake) -> Unit,
    onAddPastDose: () -> Unit,
    onOpenHistory: () -> Unit,
    notificationsAvailable: Boolean,
) {
    val medication = item.medication
    val dosesToday = medication.dosesOn(today)
    val subtitle = scheduleLabel(medication, locale)

    AppCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(
                icon = Icons.Filled.Medication,
                accent = TileAccent.Indigo,
                size = 42.dp,
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = medication.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
                medication.notes?.let { notes ->
                    Text(
                        text = notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                if (medication.remindersEnabled) {
                    if (medication.reminderTimes.isNotEmpty()) {
                        Text(
                            text = stringResource(
                                R.string.medications_reminders_summary,
                                medication.reminderTimes.joinToString(", ") {
                                    it.format(
                                        java.time.format.DateTimeFormatter
                                            .ofLocalizedTime(java.time.format.FormatStyle.SHORT)
                                            .withLocale(locale),
                                    )
                                },
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    if (!notificationsAvailable) {
                        Text(
                            text = stringResource(
                                R.string.medication_reminders_notifications_off_short,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }
            IconButton(
                onClick = onOpenHistory,
                modifier = Modifier.testTag(TestTags.MEDS_HISTORY_PREFIX + medication.id),
            ) {
                Icon(
                    imageVector = Icons.Filled.History,
                    contentDescription = stringResource(R.string.medication_history_title),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = onEdit,
                modifier = Modifier.testTag(TestTags.MEDS_EDIT_PREFIX + medication.id),
            ) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = stringResource(R.string.medication_edit, medication.name),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        if (dosesToday == 0) {
            val next = medication.nextScheduledOn(today)
            Text(
                text = buildString {
                    append(stringResource(R.string.medication_no_dose_today))
                    if (next != null) {
                        append(" · ")
                        append(
                            stringResource(
                                R.string.medication_next_dose,
                                DateTimeFormatter.ofPattern("EEE, d MMM", locale).format(next),
                            ),
                        )
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // A dose recorded before a schedule change (fewer doses, a removed day, an import) must
        // stay visible: it is history, not an orphan to hide.
        val extras = item.intakesOn(today.toEpochDay())
            .filter { it.slotIndex >= dosesToday }
            .sortedBy { it.slotIndex }
        if (dosesToday > 0 || extras.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (slot in 0 until dosesToday) {
                    val intake = item.intakeOn(today.toEpochDay(), slot)
                    DoseControl(
                        medication = medication,
                        slotIndex = slot,
                        intake = intake,
                        enabled = !isPending,
                        zone = zone,
                        locale = locale,
                        onMark = { onMark(slot) },
                        onChangeTime = onChangeTime,
                        onRemove = onRemove,
                        showDoseNumber = dosesToday > 1,
                        isExtra = false,
                    )
                }
                extras.forEach { intake ->
                    DoseControl(
                        medication = medication,
                        slotIndex = intake.slotIndex,
                        intake = intake,
                        enabled = !isPending,
                        zone = zone,
                        locale = locale,
                        onMark = {},
                        onChangeTime = onChangeTime,
                        onRemove = onRemove,
                        showDoseNumber = false,
                        isExtra = true,
                    )
                }
            }
        }

        // A dose from an earlier scheduled day taken today is not one of today's controls, but
        // it should still be visible on the card that the user just used to record it.
        val lateToday = item.intakesByDay.entries
            .asSequence()
            .filter { (day, _) -> LocalDate.ofEpochDay(day).isBefore(today) }
            .flatMap { (_, dayIntakes) -> dayIntakes.asSequence() }
            .filter { intake -> intake.takenAt.atZone(zone).toLocalDate() == today }
            .sortedBy { it.takenAt }
            .toList()
        lateToday.forEach { intake ->
            Text(
                text = stringResource(
                    R.string.medication_late_today,
                    timeLabel(intake.takenAt, zone, locale),
                    DateTimeFormatter.ofPattern("EEE, d MMM", locale)
                        .format(LocalDate.ofEpochDay(intake.dueDate)),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 6.dp),
            )
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = progressLabel(medication, item, today),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.medications_last_30_days),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = onAddPastDose,
                enabled = !isPending,
                modifier = Modifier.testTag(TestTags.MEDS_PAST_DOSE_PREFIX + medication.id),
            ) {
                Text(
                    text = stringResource(R.string.medication_past_dose),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        MedicationStrip(
            item = item,
            createdAt = medication.createdAt,
            today = today,
            zone = zone,
        )
    }
}

@Composable
private fun doseChipColors() = FilterChipDefaults.filterChipColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    selectedContainerColor = MaterialTheme.colorScheme.primary,
    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
    selectedTrailingIconColor = MaterialTheme.colorScheme.onPrimary,
)

@Composable
private fun DoseControl(
    medication: Medication,
    slotIndex: Int,
    intake: MedicationIntake?,
    enabled: Boolean,
    zone: ZoneId,
    locale: Locale,
    onMark: () -> Unit,
    onChangeTime: (MedicationIntake) -> Unit,
    onRemove: (MedicationIntake) -> Unit,
    showDoseNumber: Boolean,
    isExtra: Boolean,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val testTag = "${TestTags.MEDS_DOSE_PREFIX}${medication.id}-$slotIndex"
    Box {
        if (intake == null) {
            FilterChip(
                selected = false,
                onClick = onMark,
                enabled = enabled,
                label = {
                    Text(
                        text = when {
                            showDoseNumber -> stringResource(
                                R.string.medication_dose_number,
                                slotIndex + 1,
                            )

                            else -> stringResource(R.string.medication_mark_taken)
                        },
                    )
                },
                colors = doseChipColors(),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(testTag),
            )
        } else {
            val time = timeLabel(intake.takenAt, zone, locale)
            val label = when {
                isExtra -> stringResource(R.string.medication_dose_extra, slotIndex + 1, time)
                showDoseNumber -> stringResource(
                    R.string.medication_dose_taken_at,
                    slotIndex + 1,
                    time,
                )

                else -> stringResource(R.string.medication_taken_at, time)
            }
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(
                        enabled = enabled,
                        role = Role.Button,
                        onClickLabel = stringResource(R.string.medication_dose_options),
                    ) { menuOpen = true }
                    .testTag(testTag),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(text = label, style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.medication_change_time)) },
                    onClick = {
                        menuOpen = false
                        onChangeTime(intake)
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.medication_remove_mark)) },
                    onClick = {
                        menuOpen = false
                        onRemove(intake)
                    },
                )
            }
        }
    }
}

@Composable
private fun ArchivedCard(
    item: MedicationUiItem,
    zone: ZoneId,
    locale: Locale,
    onClick: () -> Unit,
) {
    val medication = item.medication
    val lastTaken = item.lastTaken
    AppCard(
        onClick = onClick,
        modifier = Modifier.testTag(TestTags.MEDS_ARCHIVED_PREFIX + medication.id),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(
                icon = Icons.Filled.Medication,
                accent = TileAccent.Indigo,
                size = 42.dp,
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = medication.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = scheduleLabel(medication, locale),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = buildString {
                        append(
                            pluralStringResource(
                                R.plurals.medication_doses_recorded,
                                item.doseCount,
                                item.doseCount,
                            ),
                        )
                        append(" · ")
                        append(
                            if (lastTaken == null) {
                                stringResource(R.string.medication_never_taken)
                            } else {
                                stringResource(
                                    R.string.medication_last_taken,
                                    DateTimeFormatter.ofPattern("d MMM", locale)
                                        .format(lastTaken.atZone(zone)),
                                )
                            },
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
                medication.archivedAt?.let { archivedAt ->
                    Text(
                        text = stringResource(
                            R.string.medication_archived_on,
                            DateTimeFormatter.ofPattern("d MMM yyyy", locale)
                                .format(archivedAt.atZone(zone)),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun MedicationStrip(
    item: MedicationUiItem,
    createdAt: Instant,
    today: LocalDate,
    zone: ZoneId,
) {
    val medication = item.medication
    val days = List(DAYS_SHOWN) { index -> today.minusDays((DAYS_SHOWN - 1L) - index) }
    val markedDays = days.count { day ->
        item.intakesOn(day.toEpochDay()).any { it.slotIndex in 0 until medication.dosesOn(day) }
    }
    val description = pluralStringResource(
        R.plurals.medications_strip_description,
        markedDays,
        markedDays,
    )
    val startedOn = createdAt.atZone(zone).toLocalDate()
    val takenColor = MaterialTheme.colorScheme.primary
    val untakenColor = MaterialTheme.colorScheme.outlineVariant
    val beforeStartColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
    val todayRingColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(24.dp)
            .semantics { contentDescription = description },
    ) {
        val slotWidth = size.width / DAYS_SHOWN
        val radius = min(4.dp.toPx(), slotWidth * 0.28f)
        val centerY = size.height / 2f
        days.forEachIndexed { index, day ->
            val scheduled = medication.dosesOn(day)
            val marks = item.intakesOn(day.toEpochDay())
            val inRange = if (scheduled > 0) {
                marks.count { it.slotIndex in 0 until scheduled }
            } else {
                0
            }
            val beforeStart = day < startedOn
            val center = Offset(slotWidth * (index + 0.5f), centerY)
            when {
                scheduled > 0 && inRange >= scheduled -> {
                    drawCircle(color = takenColor, radius = radius, center = center)
                }

                marks.isNotEmpty() -> {
                    drawCircle(
                        color = untakenColor,
                        radius = radius,
                        center = center,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                    drawCircle(color = takenColor, radius = radius * 0.45f, center = center)
                }

                scheduled == 0 || beforeStart -> {
                    drawCircle(
                        color = beforeStartColor,
                        radius = radius * 0.85f,
                        center = center,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                }

                else -> {
                    drawCircle(
                        color = untakenColor,
                        radius = radius * 0.85f,
                        center = center,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                }
            }
            if (index == days.lastIndex) {
                drawCircle(
                    color = todayRingColor,
                    radius = radius * 1.9f,
                    center = center,
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun progressLabel(medication: Medication, item: MedicationUiItem, today: LocalDate): String {
    // Only scheduled, in-range doses count toward the target. An Extra dose is visible in the
    // card but must not pretend that one of the scheduled doses was taken.
    val taken = when (medication.period) {
        FrequencyPeriod.DAILY -> item.intakesOn(today.toEpochDay())
            .count { it.slotIndex in 0 until medication.times }

        FrequencyPeriod.WEEKLY -> {
            val monday = today.with(DayOfWeek.MONDAY)
            val sunday = monday.plusDays(6)
            item.intakesByDay.entries.sumOf { (day, intakes) ->
                val date = LocalDate.ofEpochDay(day)
                val scheduled = medication.dosesOn(date)
                if (date in monday..sunday) {
                    intakes.count { it.slotIndex in 0 until scheduled }
                } else {
                    0
                }
            }
        }

        FrequencyPeriod.MONTHLY -> {
            val month = YearMonth.from(today)
            item.intakesByDay.entries.sumOf { (day, intakes) ->
                val date = LocalDate.ofEpochDay(day)
                val scheduled = medication.dosesOn(date)
                if (YearMonth.from(date) == month) {
                    intakes.count { it.slotIndex in 0 until scheduled }
                } else {
                    0
                }
            }
        }
    }
    val shown = taken.coerceAtMost(medication.times)
    return when (medication.period) {
        FrequencyPeriod.DAILY -> pluralStringResource(
            R.plurals.medication_progress_daily,
            medication.times,
            shown,
            medication.times,
        )

        FrequencyPeriod.WEEKLY -> pluralStringResource(
            R.plurals.medication_progress_weekly,
            medication.times,
            shown,
            medication.times,
        )

        FrequencyPeriod.MONTHLY -> pluralStringResource(
            R.plurals.medication_progress_monthly,
            medication.times,
            shown,
            medication.times,
        )
    }
}

private const val DAYS_SHOWN = 30
