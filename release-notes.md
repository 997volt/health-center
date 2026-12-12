# Health Center 0.8.0

Health Center 0.8.0 adds an optional end-of-day dose summary and late-dose recording.

## End-of-day summary

- Optional, off by default. Choose **End-of-day summary** in **Settings → Notifications** and set a time (22:00 by default).
- One notification lists how many scheduled doses were not recorded and names each medication. Tap it to open **Meds**. If every scheduled dose was recorded, no notification is posted.
- The summary uses a separate notification channel and remains private on the lock screen; the public version never names a medication.
- It runs on one inexact local alarm and is rebuilt after reboot, clock and time-zone changes. A new day's summary is a fresh alert; a same-day refresh stays quiet.
- The summary is kept honest after edits: a tapped or dismissed notification is not re-posted, and recording a missed dose late clears the summary for the day that dose was due.
- Each summary alarm carries its target day, so opening the app cannot replace a still-pending alarm for the current day.

## Late doses

- **Past dose** now separates **Scheduled day** from **Taken on**. A **Today** shortcut records a Monday dose taken on Tuesday as a late Monday dose with the actual instant.
- The medication card shows **Taken late today**, and the history shows both the due day and the actual taken day.
- **Change time** on a late dose preserves its actual taken day. Imported or time-zone-shifted records that already display before their due day remain correctable.

## Privacy, compatibility and tests

- No new permission and no network permission. The end-of-day summary setting is device-local and is not included in the `.hcb` backup.
- No database schema change and no `.hcb` format change. Existing 0.7.0 data and backups remain compatible.
- The unit suite covers the summary counting rules, notification copy and privacy, alarm scheduling, delivery and refresh, late-dose validation and history, and the Polish translations.

## Assets

- `health-center-0.8.0.apk` — signed, installable on Android 8.0+.
- `health-center-0.8.0.aab` — signed Android App Bundle.
- `SHA256SUMS.txt` — checksums for both.

Health Center is a personal record, not a medical device. Talk to a qualified clinician about what your readings or medications mean for you.
