package io.github.volt997.healthcenter.ui.medications

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.domain.Medication
import io.github.volt997.healthcenter.ui.MedicationUiItem
import io.github.volt997.healthcenter.ui.MedicationsUiState
import io.github.volt997.healthcenter.ui.components.AppCard
import io.github.volt997.healthcenter.ui.components.AppFilterChip
import io.github.volt997.healthcenter.ui.components.CenteredMessage
import io.github.volt997.healthcenter.ui.components.IconTile
import io.github.volt997.healthcenter.ui.components.PrimaryActionButton
import io.github.volt997.healthcenter.ui.components.TestTags
import io.github.volt997.healthcenter.ui.format.LocalNow
import io.github.volt997.healthcenter.ui.format.currentLocale
import io.github.volt997.healthcenter.ui.theme.EyebrowStyle
import io.github.volt997.healthcenter.ui.theme.TileAccent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.min

/**
 * The medication list and the daily taken log in one place.
 *
 * The card is both the list row and the history: a chip marks today, and the strip under it shows
 * the last 30 days. The frequency is a label; the app never guesses which days a medication is
 * "due", so an unmarked day is not presented as a failure.
 */
@Composable
fun MedicationsScreen(
    state: MedicationsUiState,
    pendingMedicationIds: Set<Long>,
    onAdd: () -> Unit,
    onEdit: (Medication) -> Unit,
    onToggleTaken: (Long, Long) -> Unit,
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
    val date = stringResource(
        R.string.medications_today_date,
        DateTimeFormatter.ofPattern("EEEE, d MMMM", locale).format(today),
    ).uppercase(locale)
    val takenToday = state.medications.count { item ->
        item.takenDays.contains(today.toEpochDay())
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

        if (state.medications.isEmpty()) {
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
            item(key = "summary") {
                Text(
                    text = pluralStringResource(
                        R.plurals.medications_summary,
                        state.medications.size,
                        takenToday,
                        state.medications.size,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            items(
                items = state.medications,
                key = { it.medication.id },
            ) { item ->
                MedicationCard(
                    item = item,
                    today = today,
                    zone = zone,
                    isPending = item.medication.id in pendingMedicationIds,
                    onEdit = { onEdit(item.medication) },
                    onToggleTaken = {
                        onToggleTaken(item.medication.id, today.toEpochDay())
                    },
                )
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

@Composable
private fun MedicationCard(
    item: MedicationUiItem,
    today: LocalDate,
    zone: ZoneId,
    isPending: Boolean,
    onEdit: () -> Unit,
    onToggleTaken: () -> Unit,
) {
    val medication = item.medication
    val takenToday = item.takenDays.contains(today.toEpochDay())
    val subtitle = listOfNotNull(medication.dosage, medication.frequency)
        .joinToString(" · ")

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
                    // Notes are the "with food" / "morning only" context; hiding them until the
                    // editor opens makes the field write-only.
                    Text(
                        text = notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontStyle = FontStyle.Italic,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            IconButton(
                onClick = onEdit,
                modifier = Modifier.testTag(TestTags.MEDS_EDIT_PREFIX + medication.id),
            ) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = stringResource(
                        R.string.medication_edit,
                        medication.name,
                    ),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        AppFilterChip(
            selected = takenToday,
            onClick = onToggleTaken,
            label = stringResource(
                if (takenToday) R.string.medication_taken_today else R.string.medication_mark_taken,
            ),
            testTag = TestTags.MEDS_TAKEN_PREFIX + medication.id,
            leadingIcon = if (takenToday) {
                {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            } else {
                null
            },
            enabled = !isPending,
        )

        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.medications_last_30_days),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        MedicationStrip(
            takenDays = item.takenDays,
            createdAt = medication.createdAt,
            today = today,
            zone = zone,
        )
    }
}

@Composable
private fun MedicationStrip(
    takenDays: Set<Long>,
    createdAt: Instant,
    today: LocalDate,
    zone: ZoneId,
) {
    val start = today.minusDays(DAYS_SHOWN - 1L)
    val days = List(DAYS_SHOWN) { index -> start.plusDays(index.toLong()) }
    val takenInWindow = days.count { takenDays.contains(it.toEpochDay()) }
    // The dots encode taken with a fill and everything else with an outline, so the meaning
    // survives colour blindness; the count keeps the history available to a screen reader.
    val description = pluralStringResource(
        R.plurals.medications_strip_description,
        takenInWindow,
        takenInWindow,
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
            val taken = takenDays.contains(day.toEpochDay())
            val beforeStart = day < startedOn
            val center = Offset(slotWidth * (index + 0.5f), centerY)
            if (taken) {
                drawCircle(color = takenColor, radius = radius, center = center)
            } else {
                drawCircle(
                    color = if (beforeStart) beforeStartColor else untakenColor,
                    radius = radius * 0.85f,
                    center = center,
                    style = Stroke(width = 1.dp.toPx()),
                )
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

private const val DAYS_SHOWN = 30
