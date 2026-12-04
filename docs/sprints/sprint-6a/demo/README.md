# Sprint 6a exit demo

**Result: PASS on all nine steps of the sprint README's exit demo, on the emulator.** No blocking defect was found.

One check needs a human on a device: whether the old app's screens are unchanged overall (D11, step 9). That judgement is handed to BACKLOG 11.9.13. Agents check the named parts only (the sign headers, the shared farm).

## Run conditions

- Run 4 December 2026 on the emulator `Medium_Phone_API_35` (1080x2400, API 35).
- Under the PROCESS emulator lock: `~/.asv-emulator.lock` was taken before the run and released after it, and the emulator was stopped.
- Screenshots are halved to 540x1200.
- The farm was seeded only through the app's own UI.
- No purchase was made, and no mail was sent: the Report composer was closed.
- A headless Robolectric pass of the same steps also ran (571 tests, 0 failures; see the sprint README).

## Build

| APK | Source | Command |
|---|---|---|
| Debug | `origin/master` `4a8b4969` (ASV-424, #251, the last sprint-6a merge) | `ANDROID_HOME=$HOME/Library/Android/sdk JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home ./gradlew -Dorg.gradle.jvmargs=-Xmx4g -Pkotlin.daemon.jvmargs=-Xmx4g assembleDebug` (exit 0) |

Fresh install: `adb uninstall` first, then `adb install`.

## Commands

```sh
A=$HOME/Library/Android/sdk/platform-tools/adb
P=com.pickledgames.stardewvalleyguide.debug
$A uninstall $P; $A install app/build/outputs/apk/debug/app-debug.apk
$A shell am start -W -n $P/com.pickledgames.stardewvalleyguide.ui.shell.ShellActivity       # "Try the new app"
$A shell am force-stop $P                                                                     # restart (step 8)
$A shell am start -W -n $P/com.pickledgames.stardewvalleyguide.activities.SplashActivity    # old app (step 9)
# Report button: the composer intent's subject
$A shell "dumpsys activity activities | grep -o 'subject=[^&]*'"
# database read-back (Room uses WAL: copy -wal and -shm too, sqlite3 replays them)
$A exec-out run-as $P cat databases/STARDEW     > s.db
$A exec-out run-as $P cat databases/STARDEW-wal > s.db-wal
$A exec-out run-as $P cat databases/STARDEW-shm > s.db-shm
sqlite3 s.db "select id,name,farmType,day,season,year,route,remixedBundles,playerCount from Farm"
sqlite3 s.db "select farmId,domain,entityId,completed,ifnull(intValue,''),ifnull(textValue,''),'\"'||playerId||'\"' from tracker_progress where domain in ('coopPlayer','plantings','professionToggles','todo','note','friendshipHearts','skillLevel') order by farmId,domain,entityId"
```

How the screens were driven:
- Input was sent with `adb shell input tap/text/keyevent/swipe`, typing one character at a time; the machine's load average was about 450.
- Screens were read with `uiautomator dump`. The labels quoted below are the dump's content descriptions or texts.
- Window animations were set to 0 for the run and back to 1 after it.

## Seed

A fresh install opened "Try the new app" first. Today showed "Today, Unnamed Farm" and "Spring 1, Year 1 · Monday" (`seed-0-today-first-farm.png`).

## Sprint README exit demo

| # | Step | Result | Evidence |
|---|---|---|---|
| 1 | Farm → Farms; **Add New Farm** `Demo`, Forest → **Submit**; tap it → **Switch to This Farm**; the hub's Farm Settings subtitle | **Pass.** Before: "Unnamed Farm, Standard Farm · Current". After Submit: "Demo Farm, Forest Farm". After the switch: "Demo Farm, Forest Farm · Current". The hub row reads "Farm Settings, Demo Farm". | `step1-farm-hub-demo-farm.png` |
| 2 | Farm Settings: Day 5, Summer, Year 2; Route Joja; Remixed on; no Content Packs plank; Community Center shows the Joja list | **Pass.** "Day 5", "Season: Summer", "Year 2", "Route: Joja", Remixed Bundles on. No Content Packs plank. Community Center shows "Gold still needed, 140,000g" and "JojaMart Membership, 5,000g", and so on. | `step2-farm-settings.png`, `step2-3-community-center-joja-shared.png` |
| 3 | **Add Player** `Sam`; Friendship switcher → Sam; Abigail 4 hearts; host reads 0; Community Center "Shared", no switcher | **Pass.** After Add, the Players stepper is gone and the Co-op plank lists "Host" and "Sam, farmhand". The Friendship bar has "Player. Chooses whose progress this screen shows". Viewing Sam, Abigail's page (no switcher on the pushed page) goes to "4 of 10 hearts", and the list reads "Abigail, 4 of 10 hearts…". After choosing Host: "Abigail, Hearts not set…". The Community Center bar has "Shared. Every player on this farm shares this progress" and no switcher. | `step3-*.png` |
| 4 | Perfection with Sam viewed and Sam at Farming 10 | **Pass.** With Sam viewed: Skills → Farming + ×10, then "Farmer level 5". Perfection, Sam viewed: "Farmer Level, 5% of Perfection, 5 / 25". After choosing Host: still "5 / 25" (the highest player). | `step4-*.png` |
| 5 | Crops (opened from the Today tab's "Crops, 21" in-season row) "Summer"; Blueberry → item page → **Crops details** → **Harvest calculator** → Speed-Gro; **Add planting**; **My plantings**; step the day; Today lists crops ready | **Pass.** The season pill Summer is selected. Blueberry's crop page has the Report button. In the calculator, Speed-Gro moves Harvest 1 from Summer 18 to Summer 16, and the 3 harvests become 4. Artisan turned on. "Added 1 Blueberry, planted Summer 5, year 2"; My plantings: "Blueberry ×1, Ready in 11 days". Farm Settings Day 16, then Today's "Crops ready": "Blueberry, Ready to harvest · 1 planted" (at the end of Today, below Where is everyone). | `step5-*.png` |
| 6 | Notes & To-dos: **Add to-do** `Buy seeds`, due today, Every week; on Today it shows and ticks; Parsnip item page, a bundle page and a quest page each add a to-do | **Pass.** The list shows "Buy seeds, Due Summer 16, year 2 · Every week" under "Today". Today's "To-dos": "Buy seeds, Due today"; the tick removes it from Today. A note "Sam likes melons" was added too. Parsnip, Spring Crops Bundle and Robin's Lost Axe each show "Added". | `step6-*.png` |
| 7 | Parsnip's item page → **Crops details** → crop page with **Report** ("Crop: Parsnip") | **Pass.** The crop page bar reads "Parsnip" with "Report incorrect info". The composer intent's subject is `Stardew Guide: Incorrect info — Crop: Parsnip` (Gmail opened; closed without sending). | `step7-parsnip-crop-page-report.png` |
| 8 | Restart; every write persisted; `sqlite3` lists the rows of steps 1–6 with LANES "Persisted names" domains and ids | **Pass.** `am force-stop`, then a cold start (pid 10166 became 12731, `LaunchState: COLD`). Today reads "Today, Demo Farm", "Summer 16, Year 2". Notes & To-dos lists "Notes, 1 note", Parsnip, Spring Crops Bundle, Robin's Lost Axe and "Buy seeds" (ticked). The database rows are below. | `step8-after-restart-notes-todos.png`, `final-db.txt` |
| 9 | Old app unchanged (D11); the old Crops and Edit Farms screens show their sign headers (ASV-451); the Edit Farms "Go Pro" sign | **Pass for the named checks.** Old app: the Pro offer was dismissed with Back, then the Friendships grid. Checklists shows the current farm "Demo Farm" (shared `SELECTED_FARM_ID`). Crops → Amaranth: the signs "Information" and "Stages" draw. Edit Farms: the sign "Your Farms", both farms, and the bottom sign "Go Pro to track multiple farms. Never see ads again!". **The whole-screen D11 judgement needs a human** (BACKLOG 11.9.13). | `step9-*.png` |

## Final database (`final-db.txt`, after the restart)

```
== Farm (id|name|farmType|day|season|year|route|remixedBundles|playerCount)
1|Unnamed|Standard|1|spring|1|communityCenter|0|1
2|Demo|Forest|16|summer|2|joja|1|2
== tracker_progress, sprint-6a domains (farmId|domain|entityId|completed|intValue|textValue|playerId)
2|coopPlayer|player-1361B7D9-…|0||{"isHost":false,"name":"Sam"}|""
2|friendshipHearts|Abigail|0|4||"player-1361B7D9-…"
2|note|CCD19E25-…|0||{"created":"2026-12-04T15:42:05Z","edited":"2026-12-04T15:42:05Z","text":"Sam likes melons"}|""
2|note|index|0||["CCD19E25-…"]|""
2|plantings|FD165EB4-…|0||{"cropItemId":"(O)258","id":"FD165EB4-…","location":"outdoor","modifiers":{"agriculturist":false,"fertilizerId":"(O)465","paddyNearWater":false},"plantedOn":{"day":5,"season":"summer","year":2},"quantity":1}|""
2|plantings|index|0||["FD165EB4-…"]|""
2|professionToggles|artisan|0||on|""
2|skillLevel|farming|0|10||"player-1361B7D9-…"
2|todo|1D5DAA7F-…|0||{"linkedEntityId":"quest:robins-lost-axe","repeat":"none","title":"Robin's Lost Axe"}|""
2|todo|9947B292-…|1|155|{"dueDay":155,"repeat":"weekly","title":"Buy seeds"}|""
2|todo|A6A38B30-…|0||{"linkedEntityId":"bundle:Spring Crops Bundle","repeat":"none","title":"Spring Crops Bundle"}|""
2|todo|DF7F7AC2-…|0||{"linkedEntityId":"(O)24","repeat":"none","title":"Parsnip"}|""
2|todo|index|0||[4 ids, oldest first]|""
```

The full ids are in `final-db.txt`. Each row matches LANES "Persisted names":
- `coopPlayer` is under `player-<UUID>` with sorted-key JSON. A nil `uniqueMultiplayerID` is left out.
- Sam's hearts and Farming level are stored under Sam's player id. Every shared domain is stored under `""`.
- The `plantings` index and record use the sorted-key planting JSON.
- `professionToggles/artisan` is `on` for the host, who was viewed when the calculator wrote it.
- The `todo` index and records carry the link formats `(O)24`, `bundle:<name>` and `quest:<id>`. The ticked weekly to-do stores its completion day (`int` 155, the farm's `absoluteDay` when ticked) as completed.
- The `note` index and record store ISO-8601 dates to the second.

The current farm id and the viewed player live in `SharedPreferences`, not in this database.

## Observations (non-blocking)

- The old Edit Farms lists "Demo Farm" after a cold start of the old app. That is expected: its cache reloads. The live-cache gap while both are open is BACKLOG 13.1.1.
