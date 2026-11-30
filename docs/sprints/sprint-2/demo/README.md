# Sprint 2 exit demo

**Result: PASS.** Today, "Next day", universal item detail with "Report incorrect info", global search on every hub, and the old app's farm fixes ASV-101, 102, 104 and 107 behave as the sprint README's exit demo says. ASV-103 is shown in part (one farm row after a fresh install, which rules out only its race cause; its doubled-first-list cause cannot be seen in this flow and is covered by `FarmRepositoryFirstLoadTest`). ASV-106 was not exercised by this run (covered by `FarmsAdapterTest`). No sprint-2 defect found. One pre-existing old-screen defect is recorded below (the first farm on Edit Farms is hidden under the action bar on API 35; same cause as backlog 2.12).

Run 30 November 2026 on the emulator `Medium_Phone_API_35` (1080x2400, API 35), under the PROCESS emulator lock (taken, then released; emulator stopped). Screenshots are halved to 540x1200. The `ASV-105/` folder is that ticket's own review evidence.

## Build

| APK | Source | Command |
|---|---|---|
| Debug | branch `claude/sprint-2-close` from `origin/master` `5554c0a` (ASV-143, the last sprint-2 merge) | `ANDROID_HOME=$HOME/Library/Android/sdk JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home ./gradlew assembleDebug` |

Fresh install (`adb uninstall` first), so the first-launch path (ASV-103) runs.

## Seed

Done with the apps' own UI, not a pushed database. This deviates from the sprint README's step 1, which pushes a database with `adb shell run-as`. Why: seeding through the UI also exercises the old Edit Farms add and rename (step 7) and "Next day" (step 3) on the fresh-install database, and avoids hand-writing a Room v5 database that the debug APK would then have to accept as-is.

1. Old app, Edit Farms: the fresh install lists one farm, "Unnamed" (id 1). **Add Farm** twice, rename them "Demo" (id 2) and "Gamma" (id 3). (**Add Farm** needs Pro: the debug-only **TOGGLE PRO (DEBUG ONLY)** button on the Purchases tab was used; no purchase.)
2. Old app header arrows: select "Demo".
3. New app ("Try the new app"), Today: **Next day** 40 times, Spring 1 to Summer 13 (the app has no farm-date editor until S6).

The farm's state was read back after every step with `adb exec-out run-as` and queried with `sqlite3` on the Mac:

```sh
A=$HOME/Library/Android/sdk/platform-tools/adb
P=com.pickledgames.stardewvalleyguide.debug
$A exec-out run-as $P cat databases/STARDEW     > s.db
$A exec-out run-as $P cat databases/STARDEW-wal > s.db-wal      # Room uses WAL: copy it too, sqlite3 replays it
$A exec-out run-as $P cat databases/STARDEW-shm > s.db-shm
sqlite3 s.db "select id,name,farmType,day,season,year,route from Farm order by id"
sqlite3 s.db "select farmId,domain,entityId,completed,playerId from tracker_progress order by farmId,domain,entityId"
$A exec-out run-as $P cat shared_prefs/PREFS.xml | grep FARM          # FarmRepository_SELECTED_FARM_ID
```

Launch commands:

```sh
$A install app/build/outputs/apk/debug/app-debug.apk
$A shell am start -W -n $P/com.pickledgames.stardewvalleyguide.activities.SplashActivity     # old app
$A shell am start -W -n $P/com.pickledgames.stardewvalleyguide.ui.shell.ShellActivity        # "Try the new app"
```

Screens were driven with `adb shell input tap/text/swipe` and read with `uiautomator dump`.

## New app

| # | Step (sprint README) | Result | Evidence |
|---|---|---|---|
| 2 | Today shows "Summer 13, Year 1 · Saturday" under "Today / Demo Farm", and "Alex" under "Birthdays today" with his loved gifts | **Pass.** Alex, then his 9 loved gifts (every `love` row for Alex in `GiftTastes.json`, Prismatic Shard … Stardrop Tea). Below: In season now (Fish 56, Forage 10, "Foraging bundle items only"), Shops closed (Fish Shop, Harvey's Clinic), "Where is everyone" with the time slider and a row per villager (Abigail at Pierre's General Store, Alex at the beach, …) | `today-1-summer13.png`, `today-2-sections.png` |
| 3 | **Next day**: "Summer 14, Year 1 · Sunday", Alex gone, stored date Summer 14 | **Pass.** "No birthdays today."; `Farm` row 2 = `14|summer|1`; farms 1 and 3 still Spring 1 | `today-3-summer14.png` |
| 4 | Tap a loved gift of Alex's on Today: item detail with "Report incorrect info"; tap it: a mail app or the "Email Not Available" dialog with subject "Stardew Guide: Incorrect info — Item: <name>" | **Pass.** Pearl opened (Mineral, Loved by, Needed for, Your status, **Report incorrect info**). With Gmail installed the report opens Gmail's compose (`ACTION_SENDTO`, `mailto:`; the emulator has no account, so Gmail shows its welcome tour). With Gmail disabled for one tap (`pm disable-user`, re-enabled right after) the dialog reads "Subject: Stardew Guide: Incorrect info — Item: Pearl" | `item-1-pearl-from-today.png`, `item-2-pearl-report-button.png`, `item-3-report-opens-gmail.png`, `item-4-report-dialog-subject.png` |
| 5a | Explore hub, search "pufferfsh": Pufferfish first; open it: Regular 200g … Iridium 400g, "Needed for" Specialty Fish Bundle | **Pass.** Only result "Pufferfish, Fish"; detail: Regular 200g, Silver 250g, Gold 300g, Iridium 400g; Needed for: Specialty Fish Bundle; **Report incorrect info** at the bottom | `search-explore-pufferfsh.png`, `item-5-pufferfish-from-search.png`, `item-6-pufferfish-report-button.png` |
| 5b | Villagers hub, search "abig": Abigail, villager route | **Pass.** "Abigail, Birthday Fall 13, Villager" first; opening it shows the S3 villager detail (Abigail, Fall 13, Schedule, Events (6), Gifts) | `search-villagers-villager.png`, `villager-abigail-from-search.png` |
| 5c | Checklists hub, search "cc": 31 bundles | **Pass.** 31 distinct bundle rows (30 Community Center bundles + The Missing Bundle) | `search-checklists-cc.png` |
| — | Each hub finds an item, a villager and a bundle | **Pass** on all four hubs with a search field (Explore, Villagers, Checklists, Farm; Today has none): "pufferfsh" → Pufferfish, "abig" → Abigail, "spring crops" → Spring Crops Bundle (Pantry) | `search-explore-pufferfsh.png` (Explore's item shot), `search-explore-{villager,bundle}.png`, `search-{villagers,checklists,farm}-{item,villager,bundle}.png` |

## Old app

| # | Step | Result | Evidence |
|---|---|---|---|
| 7 | Fresh install lists one default farm (ASV-103) | **Partial pass.** One `Farm` row (`1|Unnamed|Standard`) read back from the database after the fresh install: in this one run the first-launch insert race (Cause 2) did not happen, which does not prove it cannot. Cause 1 (a doubled list from the first `getFarms`) cannot be seen in this flow. `FarmRepositoryFirstLoadTest` covers both causes (`concurrentFirstLoadsInsertOneFarm` covers Cause 2). The screenshot shows the Community Center checklist, not the farm list; its "Unnamed Farm" header is hidden under the action bar (see Defects) | `old-1-fresh-install-one-farm.png` (Community Center checklist), DB read-back |
| 7 | Add, rename and delete farms on Edit Farms (ASV-102; ASV-106 **not exercised**, covered by `FarmsAdapterTest`) | **Pass for ASV-102.** Added farms got ids 2, 3, 4 (no id 0); renames "Demo", "Gamma", "Doomed" saved on the right rows; deleting "Doomed" (id 4, the selected farm, with 2 ticks) removed its row and its `tracker_progress` rows, and `SELECTED_FARM_ID` moved to 1, not the deleted id; renaming "Gamma" to "Gamma2" after the delete changed row 3 only. ASV-106's case (an action on a row below the deleted one, at a stale position) did not occur: the deleted farm was the last row and the rename was on the row above it | `old-2-edit-farms-after-delete-rename.png` |
| 7 | Tick items on each farm (ASV-101) | **Pass.** Community Center, Spring Foraging: Unnamed = Wild Horseradish; Gamma2 = Daffodil, then Dandelion after its rename; Demo = none. Ticking after the rename left the name "Gamma2" and type "Standard" unchanged | DB below |
| 7 | Restart (`am force-stop`, relaunch), every tick on the right farm | **Pass.** "Show Completed" on, each farm through the header arrows: Gamma2 = Daffodil, Dandelion; Unnamed = Wild Horseradish; Demo = none | `old-3-restart-gamma2.png`, `old-4-restart-unnamed.png`, `old-5-restart-demo.png` |
| 6 | Tick in the new app shows in the old screens without a restart (ASV-104, 107) | **Pass.** New app, Parsnip detail, "Your status": tick **Spring Crops Bundle** (row `2|ccStandard|spring-crops-bundle.(O)24|1`). Old app brought forward in the same process (pid 8431 throughout): Community Center shows Parsnip ticked, Spring Crops 1/4. Then untick in the old screen: the row is deleted, and the new app's Parsnip detail (same activity instance, brought to front) shows it unticked. Tick again in the new app and return to the **already open** old Community Center screen through Recents (same `MainActivity` record): Parsnip ticked | `live-1-new-parsnip-ticked.png`, `live-2-old-cc-parsnip-ticked.png`, `live-3-old-same-screen-ticked.png`. The untick half has no screenshot, only the database read-back (row deleted) |

Final database (`sqlite3`, after the demo):

```
== Farm (id|name|farmType|day|season|year|route)
1|Unnamed|Standard|1|spring|1|communityCenter
2|Demo|Standard|14|summer|1|communityCenter
3|Gamma2|Standard|1|spring|1|communityCenter
== tracker_progress (farmId|domain|entityId|completed|playerId)
1|ccStandard|spring-foraging-bundle.(O)16|1|
2|ccStandard|spring-crops-bundle.(O)24|1|
3|ccStandard|spring-foraging-bundle.(O)18|1|
3|ccStandard|spring-foraging-bundle.(O)22|1|
== selected farm
    <long name="FarmRepository_SELECTED_FARM_ID" value="2" />
```

## Defects and differences seen

- **Pre-existing defect, old Edit Farms (API 35):** the list is drawn under the action bar, so the first farm row ("Unnamed") is hidden and cannot be tapped to rename or delete. The Checklists header (farm arrows) has the same overlap: the arrows only respond below the bar. Same cause as backlog 2.12 (`targetSdkVersion 35` edge-to-edge, set in `6379f4e`, before the parity work; no sprint-2 change touches these layouts or the theme). Added to `docs/sprints/BACKLOG.md` (2.12 widened). Not fixed here.
- Today: "Jack Be Nimble, Jack Be Thick" (Alex's loved gift) has no sprite; "Prismatic Shard" is tagged "in season". Both come from the tables/iOS rules as ported; listed in the backlog to compare with iOS, not counted as defects.
- During the run the Play Store updated WebView and Play services twice, which killed the app process (`ActivityManager: Killing … due to installPackageLI`); the steps were repeated and the database showed every edit had been saved. Not an app defect.
- Each launch of the old app shows the Pro offer, and every third launch the review prompt (dismissed with **LATER**): existing behaviour (S8).
