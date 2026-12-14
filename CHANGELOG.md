# Changelog

## 0.8.1 — 2026-12-14

- The notification small icon is now the app's white pulse mark instead of the generic bell. It
  applies to dose reminders, the Taken confirmation, Snoozed reminders, the end-of-day summary
  and backup-failure notices. Notification text, channels, actions, the launcher icon and
  permissions are unchanged.

## 0.8.0 — 2026-12-12

- Optional **End-of-day summary**: one notification at a chosen time (22:00 by default) states how
  many scheduled doses were not recorded and names each affected medication; tapping opens Meds.
  It is skipped when every scheduled dose was recorded, uses a separate notification channel, and
  keeps medication names off the lock screen. The setting is off by default and device-local.
- The summary uses one inexact daily alarm, rebuilt after boot, clock and time-zone changes. A
  posted summary is refreshed or cancelled when doses are recorded, but no summary is posted
  before its alarm. A tapped or dismissed summary is not re-posted, a late dose clears the summary
  for its scheduled day, a new day's summary is a fresh alert, and each alarm carries its target
  day so an app start cannot replace a still-pending alarm.
- **Late doses**: the Past dose dialog now separates the scheduled day from the day the dose was
  actually taken. A **Today** shortcut records "missed Monday, taken Tuesday" as a late Monday dose
  with the actual instant; the card shows it was taken late, the history shows both days, and
  changing its time no longer moves it back to the scheduled day. Imported or time-zone-shifted
  records that already display before their due day keep a working **Change time** action.
- No database schema change, no `.hcb` format change and no new permission. Existing 0.7.0 data
  and backups remain compatible. The end-of-day summary choice is not included in backups.

## 0.7.0 — 2026-12-06

- Optional **Automatic backup**: a daily encrypted `.hcb` copy in a folder selected through
  Android's file picker. WorkManager runs it while the app is closed; the newest 7 automatic
  backups are kept, and manual exports or unrelated files are never deleted.
- The automatic passphrase is user-set and wrapped by a non-exportable Keystore key so the daily
  run needs no prompt. It is still required to restore the backup on another device.
- New backups are read back and parsed before retention deletes older files. Failed days, not
  WorkManager retries, drive the warning/disable thresholds: two failed days show a low-priority
  notification that opens Settings, and three disable automation. Missing folder/passphrase
  fails fast instead of retrying forever.
- WorkManager adds only the normal `WAKE_LOCK` permission. The unused network-state and
  foreground-service permissions it contributes are removed; there is still no `INTERNET`.
  Enabling automatic backup requests notification permission for failure alerts.
- Erasing the database now cancels and forgets automatic backup before the empty database can be
  written to the folder.
- No database schema change. Existing 0.6.1 data and `.hcb` backups remain compatible.

## 0.6.1 — 2026-12-05

- Reminder notifications now offer **Taken** and **Snooze ~10 min** actions. Taken records the dose
  on its due day at the tap time and shows a Dose recorded confirmation with Undo; Snooze schedules
  a one-off reminder about ten minutes later without replacing the regular next alarm, and the
  reappearing notification is marked Snoozed.
- The reminder warning opens the reminder notification channel and includes a settings shortcut.
  Medication cards whose reminders cannot post show a small **Notifications off** indicator, and
  the editor reports permission changes to the card immediately.
- Reliability fixes: Taken dismisses its notification and snooze independently of rescheduling,
  pending snoozes survive application startup rescheduling, missing notification channels are
  recreated before posting, and reminder taps close any open editor/history so Meds is visible.
- No database schema change. Existing 0.6.0 data and backups remain compatible.

## 0.6.0 — 2026-12-04

- Optional local dose reminders per medication. Daily schedules get one reminder time per dose;
  weekly/monthly schedules get one time on each assigned day. Reminder times are editable and
  validated as distinct.
- Reminders run through Android alarms and notifications, are skipped for doses already taken,
  survive reboot/time-zone/time changes, and open the Meds tab when tapped. The notification is
  private on the lock screen.
- The notification permission is requested only when reminders are enabled. No network permission
  is added; reminders never leave the device and may be delayed by Android battery optimisation.
- Room v4 adds the reminder columns non-destructively. Older 0.5.0 backups still import because
  the medication CSV decodes the previous header with reminders off.
- An active medication has a **Past dose** action: choose a date up to today (yesterday by
  default), a scheduled dose slot, and a time (prefilled from that dose's reminder when set).
  Unscheduled days, already-recorded slots and future times cannot be saved.
- Active medication cards open a full history, where a past dose's time can be corrected or the
  dose deleted with Undo. Archived history stays read-only with Restore.
- Reminder delivery is inexact: Android may deliver up to about an hour late, longer in Doze or
  battery saver, and the editor says so.

## 0.5.0 — 2026-12-03

- The database is now encrypted at rest with SQLCipher. A random 256-bit key is wrapped by a
  non-exportable Android Keystore key; the app fails closed instead of opening an empty database
  if the key cannot be opened.
- Upgrading from 0.4.0 copies the plaintext data into the encrypted database, verifies the row
  counts, then swaps and removes the plaintext file. A failure keeps the original data and shows a
  recovery screen.
- Import/export is now one whole-data `.hcb` backup: every reading, medication (active or
  archived) and dose in a single file. Passphrase protection is on by default; it can be turned
  off with an explicit warning, and the file then imports without a passphrase.
- Import is additive and idempotent: readings deduplicate by time and metric, medications match by
  name, and doses match by day and dose number. One transaction; nothing is deleted or overwritten.
- The four separate readings/medications CSV actions are gone. The 0.4.0 split CSVs are rejected
  with a clear message; the Settings screen has one **Export data** and one **Import data** action.

## 0.4.0 — 2026-12-02

- Bottom tabs are now History, Trends, Today, Meds, Settings; Today is still the tab the app
  opens on and the one system back returns to.
- Today shows the four latest-reading cards first, then the log action, then the snapshot date
  line; the Recent list is gone.
- Trends gives blood pressure a separate pulse chart under the systolic/diastolic chart.
- Medication schedules are structured: a count plus Daily, Weekly or Monthly, with weekly and
  monthly days assigned automatically and editable.
- A dose is recorded separately: a 3 × daily medication has three marks a day, each with its own
  time. Marking asks for the time, times follow the current zone, and a marked dose offers Change
  time and a confirmed Remove mark with Undo.
- Deleting a medication with recorded doses archives it instead; an Archived section shows its
  read-only history and can restore it. A medication with no doses can still be deleted.
- The Settings “Delete all medications” action is removed so no UI path deletes dose history.
- A dose recorded before a schedule change stays visible as an **Extra** control instead of
  disappearing; imported doses the schedule does not cover are skipped.
- The archive section is one clickable control, a taken dose is a proper button, the editor's
  schedule controls wrap on narrow screens, and the time picker follows the device 24-hour
  setting.
- The v2 → v3 migration backs up recorded doses before rebuilding, so history survives even if
  foreign keys are enabled during the upgrade.
- Room v3 rebuilds the medication tables (old free-text frequency becomes 1 × daily, every old
  mark becomes dose 1). The medication CSV carries the schedule, archive state, due date and dose
  number; the 0.3.0 free-text medication CSV is rejected.

## 0.3.0 — 2026-12-02

- A **Meds** tab: keep a list of medications with an optional dose, a free-text "how often"
  label and notes, and mark each medication taken once per local day. Every card shows the last
  30 days of marks (filled for a marked day, outlined otherwise) and a "taken today" chip.
- Medication notes are shown on the card; name, dose and how-often are validated and trimmed,
  and the list sorts in the app's display language ("Łosoś" before "Mleko" in Polish).
- The taken day is read when the chip is tapped, so a list left open across midnight cannot
  mark yesterday.
- Medication CSV export and import through the system file picker. The export carries every
  daily mark and the time it was made; import merges by name, counts malformed rows and can be
  run twice safely.
- Delete all medications (and their daily marks) from Settings, separately from Delete all
  readings; each dialog says what it removes.
- The 30-day strip reports how many of its days are marked to a screen reader, and tab labels
  stay on one line at large font scales.
- Room database v2 with a non-destructive v1 → v2 migration. Existing readings survive; the
  migration test covers the upgrade.

## 0.2.0 — 2026-11-30

- Full Polish translation, selected automatically when the device language is Polish.
- Language setting with System default, English, and Polski; the choice is stored on the device
  and declared for Android's per-app language settings.
- CSV export and import through the system file picker, with a skipped-row count and a
  duplicate warning; canonical units and quoted notes.
- Notes are visible in reading rows; blood-pressure trends show a pulse range and blood-sugar
  trends show a range plus a separately labelled average across meal contexts.
- Editing a reading no longer rounds its stored value to the display precision.
- 48 dp filter-chip touch targets, wrapping language chips, a Today "view all" action, the app
  version in About, and two-line metric values for large font scales.
- Back from a non-Today tab returns to Today; closing a changed form asks before discarding;
  save/delete progress survives rotation and is single-flight.
- Corrected lb/mmol range copy, a domain-level note limit, stricter decimal parsing, and
  tolerant handling of unreadable rows.
- Genitive Polish dates ("24 maja"), a ticking clock for relative labels, and persisted tab
  state.
- `FLAG_SECURE`, R8/resource shrinking (release APK ~1.4 MB), locale filters, CI, a device
  smoke test and an APK permission verifier.
- MIT license, privacy policy and third-party notices.

## 0.1.0 — 2026-11-29

The first public build of Health Center.

- Log blood pressure, blood sugar, weight, and body fat.
- Optional pulse for blood pressure and meal context for glucose.
- Edit and delete readings, with backdating and notes.
- A Today snapshot with the latest value for each metric.
- A day-grouped, metric-filterable History.
- 7/30/90-day Trends charts for every metric, including dual blood-pressure series.
- Device-level units for glucose (`mg/dL` / `mmol/L`) and weight (`kg` / `lb`).
- Delete-all with a count and confirmation.
- Local-only Room storage, no permissions, no network, and no Android backup or transfer.
