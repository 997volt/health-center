# Health Center 0.6.0

Health Center 0.6.0 adds local medication reminders, a way to record a dose you took on a past day, and a full active-medication history where a dose can be corrected or removed.

## Reminders

- Optional per-medication reminders, off by default.
- Daily schedules get one reminder time per dose; weekly and monthly schedules get one time on each assigned day.
- Reminders skip doses already recorded as taken and are rebuilt after a reboot or a time-zone change.
- Tap a reminder to open the Meds tab. The lock-screen version says only that a medication reminder exists.
- The notification permission is requested only when reminders are enabled. If it is off, the editor says so.

Reminder delivery uses Android's inexact alarms: reminders may arrive up to about an hour late, and longer in Doze or battery saver. They are scheduling aids, not time-critical alarms or medical advice.

## Past doses and history

- An active medication card now has a **Past dose** action. The date defaults to yesterday; choose a scheduled dose, adjust the time, and save.
- Days with no scheduled dose, already-recorded doses and future times cannot be saved.
- Active medication history is now available from the card. A past dose's time can be changed, or the dose deleted with Undo.
- Archived medication history stays read-only until the medication is restored.

## Compatibility and privacy

- Room v4 adds the reminder columns non-destructively. Installing 0.6.0 over 0.5.0 keeps all existing readings, medications and doses.
- Backups made by 0.5.0 still import; reminder settings are included in new backups.
- No network permission is added. Reminders are local notifications and never leave the device.
- The database remains SQLCipher-encrypted at rest.

## Assets

- `health-center-0.6.0.apk` — signed, installable on Android 8.0+.
- `health-center-0.6.0.aab` — signed Android App Bundle for a future store submission.
- `SHA256SUMS.txt` — checksums for both artifacts.

Health Center is a personal record, not a medical device. Talk to a qualified clinician about what your readings or medications mean for you.
