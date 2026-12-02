# Planned app changes — next release

**Status:** requested, **not implemented**. This file is the specification for the next release;
the app code still behaves as 0.3.0 until these changes are built. Nothing here is committed to a
version number; treat it as the 0.4.0 scope.

**Baseline:** `v0.3.0` (`4c4534e`), Room schema v2, 115 unit tests.

Each item has the request as given, the intended behaviour, the data/UI impact, acceptance
criteria, and anything that needs a decision before implementation. Decisions are collected in
[Open decisions](#open-decisions) at the end.

---

## 1. Bottom-tab order

**Request:** move the bottom tabs to **History, Trends, Today, Meds, Settings**.

**Current:** Today, History, Trends, Meds, Settings (`AppTab` enum order drives the bar).

**Intended behaviour**

- The bottom bar renders in exactly this order: History, Trends, Today, Meds, Settings.
- Today remains the **landing tab** on a cold start and the tab that system back returns to from
  any other tab; back from Today still leaves the app. This is only a bar-order change, not a
  change to navigation semantics — unless the owner says otherwise.
- Icons and labels are unchanged; the selected-pill treatment and 48 dp targets stay.

**Impact**

- `AppTab` entry order; screenshots and docs that show the bar.
- No database or behaviour change. Existing tests address tabs by tag, not index, so they keep
  working; `HealthTabBarTest` will render the new order.

**Acceptance criteria**

- Order is History, Trends, Today, Meds, Settings on every screen.
- Cold start still opens Today; back from History/Trends/Meds/Settings goes to Today; back from
  Today exits.
- Selected tab survives rotation and process death, as today.

**Decision:** keep Today as the landing/back-home tab? (Assumed **yes**.)

---

## 2. Today: snapshot below the latest readings, no Recent section

**Request:** in Today, move the snapshot below the latest readings and remove Recent.

**Current Today, top to bottom**

1. `Snapshot · <date>` eyebrow (`today_snapshot`).
2. **Log a reading** button.
3. **Latest readings** — the four metric cards with the latest value and time.
4. **Recent** — up to four recent rows plus **View all readings**.
5. Privacy footer.

Note: the only element currently labelled "Snapshot" is the date eyebrow; the four cards are
labelled "Latest readings". The requested order therefore reads as:

**New Today, top to bottom**

1. **Log a reading** button.
2. **Latest readings** — the four metric cards (unchanged content).
3. **Snapshot · \<date\>** line, now below the cards.
4. Privacy footer.
5. **Recent**, its four-row list and **View all readings** are deleted.

**Impact**

- `TodayScreen` item order; delete the Recent section and the `today_recent` /
  `today_see_all` strings if nothing else uses them; `TodayScreenTest` cases that assert recent
  rows/“view all” are removed or rewritten.
- `TodayScreen` still receives `onOpenReading` if the cards or a future history affordance need
  it; otherwise the parameter and its wiring in `HealthCenterApp` can be dropped.
- History still covers the full timeline, so no data becomes unreachable.

**Acceptance criteria**

- Today shows the log action, the four metric cards, then the snapshot line, then the privacy
  footer — in that order.
- No “Recent” header, rows, or “View all readings” action remain anywhere.
- The four cards still open the matching Trends view and still show notes/units as today.
- Empty state: with no readings, the cards show “Not logged yet”; the old “No readings yet”
  empty block is gone with Recent.

**Decision:** is the snapshot line meant to stay a date eyebrow, or should it become a compact
all-metric summary (for example one line per metric with value and time)? The request only moves
the existing label; see [Open decisions](#open-decisions).

---

## 3. Pulse chart for blood pressure history

**Request:** add a pulse chart to blood pressure history.

**Current:** Trends → Blood pressure plots systolic and diastolic as two lines and shows the
pulse **range as text** (“pulse 62–78 bpm”) in the summary. The History tab is a day-grouped list
with no chart at all. Pulse is optional on a blood-pressure reading.

**Interpretation (recommended):** wherever blood pressure over time is charted, pulse is a
visible **third series** on the same chart, with its own axis scaling, legend entry and
accessibility description. That is the Trends → Blood pressure chart, which is the app's
blood-pressure history view.

**Intended behaviour**

- Pulse points come from readings that actually carry a pulse; readings without one are gaps,
  never zeros.
- The pulse line is visually distinct from systolic/diastolic (colour **and** dash/marker, not
  colour alone) and is listed in the chart legend.
- The y-axis covers all three series without making the blood-pressure lines unreadable; pulse
  is shown in bpm and named as such.
- The existing pulse range summary stays.
- If a range has no pulse values at all, no series is drawn and the chart reads exactly as it
  does today.

**Impact**

- `chartSeries` for `BLOOD_PRESSURE`; `TrendChart`'s y-axis/legend; string for the legend and
  the chart's content description in both locales.
- Tests: series with gaps, one point, no pulse; legend labels.

**Acceptance criteria**

- A 30-day blood-pressure chart with pulse values shows three lines and a legend naming all
  three; the pulse line has a non-colour distinction.
- Readings without pulse create gaps, not drops to zero.
- A range with no pulse renders exactly as 0.3.0 does.
- TalkBack reads a summary that includes pulse.

**Alternative to decide:** if “history” means the **History tab** rather than Trends, the same
pulse series needs a compact chart at the top of the History screen when the Blood pressure
filter is active. That is a larger layout change; see [Open decisions](#open-decisions).

---

## 4. Medication frequency becomes a number plus a period

**Request:** “how often” becomes a numeric input plus a marker for daily, weekly or monthly. For
example, `2` + weekly means twice a week.

**Current:** free-text `frequency` (`TEXT NOT NULL`), required, up to 80 characters, with a hint
(“e.g. once daily, twice daily, every other day”).

**Intended behaviour**

- The editor replaces the free-text field with:
  - a numeric field for the count (whole numbers only), and
  - a single-choice period: **Daily**, **Weekly**, or **Monthly**.
- The card subtitle reads `2× weekly` (Polish: `2 razy w tygodniu`), using plural rules for the
  count and period in both languages; `1× daily` reads “once daily” / “raz dziennie”.
- Validation: the count is required and must be an integer in `1..MAX` for the chosen period.
  Proposed caps: 24 per day, 21 per week, 31 per month; the exact caps are a decision.
- The number is the number of doses **in that period**, not a schedule the app guesses days
  from. A weekly count of 2 means two doses across the week; the app does not pick which days.
- Existing free-text values must not be silently destroyed by the migration (see below).

**Impact**

- Domain: `times: Int` + `period: Daily|Weekly|Monthly`; validation and trimming; a display
  formatter with plurals.
- Room **v3**: new columns and a migration. Because the old value is free text, choose one:
  1. **Keep it:** keep `legacyFrequency TEXT` and show that text for rows that have no structured
     value until the user edits the medication. No information is lost; the editor requires a
     count+period before the next save.
  2. **Parse what is known** (“once/twice/three times daily”, “weekly”, “monthly”) into
     structured values and put anything else into notes.
  3. **Default** every old row to `1 × daily`.

  Recommend **1** (no loss, no guessing). The migration test must prove old rows keep a readable
  label.
- CSV: the medication format's `frequency` column becomes `times` + `period`. Old files must
  still import: an old-header file maps its free text to the legacy label (or a best-effort
  parse) and marks the medication as needing a structured value. A format version marker is the
  clean way to do this.
- Editor UI, card subtitle, delete/discard copy, tests.

**Acceptance criteria**

- A new medication cannot be saved without a count and a period; `0`, negatives, decimals and
  non-numeric input are rejected with a field error.
- The card and editor show the same structured value in English and Polish, using correct plural
  forms for 1, 2, 5, 21 and 22.
- Old medications still show a sensible frequency after the migration and can be given a
  structured value by editing them.
- Export/import round-trips the structured value; a 0.3.0 medication CSV still imports.

**Decision:** the count caps; the legacy-row strategy; the Polish wording (`2 razy w tygodniu`
vs `2×/tydz.`); and whether “monthly” is calendar-month based or a rolling 30 days.

---

## 5. Unmarking a taken dose must be hard to do by accident

**Request:** make unmarking “taken” difficult so nobody does it by accident.

**Current:** the chip toggles in one tap; a second tap removes today's mark immediately.

**Intended behaviour**

- **Tap marks only.** Tapping an already-taken dose does nothing (or opens a details action),
  it never removes the mark.
- **Removal requires a deliberate gesture**: long-press on the dose, or a **Remove mark** action
  in the dose's overflow/context menu, followed by a confirmation dialog (“Remove today's mark
  for Metformin at 08:15?”). Confirm is destructive-styled; cancel is the default.
- Haptic feedback on long-press and on removal.
- **Accessibility is not optional**: long-press must not be the only route. A TalkBack user
  needs a custom action or a visible overflow menu item that reaches the same confirmation. The
  dose's content description states the state and the available action.
- Removal is per dose (see item 7), not per day.
- Optional, recommended: after removal, a snackbar offers **Undo**; undo is the only one-tap
  way back and exists for mistakes made *after* the confirmation.

**Impact**

- `MedicationsScreen` dose interaction; a confirmation dialog; snackbar/undo wiring; strings in
  both locales; tests for tap-on-taken doing nothing, long-press/overflow opening the dialog,
  cancel leaving the mark, confirm removing it, undo restoring it.
- The ViewModel's single-flight guard still applies to removal as well as marking.

**Acceptance criteria**

- A single tap on a taken dose never removes the mark.
- Removal is reachable in at most two deliberate steps from the card and always shows a
  confirmation naming the medication and time.
- The removal route is reachable with TalkBack without a long-press gesture.
- Accidentally opening and dismissing the dialog changes nothing.

---

## 6. Record the hour a dose was taken

**Request:** give an option to put the hour of taking.

**Current:** a mark stores `takenAt` (epoch millis) and the medication CSV already exports it,
but the UI always records “now” and never shows or edits the time.

**Intended behaviour**

- Marking a dose asks for a time, prefilled with now: a compact sheet with a time picker and a
  **Now** shortcut. Confirm stores the chosen instant with the mark.
- The time is editable afterwards through the dose's details, using the same confirmation rules
  as removal where it changes a recorded value.
- Times are local wall-clock for display (`HH:mm`), stored as epoch millis; the local calendar
  day of the mark stays the day it belongs to.
- Validation matches readings: a time in the future is rejected; a time that falls on a
  different local day than the dose's day is either rejected or moves the mark to that day —
  decide (see below).
- Dose marks are ordered by time within a day.
- The 30-day strip and summary keep using the day; a time is never used to decide “today”.
- CSV export/import keeps carrying `taken_at` per dose.

**Impact**

- Mark flow in `MedicationsScreen`; a time-picker sheet; display of times on the card/rows;
  tests for the chosen time persisting, future time rejected, timezone/day boundary, and CSV
  round-trip of the time.

**Acceptance criteria**

- Marking at 08:15 while the clock says 10:00 records 08:15 and shows it.
- A future time cannot be saved.
- Reopening the app shows the stored time, not the time of the last view.
- Exporting and importing preserves each mark's time.

**Decision:** what happens when the chosen time's local date differs from the dose's day
(reject vs move)? Recommend reject with “Choose a time on this day”.

---

## 7. One mark per dose, not per medication per day

**Request:** for something taken 3 times a day, each dose gets its own mark: mark the first and
two doses remain to take.

**Current:** the database allows exactly **one** mark per medication per local day (unique index
on `medicationId, epochDay`), and the card shows a single chip. That model cannot represent two
remaining doses.

**Intended behaviour**

- The schedule from item 4 determines the doses:
  - **Daily × N**: the card shows **N dose slots for today**, each independently markable with
    its own time (item 6) and its own removal route (item 5).
  - **Weekly × N / Monthly × N**: the app does not assign doses to particular days. The card
    shows a **log a dose** action and a period counter (“1 of 2 this week”), and each logged
    dose is a separate row with its own time. Which days they fall on is the user's choice.
- The Today summary counts **doses**, not medications: “2 of 3 doses taken today” for daily
  medications, with weekly/monthly progress shown separately on the Meds tab.
- Marking one dose leaves the others open; the card shows the open count (“1 of 3 taken”).
- The 30-day strip needs a rule for partial days: proposed — filled when every scheduled dose
  for that day is marked, half/outlined-with-fill when some are, outline when none. For
  weekly/monthly medications the strip marks days on which at least one dose was logged.
- Editing a medication's count/period keeps its history: existing marks stay, and the card
  reflects the current schedule. Editing a daily 3× medication down to 2× must not delete the
  third dose already logged today — decide what the UI shows for the extra mark (see below).

**Impact — this is the largest change**

- **Room v3** intake table: add `doseIndex` (or an explicit ordinal) and replace the unique
  index `(medicationId, epochDay)` with `(medicationId, epochDay, doseIndex)`. The migration
  must rebuild the table (create new, copy every existing row as dose 1, drop old, rename,
  recreate indices) and preserve `takenAt`. A real v2 database-file migration test is required,
  not just a schema check.
- Repository/DAO: toggle by dose, “marks for medication and day”, “dose count in period”,
  summary aggregation; the in-memory `takenDays` map is no longer sufficient for dose counts
  (it loses how many marks a day has).
- UI: card with N dose slots; per-dose time; per-dose removal; the summary; the strip rule;
  editor count/period; strings and plurals.
- CSV: `intake` rows gain a `dose_index`; old files map to dose 1; import merges per dose.
- Tests: multiple marks in one day, uniqueness per dose, migration with marks, independent
  toggles, summary counts, CSV round-trip and old-file import.

**Acceptance criteria**

- A 3× daily medication shows three slots today; marking one shows 1 of 3 and leaves two open;
  each has its own time and its own removal confirmation.
- Two marks on the same day for the same medication are stored as two rows; a third attempt at
  an already-marked slot is rejected/ignored, not duplicated.
- The v2→v3 migration keeps every existing mark as dose 1 and the reading journal untouched.
- The summary, strip, export and import all agree on what “a dose” is.
- Weekly/monthly medications show a period counter and never fabricate daily slots.

**Decisions:** the strip's partial-day rendering; what happens to a logged dose above the new
count after an edit; whether weekly/monthly doses can be logged on any day and how the period
counter resets (calendar week/month vs rolling); whether a dose slot can be pre-assigned a
time-of-day (e.g., 08:00 / 14:00 / 20:00). See [Open decisions](#open-decisions).

---

## Cross-cutting work

- **Version:** 0.4.0, `versionCode` 4.
- **Database:** Room **v3** with a real `2.json` → v3 migration and a real v2-file test (the
  existing pattern in `HealthDatabaseMigrationTest`).
- **CSV:** medication format gains `times`, `period` and `dose_index` and a version marker; a
  0.3.0 medication CSV must still import (legacy frequency label, one dose per day).
- **Strings:** all new copy in English and Polish, including plurals for counts and periods;
  `TranslationCompletenessTest` must stay green.
- **Accessibility:** long-press alternatives, dose state descriptions, time-picker labels, the
  pulse series distinction, and no information conveyed by colour alone.
- **Docs and assets:** design/README/Play package updates for the new tab order, Today layout,
  frequency model and dose marks; recapture the affected screenshots (all of them show the tab
  bar).
- **Privacy:** unchanged — still local-only, no new permissions; the medication CSV grows but
  stays user-initiated. Update PRIVACY/`docs/privacy.html` only to describe dose marks and times.
- **Tests:** new coverage for every acceptance criterion above; keep the release gate
  (`testDebugUnitTest`, `lintDebug`, `assembleRelease`) green.

---

## Open decisions

| # | Decision | Recommendation |
|---|---|---|
| 1 | Does Today stay the landing/back-home tab with the new bar order? | Yes |
| 2 | Is “snapshot” the date eyebrow, or a new compact all-metric summary under the cards? | Move the eyebrow literally; confirm before building a new component |
| 3 | Pulse chart on Trends (one chart) or on the History tab (new chart)? | Trends, as a third series |
| 4 | Count caps per period (day/week/month) | 24 / 21 / 31 |
| 5 | What to do with existing free-text frequency values | Keep and display them until edited; no guessing |
| 6 | Weekly/monthly dose semantics | Log doses freely within the period; counter per calendar period |
| 7 | 30-day strip for partial days | Filled = all scheduled doses, half = some, outline = none |
| 8 | Logged dose above a reduced count after editing | Keep it visible for that day, mark it as “extra”, never delete silently |
| 9 | Chosen time on a different local day | Reject with “Choose a time on this day” |
| 10 | Undo after a confirmed removal | Offer it; it cannot fire without the confirmation first |
