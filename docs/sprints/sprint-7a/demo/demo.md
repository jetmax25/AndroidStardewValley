# Sprint 7a exit demo

**Result: PASS on all eleven steps of the sprint README's exit demo, on the emulator.** No app defect was found, so no fix ticket. Two step texts were reworded to match what the app (and iOS) does (steps 6 and 7, below); one observation is filed as BACKLOG 15.36.

One check needs a human on a device: whether the old app's screens are unchanged overall (D11, step 11). That judgement stays with BACKLOG 11.9.13. The agent checks the named parts only (the old Friendships grid and Checklists open and draw in the old app's own font after the new app's font was set to System).

## Run conditions

- Run 11 December 2026 on the emulator `Medium_Phone_API_35` (1080x2400, API 35), headless (`-no-window`), started with `-read-only -no-snapshot-save`: nothing the run wrote outlived it.
- Under the PROCESS emulator lock: `~/.asv-emulator.lock` taken before the build (its `pid` then the emulator's) and removed after the run; the emulator was stopped with `adb emu kill`.
- Window animations set to 0 for the run and back to 1 after it.
- Screenshots are halved to 540x1200.
- No purchase was made: the old app's Pro offer was closed with Back. No mail account was added to Gmail (step 6).

## Build

| APK | Source | Command |
|---|---|---|
| Debug | `origin/master` `e764b9e3` (#342, the sprint-7a close-out part 2, after every sprint-7a ticket) | `ANDROID_HOME=/Volumes/Poker_SSD/MacOffload/Library-Android/sdk JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home ./gradlew --no-daemon -Dorg.gradle.jvmargs=-Xmx4g -Pkotlin.daemon.jvmargs=-Xmx4g assembleDebug` (exit 0) |

Fresh install: `adb uninstall` first, then `adb install`, then "Try the new app" (`ShellActivity`, the debug launcher entry of that name) before the old screens ever loaded. It made the first farm, "Unnamed Farm", on Spring 1, Year 1 (`seed-0-today.png`).

## Commands

```sh
S=/Volumes/Poker_SSD/MacOffload/Library-Android/sdk
A=$S/platform-tools/adb
P=com.pickledgames.stardewvalleyguide.debug
mkdir ~/.asv-emulator.lock && echo $$ > ~/.asv-emulator.lock/pid                     # PROCESS lock
$S/emulator/emulator -avd Medium_Phone_API_35 -no-window -read-only -no-snapshot-save -no-audio -no-boot-anim &
$A uninstall $P; $A install app-debug.apk
$A shell am start -W -n $P/com.pickledgames.stardewvalleyguide.ui.shell.ShellActivity     # "Try the new app"
$A shell am force-stop $P                                                                   # restart (steps 2, 6, 10)
$A shell dumpsys activity activities | grep -B1 'dat=mailto'                                # step 6
$A exec-out run-as $P cat databases/STARDEW     > s.db                                      # step 10 (Room uses WAL)
$A exec-out run-as $P cat databases/STARDEW-wal > s.db-wal
$A exec-out run-as $P cat databases/STARDEW-shm > s.db-shm
$A exec-out run-as $P cat shared_prefs/PREFS.xml > PREFS.xml
$A shell am start -W -n $P/com.pickledgames.stardewvalleyguide.activities.SplashActivity  # old app (step 11)
$A emu kill; rm -r ~/.asv-emulator.lock
```

Input was sent with `adb shell input tap/text/keyevent/swipe`; screens were read with `uiautomator dump` (labels below are the dump's content descriptions or texts; a box's or switch's state is the dump's `checked`).

## Steps

| # | Step | What was seen | Result | Files |
|---|---|---|---|---|
| 1 | Explore hub | Rows Map, Ginger Island, Cave Guide, Calendar, Shops (section "Guides"), Pro, More (section "App"). Ginger Island: "Coming soon: Ginger Island is not in the new app yet."; Cave Guide: "Coming soon: Cave Guide is not in the new app yet."; Pro: "Coming soon: Pro is not in the new app yet." | Pass | `step1-explore-hub.png`, `step1-ginger-island-coming-soon.png`, `step1-cave-guide-coming-soon.png`, `step1-pro-coming-soon.png` |
| 2 | Calendar, Luau "Bring this" | Bar "Calendar" (subtitle "Unnamed Farm"); "Festivals, Next: Egg Festival · in 12 days"; plank "Upcoming 7 days" with "Spring 5 · Friday, Blacksmith closed, Traveling Cart, Krobus's special"; plank "Spring · Year 1". **Next season** → "Summer · Year 1"; day 11 → sheet "Summer 11 · Thursday" lists "Luau, The Beach" → bar "Luau", plank "Bring this", row "For the potluck soup, …" ticked (`checked=true`); Back, Luau again → still ticked; cold restart (`LaunchState: COLD`) → Festivals → Luau → still ticked | Pass | `step2-calendar-spring.png`, `step2-day-sheet-summer-11.png`, `step2-luau-page.png`, `step2-luau-ticked.png`, `step2-festivals-list.png`, `step2-luau-ticked-after-restart.png` |
| 3 | Calendar to-do mark | Farm → Notes & To-dos → Add to-do `Demo errand`, Due date on, Spring, Day 3, Year 1 → Save → "Demo errand, Due Spring 3, year 1". Calendar day 3 reads "…; To-do: Demo errand" and draws the to-do mark; its sheet lists "To-do: Demo errand". Ticked in Notes & To-dos (moves to "Completed") → day 3 reads "Spring 3, Wednesday: Ice Cream Stand closed; Pierre's General Store closed", no mark | Pass | `step3-add-todo-day3.png`, `step3-todo-saved.png`, `step3-calendar-day3-mark.png`, `step3-day3-sheet.png`, `step3-todos-before-tick.png`, `step3-todo-ticked.png`, `step3-calendar-day3-no-mark.png` |
| 4 | Today and search | Farm Settings Day 13 → Today "Spring 13, Year 1 · Saturday", section "Festivals" row "Egg Festival" → "Egg Festival" page, Today tab selected. Villagers tab search `luau` → "Luau, Summer 11, Festival" → "Luau" page, Villagers tab selected. Search `blacksmith` → "Blacksmith, Clint · Pelican Town, Shop" → "Blacksmith" page "Run by Clint, Pelican Town", "Hours: 9:00 AM to 4:00 PM", stock "Copper Ore, Year 1, 75g" … | Pass | `step4-farm-settings-spring13.png`, `step4-today-egg-festival.png`, `step4-search-luau.png`, `step4-search-luau-page-villagers-tab.png`, `step4-search-blacksmith.png`, `step4-search-blacksmith-clint-stock.png` |
| 5 | Shops | Day back to 1 → Shops: "Monday, Spring 1", "Time: 9:00 AM", "Pierre's General Store, Pierre · Pelican Town · Open until 5:00 PM" → page "Pierre's General Store", "Hours: 9:00 AM to 5:00 PM", "Items": "Grass Starter, 100g" …. Time stepped to "Time: 6:00 PM" → Pierre's "Closed at 5:00 PM". Day 13 → Shops "Saturday, Spring 13": Pierre's "Closed for the Egg Festival" (at 6:00 PM, and again with the time stepped back to 9:00 AM; the "Time: 9:00 AM" there is read from the screen dump, the header having scrolled out of `step5-shops-spring13-9am-pierre-festival.png`) | Pass | `step5-farm-settings-spring1.png`, `step5-shops-spring1-9am.png`, `step5-shops-pierre-open.png`, `step5-pierre-page.png`, `step5-shops-6pm-time.png`, `step5-shops-6pm-pierre-closed.png`, `step5-farm-settings-spring13.png`, `step5-shops-spring13-9am-pierre-festival.png` |
| 6 | More | Sections "Contact the Developer", "Sound", "Text", "About"; About: "Version, 6.1.2 (614)" and the Stardew Valley Wiki attribution and licence rows (no pack attribution on device: the only pack is a hidden fixture; ASV-518's `more_attributions_light` golden is the evidence). **System font** → every row redrew in the system font at once. **Sound effects** off → leave More and return → still off (`step6-sound-off.png` and `step6-sound-off-after-return.png` are identical, so "leave and return" rests on the screen dump: Back to the hub, More again, the switch `checked=false`). Cold restart → System font ticked, Sound effects off. **Send Feedback** opened Gmail's compose activity (`ComposeActivityGmailExternal`); the emulator's Gmail has no account, so it stops at its welcome and "Please add at least one email address." and the recipient field cannot be shown. The intent it got: `SENDTO dat=mailto:pickledgamesinc@gmail.com?subject=Stardew%20Guide%20Feedback&body=…`, the address once, and the app sets no `EXTRA_EMAIL` (`feedback/FeedbackComposer.kt:81-105`) | Pass (recipient read from the intent) | `step6-more-pixel-font.png`, `step6-more-system-font.png`, `step6-sound-off.png`, `step6-sound-off-after-return.png`, `step6-more-after-restart.png`, `step6-send-feedback.png`, `step6-gmail-take-me.png`, `step6-feedback-intent.txt` |
| 7 | Map | Explore → Map → **Both**, **Time** → **1:00 PM**: the villager pins redrew (e.g. 9:00 AM "Abigail, Caroline, Pierre" → 1:00 PM "Abigail, Pam" and "Caroline, Pierre, Shane"; full diff committed); the forage pins stayed, as they follow the season, not the time (iOS `MapFeatureViewController.pinModels`). Villagers → Abigail → **Show on map (9:00 AM)** → Map zoomed on the "Abigail, Caroline, Pierre" pin, layer "Villagers" selected. Grape item page → **Show on map** → Map zoomed on Grape's first pin by id, `forage:backwoods:grape` (the Backwoods), layer "Forage" selected; it is spring on the farm, so Grape's out-of-season pin is drawn under the in-season "Leek, Wild Horseradish" pin at the same place, as iOS inserts it first (BACKLOG 15.36) | Pass | `step7-map-open.png`, `step7-map-both-9am.png`, `step7-time-menu.png`, `step7-map-both-1pm.png`, `step7-map-pins-9am-vs-1pm.diff`, `step7-abigail-page.png`, `step7-abigail-on-map.png`, `step7-grape-page.png`, `step7-grape-show-on-map-button.png`, `step7-grape-on-map.png` |
| 8 | Co-op | Farm Settings → **Add Player** `Sam` → "Sam, farmhand". Calendar's bar: "Shared. Every player on this farm shares this progress"; no player switcher | Pass | `step8-add-player-sam.png`, `step8-farm-settings-sam.png`, `step8-calendar-shared-badge.png` |
| 9 | Backlog | Farms → **Add New Farm** ("New Farm") → **Cancel** tapped twice in one `adb shell` command → the Farms list ("Your Farms", "Unnamed Farm, Standard Farm · Current"), not the Farm hub (ASV-543). Window, transition and animator scales were 0. The end screen cannot tell one pop from two taps landing as one, so the real proof is ASV-543's `FarmsScreenTest.aDoubleTapOnCancel_popsOnce`. Crops → "Fruit trees" → "Cherry Tree" → item page "Cherry" with **Crops details** → page "Cherry Tree" ("Fruits in Spring, 28 days to mature, Sapling: 3400g") (ASV-540) | Pass | `step9-add-new-farm.png`, `step9-cancel-twice-farms-list.png`, `step9-crops-fruit-trees.png`, `step9-cherry-item-page.png`, `step9-cherry-tree-page.png` |
| 10 | Persisted | Cold restart: every write above was still shown (Luau tick, to-do ticked, Spring 13, Sam, System font, Sound off). `sqlite3` on the copied database (with `-wal`, `-shm`): `festivalBring` `luau.1.luauSoup` completed 1; `todo` row `{"dueDay":2,"repeat":"none","title":"Demo errand"}` completed 1 and the `todo` `index`; `coopPlayer` Sam. `PREFS.xml`: `<boolean name="muted" value="true" />`, `<string name="fontStyle">system</string>`. Names as sprint-7a LANES "Persisted names" (`festivalBring`, `muted`, `fontStyle`) and sprint-6a LANES:167-168 (`todo`) | Pass | `step10-after-restart.png`, `step10-db.txt` |
| 11 | Old app (D11) | Old app (`SplashActivity`): its Pro offer closed with Back; the Friendships grid and Checklists ("Community Center", "Unnamed Farm") draw as before, in the old app's own fonts (the new app's System font choice does not reach them) | Pass (named checks; whole-screen judgement BACKLOG 11.9.13) | `step11-old-app-friendships.png`, `step11-old-app-checklists.png` |

## Step text fixed in the sprint README

- Step 6: "or the "Email Not Available" dialog on an emulator with no mail app" now also covers an emulator whose Gmail has no account (the recipient is read from the intent with `dumpsys`).
- Step 7: "villager and forage pins redraw" now reads "the villager pins redraw (the forage pins follow the season, not the time)": the time picker moves villagers only, on Android and on iOS.
