# Play Console — Health apps declaration notes

Use these notes for Play Console's Health apps declaration and the store listing review.

## Classification

- **Type:** personal health record / health and fitness utility.
- **Medical device:** **No.** Health Center does not diagnose, treat, cure, prevent or monitor a
  disease, and it is not a regulated medical device.
- **Clinical decision support:** No. It does not recommend treatment, dosages or diagnoses.
- **Telehealth, prescriptions, emergency services:** No.
- **Health Connect / wearable import:** No.

## Data handling

- Readings, medications (name, optional dose, schedule, optional notes) and recorded doses are
  entered by the user and stored in the app's private SQLCipher-encrypted Room database. The
  database key is protected by the Android Keystore. There is no account and no server.
- The app has **no network permission** and makes no network requests. It cannot transmit data.
- Optional dose reminders and the end-of-day summary are local device notifications; the
  notification permission is requested only when reminders or the summary are enabled, and the
  boot permission only rebuilds those alarms. There is no reminder server.
- No data is sold, shared with advertisers, or shared with third parties.
- Export is initiated by the user through Android's file picker and writes one local `.hcb`
  backup (readings, medications and doses) to the location the user chooses. The backup is
  passphrase-protected by default; the user may deliberately export an unprotected file after a
  warning. Import reads a user-selected backup and merges it without deleting existing data. The
  app does not upload either.
- Android cloud backup and device-to-device transfer are excluded by `allowBackup="false"` and
  the data-extraction rules.
- The user can delete one reading or all readings. A medication with no recorded doses can be
  deleted; one with recorded doses is archived and its dose history is kept until the app's data
  is cleared or the app is uninstalled.

## Claims and safety

- The store listing and About card state that the app is **a record, not a diagnosis** and does
  not give emergency guidance.
- The app has no target ranges, "normal/high" classifications, risk scores or medical advice.
- Medication tracking is a log: reminders are local scheduling notifications, not medical
  advice, and there is no interaction checking.
- There are no medical claims and no implied clinical benefit.
- The privacy policy is at <https://997volt.github.io/health-center/privacy.html>.

## If Play asks for more

- **"Does the app provide health information?"** It displays the user's own entered readings and
  neutral trends; it does not provide medical information or advice.
- **"Does the app collect health data?"** It does not transmit health data off the device,
  including the medication list and daily marks. The Data safety answer is "no collection";
  local storage is not off-device collection.
- **"Is the app a medical device?"** No.
- **"Does the app share health data with third parties?"** No. The user can export a backup and
  chooses the destination; the app never uploads it.

Keep the medical disclaimer in the listing and in the About card. Do not add target ranges or
clinical claims to the store copy.
