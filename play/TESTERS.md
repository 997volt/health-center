# Recruiting the closed-test testers

Google Play requires new **personal** developer accounts to run a closed test with at least
**12 testers opted in for 14 continuous days** before they can apply for production access.
Organization accounts may have different rules; check Play Console.

Official requirement:
<https://support.google.com/googleplay/android-developer/answer/14151465>

Closed-test setup:
<https://support.google.com/googleplay/android-developer/answer/9845334>

The testers must be **real Google accounts** who install Health Center from Google Play, keep it
installed and stay opted in for the full 14 days. The app is free, local-only and has no account,
so testers can use sample readings and medications; they never need to enter real health data.

**Recruit 15–20 people, not exactly 12.** Some will drop out, change accounts or uninstall. Start
everyone at the same time if possible.

## 1. Set up the test before recruiting

1. Play Console → **Testing → Closed testing** → create a closed track.
2. Add testers as an **email list** (up to 100 addresses) or a **Google Group**. Use the exact Gmail
   addresses the testers use on the Play Store.
3. Add the testers' countries to the track's country availability. If in doubt, make the closed
   test available in all countries where the app is allowed.
4. Upload the signed **0.3.0 AAB**, add release notes and roll out the closed release.
5. Copy the **opt-in link** from the closed track's Testers tab. It looks like:
   `https://play.google.com/apps/testing/io.github.volt997.healthcenter`
   Use the exact link Play Console gives you; the pattern alone may not be enough.
6. Test the link yourself with a non-admin Google account before sending it out.
7. Create a short feedback form (Google Forms works) and a private tracker.
8. Set an end date at least **14 days after the first testers opt in**. Do not pause or end the
   test early while you are collecting the 14 days.

The testers do **not** count until they have opened the opt-in link and installed the app. Being
added to the email list is not enough.

## 2. Where to find testers

### Best first: people you know
Ask friends, family, colleagues and classmates. Twelve is a small number; ask 15–20. A short
personal message works far better than a public post.

### Local communities
Android/tech meetups, university clubs, workplace Slack/Teams channels, local developer groups and
privacy/health-tech communities. Explain that the app is local-only and that sample data is fine.

### Tester-swap communities
Developers who need the same 12-tester requirement often exchange testing:
- Reddit: `r/AndroidClosedTesting`, `r/androidtesting`
- Android/closed-testing Discord servers and tester-swap threads
- Indie developer communities

Test their app genuinely in return, keep it installed for the agreed time, and follow each
community's rules. Do not spam the same post everywhere.

### Open source
Open a pinned GitHub Discussion or issue in
[997volt/health-center](https://github.com/997volt/health-center) asking for Android testers. The
app is MIT-licensed and local-only, which appeals to privacy-minded users. Link the store listing
copy and the privacy policy.

### Social media and personal networks
A short post on LinkedIn, X, Mastodon or a local group can work. Be honest that you need 14 days,
not just an install. Don't overpost.

### Paid testing
Legitimate user-testing platforms can supply real testers, but confirm they will keep the app
installed for 14 days. Avoid cheap "12 testers / 12 installs" gigs that use fake or duplicate
accounts; Google can reject the app and penalise the developer account. Do not buy installs,
bots, emulators or multiple accounts, and do not add people without their consent.

## 3. Message templates

### Personal message

> Hi [name],
>
> I'm preparing my Android app **Health Center** for Google Play. It's a private, offline journal
> for blood pressure, blood sugar, weight and body fat: no account, no cloud, and all readings stay
> on the phone.
>
> Google requires 12 testers to install it from Play and keep it installed for 14 days before I can
> publish. Would you help? You need an Android phone (8.0+) with Play Store and the Gmail address you
> use there. It takes about 5 minutes now: install, add 2–3 sample readings, then keep it installed
> until **[date]**. No real health data is needed, and you can uninstall after.
>
> If yes, send me that Gmail address and I'll add you; I'll send the opt-in link and short steps.
>
> Thanks!
> [Your name]

### Community / tester-swap post

> **[Dev] 12 testers needed for Health Center — a local-only health journal (closed test, 14 days)**
>
> I'm preparing Health Center for Google Play. It's free, has no account and no network permission:
> a private journal for blood pressure, blood sugar, weight and body fat. Google requires a closed
> test with 12 testers for 14 continuous days before production.
>
> You need: Android 8+, Play Store and a Google account. Time: install and add a few sample readings
> now, keep it installed until **[date]**, optional 2-minute feedback. No real health data needed.
>
> Comment or DM the Gmail address you use on Play and I'll add you; I'll send the opt-in link.
> Happy to test your app in return. [Follow the community's rules.]

### Reminder

> Quick reminder: please keep **Health Center** installed and stay in the test until **[date]**.
> If you haven't opened it yet, adding 2–3 sample readings is enough. If anything is confusing,
> reply and tell me. Thanks for helping!

## 4. Tester instructions (copy-paste)

> Thanks for helping! Please use the **same Google account** you gave me.
>
> 1. On your Android phone, open: **[opt-in link]**
> 2. Tap **Become a tester**.
> 3. Tap **Download it on Google Play** and install **Health Center**.
> 4. Open it and add 2–3 sample readings. Try History, Trends, Settings, and export if you like.
> 5. Keep it installed and stay in the test until **[date]**. Please don't uninstall or leave the
>    test before then.
> 6. Send feedback here: **[form link]** (2 minutes). Mention your Android version and anything
>    that broke or confused you. The app blocks screenshots by design, so a written description is
>    perfect.
> 7. After **[date]**, you can uninstall. Thank you!
>
> If the link says the app isn't available, tell me — don't create a new account or use a different
> Gmail. No real health data is needed; everything stays on your phone.

## 5. Keeping 12 testers for 14 days

- **Recruit 15–20.** Count only people who have opted in and installed the app.
- **Start together.** The 14-day clock is per tester; adding someone late extends the test.
- **Check the tester count** in Play Console's closed-testing and production-access pages during the
  first few days. Replace anyone who drops immediately.
- **Remind on day 1, day 7 and day 12.** Keep it short and friendly.
- **Keep the test live.** Don't remove the closed track, pause the release or end the test before the
  14 days and production access are approved.
- **Make it easy.** One opt-in link, one short instruction message, a two-minute form. No account,
  no real data, no daily commitment.
- **Track privately.** A spreadsheet with name/email, date added, date opted in, last reminder,
  status and feedback is enough. Never commit testers' email addresses.
- **Thank them.** A small thank-you is optional; do not tie it to a rating or review, and do not buy
  fake testers.
- **Testers can use a spare device.** The app is small (3.6 MB), local-only and has no login.

## 6. Feedback form

Keep it to two minutes and collect no health readings. Suggested questions:

1. Device model and Android version (optional).
2. Which parts did you try? (blood pressure, blood sugar, weight, body fat, history, trends,
   settings, export/import, language/units)
3. Did anything crash, look wrong or confuse you?
4. What would make the app easier to use?
5. Optional: name/email if you want a reply.

Use the responses in the production-access application, fix what you can, and note the fixes.
Google's review is about real testing, not a count of installs.

## 7. After the 14 days

1. Confirm Play Console shows the required number of testers and the full 14 days.
2. Apply for **production access** and answer how you tested, what feedback you received and what
   you changed.
3. Keep the closed test live until production access is granted; do not change the package name.
4. Create the production release from the signed AAB, roll out and complete Google's review.
5. Thank the testers; they can uninstall afterwards. The app's data is local and can be removed with
   **Delete all readings** or by uninstalling.

## 8. Common failure modes

- Fewer than 12 testers actually opt in; inviting people is not enough.
- A tester uses a different Google account from the one added to the list.
- The tester's country is not included in the closed test.
- The tester uninstalls, opts out or never installs; replace them.
- The device runs Android older than 8.0 (the app's minSdk is 26).
- The closed test is paused or ended before 14 continuous days.
- Fake, bot, duplicate or bought testers; this can get the app rejected and the account penalised.
- No feedback is collected, making the production-access application weak.
- The public Play listing is not live yet; testers must use the opt-in link, not a store search.
- Spamming communities or ignoring their self-promotion rules.
- Sharing testers' email addresses or adding people without consent.
