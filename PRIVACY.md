# Privacy policy

Health Center is a local-only journal for blood pressure, blood sugar, weight, body fat and the
medications you take. It has no account, no server, no analytics, and it does not ask for the
network permission.

## What the app stores

- Readings, in a Room (SQLite) database inside the app's private storage.
- Your medication list: name, optional dose, schedule (count, period and assigned days), optional
  notes and creation time.
- Recorded medication doses: one row per scheduled day and dose number, with the instant you took
  it and its time in the current time zone.
- The glucose/weight unit choices and the language choice, in app-private preferences.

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

Nothing, unless you choose **Settings → Export data**. That opens Android's file picker and writes
one `.hcb` backup containing every reading, every medication (active or archived), and every
recorded dose. From that moment it is your file, outside the app.

The backup is **protected with a passphrase by default**. The passphrase is never stored by the
app and cannot be recovered; without it the file cannot be imported. You may turn protection off
before exporting; the app warns that anyone who obtains the unprotected file can read your
readings and medications. An unprotected file is not encrypted, even though the database on the
device is.

**Import data** reads a `.hcb` file you explicitly pick. It merges readings (deduplicated by time
and metric), medications (matched by name) and doses (matched by day and dose number). It never
deletes or overwrites what is already on the device. The old separate readings/medications CSV
files from 0.4.0 are rejected. There is no automatic upload, sync, or crash report.

## Permissions

The source manifest declares no permissions. The built package contains one signature-level
permission, `io.github.volt997.healthcenter.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, which
AndroidX defines for its own dynamically registered receiver. It is not a system permission and
grants no access to data. `tools/verify-release-permissions.sh` fails CI if any other permission,
especially `android.permission.INTERNET`, appears in a built APK.

## Deleting your data

Readings can be deleted one at a time or all at once from Settings. A medication with no
recorded doses can be deleted from its editor. A medication with recorded doses is archived
instead: it leaves the active list but keeps every dose, and can be restored from its history.
History is never deleted from within the app. Clearing the app's data or uninstalling removes the
database and the wrapped key. If the encrypted database cannot be opened, the recovery screen can
erase the app's data; it asks for confirmation first. Each deletion or archive asks for
confirmation.

## Backup and transfer

`android:allowBackup="false"` and the rules in `res/xml/data_extraction_rules.xml` and
`res/xml/backup_rules.xml` keep the database out of cloud backup and device-to-device transfer.
That is deliberate, and it is why the one-file export exists: a device change, uninstall, or lost
phone would otherwise lose the journal. A backup protected with a passphrase can be imported on
another device; the database key itself is device-bound and is never included.

## Security

Readings and medication records live in app-private storage and are encrypted at rest with
SQLCipher. The database key is protected by the Android Keystore. Backups are only as safe as the
choice made at export: a passphrase-protected file is encrypted; an unprotected file is not.
Screenshots and screen recordings are blocked with `FLAG_SECURE`, so health data does not appear
in the recents thumbnail.

No protection can defend against a rooted or unlocked device, malware running as the app, or a
backup file that you share or store insecurely.

## Children

The app is a personal record, not a medical device, and is not directed at children.

## Medical note

Health Center does not diagnose, treat, or give emergency guidance. Medication tracking is a
log, not a prescription, reminder or interaction checker. Talk to a qualified clinician about
what readings or medications mean for you.

## Contact

Questions or data-practice concerns: open an issue at
<https://github.com/997volt/health-center/issues>.
