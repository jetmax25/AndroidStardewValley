# Sprint 7b: Explore, part 2 (Cave Guide, Ginger Island)

**Status: closed** (23 December 2026; see "Closed" below).

The second half of MATRIX "Explore (S7)" (split: [../sprint-7a/README.md](../sprint-7a/README.md), decision 1). Ports iOS `CaveGuideFeature` (with the monster page's Mines rows and the `mines` / `deepestFloor` writer, deferred by S5 ASV-304) and `IslandFeature` (with Perfection's Golden Walnuts count and its "Ginger Island" route, deferred by S5 ASV-318 / ASV-320), and their `AppShell/AppShellCoordinator.swift` wiring at `034ccf35`.

Sprint 7b runs beside sprint 7a: a ticket starts as soon as every `Depends on` is merged, whichever sprint it is in (PROCESS "Sprints overlap"). Cross-sprint dependencies are written `S7a-ASV-5xx`; every screen ticket here needs S7a-ASV-500's placeholder route file. Every rule in [sprint 7a's LANES](../sprint-7a/LANES.md) ("Rules every sprint-7 ticket follows", which carries sprint 6a's) binds here too.

Status lives in each ticket; this README is updated only by the orchestrator at sprint close. Binding: `docs/parity/DECISIONS.md` (A11–A22), `docs/parity/PROCESS.md`. Lanes, shared files and persisted names: [LANES.md](LANES.md). Path shorthands, "About N lines" and the budget as in sprint 7a.

## Goal

On the new shell, the Explore hub's Cave Guide and Ginger Island rows open their iOS screens: the Cave Guide's root, the Mines home with its planner, floor browser, treasure list, resource finder and prep checklist, the Skull Cavern planner with Qi's targets, the Volcano Dungeon, the Forge and the secret areas; the monster page's Mines rows open their floor; the Mines' deepest floor feeds the Monsters screens; Ginger Island's walnut tracker with its co-op switcher, Parrot unlocks, Field Office, Journal Scraps and the Island Trader; Perfection counts Golden Walnuts from the tracker and opens Ginger Island from that row.

## Tickets

| Ticket | Title | Layer | Depends on | Status | PR |
|--------|-------|-------|------------|--------|----|
| [ASV-560](ASV-560-mines-tables.md) | Type the Mines floor, guild shop, prep and rules tables | data | — | done | #344 |
| [ASV-561](ASV-561-cave-area-tables.md) | Type the Skull Cavern, Qi target, Volcano, dwarf shop, Forge and secret-area tables, and load every Cave Guide table in one place | data | ASV-560 (`caveguide/MinesTables.kt`: `CaveGuideTables` carries `MinesTables`) | done | #347 |
| [ASV-562](ASV-562-cave-guide-domains-and-mines-progress.md) | Store the deepest Mines floor, dangerous mode and opened chests, and make the prep checks and today's luck daily | logic | — | done | #346 |
| [ASV-563](ASV-563-mines-planner.md) | Port the Mines planner: elevators, the next five floors, band changes, gear and the open date | logic | ASV-560 (`caveguide/MinesTables.kt`), ASV-562 (`caveguide/MinesProgress.kt`: `MinesState`) | done | #351 |
| [ASV-564](ASV-564-mines-home-model.md) | Build the Mines home model: deepest floor, next elevator, the next five floors, gear and the closed banner | logic | ASV-563 (`caveguide/MinesPlanner.kt`), ASV-561 (`caveguide/CaveGuideTables.kt`) | done | #356 |
| [ASV-565](ASV-565-floor-browser-and-treasure-models.md) | Build the floor browser and treasure list models, with focus on one floor | logic | ASV-564 (`caveguide/MinesFloorRow.kt`: the row and its builder) | done | #360 |
| [ASV-566](ASV-566-mines-resource-index.md) | Index where each item is found in the Mines: nodes, geodes, forage, chests and monster drops | logic | ASV-560 (`caveguide/MinesTables.kt`, `MinesFixtures`), ASV-562 (`caveguide/MinesProgress.kt`: `MinesState.clamp`) | done | #352 |
| [ASV-567](ASV-567-resource-finder-model.md) | Build the resource finder model: "I need…", quick chips, best floors and monster drops | logic | ASV-566 (`caveguide/MinesResourceIndex.kt`), ASV-564 (`caveguide/MinesHomeModel.kt`: the dangerous switch the test flips) | done | #361 |
| [ASV-568](ASV-568-prep-checklist-and-model.md) | Port the Mines prep checklist: suggested items, own lines, Reset and the daily clear | logic | ASV-560 (`caveguide/MinesTables.kt`: `MinePrepCategory`), ASV-561 (`caveguide/CaveGuideTables.kt`), ASV-562 (`caveguide/CaveGuideDomains.kt`, the daily registration) | done | #355 |
| [ASV-569](ASV-569-cave-guide-root-and-mines-home.md) | Build the Cave Guide root and the Mines home screen | ui | S7a-ASV-500 (`ui/caveguide/CaveGuideRoutes.kt` placeholders, `ui/explore/ExploreNavGraph.kt` `ExploreDependencies`), ASV-564 (`caveguide/MinesHomeModel.kt`) | done | #367 |
| [ASV-570](ASV-570-floor-browser-treasure-and-monster-floors.md) | Build the floor browser and treasure screens, and open a floor from the monster page's Mines rows | ui | S7a-ASV-500 (`ui/caveguide/CaveGuideRoutes.kt`: `floor(tab, area, floor)`), ASV-569 (`ui/caveguide/CaveGuideRoutes.kt` placeholders for `floors` and `treasure`; `ui/caveguide/MinesFloorRow.kt`), ASV-565 (`caveguide/FloorBrowserModel.kt`, `TreasureListModel.kt`), S7a-ASV-537 (`ui/monsters/MonstersRoutes.kt`: edited there first) | done | #369 |
| [ASV-571](ASV-571-resource-finder-and-prep-screens.md) | Build the resource finder and prep checklist screens | ui | S7a-ASV-500 (`ui/caveguide/CaveGuideRoutes.kt`), ASV-570 (`ui/caveguide/CaveGuideRoutes.kt`, chain #2), ASV-567 (`caveguide/ResourceFinderModel.kt`), ASV-568 (`caveguide/PrepChecklistModel.kt`) | done | #371 |
| [ASV-572](ASV-572-skull-cavern-planner-and-kit.md) | Port the Skull Cavern run planner and store the last kit and today's luck | logic | ASV-561 (`caveguide/CaveAreaTables.kt`: `LuckTier`, `SkullCavernPlannerConstants`, `QiFloorTarget`; `CaveAreaFixtures`), ASV-562 (`caveguide/CaveGuideDomains.kt`: `skullCavern`, `skullLuck`, the daily registration) | done | #354 |
| [ASV-573](ASV-573-skull-cavern-model.md) | Build the Skull Cavern planner model: counts, luck, the estimate card and Qi's targets | logic | ASV-572 (`caveguide/SkullCavernRunPlanner.kt`, `SkullCavernProgress.kt`), ASV-562 (`caveguide/MinesProgress.kt`: the deepest floor for the locked banner) | done | #363 |
| [ASV-574](ASV-574-skull-cavern-screen.md) | Build the Skull Cavern planner screen | ui | S7a-ASV-500 (`ui/caveguide/CaveGuideRoutes.kt`), ASV-571 (`ui/caveguide/CaveGuideRoutes.kt`, chain #3), ASV-573 (`caveguide/SkullCavernModel.kt`) | done | #372 |
| [ASV-575](ASV-575-volcano-forge-and-secret-area-engines.md) | Store reached Volcano floors and opened secret areas, and browse the Forge | logic | ASV-561 (`caveguide/CaveAreaTables.kt`, `CaveAreaFixtures`), ASV-562 (`caveguide/CaveGuideDomains.kt`: `volcano`, `caveAreas`) | done | #353 |
| [ASV-576](ASV-576-volcano-model.md) | Build the Volcano Dungeon model: floors, features, the Forge line, the dwarf shop and the Ginger Island banner | logic | ASV-575 (`caveguide/VolcanoProgress.kt`) | done | #359 |
| [ASV-577](ASV-577-forge-and-secret-area-models.md) | Build the Forge and secret-area list models | logic | ASV-576 (`caveguide/CaveAreasText.kt`: `CaveAreaAction`, target names), ASV-575 (`caveguide/ForgeBrowser.kt`, `CaveSecretAreasChecklist.kt`) | done | #365 |
| [ASV-578](ASV-578-volcano-screen.md) | Build the Volcano Dungeon screen | ui | S7a-ASV-500 (`ui/caveguide/CaveGuideRoutes.kt`), ASV-574 (`ui/caveguide/CaveGuideRoutes.kt`, chain #4), ASV-576 (`caveguide/VolcanoModel.kt`) | done | #373 |
| [ASV-579](ASV-579-forge-and-secret-area-screens.md) | Build the Forge and secret-area screens | ui | S7a-ASV-500 (`ui/caveguide/CaveGuideRoutes.kt`), ASV-578 (`ui/caveguide/CaveGuideRoutes.kt`, chain #5; `ui/caveguide/CaveAreaRow.kt`), ASV-577 (`caveguide/ForgeModel.kt`, `SecretAreasModel.kt`) | done | #374 |
| [ASV-580](ASV-580-island-tables-progress-and-source.md) | Load the Ginger Island tables, its progress rules and the island's one source | logic | — | done | #345 |
| [ASV-581](ASV-581-walnut-tracker-model.md) | Port the walnut tracker's model: counter, rows, solutions, grouping and the root's browse rows | logic | ASV-580 | done | #350 |
| [ASV-582](ASV-582-parrot-unlocks-and-journal-scraps-models.md) | Port the Parrot unlocks and Journal Scraps models | logic | ASV-580, ASV-581 (two iOS cases drive both screens) | done | #357 |
| [ASV-583](ASV-583-field-office-model.md) | Port the Field Office model: donations per slot and each collection's walnut reward | logic | ASV-580 | done | #349 |
| [ASV-584](ASV-584-island-trader-calculator-and-model.md) | Port the Island Trader calculator and its model | logic | ASV-580 | done | #348 |
| [ASV-585](ASV-585-walnut-row-chips-and-counter-card.md) | Draw the walnut row, the item chips, the chip flow and the counter card | ui | ASV-581 | done | #358 |
| [ASV-586](ASV-586-ginger-island-root-screen-and-routes.md) | Build the Ginger Island root: the walnut tracker on every tab, its co-op switcher and its group's one source | ui | ASV-581, ASV-585, S7a-ASV-500 (`ui/island/IslandRoutes.kt` placeholder, `ExploreDependencies`) | done | #364 |
| [ASV-587](ASV-587-parrot-unlocks-field-office-and-journal-scraps-screens.md) | Build the Parrot unlocks, Field Office and Journal Scraps screens | ui | ASV-582, ASV-583, ASV-586 (`ui/island/IslandRoutes.kt` chain: 586 → 587 → 588) | done | #368 |
| [ASV-588](ASV-588-island-trader-screen.md) | Build the Island Trader screen | ui | ASV-584, ASV-585 (`IslandChip`), ASV-587 (`ui/island/IslandRoutes.kt` chain: 586 → 587 → 588) | done | #370 |
| [ASV-589](ASV-589-perfection-golden-walnuts.md) | Count Perfection's Golden Walnuts, and open Ginger Island from them | ui | ASV-580 (`IslandCounter`, `IslandDomains`, `IslandTables`), ASV-586 (the island root behind the route), S7a-ASV-500 (`ui/island/IslandRoutes.kt`'s `island(tab)`), S7a-ASV-536 (`perfection/PerfectionCalculator.kt`, `ui/perfection/PerfectionScreen.kt`, `PerfectionScreenTest`: BACKLOG 13.4.4, 14.3.5 first), S7a-ASV-534 (`perfection/PerfectionTrackers.kt`) | done | #366 |
| [ASV-590](ASV-590-cave-guide-locks-in-the-teardown-check.md) | Add the Cave Guide's three process-wide locks to the teardown lock check | infra | S7a-ASV-534 (`test/…/testing/RoomTestDb.kt`, `test/…/testing/RoomTestDbTest.kt`: the last sprint-7a writer of both, after S7a-ASV-525's check and S7a-ASV-535's maps), ASV-562 (`caveguide/MinesProgress.kt`: `MinesProgress.lockFor`), ASV-568 (`caveguide/MinesPrepChecklist.kt`: `MinesPrepChecklist.lockFor`), ASV-572 (`caveguide/SkullCavernProgress.kt`: `SkullCavernProgress.lockFor`) | done | #362 |

31 tickets: Cave Guide 20 (ASV-560–579), Ginger Island 10 (ASV-580–589), and ASV-590 (the Cave Guide's locks in sprint 7a's teardown check, added at the gate review). Re-budgeted over about 500 iOS lines, each with its reason in its Decisions table: ASV-561 (about 680: the table types and one loader belong together), ASV-572 (about 535), ASV-573 (about 630), ASV-574 (about 560), ASV-580 (about 585), ASV-581 (about 590: one iOS class).

## Exit demo (run by the orchestrator, PROCESS "Sprint exit")

On the emulator (`Medium_Phone_API_35`, PROCESS emulator lock; debug build, "Try the new app"), fresh install. Restart before any untick.

1. **Cave Guide**: Explore → **Cave Guide** → bar "Cave Guide"; rows "The Mines", "Skull Cavern", "Volcano Dungeon", "Forge", "Secret areas" (screenshot).
2. **The Mines**: first Checklists → **Monsters** → **Stone Golem** (floors 31–39 only) reads "Not reached yet" (screenshot). Then Explore → **Cave Guide** → **The Mines** → set **Jump to elevator** to `Floor 35`, tap **+** twice → "Deepest floor reached: 37", "37 / 120", "Next elevator: floor 40 — 3 floors to go"; Next floors "Floor 36" … "Floor 40" and "New area ahead: Frozen from floor 40". Checklists → **Monsters** → **Stone Golem** no longer reads "Not reached yet"; **Metal Head** (floors 81–119 only) still reads "Not reached yet" (screenshot).
3. **Monster page → floor**: Monsters → **Shadow Brute** → its "The Mines · Floors 81–119" row → a "Floor browser" page with "Floor 81" expanded; Back → its "Elsewhere" row has no chevron and tapping it does nothing. Monsters → **Serpent** → its Skull Cavern row has no chevron and tapping it does nothing (screenshot).
4. **Skull Cavern**: with luck "Ordinary luck", Staircase 10, Bomb 6 → "Estimate: Floor 14", "Pack at least 2 servings of food for this depth", three Qi rows each "Short"; then choose luck **Lucky day** → "Estimate: Floor 16" (12 cherry-bomb equivalents ÷ 2 per floor = 6, plus 10 staircases; iOS `SkullCavernScreenTests.swift:290`); Today → **Next day** → back on Skull Cavern: luck reads "Ordinary luck" again and the counts stay Staircase 10, Bomb 6 (screenshot).
5. **Volcano, Forge, secret areas**: tick Volcano floor 5 and one secret area; restart → both still ticked; Forge → the **Pickaxe** pill under "Applies to" narrows the list to enchantments for a pickaxe; leave and return → the pill is still chosen (`caveGuide.forge` extra `appliesTo`) (screenshot).
6. **Ginger Island**: Explore → **Ginger Island** → "Found 0 of 130 walnuts" and "Qi's Walnut Room: 0 / 100"; tick the walnut titled "Clint can crack something golden for you." (under "Anywhere"; its item button reads "Golden Coconut", its id is `golden-coconut`) → "Found 1 of 130 walnuts"; **Island Trader** → the trade picker shows "Banana Pudding recipe" (the first row of the shipped `IslandTraderTrades.json`, `banana-pudding-recipe`) and the forward card reads "Give 30 Bone Fragment · 1 trade"; that trade's row reads "Give 30 Bone Fragment · Get 1" (screenshot).
7. **Perfection**: Checklists → **Perfection** → the row "Golden Walnuts found" reads "1 / 130 · 0%" (the percent is rounded down; not "Unavailable"); tapping it opens Ginger Island on the Checklists tab (screenshot).
8. **Co-op**: Farm Settings → **Add Player** `Sam`; the Ginger Island root's bar shows the switcher, the Cave Guide root's the Shared badge. On the Ginger Island root choose Sam → **Journal Scraps** (its bar shows the farm line and no switcher) → tick scrap 1 → Back → on the root choose the host → **Journal Scraps** → scrap 1 is unticked (per-player); the walnut ticked in step 6 shows for both players on the root (shared) (screenshots).
9. Restart the app; every write above persisted. Cave Guide → **The Mines** → the **Prep checklist** row → tick the first item under "Food"; Skull Cavern: choose luck **Lucky day**. Copy the database (`-wal`, `-shm` too) and run the `sqlite3` query (output committed): the `mines`, `skullCavern`, `volcano`, `caveAreas`, `walnuts` and `journalScraps` rows with the names in LANES "Persisted names", one `minesPrep` `item.<id>` row and one `skullLuck` `luck.good` row. Today → **Next day**; copy and run the same query again (output committed): the `minesPrep` item row and the `skullLuck` row are gone, every other row is unchanged.
10. Old app screens unchanged (D11) (screenshot).

**Result (22 December 2026): steps 1 to 10 pass**, on `Medium_Phone_API_35` (headless) with the debug APK from `65691643` on a fresh install. The first restart of step 9 ended in a start-up ANR with the host's one-minute load average at 235 about two minutes later; the retry at about 35 started and the step passed (BACKLOG 16.1.10). Step 10 checked two old screens only (Friendships, Community Center). CI on `master` `65691643` (run 51233257514) failed one test, fixed by close-out part 1 (#375). Steps 6 and 7 were reworded above to match the app and iOS. Evidence: [demo/demo.md](demo/demo.md).

## Deferred (named so the MATRIX rows tick only for what ships)

| Item | Where | Why |
|---|---|---|
| Ad-hook counts of iOS's check-offs (treasure, prep, Volcano floor, secret area, walnut and unlock boxes); iOS's split between check-offs and plain edits (the Skull Cavern kit and luck, a prep line's removal, Reset, steppers) | S8 | No check-off hook until S8 (BACKLOG 8.3.6, 10.5.1); each write carries a comment naming which it is (7a LANES rule 17). |
| The resource finder's deep link `makeResourceFinder(itemId:)` | — (not ported) | iOS's AppShell never calls it (`MinesFinderPrepScreenTests.swift:263` recorded as not ported in ASV-567). |
| Voice Control input labels (`accessibilityUserInputLabels`) | — | No Android API; recorded in the screen tickets. |
| Goal Planner's Qi's Walnut Room goal, the Perfection widget | S8 | Pro features. |
| Walnut save import | — | iOS never applies walnuts (`Packages/SaveImport/Sources/SaveImport/FarmImportDiff.swift:263-267`); Android's preview keeps its information row. |
| Localization tests of both packages | S9 | D9. |
| Layout, copy, accessibility polish | S9 | Alpha fence. |

## Closed

Every ticket above is merged: 31 tickets, 31 PRs (#344 to #374; the PR column maps each). Close-out part 1 (#375) carried the BACKLOG rows, ticket statuses and small test and doc fixes; this close-out (part 2) adds the exit demo, the MATRIX ticks and this section. MATRIX ticks the two S7b rows: Ginger Island and Cave guide (the Deferred table above names what each leaves for S8 and S9). Follow-ups: `docs/sprints/BACKLOG.md` section 16.

## Open product questions

None. Every choice follows iOS at `034ccf35` (D1) or is engineering recorded in the tickets' Decisions tables.

## Decisions taken by agents

| Decision | Why |
|---|---|
| 1. Sprint 7b holds the Cave Guide and Ginger Island (sprint 7a decision 1). | The two largest S7 features; each waits on 7a only for ASV-500's route file and three 7a backlog tickets that touch the files they hook into. |
| 2. The Cave Guide splits into four lanes that run in parallel where their files allow: tables (T), Mines (M), Skull Cavern (S), Volcano / Forge / secret areas (V); one route file `ui/caveguide/CaveGuideRoutes.kt` is edited by the screen tickets in one chain, 569 → 570 → 571 → 574 → 578 → 579. | One owner per file per stage; the models build in parallel behind the chain. |
| 3. ASV-562 writes the `mines` domain (`deepestFloor`, `dangerousMode`, `treasure.<floor>`) as iOS `MinesProgress.swift` does, and points `monsters/MonsterReach.kt`'s constants at it, so the Monsters screens read the deepest floor the Cave Guide writes. `minesPrep` and `skullLuck` become daily domains (`farm/DailyDomainRegistrations.kt`), cleared by Next day as iOS. | MATRIX Cave guide row (the writer deferred by S5 ASV-304); D1. |
| 4. The monster page's Mines rows push `CaveGuideRoutes.floor(tab, "mines", floor)` (ASV-570, after S7a-ASV-537 on the monster files); a Skull Cavern or Volcano row opens nothing, as iOS `makeFloor` returns nil for any area but the Mines. | D1 (`AppShellCoordinator.swift:559-569`). |
| 5. Co-op chrome: the Cave Guide root shows the Shared badge (every cave domain is shared in `farm/ProgressScope.kt` and iOS `ProgressScope.swift`); the Ginger Island root shows the switcher (`journalScraps` is per-player). Writes go through `ChecklistPlayer.forWrite` (A20). | Sprint 7a decision 4. |
| 6. Ginger Island's "Show solutions" extra is the same key and value as Secret Notes' (`spoilers.showAll` = `on`, `secretnotes/SecretNotesListModel.kt:299-301`), on the list `island.walnuts`. | iOS gate G1 shares it (`IslandViewModels.swift:107-112`). |
| 7. Perfection's Golden Walnuts (ASV-589) counts the shared `walnuts` rows as iOS `PerfectionCounts.swift` does and opens `IslandRoutes.island(ShellTab.Checklists)` from `PerfectionDestinations.route` (Perfection draws on the Checklists tab only); it lands after S7a-ASV-536 and S7a-ASV-534, which edit the same Perfection files; `ui/perfection/PerfectionRoutes.kt` is not edited. | ASV-473's pattern (Obelisks, Golden Clock); one owner per file. |
| 8. No question for The Developer. | PROCESS "Escalation". |
