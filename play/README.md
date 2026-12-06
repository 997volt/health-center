# Google Play submission package

**In a hurry?** The four-step version is in [QUICKSTART.md](QUICKSTART.md).

> **Version note:** this package describes **0.3.0**, which adds the Medications tab and
> medication CSV export/import. The 0.3.0 AAB is attached to the GitHub v0.3.0 release. The
> **0.4.0** added the medication archive and removed the Settings bulk delete. The **0.5.0**
> release (GitHub only, not submitted to Play) encrypts the database with SQLCipher and replaces
> the separate readings/medications CSVs with one passphrase-optional `.hcb` backup. The
> **0.6.0** release (GitHub only, not submitted to Play) adds optional local dose reminders,
> Past dose backfill and active medication history; it adds a notification permission and
> boot-time alarm rescheduling. The **0.6.1** patch (GitHub only) adds Taken/Snooze notification
> actions with Undo, notification settings access and a notifications-off card indicator. The **0.7.0** release (GitHub only) adds optional automatic local backup to a user-selected SAF folder, with a Keystore-wrapped passphrase and failure notifications. The data-deletion answers below reflect the current behaviour;
> the listing copy, release notes and screenshots must be revisited before a Play submission.

**Status:** the app code, signed AAB, store copy and graphics are ready. The app is **not yet
published on Google Play** — that requires the owner's Play developer account and Play Console,
which are outside this repository. This folder is the hand-off checklist.

- **App:** Health Center (`io.github.volt997.healthcenter`)
- **Version:** 0.3.0, `versionCode` 3 ([GitHub release v0.3.0](https://github.com/997volt/health-center/releases/tag/v0.3.0))
- **Artifact:** `dist/health-center-0.3.0.aab`, also attached to the v0.3.0 release
- **Listing language:** English (the app also ships Polish)
- **Category:** Health & Fitness, free, no ads, no in-app purchases
- **Privacy policy:** <https://997volt.github.io/health-center/privacy.html>
- **Support email:** `phgit@pm.me` (change in Play Console if preferred)
- **Website:** <https://github.com/997volt/health-center>

## What is in this folder

| Path | Purpose |
|---|---|
| `QUICKSTART.md` | The four-step minimum path |
| `listing/en-US/title.txt` | Play title (29 characters) |
| `listing/en-US/short-description.txt` | Short description (80 characters) |
| `listing/en-US/full-description.txt` | Full description |
| `listing/en-US/release-notes.txt` | Release notes for the 0.3.0 upload |
| `listing/en-US/graphics/icon-512.png` | 512×512 app icon, 32-bit PNG |
| `listing/en-US/graphics/feature-graphic-1024x500.png` | Feature graphic, 1024×500 |
| `listing/en-US/graphics/screenshots/` | Six 1080×1920 phone screenshots (9:16) of 0.2.0; recapture them with the Meds tab before the 0.3.0 upload |
| `data-safety.md` | Copy-paste answers for the Data safety form |
| `content-rating.md` | Answers for the IARC content-rating questionnaire |
| `health-declaration.md` | Health apps declaration notes |
| `TESTERS.md` | Tester recruitment messages, opt-in instructions and a 14-day checklist |
| `privacy-policy-url.txt` | Hosted policy URL |

The current screenshots use a seeded demo timeline (no real personal data) and the app itself
ships with no sample data; they predate the Medications tab and must be regenerated for 0.3.0. They were captured at 1080×1920 from the debug build, whose only difference
from release is that `FLAG_SECURE` can be opted out for documentation; the release build always
blocks screenshots.

## 1. Before you start

1. **Google Play developer account.** <https://play.google.com/console> — one-time US$25,
   identity verification, and a developer name. The account owner must complete this; it cannot
   be created from this repository.
2. **Keep the upload key offline.** The AAB is signed with the existing release key
   (`~/health-center-signing/health-center-release.jks`). Play App Signing will use Google's app
   signing key while this remains your **upload key**. Back up the JKS and its passwords; losing
   it means you cannot upload updates.
3. **Check the testing rule.** New *personal* developer accounts must run a closed test with at
   least **12 testers for 14 continuous days** before they can apply for production access.
   Organization accounts have different requirements. Plan for that delay:
   <https://support.google.com/googleplay/android-developer/answer/14151465>.

## 2. Create the app in Play Console

1. **All apps → Create app**.
2. App name (the store title): `Health Center: BP & Sugar Log` from `title.txt` (29 characters).
   The launcher label stays `Health Center`.
3. Default language: `English (United States)`.
4. App or game: **App**. Free or paid: **Free**.
5. Accept the declarations.
6. Set the package name `io.github.volt997.healthcenter` when prompted / ensure the uploaded AAB
   matches it.
7. Enrol in **Play App Signing** and upload the existing key as the upload key. Do not generate a
   new key and overwrite the release keystore.

## 3. Complete App content

Use the files in this folder:

- **Privacy policy:** the hosted URL from `privacy-policy-url.txt`.
- **Ads:** No.
- **App access:** no login; all functionality is available without credentials.
- **Content rating:** answer the IARC questionnaire using `content-rating.md`; the expected
  outcome is Everyone / PEGI 3 / ESRB E.
- **Target audience:** 18+; the app is not directed at children and has no social features.
- **Data safety:** use `data-safety.md`. The app has no account, no network permission and no
  transmission; readings and medication records are stored on-device. Export is user-initiated
  through Android's file picker, not a server share.
- **Health apps:** use `health-declaration.md`. The app is a personal record, not a medical
  device, and gives no diagnosis or treatment advice.
- **Government apps:** No. **Financial features:** No. **News app:** No. **COVID-19 apps:** No.
- **Data deletion:** there is no account to delete. The app has **Delete all readings** in
  Settings; a medication with recorded doses is archived rather than deleted, and its history is
  removed only by clearing app data or uninstalling. If Play
  asks for a deletion URL, note that no account or server-side data exists.
- **EU DSA:** choose trader/non-trader according to how you distribute; the app is a free
  personal project.
- **US export compliance:** the app uses no custom encryption and makes no network connections;
  answer accordingly.

## 4. Store listing

1. Copy the three text files from `listing/en-US/` into the matching Play Console fields.
2. Upload `icon-512.png`, `feature-graphic-1024x500.png` and the screenshots. Keep the order:
   Today, Trends, History, Log, Meds, Settings units, Settings data.
3. Choose **Health & Fitness** as the category. Add tags/keywords only where Play offers them;
   do not repeat prohibited claims ("best", "#1", "free", "download now").
4. Use the release notes from `listing/en-US/release-notes.txt`.

The feature graphic and icon use the app's dark palette and pulse mark; the screenshots and copy
avoid medical claims, calls to action, time-sensitive text and personal data.

## 5. Upload and test

1. **Testing → Internal testing → Create new release.**
2. Upload `health-center-0.3.0.aab`.
3. Add your own account as an internal tester, install from the opt-in link and verify:
   - launch on a clean install;
   - add, edit and delete a reading;
   - switch units and language;
   - add a medication, mark it taken, edit it and delete it;
   - export and import readings, then export and import medications;
   - delete all readings and delete all medications, confirming each count.
4. When internal testing is clean, promote the build to **Closed testing**. For a new personal
   account, keep 12 testers opted in for 14 continuous days. Tester recruitment messages, opt-in
   instructions and a 14-day tracker are in [TESTERS.md](TESTERS.md).
5. Apply for production access, then create a production release from the same AAB (or a newer
   versionCode) and roll out.

## 6. After the first release

- Bump `versionCode` and `versionName` in [`app/build.gradle.kts`](../app/build.gradle.kts) for
  every upload. Play rejects a duplicate versionCode.
- Keep the upload keystore and its passwords backed up offline.
- Update the changelog and the listing when the app changes.
- The app has no analytics or crash reporting by design. Use Play Console's Android vitals and
  user reviews for feedback.

## Optional: automated uploads

The app can be uploaded with the
[Play Developer API](https://developers.google.com/android-publisher) once the Play app exists
and a service account has been granted release permission. The first app creation and the
initial testing-track setup still happen in Play Console. If you want a GitHub Actions upload
job, add these repository secrets and a manual workflow:

- `PLAY_SERVICE_ACCOUNT_JSON` — the service-account JSON with "Release to testing tracks"
- `KEYSTORE_BASE64` — base64 of the release JKS
- `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`

The workflow should build `bundleRelease` with a generated `keystore.properties`, then upload the
AAB to the `internal` track. Do not commit any of those secrets.

## Common rejection risks

- **Medical claims.** The listing says "record, not a diagnosis"; keep it that way. Do not add
  target ranges or "normal/high" labels.
- **Privacy policy.** The URL must load publicly and match the app's behaviour; the hosted policy
  covers local storage, export and the absence of network access.
- **Screenshots.** They must be recent and match the app; the checked-in 1080×1920 (9:16)
  captures are 0.2.0. Recapture them with the Meds tab before submitting 0.3.0.
- **Data safety mismatch.** Do not declare data collection for local-only storage; do describe
  export as user-initiated.
- **Target API.** The app targets API 37 with minSdk 26. Play's current target-API requirement is
  satisfied; check the requirement again before each release.
- **Testing rule.** A new personal account cannot go straight to production without the 12-tester
  / 14-day closed test.
