# Sprint 3 exit demo

**Result: PASS, 9 of 9 steps.** The Villagers hub's five rows open real screens; Abigail's detail, "Gave as gift today", her Schedule with the weather filter, the friendship card (spouse, 14 of 14 hearts), Heart Events with Relevant now, the Friendship tracker and the Birthdays calendar behave as the sprint README's exit demo says; every write survives a kill and relaunch with the iOS domains and ids; the old Friendships tab is unchanged. No fix ticket filed. One observation outside Sprint 3 is recorded below (a fresh install has no farm row until the old app's Checklists tab opens).

Run 2 December 2026 on the emulator `Medium_Phone_API_35` (1080x2400, API 35), under the PROCESS emulator lock (taken at 02:58 after waiting for another holder, released at the end; emulator stopped). Screenshots are halved to 540x1200.

## Build

| APK | Source | Command |
|---|---|---|
| Debug | branch `claude/sprint-3-close` from `origin/master` `2b05568` (ASV-171, the last sprint-3 merge) | `ANDROID_HOME=$HOME/Library/Android/sdk JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home ./gradlew assembleDebug` |

Fresh install (`adb uninstall` first). Screens were driven with `adb shell input` and read with `uiautomator dump` through `ui.sh` (in this folder); launch commands as in the sprint 2 demo (`SplashActivity` for the old app, `ui.shell.ShellActivity` for "Try the new app").

## Fresh farm

The fresh install's database had **no `Farm` row** after opening the old app (it opened on Friendships) and the new shell: the shell showed its fallback name "Unnamed Farm" and Spring 1, and "Gave as gift today" was disabled (`VillagerDetailScreen` enables it only with a farm), with nothing written. Opening the old app's **Checklists** tab created the default farm (row `1|Unnamed|Standard|1|spring|1|communityCenter`, nothing ticked, no spouse). The demo then ran on that farm, from step 2. This is the old app's first-launch path (Sprint 2 ASV-103), not a Sprint 3 screen; the new shell's own farm creation is Sprint 6 (Farms list) and the S9 cut-over, so it is a backlog row (10.1.7), not a fix ticket.

## Steps

| # | Step (sprint README) | Result | Evidence |
|---|---|---|---|
| 1 | "Try the new app" → **Villagers**: the hub's five rows open real screens, none says "Coming soon" | **Pass.** Villagers (grid, "Romanceable" pill, Sort & filter), Gifts (gift list by category), Birthdays (Spring calendar), Heart Events and Friendship: real screens, empty with no farm yet (step 1 ran before the farm existed); rows shown in steps 5–6. "Coming soon" found 0 times on each | `step1-0-villagers-hub.png`, `step1-villagers.png`, `step1-gifts.png`, `step1-birthdays.png`, `step1-heart-events.png`, `step1-friendship.png` |
| 2 | Villagers grid → **Abigail**: birthday Fall 13, loves first; long-press a loved gift → **Gave as gift today** | **Pass.** Detail: "Fall 13", Schedule, Events (6); the gift list's first section is "Loves +80" (Amethyst, Prismatic Shard, Pufferfish …). Long-press Amethyst: the menu's "Gave as gift today" is enabled; tapped, it stores the stamp; a second long-press shows it disabled (already gifted today) | `step2-0-abigail-detail.png`, `step2-1-longpress-menu.png`, `step2-2-gave-amethyst.png`, `step2-3-menu-disabled-after-gift.png` |
| 3 | **Schedule** (before spouse): a season other than the farm's, Weather **Dry**: no "Rainy days" card; Weather **Rain**: "Rainy days (option 1)", "or (game picks)", "Rainy days (option 2)" | **Pass.** Farm season Spring; picked **Summer**, Mon. The sheet shows "Married to Abigail: No". Dry: one card "Summer" (9:00 AM Pierre's General Store, 11:00 AM Railroad, 2:00 PM The mountain, 5:30 PM Pierre's General Store). Rain: "Rainy days (option 1)" (9:00 AM Pierre's General Store), "or (game picks)", "Rainy days (option 2)" (9:00 AM Pierre's General Store, 2:00 PM Stardrop Saloon, 9:00 PM Pierre's General Store) | `step3-0-filter-dry.png`, `step3-1-summer-dry.png`, `step3-2-filter-rain.png`, `step3-3-summer-rain.png` |
| 4 | Abigail's friendship card: **Set as spouse**, hearts to 14: "14 of 14" | **Pass.** "Abigail is your spouse.", "Clear spouse", Events (7); fifteen taps on + from "not set" (the first sets 0): "Hearts: 14 of 14", + dimmed | `step4-spouse-14-hearts.png` |
| 5 | **Heart Events** (Relevant now on): Abigail's 14-heart event listed; tick her 2-heart event | **Pass.** Relevant now is the checked pill; Abigail's rows 2, 4, 6, 8, 10, 10, 14 hearts; ticking the 2-heart checkbox stores event `133` (Abigail's first event in `Villagers.json`, 2 hearts) | `step5-0-heart-events-relevant-now.png`, `step5-1-abigail-2-heart-ticked.png` |
| 6 | **Friendship**: Abigail shows "Gifted today", no gifts-this-week count for a spouse; tick talked-to | **Pass.** Before: "Abigail, 14 of 14 hearts, Gifted today, Loses points tonight" (no "x of 2 gifts this week"; every other villager shows "0/2"). After ticking: "Abigail, 14 of 14 hearts, Gifted today" | `step6-friendship-abigail-talked.png` |
| 7 | **Birthdays**: the calendar opens on the farm's season; tap a face → that villager's detail | **Pass.** Opens on Spring (Winter ← → Summer), faces on 4, 7, 10, 14, 18, 20, 26, 27; tapping Spring 14 opens Haley's detail (Spring 14, Schedule, Events (6)) | `step7-0-birthdays-spring.png`, `step7-1-haley-detail-from-calendar.png` |
| 8 | Kill and relaunch; copy the database with `-wal` and `-shm`; `sqlite3` lists the rows from steps 2–6 with the README's domains and ids | **Pass.** `am force-stop`, relaunch (new pid), copy, query: five rows, exactly the README's "Persisted names" (below) | `step8-query.sh`, `step8-output.txt` |
| 9 | Old app unchanged: the old Friendships tab opens and shows villagers (D11) | **Pass.** Villagers / Gifts / Birthdays sub-tabs, A-Z grid of portraits with the romance hearts. Its header row sits partly under the action bar on API 35: the known pre-existing BACKLOG 2.12, not new | `step9-old-friendships-tab.png` |

Step 7 ran on a Spring farm, so it does not show the calendar following a farm in another season: a later demo should use a non-Spring farm.

## Step 8 query

`docs/sprints/sprint-3/demo/step8-query.sh build/dbq8` (force-stop, relaunch, copy `STARDEW`, `STARDEW-wal`, `STARDEW-shm` with `adb exec-out run-as … cat databases/…`, then `sqlite3` on the Mac):

```
== app pid after relaunch: 6153
== Farm (id|name|day|season|year)
1|Unnamed|1|spring|1
== tracker_progress, Sprint 3 domains (farmId|domain|entityId|completed|intValue|textValue|playerId)
1|friendshipGifts|Abigail|0||0|
1|friendshipHearts|Abigail|0|14||
1|friendshipTalked|Abigail|1|||
1|spouse|current|0||Abigail|
1|villagerEventIds|133|1|||
```

| Step | Domain | Entity id | Slot | Matches README |
|---|---|---|---|---|
| 2 | `friendshipGifts` | `Abigail` | text `0` (absolute day 0 = Spring 1, Year 1) | yes |
| 4 | `spouse` | `current` | text `Abigail` | yes |
| 4 | `friendshipHearts` | `Abigail` | int 14 | yes |
| 5 | `villagerEventIds` | `133` | completed | yes |
| 6 | `friendshipTalked` | `Abigail` | completed | yes |

`playerId` is empty (the host), as for every per-player row on a one-player farm.
