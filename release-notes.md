# Health Center 0.6.1

Health Center 0.6.1 focuses on the reminder notification loop.

## Notification actions

- **Taken** records the dose on the notification's due day at the tap time, dismisses the reminder and shows a **Dose recorded** confirmation.
- **Undo** on that confirmation removes the dose again and restores the reminder schedule.
- **Snooze ~10 min** schedules a one-off reminder without replacing the regular next alarm. The reappearing notification is marked **Snoozed**.
- Reminder snoozes survive application startup rescheduling and are cleaned up by edits, archive/delete and database erase.

Snooze and regular reminders use Android's inexact alarms, so “~10 min” and the scheduled reminder time can be delayed (up to about an hour, longer in Doze or battery saver). They are scheduling aids, not time-critical alarms or medical advice.

## Notification settings

- The reminder warning opens this app's reminder notification channel when available, falling back to the app notification page.
- It now says that reminder notifications are off rather than implying all app notifications are off.
- Medication cards whose reminders cannot post show a small **Notifications off** indicator, and the editor updates it immediately when permission changes.
- Tap a reminder to open Meds; any open reading editor, medication editor or history is dismissed unless a save is in progress.

## Compatibility

- No database schema change. All 0.6.0 readings, medications, reminders and doses remain intact when updating.
- Backups remain compatible.
- No new permissions or network access.

## Assets

- `health-center-0.6.1.apk` — signed, installable on Android 8.0+.
- `health-center-0.6.1.aab` — signed Android App Bundle.
- `SHA256SUMS.txt` — checksums for both.

Health Center is a personal record, not a medical device. Talk to a qualified clinician about what your readings or medications mean for you.
