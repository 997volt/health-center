# Planned app changes — next release

**Status: implemented and released as 0.4.0 on 2026-12-02.** This file is kept as the
specification the implementation was checked against; see the CHANGELOG's 0.4.0 section for the
user-facing summary. The next plan is
[encrypted storage and whole-data backup](PLANNED_BACKUP_ENCRYPTION.md). The decisions below are
the ones that shipped;
D1–D5 shipped with the recommended defaults (daily cap 1–12, monthly days 1–28, a filled/half/
empty strip, extra marks kept, Undo offered, time-zone display shifts only).

**Baseline:** `v0.3.0` (`4c4534e`), Room schema v2, 115 unit tests.

## Decisions applied

| Topic | Decision |
|---|---|
| Landing tab | **Today opens by default** and remains the tab system back returns to. |
| Today layout | Order is **1. Latest readings, 2. Log button, 3. Snapshot**; Recent is removed. |
| Pulse chart | A **new, separate chart in the Trends blood-pressure view, under the existing blood-pressure chart** — not a third line on that chart. |
| Existing free-text frequency | **Removed.** There are no users to migrate, so no legacy text is preserved. |
| Weekly / monthly schedules | The app **assigns the days automatically** and the user **can change the assigned days**. |
| Deleting a medication | **No doses → true delete. Any doses → archive.** Archived medications move to an **Archived** section on Meds with their full history, restorable. History is removed only by a database wipe. |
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

## 2. Today: latest readings, log button, snapshot — no Recent

**Request (as clarified):** the order is

1. **Latest readings**
2. **Log a reading** button
3. **Snapshot**

and the Recent section is removed.

**Current Today, top to bottom:** snapshot eyebrow → log button → latest readings cards →
Recent (four rows + View all) → privacy footer.

**New Today, top to bottom**

1. **Latest readings** — the four metric cards (BP, blood sugar, weight, body fat), unchanged
   content, directly under the top bar.
2. **Log a reading** button.
3. **Snapshot · \<date\>** line — today's only “Snapshot” element, moved to the bottom.
4. Privacy footer.

**Removed:** the Recent section, its rows and the “View all readings” action.

If “Snapshot” is later meant to be a compact all-metric summary rather than the date line, that
is a content change that keeps this same position (3) — the order above is the decision.

**Impact:** reorder the Today items; remove `today_recent` / `today_see_all` if unused; rewrite
the `TodayScreenTest` cases that assert recent rows and “view all”; possibly drop the
`onOpenReading` wiring if nothing on Today uses it.

**Acceptance criteria**

- The first content under the top bar is the **Latest readings** header and its four cards.
- The **Log a reading** button follows the cards.
- The **Snapshot · \<date\>** line follows the log button.
- No Recent header, rows or “View all readings” action remain anywhere.
- Privacy footer stays last.
- With no readings the cards show “Not logged yet”; the old empty block is gone with Recent.
- Cards still open the matching Trends view and keep their notes/units behaviour.

## 3. Pulse chart for blood pressure history

**Request (as decided):** a **new, separate chart** for pulse in the blood-pressure history,
placed **on Trends, directly under the systolic/diastolic chart**, not as a third line on that
chart.

**Current:** Trends → Blood pressure plots systolic and diastolic; pulse appears only as a text
range (“pulse 62–78 bpm”) in the summary. History is a day-grouped list with no chart.

**Intended behaviour**

- A dedicated pulse chart with its own y-axis (bpm), title and accessibility description,
  covering the same date range and readings as the blood-pressure chart above it.
- The two charts scroll together in the Trends blood-pressure view; the existing summary,
  legend and range controls stay where they are.
- Pulse points come only from readings that carry a pulse; readings without one are gaps, never
  zeros.
- One point per reading, ordered by recorded time; a single point still renders.
- If the range has no pulse values, the chart shows an empty state instead of an empty grid.
- The existing pulse range summary stays.
- Colour is not the only distinction (markers/line pattern), and TalkBack reads a summary.

**Impact:** a new chart composable usage around `TrendChart`; pulse series construction; legend/
title strings in both locales; tests for gaps, one point, no pulse.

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
- Upper bounds: **1–7 weekly**, **1–31 monthly**, daily to be confirmed ([D1](#open-decisions)).
- Monthly days 29–31 do not exist in every month; the chosen rule is [D1](#open-decisions).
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

**Open:** confirm that undo is wanted ([D4](#open-decisions)).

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
  [D5](#open-decisions).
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
  marked, partly filled when some are, outline when none — exact rendering [D2](#open-decisions).

**Database (Room v3)**

- Intake rows gain `slotIndex` and are unique per `(medicationId, dueDate, slotIndex)`; the old
  `(medicationId, epochDay)` unique index is dropped.
- `dueDate` is the scheduled local day the slot belongs to. `takenAt` stays an instant (item 6).
- The table is rebuilt in the migration: copy every existing row as `slotIndex = 1`, preserving
  `takenAt`, then recreate indices. A real v2 database-file test is required.

**Editing a medication**

- Editing the schedule keeps history. If today already has more marks than the new schedule has
  slots, those marks stay visible as extra and are never deleted ([D3](#open-decisions)).
- Archiving, restoring and deleting are specified in
  [section 8](#8-archived-medications-and-deleting-a-medication).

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
- Archiving hides a medication from the active list but keeps its marks; a medication with no
  marks can be deleted (section 8).
- Summary, strip, export and import agree on what a dose is.
- Weekly/monthly medications never fabricate slots on unassigned days.

---

## 8. Archived medications and deleting a medication

**Decided behaviour (the owner accepted this recommendation).**

### Archive vs delete

- **A medication with no recorded doses can be truly deleted.** The editor's destructive action
  reads **Delete medication**, the row disappears, and the confirmation says it cannot be undone.
  Nothing is lost because there is no history. This is the typo/duplicate case and it leaves no
  empty archived entry behind.
- **A medication with at least one dose is archived, never deleted.** The action reads **Archive
  medication** and the confirmation states how many recorded doses will be kept.
- Archiving sets `archivedAt`; every intake row is kept. Only clearing the app's data or
  uninstalling removes history. There is no UI path that deletes a recorded dose.
- Restoring returns the medication to the active list with its schedule and every mark intact.
  The schedule resumes from the current day; no past marks are created or changed.

### The Archived section

- A collapsible **Archived (N)** section at the bottom of the Meds tab, below the active list.
  Hidden entirely when N = 0; collapsed by default.
- Each archived card is read-only: name, dose, schedule (`2× weekly · Mon, Thu`), “Archived
  <date>”, “N doses · last taken <date>”, and **no** marking controls. It does not appear in
  Today's summary or the active strip.
- Tapping a card opens that medication's **read-only history**: the schedule summary, the total
  number of doses, and every dose grouped by month and then day with its time and dose number,
  newest first.
- **Restore** in the history screen (and in the card's overflow) returns it to the active list.

### No bulk history deletion

- **Remove “Delete all medications” from Settings**, including its dialog, strings and test.
- Remove the now-unused `MedicationRepository.clear()` / DAO `deleteAllMedications()` path and its
  repository test; nothing else calls it.
- If a bulk convenience is wanted later, add **Archive all medications** to the Meds tab's
  overflow menu — never a bulk delete, and not in Settings' destructive section.

### Data and exchange

- `medications.archivedAt INTEGER` (nullable). Active queries filter `archivedAt IS NULL`;
  the archive section queries `IS NOT NULL`; the history screen reads marks by medication.
- No foreign-key cascade change is needed: a medication with marks is never hard-deleted.
- Medication CSV rows carry `archived_at`; import restores the archived state, doses included.

**Impact:** medication editor action and dialogs; Meds list archive section and its collapsed
state; a read-only history screen; repository/DAO queries for active vs archived and per-dose
history; Settings row removal; strings and plurals in both locales; export/import; the migration
adds `archivedAt`; tests for the conditional action, archive/restore, history completeness and the
absence of a delete-all.

**Acceptance criteria**

- Archiving removes a medication from the active list and Today, and keeps every mark.
- The Archived section appears only when at least one medication is archived, and expands to
  read-only cards.
- An archived medication's history lists every recorded dose with date, time and dose number.
- Restore returns it to the active list with its schedule and all marks.
- Deleting a medication with no doses removes it completely; the same action on a medication with
  doses is Archive and the confirmation says the doses are kept.
- Settings no longer offers a medication delete-all, and no UI path removes medication history.
- Export/import preserves the archived state and every dose.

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
- **Privacy:** unchanged — local-only, no new permissions. The archive model means a removed
  medication keeps its marks; PRIVACY/`docs/privacy.html` must say archiving keeps history,
  deleting a medication with no doses removes it, and recorded doses are removed only by
  clearing app data or uninstalling.
- **Tests:** coverage for every acceptance criterion; keep `testDebugUnitTest`, `lintDebug` and
  `assembleRelease` green.

---

## Open decisions

| Id | Question | Recommendation |
|---|---|---|
| D1 | Daily dose cap (proposal 1–12), and the monthly rule for days 29–31 that some months lack | Daily 1–12; monthly days limited to 1–28 |
| D2 | How does the 30-day strip show a day with only some of its scheduled doses marked? | Filled = all, half = some, outline = none |
| D3 | What happens to marks that no longer fit after the schedule is reduced? | Keep them for that day, visibly marked “extra”, never delete |
| D4 | Is the post-removal Undo wanted? | Yes |
| D5 | After a time-zone change, does only the displayed time shift, or can a dose move to another day? | Only the time shifts; the scheduled day is stable |
