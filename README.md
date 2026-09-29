# Interlude (Android)

An app blocker that slows you down instead of blocking you. When you open a guarded app, a floating
window appears with a countdown, your tasks and your remaining time. Finishing tasks shortens the wait.

Works on Android 10 and newer (built and designed with Android 12 in mind).

## Build and install (Android Studio)

1. Install Android Studio (free): https://developer.android.com/studio
2. Unzip this folder. In Android Studio choose **File > Open** and pick the `Interlude` folder.
3. Wait for "Gradle sync" to finish. The first time it downloads a lot and may ask to install
   Android SDK 34. Click Install/Accept when asked.
4. On your phone: **Settings > About phone**, tap **Build number** 7 times, then
   **Settings > System > Developer options > USB debugging** on. Plug in the phone and allow the prompt.
5. Press the green **Run** button. The app installs and opens.

No cable? **Build > Build App Bundle(s) / APK(s) > Build APK(s)**, then copy
`app/build/outputs/apk/debug/app-debug.apk` to your phone and open it.

## Permissions (the app walks you through these on first launch)

| Permission | Why | Required |
|---|---|---|
| **Accessibility** | Tells Interlude which app is open. It is how the pause window and time tracking work. It does not read your screen. | Yes |
| **Display over other apps** | Lets the floating window appear on top of the app you opened. | Yes |
| **Notifications** | Deadline reminders with Mark done / Snooze buttons. | Recommended |
| **Alarms and reminders** (Android 12+) | Reminders fire on the exact minute. | Recommended |
| **Ignore battery optimization** | Stops Android from putting the blocker to sleep. | Recommended |
| Auto-start / background (Xiaomi, Oppo, Vivo, Huawei, Samsung) | Extra battery managers on those brands. Android can't check this for us. | Recommended |

Android 13+ only: if the Accessibility switch is greyed out, open App info > three dots >
**Allow restricted settings**, then try again. Android 12 doesn't need this.

## How it works

- `GuardService` (the accessibility service) sees which window is in front. If it belongs to a guarded
  group it launches `FloatingActivity`, a see-through window over the app.
- After you press Continue, the service counts the seconds you spend in that app against the group's
  daily limit, and pops the window up again every N minutes (Settings > Time check every).
- Wait = base wait + seconds per unfinished routine/important task. Optional tasks add nothing.
- Over the limit: strict blocking ON = blocked until tomorrow. OFF = it breaks your streak and each
  extra open doubles the wait (max 10 minutes).
- Freezing interruptions or going over a limit breaks your streak. A day counts at midnight.

## Testing tips

- Set a group's limit to 5 minutes and "Time check every" to 5 min to see the limit and check-ins quickly.
- To test the wait, open a guarded app and watch the ring. Tick a task in the window to see the wait drop.
- If nothing happens when you open a guarded app: check that Accessibility shows Interlude as On, and that
  the app is in a group (Apps tab).

## Files

- `GuardService.kt` detects apps, tracks time, launches the window
- `FloatingActivity.kt`, `FloatingUi.kt` the floating window
- `Store.kt`, `Data.kt` all saved data (on your phone only)
- `Reminders.kt` deadline reminders and notifications
- `Screens.kt`, `PermissionsScreen.kt`, `MainActivity.kt` the main app

## Version 1.1 changes (for Google Play)

- Consent screen before Accessibility (Google Play's "prominent disclosure"). Interlude does nothing until you agree.
- Privacy policy inside the app (Settings > Privacy) and `PRIVACY_POLICY.md` to host online.
- Settings > Privacy > Withdraw consent.
- `PLAY_STORE.md`: the full publishing checklist, listing text and form answers.
- versionCode 2, versionName 1.1.

### Target API 36 (required for Google Play)

Google Play only accepts new apps and updates that target Android 16 (API 36). This needs a newer build toolchain.

1. In Android Studio choose **Tools > AGP Upgrade Assistant** (or accept the "project update recommended" prompt)
   and let it upgrade the Android Gradle Plugin and Gradle.
2. In `app/build.gradle.kts` set `compileSdk = 36` and `targetSdk = 36`. Leave `minSdk = 29`.
3. Sync, build, and test on your phone. If there are errors, send them to me.

## Version 1.2 changes

**Keeping the guard on**
- Errors inside the service are caught, so one bad event can't crash it.
- A quiet "Interlude is guarding your apps" notification (Settings > Keep Interlude running). Where the phone
  allows it, this also runs as a foreground service, which makes some phones less likely to stop Interlude.
- If Android switches Accessibility off, Interlude alerts you ("Interlude stopped, tap to turn it back on").
  It checks about every 15 minutes, and repeats at most every 3 hours. Android does not let any app turn
  Accessibility back on by itself.
- The Dashboard shows "Guard on" when everything is set up.
- Note: installing an update over the old version (for example pressing Run in Android Studio) can switch
  Accessibility off once on some phones. Turn it back on after updating.

**Time check across re-opens**
- Pass the wait once. If you leave and come back to the same group in less than "Time check every N min",
  there is no pause, and your use keeps counting toward the next time check.
- Away for N minutes or more, or a time check you never passed: the next open starts with the full wait.
- Over the daily limit, strict blocking and freeze work as before. If Time check is Off, every open pauses.
- To test: set Time check to 5 min, open a guarded app and pass the wait, leave, return within 5 minutes
  (no pause), then wait more than 5 minutes and return (full wait again).

**Support Interlude**
- Settings > Support Interlude: a Donate button and an honor-system "I've donated" button.
- Supporters get a Supporter badge and two extra themes, Olive and Sand.
- Put your donation page in `DONATE_URL` in `Support.kt`. It is empty now, so the button is disabled.
- For the Play build set `SHOW_DONATE_LINK = false` (see PLAY_STORE.md). Play tips come in a later version.

## Version 1.3 changes

**Calendar screen**
- New Calendar tab: a month grid with a dot on any day that has an important task's deadline. Tap a day to
  see its tasks, with an Upcoming list below for the next deadlines after today.
- This is a view of your existing task deadlines, not a sync with Google Calendar or any other calendar app.

**Two home-screen widgets** (long-press your home screen > Widgets > Interlude)
- **Tasks widget:** all unfinished tasks (routine, important, optional), tap the circle to check one off
  right from the home screen, tap + to open the app and add one.
- **Deadlines widget:** upcoming deadlines from important tasks, read-only, tap to open the app.
- Both match your light/dark setting and update whenever a task changes in the app. Android also refreshes
  them roughly every 30 minutes on its own.
- Widgets run in a separate process from the app (Android's design, not something this app controls) and
  can't use the same animated look as the app or the floating window; they use plain Android widget views.

**Play tips (Play Store build only)**
- Settings > Support Interlude now shows tip buttons (small/medium/large) using Google Play Billing when
  `SHOW_DONATE_LINK = false` in `Support.kt`. The direct-APK build keeps the external donation link.
- A successful tip unlocks the Supporter badge and the Olive/Sand themes, the same as the honor-system
  button in the direct build.
- Setup required in Play Console before this works: see PLAY_STORE.md section "0c".
- I could not compile-check `Billing.kt` here, since it depends on Google's Play Billing library and this
  environment can't reach Google's Maven repository. Build it in Android Studio and send me any errors.

## Version 1.4: new look

**Colors**
- Flat colors only: one background, one card color, one thin border, and one accent. No gradients, no
  see-through panels, no glow. The floating window is now a plain card in the same colors as the app.
- Muted accents. Free: Sage (default), Clay, Ochre, Rose, Graphite. Supporter: Olive, Sand.
  Each has a light and a dark version. Pick in Settings > Color theme.
- If you had Indigo, Aurora or Ember saved from an older version, the app switches you to Sage.
- Status colors (on, warning, problem) are muted and only used for small labels.

**Type and spacing**
- One font: Inter, included in the app (`res/font`). Its license (SIL Open Font License) is in `INTER_LICENSE.txt`.
  Keep that file in the project.
- Text sizes: 12, 14, 16, 20, 28 and 48 only. Line height is 1.3 to 1.45 times the text size.
- Spacing is in steps of 4.
- Home-screen widgets use the phone's own font. Android does not let widgets use a custom font.

**Copy**
- Every label, message, dialog and notification was rewritten in short, plain sentences.
- "How the rules work" is now "Your rules today", a list of your actual numbers (wait, time check, each
  group's limit) instead of paragraphs.
- The permissions card in Settings shows how many of the 5 permissions are on.

**Removed**
- The glowing circle behind the countdown, the gradient, the tinted panels, the gold highlight, the star
  on the Supporter badge, and the blue "frozen" banner.

**Widgets**
- They now match your light/dark choice. Before, the background was always white, so in dark mode the
  text would have been hard to read.

**Google Play listing**
- `PLAY_STORE.md` section 3 has new listing text in plain English with real numbers, and a list of the 5
  screenshots to take on your own phone.
