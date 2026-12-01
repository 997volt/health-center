# Google Play quickstart

The app is ready. This is the minimum path; ignore the long guide until you need it.

**Status:** not live yet. The 0.3.0 source, listing copy, declarations and privacy policy are
done. Build the 0.3.0 AAB and recapture the screenshots (Meds is now a tab) before submitting.

## 1. Account and app (one-time setup)

- Create or verify a Google Play developer account at <https://play.google.com/console>.
  One-time US$25 plus identity verification.
- Create the app with package `io.github.volt997.healthcenter`, default language English (US),
  free.
- Enrol in **Play App Signing** and keep the existing release keystore as your upload key.
  Back it up; you need it for every future update.
- Upload the signed **0.3.0 AAB** to internal testing, then create the closed-testing track.
  - Build: `./gradlew bundleRelease`, then `dist/health-center-0.3.0.aab`
  - The last released AAB is [health-center-0.2.0.aab](https://github.com/997volt/health-center/releases/download/v0.2.0/health-center-0.2.0.aab); it has no Medications tab.

If you want me to do the upload: create the app, then a service account with **Release to testing
tracks** permission and put its JSON somewhere local (for example
`~/.config/play/health-center.json`). Tell me the path; don't paste or commit the key.

## 2. Testers (the only slow part: 14 days)

- Recruit **15–20** people; at least **12** must opt in and stay opted in for **14 continuous
  days**.
- Add their Gmail addresses to the closed test, include their countries, copy the opt-in link and
  send the message from [TESTERS.md](TESTERS.md).
- They install from Play, use sample readings if they prefer, and keep it installed. No real
  health data is needed.
- Check the tester count in Play Console; replace anyone who drops. Don't pause or end the test
  early.
- Short on people? Swap tests with developers on `r/AndroidClosedTesting` or a closed-testing
  Discord. A legitimate paid testing service can also work, but confirm real testers and 14-day
  retention; avoid fake "12 installs" gigs.

## 3. App content (one evening, mostly copy-paste)

Use these files:

- [Privacy policy URL](privacy-policy-url.txt): <https://997volt.github.io/health-center/privacy.html>
- [Data safety](data-safety.md): no collection, no sharing, local-only.
- [Content rating](content-rating.md): Everyone / PEGI 3.
- [Health apps declaration](health-declaration.md): personal record, not a medical device.
- Other answers: no ads, no in-app purchases, no login/app access, target audience 18+,
  government/news/financial/COVID: no, no account data to delete. Choose your EU DSA trader status.

The full field-by-field walkthrough is in [README.md](README.md); the short versions are above.

## 4. Production access and release

- After 14 days and at least 12 opted-in testers, apply for **production access** in Play Console.
  Keep the closed test live until it is granted.
- Answer Google's questions about how you tested, the feedback you received and what you changed.
  The feedback form in [TESTERS.md](TESTERS.md) gives you that material.
- After approval, create the production release from the same AAB, roll out and wait for Google's
  review.

Once you have production access, future updates are normal releases; the 12-tester loop is a
one-time hurdle for a new personal account.

## Check this exception first

The 12-tester rule applies to **new personal** developer accounts. If your account was created
before 13 November 2023, or is an **organization** account, it may not apply. Play Console will
show the requirement on the production-access page.

Official rule:
<https://support.google.com/googleplay/android-developer/answer/14151465>

## If it still feels like too much

- The APK is already on [GitHub Releases](https://github.com/997volt/health-center/releases/latest);
  Play is extra distribution, not the only way to use the app.
- I can handle the upload/release mechanics once the app exists and the service account is set up.
- You can do the account and testers first, and the forms later; don't try to finish everything
  today.
