# Privacy policy

Health Center is a local-only journal for blood pressure, blood sugar, weight, body fat and the
medications you take. It has no account, no server, no analytics, and it does not ask for the
network permission.

## What the app stores

- Readings, in a Room (SQLite) database inside the app's private storage.
- Your medication list: name, optional dose, schedule (count, period and assigned days), optional
  notes and creation time.
- Recorded medication doses: one row per scheduled day and dose number, with the instant you took
  it and its time in the current time zone. The instant can be later than the scheduled day when
  you record a dose taken late.
- The glucose/weight unit choices, the language choice and the optional end-of-day summary
  setting, in app-private preferences.
- Optional reminder settings: a per-medication flag and local wall-clock times.

## Encryption at rest

The database is encrypted with **SQLCipher**. A random 256-bit database passphrase is generated on
the device, wrapped with a non-exportable AES-256-GCM key in the **Android Keystore**, and stored
in app-private `noBackupFilesDir`. Neither the passphrase nor the wrapped copy leaves the device.
The app never silently falls back to a plaintext database: if the key cannot be opened, it shows
a recovery screen instead of an empty journal.

A one-time upgrade from 0.4.0 copies the existing plaintext data into a fresh encrypted database,
checks the row counts, and only then removes the plaintext file. A failure leaves the original
file in place.

## What leaves the device

Nothing, unless you choose **Settings → Export data** or enable **Automatic backup**. Both write
one `.hcb` file containing every reading, every medication (active or archived), and every
recorded dose to a location you select through Android's file picker. From that moment it is your
file, outside the app.

Manual export is **protected with a passphrase by default**. That passphrase is not stored by the
app and cannot be recovered; without it the file cannot be imported. You may turn protection off
before exporting; the app warns that anyone who obtains the unprotected file can read your
readings and medications. An unprotected file is not encrypted, even though the database on the
device is.

Automatic backups are **always encrypted**. A separate automatic-backup passphrase is set by you
and wrapped by a non-exportable AES-256-GCM key in the Android Keystore, then stored in
app-private `noBackupFilesDir`; this wrapped copy exists only so the daily job can run without a
prompt. The file itself is portable only with the passphrase. If you forget it, the app cannot
recover it. Existing files remain encrypted even if the wrapped copy is later lost; they still
need the passphrase you set.

**Import data** reads a `.hcb` file you explicitly pick. It merges readings (deduplicated by time
and metric), medications (matched by name) and doses (matched by day and dose number). It never
deletes or overwrites what is already on the device. The old separate readings/medications CSV
files from 0.4.0 are rejected. There is no automatic upload, sync, or crash report.

## Automatic backup

Automatic backup is optional and off by default. When enabled, the app asks you to choose a
folder with Android's Storage Access Framework and grants itself read/write access to that one
tree; it declares no broad storage permission. Enabling also asks for notification permission on
Android 13+ so repeated failures can be reported; if you deny it, backup still runs and errors
remain in Settings. The passphrase setup is described above.

WorkManager runs a daily worker with no network or charging constraint. The first run happens
immediately after enabling; later runs are approximately daily and may be delayed by Doze,
battery saver, app standby, a locked device, or a force-stop. After a reboot the worker resumes
once the device is unlocked. The app writes `health-center-auto-YYYY-MM-DD-HHmmss.hcb`, renames
it into place, and keeps the newest 7 files with that prefix. Manual exports and unrelated files
are never deleted.

A backup stored only on the phone is lost with the phone. A folder supplied by a cloud-storage
app may be synchronized by that provider even though Health Center itself has no network
permission. Failures are counted per local day, not per retry. Two failed days post a low-priority
notification that opens Settings; three disable automation and record the last error in Settings.
The encrypted files already written are untouched.

Automatic backup is disabled and forgotten when the database is erased: WorkManager is cancelled,
the folder and failure state are cleared, and the wrapped passphrase is deleted. Files already
written to the selected folder are not deleted by that operation; remove them separately if you
want them gone.

## Reminders

Dose reminders are optional and off by default. When you enable them for a medication, the app
asks for the notification permission (Android 13+) and schedules one local notification per
scheduled dose. The app can show the medication name, dose and time on the unlocked device; the
lock-screen version is deliberately generic. Tapping a reminder opens the Meds tab.

Reminders are scheduled with Android's inexact alarms, so the system may deliver them up to about
an hour late, and longer in Doze or battery-saver mode. They are scheduling aids, not time-critical
alarms. `RECEIVE_BOOT_COMPLETED` is used only to rebuild the alarms after a reboot; a wall-clock or
time-zone change rebuilds them too. There is no reminder server, no push service and no network
request. Taking a dose or turning reminders off cancels the relevant alarm and notification.

## End-of-day summary

The summary is optional and off by default. If you turn it on, the app asks for the notification
permission (Android 13+), stores your chosen local time, and posts at most one notification a day.
The unlocked notification names the medications with doses still unrecorded and the number of
doses; the lock-screen public version is generic and names no medication. Tapping it opens the
Meds tab. When every scheduled dose was recorded, no notification is posted.

The summary uses the same kind of inexact local alarm as dose reminders, so it can arrive late and
never leaves the device. It is rebuilt after a reboot or a time-zone change. Turning the summary
off cancels its alarm and removes a posted summary. The setting is stored in app-private
preferences; it is not included in the `.hcb` backup, so it must be enabled again on another
device.

## Permissions

The source manifest declares `POST_NOTIFICATIONS` (runtime, requested when you enable reminders,
the end-of-day summary, or automatic-backup failure alerts) and `RECEIVE_BOOT_COMPLETED` (normal,
used only to rebuild reminder and summary alarms). WorkManager merges the normal `WAKE_LOCK`
permission so a background backup can finish after the app leaves the foreground. The unused
`ACCESS_NETWORK_STATE` and `FOREGROUND_SERVICE` permissions that WorkManager also contributes are
explicitly removed. It does not declare the network permission.
The built package also contains the signature-level
`io.github.volt997.healthcenter.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, which AndroidX defines
for its own dynamically registered receiver. `tools/verify-release-permissions.sh` fails CI if any
other permission, especially `android.permission.INTERNET`, appears in a built APK.

## Deleting your data

Readings can be deleted one at a time or all at once from Settings. A medication with no
recorded doses can be deleted from its editor. A medication with recorded doses is archived
instead: it leaves the active list but keeps every dose, and can be restored from its history.
An individual past dose can be deleted from an active medication's history with Undo; archived
histories are read-only until restored. Clearing the app's data or uninstalling removes the
database, the wrapped key and the app's preferences (including the end-of-day summary choice). If
the encrypted database cannot be opened, the recovery screen can erase the app's data; it asks for
confirmation first. Each deletion or archive asks for confirmation.

## Backup and transfer

`android:allowBackup="false"` and the rules in `res/xml/data_extraction_rules.xml` and
`res/xml/backup_rules.xml` keep the database out of cloud backup and device-to-device transfer.
That is deliberate, and it is why the one-file export and optional automatic local backup exist:
a device change, uninstall, or lost phone would otherwise lose the journal. A backup protected
with a passphrase can be imported on another device; the database key itself is device-bound and
is never included. Android's own backup/transfer never includes the app's files.

## Security

Readings and medication records live in app-private storage and are encrypted at rest with
SQLCipher. The database key and the automatic-backup passphrase are protected by separate
non-exportable Android Keystore keys. Manual backups are only as safe as the choice made at
export: a passphrase-protected file is encrypted; an unprotected file is not. Automatic backups
are always encrypted, but their safety still depends on the passphrase and on where you chose to
store the folder.
Screenshots and screen recordings are blocked with `FLAG_SECURE`, so health data does not appear
in the recents thumbnail or the app switcher. Reminder and end-of-day summary notifications show
their content only on an unlocked device; the lock-screen public version says only that a
medication notification exists.

No protection can defend against a rooted or unlocked device, malware running as the app, or a
backup file that you share or store insecurely.

## Children

The app is a personal record, not a medical device, and is not directed at children.

## Medical note

Health Center does not diagnose, treat, or give emergency guidance. Medication tracking is a
log, not a prescription, diagnosis or interaction checker; dose reminders and the end-of-day
summary are local scheduling aids, not medical advice. Talk to a qualified clinician about what
readings or medications mean for you.

## Contact

Questions or data-practice concerns: open an issue at
<https://github.com/997volt/health-center/issues>.
