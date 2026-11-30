# Health Center — product and UI direction

Health Center is a calm, local-only health journal for four metrics. It is designed to feel
like a sibling of `997volt/workout`, not a generic Material fitness template.

> **Status:** implemented. See the [README](../README.md) for build, test and privacy details.

## Product intent

- **One job:** record blood pressure, blood glucose, weight, and body fat quickly.
- **One question answered:** what are my latest readings, and how have they changed?
- **No interpretation:** readings are recorded and displayed without a diagnosis or a
  good/bad judgement. The app never invents a target range.
- **Private by construction:** no account, no network permission, no automatic backup.

## Visual language

Shared with the workout app:

- A single fixed dark theme; no dynamic colour.
- Near-black page (`#0A0A0F`) with raised cards (`#14141B`) separated by tone, not shadows.
- One accent system: indigo for primary actions, teal/coral/amber/sky for categories.
- Compact, tracked, uppercase screen titles centred in the top bar.
- 16 dp list margins, 8 dp gaps between cards, generous 16–20 dp card radii.
- 48 dp coloured icon tiles with dark glyphs where contrast requires it.
- Bottom navigation with a wash-filled pill behind the selected tab.

Metric colours:

| Metric | Accent |
|---|---|
| Blood pressure | Coral |
| Blood sugar | Amber |
| Weight | Sky |
| Body fat | Teal |

Indigo remains the app colour for primary actions and selection.

## Navigation

Four tabs:

1. **Today** — latest snapshot, log action, recent readings.
2. **History** — all readings, filterable by metric, grouped by day.
3. **Trends** — one metric at a time, with a date range and line chart.
4. **Settings** — units, data ownership, delete all.

The log/edit form opens as a full screen with its own top bar and a pinned primary Save
button, borrowing the flow shape of the workout measurement editor.

## Screen direction

### Today

- Top bar: `TODAY`, centred and tracked.
- A two-column grid of latest-reading cards. Empty metrics say "Not logged yet".
- A full-width primary action: **Log a reading**.
- Section **Recent** listing the newest readings.

### Log reading

- Metric selector at the top, with the selected metric's accent.
- The active unit for the selected metric is shown beside the fields, and the numeric
  keyboard matches the value.
- Blood pressure: systolic and diastolic side by side; optional pulse.
- Blood sugar: value plus an optional meal context (fasting, before meal, after meal,
  random).
- Weight and body fat: one decimal field.
- "When" defaults to now and can be edited with the platform date and time pickers.
- Optional note.
- Save validates and keeps the user's input on failure.

### History

- Filter chips: All, BP, Sugar, Weight, Body fat.
- Day headings (`TODAY`, `YESTERDAY`, then dates).
- One card per reading with metric icon tile, value, time, and context.
- Tapping a reading opens the editor; deletion lives there behind confirmation.

### Trends

- Metric and range (`7D`, `30D`, `90D`) selectors.
- Summary card: latest, average, count.
- Line chart drawn with Compose Canvas on the same surface as the cards.
- Blood pressure plots systolic and diastolic as two series.
- Missing days are gaps, never zeroes.

### Settings

- Language: follows the system by default, with System / English / Polski choices that
  persist locally and reload the app.
- Unit choices: `mg/dL` or `mmol/L`, `kg` or `lb`.
- Data section: number of readings, **Delete all readings** with confirmation.
- About: local-only privacy statement and the medical disclaimer.

## Data and units

Canonical storage:

- Blood pressure: mmHg integers; pulse bpm.
- Blood glucose: mg/dL.
- Weight: kg.
- Body fat: percent.
- Timestamp: epoch milliseconds, displayed in the device timezone.

Display conversions happen at the edge. Changing units never rewrites stored values.

Validation is a form guard, not medical classification:

- Blood pressure: systolic 60–250, diastolic 40–150, systolic greater than diastolic,
  pulse 30–220.
- Blood glucose: 20–600 mg/dL (1.1–33.3 mmol/L).
- Weight: 20–400 kg (44–882 lb).
- Body fat: 3–70%.

## Accessibility

- Every field has a visible label, not just a placeholder.
- Row actions carry named click labels.
- Chart summaries are available as text; the history list is the full data alternative.
- 48 dp minimum targets; system font scaling supported.
- Colour is reinforced by icons, labels, and values.

## Non-goals for the first release

- Accounts, sync, or cloud storage.
- Medical interpretation, risk scores, or reference ranges.
- Reminders and notifications.
- Health Connect or wearable import.
