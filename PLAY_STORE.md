# Publishing Interlude on Google Play: checklist and paperwork

Fill in anything in [brackets]. Google changes its forms, so if a question looks different, answer it
in the same spirit and check Google's help text.

## 0c. Before you start (in-app tips)
- [ ] **Create the in-app products.** Play Console > Monetize > Products > In-app products. Create three,
      with these exact product IDs (case sensitive): `tip_small`, `tip_medium`, `tip_large`. Give each a
      title (e.g. "Small tip"), description, and price. Activate all three.
- [ ] **Upload a build to Internal testing first.** Products can't be bought until the app exists on at
      least the Internal testing track.
- [ ] **Add license testers.** Play Console > Setup > License testing, add your own Google account and any
      testers' accounts, so test purchases don't charge real money.
- [ ] Build the Play version with `./gradlew bundleRelease -PplayBuild=true`. That turns on in-app tips and turns off
      the donation link. A normal build (no flag) is the direct-APK version.
- [ ] I could not download or compile-check `Billing.kt` in this environment, since Google's Maven repository
      was not reachable. Build it in Android Studio first and send me any red errors.
- [ ] New home-screen widgets (Tasks, Routines, Deadlines) don't need extra Play Store setup, but you can mention them
      in the store description ("includes home-screen widgets").

## 0. Before you start (Play build and foreground service)
- [ ] Build for Play with `-PplayBuild=true` (see above). Google has rules about outside payment
      links, so the Play version gets in-app tips through Google Play Billing instead.
      The direct-APK version keeps the donation link; fill in `DONATE_URL` in `Support.kt`.
- [ ] **Foreground service declaration.** The Play build asks for a quiet "guarding" notification and, where the phone
      allows, runs as a foreground service (type: special use). In Play Console open **Policy > App content >
      Foreground service permissions** and describe it: "Keeps the app-guard running so it can notice when the user
      opens an app they chose to slow down, show a pause screen, and count time spent in those apps."
      If Google objects, remove the two `FOREGROUND_SERVICE...` permissions and the `foregroundServiceType` line
      from `AndroidManifest.xml`. The code then falls back to a plain notification by itself.

## 0b. Before you start
- [ ] Replace `CONTACT_EMAIL` in `Legal.kt` with your real email.
- [ ] Put your email and date into `PRIVACY_POLICY.md`, then host it (see section 5).
- [ ] Raise the target Android version to 36 (see README, "Target API 36"). Google Play refuses new apps below that.
- [ ] In Android Studio open **Merged Manifest** (AndroidManifest.xml > bottom tab). The Play Billing library adds
      `INTERNET` and `ACCESS_NETWORK_STATE`; that is expected, and the policy and disclosure now say so.
      Declare it in Play Console's Data safety form (no data collected or shared by Interlude).

## 1. Accounts and testing rules
1. Sign up at play.google.com/console ($25 once, identity check with a government ID).
2. Personal accounts created after Nov 13, 2023 must run a **closed test with at least 12 testers, opted in for
   14 days in a row**, then apply for production access. Ask 12+ friends and family to join with their Google
   accounts. Ask for a few extra in case someone drops out. If someone opts out and back in, the 14 days restart.
3. Google says review of the production application usually takes about a week.

## 2. Build the file Google wants
Android Studio > **Build > Generate Signed App Bundle / APK > Android App Bundle**. Use your existing key file.
Choose **release**. Upload the `.aab` in Play Console under **Testing > Closed testing**.
Accept **Play App Signing** when asked. Your key becomes the "upload key" and Google signs what users receive.

## 3. Store listing (Grow > Store presence > Main store listing)
Rules for this page: say what the app does, use real numbers, and leave out claims you can't prove
("boost productivity", "#1", "revolutionary"). No made-up reviews, ratings or user counts.

**App name:** Interlude

**Short description (80 characters max, this one is 68):**
Pause before distracting apps. Daily time limits for groups of apps.

**Full description:**

Interlude adds a short pause before the apps you want to use less.

When you open one of your apps, a window comes up with a countdown. It shows how much time you have left today and your to-do list. The wait is 5 seconds, plus 5 seconds for each unfinished routine or important task. Finish a task and the wait gets shorter. You can change both numbers.

What it does
- Groups: put apps in a group, like Social or Video. Each group has one daily time limit, for example 45 minutes. Time in any app of the group counts.
- Time checks: every 10 minutes (you choose) the window comes back and shows how long you have used the app. You wait again to keep going.
- Limits: when the time runs out, the app closes. With strict blocking on, it stays closed until tomorrow. With it off, opening it again breaks your streak and doubles the wait.
- Tasks: routine (repeat every day), important (with a deadline and reminder) and optional. Optional tasks add no wait.
- Streak: a day counts if you stay within your limits. Using Freeze, which turns the pauses off for 15 to 60 minutes, resets it to 0. So does raising a daily limit or turning one off, and Interlude warns you first. Tasks never affect it.
- A calendar of your deadlines, and three home-screen widgets: Tasks, Routines and Deadlines.
- Colors: five free accents, light, dark or system.

Your data
Everything stays on your phone. Interlude has no internet permission, no account and no ads.

Why it asks for Accessibility
Interlude uses Android's Accessibility service only to see which app is open. It does not read your screen or what you type. You read a short explanation and agree before it turns on. You can withdraw in Settings at any time.

Also needed: Display over other apps (to show the pause window). Optional: notifications and alarms for reminders, and a battery setting so Android does not stop the app.

Works on Android 10 and newer.

**Screenshots: take them on your own phone, with your own real data.** Do not mock them up or add text
that the app does not show. Suggested set of 5, in this order:
1. The pause window, with the countdown running and "X min left today" visible
2. Dashboard: streak, usage bars, the last 7 days
3. Apps: one or two groups with their limits
4. Tasks: all three types, at least one with a deadline
5. Calendar with a few deadlines
Use the same accent color in all five. Sage (the default) is fine.

**Graphics**
- App icon 512 x 512 PNG: in Android Studio use File > New > Image Asset, then export the 512 version.
- Feature graphic 1024 x 500: one flat color (your accent), the name "Interlude" in the Inter font, and one
  plain line such as "Pause before distracting apps." No gradients, no stock art.

## 4. App content forms (Policy > App content)
**Privacy policy:** paste your hosted policy URL.

**Data safety.** Interlude keeps everything on the device and sends nothing off it. Google's form treats
"collected" as data sent off the device, so the expected answer is: _collects no required user data types_ and
_shares no data_. Read the form's help text as you go and answer to match.

**Accessibility API declaration.** Do NOT mark the app as an accessibility tool. Suggested answers:
- _Core feature that uses the API:_ Detects which app is in the foreground so Interlude can show a pause screen
  when the user opens an app they chose to guard, and count daily time spent in those apps.
- _What data is accessed:_ Only the package name of the foreground app. No screen content, text input or personal data.
- _Is data shared or sent off the device:_ No. It never leaves the phone.
- _Where is the in-app disclosure:_ On the permission setup screen, before the user is sent to Android's
  Accessibility settings. It requires ticking a box and tapping "Agree and continue".

**Permissions you may be asked to justify**
- Display over other apps (SYSTEM_ALERT_WINDOW): shows the floating pause window over a guarded app.
- Exact alarms (SCHEDULE_EXACT_ALARM): task deadline reminders at the time the user chose.
- Ignore battery optimizations: keeps the blocker running so it can detect app opens. This one is often
  questioned. If Google objects, remove it from the manifest and keep the in-app battery instructions.
- Boot completed: re-schedules reminders after a restart.
- Notifications: reminder notifications.

**Target audience:** choose an adult audience (for example 18 and over). Choosing children brings extra rules.

**Content rating:** answer the questionnaire honestly. Interlude has no user-generated content, violence or purchases.

**Ads:** none. **Government apps / financial features / health:** none.

## 5. Hosting the privacy policy
Google needs a public web address. Easiest options:
- **Google Sites:** create a page, paste the policy text, publish, copy the URL.
- **GitHub Pages:** put `PRIVACY_POLICY.md` in a public repo and enable Pages.

## 6. Ship it
1. Complete every "App content" item until Play Console shows no warnings.
2. Closed test: add your 12+ testers by email or a Google Group, share the opt-in link.
3. After 14 days, apply for production access from the dashboard, then create the production release.
4. Each new upload needs a higher `versionCode` in `app/build.gradle.kts` (this version uses 2).

## Honest risks
- Google may push back on the Accessibility use, the overlay, or the battery permission. Apps like this do exist
  on Google Play, but approval is not guaranteed. If they reject it, read the exact reason before changing anything.
