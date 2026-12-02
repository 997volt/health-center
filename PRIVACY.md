# Privacy policy

Health Center is a local-only journal for blood pressure, blood sugar, weight, body fat and the
medications you take. It has no account, no server, no analytics, and it does not ask for the
network permission.

## What the app stores

- Readings, in a Room (SQLite) database inside the app's private storage.
- Your medication list: name, optional dose, how-often label, optional notes and creation time.
- Recorded medication doses: one row per scheduled day and dose number, with the wall-clock
  time you took it.
- The glucose/weight unit choices and the language choice, in app-private preferences.

## What leaves the device

Nothing, unless you choose **Settings → Export readings** or **Export medications**. Each opens
Android's file picker; the CSV is written to the location you pick, and from then on it is your
file, outside the app. The medication export contains the medication list, its schedule and archive
state, and every recorded dose with its day and time. There is no automatic upload, sync, or crash report.

**Import readings** and **Import medications** read a file you explicitly pick and add its rows
to this device. A medication import matches existing medications by name and never removes or
overwrites anything. The app does not copy the file anywhere.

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
History is never deleted from within the app; clearing the app's data or uninstalling removes the
database. Each deletion or archive asks for confirmation.

## Backup and transfer

`android:allowBackup="false"` and the rules in `res/xml/data_extraction_rules.xml` and
`res/xml/backup_rules.xml` keep the database out of cloud backup and device-to-device transfer.
That is deliberate, and it is why export exists: a device change, uninstall, or lost phone would
otherwise lose the journal.

## Security

Readings and medication records live in app-private storage. The database is not additionally
encrypted; the app relies on Android's app sandbox and keeps the data out of backup. Screenshots
and screen recordings are blocked with `FLAG_SECURE`, so health data does not appear in the
recents thumbnail.

## Children

The app is a personal record, not a medical device, and is not directed at children.

## Medical note

Health Center does not diagnose, treat, or give emergency guidance. Medication tracking is a
log, not a prescription, reminder or interaction checker. Talk to a qualified clinician about
what readings or medications mean for you.

## Contact

Questions or data-practice concerns: open an issue at
<https://github.com/997volt/health-center/issues>.
