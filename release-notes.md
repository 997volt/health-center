# Health Center 0.7.0

Health Center 0.7.0 adds optional automatic backups and improves reminder notification routing.

## Automatic backup

- Choose a folder with Android's file picker, set a backup passphrase, and enable a daily backup.
- WorkManager writes an encrypted `.hcb` copy about once a day, including while the app is closed. The first backup runs immediately when you enable it; later runs may be delayed by Doze, battery saver, a locked device, or a force-stop.
- The newest 7 automatic backups are kept. Manual exports and unrelated files are never deleted. Older files are pruned only after the new backup has been read back and validated.
- The passphrase is user-set and wrapped by a non-exportable Android Keystore key so the daily run needs no prompt. It is still required to restore the backup on another device. The app cannot recover it if forgotten.
- Two failed days show a low-priority **Backup failed** notification that opens the automatic-backup settings; three disable automation until you fix and re-enable it. A missing folder or passphrase fails fast rather than retrying forever.
- Erasing the database disables and forgets automatic backup before an empty database can be written.
- A backup stored only on the phone is lost with the phone. A cloud-backed folder may be synchronized by its provider even though Health Center itself has no network permission.

## Reminders and notifications

- The backup-failure notification opens the automatic-backup section directly.
- The notification permission is requested when you enable automatic backup failure alerts. If denied, errors still appear in Settings.
- The backup-failure deep link no longer shares a PendingIntent with reminder notifications.

## Privacy and permissions

- Health Center still declares **no network permission**.
- WorkManager adds only the normal `WAKE_LOCK` permission. The unused network-state and foreground-service permissions are removed.
- Automatic backups are always encrypted; there is no unprotected option.

## Compatibility

- No database schema change. Existing 0.6.1 readings, medications, dose history and `.hcb` backups remain compatible.
- Automatic backup schedules and notification settings are new; existing app data is untouched.

## Assets

- `health-center-0.7.0.apk` — signed, installable on Android 8.0+.
- `health-center-0.7.0.aab` — signed Android App Bundle.
- `SHA256SUMS.txt` — checksums for both.

Health Center is a personal record, not a medical device. Talk to a qualified clinician about what your readings or medications mean for you.
