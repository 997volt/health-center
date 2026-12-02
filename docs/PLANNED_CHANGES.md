# Planned app changes — next release

**Status:** specification updated with the owner's decisions of 2026-12-02. **Not implemented.**
The app still behaves as 0.3.0. Treat this as the next release's scope (0.4.0).

**Baseline:** `v0.3.0` (`4c4534e`), Room schema v2, 115 unit tests.

## Decisions applied

| Topic | Decision |
|---|---|
| Landing tab | **Today opens by default** and remains the tab system back returns to. |
| Today layout | Recent is removed; the snapshot moves below the latest readings. What “snapshot” means is still open — see [D1](#open-decisions). |
| Pulse chart | A **new, separate chart**, not a third line on the blood-pressure chart. Placement is still open — see [D2](#open-decisions). |
| Existing free-text frequency | **Removed.** There are no users to migrate, so no legacy text is preserved. |
| Weekly / monthly schedules | The app **assigns the days automatically** and the user **can change the assigned days**. |
| Deleting a medication | **History is kept.** A deleted medication is archived; only a full database wipe removes its marks. |
| Time zones | The time of a dose is stored as an instant and **displayed in the current time zone**, so changing zones changes the displayed time. |

---

## 1. Bottom-tab order

**Request:** History, Trends, Today, Meds, Settings.

**Decided behaviour**

- The bar renders in that order; icons, labels, selected pill and 48 dp targets are unchanged.
- **Today still opens by default** on a cold start, and system back from History, Trends, Meds or
  Settings returns to Today; back from Today leaves the app.
- Selected tab still survives rotation and process death.

**Impact:** `AppTab` entry order; screenshots and docs that show the bar. No database change.
Tests address tabs by tag, so they keep working; `HealthTabBarTest` renders the new order.

**Acceptance criteria**

- The order is History, Trends, Today, Meds, Settings everywhere.
- Cold start opens Today; back behaves as above.
- All five tabs remain reachable and selected state survives rotation/process death.

---

## 2. Today: snapshot below the latest readings, no Recent

**Request:** move the snapshot below the latest readings and remove Recent.

**Current Today, top to bottom**

1. `Snapshot · <date>` eyebrow (`today_snapshot`) — the **only** element labelled “Snapshot”.
2. **Log a reading** button.
3. **Latest readings** — four metric cards with the latest value and time.
4. **Recent** — up to four rows plus **View all readings**.
5. Privacy footer.

**New Today, top to bottom**

1. **Log a reading** button.
2. **Latest readings** — the four metric cards, unchanged content.
3. **Snapshot · \<date\>** line, below the cards.
4. Privacy footer.
5. **Recent**, its rows and **View all readings** are deleted.

**Impact:** Today item order; remove `today_recent`/`today_see_all` if unused; rewrite the
`TodayScreenTest` cases that assert recent rows and “view all”; possibly drop the
`onOpenReading` wiring if nothing on Today uses it.

**Acceptance criteria**

- Order: log action → four cards → snapshot line → privacy footer.
- No Recent header, rows or “View all readings” anywhere.
- Cards still open the matching Trends view and show notes/units exactly as today.
- With no readings the cards show “Not logged yet”; the old empty block is gone with Recent.

**Open:** what “snapshot” is meant to be after the move — see [D1](#open-decisions).

---

## 3. Pulse chart for blood pressure history

**Request (as decided):** a **new, separate chart** for pulse in the blood-pressure history, not
a third line on the existing blood-pressure chart.

**Current:** Trends → Blood pressure plots systolic and diastolic; pulse appears only as a text
range (“pulse 62–78 bpm”) in the summary. History is a day-grouped list with no chart.

**Intended behaviour**

- A dedicated pulse chart with its own y-axis (bpm), title and accessibility description,
  covering the same date range as the blood-pressure chart beside it.
- Pulse points come only from readings that carry a pulse; readings without one are gaps, never
  zeros.
- One point per reading, ordered by recorded time; a single point still renders.
- If the range has no pulse values, the chart shows an empty state instead of an empty grid.
- The existing pulse range summary stays.
- Colour is not the only distinction (markers/line pattern), and TalkBack reads a summary.

**Impact:** a new chart composable usage around `TrendChart`; pulse series construction; legend/
title strings in both locales; tests for gaps, one point, no pulse.

**Open:** where the new chart lives — Trends under the blood-pressure chart, or the History tab
when the Blood pressure filter is active — see [D2](#open-decisions).

**Acceptance criteria**

- A blood-pressure range with pulse values shows a separate pulse chart with its own scale.
- Readings without pulse create gaps, not drops to zero.
- A range with no pulse shows an empty state, and nothing else on the screen changes.
- The chart is described, not just drawn.

---

## 4. Medication frequency: number + period, with assigned days

**Request:** “how often” becomes a number plus **Daily / Weekly / Monthly** (`2` + weekly means
twice a week). The app assigns the days automatically for weekly/monthly, and the user can change
them.

**Model**

- `times: Int` — number of doses in the period (1..N).
- `period: DAILY | WEEKLY | MONTHLY`.
- `days: List<Int>` — **only for weekly/monthly**: weekdays (Mon..Sun) or days of the month. The
  app assigns defaults; the user can change any assigned day.
- Daily schedules have no day list: the count is doses **per day**, each with its own slot
  (item 7), e.g. 3 × daily = three slots today.
- Weekly/monthly schedules have **one dose per assigned day**: 2 × weekly = two assigned
  weekdays, one dose each; 2 × monthly = two assigned dates, one dose each.

**Default assignment**

- Weekly N: evenly spread across the week (N=1 → Monday; N=2 → Mon, Thu; N=3 → Mon, Wed, Fri;
  …), then editable.
- Monthly N: evenly spread across the month (N=1 → 1st; N=2 → 1st, 16th; N=3 → 1st, 11th, 21st;
  …), then editable.
- Changing the count re-assigns the missing days and drops surplus ones; logged history is never
  deleted (item 7).

**Validation**

- Count is a whole number, required, at least 1.
- Upper bounds: **1–7 weekly**, **1–31 monthly**, daily to be confirmed ([D3](#open-decisions)).
- Monthly days 29–31 do not exist in every month; the chosen rule is [D3](#open-decisions).
- Duplicate assigned days are not allowed.

**Display**

- Card subtitle: `2× weekly · Mon, Thu`; Polish `2 razy w tygodniu · pon., czw.`; `1× daily`
  reads “once daily” / “raz dziennie”. Counts and period use plural resources, not concatenation.

**Old free-text values: removed**

- The `frequency` column is dropped in schema v3. Existing rows become **1 × daily**; no legacy
  text is kept and no parsing of it is attempted (there are no users to migrate).
- The 0.3.0 medication CSV is **not** a compatibility target: the new format carries the
  structured fields, and an old medication file is rejected with a clear message rather than
  guessed at.
- The frequency hint copy is replaced by the number field and the Daily/Weekly/Monthly choices.

**Impact:** domain model + validation + formatter; Room v3 columns (`times`, `period`, `days` as a
stored list — one row per assigned day or an encoded column); editor UI (number field + period
chips + day picker); card subtitle; CSV columns; strings and plurals; migration test proving old
rows become 1 × daily.

**Acceptance criteria**

- A new medication cannot be saved without a valid count and a period.
- `0`, negatives, decimals and non-numeric input show a field error.
- Weekly/monthly show the auto-assigned days and every assigned day can be changed.
- Counts above the period's capacity are rejected with a clear error.
- English and Polish display the same schedule with correct plural forms for 1, 2, 5, 21, 22.
- Existing medications show “1× daily” after the migration and can be edited to a real schedule.
- Export/import round-trips the full schedule; a 0.3.0 medication file is refused with a message.

---

## 5. Unmarking a taken dose must be hard to do by accident

**Request:** make unmarking difficult so nobody does it by accident.

**Intended behaviour**

- **Tap marks only.** Tapping a taken dose never removes the mark.
- **Removal is deliberate:** long-press the dose or use its overflow **Remove mark** action, then
  confirm a destructive dialog naming the medication and time.
- Haptics on long-press and on removal.
- **Accessibility:** the overflow action (or a custom accessibility action) is a non-long-press
  route; the dose description states the state and how to remove it.
- Removal is per dose, never per day.
- After a confirmed removal, a snackbar offers **Undo** (the only one-tap way back).

**Impact:** dose interaction, confirmation dialog, snackbar/undo, strings, tests: tap-on-taken
does nothing; long-press/overflow opens the dialog; cancel changes nothing; confirm removes;
undo restores; TalkBack route works.

**Acceptance criteria**

- A single tap on a taken dose never removes the mark.
- Removal takes at least two deliberate steps and always confirms.
- The dialog names the dose and time and defaults to Cancel.
- Dismissing the dialog changes nothing.
- Undo restores the exact mark, including its time and slot.

**Open:** confirm that undo is wanted ([D7](#open-decisions)).

---

## 6. Record the hour of a dose, and time-zone changes

**Request:** give an option to put the hour of taking; if the time zone changes, the time should
change too.

**Intended behaviour**

- Marking a dose asks for a time, prefilled with now, with a **Now** shortcut. Confirm stores the
  chosen instant.
- A stored time is always rendered as local wall-clock time in the **current** time zone. If the
  device moves from UTC+1 to UTC-4, an 08:00 mark displays as the corresponding local time
  (e.g. 01:00) — the instant is unchanged, the displayed time changes.
- The chosen time cannot be in the future. A time whose local date differs from the dose's
  scheduled day is rejected with “Choose a time on this day”.
- The time is editable later through the dose's details, using the same confirmation rules as
  removal.
- Dose marks are ordered by time within a day.
- The mark's **scheduled day** (which slot it fills) stays as the day it was marked for; only
  the displayed clock time shifts with the zone. Whether the slot itself may move is
  [D8](#open-decisions).
- CSV carries the instant per dose (as it already carries `taken_at`).

**Impact:** time-picker sheet and flow; card/rows show `HH:mm`; zone-aware formatting through
the existing local-zone helpers; tests: chosen time persists; future time rejected; zone change
alters the displayed time; CSV round-trip.

**Acceptance criteria**

- Marking at 08:15 while the clock says 10:00 records and shows 08:15.
- A future time cannot be saved.
- Changing the device time zone changes the displayed time of existing doses.
- Reopening the app shows the stored time, not the last-view time.
- Export/import preserves each dose's instant.

---

## 7. One mark per dose, not per medication per day

**Request:** a 3-times-a-day medication has three separate marks; marking one leaves two to take.

**Model**

- **Daily × N:** N slots on every day, each markable with its own time and removal route.
- **Weekly × N / Monthly × N:** one slot on each **assigned day** (item 4). Off-schedule days show
  the next assigned day and no slot for today.
- The Today summary counts **doses**, not medications: “2 of 3 doses taken today”. Weekly/monthly
  progress is shown per period on the Meds tab (“1 of 2 this week”).
- The card shows the open count (“1 of 3 taken”) and each slot separately.
- The 30-day strip needs a partial-day rule: filled when all of the day's scheduled doses are
  marked, partly filled when some are, outline when none — exact rendering [D5](#open-decisions).

**Database (Room v3)**

- Intake rows gain `slotIndex` and are unique per `(medicationId, dueDate, slotIndex)`; the old
  `(medicationId, epochDay)` unique index is dropped.
- `dueDate` is the scheduled local day the slot belongs to. `takenAt` stays an instant (item 6).
- The table is rebuilt in the migration: copy every existing row as `slotIndex = 1`, preserving
  `takenAt`, then recreate indices. A real v2 database-file test is required.

**Deleting and editing a medication**

- **Delete = archive.** Add `archivedAt` to medications; the active list hides archived rows, but
  every intake row is kept. Only a full database wipe (clear data / uninstall) removes history.
- Editing the schedule keeps history. If today already has more marks than the new schedule has
  slots, those marks stay visible as extra and are never deleted ([D6](#open-decisions)).
- Where archived medications and their history are shown is [D4](#open-decisions); the current
  “Delete all medications” action must not destroy history, so it is redefined there too.

**CSV**

- Intake rows gain `slot_index` and `due_date`; medication rows gain `times`, `period` and the
  assigned days. The 0.3.0 medication format is not a compatibility target (item 4).

**Impact:** DAO/repository (per-slot toggle, period counters, archive-aware queries), the card and
summary, the editor schedule UI, the strip, CSV, and all medication tests. This is the largest
piece and depends on item 4.

**Acceptance criteria**

- A 3 × daily medication shows three slots today; marking one shows 1 of 3 and leaves two open.
- Each slot has its own time and its own confirmed removal.
- A second attempt at an already-marked slot is ignored, never duplicated.
- The v2 → v3 migration keeps every existing mark as slot 1 and leaves readings untouched.
- Deleting a medication hides it from the active list but keeps its marks; only clearing the
  database removes them.
- Summary, strip, export and import agree on what a dose is.
- Weekly/monthly medications never fabricate slots on unassigned days.

---

## Cross-cutting work

- **Version:** 0.4.0, `versionCode` 4.
- **Database:** Room **v3**, real migration from a v2 file, with marks preserved as slot 1 and
  readings untouched; `2.json` stays committed as history.
- **CSV:** new medication format (`times`, `period`, assigned days, `slot_index`, `due_date`);
  old medication CSVs are rejected with a clear message. The readings CSV is unchanged.
- **Strings:** all new copy in English and Polish, including plurals for counts, periods and day
  lists; `TranslationCompletenessTest` stays green.
- **Accessibility:** schedule day picker labels, dose state, removal without long-press, pulse
  chart description, no colour-only meaning.
- **Docs and assets:** design/README/Play updates for the tab order, Today layout, schedule model,
  archived history and dose marks; every screenshot shows the tab bar, so all need recapture.
- **Privacy:** unchanged — local-only, no new permissions. Archive behaviour means deleted
  medications' marks still exist; PRIVACY/`docs/privacy.html` must say history survives a
  medication delete and is removed by clearing app data.
- **Tests:** coverage for every acceptance criterion; keep `testDebugUnitTest`, `lintDebug` and
  `assembleRelease` green.

---

## Open decisions

| Id | Question | Recommendation |
|---|---|---|
| D1 | What is the “snapshot” that should move below the latest readings? The only element currently labelled Snapshot is the `Snapshot · <date>` eyebrow; there is no separate summary block. Is the date line meant, or a new compact all-metric summary? | Move the date line literally; do not invent a new component |
| D2 | Where does the new, separate pulse chart live? | Under the blood-pressure chart on Trends |
| D3 | Daily dose cap (proposal 1–12), and the monthly rule for days 29–31 that some months lack | Daily 1–12; monthly days limited to 1–28 |
| D4 | Where are archived medications and their history shown, and what should “Delete all medications” do now that history must survive? | An “Archived” section on Meds; the bulk action archives rather than wipes, or is removed |
| D5 | How does the 30-day strip show a day with only some of its scheduled doses marked? | Filled = all, half = some, outline = none |
| D6 | What happens to marks that no longer fit after the schedule is reduced? | Keep them for that day, visibly marked “extra”, never delete |
| D7 | Is the post-removal Undo wanted? | Yes |
| D8 | After a time-zone change, does only the displayed time shift, or can a dose move to another day? | Only the time shifts; the scheduled day is stable |
