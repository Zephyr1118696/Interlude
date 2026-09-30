# Interlude

**Version 1.5** · Android 10 and newer

Interlude is an app blocker that slows you down instead of locking you out. When you open an app you have
chosen to guard, a floating card appears with a countdown, your tasks and your time left for the day.
Get your tasks done and the wait gets shorter.

Everything stays on your phone. Interlude has no account, no ads, no analytics and no internet permission.

## What's new in 1.5

- **Choose your font.** Settings > Font has 8 presets, each previewed in its own typeface: Inter, Nunito,
  Quicksand, Space Grotesk, Lora, Courier Prime, Patrick Hand and Caveat. The choice applies to the whole
  app and to the pause window.
- **The Deadlines widget is now a Gantt chart.** See every important deadline as a bar on a timeline, with
  time used and time left, a "now" line, and colours that warn you as a deadline gets close.
- **More reliable Deadlines widget.** It no longer gets stuck on "loading".
- **The "Interlude is on" notification stays.** If you swipe it away (Android 14 and newer allow this), it comes
  straight back. To remove it, turn off Settings > Status notification.

## Features

- **A pause before guarded apps.** Put apps into groups. Opening one shows a countdown you have to wait out.
- **Tasks shorten the wait.** Tick a task in the pause window and the countdown drops.
- **Daily limits per group,** with optional time checks every few minutes while you are in an app.
- **Strict mode.** Go over your limit and the group is blocked until tomorrow. With strict mode off, going
  over breaks your streak and each extra open doubles the wait.
- **Streaks and Freeze.** A day counts at midnight. Freeze skips the pauses for a while, but it breaks your streak.
- **Deadlines and reminders.** Important tasks can have a deadline and a reminder with Mark done and Snooze buttons.
- **Calendar.** A month view with a dot on every day that has a deadline.
- **Two home-screen widgets:** a Tasks widget and a Deadlines Gantt chart.
- **Themes.** Five colours for everyone (Graphite, Sage, Clay, Ochre, Rose), light or dark or follow the phone.
  Supporters also get Olive and Sand.

## Install

1. Download the APK and open it on your phone. Allow installs from this source if Android asks.
2. Open Interlude and follow the setup. It walks you through each permission below.
3. In the **Apps** tab, create a group, add the apps you want to guard and set a daily limit.

Installing an update over an older version can switch Accessibility off once on some phones. Turn it back on
after updating.

## Permissions

| Permission | Why | Required |
|---|---|---|
| **Accessibility** | Tells Interlude which app is open. It is how the pause window and time tracking work. It does not read your screen. | Yes |
| **Display over other apps** | Lets the pause window appear on top of the app you opened. | Yes |
| **Notifications** | Deadline reminders with Mark done and Snooze buttons. | Recommended |
| **Alarms and reminders** (Android 12+) | Reminders fire on the exact minute. | Recommended |
| **Ignore battery optimization** | Stops Android from putting the blocker to sleep. | Recommended |
| Auto-start / background (Xiaomi, Oppo, Vivo, Huawei, Samsung) | Extra battery managers on those brands. Android can't check this for us. | Recommended |

On Android 13 and newer, if the Accessibility switch is greyed out, open **App info > three dots > Allow
restricted settings**, then try again.

You can withdraw consent any time in **Settings > Privacy > Withdraw consent**, or turn Interlude off in
Android's Accessibility settings.

## How the wait works

- **Wait** = base wait + a few seconds for each unfinished routine or important task. Optional tasks add
  nothing. The wait never goes above 10 minutes.
- **Come back quickly.** Pass the wait once. If you leave and return to the same group in less than your
  "Time check every" setting, there is no new pause.
- **Time checks.** While you are in a guarded app, Interlude pauses you again every N minutes
  (Settings > Time check every).
- **Over the limit.** Strict mode on: blocked until tomorrow. Off: your streak breaks and each extra open
  doubles the wait.

## Widgets

Long-press your home screen, choose **Widgets > Interlude**.

- **Tasks:** every unfinished task. Tap the circle to check one off. Tap + to open the app and add one.
- **Deadlines (Gantt chart):** one row per important task with a deadline.
  - The bar runs from when you added the task to its deadline.
  - The solid part is the time already used. The faded part is the time left.
  - The vertical line is now. The chart starts at midnight today.
  - Bars turn amber in the last hour and red when overdue.
  - Make the widget taller to see more rows, or wider to see more days. Extra tasks collapse into "+N more".
  - Tasks added before 1.5 have no start time, so they show a 1-day bar ending at their deadline.

Both widgets follow your light or dark setting and update whenever a task changes. Android also refreshes
them about every 30 minutes. Widgets use the phone's own font, and the Deadlines chart uses Inter, because
Android does not let widgets use a custom font.

## Fonts

Pick one in **Settings > Font**. All fonts are bundled inside the app, so nothing is downloaded.

| Font | Feel |
|---|---|
| Inter (default) | Clean and neutral |
| Nunito | Soft and rounded |
| Quicksand | Light and airy |
| Space Grotesk | Modern study desk |
| Lora | Bookish serif |
| Courier Prime | Typewriter notes |
| Patrick Hand | Handwritten margin notes |
| Caveat | Cursive notebook |

Handwriting fonts look a little smaller than Inter at the same size.

## Privacy

- Your tasks, groups, usage, streak and settings are stored only on your phone.
- Interlude has no internet permission, so it cannot send your data anywhere.
- Accessibility is used only to see which app is in front. It does not read the screen, what you type, or
  your messages and passwords.
- The full policy is inside the app (Settings > Privacy) and in `PRIVACY_POLICY.md`.

## Troubleshooting

- **Nothing happens when I open a guarded app.** Check that Accessibility shows Interlude as On, that the
  app is in a group (Apps tab), and that the Dashboard says "Guard on".
- **Interlude stopped.** Android sometimes switches Accessibility off. Interlude alerts you about every
  15 minutes (and repeats at most every 3 hours). Tap the alert to turn it back on. Android does not let any
  app do this by itself.
- **A widget looks wrong after an update.** Remove it and add it again.
- **To test quickly,** set a group's limit and "Time check every" to 5 minutes.

## Version history

**1.5** Font picker with 8 fonts. Deadlines widget is a Gantt chart and no longer gets stuck loading. Tasks now
record when they were added. The status notification returns if swiped away.

**1.4** New look: flat colours, muted accents, one typeface, plain-language text, and widgets that follow
light and dark mode.

**1.3** Calendar tab. Tasks and Deadlines home-screen widgets. Google Play tips for supporters.

**1.2** Keep-alive notification and a watchdog that alerts you if Accessibility is turned off. Time checks that
survive quick re-opens. Support Interlude with Supporter badge and two extra themes.

**1.1** Consent screen before Accessibility, in-app privacy policy, and Withdraw consent.

**1.0** First release.

## Building from source

1. Install Android Studio: https://developer.android.com/studio
2. Choose **File > Open** and pick the `Interlude` folder. Let Gradle sync finish. It may ask you to install
   Android SDK 34.
3. Turn on USB debugging on your phone and press **Run**. Or use **Build > Build APK(s)** and copy
   `app/build/outputs/apk/debug/app-debug.apk` to your phone.

Kotlin and Jetpack Compose, `minSdk 29`. Publishing to Google Play needs `compileSdk` and `targetSdk` set to
36. The full checklist is in `PLAY_STORE.md`.

**Project layout**

- `GuardService.kt`, `Guardian.kt`: detects apps, tracks time, launches the window, watches for Accessibility being switched off
- `FloatingActivity.kt`, `FloatingUi.kt`: the pause window
- `Store.kt`, `Data.kt`: all saved data
- `Reminders.kt`: deadline reminders and notifications
- `MainActivity.kt`, `Screens.kt`, `CalendarScreen.kt`, `PermissionsScreen.kt`, `Components.kt`: the app screens
- `Theme.kt`, `Fonts.kt`: colours, type and the font list (to add a font, put a `.ttf` in `res/font` and add one line to `FontChoices`)
- `TodoWidgetProvider.kt`, `TodoRemoteViewsService.kt`: the Tasks widget
- `CalendarWidgetProvider.kt`, `GanttRenderer.kt`: the Deadlines Gantt widget
- `WidgetTheme.kt`: widget colours
- `Support.kt`, `Billing.kt`, `Legal.kt`: Supporter options and the in-app policies

## Licenses

All bundled fonts are free under the SIL Open Font License 1.1. The license texts are in `INTER_LICENSE.txt`
and the `FONT_LICENSES` folder. Keep them with the project.
