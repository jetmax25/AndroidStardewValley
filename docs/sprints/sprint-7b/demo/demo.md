# Sprint 7b exit demo

**Result: all ten steps of the sprint README's exit demo passed on the emulator, as did the extra Forge scroll check, with one ANR in the app.** The first restart of step 9 ANRed ("failed to complete startup"); the host's one-minute load average read 235 about two minutes later. The restart was retried once the load was about 35; it started in 8.7 s and step 9 passed. See "Crashes and ANRs".

**Step 10 checked only two old screens:** the Friendships grid and the Community Center checklists open and draw. No other old screen was opened, none was compared with an earlier build, and whether the old app is unchanged overall (D11) was not judged.

The "Expected" column quotes the README as it read during the run; steps 6 and 7 were reworded there afterwards.

## Run conditions

- Run 22 December 2026 (device clock) on the emulator `Medium_Phone_API_35` (1080x2400, API 35), headless (`-no-window`), started with `-no-snapshot-save -no-audio -no-boot-anim` (it loaded the AVD's `default_boot` snapshot). The AVD was not wiped.
- Under the PROCESS emulator lock `~/.asv-emulator.lock`, removed after the run. The emulator was stopped with `adb emu kill`. No other emulator or device was attached; every command named `-s emulator-5554`.
- Window, transition and animator scales set to 0 for the run and back to 1 after it.
- The host was heavily loaded by other work (`uptime` load average 235 at 22:22, 35 to 65 later), and the adb server was restarted by something outside this run several times. One tap in step 4 was lost that way and sent again.
- Screenshots are halved to 540x1200.
- No purchase was made: the old app's Pro offer was closed with Back.
- No state was written to the database except through the UI.

## Build

| APK | Source | Command |
|---|---|---|
| Debug | `65691643` (`origin/master`, #374, ASV-579) | `ANDROID_HOME=/Volumes/Poker_SSD/MacOffload/Library-Android/sdk JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home ./gradlew --no-daemon -Dorg.gradle.jvmargs=-Xmx4g -Pkotlin.daemon.jvmargs=-Xmx4g assembleDebug` (exit 0) |

Fresh install: `adb uninstall` of `com.pickledgames.stardewvalleyguide.debug`, then `adb install`, then `ShellActivity` ("Try the new app") before the old screens ever loaded. It made "Unnamed Farm" on Spring 1, Year 1.

Input was sent with `adb shell input tap/text/keyevent/swipe`; screens were read with `uiautomator dump` (quoted text is the dump's text or content description; a box's state is the dump's `checked`). "Restart" is `am force-stop` then `am start`. Database copies are `databases/STARDEW`, `-wal` and `-shm` read with `run-as`.

## Steps

| # | Step | Expected (README) | Seen | Result | Files |
|---|---|---|---|---|---|
| 1 | Cave Guide | Bar "Cave Guide"; rows "The Mines", "Skull Cavern", "Volcano Dungeon", "Forge", "Secret areas" | The same bar and five rows | Pass | `step1-cave-guide.png` |
| 2 | The Mines | Stone Golem "Not reached yet" before; Floor 35 and **+** twice → "Deepest floor reached: 37", "37 / 120", "Next elevator: floor 40 — 3 floors to go", "Floor 36" … "Floor 40", "New area ahead: Frozen from floor 40"; Stone Golem then not "Not reached yet", Metal Head still is | Every text as expected; rows 36 and 37 also read "Reached". Stone Golem lost "Not reached yet"; Metal Head kept it | Pass | `step2-stone-golem-not-reached.png`, `step2-mines-home-37.png`, `step2-mines-next-floors.png`, `step2-mines-floor-40.png`, `step2-stone-golem-reached.png`, `step2-metal-head-not-reached.png` |
| 3 | Monster page → floor | Shadow Brute's "The Mines · Floors 81–119" → "Floor browser" with "Floor 81" expanded; "Elsewhere" has no chevron and does nothing; Serpent's Skull Cavern row the same | As expected. Shadow Brute also has a "The Mines · Floors 81–119 · Dangerous" row with a chevron (not tapped) | Pass | `step3-shadow-brute.png`, `step3-floor-browser-81.png`, `step3-shadow-brute-elsewhere-tapped.png`, `step3-serpent.png`, `step3-serpent-row-tapped.png` |
| 4 | Skull Cavern | Ordinary luck, Staircase 10, Bomb 6 → "Estimate: Floor 14", "Pack at least 2 servings of food for this depth", three Qi rows "Short"; Lucky day → "Estimate: Floor 16"; Next day → "Ordinary luck", counts stay | As expected | Pass | `step4-kit-ordinary-14.png`, `step4-estimate-14.png`, `step4-qi-short.png`, `step4-lucky-16.png`, `step4-after-next-day.png` |
| 5 | Volcano, Forge, secret areas | Floor 5 and one secret area still ticked after restart; **Pickaxe** narrows the list; the pill is still chosen after leaving | Floor 5 and Quarry Mine ticked after restart. Pickaxe left "Efficient", "Powerful", "Swift", each listing Pickaxe under "For:"; still chosen after Back and reopening | Pass | `step5-volcano-floor5-ticked.png`, `step5-secret-area-ticked.png`, `step5-volcano-after-restart.png`, `step5-secret-after-restart.png`, `step5-forge-pickaxe.png`, `step5-forge-pickaxe-after-return.png` |
| 6 | Ginger Island | "Found 0 of 130 walnuts", "Qi's Walnut Room: 0 / 100"; tick "Golden Coconut" → "Found 1 of 130 walnuts"; Trader picker "Banana Pudding recipe", "Give 30 Bone Fragment · 1 trade"; row "Give 30 Bone Fragment · Get 1" | As expected. The Golden Coconut walnut is the row "Clint can crack something golden for you." with a "Golden Coconut" item button (saved id `golden-coconut`) | Pass | `step6-ginger-island-zero.png`, `step6-golden-coconut-ticked.png`, `step6-found-1.png`, `step6-island-trader.png`, `step6-island-trader-row.png` |
| 7 | Perfection | Golden Walnuts "1 / 130" with its percent; tapping opens Ginger Island on the Checklists tab | "Golden Walnuts found", "1 / 130 · 0%"; Ginger Island opened with Checklists selected | Pass | `step7-perfection-walnuts.png`, `step7-ginger-island-from-perfection.png` |
| 8 | Co-op | Island root shows the switcher, Cave Guide root the Shared badge; Sam's Journal Scraps shows the farm line and no switcher; scrap 1 ticked by Sam is unticked for the host; the walnut shows for both | As expected ("Journal Scraps, Unnamed Farm", no switcher) | Pass | `step8-farm-settings-sam.png`, `step8-ginger-island-switcher.png`, `step8-cave-guide-shared-badge.png`, `step8-ginger-island-sam.png`, `step8-journal-scraps-sam-before.png`, `step8-journal-scraps-sam-ticked.png`, `step8-ginger-island-host.png`, `step8-journal-scraps-host.png` |
| 9 | Persisted | Every write persists; the rows have LANES "Persisted names"; after Next day only the `minesPrep` item row and the `skullLuck` row are gone | First restart: ANR, app killed. Second cold start: Mines 37, Volcano floor 5, Quarry Mine, Forge pill, walnut, Sam and Sam's scrap, Skull kit all shown. Rows: `mines` `deepestFloor` 37, `skullCavern` `skull.lastKit`, `volcano` `volcano-5`, `caveAreas` `quarry-mine`, `walnuts` `golden-coconut`, `journalScraps` `scrap-1` (Sam's player id), `minesPrep` `item.(O)235` (Autumn's Bounty), `skullLuck` `luck.good`, `coopPlayer` Sam. After Next day the `minesPrep` and `skullLuck` rows are gone; every other row in the two outputs is unchanged | Pass, with the ANR | `step9-today-after-restart.png`, `step9-mines-after-restart.png`, `step9-volcano-after-restart.png`, `step9-forge-after-restart.png`, `step9-journal-scraps-sam-after-restart.png`, `step9-skull-after-restart.png`, `step9-prep-food-ticked.png`, `step9-skull-lucky.png`, `step9-today-next-day.png`, `step9-db-before-next-day.txt`, `step9-db-after-next-day.txt`, `step9-anr.txt` |
| 10 | Old app (D11) | Old app screens unchanged | `SplashActivity`: Pro offer closed with Back; Friendships grid and Community Center checklists draw in the old app's style | Pass (named checks only) | `step10-old-app-friendships.png`, `step10-old-app-checklists.png` |
| Extra | Forge keeps its scroll position (not a README step) | Search `a`, scroll, open an item from a row, Back → the same rows at the top | With the **All** pill: scrolled to "Haymaker", "Vampiric", "+1-3 Crit. Chance", "+1-5 Attack"; Vampiric's "Prismatic Shard ×1" → item page; Back → the screen dump is identical to the one before | Pass | `step-extra-forge-before-item.png`, `step-extra-forge-item.png`, `step-extra-forge-after-back.png` |

## Crashes and ANRs

- **One ANR in the app**, 22:20:40, the first restart of step 9: "failed to complete startup". The main thread was running (not blocked) in `Fresco.initialize`, called from `StardewApp.onCreate` (`StardewApp.kt:31`). The app process held 94% CPU, the emulator's CPU pressure was 59%, the host's one-minute load average read 235 about two minutes later, and `com.google.android.settings.intelligence` had an ANR with the same reason at 22:19. The likely cause is the loaded machine, but a slow startup on a real slow device was not ruled out. The retry, a cold start at a load average near 35, took 8.7 s. Trace: `step9-anr.txt` (header and main thread only; the other figures here were read during the run and are not in a committed file). BACKLOG 16.1.10.
- No crash of this package (the logcat crash buffer has only an emulator Bluetooth process abort).

## Differences from iOS noticed (not demo steps)

- A Mines floor row's item with no art (floor 40's treasure, "Slingshot") draws as an empty gap, though the dump reads "Treasure: Slingshot". iOS `MinesItemIconButton` draws a card-background square there (`Packages/CaveGuideFeature/Sources/CaveGuideFeature/MinesViews.swift` at `034ccf35`); Android's `ui/caveguide/MinesFloorRow.kt` says it draws nothing. BACKLOG 16.1.8.

## Other observations

- In the dumps, unticked Journal Scraps and walnut rows read `checkable="false"`, while unticked Volcano and secret-area rows read `checkable="true"`. Cause, read from the code after the run: the walnut and scrap rows set `selected` only when ticked (as iOS), and `CaveAreaRow` sets it either way (`selected = isChecked`). All state "Done" / "Not done". TalkBack's speech was not checked. BACKLOG 16.1.9.
