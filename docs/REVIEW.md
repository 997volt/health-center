# Health Center — code review and remediation log

**Review date:** 2026-11-30 (first pass, 0.1.0/0.2.0), 2026-12-01 (second pass, unreleased
0.3.0 Medications work — see the second-pass section at the end of this file).
**Scope:** every Kotlin source and test file, all resources, the manifest, Gradle configuration,
the design/release documentation, and the shipped `dist/` artifacts.

This file is the durable record of the review. Each finding has a stable id (`R1`…), a severity,
and a status. The status is updated in the same commit as the fix; the git log is the
authoritative record of the commits.

## How the review was performed

- Read every file under `app/src/main`, `app/src/test`, `app/schemas`, `docs/`, and the Gradle
  files.
- Ran the quality gate fresh: `./gradlew testDebugUnitTest --rerun-tasks lintDebug`
  → **29 tests, 0 failures; lint clean**.
- Inspected the shipped release APK with `aapt2`/`apksigner`: `versionCode=1`, `versionName=0.1.0`,
  minSdk 26, targetSdk 37, not debuggable, signed by the certificate in
  `~/health-center-signing/health-center-release.jks`, and `dist/SHA256SUMS.txt` verifies.
- Checked the merged release manifest: the only permission is the AndroidX self-defined
  `io.github.volt997.healthcenter.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`; there is no
  `INTERNET` permission.
- No emulator or AVD was available on the review machine, so the review is source/static plus
  artifact inspection rather than a hands-on device pass. Items that need a device are called out.

## Severity

| Level | Meaning |
|---|---|
| **High** | Can change or lose recorded health data, or blocks a core use case. |
| **Medium** | User-visible bug, accessibility/privacy gap, or a latent future failure; a workaround exists. |
| **Low** | Polish, maintainability, documentation, or build hygiene. |

## Fix status summary

Status values: **open**, **fixed**, **documented** (deliberately not changed, with a rationale),
**not reproducible** (could not confirm).

| Id | Sev | Finding | Status |
|---|---|---|---|
| R1 | High | Editing a saved reading silently rewrites its stored precision | fixed |
| R2 | High | No export/import, while every OS backup path is disabled | fixed |
| R3 | High | Unit-range helper text rejects its own endpoints (44 lb, 882 lb, 1.1 mmol/L) | fixed |
| R4 | High | Blood sugar "Average" mixes meal contexts | fixed |
| R5 | Medium | Filter chips are 32 dp touch targets, below the 48 dp claim | fixed |
| R6 | Medium | System back exits the app from History/Trends/Settings | fixed |
| R7 | Medium | The editor discards unsaved input without confirmation | fixed |
| R8 | Medium | Settings' three language chips sit in a non-wrapping Row | fixed |
| R9 | Medium | No database migration path; unsafe enum decoding | fixed |
| R10 | Medium | Save state in composition: rotation mid-save can duplicate a reading | fixed |
| R11 | Medium | `ManifestPrivacyTest` checks source text, not the merged package | fixed |
| R12 | Medium | `GradlewToolchainTest` referenced by `gradlew` does not exist | fixed |
| R13 | Medium | Polish month case is wrong in several date formats ("24 maj" vs "24 maja") | fixed |
| R14 | Medium | SYSTEM locale sourced from `Resources.getSystem()`, no per-app locale integration | fixed |
| R15 | Medium | Notes are effectively hidden; optional pulse is never analyzed | fixed |
| R16 | Medium | Settings has no loading state and briefly shows empty/default data | fixed |
| R17 | Medium | Stale `now`/today, lost Trends range and list scroll state | fixed |
| R18 | Medium | No LICENSE, privacy policy, or third-party notices | fixed |
| R19 | Medium | No CI workflow; the quality gate and safety-net tests are manual | fixed |
| R20 | Medium | Test coverage gaps: MainActivity locale, editor, Trends, History, delete-all, dates | fixed |
| R21 | Low | `displayValue` shows `0.0` instead of “—” for missing values | fixed |
| R22 | Low | Updating a missing row silently reports success | fixed |
| R23 | Low | `runCatching` swallows `CancellationException` | fixed |
| R24 | Low | Room flow collected eagerly while backgrounded | fixed |
| R25 | Low | Note length is UI-only; long paste is silently ignored | fixed |
| R26 | Low | Decimal parsing accepts scientific/hex/typed-suffix forms | fixed |
| R27 | Low | Date picker has no minimum date; time picker allows a future time | fixed |
| R28 | Low | `errorFor` in the editor duplicates `ReadingValidation.problemFor` | fixed |
| R29 | Low | A field can carry two problems and only the last is shown | fixed |
| R30 | Low | No `FLAG_SECURE`; health values appear in the recents thumbnail | fixed |
| R31 | Low | Room storage is not encrypted | documented |
| R32 | Low | `testTagsAsResourceId` ships in production builds | fixed |
| R33 | Low | Large-font truncation in metric cards and the fixed Save button | fixed |
| R34 | Low | Today's date eyebrow implies a today snapshot, but cards show latest-ever | fixed |
| R35 | Low | Metric labels are capitalised but reused mid-sentence | fixed |
| R36 | Low | Chart y-axis can show negative ticks for body fat | fixed |
| R37 | Low | Today shows only four recent rows with no “see all” | fixed |
| R38 | Low | About does not show the app version | fixed |
| R39 | Low | R8 is disabled; 12.9 MB APK with a 32 MB uncompressed dex | fixed |
| R40 | Low | APK carries ~80 dependency locales; no `localeFilters` | fixed |
| R41 | Low | `buildToolsVersion = 36.0.0` with `compileSdk = 37` | documented |
| R42 | Low | `testInstrumentationRunner` declared but no `androidTest` source set | fixed |
| R43 | Low | Gradle 10 deprecation warnings; configuration cache unused | documented |
| R44 | Low | `AppTextButton` is dead code; `TestTags.EDITOR_DELETE` is never applied | fixed |
| R45 | Low | Three near-identical reading-row composables | fixed |
| R46 | Low | `ReadingEditorScreen.kt` is 828 lines with mixed responsibilities | fixed |
| R47 | Low | Duplicate `tab_*`/`title_*` string pairs | fixed |
| R48 | Low | Hard-coded unit strings outside resources | fixed |
| R49 | Low | No previews, no version catalog | fixed |
| R50 | Low | README/design docs overstate several guarantees | fixed |
| R51 | Low | Test brittleness: hard-coded English copy, fixed Robolectric SDK 35 | fixed |
| R52 | Low | `HealthReading` permits impossible field combinations | fixed |
| R53 | Low | Metric cards open Trends without a visible affordance | fixed |
| R54 | Low | No device/instrumentation test at all | fixed |

---

## High

### R1 — Editing silently changes stored precision

The editor seeds numeric fields from *display*-formatted values, not the stored value:

- `HealthFormat.glucose(..., MG_DL)` rounds to an integer (`domain/HealthUnits.kt`).
- `editableGlucose` / `editableWeight` / body-fat prefill use those display formatters
  (`ui/editor/ReadingEditorScreen.kt`).
- `ReadingInput.decimalNumber` accepts more precision than the display shows.

Therefore `96.4 mg/dL` displays as `96` and saving the untouched form stores `96`;
`21.84 %` becomes `21.8`; `5.55 mmol/L` (stored `100.0 mg/dL`) prefills `5.6` and saves
`100.9 mg/dL`. This is silent data degradation on an “edit” of a health record.

**Fix direction:** prefill the exact stored value with a locale-independent decimal, or constrain
input precision to exactly what is stored/displayed. Add a round-trip test.

### R2 — No export/import, with all OS backup disabled

There is no share/CSV/export path in Settings, and `allowBackup="false"` plus the excludes in
`res/xml/data_extraction_rules.xml` and `res/xml/backup_rules.xml` mean a lost phone, uninstall,
or migration wipes the journal. Privacy-by-design is sound; durability is not.

**Fix direction:** a user-initiated CSV export and import via the Storage Access Framework
(no permissions), with a confirmation and a result count.

### R3 — Unit-range copy rejects its own endpoints

Validation converts to canonical units before checking, but the copy uses rounded endpoints:

- `44 lb` = `19.96 kg` < 20 → rejected, while the string says “between 44 and 882 lb”.
- `882 lb` = `400.07 kg` > 400 → rejected, same string.
- `1.1 mmol/L` = `19.82 mg/dL` < 20 → rejected, while the string says “between 1.1 and
  33.3 mmol/L”.

Correct inclusive bounds are about **44.1–881.8 lb** and **1.11–33.3 mmol/L**.

**Fix direction:** derive the displayed bounds from the canonical constants, or correct the copy
and test the exact endpoints.

### R4 — Blood sugar “Average” mixes meal contexts

Trends labels a plain mean of all glucose readings as `Average`, while the source comment says
glucose deliberately avoids an average across contexts. A fasting 90 and a post-meal 180 average
to 135, which is not a clinically meaningful number.

**Fix direction:** show the range instead of the average for glucose, or explicitly label the
value as an average across all meal contexts.

---

## Medium

### R5 — Filter chips are 32 dp touch targets

The Material3 build in use has a 32 dp `FilterChip` container and does not apply
`minimumInteractiveComponentSize`; `AppFilterChip` adds no minimum size either. This contradicts
`docs/design.md`'s 48 dp claim.

### R6 — System back exits the app from non-Today tabs

Only the editor has a `BackHandler`. Back on History/Trends/Settings finishes the activity
instead of returning to Today. Predictive back is also not opted into.

### R7 — The editor discards unsaved input without confirmation

The back arrow and the `BackHandler` close the editor directly; a full form can be lost with one
mistaken back gesture.

### R8 — Settings language chips do not wrap

A plain `Row` of three chips clips at large font scale or on a narrow device. The meal-context
chips already use `FlowRow`.

### R9 — No migration path and unsafe enum decoding

The database is version 1 with no migrations; `ReadingEntity.toDomain` uses `MetricType.valueOf`
and `MealContext.valueOf`, so a renamed constant or unknown stored value throws inside the
readings `Flow`. A schema change without a migration crashes at open.

### R10 — Save state in composition can duplicate a reading

`saving`/`editorError` are `remember`ed while the save runs in `viewModelScope` with callbacks
closing over the old composition. Rotate during a save and the new UI keeps the editor open with
Save enabled; a second tap inserts a second row for a new reading.

### R11 — `ManifestPrivacyTest` does not check the merged package

It greps the source manifest and a few substrings in the backup XML. Manifest merger adds the
AndroidX self permission, and the test cannot see the wiring or the final APK.

### R12 — `GradlewToolchainTest` is referenced but absent

`gradlew` says this test pins the workspace-toolchain block; no such test exists, so a wrapper
bump can silently drop the block.

### R13 — Polish date case is wrong in three places

Verified with JDK 17: `d MMM` with `pl-PL` → “24 maj”; `d MMMM yyyy` → “24 maja”.
The stand-alone form is used in older-row timestamps, Trends range labels, and the editor
“When” card (localized MEDIUM). Only the History day heading uses the correct genitive.

### R14 — SYSTEM locale ignores the Activity configuration

`MainActivity` resolves the system language from `Resources.getSystem()` instead of the incoming
context, and the app declares no `localeConfig`, so it neither sees nor participates in Android
13+ per-app language settings.

### R15 — Notes are hidden and pulse is unanalyzed

Rows show pulse/meal context/time but never the note; there is no detail screen. Optional pulse
is stored and displayed but never charted or summarized in Trends.

### R16 — Settings has no loading state

Unlike the other tabs, Settings renders while `isLoading` is true, showing “0 readings saved”,
“Nothing to delete yet”, and default units/language.

### R17 — Stale clock and lost transient state

Trends freezes `now` with `remember { Instant.now() }`; Today computes `LocalDate.now()` during
composition. The Trends range is local `rememberSaveable` and resets when switching tabs; tab
scroll positions are discarded when the editor opens or the tab changes.

### R18 — No LICENSE, privacy policy, or third-party notices

The repository is public and distributed as a signed APK/AAB, but by default no rights are
granted, no privacy policy exists for a store listing, and third-party notices are not surfaced.

### R19 — No CI

The quality gate and the privacy/translation safety-net tests are manual.

### R20 — Test coverage gaps

Not covered: `MainActivity` locale override, editor validation/save gating/metric switching/note
limit, Trends math and chart series, History filtering/grouping, delete-all, unit preference
persistence, “units never rewrite stored values”, migration compatibility, merged-manifest
permissions, Polish date formatting.

---

## Low

- **R21** `displayValue` falls back to `0.0` for missing glucose/weight/body-fat values while blood
  pressure shows “—”.
- **R22** `@Update` with a missing id silently does nothing, but the UI reports “Reading saved”.
- **R23** `runCatching` catches `CancellationException`, so a cancelled ViewModel reports failure.
- **R24** `SharingStarted.Eagerly` keeps the Room flow collecting in the background.
- **R25** The 200-character note limit is UI-only; pasting more than 200 characters is silently
  ignored rather than truncated or refused.
- **R26** `decimalNumber` accepts scientific notation, hex floats, and `1d`/`1f` suffixes via
  `toDoubleOrNull`.
- **R27** No minimum date in the date picker; the time picker can produce a future time that
  validation then rejects.
- **R28** `errorFor` re-implements the domain's “last problem wins” rule.
- **R29** A field can carry two problems; only the last message is shown.
- **R30** No `FLAG_SECURE`; health values are visible in the recents thumbnail and capturable.
- **R31** Room storage is app-private but not encrypted. Deliberate MVP trade-off; see the
  rationale in this file.
- **R32** `testTagsAsResourceId` ships in release builds.
- **R33** 30 sp metric values are single-line with ellipsis in half-width cards; the fixed 52 dp
  Save button can clip at large font scales.
- **R34** Today's date eyebrow implies a today snapshot, but the cards show the latest-ever value.
- **R35** Capitalised metric labels are reused mid-sentence (“No Blood pressure readings…”).
- **R36** The chart's y-axis can show negative ticks for body fat when the spread is wide.
- **R37** Today shows only four recent rows, with no “see all”.
- **R38** The About card does not show the app version.
- **R39** R8 is off (`isMinifyEnabled = false`); the APK is ~12.9 MB with a 32 MB uncompressed
  `classes.dex`; `material-icons-extended` contributes.
- **R40** The APK carries ~80 dependency locales; no `localeFilters`.
- **R41** `buildToolsVersion = "36.0.0"` is pinned with `compileSdk = 37`. The installed SDK only
  has build-tools 36.0.0, so the pin is currently necessary; document it.
- **R42** `testInstrumentationRunner` is declared but no `androidTest` source set exists.
- **R43** Gradle 10 deprecation warnings appear on every build; configuration cache is unused.
- **R44** `AppTextButton` is dead code; `TestTags.EDITOR_DELETE` is declared but never applied.
- **R45** `RecentReadingRow`, `HistoryRow`, and `TrendRow` are near-identical.
- **R46** `ReadingEditorScreen.kt` is 828 lines with form, validation rendering, pickers, and save
  bar in one file.
- **R47** `tab_*` and `title_*` strings are identical pairs that translators must keep in sync.
- **R48** Unit strings (`mmHg`, `bpm`, `%`) are hard-coded outside resources.
- **R49** No Compose previews and no Gradle version catalog.
- **R50** Documentation overstates: “no permissions” (there is an AndroidX self permission),
  “confirmation sheet” (it is an `AlertDialog`), “the one irreversible action” (single deletes are
  also irreversible), the design doc's “average” summary and “48 dp targets”, and the
  `ManifestPrivacyTest` guarantee.
- **R51** `TodayScreenTest` hard-codes English copy and a US-formatted value; Robolectric runs at
  SDK 35 while the app targets 37.
- **R52** `HealthReading` permits impossible field combinations (e.g. weight on a blood-pressure
  reading); only `ReadingInput` upholds the shape.
- **R53** Today's metric cards open Trends but have no visible affordance.
- **R54** No instrumentation/device test at all.

---

## Considered and deliberately not changed

These are decisions, recorded here so they are not silently forgotten.

### Database encryption (R31)

SQLCipher (or an equivalent) needs a new dependency, a `SupportSQLiteOpenHelper.Factory`, a
migration of every existing plaintext database, and on-device verification. No emulator was
available and the dependency is not in the offline cache; adding it without a migration and a
device pass would risk losing the very data it protects. The app remains app-private,
non-exportable by backup, and network-free; encryption is tracked as the next security milestone.

### License choice (R18)

The repository now carries the **MIT License** (`LICENSE`), matching the sibling
`997volt/workout` project, plus a `PRIVACY.md` and `docs/THIRD_PARTY_NOTICES.md`.

### Build-tools pin (R41)

Only build-tools 36.0.0 is installed in the workspace SDK. Removing the pin would make the build
look for a version that is not available. The pin is kept, with the reason recorded in
`app/build.gradle.kts`.

### Future timestamps

Android's `TimePickerDialog` has no maximum-time constraint. The app rejects a future instant
larger than the one-minute clock-skew allowance at validation time, which is the only guard that
survives a wrong device clock. The date picker now also has a 1900 minimum, so a typo cannot
create an absurdly old record.

### Gradle deprecation (R43)

`Configuration.setVisible(boolean)` is deprecated by a Gradle plugin, not by this project's
scripts; there is no project-side replacement. The configuration cache is now enabled and the
build is otherwise warning-free.

---

## Verified strengths

- Clean domain/UI split; validation is JVM-testable and the UI only supplies strings.
- Canonical storage (mmHg, bpm, mg/dL, kg, percent, epoch milliseconds) with conversions confined
  to one object; changing units never rewrites stored values.
- No network permission, no analytics, backup and device transfer excluded, release not
  debuggable, signed artifacts with checksums.
- Consistent fixed dark theme, colour-coded metrics, content descriptions on icon-only controls,
  labelled fields, and a text alternative for the chart.
- Polish resources are complete and placeholder-compatible, and a test enforces that.
- The documented architecture matches the code; the suite grew from 29 tests at review time
  to 73 after the fix pass.

---

## Fix pass result

- All 54 findings are resolved: 51 fixed and 3 deliberately documented (R31, R41, R43).
- Unit suite: **73 tests, 0 failures** (`./gradlew testDebugUnitTest --rerun-tasks`).
- `lintDebug` and release `lintVital` are clean.
- Release APK: R8 + resource shrinking, ~1.4 MB (from ~12.9 MB for 0.1.0), signed, no
  `INTERNET` permission, only the AndroidX self permission. `tools/verify-release-permissions.sh`
  passes.
- A device smoke test is in `app/src/androidTest`; CI runs it on an API 36 emulator.
- 0.2.0 (versionCode 2) ships these fixes; the 0.1.0 artifacts in `dist/` are historical.

---

## Remediation checklist

Each status was updated in the same commit as its fix; the git log is the record. The checklist
is the working order for the fix pass.

- [x] R1 precision round-trip
- [x] R2 CSV export/import
- [x] R3 unit-range copy
- [x] R4 glucose average
- [x] R5 chip touch target
- [x] R6 tab back
- [x] R7 discard confirmation
- [x] R8 language chip wrapping
- [x] R9 migration + tolerant decoding
- [x] R10 save state in the ViewModel
- [x] R11 merged-manifest privacy check
- [x] R12 GradlewToolchainTest
- [x] R13 Polish dates
- [x] R14 per-app locale
- [x] R15 notes + pulse
- [x] R16 Settings loading
- [x] R17 clock/state persistence
- [x] R18 license/privacy/notices
- [x] R19 CI
- [x] R20 test gaps
- [x] R21 missing-value display
- [x] R22 update count
- [x] R23 cancellation
- [x] R24 flow sharing
- [x] R25 note limit
- [x] R26 decimal parsing
- [x] R27 future time and minimum date
- [x] R28 error helper
- [x] R29 problem precedence
- [x] R30 FLAG_SECURE
- [x] R31 encryption (documented)
- [x] R32 test tags
- [x] R33 large font
- [x] R34 Today eyebrow
- [x] R35 sentence-case labels
- [x] R36 chart ticks
- [x] R37 recent rows
- [x] R38 version in About
- [x] R39 R8
- [x] R40 locale filters
- [x] R41 build-tools (documented)
- [x] R42 instrumentation runner
- [x] R43 Gradle deprecations
- [x] R44 dead code
- [x] R45 row duplication
- [x] R46 editor split
- [x] R47 duplicate strings
- [x] R48 unit strings
- [x] R49 previews/catalog
- [x] R50 documentation
- [x] R51 test robustness
- [x] R52 domain shape
- [x] R53 card affordance
- [x] R54 device test


---

# Second pass — 2026-12-01 (0.3.0 medications)

**Scope:** every commit after the `v0.2.0` tag: the Medications tab, Room v2 and its migration,
the medication CSV, the 0.3.0 version bump, the Play submission package, the hosted privacy
site, documentation and CI.

**How this pass was performed**

- Read the full `v0.2.0..HEAD` diff plus the surrounding files it touches.
- Ran the gate fresh: `./gradlew testDebugUnitTest --rerun-tasks lintDebug` → **89 tests at the
  start of the pass, 0 failures; lint clean** (`warningsAsErrors`). After the fixes: **115 tests,
  0 failures; lint clean**.
- Inspected the generated Room code (`toggleIntake` really is wrapped in
  `performInTransactionSuspending`) and compared `MIGRATION_1_2` with the committed `2.json`
  column by column, index by index, foreign key included.
- Built `assembleRelease`: `versionCode=3`, `versionName=0.3.0`, ~1.42 MB, and the only
  permission in the APK is the AndroidX self permission.
- This pass **did** have an emulator (API 36, KVM): installed the debug build, browsed Meds and
  Settings, confirmed the five-tab bar, the note line and the filled/hollow strip dots, and
  recaptured `docs/screenshots/meds.png`.

## Second-pass fix status

| Id | Sev | Finding | Status |
|---|---|---|---|
| R55 | High | Medication records had no export/backup path while Android backup is disabled | fixed |
| R56 | Medium | Medication notes were stored and edited but never shown outside the editor | fixed |
| R57 | Medium | Delete-all covered readings only, leaving every medication record behind | fixed |
| R58 | Medium | The 30-day strip encoded state by colour alone and exposed no data to a screen reader | fixed |
| R59 | Low | The taken day was captured at composition, so a tap after midnight marked yesterday | fixed |
| R60 | Low | A fifth tab left Polish labels untested at large font scales | fixed |
| R61 | Low | `ORDER BY name COLLATE NOCASE` sorts Polish diacritics after Z | fixed |
| R62 | Low | The new "Unreleased" changelog section was appended below 0.1.0 | fixed |
| R63 | Low | Duplicate editor-operation type, duplicate discard strings, duplicated save/delete code | fixed |
| R64 | Low | Play package and landing page still described only the 0.2.0 app | fixed |
| R65 | Low | Test gaps: pending chip, discard prompt, saving lockout, save error, double-tap guard | fixed |
| R66 | Low | Smaller items: unverified v1 fixture hash, ignored insert result, unused `takenAt`, clipped docs screenshot | fixed |

## Second-pass details

**R55 — medication data could not leave the device.** Readings had CSV export because platform
backup is disabled; medications did not. A phone change or uninstall lost the list and every
daily mark with no workaround, and the app gave no hint. Fixed with `MedicationCsv` (a `kind`
column distinguishes `medication` from `intake` rows; each mark keeps its wall-clock time), an
export/import section in Settings, merge-by-name import and a skipped-row count. `takenAt` now
has a consumer (R66). Tests cover the round trip, quoting, skipped rows, merge-by-name and the
empty-database restore. The name is the only key the format carries, so two medications with an
identical exact name are indistinguishable on import; that is documented in the format and the
design note, and the import is re-runnable if it is interrupted.

**R56 — notes were write-only.** `MedicationsScreen` rendered name and `dose · frequency` only.
Show up to two italic lines under the subtitle; a card-level test pins it.

**R57 — no bulk delete for the new store.** Add `DELETE FROM medications` (cascading the marks),
a second Settings confirmation with its own count, and a "Delete all medications" row. The two
stores stay independent.

**R58 — the strip used colour alone.** Taken was a filled dot and untaken a different shade, with
one static content description. Marked days are now filled and other days outlined, and the
description reports "Marked on N of the last 30 days" through a plural.

**R59 — wrong day around midnight.** The screen passed the day it composed with. `toggleMedicationTaken`
now takes only the id and reads `LocalDate.now(clock)` at write time; the clock is injectable and
pinned in a test.

**R60 — fifth tab at large fonts.** Labels are constrained to one line with ellipsis, so the
fixed-height bar cannot reflow at 200% font scale; a test renders all five labels at fontScale 2.

**R61 — Polish collation.** Ordering moved out of SQL into `orderMedications` using a `Collator`
for the effective app locale, with the row id as tie-break. The old behaviour put "Łosoś" after
"Mleko" and "Żelazo" after "Zyrtec".

**R62 — changelog order.** Move "Unreleased" back to the top, matching how the 0.2.0 release
renamed it in place.

**R63 — duplication.** One `EditorOperationState` type with one instance per editor; one
`runEditorOperation` helper for the four save/delete paths; `editor_discard_title`/`_confirm`
reused instead of copied.

**R64 — Play/landing copy.** Listing text and release notes now cover medications; data-safety,
health declaration and content rating mention medication records and their deletion; every
upload step points at the 0.3.0 AAB; the screenshots are called out as still being 0.2.0. The
landing page headline no longer says "four everyday measurements" while listing five things.

**R65 — coverage.** Added tests for the pending-chip disable, the dirty-form discard, the
saving lockout, the save-error line, the double-tap guard and the day-at-write-time behaviour.

**R66 — smaller items.**

- The migration fixture's identity hash is now checked against the committed `1.json`.
- `MedicationRepository.save` fails when an insert is rejected instead of reporting success.
- `docs/screenshots/meds.png` is recaptured at 1080×2400 (the size the other docs images use);
  the old 1080×1920 capture clipped the privacy footer and predated the note line, the hollow-dot
  strip and the fifth tab.

## Second-pass follow-ups

- The Play screenshots in `play/listing/en-US/graphics/screenshots/` are still 0.2.0 (four tabs,
  no Meds). They must be recaptured from a 0.3.0 build before submission; the package README says
  so.
- 0.3.0 was released to GitHub on 2026-12-02: the signed APK, the AAB and the checksums are on
  the `v0.3.0` release and in `dist/`. Nothing was uploaded to Google Play.


---

# Third pass — 2026-12-02 (review of the unreleased 0.4.0 work)

**Scope:** the whole `v0.3.0..HEAD` diff: reordered tabs, new Today, the pulse chart, structured
medication schedules, per-dose marks, dose times, the archive and history screens, Room v3, the
medication CSV rewrite, tests, docs and screenshots.

**How this pass was performed**

- Read the full diff and the surrounding screens, ViewModel, repository, DAO, migration and CSV.
- Ran `testDebugUnitTest` and `lintDebug` fresh and inspected the generated Room schema and the
  migration fixtures, including a manual migration with `PRAGMA foreign_keys=ON`.
- Built `assembleRelease` and verified the APK (`versionCode=4`, `versionName=0.4.0`); CI green.

## Third-pass fix status

| Id | Sev | Finding | Status |
|---|---|---|---|
| R67 | Medium | System back exited the app from the archived-medication history | fixed |
| R68 | Medium | Doses outside the current schedule disappeared from the card, strip and progress | fixed |
| R69 | Medium | The editor's count + period row clipped on 360 dp and at large fonts | fixed |
| R70 | Low | Weekly/monthly progress was hidden on every off-day | fixed |
| R71 | Low | The dose time picker forced 24-hour input regardless of the device setting | fixed |
| R72 | Low | The "choose N days" error always said one day | fixed |
| R73 | Low | The Archived header only toggled from its chevron and repeated its label in the description | fixed |
| R74 | Low | A taken dose was a selected chip that opened a menu, so its semantics promised a toggle | fixed |
| R75 | Low | Medication CSV import trusted `slot_index` and the due day | fixed |
| R76 | Low | Archiving/deleting a dirty form discarded edits without saying so | fixed |
| R77 | Low | Undo could silently do nothing while a write was in flight | fixed |
| R78 | Low | Test gaps around the history screen, Undo, change-time, tab order and zone display | fixed |
| R79 | Low | `versionCode`/`versionName` still claimed 0.3.0 with a changed schema and UI | fixed |
| R80 | Low | The Play package still promised a removed bulk medication delete | fixed |
| R81 | Low | The pulse range was stated twice on the blood-pressure view | fixed |
| R82 | Low | Today's zero-data state lost its explanatory copy with the Recent section | fixed |
| R83 | Low | The v2 → v3 rebuild depended on foreign keys being off during the upgrade | fixed |
| R84 | Low | Dead DAO/repository queries and unused imports | fixed |
| R85 | Low | The instrumentation smoke test assumed the Today log action was above the fold | fixed |

## Third-pass details

**R67** adds a `BackHandler` to `MedicationHistoryScreen` and a test that presses the activity's
back dispatcher.

**R68** renders doses beyond the current schedule as **Extra** controls, lets the strip show any
recorded mark (partial day) and keeps period progress on off-days. Import now validates each mark
against the medication's schedule and counts rejected rows as skipped (R75).

**R69** replaces the schedule `Row` with `FlowRow`; **R72** uses the typed count for the day
error instead of the null validation result; **R76** adds an unsaved-changes line to the
archive/delete dialog. Tests cover the 360 dp layout, the day count and the warning.

**R70–R74** keep the period progress visible, follow the device 24-hour setting, make the
Archived header one labelled control, turn a taken dose into a real button with a labelled
options action, and remove the duplicated pulse range.

**R77** reports a refused Undo instead of dropping it; the Undo path has a real ViewModel test
that idles the main looper for the Room continuation.

**R83** copies the old intake rows into a temporary backup before the parent table is dropped, so
the rebuild is safe even when foreign keys are enabled; a test runs the migration with that
pragma on.

**R79, R80, R81, R82, R84** bump to 0.4.0, bring the Play data-deletion answers in line with the
archive model, restore a one-line Today hint, and remove the dead queries/imports.

**R85** surfaced in CI: on the instrumentation emulator's 360 × 640 dp screen, the new empty
hint pushed the **Log a reading** action below the fold, so the smoke test's
`assertIsDisplayed` failed. The hint moved below the action (the requested card → action →
snapshot order is unchanged) and the smoke test now scrolls to the action instead of assuming
its position. Because the fix lives in the same commit that introduced the hint, every commit
on `main` has a green CI run.

## Third-pass gate

- **141 tests, 0 failures**; lint clean; `assembleRelease` produces 0.4.0 / code 4.
- CI green on the final commits (quality and instrumentation).

## Third-pass follow-ups

- Recapture the Play screenshots and rewrite the 0.4.0 listing copy before any Play submission;
  the package README lists what changes.
- Cut the 0.4.0 tag/release when requested; the changelog section is ready to be renamed.
