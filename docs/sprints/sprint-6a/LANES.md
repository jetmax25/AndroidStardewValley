# Sprint 6a lanes

Routing (ASV-400), farms (401–403, 406), co-op (404–405, 407, 411–414), content packs (408–410), FarmCalc and Crops (415–424), Notes & to-dos (425–431) and the backlog tickets (440–451). A ticket starts only when every `Depends on` is merged; two tickets that edit one file never run at once (PROCESS "Parallelism"). Up to **5** implementers at once across sprints 6a and 6b.

Paths: `…/` = `app/src/main/java/com/pickledgames/stardewvalleyguide/`; tests `test/…/` = `app/src/test/java/com/pickledgames/stardewvalleyguide/`; goldens under `app/src/test/screenshots/`. iOS citations are `StardewValleyGuide` at `034ccf35`.

## Rules every sprint-6 ticket follows (sprint-5 lessons)

Each implementer dispatch carries these, beside PROCESS "Screen rules (ui tickets)". A reviewer treats a breach of 1–3 as blocking (DECISIONS A14, A19 and the blocking bar's "ticked box without evidence").

1. **One owner per file per stage.** A file is edited by one ticket at a time, in the order the tables below give. A shared helper is never moved or renamed while another ticket's PR that uses it is open: the move is its own ticket, listed under "Single-writer hotspots". A file a ticket must touch outside its Files line is recorded (PROCESS "Edits outside the ticket") and claimed before the next dispatch.
2. **Every lock or read-modify-write has a test that fails without it.**
   - The write decides from a **fresh read inside the lock** (or the Room transaction), never from state the screen drew.
   - The lock is **process-wide per farm (and per player for a per-player domain)**: a `companion object` map of `Mutex` keyed by `farmId` (and `playerId`), as `SkillsProgress.lockFor` (ASV-446 moves the stepper onto it), never a `Mutex` per model or source instance. Two screens on two tabs share it.
   - The test runs the two writers on **two real threads** (`Dispatchers.IO` or a two-thread executor), never on one single-threaded dispatcher, which hides the race: **`RoomTestDb.io` is one thread** (`RoomTestDb.kt` about lines 48–71), so every `FarmStore` a race test uses is built with `io = Dispatchers.IO` (or over a database the test opens itself), never with `io = RoomTestDb.io`, which would queue the second writer behind the first; and makes the interleaving certain with a gate: a Room query callback that holds each read until both writers have read (`HeartEventsModelRoomTest.twoTogglesOnTwoThreadsEndWhereTheyBegan`, about lines 166–210). The close-out records how the test failed with the lock removed.
3. **A14 holders: one source per farm id.** A group holder keys its source on `currentFarm().map { it?.id }.distinctUntilChanged()` (and, once ASV-405 lands, the viewed player id the same way), so a day change or a rename never rebuilds the source. The holder itself is remembered once per screen (A14); an every-tab page off its group's graph holds its own per-entry source (A18).
4. **Goldens are exact on Linux.** Sprites draw at tie-free sizes (whole multiples of the art, `FilterQuality.None`), so the Mac and Linux CI render the same pixels; no golden threshold is raised to pass.
5. **An every-tab page never pushes a tab-only route.** Every S6 route is registered on every tab (README decision 3) and is built with the tab it is pushed on (`FarmRoutes.*(tab, …)`); route tests assert `ShellNavigator.currentRoute()`.
6. **A list draws only its header while it loads** (ASV-332's one-step rule, `StardewList.kt` KDoc after ASV-440); a loaded list with no rows draws its empty-state row, never the header alone.
7. **The Report button** is `StardewBarTitle(onReport = …)` / `StardewReportButton`. In sprint 6a only the crop page reports (`CropDetailViewController.swift:247-249`, "Crop: <name>"); no other S6 iOS screen is a `ReportableScreen`.
8. **The merge-base diff rule (A19)** before every push, in the PR body and in every review.
9. **Cite by content.** Ticket line numbers were read on `83825602` and go stale; the function, string or test named beside them is the reference. A ticket that finds the line moved uses the content and records it.
10. **Persisted text is iOS's bytes.** JSON written to a `text` slot uses iOS's keys, sorted, with nil keys left out, and `/` escaped as `\/` (Swift's `JSONEncoder` with `.sortedKeys` and its default slash escaping; Moshi does not escape it, so the encoder does); a test pins the exact text of one stored row. New UUIDs are upper case, as `UUID().uuidString`.
11. Tests never read the iOS repo; fixtures a test needs are copied into `app/src/test/resources/` by the ticket.
12. **Every S6 model takes the player.** A model or store that reads a per-player domain (`professionToggles`, `toolUpgrade`, `renovation`) takes `playerId` (default `ProgressScope.HOST`) and keys its source on it, so sprint 6b's ASV-481 mounts the switcher on Crops, Machines, Animals and Buildings by passing the viewed player, with no model edit. **Superseded at the sprint-6a close (review of #256):** a model reads the per-farm `coop.viewedPlayer(farmId)` flow and each write looks up `CoopPlayers.viewedPlayerId(farmId)` at write time (README decision 9), through sprint 6b's ASV-496 helper; never `ShellEnvironment.viewedPlayer.value`, never a player captured when the source was built.
13. **One write path for the farm row.** Farm Settings, the co-op player count, Next day and the 6b import write the farm context only through ASV-401's `FarmStore.updateContext(farmId) { ctx -> … }`, deciding from the `ctx` it hands them (README decision 18).

## Tickets

| Ticket | Title (short) | Layer | Depends on | Lane |
|---|---|---|---|---|
| ASV-400 | Farm hub rows, every-tab farm routes, search kinds, Crops details | ui | — | R |
| ASV-401 | FarmStore: create, edit, delete, select; first-farm insert (11.1.6) | logic | — | F |
| ASV-402 | Farms list + editor; pop other tabs on farm switch (11.1.2) | ui | 400, 401 | F |
| ASV-403 | Farm Settings: Date, Farm, Content Packs | ui | 400, 401, 402, 408 | F |
| ASV-404 | Co-op roster records, read, checks, player count | logic | — | C |
| ASV-405 | Co-op players service; viewed player in the shell | logic | 401, 404 | C |
| ASV-406 | Farm Settings Co-op section | ui | 403, 405 | F |
| ASV-407 | Player switcher, Shared badge, bar slot; pop on player switch | ui | 402, 405, 449 | C |
| ASV-408 | Pack discovery and merge; fixtures hidden; standard bundles (5.6, 8.3.8) | logic | — | PK |
| ASV-409 | Apply the farm's packs; calendar, birthdays, Today, search follow (8.2.5) | logic | 405, 408 | PK |
| ASV-410 | Pack villager initials avatar | ui | 407, 409, 430 | PK |
| ASV-411 | Switcher on Today + Villagers; farm line; friendship one read (10.1.8, 10.2.8) | ui | 407, 410, 429, 441 | V |
| ASV-412 | Switcher/badge on S4 Checklists; raccoon any player; farm line (10.1.8) | ui | 407, 431, 441, 444 | CK4 |
| ASV-413 | Switcher on S5 Checklists; farm line, first-frame title (10.1.8, 11.1.4) | ui | 407, 414, 445, 446, 447 | CK5 |
| ASV-414 | Co-op Perfection: highest player | logic | 405, 441, 448 | CK5 |
| ASV-415 | FarmCalc catalog, growth, harvest planner | logic | — | K |
| ASV-416 | Machine recipe rows, profit calculator | logic | 415 | K |
| ASV-417 | Machine chain calculator, best use | logic | 416 | K |
| ASV-418 | Plantings store, crops ready on Today | logic | 415 | K |
| ASV-419 | Crops list model | logic | 415, 418 | K |
| ASV-420 | Crops list | ui | 400, 419 | K |
| ASV-421 | Crop page, fruit tree page, Crops details | ui | 420 | K |
| ASV-422 | Harvest calculator model; Artisan/Tiller single writes | logic | 416, 417, 418, 419, 446 | K |
| ASV-423 | Harvest calculator | ui | 421, 422 | K |
| ASV-424 | My plantings | ui | 423 | K |
| ASV-425 | To-do rules, tracker-domain index | logic | — | N |
| ASV-426 | To-do and note stores, to-do link | logic | 425 | N |
| ASV-427 | To-do, notes and editor models | logic | 426 | N |
| ASV-428 | Notes & To-dos screens | ui | 400, 427 | N |
| ASV-429 | To-dos on Today | ui | 418, 426, 428 | N |
| ASV-430 | Add to to-do: item page | ui | 426 | N |
| ASV-431 | Add to to-do: bundle and quest pages | ui | 426, 443, 444 | CK4 |
| ASV-440 | Shell farmless tests; list and filter docs (11.9.5, 11.1.9, 11.9.7, 11.10.2 part) | logic | 400, 401 | B1 |
| ASV-441 | Season name, museum filter, in-game order tests (11.1.8, 11.6.5, 11.9.11) | logic | 448 | CK5 |
| ASV-442 | Item-sprite lookups through `ItemSprite`; `Season` importers (11.8.1, 11.10.3) | ui | 411, 412, 441 | CK4 |
| ASV-443 | S4 page follow-ups (11.1.3, 11.8.9, 11.8.2, 11.10.5, 11.10.6, 11.10.2 part) | ui | — | CK4 |
| ASV-444 | S4 screen tests that can fail (11.9.6, 11.9.10, 11.9.3 Books half) | logic | 443 | CK4 |
| ASV-445 | Monsters follow-ups, kills lock (11.2.2, 11.2.1 first half, 11.9.1) | ui | — | CK5 |
| ASV-446 | Skill stepper lock, skills tests (11.3.1, 11.9.2) | logic | — | CK5 |
| ASV-447 | Equipment/achievements follow-ups (11.4.1, 11.5.1, 9.3.9, 11.9.3 equipment half) | logic | — | CK5 |
| ASV-448 | Perfection follow-ups (11.6.1, 11.6.2 second half, 11.9.4, 11.10.2 part) | logic | — | CK5 |
| ASV-449 | Design-system follow-ups (11.7.2, 11.8.7, 11.9.12, 11.10.1) | ui | — | D |
| ASV-450 | Search tests that can fail; `ui` layer check (11.9.8, 11.10.4) | infra | — | B2 |
| ASV-451 | Old screens' sign header (11.1.5) | ui | 450 | B3 |
| ASV-452 | Deterministic nearest-neighbour art scaling (added mid-sprint; unblocked ASV-421's goldens) | ui | — | D |
| ASV-453 | `CoopChromeTest` co-op lock deadlock (added mid-sprint) | logic | — | C (test only) |
| ASV-454 | Villagers and Notes screen tests wait instead of racing (added mid-sprint) | logic | — | V, N (test only) |

## Dependency graph

```
400 ─┬─► 402 ─► 407 ◄─ 405 ◄─ 404 (+401)    (F: 401 ─► 402 ; 402 + 408 ─► 403 ─► 406 ◄─ 405)
     ├─► 403                                 (D: 449 ─► 407)
     ├─► 420 ─► 421 ─► 423 ─► 424            (K: 415 ─► 416 ─► 417 ; 415 ─► 418 ─► 419 ─► 420 ;
     ├─► 428 ─► 429                               416 + 417 + 418 + 419 + 446 ─► 422 ─► 423)
     └─► 440 (+401)                                 (N: 425 ─► 426 ─► 427 ─► 428 ; 426 ─► 430 ; 418 + 426 + 428 ─► 429)
408 ─► 409 (+405) ─► 410 (+407, +430) ─► 411 (+407, +429, +441) ─► 442
CK4: 443 ─► 444 ─► 431 (+426) ─► 412 (+407, +441) ─► 442 (+441)
CK5: 448 ─► 441 ─► 414 (+405) ─► 413 ◄─ 445, 446, 447 ; 413 needs 407 ; 446 ─► 422 ; 441 ─► 411, 412, 442
450 ─► 451
```

**Critical path:** 415 → 418 → 419 → 420 → 421 → 423 → 424 (seven in a row, Crops), and 425 → 426 → 427 → 428 → 429 → 411 → 442 (Notes into Today and the villager mount). The co-op mounts wait on 407, which waits on 400 + 401 → 402, 404 → 405 and 449. **Start set:** 400, 401, 404, 415, 425; then 408, 448, 449, 443, 446 as slots free; 445, 447, 450, 451 fill idle slots. Suggested order with 5 slots: (400, 401, 404, 415, 425) → (405, 416, 418, 426, 449) → (402, 408, 419, 427, 448) → (407, 417, 420, 428, 443) → features as they free, CK4 and CK5 backlog tickets filling idle slots; 411, 412, 413 and 442 go late.

## Lanes (no two lanes edit one file)

| Lane | Order | Files it owns |
|---|---|---|
| R routing | 400 | new `ui/farm/FarmNavGraph.kt` (`FarmDependencies`, `farmHubRowRoute`, `farmDestinations(tab, deps)`, `FarmRoutes` builders), new placeholder route files `ui/farm/FarmRoutes.kt`, `ui/crops/CropsRoutes.kt`, `ui/notes/NotesRoutes.kt`, `ui/saveimport/SaveImportRoutes.kt`, `ui/machines/MachinesRoutes.kt`, `ui/animals/AnimalsRoutes.kt`, `ui/buildings/BuildingsRoutes.kt`; `ui/shell/StardewShell.kt` (one call per tab graph), `ui/shell/ShellHubs.kt` (`hubRowRoute` for Farm), `ui/search/SearchRouting.kt` (`comingSoonFeature` null for MACHINE, ANIMAL, UPGRADE), `ui/checklists/ChecklistsNavGraph.kt` (`searchRoute` MACHINE / ANIMAL / UPGRADE, `domainRoute` Crops), `ui/today/TodayRoute.kt` (`openCrops`, `openTodo`), `ui/design/ListDisplayOptions.kt` (id record); tests: new `test/…/ui/farm/SprintSixRoutesTest.kt`, `ChecklistsNavGraphTest.kt`, `SearchRoutingTest.kt`, `ShellHubsTest.kt`, `app/src/testDebug/…/ui/shell/ShellActivityTest.kt` (see "Routing tests") |
| F farms | 401 → 402 → 403 → 406 | 401: `farm/FarmStore.kt` (farm management and the atomic `updateContext(farmId) { ctx -> … }`, moving `advanceDay` onto it), `database/FarmDao.kt` (`updateContextAtomically`, a `@Transaction`, and the blocking `farmById` it reads through), their tests (`FarmStoreTest`, new `FarmStoreFarmsTest`, new `FarmContextWriteTest`, `test/…/repositories/FarmRepositoryRefreshTest.kt` (its fake `FarmDao`; ASV-440 edits the file after 401), `FarmRepositoryFirstLoadTest` (its fake `FarmDao` must override the new blocking `farmById`); `FarmContext.kt` is unchanged: the weekday exists in `farm/FarmWeekday.kt` and the year range 1…99,999 is Farm Settings' stepper, ASV-403); 402: `ui/farm/FarmRoutes.kt` (Farms and editor), new `ui/farm/FarmsScreen.kt`, `FarmEditorScreen.kt`, `farm/FarmsListModel.kt`, `ui/shell/StardewShell.kt` (pop other tabs, after 400); 403: `ui/farm/FarmRoutes.kt` (settings), new `ui/farm/FarmSettingsScreen.kt`, `farm/FarmSettingsModel.kt`; 406: `FarmSettingsScreen.kt`, `FarmSettingsModel.kt` (Co-op section) |
| C co-op | 404 → 405 → 407 | 404: `farm/ProgressScope.kt` (the `TrackerDomains.COOP_PLAYER` KDoc only), new `farm/CoopRoster.kt`, `farm/PlayerRecord.kt`, `farm/CoopPlayerCount.kt`, `farm/ActivePlayerPreference.kt`; 405: new `farm/CoopPlayers.kt`, `database/TrackerProgressDao.kt` (delete one player's rows), `farm/FarmStore.kt` (after 401: `deletePlayerRows`, the tombstone guard in its write path), `ui/shell/ShellEnvironment.kt` (`viewedPlayer`), `app/src/debug/…/ui/shell/ShellActivity.kt`; 407: new `ui/design/StardewPlayerSwitcher.kt`, `ui/design/StardewSharedBadge.kt`, `ui/design/StardewInitialsAvatar.kt` (the chip draws it, `StardewPlayerSwitcherChip.swift:4`), new `ui/shell/CoopScreens.kt` (iOS `CoopScreen` table), `ui/design/StardewHub.kt` (`StardewBarTitle` co-op slot before Report), `ui/shell/StardewShell.kt` (pop on player switch, after 402), `app/src/debug/…/ui/design/catalog/ComponentCatalog.kt`, `app/src/testDebug/…/ui/design/catalog/ComponentScreenshotTest.kt`, `docs/design-system/ANDROID.md` (after 449) |
| PK packs | 408 → 409 → 410 | 408: new `guidedata/ContentPacks.kt`, `guidedata/GuideData.kt`; 409: new `ui/shell/ContentPackApplier.kt`, `ShellActivity.kt` (after 405), `villagers/BirthdayModels.kt`, `today/TodayViewModel.kt` (reload on `packGeneration`), `search/` index rebuild (`SearchViewModel.kt` or the engine holder); 410: the villager art lookup in `ui/villagers/` (`VillagersNavGraph.kt`, `VillagersGridScreen.kt`, `GiftsListScreen.kt`, `VillagerDetailScreen.kt`), `ui/search/SearchResults.kt`, the "Loved by" portrait in `ui/itemdetail/ItemDetailScreen.kt` (after 430, `AppShellCoordinator.swift:2441`), `docs/design-system/ANDROID.md` (after 407) |
| V villagers + Today | 411 | `ui/villagers/**` and `villagers/**` (after 410), `ui/today/TodayScreen.kt`, `today/TodayViewModel.kt` (after 409), `today/FarmTodayDataSource.kt` and `ui/today/TodayRoute.kt` (after 429) |
| CK4 sprint-4 Checklists | 443 → 444 → 431 → 412 → 442 (412 and 442 after CK5's 441) | `ui/checklists/**` (444 also `test/…/ui/extras/BooksScreenTest.kt`, `test/…/ui/quests/QuestDetailScreenTest.kt`), `checklists/**`, `ui/quests/**`, `quests/**`, `ui/crafting/**`, `ui/secretnotes/**`, `ui/extras/**`, `extras/**`, their tests and goldens, one ticket at a time; 442 also `ui/today/TodayRoute.kt` (after 411), `ui/checklists/communitycenter/ShoppingListScreen.kt`, `ui/checklists/museum/MuseumScreen.kt`, `ui/quests/QuestsListScreen.kt`, and the import lines of the eight `Season.displayName` importers ASV-441 names (it deletes the delegate in `villagers/CalendarSort.kt`) |
| CK5 sprint-5 Checklists | 448 → 441 → 414 → 413; 445, 446, 447 (any order, each before 413) | 448: `perfection/PerfectionSource.kt`, `perfection/NextBestStep.kt`, `ui/perfection/PerfectionRoutes.kt`, perfection tests; 441: `villagers/CalendarSort.kt` (the season name becomes a `Season` member; the old extension stays as a delegate until 442), `farm/FarmContext.kt`, `search/CoreSearchEntities.kt`, `perfection/PerfectionListModels.kt`, `perfection/PerfectionCounting.kt`, `checklists/museum/MuseumModel.kt`, `test/…/guidedata/InGameOrderTest.kt`, new `test/…/farm/SeasonTest.kt`, new `test/…/ui/checklists/communitycenter/ShoppingListMetricTest.kt`; 414: `perfection/PerfectionCalculator.kt`, `perfection/PerfectionCounting.kt`, new `perfection/CoopPerfection.kt`; 445: `ui/monsters/**`, `monsters/EradicationProgress.kt` (process-wide lock); 446: `skills/SkillsProgress.kt`, `skills/SkillPageModel.kt`, `skills/SkillsSource.kt`, skills tests; 447: `ui/equipment/**`, `equipment/EquipmentCatalog.kt`, `achievements/**` (decoder), `ui/achievements/AchievementsRoutes.kt` (the source-free page builder or its KDoc), `search/providers/ProgressSearchRows.kt`, their tests; 413: every S5 route file (`ui/monsters/MonstersRoutes.kt`, `ui/skills/SkillsRoutes.kt`, `ui/achievements/AchievementsRoutes.kt`, `ui/equipment/EquipmentRoutes.kt`, `ui/perfection/PerfectionRoutes.kt`) and their screens' bar lines |
| K crops | 415 → 416 → 417; 415 → 418 → 419 → 420 → 421 → 423 → 424; 422 | new `farmcalc/**` (415: `FarmCalcCatalog.kt`, `GrowthCalculator.kt`, `HarvestPlanner.kt`; 416: `MachineRecipeRows.kt`, `ProfitCalculator.kt`; 417: `MachineChainCalculator.kt`, `BestUse.kt`), new `crops/**` (418: `Planting.kt`, `PlantingsStore.kt`, `PlantingHarvests.kt`; 419: `CropsRows.kt`, `CropsListModel.kt`, `CropsText.kt`; 422: `HarvestCalculatorModel.kt`, `CropsText.kt` (after 419); 424: `PlantingsModel.kt`), `ui/crops/GrowthStrip.kt` (421, feature-local), `today/FarmTodayDataSource.kt` (418, first), `skills/SkillsProgress.kt` (422, after 446: `setToggle`), `ui/crops/**` (`CropsRoutes.kt` 420 → 421 → 423 → 424), `crops_*`, `crop_*`, `fruit_tree_*`, `harvest_calculator_*`, `plantings_*` goldens |
| N notes | 425 → 426 → 427 → 428 → 429; 426 → 430 | new `notes/**` (425 `TodoRules.kt`, `TrackerDomainIndex.kt`; 426 `TodoStore.kt`, `NotesStore.kt`, `TodoLink.kt`; 427 list and editor models), `ui/notes/**` (428), `today/FarmTodayDataSource.kt` and `ui/today/TodayRoute.kt` (429, after 418 and 400), `itemdetail/ItemDetailViewModel.kt` and `ui/itemdetail/ItemDetailScreen.kt` (430), `notes_*`, `todo_*` goldens |
| D design | 449 | `ui/design/StardewTileGrid.kt` (and the `villagers_grid*` goldens if the tile's slack moves), `ui/design/StardewButton.kt` (catalog entry only), `ui/design/StardewRow.kt` (KDoc only), the design tests named in BACKLOG 11.9.12, `app/src/debug/…/ui/design/catalog/ComponentCatalog.kt`, `app/src/testDebug/…/ui/design/catalog/ComponentScreenshotTest.kt`, `docs/design-system/ANDROID.md`, `docs/sprints/sprint-5/ASV-343-template-tint-and-art-job.md` (one count) |
| B1 shell docs | 440 (after 400, 401) | `ShellActivityTest.kt` (after 400), `ui/design/StardewList.kt` (KDoc), `ui/design/StardewFilterSheet.kt`, `ui/design/StardewTrackerList.kt` (KDoc), `test/…/ui/design/ListScrollRestoreTest.kt` (KDoc), `test/…/ui/design/ListDisplayOptionsMenuTest.kt`, `test/…/repositories/FarmRepositoryRefreshTest.kt` (comment, after 401), `app/build.gradle` (comment text only), `docs/sprints/sprint-5/ASV-332-scroll-position-on-back.md` (one Decisions row) |
| B2 search tests | 450 | `test/…/search/SearchTextTest.kt`, `test/…/ui/search/SearchKeystrokePerformanceTest.kt`, `.claude/sprint-config.json` (`layers.ui`) |
| B3 old screens | 451 | `views/SignTextView.kt`, an old-screen test |
| Added mid-sprint (sprint close) | 452 (D, after 449); 453 (C, after 407); 454 (V and N, after 411 and 428) | 452: `ui/design/StardewArt.kt`, new `ui/design/StardewArtScaler.kt`, `test/…/ui/design/StardewArtScalerTest.kt`, `test/…/ui/checklists/fishing/FishingScreenshotTest.kt`, 45 re-recorded goldens; 453: `test/…/ui/shell/CoopChromeTest.kt`; 454: `test/…/ui/villagers/VillagersFarmLineTest.kt`, `test/…/ui/villagers/VillagerDetailScreenshotTest.kt`, `test/…/ui/notes/NotesScreenTest.kt` |

**Routing tests.** `SprintSixRoutesTest.kt` (ASV-400) asserts each hub row, every-tab page, search result and domain route by `ShellNavigator.currentRoute()`, never by screen text, so no screen ticket edits it. ASV-400 also moves the existing cases S6 would break off the features it ships:
- `ShellActivityTest.kt` `today_villagerScheduleSectionAndInSeasonRowsOpenTheirRoutesOnTheTodayTab`: the In-season → Crops step (about lines 361–364) asserts `currentRoute() == "tab/Today/crops"`, not the Coming soon text, so ASV-420 never breaks it.
- `ShellActivityTest.kt` `hubRow_opensComingSoonNamingTheFeature_andBackReturnsToTheHub` (the "Notes & To-dos" case, about lines 171–189) moves to the Farm hub's "Goal Planner", still Coming soon after sprint 6 (S8).
- `ChecklistsNavGraphTest.kt` `theDomainButton_opensFishingCookingAndMuseumRoutes_andCropsStillOpensComingSoon` (Parsnip's "Crops details" opens Coming soon) asserts the crop route `tab/Explore/crop/(O)24`, renamed; the null loop (`"Crops", "Crops details", "Books details"`) drops "Crops details".
- `SearchRoutingTest.kt`: MACHINE, ANIMAL and UPGRADE get `Route` rows; SHOP still opens Coming soon "Shops" (S7).
After ASV-400 no screen ticket edits `ChecklistsNavGraphTest.kt`, `SearchRoutingTest.kt` or `SprintSixRoutesTest.kt`, and `ShellActivityTest.kt` only through ASV-440 (two added farmless cases).

## Single-writer hotspots

| File | Edited by | Edit |
|---|---|---|
| `ui/shell/StardewShell.kt` | **ASV-400** → ASV-402 → ASV-407 | 400: `farmDestinations(tab, …)` in every tab graph; 402: pop the other tabs to their roots when the current farm id changes; 407: the same on a viewed-player change |
| `ui/shell/ShellHubs.kt` | **ASV-400 only** | `hubRowRoute` for the Farm tab through `farmHubRowRoute` (Fish Ponds keeps its route) |
| `ui/search/SearchRouting.kt`, `ui/checklists/ChecklistsNavGraph.kt` | **ASV-400 only** | search kinds and the Crops domain |
| `ui/shell/ShellEnvironment.kt` | **ASV-405 only** | `viewedPlayer: StateFlow<String>` (defaults to a flow of `ProgressScope.HOST`, so the test hosts that build `ShellEnvironment(guideData, store, feedback)` stay untouched) and the `CoopPlayers` service |
| `app/src/debug/…/ui/shell/ShellActivity.kt` | ASV-405 → ASV-409 | 405: build the co-op service and the viewed player; 409: start the pack applier |
| `app/src/testDebug/…/ui/shell/ShellActivityTest.kt` | ASV-400 → ASV-440 | 400: the Coming soon case to "Goal Planner", and the Today → Crops step (about lines 361–364) onto `currentRoute() == "tab/Today/crops"`; 440: two farmless cases (11.9.5) |
| `ui/design/StardewHub.kt` | **ASV-407 only** | the co-op slot in `StardewBarTitle`, before the Report button |
| `ComponentCatalog.kt`, `ComponentScreenshotTest.kt` (debug source sets), `docs/design-system/ANDROID.md` | ASV-449 → ASV-407 → ASV-410 (`ANDROID.md` only) | 449: tile grid, icon button, docs; 407: switcher, badge, initials avatar; 410: the pack-villager note |
| `farm/FarmStore.kt` | ASV-401 → ASV-405 (6b's ASV-495 follows) | 401: farm create / update / delete / select and the atomic `updateContext(farmId) { ctx -> … }`, the **one write path for the farm row** (README decision 18); 405: delete one player's rows, the tombstone guard |
| `database/FarmDao.kt` | ASV-401 only | create / update / delete queries; `updateContextAtomically` and the blocking `farmById`; 11.1.6's suspend insert |
| `database/TrackerProgressDao.kt` | ASV-405 only | delete by `farmId` + `playerId`; the blocking roster read used inside the farm-row transaction |
| `farm/FarmContext.kt` | ASV-441 only | `Season.displayName` beside `Season` |
| `farm/ProgressScope.kt` | ASV-404 only (the `TrackerDomains.COOP_PLAYER` KDoc: a renamed host's record is stored as `host-<farmId>`) | Every S6a domain is already classified (`coopPlayer`, `plantings`, `professionToggles`, `todo`, `note`); constants live in the feature files, each test asserting the name and `ProgressScope.of`. |
| `guidedata/GuideData.kt` | ASV-408 only | active packs, merged villagers / gift tastes / item graph, `packGeneration` |
| `guidedata/Rows.kt` | **none** | FarmCalc types its tables in `farmcalc/` with `typedTable`; `CropRow` is read as is (`regrowthDays > 0` means regrowing). |
| `skills/SkillsProgress.kt` | ASV-446 → ASV-422 | 446: the stepper under `lockFor`; 422: `setToggle(toggle, on)` |
| `perfection/PerfectionCalculator.kt`, `PerfectionCounting.kt` | ASV-448 → ASV-441 → ASV-414 | 6b's ASV-473 follows 414 |
| `ui/perfection/PerfectionRoutes.kt` | ASV-448 → ASV-413 | 6b's ASV-473 follows 413 |
| `today/FarmTodayDataSource.kt` | ASV-418 → ASV-429 → ASV-411 | harvests; to-dos; the viewed player |
| `ui/today/TodayRoute.kt` | ASV-400 → ASV-429 → ASV-411 → ASV-442 | Crops and to-do pushes; `toggleTodo`; the switcher; the sprite helper |
| `today/TodayViewModel.kt` | ASV-409 → ASV-411 | pack reload; the viewed player |
| `ui/design/ListDisplayOptions.kt` | **ASV-400 only** | every S6 saved list id |
| `ui/villagers/**`, `villagers/**` | ASV-409 (`BirthdayModels.kt`) → ASV-410 → ASV-411; ASV-441 (`CalendarSort.kt` only) | one ticket at a time |
| `ui/checklists/communitycenter/BundleScreen.kt`, `ui/quests/QuestDetailScreen.kt`, `quests/QuestDetailModel.kt` | ASV-443 → ASV-431 → ASV-412 | lane CK4 |
| `itemdetail/ItemDetailViewModel.kt`, `ui/itemdetail/ItemDetailScreen.kt` | ASV-430 → ASV-410 (`ItemDetailScreen.kt` only) | "Add to to-do"; the pack villager's "Loved by" portrait |
| `app/build.gradle`, `gradle/libs.versions.toml` | ASV-440 only (comment text, 11.10.2) | No new dependency in sprint 6a: JSON uses the Moshi already in `app/build.gradle`; the SAX parser of sprint 6b is in the JDK and Android. |
| `AndroidManifest.xml`, `StardewDatabase.kt` (Room class) | **none** | Every S6a domain is a `tracker_progress` row through `FarmStore`; ASV-401 and ASV-405 add DAO methods, no schema change, no migration. |
| `docs/parity/PROCESS.md`, `docs/parity/DECISIONS.md` | **none** | |

## Persisted names (identical to iOS unless the row says why; never change)

| Where | Entity id / key | Slot / format | Scope | iOS source | Ticket |
|---|---|---|---|---|---|
| `farms` table (ASV-008 columns) | farm id | name, type, day, season, year, route, remixed, island, playerCount, enabledPacks: unchanged | farm | `FarmContext.swift:14-103` | 401, 403 |
| `SharedPreferences` `FarmRepository.SELECTED_FARM_ID` | — | the current farm id (shared with the old screens) | device | `SDFarmService.swift:269-277` | 401 |
| `coopPlayer` | `host-<farmId>` (iOS `host-<farm UUID>`; README decision 8), `farmhand-<UMID>`, `player-<UUID>` | text = sorted-key JSON `{"isHost":…,"name":…,"uniqueMultiplayerID":…}` (nil keys left out); completed = removed (tombstone) | shared | `CoopPlayers.swift:7-46, 73-89, 250-252` | 404, 405 |
| `SharedPreferences` `coop.activePlayerId.<farmId>` | — | the viewed player id; absent = host | device | `CoopPlayers.swift:375-408` | 404 |
| every per-player domain | — | rows of a farmhand use its player id; the host's use `""` (`ProgressScope.HOST`) | per-player | `ProgressScope.swift:10-115` | 405 |
| `plantings` | `index` | text = JSON array of planting ids, oldest first | shared | `Planting.swift:86-156` | 418 |
| `plantings` | planting UUID | text = sorted-key JSON `{cropItemId, id, location, modifiers{agriculturist, fertilizerId?, paddyNearWater}, plantedOn{day, season, year}, quantity?}`; completed = harvested | shared | `Planting.swift:12-77` | 418 |
| `professionToggles` | `artisan`, `tiller` | text `on` / absent (ASV-305's domain, now also written one at a time) | per-player | `TrackerProgress.swift:64-86` | 422 |
| `todo` | `index` | text = JSON array of ids (read as the union with live rows) | shared | `NotesTodos.swift:6-16, 168-193` | 426 |
| `todo` | to-do UUID | text = sorted-key JSON `{dueDay?, linkedEntityId?, repeat, title}`; int = completion day (`absoluteDay`); completed = done | shared | `NotesTodos.swift:196-349` | 426 |
| `todo` `linkedEntityId` (sprint close) | — | an item's bare id (`(O)24`, `ItemDetailViewModel.kt` `currentFarmTodoLink`); `bundle:<Bundles.json name>` (`bundle:Spring Crops Bundle`, `BundleScreenMetric.todoEntityId`); `quest:<id>` (`QuestsSearchProvider.ID_PREFIX`, `QuestDetailModel.kt`) | shared | iOS sets them on each page: the item page (`ItemDetailViewModel.swift:265-280`), the bundle page (`ItemInfoDetailViewController.swift:55`, `bundle:`), the quest page (`QuestsViewModels.swift:235-326`) | 430, 431 |
| `note` | `index`, note UUID | text = JSON `{created, edited, text}`, dates ISO-8601 to the second | shared | `NotesTodos.swift:18-22, 352-444` | 426 |

Saved list ids (`ListDisplayOptionsStore`, device-wide, all written into the id record by ASV-400): `crops` (+ extras `order`, `tooLate`, `giant`, `regrowing`), `crops.plantings`, `notes.todos`, `notes.notes`; for sprint 6b `artisan.machines`, `animals.chores`, `animals.roster`, `buildings`.
