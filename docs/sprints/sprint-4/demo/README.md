# Sprint 4 exit demo

**Result: PASS on every step of the sprint README's exit demo**, with one pre-existing, non-blocking defect (below): this fresh-install run opened the new app first and hit it (no farm yet, so the new Community Center list was empty, backlog 9.1.6), then made farm 1 through the old app, as sprint 2's seed did, and ran every step on that farm.

Run 2 December 2026 on the emulator `Medium_Phone_API_35` (1080x2400, API 35), under the PROCESS emulator lock (taken, then released; emulator stopped). Screenshots are halved to 540x1200. The farm was seeded only through the apps' own UI; no purchase was made (the old app's Pro offer was dismissed with Back each time).

## Build

| APK | Source | Command |
|---|---|---|
| Debug | branch `claude/sprint-4-close` from `origin/master` `af8ecf8` (ASV-261, #151, the last sprint-4 merge) | `ANDROID_HOME=$HOME/Library/Android/sdk JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home ./gradlew assembleDebug` |

Fresh install (`adb uninstall` first). Before the run every sprint-4 ticket was checked merged: `gh pr list --state merged --limit 200 --json number,title` lists ASV-200 to 220, 240 to 261 and 262 to 266 (48 titles).

## Commands

```sh
A=$HOME/Library/Android/sdk/platform-tools/adb
P=com.pickledgames.stardewvalleyguide.debug
$A uninstall $P; $A install app/build/outputs/apk/debug/app-debug.apk
$A shell am start -W -n $P/com.pickledgames.stardewvalleyguide.activities.SplashActivity    # old app
$A shell am start -W -n $P/com.pickledgames.stardewvalleyguide.ui.shell.ShellActivity       # "Try the new app"
$A shell am start --activity-reorder-to-front -n $P/com.pickledgames.stardewvalleyguide.activities.MainActivity   # old app's task to the front, same process
$A shell am force-stop $P                                                                     # restart
# database read-back (Room uses WAL: copy -wal and -shm too, sqlite3 replays them)
$A exec-out run-as $P cat databases/STARDEW     > s.db
$A exec-out run-as $P cat databases/STARDEW-wal > s.db-wal
$A exec-out run-as $P cat databases/STARDEW-shm > s.db-shm
sqlite3 s.db "select id,name,farmType,day,season,year,route from Farm"
sqlite3 s.db "select farmId,domain,entityId,completed,ifnull(intValue,''),ifnull(textValue,''),playerId from tracker_progress order by domain,entityId"
```

Screens were driven with `adb shell input tap/text/swipe` and read with `uiautomator dump` (the row labels quoted below are the dump's content descriptions). Window animations were set to 0 for the run and back to 1 after it.

## Seed

1. Fresh install, "Try the new app" first: Today shows "Unnamed Farm", but the `Farm` table is empty and the Community Center list draws no bundle (`obs-direct-launch-no-farm-cc-empty.png`). Defect, see below.
2. Old app (Back on the Pro offer), **Checklists** tab: the old `FarmRepository` makes farm 1, `1|Unnamed|Standard|1|spring|1|communityCenter` (`old-0-farm-created.png`).
3. New app, Today: **Next day** 57 times, Spring 1 to "Fall 2, Year 1 · Tuesday"; stored `1|Unnamed|2|fall|1` (needed for the Town board order offered "from Fall 2 of year 1").

## Sprint README exit demo

| # | Step | Result | Evidence |
|---|---|---|---|
| 1 | Every Checklists hub row opens its screen (no "Coming soon" for CC, Museum, Fishing, Cooking, Crafting, Quests, Secret Notes, Books, Raccoon), and so does the Farm hub's Fish Ponds row | **Pass.** Hub rows: Community Center, Museum, Quests, Secret Notes, Raccoon Requests, Fishing, Cooking, Monsters, Crafting, Books (`hub-1.png`). Each of the nine opened its own screen titled with its name and "Unnamed Farm"; Farm → **Fish Ponds** opened "Fish Ponds" with "My ponds" and "Fish, 73 fish". Monsters stays for S5, as the sprint planned; not opened | `cc-3-parsnip-ticked.png` (Community Center on farm 1; `cc-1-list.png` and `hub-1.png` were taken in the no-farm state before the seed), `museum-1-emerald-ticked.png`, `fishing-1-anchovy-ticked.png`, `cooking-1-friedegg-ticked.png`, `crafting-1-list.png`, `quests-1-list.png`, `notes-1-note1-ticked.png`, `raccoon-1-stump-note.png`, `books-1-price-catalogue-read.png`, `ponds-1-goby-capacity5.png` |
| 2 | Tick an item in each, restart, and confirm it persisted | **Pass**, ten screens. Ticks: Community Center Parsnip (Spring Crops Bundle "1 of 4"), Museum Emerald ("Minerals, 1 of 53"), Fishing Anchovy, Cooking Fried Egg, Crafting Bee House ("Crafted 1 / 149"), Quests The Giant Stump ("Story quests, 1 of 54"), Secret Note #1 ("Found, 1 of 27"), Raccoon Request 1 ("1 of 5"), Books Price Catalogue (Read), Fish Ponds Goby (stepper, capacity 5). After `am force-stop` and a cold start (pid 4416 → 9556) every count above read the same, Spring Crops Bundle "2 of 4" (with step 3's Green Bean), Anchovy and Fried Egg shown ticked, and "My ponds, 1 pond" lists "Goby, Capacity 5". Rows: final read-back below | `cc-3-parsnip-ticked.png`, `restart-cc-spring-crops.png`, `restart-fishing.png`, `restart-cooking.png`, `restart-ponds-mine.png`. After-restart screenshots exist for 4 of the 10 screens (Community Center, Fishing, Cooking, My ponds); for Museum, Crafting, Quests, Secret Notes, Raccoon and Books the after-restart counts come from the `uiautomator` dump (not committed) and the database read-back `final-db.txt`, which shows every tick persisted |
| 3 | A Community Center check made in the new UI shows in the old app's Community Center screen without a restart (ASV-104), and vice versa | **Pass**, one process (pid 4416) throughout. New app: tick Parsnip → row `1|ccStandard|spring-crops-bundle.(O)24|1`. Old app's task brought to the front (same `MainActivity` record `9811f17`, its Community Center screen already open): Spring Crops Bundle "1/4". Old app: tick Green Bean's box → row `spring-crops-bundle.(O)188`. New app's task brought to the front (not restarted): "Spring Crops Bundle, 2 of 4", Green Bean ticked | `live-1-old-cc-parsnip.png`, `live-2-old-cc-greenbean-ticked.png`, `live-3-new-cc-2of4.png`, `live-4-new-cc-greenbean-ticked.png` |
| 4 | Global search opens each checklist kind's screen | **Pass** for the five kinds the Checklists graph routes (`ChecklistsRoutes.searchRoute`), searched from the Checklists hub: "Spring Crops" → bundle screen "Spring Crops Bundle"; "Bee House" → crafting recipe page; "Giant Stump" → quest page; "Curious Substance" → special-order page (shows the active order); "Secret Note #1" → note page; "Lost Book" → Scarecrows' museum page. Item kinds open item detail, and its domain button opens the checklist page: Emerald → **Museum details**, Anchovy → **Fishing details** (fish detail), Fried Egg → **Cooking details** (dish detail), Price Catalogue → **Books details** (step B5). Raccoon requests and fish ponds have no search kind (none planned in S4); not searched. The "Bee House" query also lists a Machines result, which opens Coming soon (Machines is S5) | `search-1-bundle.png` … `search-6-lost-book.png`, `search-item-*.png` |

## Part-B steps (LANES "Exit demo")

| # | Step | Result | Evidence |
|---|---|---|---|
| B1 | Crafting "Crafted 0 / 149"; Ingredients I have → Wood, Coal, Iron Bar, Maple Syrup; "I have the materials" → Bee House listed; tick it | **Pass.** "Ingredients I have, 4 chosen"; row `crafting|materials` text `["(O)335","(O)382","(O)388","(O)724"]`; with the pill on, "Bee House, Artisan Equipment · Reach Farming level 3" listed; ticked → `crafting|(BC)10|1`, "Crafted 1 / 149" (the ticked row then leaves the list: completed rows are hidden by default) | `crafting-1-list.png`, `crafting-2-picker-maple.png`, `crafting-3-beehouse-ticked.png` |
| B2 | Quests "Story quests, 0 of 54"; Town special orders → A Curious Substance on Fall 2, year 1 → **Start** → "Town board · 6 days left"; Today lists it | **Pass.** Page after Start: "A Curious Substance, Town board · 6 days left, Due Fall 8, year 1"; row `activeSpecialOrder|a-curious-substance` int 63 (Fall 8, year 1, 0 = Spring 1). Today, at the bottom: "Special orders" / "A Curious Substance, 6 days left". Today was read after the restart; before it the run did not scroll Today to its end, so whether Today updates without a restart was not seen | `quests-1-list.png`, `quests-2-curious-substance-started.png`, `quests-3-today-special-orders.png` |
| B3 | Secret Notes "Lost Books, 0 of 21"; Secret Note #1 → **Reveal solution** | **Pass.** "Lost Books, 0 of 21"; solution "Nothing to find. Reading it adds Abigail's loved gifts to her Gift Log…" | `notes-1-note1-ticked.png`, `notes-2-note1-revealed.png` |
| B4 | Raccoon Requests: stump note; tick The Giant Stump in Quests; Request 1 now has a box | **Pass.** Before: the note "The raccoon's requests start once The Giant Stump quest is done (Checklists → Quests)." and no request rows. After ticking The Giant Stump (`quest|the-giant-stump|1`): "Request 1, Crab pot catch · Smoked fish" with a box; ticked → `raccoonRequest|1|1`, "1 of 5", Request 2 shown. The empty list also says "Nothing matches these filters — clear filters?", as iOS does with "Relevant now" on by default (backlog 9.1.7) | `raccoon-1-stump-note.png`, `raccoon-2-request1-box.png`, `raccoon-3-request1-ticked.png`, `quests-4-giant-stump-ticked.png` |
| B5 | Books: Price Catalogue → **Books details** → tick Read | **Pass.** Row → item detail → **Books details** → "Read, Power book" ticked → `bookRead|price-catalogue|1` | `books-1-price-catalogue-read.png` |
| B6 | Farm → Fish Ponds → Fish → Goby → Add (capacity 3) → one step up (capacity 5) | **Pass.** **Add to my ponds** → `fishPond|goby` int 3, "Capacity 3"; **+** → int 5, "Capacity 5", quest "Gold Ore ×3, Maple Syrup, Mixed Seeds ×5" | `ponds-1-goby-capacity5.png` |
| B7 | `sqlite3` lists the rows of B1–B6 with the domains and ids of LANES "Persisted names" | **Pass.** Every domain and id matches the table (`crafting`, `quest`, `activeSpecialOrder`, `secretNote`, `raccoonRequest`, `bookRead`, `fishPond`; part A's `ccStandard`, `museum`, `fish`, `eventIds` too) | `final-db.txt`, below |
| B8 | Old app screens unchanged (D11): the old Museum screen opens | **Pass.** Old Checklists → Museum page (reached by swiping the pager: its tab strip is under the action bar, backlog 2.12): "Artifacts 0/42", Amphibian Fossil, Anchor, … | `old-museum-d11.png` |

Final database (`final-db.txt`, after the demo):

```
== Farm (id|name|farmType|day|season|year|route)
1|Unnamed|Standard|2|fall|1|communityCenter
== tracker_progress (farmId|domain|entityId|completed|intValue|textValue|playerId)
1|activeSpecialOrder|a-curious-substance|0|63||
1|bookRead|price-catalogue|1|||
1|ccStandard|spring-crops-bundle.(O)188|1|||
1|ccStandard|spring-crops-bundle.(O)24|1|||
1|crafting|(BC)10|1|||
1|crafting|materials|0||["(O)335","(O)382","(O)388","(O)724"]|
1|eventIds|28|1|||
1|fish|(O)129|1|||
1|fishPond|goby|0|5||
1|museum|mineral:emerald|1|||
1|quest|the-giant-stump|1|||
1|raccoonRequest|1|1|||
1|secretNote|note-1|1|||
```

`playerId` is `''` (the host) on every row, including the per-player domains (`fish`, `eventIds`, `crafting`, `quest`, `secretNote`, `bookRead`), as S3 does (backlog 9.3.9 notes iOS uses nil).

## Defects and differences seen

- **Defect (pre-existing, not blocking; this run hit it first, before the seed): new app on a farmless database.** A fresh install opened through "Try the new app" before the old app's Checklists tab has no `Farm` row (the old `FarmRepository` makes the first farm only when its Checklists screen loads). The new Community Center list then shows its controls and no bundle while the header says "Unnamed Farm" (`obs-direct-launch-no-farm-cc-empty.png`). The other new lists were not checked in that state. No data is written in that state (Community Center's loads return before any read). The entry is debug-only until the S9 cut-over. Backlog 9.1.6.
- Not a defect: Raccoon Requests before The Giant Stump shows "Nothing matches these filters — clear filters?" under the stump note. "Relevant now" is on by default and hides every request until the stump is done; iOS shows the same words (`TrackerListState.swift:53-54, 116-125`). Backlog 9.1.7 (parity note).
- Not an Android defect: Crafting rows Chest, Anvil, Wood Sign, Text Sign and Blue Grass Starter draw no sprite (`crafting-1-list.png`, `crafting-3-beehouse-ticked.png`); their `Items.json` rows have `spriteKey: null` (iOS data), and iOS draws a blank frame too. Backlog 9.1.8 (iOS data gap).
- Pre-existing (backlog 2.12): the old Checklists tab strip (Community Center / Fishing / Museum) is drawn under the action bar on API 35; the demo reached the old Museum page by swiping the pager.
- Each launch of the old app shows the Pro offer (dismissed with Back): existing behaviour (S8).
