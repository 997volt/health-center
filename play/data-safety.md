# Play Console — Data safety answers

The app is local-only: no account, no server, no analytics, no advertising and **no network
permission**. Play's Data safety definition of "collection" is transmission off the device; this
app does not transmit anything. The readings, the medication list and the daily taken marks live
in the app's private storage.

## Intended answers

| Form question | Answer |
|---|---|
| Does your app collect or share any of the required user data types? | **No** |
| Data types collected | None |
| Data types shared | None |
| Is data encrypted in transit? | Not applicable — no data is transmitted |
| Do you provide a way for users to request data deletion? | No account or server-side data exists. The app has **Delete all readings** in Settings. A medication with no recorded doses can be deleted from its editor; a medication with recorded doses is archived, keeping its dose history, and that history is removed only by clearing the app data or uninstalling. If the form requires a URL only for account-based apps, this app does not qualify. |
| Does the app request permissions? | Optional local notifications when the user enables dose reminders or the end-of-day summary, plus reboot rescheduling; no network, location, contacts or storage permission. |
| Does the app contain ads? | No |
| Does the app use analytics? | No |
| Does the app collect health and fitness data? | Not off-device. Readings, medication names/doses/schedules/notes and recorded doses are entered and kept locally in an encrypted database. |
| Is any data shared with third parties? | No |

## Why local storage is not "collection"

Google's Data safety guidance defines collection as data transmitted off the device. Health
Center's readings and medication records are stored in a Room/SQLite database inside the app's
private sandbox and are never sent anywhere. The app has no `INTERNET` permission; `tools/verify-release-permissions.sh`
verifies the built APK.

## Export is user-initiated

Settings → Export data opens Android's Storage Access Framework. The app writes one
passphrase-protected (or deliberately unprotected) `.hcb` backup to the location the user
selects. The app does not upload the file, does not know where it went, and does not share it
with a third party. Import reads a backup the user chooses. The privacy policy describes this.

## If a reviewer disagrees

If Play insists that on-device health storage counts as collection, the accurate fallback is:
health and fitness data **collected**, **not shared**, used for app functionality only, and
deleted in app (Delete all readings; archived medications keep their history until app data is
cleared or the app is uninstalled). Do not mark it as
shared or advertised; that would be false. The privacy policy covers readings, medications and
export.
