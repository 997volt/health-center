# Health Center

[![CI](https://github.com/997volt/health-center/actions/workflows/ci.yml/badge.svg)](https://github.com/997volt/health-center/actions/workflows/ci.yml)

A private, local-only Android journal for **blood pressure, blood sugar, weight, body fat, and the medications you take**.

Health Center is designed as a sibling of [997volt/workout](https://github.com/997volt/workout):
the same near-black Compose surfaces, soft raised cards, colour-coded icon tiles, tracked-out
screen titles, and a bottom tab bar with a selected pill. The domain is different — this app is
about four everyday measurements, the medications you take, and the direction they form over
time.

> **Status:** 0.8.1 released. [Download the signed APK](https://github.com/997volt/health-center/releases/latest)
> for Android 8.0+. The database is encrypted at rest, and Settings exports one passphrase-
> protected (or deliberately unprotected) `.hcb` backup containing every reading and medication.
> 0.6.0 added optional local dose reminders, a **Past dose** action and a correctable active
> medication history (Room v4). **0.6.1** added Taken/Snooze notification actions with Undo,
> notification-settings access and a notifications-off card indicator. **0.7.0** added optional
> daily automatic local backup to a user-selected folder. **0.8.0** added an opt-in end-of-day
> summary notification and late-dose recording; neither changed the Room schema or the backup
> format. **0.8.1** replaces the notification bell with the app's white pulse mark.
>
> **Google Play:** the app is **not** submitted to Play. The listing copy, health/data-safety
> answers and submission checklist in [play/README.md](play/README.md) and
> [play/QUICKSTART.md](play/QUICKSTART.md) cover 0.3.0; the Play screenshots are still 0.2.0
> captures and must be recaptured before a submission. That step needs the developer's Play
> Console account.

<table>
  <tr>
    <td><img src="docs/screenshots/today.png" alt="Today dashboard" width="280"></td>
    <td><img src="docs/screenshots/history.png" alt="History timeline" width="280"></td>
    <td><img src="docs/screenshots/trends.png" alt="Trends chart" width="280"></td>
    <td><img src="docs/screenshots/settings.png" alt="Settings" width="280"></td>
  </tr>
  <tr>
    <td align="center">Today</td>
    <td align="center">History</td>
    <td align="center">Trends</td>
    <td align="center">Settings</td>
  </tr>
</table>

*Screenshots use a seeded demo timeline; the app itself ships with no sample data.*

The log form starts with the metric choice, keeps the active unit visible, and pins the save
action above the keyboard. Fixing a reading uses the same screen; closing a changed form asks
before discarding it, and an existing reading can be deleted from the top bar.

<p align="center"><img src="docs/screenshots/log.png" alt="Log reading form" width="300"></p>

<p align="center"><img src="docs/screenshots/meds.png" alt="Medications tab with daily taken chip and 30-day strip" width="300"></p>

*Medications: separate dose controls with their times, schedules, the 30-day strip and the archive.*

## What works

- **Log a reading** for blood pressure (systolic, diastolic, optional pulse), blood sugar
  (with meal context), weight, or body fat.
- **Backdate** with the platform date and time pickers; add a short note. Notes are visible in
  the reading rows, not only in the editor.
- **Edit or delete** any saved reading. Closing an edited form with unsaved changes asks first;
  deletions use a confirmation dialog, and both save and delete report failures.
- **Today** opens with the four latest-reading cards, then the log action and the snapshot date
  line. Metric cards open the matching trend; the newest readings live on History.
- **History** groups readings by local day and filters by metric.
- **Trends** shows 7, 30, or 90 days for one metric, with a custom Compose-canvas chart,
  latest value, summary and recent readings. Blood pressure has systolic and diastolic series
  plus a pulse range; blood sugar shows a range with a separate average across meal contexts.
- **Units** switch between `mg/dL`/`mmol/L` and `kg`/`lb` without rewriting stored values.
  Editing a reading preserves its stored precision instead of rounding it to the display copy.
- **Language** follows the system by default, with a persisted choice between System, English,
  and Polski in Settings. Changing it reloads the app in the new language; both languages are
  declared in `res/xml/locales_config.xml` for Android's per-app language settings.
- **Back up and restore** all readings, medications, reminder settings and doses as one
  passphrase-protected (or deliberately unprotected) `.hcb` file through Android's file picker.
  Import merges by reading time/metric and medication name, so importing the same file twice is
  safe; it never deletes or overwrites existing data.
- **Automatic backup** writes an encrypted `.hcb` once a day to a folder you choose
  with Android's file picker. It runs through WorkManager while the app is closed, keeps the
  newest 7 automatic files, validates the new file before pruning, and never touches manual
  exports or unrelated files. The automatic passphrase is user-set and Keystore-wrapped for
  automation; it is still required to restore the file elsewhere. WorkManager may delay the
  daily run (Doze, battery saver, device locked, or a force-stop), and a backup stored only on
  the phone is lost with the phone. Two failed days trigger a low-priority notification; three
  disable automation until it is fixed and re-enabled.
- **Delete all** readings with a confirmation dialog and a count of what will be removed.
- **Medications**: each medication has a schedule — a count plus Daily, Weekly or Monthly, with
  weekly/monthly days assigned automatically and editable. A dose is the unit of record: a
  3 × daily medication shows three controls a day, each with its own time, and marking one leaves
  the others open. Marking asks for the time; a marked dose can be given a new time or removed
  only through its menu and a confirmation, with Undo. Every card shows the last 30 days of
  doses, and the top of the tab summarises doses taken today. A medication can opt into local
  dose reminders (with Taken / Snooze notification actions and Undo on the Taken confirmation), and
  an active card can record a **Past dose** for a missed day. The same dialog separates the
  scheduled day from the day it was taken, so a Monday dose taken on Tuesday is recorded as a late
  Monday dose; the card shows it was taken late today and the history shows both days. Active
  cards also open a full history where a dose time can be corrected or the dose deleted with Undo.
  A card shows **Notifications off** if its reminders cannot currently post.
  Deleting a medication with doses archives it instead: an Archived section keeps its full
  read-only history and can restore it. Only a medication with no doses can be deleted outright.
- **End-of-day summary** (optional): one notification at the chosen time (22:00 by default) states
  how many doses were not recorded and names each affected medication; tapping it opens Meds. It is
  skipped when every scheduled dose was recorded, and its lock-screen version does not name a
  medication.

The design deliberately avoids medical interpretation: there are no built-in “normal” or “high”
classifications and no target bands. It is a record, not a diagnosis. The end-of-day summary
reports unrecorded doses; it does not label them as a failure.

## Privacy

- No account, no analytics. Health Center itself has no cloud service; optional automatic backup
  writes to a folder you choose, and a cloud-backed folder may be synchronized by its provider.
- **No network permission** is declared. Automatic backup writes only to the folder you choose.
- The runtime **notification** permission is requested when you enable dose reminders, the
  end-of-day summary, or automatic-backup failure alerts. `RECEIVE_BOOT_COMPLETED` rebuilds those
  alarms after a reboot. WorkManager adds the normal `WAKE_LOCK` permission so a background backup
  can finish; it contributes no network access. The built package also carries the signature-level
  AndroidX receiver permission. `tools/verify-release-permissions.sh` fails CI if any other
  permission, especially `INTERNET`, appears in an APK.
- Dose reminders and the optional end-of-day summary are local notifications. They use Android's
  inexact alarms, so they can arrive up to about an hour late (longer in Doze or battery saver),
  and never leave the device. The summary's lock-screen version is generic and never names a
  medication.
- Android backup and device-to-device transfer are excluded in
  `data_extraction_rules.xml` and `backup_rules.xml`.
- Readings, medication names/doses/schedules/reminder times/notes, and recorded doses (including
  doses recorded as taken late) live in app-private SQLCipher-encrypted Room storage; unit,
  language and end-of-day summary choices live in app-private preferences. `FLAG_SECURE` blocks
  screenshots and the recents thumbnail.
- Export/import is user-initiated: a file leaves the app only where the user points the system
  picker, and the app never uploads it.
- Deleting one reading or all of them is irreversible and confirmed by a dialog. A medication
  with recorded doses is archived, not deleted. Individual doses can be removed from an active
  medication's history with Undo; clearing the app's data or uninstalling removes everything.

`ManifestPrivacyTest` checks the source manifest and, when the build output exists, the merged
manifest. The final APK is checked in CI by `tools/verify-release-permissions.sh`. The full
statement is in [PRIVACY.md](PRIVACY.md).

## Build

Requirements:

- JDK 17 or newer
- Android SDK with platform 37 and build-tools 36.0.0
- A `local.properties` pointing at the SDK if it is not on the default path

```bash
./gradlew assembleDebug
# app/build/outputs/apk/debug/app-debug.apk

./gradlew assembleRelease
# app/build/outputs/apk/release/app-release.apk (signed from keystore.properties, or unsigned)
```

Quality gate:

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
# with an emulator or device:
./gradlew connectedDebugAndroidTest
# verify the built APK's permissions:
tools/verify-release-permissions.sh app/build/outputs/apk/debug/app-debug.apk
```

The release uses R8 and resource shrinking: the 0.1.0 APK was ~12.9 MB, 0.4.0 was ~1.4 MB,
and 0.6.1 is about 9 MB because it bundles SQLCipher's native library. CI
(`.github/workflows/ci.yml`) runs the unit/lint/release gate, the APK permission check, and an
emulator suite that includes the encryption migration and backup round-trip tests.

The repository carries the wrapper (Gradle 9.8.2) and can use a workspace-local `.toolchain/`
via `tools/android-env.sh`. That directory is machine-specific and gitignored; CI or another
machine can supply a normal JDK/SDK instead.

## Tests

| Layer | Coverage |
|---|---|
| Domain | Unit conversions, editable-precision round trips, every validation rule, note limits, decimal parsing, per-metric invariants, future timestamps, end-of-day missing-dose counting |
| Persistence | Room insert/update/delete/clear, newest-first ordering, update-missing failure, unreadable-row handling, medication save/toggle/unique-day/cascade delete/import/export snapshot, v1 → v2 migration with a real v1 database file (Robolectric) |
| CSV | Round-trip with commas/quotes/newlines, BOM, bad rows, bad headers, future rows, unknown meal contexts; medication round trip, merge-by-name and skipped rows |
| Notifications | End-of-day summary copy in both languages, generic lock-screen version, Meds deep link, alarm registration, delivery/refresh, notification permission state (Robolectric) |
| Compose | Empty dashboard, latest values, notes in rows, editor discard/validation, medication list/taken toggle/editor/delete, past and late dose dialog, late-dose history display, settings delete-all/import/loading, day-summary controls, filter-chip touch target (Robolectric) |
| Localisation | Every translatable resource has Polish copy, placeholders match, Polish genitive dates |
| Locale | `MainActivity` applies the persisted language before content; `FLAG_SECURE` is set |
| Manifest | Source/merged reminder permissions, WorkManager WAKE_LOCK, no network, backup/transfer wiring |
| Build guard | `gradlew` keeps the workspace-toolchain bootstrap |
| Device | Empty Today screen launches (instrumentation smoke test) |

The unit suite currently has 289 tests plus an instrumentation suite for launch, encryption,
migration, automatic-backup passphrase wrapping and backup; the migration tests run in the unit
suite against real v1 and v2 database files, and Robolectric covers reminder validation, occurrence
calculation and alarm registration, the end-of-day summary pipeline and late-dose entry.
`./gradlew testDebugUnitTest` reports the exact count.

## Architecture

```
MainActivity
  └─ HealthCenterApp        one activity, five tab roots, modal editor routes
       ├─ HistoryScreen     filter + day-grouped record
       ├─ TrendsScreen      metric/range + charts (pulse has its own)
       ├─ TodayScreen       latest readings, log action, snapshot
       ├─ MedicationsScreen schedules, dose controls, late doses, 30-day strip, archive
       ├─ SettingsScreen    units, language, notifications, automatic/manual backup, delete-all
       ├─ ReadingEditorScreen
       │    ├─ EditorFields  metric selector + numeric fields
       │    └─ EditorChrome  date/time card + save bar
       ├─ MedicationEditorScreen   name, dose, schedule + days, notes; archive/delete
       └─ MedicationHistoryScreen  every dose, due and actual day, Restore
HealthViewModel
  ├─ ReadingRepository    Flow<List<HealthReading>>
  ├─ MedicationRepository Flow<List<Medication>> + recorded doses
  ├─ ReadingCsv           canonical-units CSV encode/decode
  ├─ MedicationCsv        schedules, archive state + doses encode/decode
  ├─ DaySummaryCalculator unrecorded-dose count for one local day
  ├─ DaySummaryScheduler  one inexact daily summary alarm
  ├─ DaySummaryReceiver / Delivery / Refresher  post, update or cancel the summary
  ├─ DaySummaryNotifications  private summary channel + generic public version
  ├─ HealthDatabase       Room, version 4, migrations, schemas committed
  ├─ HealthPreferences    unit, language and end-of-day summary choices
  ├─ AutomaticBackupWorker   WorkManager daily encrypted SAF copy
  ├─ AutomaticBackupEngine   retention, failure threshold, serialisation
  ├─ BackupPassphraseStore   Keystore-wrapped automatic passphrase
  └─ SafBackupFolder         persisted folder tree + automatic file prefix
```

- **Kotlin + Jetpack Compose + Material 3**, fixed dark theme, no dynamic colour.
- **Room** stores one canonical reading shape; display conversion happens in the UI layer. Each
  reading's invariant (only the fields belonging to its metric) is enforced at construction, and
  an unreadable stored row is skipped instead of crashing the timeline.
- **No navigation library:** the app has one level of navigation, so tab state and the editor
  route live in one composable. A `SaveableStateHolder` keeps each tab's scroll/range state, and
  save/delete progress lives in the ViewModel so a rotation cannot duplicate a write.
- **Canonical units:** mmHg, bpm, mg/dL, kg, percent, epoch milliseconds. Unit changes never
  rewrite the database.
- **The clock** is provided through `LocalNow` and updates every minute, so “Today” labels and
  the trend window do not go stale while a screen stays open.

Build stack: AGP 9.4.1 · Kotlin 2.4.21 · Gradle 9.8.2 · Compose BOM 2026.09.00 · compile/target
SDK 37 · minSdk 26.

## Documentation

- [Review findings and fix log](docs/REVIEW.md)
- [Product and UI direction](docs/design.md)
- [0.4.0 change specification](docs/PLANNED_CHANGES.md)
- [End-of-day summary and late-dose implementation record](docs/PLANNED_DOSE_SUMMARY_AND_LATE_DOSES.md)
- [Encrypted storage and whole-data backup design](docs/PLANNED_BACKUP_ENCRYPTION.md)
- [Privacy policy](PRIVACY.md) and the [hosted version](https://997volt.github.io/health-center/privacy.html)
- [Third-party notices](docs/THIRD_PARTY_NOTICES.md)
- [Google Play submission package](play/README.md)
- [Room v1 schema](app/schemas/io.github.volt997.healthcenter.data.local.HealthDatabase/1.json)
  and [v2 schema](app/schemas/io.github.volt997.healthcenter.data.local.HealthDatabase/2.json)
- [Release process](docs/RELEASING.md)
- [Changelog](CHANGELOG.md)
- [License](LICENSE) (MIT)

## Medical note

Health Center is a personal record, not a medical device. It does not diagnose, treat, or give
emergency guidance. Talk to a qualified clinician about what readings mean for you.
