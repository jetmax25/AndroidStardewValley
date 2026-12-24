# Sprint 8 exit demo

**Result: all ten steps of the sprint README's exit demo passed on the emulator. No crash or ANR of the app was seen in the logs that survive.** The run took two emulator sessions: the emulator process itself segfaulted at 01:19 with the host's load average near 600, between the step 7 reminder arriving and it being tapped. Steps 1–6, 8, 9 and the extra checks ran in the first session; step 7's tap (on a reminder set up again) and step 10 ran in the second. The first session's logcat was lost with it.

**Not seen:** no consent form, no interstitial and no review prompt appeared. Sound was checked from the system's player events, not heard. Nothing ran on a physical device.

## Run conditions

- Run 24 December 2026, 00:41–02:00 (device clock), on the emulator `Medium_Phone_API_35` (1080x2400, API 35), headless, started with `-no-window -no-snapshot-save -read-only -no-boot-anim`, with audio (no `-no-audio`). The AVD was not wiped; nothing written in a session was kept.
- Under the PROCESS emulator lock `~/.asv-emulator.lock`, removed after the run. The emulator was stopped with `adb emu kill`. Every command went to `emulator-5554`.
- Window, transition and animator scales set to 0 for the run and restored (1, unset, 1).
- The host was heavily loaded by other work (`uptime` load average 175 before the start, about 600 at 01:21, 20–130 otherwise).
- Something outside this run restarted the shared adb server many times. Some taps and screenshots were lost and repeated. From 01:34 the run used its own adb server on port 5038.
- The device clock was not changed. The reminder time was set with the app's **+** button.
- Screenshots are halved to 540x1200 (landscape 1200x540).
- No purchase was made through Google Play: "Purchase" is the debug fake ("Price $0.00 (test)"). The old app's offer screen ("Go Pro $3.49") was closed with Back.

## Build

| APK | Source | Command |
|---|---|---|
| Debug | `1ad5115c` (`parity/sprint-8-close` = `master`, ASV-607 #410); only `docs/` differed in the worktree | `./gradlew --no-daemon -Dorg.gradle.jvmargs=-Xmx6g -Pkotlin.compiler.execution.strategy=in-process assembleDebug` (started before this run) |

Fresh install: `adb uninstall` of `com.pickledgames.stardewvalleyguide.debug`, then `adb install`, then `ShellActivity` ("Try the new app") before the old screens loaded. It made "Unnamed Farm" on Spring 1, Year 1.

Input was sent with `adb shell input`; screens were read with `uiautomator dump` (quoted text is the dump's text or content description).

## Steps

| # | Step | Expected (README) | Seen | Result | Files |
|---|---|---|---|---|---|
| 1 | Pro page | "Stardew Guide Pro", the test price, **Purchase**, **Restore** | "Stardew Guide Pro", five benefit lines, "Price $0.00 (test)", Purchase, Restore, "Already bought Ad-Free? …". The same page is in the step 3 "before" shot (the step 1 screenshot itself was lost to an adb restart) | Pass | `step1-explore.png`, `step3-pro-before.png` |
| 2 | Pro off, Spring 7 | Goal Planner, Season Plan, Farm Layout locked; Crop Planner root opens; Birthdays widget filled, Locator and Perfection "Unlock Pro to see this widget." | As expected. Each lock reads "Unlock Pro. Opens the Pro page". Birthdays widget: "Spring 7, Year 1", "Lewis", "Loves Prismatic Shard". All three widgets were dragged from the launcher's picker onto the home screen | Pass | `step2-farm-date-spring-7.png`, `step2-farm-hub-planning.png`, `step2-crops.png`, `step2-widget-picker.png`, `step2-today-spring-7.png`, `step2-goal-planner-locked.png`, `step2-season-plan-locked.png`, `step2-farm-layout-locked.png`, `step2-crop-planner-root.png`, `step2-widget-picker-all.png`, `step2-widget-birthdays.png`, `step2-widget-locator-locked.png`, `step2-widget-perfection-locked.png` |
| 3 | Purchase | "You have Pro. Thanks for supporting the guide."; banner gone; locked widgets fill in | Dialog "Thank You" with that text; the test banner shown before was gone from the Pro page and Today; Locator filled with four villagers and "at 9:00 AM (set in Today) · Sunny-day schedule"; Perfection "0%" | Pass | `step0-today-banner.png`, `step3-pro-before.png`, `step3-purchased.png`, `step3-pro-page-after.png`, `step3-today-no-banner.png`, `step3-widget-locator-filled.png`, `step3-widget-perfection-filled.png`, `step3-widget-birthdays-pro.png` |
| 4 | Goal Planner | Planks appear; Today "Goal: today"; a tick there removes the row from the plan | "Community Center" → Plan it → "Spring, Year 1" rows; Today "Goal: today" with "41 more"; ticking Earth Crystal removed it from Today ("40 more") and from the plan | Pass | `step4-goal-planner.png`, `step4-planks.png`, `step4-today-goal.png`, `step4-today-after-tick.png`, `step4-planner-after-tick.png` |
| 5 | Season Plan | Parsnip, 10 → "Added 1 planting to My plantings." | "10 Parsnip · Planted Spring 7 · 1 harvest: Spring 11 · seed 200g · profit 150g"; then that message | Pass | `step5-season-plan.png`, `step5-add-planting.png`, `step5-planting-added.png`, `step5-committed.png` |
| 6 | Farm Layout | "24 tiles watered, 0 protected" | Iridium Sprinkler on a 15×15 grid: that text | Pass | `step6-layout-empty.png`, `step6-sprinkler-placed.png` |
| 7 | Reminder | Allow; time a quarter hour ahead; birthday reminder within 15 minutes; tap opens Today | Permission prompt, Allow. Session 1: set 01:15, posted 01:17:41 (with Queen of Sauce and Traveling Cart; read during the run, no file kept). Session 2: set 01:45, posted 01:50:24; "Birthday / Tomorrow: Lewis's birthday — loves Prismatic Shard". Tapped with the app left on the Farm tab: Today opened (Spring 6) | Pass | `step7-more.png`, `step7-pro-settings.png`, `step7-date-spring-6.png`, `step7-permission-prompt.png`, `step7-reminders-on.png`, `step7-reminder-time.png`, `step7-notification-shade.png`, `step7-notification-expanded.png`, `step7-tapped-today.png` |
| 8 | Perfection widget tap | Opens Perfection | App left on Explore; tapping the widget opened "Perfection, Unnamed Farm" on the Checklists tab | Pass | `step8-perfection-from-widget.png` |
| 9 | Sound | A tick plays; muted it is silent | Sound effects on: a new SoundPool `event:started` for each tick and untick. Sound effects off: none. Ringer silent: none | Pass | `step9-museum.png`, `step9-sound-off-setting.png`, `step9-dumpsys-audio.txt` |
| 10 | Backup and restore | Farm date and reminder settings back; Pro not restored | `bmgr transport com.android.localtransport/.LocalTransport`, `bmgr backupnow`: Success. Uninstall, install: restored at install. Today "Spring 6, Year 1" (the shot was taken while its rows still loaded); Pro page offers Purchase; `PREFS.xml` has the `reminders.*` keys and no `is_pro`; after buying again (debug fake) Reminders is on at 1:45 AM with all five kinds on | Pass | `step10-today-after-restore.png`, `step10-pro-not-restored.png`, `step10-prefs-after-restore.txt`, `step10-pro-settings-after-restore.png`, `step10-reminders-after-restore.png` |

## Extra checks

| Check | Seen | Result | Files |
|---|---|---|---|
| Widgets resized | Birthdays 2→3 cells wide, Perfection 2→4 wide, Locator 4→3 wide (its height did not shrink: the default is also its minimum). No clipped text seen; the Locator note wraps to two lines when narrow | Pass | `extra-widget-birthdays-resized.png`, `extra-widget-perfection-resized.png`, `extra-widget-locator-resized.png` |
| Widget taps | Filled Birthdays and Locator → Today; Perfection → Perfection (step 8); locked Locator (fresh install, Pro off) → Pro page. Locked Perfection was not tapped | Pass (those taps) | `extra-widget-birthdays-tap.png`, `extra-widget-locator-tap.png`, `extra-widget-locator-locked-fresh.png`, `extra-widget-locked-tap.png` |
| Rotate a detail page | Emerald → landscape → portrait: the same page, same process | Pass | `extra-detail-portrait.png`, `extra-detail-landscape.png`, `extra-detail-rotated-back.png` |
| Old screens (`SplashActivity`) | Friendships grid, Community Center checklists and Crops list draw. Not compared with an earlier build | Pass (draws) | `extra-old-app-first.png`, `extra-old-app-checklists.png`, `extra-old-app-crops.png` |

## Ads and consent

- With Pro off a banner with a "Test Ad" tag showed on Today, Explore, the Pro page, Farm screens and the locked Pro settings. Nothing was tapped on it.
- After Pro it was gone.
- No consent form appeared, so the form, its private choice and its rotation were not checked.

## Crashes and ANRs

- No crash or ANR of this package in the second session's logcat (crash, events and main buffers), dropbox or `exit-info`.
- First session: the app kept one process (pid 7066) from 00:50 or earlier to 01:02; its logcat was lost when the emulator died, so it was not scanned.
- The emulator itself (`qemu-system-aarch64-headless`) crashed at 01:19 with `SIGSEGV`, after "detected a hanging thread" errors.

## Other observations

- After the restore, Reminders reads on but the notification permission is not restored: Pro settings shows "Notifications are off: allow them in Settings". The app did not ask again on the screens visited. This matches iOS, where only turning Reminders on asks (`AppShellCoordinator.swift`, `setRemindersEnabled`: "Only this asks: a refresh never does").
- After the restore, with Pro off, no reminder alarm was scheduled; buying again scheduled one.
- The Villager Locator widget at 4×3 lists four villagers and leaves more than half its height empty. Not compared with iOS.
