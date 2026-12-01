# Changelog

## Unreleased

- A **Meds** tab: keep a list of medications with an optional dose, a free-text "how often"
  label and notes; mark each medication taken once per local day; see the last 30 days of marks
  in a compact strip beside every medication.
- Medication CSV export and import through the system file picker, with merge-by-name import
  and a skipped-row count; the export carries every daily mark and the time it was made.
- Delete all medications (and their daily marks) from Settings, separately from Delete all
  readings.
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
