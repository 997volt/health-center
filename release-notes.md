# Health Center 0.8.1

Health Center 0.8.1 replaces the generic bell notification icon with the app's white pulse mark.

## Notification icon

- The white pulse is the status-bar/small icon for dose reminders, the **Taken** confirmation, **Snoozed** reminders, the end-of-day summary, and backup-failure notices.
- It is a monochrome silhouette on a transparent background, tinted by Android. The launcher icon is unchanged.
- Notification text, channels, actions, and reminder/summary behavior are unchanged. The end-of-day summary and late-dose features from 0.8.0 are unchanged.

## Privacy, compatibility and tests

- No new permission and no network permission.
- No database schema change and no `.hcb` format change. Existing 0.8.0 data and backups remain compatible.
- The notification tests assert the pulse icon on the reminder, Taken, Snoozed, summary, backup-failure, and public lock-screen builders.

## Assets

- `health-center-0.8.1.apk` — signed, installable on Android 8.0+.
- `health-center-0.8.1.aab` — signed Android App Bundle.
- `SHA256SUMS.txt` — checksums for both.

Health Center is a personal record, not a medical device. Talk to a qualified clinician about what your readings or medications mean for you.
