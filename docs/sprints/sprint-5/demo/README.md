# Sprint 5 exit demo

**Result: PASS on all nine steps of the sprint README's exit demo.** No blocking defect. A fresh install opened through "Try the new app" made farm 1 itself (ASV-333 holds). A few non-blocking observations are listed below. One check needs a human on a device: whether any Compare weapons cell is marked by colour alone.

Run 2 December 2026 on the emulator `Medium_Phone_API_35` (1080x2400, API 35), under the PROCESS emulator lock. The lock was taken, then released, and the emulator was stopped. Screenshots are halved to 540x1200. The farm was seeded only through the app's own UI. No purchase was made: the old app's Pro offer was dismissed with Back. No mail was sent: each Report composer was backed out of.

## Build

| APK | Source | Command |
|---|---|---|
| Debug | detached `origin/master` `4de440f99115d15ddff270005fcc6f02b05fb0d4` (ASV-343, #201) | `ANDROID_HOME=$HOME/Library/Android/sdk JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home ./gradlew assembleDebug` (exit 0) |

Fresh install: `adb uninstall` first, then `adb install`.

## Commands

```sh
A=$HOME/Library/Android/sdk/platform-tools/adb
P=com.pickledgames.stardewvalleyguide.debug
$A uninstall $P; $A install app/build/outputs/apk/debug/app-debug.apk
$A shell am start -W -n $P/com.pickledgames.stardewvalleyguide.ui.shell.ShellActivity       # "Try the new app"
$A shell am start -W -n $P/com.pickledgames.stardewvalleyguide.activities.SplashActivity    # old app
$A shell am force-stop $P                                                                     # restart
# Report button: the composer intent and its subject
$A shell "dumpsys activity activities | grep -o 'subject=[^&]*'"
# database read-back (Room uses WAL: copy -wal and -shm too, sqlite3 replays them)
$A exec-out run-as $P cat databases/STARDEW     > s.db
$A exec-out run-as $P cat databases/STARDEW-wal > s.db-wal
$A exec-out run-as $P cat databases/STARDEW-shm > s.db-shm
sqlite3 s.db "select id,name,farmType,day,season,year,route from Farm"
sqlite3 s.db "select farmId,domain,entityId,completed,ifnull(intValue,''),ifnull(textValue,''),playerId from tracker_progress where domain in ('eradication','mines','skillLevel','professionToggles','mastery','achievement','equipmentOwned','stardrop','shipped') order by domain,entityId"
```

Screens were driven with `adb shell input tap/text/keyevent/swipe` and read with `uiautomator dump`. The row labels quoted below are the dump's content descriptions or texts. Window animations were set to 0 for the run and back to 1 after it.

## Seed

1. Fresh install, "Try the new app" first (cold start): Today shows "Today, Unnamed Farm", "Spring 1, Year 1 · Monday" (`seed-0-today-first-farm.png`). The database already holds `1|Unnamed|Standard|1|spring|1|communityCenter` with 0 `tracker_progress` rows. **The new shell made the first farm itself (ASV-333): yes.** The old app was not opened before this.
2. Checklists hub rows: Community Center, Museum, Quests, Secret Notes, Raccoon Requests; Skills section: Fishing, Cooking, Monsters, Crafting, Books; Progress section: Perfection, Skills, Achievements, Equipment.

## Sprint README exit demo

| # | Step | Result | Evidence |
|---|---|---|---|
| 1 | Monsters: Slimes +10 twice, Set kills 1000, "Reward ready at the Guild", tick Reward claimed; Monster list → Green Slime → "Where it spawns" lists Mines floors; a drop chip opens its item | **Pass.** Two **+10** taps: "Slimes, 20 / 1000 kills". **Set kills** dialog ("Set kills", "Slimes", field "Kills", **Cancel** / **Set**) → `1000` → "1000 / 1000 · Reward ready at the Guild". Ticking the row's box changes the line to "1000 / 1000 · Reward claimed". Monster list ("The Mines" section): "Green Slime, Floors 1–120, Floors 1–120 · Dangerous". Green Slime page: "HP 24 · Damage 5 · XP 3", "Slimes: 1000 / 1000 kills · Reward claimed", "Where it spawns": "The Mines · Floors 1–120", "Elsewhere", "The Mines · Floors 1–120 · Dangerous"; Drops chips Amethyst 1.5% … Slime 75%. The **Amethyst 1.5%** chip opens the Amethyst item page ("Mineral", "100g", "How to get it now") | `monsters-1-slimes-1000-claimed.png`, `monsters-3-green-slime-page.png`, `monsters-4-drop-amethyst-item.png` |
| 2 | Skills: Farming to 5 → Tiller, to 10 → Artisan; root reads "Level 10 · Tiller, Artisan" and "Farmer level 5"; Mastery with Relevant now off: five rows, no box; the other four to 10: every row has a box | **Pass.** At 5 the page offers Rancher and Tiller; after Tiller, "At level 10, choose what Tiller leads to."; at 10 Artisan and Agriculturist; Artisan chosen. Root: "Farmer level 5", "Farming, Level 10 · Tiller, Artisan". Mastery: "Nothing matches these filters — clear filters?" with Relevant now on; **Sort & filter** → **Show all** → "Claimed, 0 of 5" and five rows (Farming … Combat Mastery), none with a box. Mining, Foraging, Fishing and Combat stepped to 10 (no profession chosen; the stepper is not blocked by an unchosen profession): root "Farmer level 25", each "Level 10 · No profession yet"; Mastery's five rows each draw a box and become clickable | `skills-1-farming-10-tiller-artisan.png`, `skills-2-root-farming-10.png`, `skills-3-mastery-show-all-no-boxes.png`, `skills-4-root-all-10.png`, `skills-5-mastery-all-boxes.png` |
| 3 | Achievements "0 of 39"; tick Greenhorn → "1 of 39"; its page shows the Reward plank | **Pass.** "Achievements, 0 of 39" → tick → "Achievements, 1 of 39". Greenhorn page: "Done" (checked), "Requirement" "Reach 15,000g in total earnings.", "Reward" plank, row "Good Ol' Cap" | `achievements-1-greenhorn-1of39.png`, `achievements-2-greenhorn-page-reward.png` |
| 4 | Equipment → Weapons → tick Galaxy Sword → root "Weapons 1 / 62 owned"; Compare Galaxy Sword and Lava Katana: Damage marks Galaxy Sword "Best", not Lava Katana; no cell marked by colour alone | **Pass** (colour check: needs human device check). "Weapons, 1 of 62" → root "Weapons, 1 / 62 owned". Compare: the cells read "Galaxy Sword, Damage 60–80, best" and "Lava Katana, Damage 55–64" (no "best"). In the screenshot each best cell carries the word "Best" and an outline, so the mark is not colour alone. That is the agent's reading of the screenshot; a human eye should confirm it. Other rows: Speed +4 best (Galaxy), Crit. chance 2% best (Galaxy), Crit. power 25 best (Lava), Defense +3 best (Lava), Precision 0 / 0 both "best" (a tie: `WeaponComparison.best` marks every tied weapon) | `equipment-2-root-weapons-1of62.png`, `equipment-3-compare-galaxy-vs-lava.png` |
| 5 | Perfection: 11 rows; Obelisks, Golden Clock, Golden Walnuts "Unavailable"; Farmer Level "25 / 25"; untick Slimes' claim → Monster Slayer still "1 / 12"; tick a Stardrop → "1 / 7" | **Pass.** "Perfection, 6%, 8 of 11 categories tracked in this app". Rows: Produce & Forage Shipped 0 / 154, Obelisks on Farm Unavailable, Golden Clock on Farm Unavailable, Monster Slayer Hero 1 / 12 · 8%, Great Friends 0 / 34, Farmer Level 25 / 25 · 100%, Found All Stardrops 0 / 7, Cooking Recipes Made 0 / 81, Crafting Recipes Made 0 / 149, Fish Caught 0 / 72, Golden Walnuts found Unavailable (11 rows). Slimes unticked in Kill goals (line back to "Reward ready at the Guild") → Monster Slayer Hero still "1 / 12 · 8%". Stardrops ("Stardrops, 0 of 7", three rows shown under Relevant now) → tick "Mines floor 100" → "1 of 7" → Back → "Found All Stardrops, 10% of Perfection, 1 / 7 · 14%" | `perfection-2-categories.png`, `perfection-4-slimes-unclaimed.png`, `perfection-5-after-unclaim-slayer-1of12.png`, `perfection-7-stardrops-1of7.png` |
| 6 | Global search: `slime` → Green Slime page; `tiller` → Farming page; `greenhorn` → achievement page, each on the searched tab; Galaxy Sword item page → Equipment details | **Pass.** Searched from the Checklists hub. `slime`: "Monsters" section, "Green Slime, The Mines, Elsewhere, Monster" → "Green Slime, Unnamed Farm" page. `tiller`: "Tiller, Farming profession · level 5, Skill" → "Farming, Unnamed Farm". `greenhorn`: "Greenhorn, Reach 15,000g in total earnings., Achievement" → "Greenhorn, Unnamed Farm". The Checklists tab stayed selected each time. `galaxy sword` → "Galaxy Sword, Item" → item page → **Equipment details** → "Galaxy Sword, Unnamed Farm", "Owned" (checked), Stats, "Where to find" | `search-2-green-slime-page.png`, `search-3-tiller-farming-page.png`, `search-4-greenhorn-page.png`, `search-6-galaxy-sword-equipment-details.png` |
| 7 | Restart; every write persisted; `sqlite3` lists the rows of steps 1–5 with LANES "Persisted names" domains and ids | **Pass.** `am force-stop`, cold start (pid 6954 → 10162). After it: Skills "Farmer level 25", Farming "Level 10 · Tiller, Artisan", the other four "Level 10"; Achievements "1 of 39"; Equipment "Weapons, 1 / 62 owned"; Perfection Monster Slayer 1 / 12, Farmer Level 25 / 25, Stardrops 1 / 7; Kill goals "Slimes, 1000 / 1000 kills". Database: every domain and id matches LANES (`eradication`/`slimes` int, `skillLevel`/skill id int, `professionToggles`/`tiller`,`artisan` text `on`, `achievement`/`greenhorn`, `equipmentOwned`/`galaxy-sword` slug, `stardrop`/`mines-floor-100`). `eradication`/`claimed.slimes` is absent because step 5 unticked it (it was ticked in step 1; the ticked state was seen on screen, not read from the database). **So this run cannot show a claimed row persisting across a restart**: the README's order (untick in step 5, restart in step 7) rules it out. A later demo plan should restart before unticking (BACKLOG 11.9.13). `mastery`, `mines` and `shipped` have no rows: the demo claims no mastery, sets no floor and ships nothing | `restart-2-perfection.png`, `restart-3-kill-goals-slimes-1000.png`, `final-db.txt` |
| 8 | Abigail → bar **Report** opens the mail composer with subject naming "Villager: Abigail"; a fish page shows the button; Schedule Fall / Tuesday / Rain survives Today and back; a marriage candidate's page shows the heart | **Pass.** Abigail's bar has "Report incorrect info" (shown as **Report**, top right). Tapping it fires `act=android.intent.action.SENDTO dat=mailto:…?subject=Stardew%20Guide%3A%20Incorrect%20info%20%E2%80%94%20Villager%3A%20Abigail` → `com.google.android.gm/.ComposeActivityGmailExternal`. Decoded subject: "Stardew Guide: Incorrect info — Villager: Abigail". Gmail was not signed in, so it showed "Welcome to Gmail"; Back returned to Abigail's page, and nothing was sent. Fishing → Anchovy → **Fishing details**: the "Anchovy" page bar has "Report incorrect info"; its subject decodes to "Stardew Guide: Incorrect info — Fish: Anchovy". Schedule: Fall, Tue, and Rain (in **Sort & filter**, Weather) → "Rainy days (option 1)…", "or (game picks)", "Rainy days (option 2)…". Then **Today** tab, then **Villagers** tab: Fall and Tue still checked, the same two rainy rows, and Weather Dry unchecked. Abigail's header shows a heart after the name (content description "Can be married") | `villagers-1-abigail-heart-report-button.png`, `villagers-2-report-opens-gmail.png`, `villagers-4-schedule-after-today-and-back.png`, `villagers-5-fish-anchovy-report-button.png` |
| 9 | Old app unchanged (D11); on API 35 the old Edit Farms list's first farm is visible and tappable (ASV-341) | **Pass.** Old app (Pro offer "Go Pro $3.49" dismissed with Back): the Friendships villager grid, then the Checklists tab with "Community Center / Fishing / Museum", "Unnamed Farm", the season filter and "Spring Foraging Bundle 0/4". Its tab strip is drawn below the action bar on this run. **Edit Farms** (action bar): the first row "Unnamed Farm", "Farm Type: Standard" is visible below the action bar. Tapping it opens the edit dialog ("Unnamed", "Farm Type", "Standard", **DELETE**, **CANCEL**, **OK**), which was closed with **CANCEL** | `old-2-checklists.png`, `old-3-edit-farms-list.png`, `old-4-first-farm-tapped-edit-farm.png` |

## Final database (`final-db.txt`, after the restart; unchanged by steps 8–9, 11 rows)

```
== Farm (id|name|farmType|day|season|year|route)
1|Unnamed|Standard|1|spring|1|communityCenter
== tracker_progress, S5 domains (farmId|domain|entityId|completed|intValue|textValue|playerId)
1|achievement|greenhorn|1|||
1|equipmentOwned|galaxy-sword|1|||
1|eradication|slimes|0|1000||
1|professionToggles|artisan|0||on|
1|professionToggles|tiller|0||on|
1|skillLevel|combat|0|10||
1|skillLevel|farming|0|10||
1|skillLevel|fishing|0|10||
1|skillLevel|foraging|0|10||
1|skillLevel|mining|0|10||
1|stardrop|mines-floor-100|1|||
== tracker_progress, total rows
11
```

`playerId` is `''` (the host) on every row, as in S3 and S4 (backlog 9.3.9).

## Defects and differences seen

No blocking defect. Observations, none blocking:

- **Accessibility, Kill goals (needs human device check with TalkBack).** Each goal row is exposed as one `SeekBar` node. Its content description ("Slimes, 1000 / 1000 kills, Reward: …, Monsters: …") leaves out the status line ("Reward ready at the Guild" / "Reward claimed"). The **−10 / −1 / +1 / +10 / Set kills** buttons and the claim box are not separate nodes in the `uiautomator` tree. The run drove them by coordinates. Whether TalkBack reaches them (for example through custom actions) was not checked.
- **Accessibility, skill page:** the level row's description is "Farming level" without the number; the screen draws "Farming level 0". The level is not read out.
- **Achievement page "Good Ol' Cap" reward row** draws an empty space where a sprite would sit (`achievements-2-greenhorn-page-reward.png`). Possibly a missing sprite key, as in S4's backlog 9.1.8. Not checked against iOS.
- **Galaxy Sword item page** reads "Category not listed", "Sell price not listed", "No source listed in the guide yet." The Equipment page has the data ("Where to find: The Desert …"). This is item-data coverage, not an S5 screen.
- Not a defect: Compare weapons marks both weapons "Best" on a tie (Precision 0 / 0), as documented in `WeaponComparison.best`.
- Not a defect: Monster list rows for Green Slime and Bat have no "Not reached yet" while no Mines floor is recorded. Both also live outside the Mines (an area counted as reached, `MonsterReach`).
- Copy nit: the Perfection row says "Golden Clock on Farm" and the footnote says "the Gold Clock".
- Each launch of the old app shows the Pro offer (dismissed with Back): existing behaviour (S8).
