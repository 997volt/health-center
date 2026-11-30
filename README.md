# Health Center

A private, local-only Android journal for **blood pressure, blood sugar, weight, and body fat**.

Health Center is designed as a sibling of [997volt/workout](https://github.com/997volt/workout):
the same near-black Compose surfaces, soft raised cards, colour-coded icon tiles, tracked-out
screen titles, and a bottom tab bar with a selected pill. The domain is different — this app is
about four everyday measurements and the direction they form over time.

> **Status:** MVP implemented. [Download the latest signed APK](https://github.com/997volt/health-center/releases/latest) for Android 8.0+.
> The download currently corresponds to the 0.1.0 tag; language selection below is on `main` for the next release.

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

*Screenshots use a seeded demo timeline. The app itself ships with no sample data.*

The log sheet starts with the metric choice, keeps the active unit visible, and pins the
save action above the keyboard. Fixing a reading uses the same screen with saveable values
and a delete action in the top bar.

<p align="center"><img src="docs/screenshots/log.png" alt="Log reading form" width="300"></p>

## What works

- **Log a reading** for blood pressure (systolic, diastolic, optional pulse), blood sugar
  (with meal context), weight, or body fat.
- **Backdate** with the platform date and time pickers; add a short note.
- **Edit or delete** any saved reading. Deletions and saves are confirmed.
- **Today** shows the latest value for all four metrics and the newest readings.
- **History** groups readings by local day and filters by metric.
- **Trends** shows 7, 30, or 90 days for one metric, with a custom Compose-canvas chart,
  latest value, summary and recent readings. Blood pressure has systolic and diastolic series.
- **Units** switch between `mg/dL`/`mmol/L` and `kg`/`lb` without rewriting stored values.
- **Language** follows the system by default, with a persisted choice between System, English,
  and Polski in Settings. Changing it reloads the app in the new language.
- **Delete all** with a confirmation sheet and a count of what will be removed.

The design deliberately avoids medical interpretation: there are no built-in “normal” or “high”
classifications and no target bands. It is a record, not a diagnosis.

## Privacy

- No account, no cloud sync, no analytics.
- **No network permission** is declared. There is nowhere for the data to go.
- Android backup and device-to-device transfer are excluded in
  `data_extraction_rules.xml` and `backup_rules.xml`.
- Readings live in app-private Room storage; unit choices live in app-private preferences.
- The one irreversible action — deleting all readings — is behind a confirmation sheet.

`ManifestPrivacyTest` asserts the no-permission and no-backup facts so the README cannot drift
from the package.

## Build

Requirements:

- JDK 17 or newer
- Android SDK with platform 37 and build-tools 36.0.0
- A `local.properties` pointing at the SDK if it is not on the default path

```bash
./gradlew assembleDebug
# app/build/outputs/apk/debug/app-debug.apk
```

Quality gate:

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

The repository carries the wrapper (Gradle 9.8.2) and can use a workspace-local `.toolchain/`
via `tools/android-env.sh`. That directory is machine-specific and gitignored; CI or another
machine can supply a normal JDK/SDK instead.

## Tests

| Layer | Coverage |
|---|---|
| Domain | Unit conversions, display precision, every validation rule, future timestamps |
| Persistence | Room insert/update/delete/clear and newest-first ordering (Robolectric) |
| Compose | Empty dashboard, latest values and unit conversion; language selection wiring |
| Localisation | Every translatable resource has Polish copy, and format placeholders match |
| Manifest | No permissions, backup/transfer excluded |

The implementation currently has 29 tests.

## Architecture

```
MainActivity
  └─ HealthCenterApp        one activity, four tab roots, modal editor route
       ├─ TodayScreen       latest + recent
       ├─ HistoryScreen     filter + day-grouped record
       ├─ TrendsScreen      metric/range + Canvas chart
       ├─ SettingsScreen    units, data ownership, delete-all
       └─ ReadingEditorScreen
HealthViewModel
  ├─ ReadingRepository  Flow<List<HealthReading>>
  ├─ HealthDatabase     Room, version 1, schema committed under app/schemas
  └─ HealthPreferences  unit choices
```

- **Kotlin + Jetpack Compose + Material 3**, fixed dark theme, no dynamic colour.
- **Room** stores one canonical reading shape; display conversion happens in the UI layer.
- **No navigation library yet:** the app has one level of navigation, so tab state and the
  editor route live in one composable. A navigation graph can be added when a second depth is
  genuinely needed.
- **Canonical units:** mmHg, bpm, mg/dL, kg, percent, epoch milliseconds. Unit changes never
  rewrite the database.

Build stack: AGP 9.4.1 · Kotlin 2.4.21 · Gradle 9.8.2 · Compose BOM 2026.09.00 · compile/target
SDK 37 · minSdk 26.

## Documentation

- [Product and UI direction](docs/design.md)
- [Room v1 schema](app/schemas/io.github.volt997.healthcenter.data.local.HealthDatabase/1.json)
- [Release process](docs/RELEASING.md)
- [Changelog](CHANGELOG.md)

## Medical note

Health Center is a personal record, not a medical device. It does not diagnose, treat, or give
emergency guidance. Talk to a qualified clinician about what readings mean for you.
