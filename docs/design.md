# Health Center — product and UI direction

Health Center is a calm, local-only health journal for four body metrics and the medications
you take. It is designed to feel like a sibling of `997volt/workout`, not a generic Material
fitness template.

> **Status:** 0.8.1 released, including encrypted storage, the one-file whole-data backup,
> optional automatic local backup, local dose reminders, notification actions with Undo,
> notification settings feedback, Past dose backfill, active medication history (Room v4), the
> opt-in end-of-day dose summary, late-dose entry and the white pulse notification icon. The
> 0.8.0 features do not change the schema or the backup format. See the [README](../README.md)
> for build, test and privacy details.

## Product intent

- **One job:** record blood pressure, blood glucose, weight, body fat, and the medications you
  take quickly.
- **One question answered:** what are my latest readings, how have they changed, and did I take
  my medications today?
- **No interpretation:** readings are recorded and displayed without a diagnosis or a
  good/bad judgement. The app never invents a target range, and the optional end-of-day summary
  states which doses are unrecorded without calling them a failure.
- **Private by construction:** no account and no network permission. Backup is manual, or an optional local automatic copy into a folder the user chooses.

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

Five tabs:

1. **History** — all readings, filterable by metric, grouped by day.
2. **Trends** — one metric at a time, with a date range and line chart.
3. **Today** — latest readings, log action, then the snapshot date line.
4. **Meds** — medication list, today's doses, and a 30-day mark strip per medication.
5. **Settings** — language, units, export/import for readings and medications, data ownership,
   and delete-all readings.

Today is still the tab the app opens on and the one system back returns to; only its position
in the bar changed.

The log/edit form opens as a full screen with its own top bar and a pinned primary Save
button, borrowing the flow shape of the workout measurement editor.

## Screen direction

### Today

- Top bar: `TODAY`, centred and tracked.
- A two-column grid of latest-reading cards with a chevron affordance; empty metrics say
  "Not logged yet".
- A full-width primary action: **Log a reading**, below the cards.
- A **Snapshot** line with the current date, below the action; it moves nothing else. The full
  timeline lives on History, so Today no longer repeats the newest readings.

### Log reading

- Metric selector at the top, with the selected metric's accent.
- The active unit for the selected metric is shown beside the fields, and the numeric
  keyboard matches the value.
- Blood pressure: systolic and diastolic side by side; optional pulse.
- Blood sugar: value plus an optional meal context (fasting, before meal, after meal,
  random).
- Weight and body fat: one decimal field.
- "When" defaults to now and can be edited with the platform date and time pickers; a future
  time is rejected rather than silently clamped.
- Optional note, capped at 200 characters in both the form and the domain.
- Save validates and keeps the user's input on failure.
- Closing a form with unsaved changes asks before discarding them; the form is restored across
  rotation and the save/delete operation lives in the ViewModel.

### History

- Filter chips: All, BP, Sugar, Weight, Body fat.
- Day headings (`TODAY`, `YESTERDAY`, then dates).
- One card per reading with metric icon tile, value, time, and context.
- Tapping a reading opens the editor; deletion lives there behind confirmation.

### Trends

- Metric and range (`7D`, `30D`, `90D`) selectors; the range survives tab switches.
- Summary card: latest, then a metric-specific statistic and count. Blood pressure shows its
  average and a pulse range; blood sugar shows its range and states a separate average across
  meal contexts; weight and body fat show the signed change over the window.
- Line chart drawn with Compose Canvas on the same surface as the cards, never anchored at zero
  just to make a slope visible, and never showing a negative tick for a non-negative metric.
- Blood pressure plots systolic and diastolic as two series, with a **separate pulse chart**
  underneath in its own card. Pulse has its own bpm scale, gaps where a reading has no pulse,
  and an empty-state line when the range contains no pulse at all.
- A day with no reading is simply absent from the x-axis; no zero is invented.

### Meds

- Top bar: `MEDS`, with a plus action that opens the medication editor.
- A date eyebrow and a dose summary (“2 of 5 doses taken today”), or “No doses scheduled today”
  when the day has none. Active medications are listed alphabetically in the display language.
- Every medication has a schedule: a count plus **Daily**, **Weekly** or **Monthly**. Daily counts
  are doses per day; weekly and monthly schedules assign specific days, spread evenly by default
  (2 × weekly → Mon, Thu) and editable day by day.
- Each active card: icon, name, optional dose, schedule label (“2× weekly · Mon, Thu”), optional
  note line, edit action, today's dose controls, a progress line (“Taken 1 of 3 today”, “Taken 1 of
  2 this week”), and the 30-day strip.
- **A dose is the unit of record.** A 3 × daily medication shows three controls today; marking
  one leaves the others open. Weekly and monthly medications show a control only on an assigned
  day; other days read “No dose today · Next Mon, 25 May”.
- Marking a dose asks for its time, prefilled with now; the picker follows the device 12/24-hour
  setting and the stored instant is shown in the current time zone. A marked control is a button
  that opens a menu with **Change time** and **Remove mark**; removal always confirms and a
  snackbar offers **Undo**. Tapping a marked control never removes anything.
- A dose recorded before the schedule changed (fewer doses, a removed day, an import) stays
  visible as an **Extra** control, and the strip shows any day with a recorded mark. Imported
  doses the schedule does not cover are skipped.
- **Last 30 days** strip: filled when every scheduled dose was taken, a smaller filled centre when
  some were, an outline when none, and fainter still for unscheduled or pre-creation days. Today
  has a ring, and the description reports how many days are marked. A dose from an earlier
  scheduled day taken today adds a line such as “Taken late today: 09:15 (for Mon, 8 Dec)”.
- **Archived (N)** section at the bottom: one clickable header with expand/collapse labels and
  read-only cards showing the schedule, archived date, dose count and last taken, opening a full
  read-only dose history with **Restore**.
- Empty state: “No medications yet” with **Add medication**.
- The editor asks for name (required), dose (optional), count + period, the assigned days for
  weekly/monthly, optional reminder times, and notes (optional). Saving validates and trims;
  closing a dirty form asks before discarding. A medication with recorded doses can only be
  **archived**; a medication with no doses can be deleted.
- Active medication cards open a full history and offer **Past dose**. Its **Scheduled day** is
  the day the dose was due; **Taken on** defaults to that day and has a **Today** shortcut for a
  dose taken later. The history shows both the due day and the actual taken day, and correcting a
  late dose's time keeps its actual taken day. Past doses can be corrected or deleted from the
  active history; archived history stays read-only with Restore.
- Reminders are optional local notifications; the notification permission is requested when
  reminders, the end-of-day summary, or automatic-backup failure alerts are enabled.

### Settings

- Language: follows the system by default, with System / English / Polski choices that
  persist locally and reload the app; both languages are declared for Android's per-app
  language setting.
- Unit choices: `mg/dL` or `mmol/L`, `kg` or `lb`.
- Notifications: the optional **End-of-day summary** toggle (off by default), its summary time
  (22:00 by default, editable), and a warning with a settings shortcut when the summary channel
  cannot post. Enabling asks for notification permission.
- Automatic backup: choose a folder with SAF, set a passphrase, and enable a daily
  WorkManager backup. The app keeps the newest 7 automatic files; status, last error, **Back up
  now** and passphrase setup live in this section. Enabling asks for notification permission for
  failure alerts. Failed days, not retries, trigger the low-priority failure notification after
  two failed days and disable automation after three.
- Data section: the reading/medication count, **Export data** (one passphrase-optional `.hcb`
  backup), **Import data** (additive, with a confirmation), and **Delete all readings** with its
  own confirmation. Medications are never bulk-deleted; individual doses can be corrected or
  removed from an active history.
- About: version, local-only privacy statement and the medical disclaimer.

## Data and units

Canonical storage:

- Blood pressure: mmHg integers; pulse bpm.
- Blood glucose: mg/dL.
- Weight: kg.
- Body fat: percent.
- Timestamp: epoch milliseconds, displayed in the device timezone.
- Medication: name, optional dose, structured schedule (count, Daily/Weekly/Monthly and assigned
  days), optional notes and creation time, archive time, and optional reminder flag and local
  wall-clock times.
- Medication intake: one row per scheduled local day and dose number (`dueDate` epoch day +
  `slotIndex`), plus the `takenAt` instant. `takenAt` may be on a later day than `dueDate` for a
  late dose; the due day remains the record's identity for progress, the 30-day strip and the
  end-of-day summary.

Display conversions happen at the edge. Changing units never rewrites stored values. The
editor seeds its fields from the stored value (up to four decimals in a converted unit), not
from the rounded display string, so opening and saving an untouched edit does not silently
change the record.

## Data portability and encryption

The database is encrypted with SQLCipher. A random 256-bit passphrase is wrapped by a
non-exportable AES-GCM key in the Android Keystore and stored in `noBackupFilesDir`. If the key
cannot be opened, the app shows a recovery screen rather than an empty journal. The 0.4.0 → 0.5.0
upgrade copies plaintext rows into a fresh encrypted database, verifies the counts, swaps the
files, opens the result through Room, and only then deletes the plaintext copy; a failure leaves
the original file in place.

**Settings → Export data** writes one `.hcb` file: a versioned header, an optional AES-256-GCM
encryption layer (PBKDF2-HMAC-SHA256, 600,000 iterations), and a ZIP of `manifest.json`,
`readings.csv` and `medications.csv`. Passphrase protection is on by default; turning it off
requires an explicit acknowledgement that the file will be readable by anyone. The backup carries
every reading, every active and archived medication, and every recorded dose. App preferences and
the database key are not included.

**Automatic backup** uses the same `.hcb` writer with a mandatory user passphrase.
The passphrase is wrapped by a separate non-exportable Keystore key and stored in
`noBackupFilesDir`, so WorkManager can run without a prompt. The file remains portable with the
passphrase; deleting app data or losing the Keystore copy does not make existing files readable.
WorkManager runs the daily worker with no network or charging constraint. The first run is
immediate after enabling and later runs are approximately daily; Android may delay them. The
worker writes through a temporary SAF document, reads the completed container back for validation,
then prunes only `health-center-auto-*.hcb` files beyond the newest 7. Failures are counted per
local day: two failed days show a low-priority notification, and three disable automation and
surface the error in Settings. Enabling requests notification permission for those alerts; a
denial leaves the error status in Settings but does not stop backup.

**Import data** detects a protected file, asks for the passphrase, and merges in one Room
transaction. Readings deduplicate by recorded time and metric, medications match by exact name,
and doses match by medication, scheduled day and dose number. Existing data is never deleted or
overwritten. The old split readings/medications CSV actions, strings and tags are removed; those
files are rejected, so there is no second import path.

Validation for readings is a form guard, not medical classification:

- Blood pressure: systolic 60–250, diastolic 40–150, systolic greater than diastolic,
  pulse 30–220.
- Blood glucose: 20–600 mg/dL (1.11–33.3 mmol/L).
- Weight: 20–400 kg (44.1–881.8 lb).
- Body fat: 3–70%.

## Reminders

A medication can opt into local dose reminders. Daily schedules show one editable reminder time per
dose; weekly and monthly schedules show one time, applied to each assigned day. Times are distinct
for daily schedules and validated with the rest of the form. Enabling reminders requests the
notification permission on Android 13+; a denied permission leaves a visible note and does not
block saving.

The scheduler computes the next occurrence per active slot, skipping doses that are already taken,
and installs one inexact `AlarmManager` alarm per slot. Inexact alarms avoid the exact-alarm
permission and Play restriction; Android may deliver a reminder up to about an hour late (and
longer in Doze or battery saver), which is stated in the editor. A fired alarm re-checks the
current medication, schedule and recorded dose
before notifying, then schedules the next occurrence. Boot, wall-clock and time-zone changes
reschedule every medication.

Notifications are private: the lock-screen public version is generic, while the unlocked content
names the medication and time. Tapping opens Meds; the private notification also offers **Taken**
(directly records the dose and shows a Dose recorded confirmation with Undo) and **Snooze ~10 min** (one-off, without
replacing the regular next alarm; the returning notification is marked Snoozed). The editor's
notification warning opens Android's notification settings, and reminder cards show a small
**Notifications off** indicator when posting is unavailable. Marking a dose,
editing or archiving a medication, and disabling reminders cancel the affected alarms and
notifications. Every notification uses the app's white pulse mark as its small icon; the launcher
icon is a separate asset. There is no reminder server, no network path and no exact-alarm
permission.

## End-of-day summary

An optional, device-local setting (off by default, **22:00** by default, editable) posts at most one
notification a day. It counts unrecorded scheduled doses on active medications that existed that
day and lists each affected medication with its own count; if nothing is missing, no notification
is posted. Tapping opens Meds.

The summary uses a separate notification channel, private visibility and a generic public version,
so the lock screen never names a medication. It runs on an inexact daily `AlarmManager` alarm and
is rebuilt on boot, clock and time-zone changes. A summary already posted is updated or cancelled
when doses are recorded, but the app never posts a summary before the alarm. The notification's
number is doses, not medications: a 3 × daily medication with one recorded dose adds two to the
count.

## Past and late doses

An active medication card offers **Past dose**. The dialog separates the **Scheduled day** (the day
the dose was due; up to today, ten years back) from **Taken on** (the actual day, defaulting to the
scheduled day and bounded by it and today). A **Today** shortcut sets the taken date and time to
now, for the missed-Monday-taken-Tuesday case. The dialog lists only the unrecorded slots scheduled
on that day, prefills the time from the reminder or now, and rejects a day with no scheduled slot,
an already-recorded slot, a taken date before the scheduled day, and a future instant. The
ViewModel validates the same rules again.

The record keeps the scheduled day as its due day and stores the actual instant separately, so the
30-day strip, weekly/monthly progress and the end-of-day summary credit the scheduled period; the
card shows a late dose taken today, and the history shows both days. Correcting a late dose's time
preserves its actual taken day. Archived history remains read-only.

## Accessibility

- Every field has a visible label, not just a placeholder.
- Row actions carry named click labels and notes are shown in the rows.
- Chart summaries are available as text; the history list is the full data alternative.
- 48 dp minimum touch targets, including filter chips whose visual height is 32 dp; metric
  values wrap to two lines and the save bar grows instead of clipping at large font scales.
- Tab labels stay on one line and ellipsize, so five tabs at a large font scale cannot reflow
  the fixed-height bar.
- Colour is reinforced by icons, labels, and values.
- `FLAG_SECURE` keeps readings and medication records out of the recents thumbnail and screen
  recordings.
- Each dose control is a real button; a taken dose has a check glyph and a labelled options
  action instead of pretending to be a toggle. The 30-day strip encodes taken days by fill and
  reports the marked count in its description, so it never relies on colour alone; the card's
  edit action names the medication.
- The late-dose line, the dialog's Scheduled day / Taken on / Taken at labels and the late hint
  are text, not colour-only. The end-of-day summary names medications only on the unlocked
  notification; the public version is generic.

## Non-goals for the first release

- Accounts, sync, or cloud storage.
- Medical interpretation, risk scores, or reference ranges.
- Reminders, notifications, per-dose timing, and automatic due-day scheduling. (Reminders and per-dose times shipped later; see above.)
- Recording an unplanned extra dose on an unscheduled day, or moving an existing dose to another
  day. Late doses and time correction are supported; see above.
- Health Connect or wearable import.
