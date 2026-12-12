# Planned: end-of-day dose summary and late dose entry

**Status: released as 0.8.0 on 2026-12-12.** The plan was applied with the decisions below:
the summary is off by default at **22:00**, counts unrecorded **doses**, and a dose taken on a
later day is a **late dose** against its scheduled day. Baseline was 0.7.0 (`versionCode 8`,
Room schema v4). No Room migration or backup format change was needed.

**Requests being planned**

1. At the end of a day, post **one** notification covering **all** medications whose doses were not
   taken. The notification states a number, and tapping it opens the Meds view.
2. Allow recording a medication dose when it was **not taken on its scheduled day** — the motivating
   example is a Monday dose that was actually taken on Tuesday.

The two features touch the same data, so they are planned together.

---

## Decisions at a glance

| # | Topic | Recommendation | Alternative / note |
|---|---|---|---|
| D1 | What the notification number means | Number of missed **doses**. The body names each medication with its own missing count. | Counting medications instead is a one-line copy change, but loses the 3 × daily case. |
| D2 | Summary time | Opt-in global setting, **off by default**, default **22:00**, user-editable. | A fixed time is less code; a configurable time is needed because people take evening doses. |
| D3 | Which doses count | Every **active** medication scheduled on that day, regardless of whether that medication has reminders enabled. | Only reminder-enabled medications would make the feature nearly useless for non-reminder users. |
| D4 | "Taken next day" model | **Late dose**: the record keeps `dueDate` = the scheduled day (Monday) and `takenAt` = the actual instant (Tuesday). One dose stays one scheduled slot. | The other meaning is an **extra dose** on Tuesday (Tuesday's day holds it, Monday stays missed). See [D4 detail](#d4-late-dose-vs-extra-dose). |
| D5 | Storage | **No Room migration, no `.hcb`/CSV format change.** The dose table already separates `dueDate` from `takenAt`. The new setting lives in `HealthPreferences` (SharedPreferences). | — |
| D6 | Privacy | Separate notification channel, `VISIBILITY_PRIVATE`, and a generic public version with no medication names on the lock screen. Tap opens Meds. | — |
| D7 | Stale summary | A summary already posted is refreshed (or cancelled) after dose changes and on app resume; the app never posts a **new** summary outside the alarm. | A background observer would be overkill. |
| D8 | Tone | Neutral copy: **"not recorded"**, not "missed a dose"/"failed". The app is a record, not a diagnosis or a scolding. | The user's word "missed" is fine in conversation; the shipped copy should stay factual. |

**Open confirmations** are collected at the end; the plan uses the recommendations above.

---

# Feature 1 — end-of-day dose summary

## Goal

At the end of the day, if any medication scheduled for that day has no recorded dose, post exactly
one notification. It says how many doses are not recorded and which medications they belong to.
Tapping it opens **Meds**. If every scheduled dose was recorded, no notification is posted.

## User experience

### Setting

Add a **Notifications** section to Settings, between Units and Automatic backup:

- Toggle: **End-of-day summary** — off by default.
- Hint: "One notification listing doses you have not recorded. Tap it to open Meds."
- When enabled, a **Summary time** row (default 22:00) opening the platform time picker.
- When enabled, a hint: "Set this after your last dose of the day; doses scheduled after this time
  are counted as not recorded." This is the honest limitation of a fixed daily time.
- If the summary channel cannot post (permission revoked, app notifications off, channel muted), show
  the same kind of warning the reminder cards use, plus **Open notification settings** targeting the
  summary channel.
- Test tags: `SETTINGS_DAY_SUMMARY_TOGGLE`, `SETTINGS_DAY_SUMMARY_TIME`,
  `SETTINGS_DAY_SUMMARY_NOTIFICATIONS`.

Enabling the toggle requests `POST_NOTIFICATIONS` on Android 13+, exactly like the reminder switch
and the automatic-backup switch. Denying it leaves the setting enabled and shows the warning; the
user can grant it later and the warning clears on resume. Disabling cancels the alarm and any posted
summary immediately.

The setting is **device-local** (SharedPreferences), like language and units. It is deliberately not
part of the `.hcb` backup; restoring on another device must re-enable it. This is documented.

### Notification

Collapsed, unlocked content:

> **2 doses not recorded**
> Metformin, Vitamin D
> *Tap to open Meds.*

Expanded (BigText) content:

> Monday, 8 December
> Metformin — 2 doses
> Vitamin D — 1 dose
> Tap to open Meds.

Lock screen / public version:

> **Dose summary**
> Open Health Center to review your medications.

Rules:

- One notification, one fixed notification id. A new day's summary replaces the previous one; only
  one summary is ever in the shade.
- `setOnlyAlertOnce(true)` so a refresh of the same summary does not buzz again.
- `setAutoCancel(true)`; tapping opens Meds and removes it.
- No action buttons (unlike the per-dose reminder). The only action is the tap.
- The body lists each medication once, with its missing-dose count, sorted by missing count
  descending then by the display-language name. Cap the expanded list at 6 lines plus
  "and N more" so a large list cannot produce an unreadable notification.
- The date line uses the **target day** of the alarm, so a summary delivered after midnight still
  says which day it covers.
- Notification channel: new channel id `dose_summary`, `IMPORTANCE_DEFAULT`, localized name
  "End-of-day summary", description "One summary of doses not recorded." Separate from
  `dose_reminders` so the user can mute one without the other. The channel is created at
  application start and re-created with the saved language when the language changes.
- `MissingPermission` is suppressed only after the same explicit `canPost` check the existing
  notifiers use (permission + app notifications + channel importance).

### Tap behavior

Reuse the existing deep link:

```
MainActivity
  + EXTRA_OPEN_MEDS = true
  + FLAG_ACTIVITY_NEW_TASK | CLEAR_TOP | SINGLE_TOP
```

`MainActivity` already handles cold start (`initialTab = MEDICATIONS`) and warm start
(`onNewIntent` → `openMedsRequest`), and `HealthCenterApp` already closes any editor/history and
selects Meds. **No navigation change is required**; only a distinct `PendingIntent` request
code/data URI so the summary's content intent cannot clobber a dose reminder's content intent.

## What counts as a missed dose

For a target local date `D`:

1. Consider only **active** medications (`archivedAt == null`).
2. Skip a medication whose creation local date is after `D`. (Creation day itself counts; this
   matches how the 30-day strip greys out pre-creation days.)
3. `scheduled = medication.dosesOn(D)`. If `scheduled == 0`, the medication contributes nothing.
4. `recorded = intakes.count { dueDate == D && slotIndex in 0 until scheduled }`.
5. `missing = scheduled - recorded`; include the medication when `missing > 0`.

Consequences worth stating explicitly:

- A partial day counts the remainder: a 3 × daily medication with one dose recorded reports 2.
- A recorded **extra** dose (`slotIndex >= scheduled`, or a dose on an unscheduled day) does **not**
  fill a scheduled slot and does not reduce the count.
- A **late dose** (feature 2: `dueDate == D`, `takenAt` later) does fill its scheduled slot. If the
  summary is computed after that record exists, it is not counted as missing.
- The current medication schedule defines the day's expected slots. If the schedule is edited later,
  the summary follows the edited schedule, exactly like the existing 30-day strip and progress line.
- Archived medications are never reported. A medication archived before the summary fires simply
  drops out.
- A notification is posted only when the total is at least 1. No "all clear" notification.

Examples:

| Day's schedule | Recorded for the day | Result |
|---|---|---|
| Metformin 3 × daily | none | "3 doses not recorded"; Metformin — 3 |
| Metformin 3 × daily | slot 0 | "2 doses not recorded"; Metformin — 2 |
| Metformin 1 × daily, Vitamin D 2 × weekly (both due) | none | "3 doses not recorded"; Vitamin D — 2, Metformin — 1 (by count, then name) |
| Metformin 1 × daily | slot 0 | nothing posted |
| Nothing scheduled | — | nothing posted |
| Late Monday dose recorded Tuesday | due-date Monday record | Monday's summary, if computed after the record, sees it as recorded |

## Time and scheduling

Follow the existing dose-reminder pattern rather than introducing WorkManager:

- One one-shot `AlarmManager` alarm per day, `RTC_WAKEUP` + `setAndAllowWhileIdle`, inexact. This
  avoids the exact-alarm permission and matches the reminder reliability caveat already documented:
  Android may deliver it up to about an hour late, longer in Doze/battery saver.
- The `PendingIntent` uses a stable action and data URI (`healthcenter://day-summary`), so
  scheduling/cancelling is deterministic and cannot collide with reminder alarms.
- The intent carries the **target epoch day** (`EXTRA_SUMMARY_DAY`). The receiver reports that day,
  not "whatever day it happens to be" after a late delivery.
- On fire, the receiver computes the summary, posts only if non-empty, then schedules the next
  occurrence (the next local summary time strictly after now).
- Scheduling points:
  - application start, when the setting is enabled (`HealthCenterApplication.onCreate`);
  - after the receiver fires;
  - when the toggle is enabled or the time changes;
  - boot, wall-clock change and time-zone change (`ReminderMaintenanceReceiver`, which already
    reschedules dose reminders);
  - after a database erase (cancel, not schedule).
- Disabling cancels both the alarm and the notification.
- Force-stop clears alarms until the app is opened again. This is an existing platform limitation,
  already true of dose reminders; document it rather than fight it.
- The summary time is local wall-clock, like reminder times. A time-zone change reschedules it for
  22:00 in the new zone.
- No automatic shifting around dose reminder times in this pass. It is tempting to schedule after
  the latest reminder time, but reminder times are only stored when per-medication reminders are
  enabled, so the app cannot reliably know every dose's intended time. The configurable time plus
  the hint is the honest solution. If later needed, a follow-up can delay by 30 minutes when a known
  reminder time falls after the setting.

## Refresh and cancellation

A posted summary can become stale when the user marks a dose after the alarm.

- The receiver records the target day it posted for in `HealthPreferences`
  (`day-summary-posted-day`), and clears it when it cancels.
- A small `DaySummaryRefresher` recomputes **today** after any dose/medication mutation and on app
  resume:
  - If a summary was posted for today: update it in place (new count/body, `setOnlyAlertOnce`) when
    doses are still missing, or cancel it when none are.
  - If no summary was posted for today: never post one; just cancel any stale summary when today has
    no missing doses (so yesterday's shade entry does not linger).
  - If notifications cannot post, cancel instead of updating.
- Invoke it after: model dose writes in `HealthViewModel` (mark, past/late mark, unmark, restore,
  change time), the notification **Taken/Undo** actions in `ReminderActionHandler`, medication
  archive/restore/delete, and backup import. Centralizing in one suspend helper avoids missing a
  path.
- The notification also auto-cancels when tapped, so the common path needs no refresh at all.

## Architecture and files

**New**

| File | Responsibility |
|---|---|
| `domain/DaySummary.kt` | Pure `MissedDose` / `DaySummary` model and `summarize(medications, intakes, date, zone)`. No Android, no clock. |
| `data/reminders/DaySummaryNotifications.kt` | Channel, `canPost`, `createNotification` (testable internal), `show`, `cancel`, `settingsIntent`, localized context reuse. |
| `data/reminders/DaySummaryScheduler.kt` | Next-local-time calculation, `schedule` / `cancel` / `ensureScheduled`, stable `PendingIntent`. |
| `data/reminders/DaySummaryReceiver.kt` | `goAsync` + IO coroutine, open DB, compute, post/cancel, always schedule the next day, log failures. |
| `data/reminders/DaySummaryRefresher.kt` | Recompute today after writes; update/cancel only when appropriate. |

**Modified**

| File | Change |
|---|---|
| `data/HealthPreferences.kt` | `daySummaryEnabled`, `daySummaryTime` (minutes-of-day), `daySummaryPostedDay`; StateFlows for UI and static read helpers for the receiver/scheduler. |
| `HealthCenterApplication.kt` | Ensure the channel on start; ensure the alarm when enabled; cancel on database erase. |
| `data/reminders/ReminderMaintenanceReceiver.kt` | Reschedule the summary on boot/time/zone changes alongside reminders. |
| `ui/HealthViewModel.kt` | Settings setters, a `DaySummaryUiState` flow, refresh calls after mutations, refresh on resume. |
| `ui/HealthCenterApp.kt` | Collect the new state; pass to Settings; call the resume refresh. |
| `ui/settings/SettingsScreen.kt` | New Notifications section, toggle, time picker, permission request, warning + settings shortcut. Adjust `AUTOMATIC_BACKUP_HEADER_INDEX` or replace the index with a keyed scroll. |
| `ui/components/TestTags.kt` | New tags. |
| `res/values/strings.xml`, `values-pl/strings.xml` | New copy and plurals (English + Polish). |
| `AndroidManifest.xml` | Declare `DaySummaryReceiver`, `android:exported="false"`. No new permission. |
| `README.md`, `PRIVACY.md`, `docs/design.md`, `CHANGELOG.md`, `release-notes.md` | User-facing and privacy documentation; test-count line if it is still quoted. |

No Room schema change, no `.hcb` container/CSV change, no new dependency, no new permission.

## Edge cases

| Case | Expected behavior |
|---|---|
| No medications / none scheduled that day | Alarm fires, nothing posted, next day scheduled. |
| All doses recorded | No notification; any summary for that day is cancelled. |
| Partial day (1 of 3) | Counts the remaining 2. |
| Medication archived during the day | Not reported once archived. |
| Medication created on the target day | Its doses count from the creation date; a medication added at 22:30 after a 22:00 summary has already fired is not in that summary. |
| Schedule edited after the day | Summary follows the current schedule, like the strip and progress line. |
| Late dose recorded | Fills its scheduled day (see feature 2); an already-posted summary is refreshed/cancelled. |
| Alarm delivered after midnight | Reports the intended target day from the intent, then schedules the next day. |
| Reboot / time zone / manual clock change | Rescheduled by the existing maintenance receiver. |
| Notifications revoked or channel muted | Receiver still runs, posting is a no-op; Settings shows the warning. |
| Notification permission denied at enable time | Setting stays on, warning shown, alarm scheduled; granting later starts working. |
| Language changed | Channel name/description and notification copy use the new language; pre-posted notifications are not rewritten. |
| Database unavailable | Receiver logs and still schedules the next day; no crash. |
| Database erased | Alarm and notification cancelled before the erase. |
| Device force-stopped | No alarm until the app is opened again; same limitation as dose reminders. |
| Summary time changed to a time already past today | Next alarm is tomorrow at the new time. |

## Tests

- **Domain (`DaySummaryTest`, JVM):** no meds; unscheduled day; all taken; partial daily; multiple
  medications and ordering; archived excluded; pre-creation excluded; extra/out-of-range marks do
  not fill slots; late dose counts for its due day; empty intakes; time-zone creation cutoff.
- **Notifier (`DaySummaryNotificationsTest`, Robolectric):** channel uses the saved language; plural
  title; per-med body lines; public version contains no medication names and has no actions; one
  fixed id; content intent targets `MainActivity` with `EXTRA_OPEN_MEDS`; settings intent targets the
  summary channel.
- **Scheduler (`DaySummarySchedulerTest`, Robolectric):** one alarm at the next local time; reschedule
  after past time; cancel; boot/time-zone rescheduling; no alarm when disabled.
- **Receiver/refresher:** posts for the target day, does not post when empty, reschedules on both
  paths, updates/cancels a posted summary after a dose write, does not post early on resume.
- **ViewModel/Settings UI (Robolectric):** toggle persists and requests permission; time picker
  persists and reschedules; warning appears when posting is unavailable; `SettingsScreen` test.
- **Cross-feature:** a late dose clears its due day from the next computed summary; the stale
  notification is cancelled.
- **Translation (`TranslationCompletenessTest`):** every new string/plural exists in Polish with the
  same placeholders, including the plural categories.
- **Manifest:** no new permission; receiver is not exported; `tools/verify-release-permissions.sh`
  still passes.

## Acceptance criteria

- With the feature off, nothing changes anywhere.
- With it on and at least one unrecorded scheduled dose, exactly one notification appears at the
  configured time, states the number of doses, names the medications, and opens Meds when tapped.
- With everything recorded, no notification appears.
- The lock-screen version never names a medication.
- The setting survives restart; reboot/time-zone changes keep the alarm; disabling removes both.
- No Room migration, no `.hcb` incompatibility, no new permission.

---

# Feature 2 — recording a dose taken on a different day

## Problem today

The **Past dose** dialog treats its date as both the scheduled day and the day the dose was taken:

- `PastDoseDialog` only offers slots where `medication.dosesOn(selectedDate) > 0`.
- The taken time is built as `selectedDate.atTime(time)`.
- `HealthViewModel.markPastDose` rejects `takenAt` when its local date differs from `dueDate`.

So a Monday-only medication taken on Tuesday cannot be recorded at all: Tuesday has no scheduled
slot, and Monday's dialog cannot express a Tuesday intake. The data model already separates the two
concepts — `MedicationIntake(dueDate, slotIndex, takenAt)` — so this is a UI and validation gap, not
a schema gap.

## D4 detail: late dose vs extra dose

There are two coherent meanings for "missed Monday, taken Tuesday":

| Model | `dueDate` | `takenAt` | Monday adherence | Tuesday's card |
|---|---|---|---|---|
| **Late dose (recommended)** | Monday | Tuesday | Taken (late) | Shows the dose taken today, labelled as Monday's |
| Extra dose | Tuesday | Tuesday | Still missed | Shows an extra dose today |

**Recommendation: late dose.** It preserves "one dose = one scheduled slot", keeps weekly/monthly
progress honest (the dose still belongs to the week/month it was scheduled for), makes the missed
count clear once recorded, and works with the unique `(medicationId, dueDate, slotIndex)` index
without any migration. It also gives the app a truthful adherence story: the Monday dose was taken,
just late.

The extra-dose model would leave Monday marked as missed forever even though the pill was taken, and
would make Tuesday carry a dose that was not prescribed for Tuesday. The data model can represent an
extra dose later if a real need appears (the 30-day strip already draws off-schedule marks), but it
is **out of scope** for this pass.

If the intent was actually "Tuesday is the day I took it and Tuesday should hold the record", that is
the extra-dose variant and should be chosen explicitly; the rest of this section assumes late dose.

## UX

### Dialog layout (redesigned `PastDoseDialog`)

```
Record a past dose
Metformin

Scheduled day     Mon, 8 Dec      [date picker]
Dose              [Dose 1]        (already-recorded slots disabled)
Taken on          Tue, 9 Dec      [date picker]  [Today]
Time              09:15           [time picker]
The dose due on Mon, 8 Dec will be recorded as taken on Tue, 9 Dec.
                                   [Cancel] [Save dose]
```

- **Scheduled day** is the day the dose was due. The picker keeps the existing range (up to today,
  ten years back). Existing selected-date validation stays: a day with no scheduled slot cannot be
  saved, and the dialog says "No dose is scheduled on this day."
- **Dose** lists only the slots scheduled on that day and not already recorded, exactly as now.
- **Taken on** is the actual day, defaulting to the scheduled day. Its picker range is
  `[scheduled day … today]`; it cannot be earlier than the scheduled day and cannot be in the
  future. A **Today** shortcut sets the date to today and the time to now (to the minute), which is
  the one-tap path for "missed Monday, taking it Tuesday".
- **Time** defaults to the slot's reminder time (as now). On a taken date of today, a future time is
  clamped/rejected exactly as the current dialog does.
- When `takenOn > scheduledDay`, show the late hint and use a clear **Late** label in the snackbar
  or history. When they are equal, this is the existing backfill behavior and the layout reads
  normally.
- Default scheduled day: the most recent day **before today** (within the last 30 days) that has at
  least one unrecorded scheduled dose; otherwise yesterday. This makes the motivating case
  pre-selected (open Tuesday → Monday is already chosen) and still handles a weekly/monthly gap.
- Default dose: the first available slot on the chosen day.
- Test tags: keep `PAST_DOSE_DATE` for the scheduled date, add `PAST_DOSE_TAKEN_DATE`,
  `PAST_DOSE_TODAY`, `PAST_DOSE_LATE_HINT`; keep the existing slot/time/save tags.

### Flow for the motivating example

A Monday/Wednesday/Friday medication, opened on Tuesday:

1. The card shows "No dose today · Next: Wed".
2. **Past dose** opens with Scheduled day = Mon, Dose = Dose 1, Taken on = Mon.
3. Tap **Today** (or the taken-date picker and choose Tuesday); set the time if needed.
4. The dialog explains: the Monday dose will be recorded as taken Tuesday.
5. Save.
6. The snackbar confirms; the card shows a late-dose line and the 30-day strip fills Monday.

### Card feedback

- Add a line to an active card when a dose with `dueDate < today` was **taken today**:
  "Taken late today: 09:15 (for Mon, 8 Dec)".
- If today also has its own scheduled doses, keep them visible and separate. A short note in the
  dialog ("Today's scheduled dose is separate") avoids the "I already took it today" confusion.
- The "No dose today" line stays, but when a late dose was taken today the card is no longer silent.
- The 30-day strip continues to fill the **due** day. That is the adherence view; a dedicated late
  marker on the strip is optional and not part of this pass.
- Weekly/monthly progress keeps counting by due date, so a late dose counts toward the week/month it
  was scheduled in.

### History

- `MedicationHistoryScreen` groups doses by the due month and currently shows the due day plus the
  time. For a late dose, show both:
  - due day: "Mon, 8 Dec"
  - actual: "Taken Tue, 9 Dec · 09:15" (or a second line)
- **Change time** must preserve the actual taken date. Today it builds the new instant on the
  `dueDate`, so editing a late dose's time would silently move it back to Monday. Use the intake's
  taken local date for the time picker's date instead.
- Changing the *day* is not offered (the menu is "Change time"). Moving a dose is a separate
  feature; removing and re-recording covers it.

## Validation contract

Enforced in both the dialog (immediate, disabled Save) and the ViewModel (authoritative). The
ViewModel failure path sets `medicationActionFailed` and releases the single-flight guard, as today.

| Rule | Dialog | ViewModel (`markPastDose`) |
|---|---|---|
| Scheduled day is not after today | date picker range | reject |
| Slot exists on the scheduled day | chips only for `0 until dosesOn(day)` | reject |
| Slot is not already recorded | disabled chip + message | insert returns false → failure |
| Taken date ≥ scheduled day | picker range | reject |
| Taken instant is not after now | time picker error | reject |
| Taken date ≤ today | picker range | implied by `takenAt <= now` |
| Taken instant's local date is the selected taken date | constructed by the dialog | compare with the zone used by the ViewModel |

`changeDoseTime` gains the same safety checks it currently lacks: the new instant must not be after
now and must not fall before the due day's local date. This also protects the history path from a
future time on a past date.

The write remains single-flight per medication (`claimMedicationWrite`), and `markPastDose` continues
to reschedule dose reminders after a successful write.

## Data, import/export, compatibility

- **No schema change.** `MedicationIntakeEntity` already stores `dueDate`, `slotIndex` and `takenAt`
  independently; the unique index is still per `(medicationId, dueDate, slotIndex)`.
- **No CSV change.** `MedicationCsv` already writes and reads both fields. A late row round-trips.
- **No backup change.** `.hcb` carries the medication CSV; old and new backups remain compatible.
- Import already accepts a due-date slot regardless of `takenAt`; that is exactly a late dose.
- An older app version (0.7.0) importing a new backup will show the dose on its due date at the
  actual time; it does not crash, it just cannot display the late relationship. That is an
  acceptable forward-compatibility result.
- A late dose is stored in the same encrypted database as every other dose, so the privacy surface
  does not change.
- Archived medications remain read-only; no late entry is offered there.

## Edge cases

| Case | Expected behavior |
|---|---|
| Missed Monday, taken Tuesday, Tuesday not scheduled | Late record: due Monday, taken Tuesday; Monday fills, Tuesday shows the late line. |
| Missed Monday, taken Tuesday, Tuesday also scheduled | Late record for Monday; Tuesday's own slot stays open and is shown separately. |
| 2 × daily, one missed yesterday and taken today | Only the missed slot is offered; the taken one is disabled. |
| Taken date before scheduled day | Rejected (no "early dose" support in this pass). |
| Taken date in the future | Rejected. |
| Time in the future on today | Rejected. |
| Due day is today | Allowed; taken date can only be today, so it behaves as a normal backfill. |
| Time-zone travel | `dueDate` is a fixed local calendar day; `takenAt` is displayed in the current zone. The "late" relationship is derived at display time, so a zone change can move the displayed taken day. This matches the app's existing instant-display rule. |
| Schedule edited after the record | The record keeps its due day; the card's current schedule decides which slots exist. Existing "Extra" handling still shows out-of-range marks. |
| Delete + Undo | `restoreRemovedDose` already writes `dueDate`, `slotIndex` and `takenAt`, so a late dose is restored exactly. |
| Archive / restore | History stays correct; active-only entry rules unchanged. |
| CSV/import | Round-trips; malformed rows still skipped. |
| End-of-day summary | A late dose counts for its due day if the summary is computed after the record; a posted summary is refreshed/cancelled. |

## Tests

- **ViewModel (`HealthViewModelTest`):**
  - a late dose is accepted and stores `dueDate` ≠ taken local date, with the original instant;
  - taken-at-before-due-day rejected;
  - future taken-at rejected (existing test stays);
  - unscheduled slot rejected;
  - duplicate slot/`markPastDose` false path;
  - `changeDoseTime` preserves the taken date and rejects a future instant;
  - single-flight guard still releases on failure.
- **Dialog UI (`MedicationsScreenTest` / new Robolectric tests):**
  - two date rows; Taken on defaults to scheduled day;
  - the Today shortcut sets today and now;
  - late hint appears only when the dates differ;
  - Save is disabled for a taken date before the scheduled date or a future time;
  - no-schedule and already-recorded messages still work.
- **Card/History UI:**
  - late line appears for a due-yesterday/taken-today dose;
  - history shows both dates; Change time keeps the late date;
  - the strip fills the due day; weekly progress counts the late dose.
- **CSV/backup:** a late intake round-trips through `MedicationCsv` and the backup import.
- **Cross-feature:** the end-of-day summary treats the late due day as recorded and does not count
  it as missing.
- **Translation:** new labels and hints in Polish with preserved placeholders.
- **Existing tests:** the current past-dose tests still pass; any test that assumed the same-day
  restriction is updated deliberately, not deleted.

## Acceptance criteria

- On a day with no scheduled dose, the user can record a dose that was due on an earlier scheduled
  day, with the actual taken date and time.
- The record shows both the scheduled day and the actual taken day wherever it appears.
- Monday's dose is counted as taken (late), not missed, once recorded.
- Editing the time of a late dose does not move it back to the scheduled day.
- No Room migration, no `.hcb`/CSV incompatibility, no new permission.
- The end-of-day summary and the late dose agree on what is still unrecorded.

---

# Cross-cutting plan

## Privacy and documentation

- Update `PRIVACY.md` and the hosted `docs/privacy.html` if the hosted copy mirrors it:
  - new local notification channel for the end-of-day summary;
  - the same `POST_NOTIFICATIONS` permission and generic public version;
  - the setting is local-only and not in backups;
  - late doses are stored in the same encrypted Room database;
  - no new permission, no network, no analytics.
- Update `README.md` "What works" and "Privacy", `docs/design.md` (Meds, Reminders, new
  "End-of-day summary" and "Late doses" sections), `CHANGELOG.md` (0.8.0), `release-notes.md`.
- Note the fixed-time caveat in user copy: doses scheduled after the summary time are counted; the
  time is editable; delivery is inexact.
- Keep the "no interpretation" principle: the summary reports what is **not recorded**, not a
  clinical judgement.

## Localization

- Every new string/plural in `values-pl/strings.xml`.
- English and Polish plural categories for the title and per-medication lines.
- `TranslationCompletenessTest` must pass; placeholders must match.
- Notification channel name/description localized through the existing
  `ReminderNotifications.localizedContext`.

## Release and compatibility

- No Room schema bump, no new migration, no new schema JSON.
- No `.hcb` container/CSV/manifest change.
- No new permission; `tools/verify-release-permissions.sh` should still pass.
- Device-local summary setting: mention in release notes that it must be re-enabled after a restore
  on another device.
- Released as 0.8.0, `versionCode 9`, on 2026-12-12.

## Test and verification gate

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
tools/verify-release-permissions.sh app/build/outputs/apk/debug/app-debug.apk
# with an emulator/device:
./gradlew connectedDebugAndroidTest
```

Manual QA checklist on a device/emulator:

1. Enable the summary with permission granted; set a time two minutes ahead; record none of
   today's doses; confirm one notification with the right count and names; tap → Meds.
2. Record every dose; confirm no notification the next day.
3. Record one of a 3 × daily medication; confirm the count decreases; mark the rest and confirm the
   posted summary is cancelled/refreshed.
4. Deny permission, confirm the warning and the settings shortcut; grant it and confirm the warning
   clears.
5. Reboot and change the time zone; confirm the alarm survives and fires at the local time.
6. Force-stop the app; confirm the documented limitation (no alarm until relaunch) and decide whether
   the copy needs a note.
7. Record a Monday dose on Tuesday via Today; confirm the strip, progress, history and card line.
8. Export/import the backup and confirm the late record survives.
9. Turn on Polish; confirm all new copy and the channel name.

## Out of scope for this pass

- Recording an **unplanned extra dose** on a day the schedule does not cover.
- Moving an existing dose to a different day (time editing only).
- Per-day or per-medication summary settings; one global toggle/time.
- Automatic shifting of the summary around reminder times.
- Storing historical daily "missed" reports or a dedicated missed-doses screen.
- Notification action buttons on the summary (the tap is the action).
- Exact alarms, foreground services, WorkManager, or any network path.
- Changes to the reminder algorithm, snooze behavior, or the one-alarm-per-slot model.

## Decisions applied

1. **D1:** the notification counts unrecorded **doses**, and names each medication with its own
   count.
2. **D4:** "missed Monday, taken Tuesday" is a **late Monday dose**; the record keeps Monday as its
   due day, and Tuesday shows that the late dose was recorded today.
3. **D2:** the summary is **off by default at 22:00** and the time is editable.
4. **Naming:** the card action stays **Past dose**; the dialog's date labels now say
   **Scheduled day**, **Taken on** and **Taken at**.

## Suggested implementation order

1. `DaySummary` domain + tests (cheap, isolates the counting rules).
2. Summary channel/notifier + tests; preview the copy in both languages.
3. Preferences, scheduler, receiver, boot/time wiring + Robolectric tests.
4. Settings UI, permission flow, refresh hooks + UI tests.
5. Late-dose ViewModel validation + tests.
6. Past-dose dialog redesign + tests.
7. Card late line, history display, change-time fix + tests.
8. Docs, Polish copy, full gate, manual QA.
