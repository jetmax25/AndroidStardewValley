# Sprint 6b exit demo

**Result: PASS on all ten steps of the sprint README's exit demo, on the emulator.** No blocking defect was found.

One check needs a human on a device: whether the old app's screens are unchanged overall (D11, step 10). That judgement stays with BACKLOG 11.9.13. Agents check the named parts only (the old Friendships grid and Checklists on the shared current farm).

## Run conditions

- Run 10 December 2026 on the emulator `Medium_Phone_API_35` (1080x2400, API 35), headless (`-no-window`).
- Started with `-read-only -no-snapshot-save`: nothing the run wrote (the install, the pushed saves, the app's data) outlived it, and the AVD's own data was neither read nor wiped.
- Under the PROCESS emulator lock: `~/.asv-emulator.lock` was taken before the run (its `pid` the emulator's) and removed after it, and the emulator was stopped (`adb emu kill`).
- Screenshots are halved to 540x1200.
- The farm was seeded only through the app's own UI and the two committed test saves (`pc16`, `coop16`).
- No purchase was made: the old app's Pro offer was closed with Back.
- The two system pickers (DocumentsUI) were driven like the app; each folder pick asks "Allow SV Guide (Debug) to access files in …?", answered **ALLOW**, inside the read-only session.

## Build

| APK | Source | Command |
|---|---|---|
| Debug | `origin/master` `4a4f3a81` (ASV-487, #291, the last sprint-6b merge) | `ANDROID_HOME=/Volumes/Poker_SSD/MacOffload/Library-Android/sdk JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home ./gradlew --no-daemon -Dorg.gradle.jvmargs=-Xmx4g -Pkotlin.daemon.jvmargs=-Xmx4g assembleDebug testDebugUnitTest verifyRoborazziDebug lintDebug performanceTest` (exit 0; 3,507 unit tests, 0 failures) |

Fresh install: `adb uninstall` first, then `adb install`.

## Commands

```sh
S=/Volumes/Poker_SSD/MacOffload/Library-Android/sdk
A=$S/platform-tools/adb
P=com.pickledgames.stardewvalleyguide.debug
mkdir ~/.asv-emulator.lock                                            # PROCESS lock; pid file = the emulator's pid
$S/emulator/emulator -avd Medium_Phone_API_35 -no-window -read-only -no-snapshot-save -no-audio -no-boot-anim &
$A uninstall $P; $A install app-debug.apk
$A shell am start -W -n $P/com.pickledgames.stardewvalleyguide.ui.shell.ShellActivity       # "Try the new app"
# the test saves, as a folder named like its farm file (step 5) and ASV-482's co-op save (step 6)
$A shell mkdir -p /sdcard/Download/pc16 /sdcard/Download/coop16
$A push app/src/test/resources/saves/pc16.farm.xml          /sdcard/Download/pc16/pc16
$A push app/src/test/resources/saves/pc16.SaveGameInfo.xml  /sdcard/Download/pc16/SaveGameInfo
$A push app/src/test/resources/saves/coop16/coop16          /sdcard/Download/coop16/coop16
$A push app/src/test/resources/saves/coop16/SaveGameInfo    /sdcard/Download/coop16/SaveGameInfo
$A shell am force-stop $P                                                                     # restart (steps 2 and 9)
$A shell am start -W -n $P/com.pickledgames.stardewvalleyguide.activities.SplashActivity    # old app (step 10)
# database read-back (Room uses WAL: copy -wal and -shm too, sqlite3 replays them)
$A exec-out run-as $P cat databases/STARDEW     > s.db
$A exec-out run-as $P cat databases/STARDEW-wal > s.db-wal
$A exec-out run-as $P cat databases/STARDEW-shm > s.db-shm
sqlite3 s.db "select id,name,farmType,day,season,year,route,remixedBundles,playerCount from Farm"
sqlite3 s.db "select farmId,domain,entityId,completed,ifnull(intValue,''),ifnull(textValue,''),'\"'||playerId||'\"' from tracker_progress where domain in ('machines','animalRoster','animalChores','animals','building','toolUpgrade','renovation','buildingPlan','saveImport','professionToggles','coopPlayer') order by farmId,domain,entityId"
$A shell rm -r /sdcard/Download/pc16 /sdcard/Download/coop16; $A emu kill; rm -r ~/.asv-emulator.lock
```

How the screens were driven:
- Input was sent with `adb shell input tap/text/keyevent/swipe`.
- Screens were read with `uiautomator dump`. The labels quoted below are the dump's content descriptions or texts; a switch's or box's state is the dump's `checked`.
- Window animations were set to 0 for the run and back to 1 after it.

## Seed

A fresh install opened "Try the new app" first. Today showed "Today, Unnamed Farm" and "Spring 1, Year 1 · Monday" (`seed-0-today.png`).

## Sprint README exit demo

| # | Step | Result | Evidence |
|---|---|---|---|
| 1 | **Machines** → Machine list → Keg → **Owned**; back: the row is ticked; **Chain calculator** → `Ancient Fruit`; **Artisan** on: Wine +40 % | **Pass.** The Keg page's "Owned" reads `checked=true`; back on the list, "Keg, Crafting recipe learned at Farming level 8 · 8 recipes" is `checked=true`. Ancient Fruit: "Sell raw: 550g each", then "Dehydrator, Dried Fruit · 830g each", "Keg, Wine · 1650g each · 6.3 days", "Preserves Jar, Jelly · 1150g each", "Keg → Cask, Wine · 3300g each · 62.3 days" (Dehydrator first, Keg → Cask after the single steps). Artisan on: "Keg, Wine · 2310g each" (1650 × 1.4) and "Keg → Cask, Wine · 4620g each". | `step1-machine-list-keg-ticked.png`, `step1-chain-ancient-fruit.png`, `step1-chain-artisan-on.png` |
| 2 | **Animals** → **My animals** → **Add animal** White Chicken `Hen`; chores; tick both; **Next day**; the Hen page's "Lives in: Coop" | **Pass.** My animals: "Coop", "Hen, White Chicken · Coop". Animals: "2 chores left today", "Pet Hen, White Chicken", "Collect Egg from Hen, White Chicken"; both ticked → "All chores done today". A cold restart before the untick (pid 7559 → 8506, `LaunchState: COLD`) kept both ticked. Today: **Next day** → "Spring 2, Year 1 · Tuesday"; Animals: "2 chores left today", neither ticked. The Hen page: "White Chicken", "Lives in: Coop", Mayonnaise 266g (Artisan, on for the host since step 1); "Lives in: Coop" opens the Coop page ("Built", "In upgrade plan", "Cost: 4,000g"). | `step2-all-chores-done.png`, `step2-next-day-chores-open.png`, `step2-hen-page.png`, `step2-coop-building-page.png` |
| 3 | **Buildings**: Coop → Big Coop relevant; Gold Pickaxe → Copper and Steel done; Earth Obelisk; Big Coop **In upgrade plan** → **Upgrade planner** | **Pass.** Coop's page "Built" on → the list reads "Built, 1 of 58" and now shows "Big Coop, 10,000g · Wood × 400, Stone × 150" (absent before). With "Show all" (Sort & filter; "Relevant now" hides later tool tiers), Gold Pickaxe's "Upgraded" on → "Built, 4 of 58"; Copper, Steel and Gold Pickaxe `checked=true`, Iridium not. Earth Obelisk "Built" → "Built, 5 of 58". Big Coop "In upgrade plan" on; the planner: "Targets", "Big Coop, 10,000g · Wood × 400, Stone × 150", "Shopping list", "Gold: 10,000g", "Wood × 400", "Stone × 150". | `step3-buildings-big-coop-relevant.png`, `step3-pickaxe-tiers-done.png`, `step3-earth-obelisk-built.png`, `step3-upgrade-planner.png` |
| 4 | **Perfection**: Obelisks 1 / 4 and opens Buildings; Golden Clock 0 / 1; Golden Walnuts Unavailable | **Pass.** "Obelisks on Farm, 4% of Perfection, 1 / 4 · 25%", "Golden Clock on Farm, 10% of Perfection, 0 / 1 · 0%", "Golden Walnuts found, 5% of Perfection, Unavailable"; header "10 of 11 categories tracked in this app". Tapping Obelisks opens "Buildings, Unnamed Farm" ("Upgrade planner, 1 target · 10,000g") on the Checklists tab. | `step4-perfection-obelisks-clock.png`, `step4-perfection-walnuts-unavailable.png`, `step4-obelisks-opens-buildings.png` |
| 5 | **Import from Save** (host viewed): pc16 by **Choose Save Folder**, then **Choose Files**; Museum off → **Apply**; Fishing, Villagers, museum; re-pick → Museum only → **Apply** → re-pick → "Already up to date" | **Pass.** Folder pick (Download/pc16 → USE THIS FOLDER → ALLOW): "Farmer: Mira", "Farm: Willow", "Date: Summer 17, Year 3", "Farm type: Wilderness", "Game version: 1.6.15"; rows "Date: Spring 2, Year 1 → Summer 17, Year 3", "Farm type: Standard → Wilderness", "Community Center: +6 bundle items, route: Joja", "Museum: +2 donated", "Fish: +2 caught", "Cooking: +1 cooked", Friendship (7 changes), "Crafting: +2 learned, +1 crafted", "Shipped: +2 shipped", "Secret notes: +2 found", "Monster goals: 2 goals' kills changed", "Mastery: +2 claimed"; the warning "The farmhand Decoy has no player id in this save, so they aren't imported."; **Cancel**. Files pick (long-press pc16, tap SaveGameInfo, Select): the same facts and rows. Museum's switch `checked=false` → **Apply to “Unnamed Farm”** → "Imported into “Unnamed Farm”", its lines without Museum. Fishing: Pufferfish and Sunfish ticked; Friendship: "Penny, 14 of 14 hearts", "Sam, 9 of 10 hearts", "Haley, 1 of 10 hearts"; Museum: "Minerals, 0 of 53", Emerald unticked. The summary survived a tab switch. Re-pick: only "Museum: +2 donated", its switch `checked=true` → Apply → "Imported into “Unnamed Farm”", "Museum: +2 donated". Re-pick: "Already up to date", "“Unnamed Farm” already matches this save. Nothing to import." | `step5-folder-picker-pc16.png`, `step5-preview-folder-top.png`, `step5-preview-folder-bottom.png`, `step5-files-picker-two-selected.png`, `step5-preview-files-top.png`, `step5-museum-off.png`, `step5-applied.png`, `step5-fishing-sunfish-pufferfish.png`, `step5-friendship-sam.png`, `step5-museum-unchanged.png`, `step5-repick-museum-only.png`, `step5-already-up-to-date.png` |
| 6 | coop16: the **Players** card; **Create New Farm from Save** → "Players: 2 new"; Farm Settings farmhands; Fishing per player | **Pass.** The preview's "Players" card: "Mira: host" (no switch), "Ben: new player, 2 changes" and "Ana: new player, 2 changes", both switches `checked=true` (the host is up to date with farm 1, so no category rows). **Create New Farm from Save** → bar "Import from Save, Willow Farm", "Created “Willow”", its lines ending "Players: 2 new". Farm Settings: "Farm Settings, Willow Farm", "Co-op", "Host", "Ben, farmhand", "Ana, farmhand". Fishing (bar with "Player. Chooses whose progress this screen shows"): Host has Pufferfish and Sunfish; Ben only Bream; Ana only Largemouth Bass (season All). | `step6-coop16-players-card.png`, `step6-created-willow-players-2-new.png`, `step6-farm-settings-farmhands.png`, `step6-fishing-ben-bream.png`, `step6-fishing-ana-largemouth.png` |
| 7 | Willow: Ben in the switcher on Crops' bar → Parsnip → crop page → **Harvest calculator** → **Artisan** → `sqlite3` | **Pass.** The switcher on Crops' bar, before choosing Ben (Ana viewed since step 6), `step7-crops-switcher.png`; Ben chosen; Spring → Parsnip's item page → **Crops details** → the Parsnip crop page → **Harvest calculator** ("Harvest calculator, Willow Farm") → Artisan on (Best use: "Preserves Jar, Pickles 168g each"). `sqlite3`: `2|professionToggles|artisan|0||on|'farmhand-111111'` and no farm-2 row under the host (`''`); farm 1's host row is step 1's. | `step7-crops-switcher.png`, `step7-parsnip-crop-page.png`, `step7-harvest-calculator-artisan-on-ben.png`, `step7-db.txt` |
| 8 | Global search: `keg`, `chicken`, `deluxe barn`, each on the searched tab | **Pass.** From Checklists, `keg` → "Keg, Crafting recipe learned at Farming level 8, Machine" (under "Machines") → the Keg machine page, Checklists selected. From Villagers, `chicken` → "White Chicken, Coop, Animal" (under "Animals") → the White Chicken animal page ("Lives in: Coop"), Villagers selected. From Explore, `deluxe barn` → "Deluxe Barn, Building · 25,000g, Building or upgrade" → the Deluxe Barn page ("Built", "In upgrade plan", "Needs: Big Barn"), Explore selected. | `step8-search-keg-machine-page.png`, `step8-search-chicken-animal-page.png`, `step8-search-deluxe-barn-page.png` |
| 9 | Restart; every write persisted; `sqlite3` lists the rows with LANES "Persisted names" | **Pass.** `am force-stop`, then a cold start (pid 8506 became 12653, `LaunchState: COLD`); Today reads "Today, Willow Farm", "Summer 17, Year 3 · Wednesday", with the switcher. The rows are below. | `step9-after-restart-today-willow.png`, `final-db.txt` |
| 10 | Old app screens unchanged (D11) | **Pass for the named checks.** Old app: the Pro offer closed with Back, then the Friendships grid (Villagers, Gifts, Birthdays; A-Z). Checklists shows the current farm "Willow Farm" (shared `SELECTED_FARM_ID`). **The whole-screen D11 judgement needs a human** (BACKLOG 11.9.13). | `step10-old-app-home.png`, `step10-old-app-checklists.png` |

## Final database (`final-db.txt`, after the restart)

```
== Farm (id|name|farmType|day|season|year|route|remixedBundles|playerCount)
1|Unnamed|Wilderness|17|summer|3|joja|0|1
2|Willow|Wilderness|17|summer|3|joja|0|3
== tracker_progress, sprint-6b domains (farmId|domain|entityId|completed|intValue|textValue|playerId)
1|animalRoster|6701A779-…|0||{"count":1,"id":"6701A779-…","kind":"animal","name":"Hen","typeId":"white-chicken"}|""
1|animalRoster|index|0||["6701A779-…"]|""
1|animals|lastCollected.6701A779-….(O)176|0||0|""
1|building|coop|1|||""
1|building|earthObelisk|1|||""
1|buildingPlan|building:bigCoop|0||on|""
1|machines|(BC)12|1|||""
1|professionToggles|artisan|0||on|""
1|saveImport|lastImportedAt|0||2026-12-10T10:17:57Z|""
1|saveImport|uniqueMultiplayerId|0||-5713268417227356204|""
1|toolUpgrade|pickaxe|0|3||""
2|coopPlayer|farmhand-111111|0||{"isHost":false,"name":"Ben","uniqueMultiplayerID":"111111"}|""
2|coopPlayer|farmhand-222222|0||{"isHost":false,"name":"Ana","uniqueMultiplayerID":"222222"}|""
2|professionToggles|artisan|0||on|"farmhand-111111"
2|saveImport|lastImportedAt|0||2026-12-10T10:19:05Z|""
2|saveImport|uniqueMultiplayerId|0||-5713268417227356204|""
```

The full ids, the import's per-domain row counts and the fish, museum and hearts rows are in `final-db.txt`. Each row matches LANES "Persisted names":
- `machines` is the machine's item id `(BC)12`, completed = owned, shared (`""`).
- `animalRoster` holds the `index` (a JSON array of entry UUIDs) and the entry's sorted-key JSON. No `animalChores` row is left: **Next day** cleared them. `animals/lastCollected.<uuid>.(O)176` holds the day the egg was collected (`absoluteDay` 0, Spring 1 of Year 1).
- `building` (`coop`, `earthObelisk`) is completed; Big Coop's plan is `buildingPlan/building:bigCoop = on`; `toolUpgrade/pickaxe` is the int 3 (gold), Copper and Steel are not written (shown as built from the level).
- `saveImport` holds the multiplayer id and the ISO-8601 import time on both farms.
- The import's farmhands are `coopPlayer` rows `farmhand-<UMID>` with sorted-key JSON; their fish and hearts are stored under their own player ids (`fish (O)132` under `farmhand-111111`, `(O)136` under `farmhand-222222`; `friendshipHearts` Abigail 4 for Ben, Sam 2 for Ana); Ben's Artisan is under `farmhand-111111`.
- Farm 1's museum rows (`artifact:chipped-amphora`, `mineral:emerald`) come from step 5's second apply; the first apply, with Museum off, wrote none (the Museum screen after it read "Minerals, 0 of 53", Emerald unticked).

The current farm id and the viewed player live in `SharedPreferences`, not in this database.

## Observations (non-blocking)

- Farm Settings names the coop16 host "Host": the import writes the farmhands' `coopPlayer` rows and never a host record, so the save's host name "Mira" shows only in the preview (ASV-480; the host-record rules are BACKLOG 13.1.6).
- The Buildings list's "Relevant now" hides later tool tiers, so step 3 used Sort & filter → "Show all" to reach Gold Pickaxe; the setting is the player's saved list option, as iOS.
