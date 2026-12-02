# Sprint 3: Villagers hub

Replaces the five "Coming soon" rows of the new shell's **Villagers** hub (`ui/shell/ShellHubs.kt`, `ShellHubs.villagers`) with the iOS features at `034ccf35`: Villagers (grid, detail, marriage, children), Gifts (with "Gave as gift today"), Birthdays, Heart Events (choices, Mark Seen) and Friendship (hearts, gifts this week and today, talked-to, decay warning), plus each villager's Schedule (season, weekday, weather, all 34 villagers), reached from the villager detail as on iOS.

Status lives in each ticket file; this README is updated only by the orchestrator at sprint close. Binding: `docs/parity/DECISIONS.md`, `docs/parity/PROCESS.md`. Lanes and file ownership: `LANES.md`.

**Closed 2026-12-02: all 20 tickets merged** (ASV-160 to 177, plus ASV-178 and ASV-179, added during the sprint: the villager detail test flake, and the art cache's pending count, BACKLOG 2.3). Exit demo: **pass, 9 of 9 steps**, no fix ticket ([demo/README.md](demo/README.md)). MATRIX: the six S3 rows ticked; "show on map" moved to the S7 "Map + pins" row (Deferred, below). Follow-ups: `docs/sprints/BACKLOG.md` section 10.

Paths below shorten `app/src/main/java/com/pickledgames/stardewvalleyguide/` to `…/` and `app/src/test/java/com/pickledgames/stardewvalleyguide/` to `test/…/`.

| Ticket | Title | Layer | Depends on | Status | PR |
|--------|-------|-------|------------|--------|----|
| ASV-160 | Read the marriage and children tables, and check the villager tables against iOS | data | S2 ASV-120 | done | #59 |
| ASV-161 | Store friendship like iOS: hearts, spouse, dating, talked-to and gifts | logic | ASV-160, S2 ASV-121 | done | #65 |
| ASV-162 | Store heart events seen and port the iOS event gating | logic | ASV-161 | done | #70 |
| ASV-163 | Port the iOS schedule resolver and schedule screen model | logic | ASV-160, ASV-161, ASV-165 | done | #76 |
| ASV-164 | Port the Villagers, Gifts and Birthdays list models | logic | ASV-160 | done | #66 |
| ASV-165 | Save list choices and port the Sort & filter menu model | ui | S2 ASV-127, S2 ASV-128 | done | #72 |
| ASV-166 | Add the tile grid with a long-press menu, the heart meter and the hearts stepper | ui | ASV-165, S2 ASV-127, S2 ASV-128 | done | #78 |
| ASV-167 | Add the Villagers tab's navigation graph | ui | ASV-165, S2 ASV-131 | done | #80 |
| ASV-168 | Build the Villagers grid | ui | ASV-164, ASV-166, ASV-167, ASV-177 | done | #90 |
| ASV-169 | Build the villager detail with inline gifts and "Gave as gift today" | ui | ASV-161, ASV-168, S2 ASV-127 | done | #92 |
| ASV-170 | Add the friendship and marriage cards and the Children screen to the villager detail | ui | ASV-166, ASV-169, ASV-175, S2 ASV-127 | done | #94 |
| ASV-171 | Build the Gifts list | ui | ASV-164, ASV-166, ASV-167, ASV-177, S2 ASV-131 | done | #150 |
| ASV-172 | Build Birthdays: the season calendar and its list | ui | ASV-164, ASV-168, ASV-177 | done | #97 |
| ASV-173 | Build Heart Events: the list and the event page | ui | ASV-162, ASV-166, ASV-169, ASV-177, S2 ASV-127, S2 ASV-143 | done | #134 |
| ASV-174 | Build the villager Schedule screen | ui | ASV-162, ASV-163, ASV-169, ASV-177 | done | #138 |
| ASV-175 | Port the friendship models: tracker list, tracker editor and villager relationship | logic | ASV-161, ASV-164, ASV-165 | done | #79 |
| ASV-176 | Build the Friendship tracker and its villager page | ui | ASV-166, ASV-167, ASV-169, ASV-175, ASV-177, S2 ASV-127 | done | #145 |
| ASV-177 | Add the Sort & filter sheet | ui | ASV-165, ASV-166 | done | #89 |
| ASV-178 | Stop the villager detail tests flaking (added during the sprint) | logic | — | done | #115 |
| ASV-179 | Keep the art cache's pending count balanced (added during the sprint; BACKLOG 2.3) | logic | — | done | #131 |

`S2 ASV-1xx` are Sprint 2 tickets (plan: `docs/sprints/sprint-2/`, PR #49): ASV-120 (item graph, public `typedTable`), ASV-121 (daily reset, `DailyDomainRegistrations`), ASV-127 (plain button, switch), ASV-128 (backdrop; orders the shared catalog files), ASV-143 (search routing), ASV-131 (universal item detail, `item/{id}`, `villager/{name}` and `villager/{name}/schedule` on every tab, shell `openItem`, `GuideData` binding). Sprint 2 in turn depends on ASV-161, 162, 163 and 166 here: their public APIs stay as specced, and they run first (LANES.md).

## Deferred

| Item | Where it goes | Why |
|---|---|---|
| "Show on map" on the villager detail (MATRIX Villagers row) | Sprint 7 Map ticket; `VillagersDependencies.showOnMap` is a nullable hook from ASV-167, null until then (as iOS hides the link when it resolves nil) | Needs the map; BACKLOG 5.11. At Sprint 3 close the orchestrator moves "show on map" out of the Villagers MATRIX row into the S7 "Map + pins" row, so the Villagers row is ticked only for what shipped. |
| Heart events in global search | Sprint 2 ASV-141 (provider), ASV-143 (routes it to Coming soon); ASV-173 points `heartEvent` results at `event/{id}` in `ui/search/SearchRouting.kt` (one line, after S2-143) | iOS opens the event page (`AppShellCoordinator.swift` `openSearchResult`). |
| Tablet two-pane villager detail (`openDetailBeside`) | Sprint 9 | D5 tablet layout. |

## Persisted names (identical to iOS; never change)

| Domain (`tracker_progress.domain`) | Entity id | Slot | Scope | iOS source |
|---|---|---|---|---|
| `friendshipHearts` | Villagers id (`Abigail`) | int 0…14 (nil = not set) | per-player | `TrackerProgress.swift` |
| `spouse` | `current` | text = Villagers id | per-player | `TrackerProgress.swift`, `Friendship.swift` |
| `friendshipTalked` | Villagers id | completed (daily) | per-player | `Friendship.swift` |
| `friendshipGifts` | Villagers id | text = comma-separated absolute-day stamps | per-player | `Friendship.swift` |
| `friendshipDating` | Villagers id | text `on` | per-player | `Friendship.swift` |
| `villagerEventIds` | heart event id (`133`) | completed | per-player | iOS keeps the host's in `SDFarm.villagerEventIds` and every other player's in tracker rows of this exact domain (`ProgressScope.swift` `FarmProgressColumn`) |

Saved list ids (display choices, ASV-165): `villagers` (extra `romance`), `gifts`, `gifts.villager`, `events` (extra `relevantNow`), `birthdays`, `friendship` (extras `relevantNow`, `needsAttention`). Each ticket cites the iOS constant.

## Lanes

See `LANES.md`. At most **2** Sprint 3 implementers at once. That share and the cross-sprint file claims come from the PROCESS "Parallelism" edit in the Sprint 2 plan (PR #49); **no Sprint 3 ticket is dispatched before that PROCESS text is on `master`**.

Start: every first ticket waits on Sprint 2 (ASV-160 on ASV-120, ASV-165 on ASV-127/128, ASV-161 on ASV-121). Order: LANES.md.

## Exit demo (run by the orchestrator, PROCESS "Sprint exit")

On the emulator (`Medium_Phone_API_35`, under the lock), a debug build of the sprint-end `master`, evidence in `docs/sprints/sprint-3/demo/`:

1. Open "Try the new app" → **Villagers** tab: the hub's five rows open real screens, none says "Coming soon" (screenshot of each).
2. Villagers grid → **Abigail**: detail shows birthday Fall 13, loves first; long-press a loved gift → **Gave as gift today** (screenshot).
3. **Schedule** from Abigail's detail (before she is spouse, so "Married to Abigail" is off): pick a season pill other than the farm's own, Weather **Dry**: no "Rainy days" card; then Weather **Rain**: the cards read "Rainy days (option 1)", "or (game picks)", "Rainy days (option 2)" (`Schedules.json` priority-12 group; two screenshots).
4. Back on Abigail's friendship card: tap **Set as spouse**, then set hearts to 14; Hearts reads "14 of 14" (screenshot).
5. **Heart Events** (Relevant now on, the default): Abigail's 14-heart event is listed (she is spouse with 14 hearts); tick her 2-heart event (screenshot).
6. **Friendship**: Abigail's row shows "Gifted today", gifts this week 1/2 is not shown for a spouse, tick talked-to (screenshot).
7. **Birthdays**: calendar opens on the farm's season; tap a face → that villager's detail (screenshot).
8. Kill and relaunch the app: copy the database out with its `-wal` and `-shm` files (`adb exec-out run-as … cat databases/<db>`, `<db>-wal`, `<db>-shm`; Room uses WAL), and `sqlite3` lists the rows from steps 2–6 with the domains and ids in the table above (query and output committed).
9. Old app screens unchanged: the old Friendships tab opens and shows villagers (screenshot; D11).
