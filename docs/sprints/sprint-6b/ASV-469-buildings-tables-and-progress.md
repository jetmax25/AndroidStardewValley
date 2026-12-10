# ASV-469: Type the buildings, tool upgrade and renovation tables, and store builds, tool levels, renovations and plans

| Status | Layer | Depends on |
|--------|-------|------------|
| done | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Buildings, tools, renovations
**iOS reference (at `034ccf35`):** `Packages/GuideData/Sources/GuideData/GDBuildings.swift:7-76` (`GDBuilding`: builder robin / wizard, category farm / house / magic, materials, footprint, summary, buildDays, `upgradesFromID`), `:78-116` (`GDToolUpgrade`: tool, level copper…iridium with `tier`, bar item and quantity, `daysAtBlacksmith`, gold), `:118-137` (`GDRenovation`: `requiresID`, gold); decoders `PipelineRows.swift` `BuildingRow` (`:1306`), `ToolUpgradeRow` (`:1342`), `RenovationRow` (`:1362`); order `PipelineGuideDataLoader.swift:684-689` (each by `inGameOrder`); `Packages/BuildingsFeature/Sources/BuildingsFeature/BuildingsProgress.swift:11, 18, 23, 30` (domains `building`, `toolUpgrade`, `renovation`, `buildingPlan`), `:33-62` (`UpgradeKind`, `UpgradeRef`, `rowID` = `<kind>:<id>`, the parser), `:69` (`plannedValue = "on"`), `:84-120` (`isTicked`, `isBuilt` = ticked or a later tier ticked, computed never written; `laterTiers` breadth-first over `upgradesFromID`; `toggleBuilding` a check-off), `:123-144` (`toolLevel`, `isDone` = level ≥ tier, `toggleTool`: marking L stores L, un-marking stores L − 1, 0 stores nothing; `lowerLevel`), `:147-155` (renovations), `:158-166` (`isPlanned`, `setPlanned` text `on` / nil); tests `BuildingsProgressTests.swift:21-105` (5 cases), `BuildingsWiringTests.swift:19` `testTheTablesComeFromTheTypedLoader`, `:62` `testBuildingAndRenovationBoxesAreCheckOffsAndThePlannerAndToolLevelsAreNot`.

## Scope

- `…/buildings/BuildingsTables.kt` (new): `BuildingRow`, `ToolUpgradeRow`, `RenovationRow` with every field the screens need, typed through `GuideData.typedTable` with iOS's drop rules and order; `BuildingsTables.of(guideData)`.
- `…/buildings/BuildingsProgress.kt` (new): the four domain constants (tests assert each string and `ProgressScope.of`: `building` and `buildingPlan` SHARED, `toolUpgrade` and `renovation` PER_PLAYER); `UpgradeKind`, `UpgradeRef` with `rowId` and the parser; `isTicked`, `isBuilt`, `isBuiltByLaterTier`, `tickedLaterTier`, `toggleBuilding` (`FarmStore.toggleCompleted`, one transaction); `toolLevel`, `isDone`, `toggleTool`; `isRenovated`, `toggleRenovation`; `isPlanned`, `setPlanned`. Per-player domains use the viewed player id; shared ones the host's (`FarmStore` does this through `ProgressScope`).
- `toggleTool` is a read-modify-write across rows of one tool: it runs under a **process-wide lock per farm and player** (`companion object` map of `Mutex` keyed by `farmId to playerId`, as `SkillsProgress.lockFor`) and decides "mark or un-mark" from the level read **inside** the lock, never from the box the screen drew (LANES rule 2).

## Out of scope

- The list model, page facts and planner (ASV-470). Screens (ASV-471, 472). Perfection (ASV-473). `search/providers/WorldSearchRows.kt` stays as it is (6b README decision 10).

**Files:** new `…/buildings/{BuildingsTables,BuildingsProgress}.kt`; tests `test/…/buildings/{BuildingsTablesTest,BuildingsProgressTest}.kt`. About 450 lines.

## Acceptance criteria

- [x] `BuildingsProgressTest` ports by name: `theDomainsAndThePlanValueArePinned`, `markingGoldReportsCopperAndSteelDoneAndUnmarkingGoldKeepsThem`, `aLaterTierShowsTheLowerTiersBuiltWithoutWritingThem`, `farmAIsNotShownOnFarmB`, `onlyABuildingOrRenovationBoxIsACheckOff`; plus `aRowIdRoundTrips` (`building:coop`, `toolUpgrade:pickaxe.gold`, `renovation:<id>`; an unknown kind or an empty id parses to null).
- [x] Same test: `twoConcurrentToolTogglesActOnEachOthersWrite`: two `toggleTool(pickaxe.gold)` calls on **two threads** from level 0 end at level 2 (mark gold = 3, then un-mark = gold − 1 = 2, as iOS `testMarkingGold…` asserts), never at 3 twice; it fails with the lock removed or with a decision taken before the lock (close-out records how).
- [x] `BuildingsTablesTest`: `theTablesComeFromTheTypedLoader` (26 buildings, 23 tool rows, 9 renovations from the bundled tables, in `inGameOrder`); every material names an item in `Items.json` (the data half of `testTheBundledTablesMakeEveryRowAndNameEveryMaterial`).
- [x] Validate command green (locally: the ticket's tests, `lintDebug` and the Python checks; the full run is CI's). Ticked at the sprint-6b close: CI `build` passed on #255's head (run 47370520555) and on the merge `49674d79` (`master` run 47373299438).
- [x] Every race test in this ticket runs its writers on two real threads: each `FarmStore` it races is built with `io = Dispatchers.IO` (or over a database the test opens itself), never with `io = RoomTestDb.io`, which is one thread (`RoomTestDb.kt` about lines 48–71): a store built on it queues the second write behind the first, hiding the race (sprint-6a LANES rule 2).

## Decisions taken by agents

| Decision | Why |
|---|---|
| `toolUpgrade` and `renovation` follow the viewed player (per-player in `ProgressScope.kt`); `building` and `buildingPlan` are the farm's. | iOS `ProgressScope.swift` and `CoopScreen.buildings` (`AppShellCoop.swift`). |
| `BuildingsProgress` takes `playerId` (reads, default `ProgressScope.HOST`) and a **required** `writePlayer: suspend () -> String` (asked at each write; the screen passes `CoopPlayers.viewedPlayerId(farmId)`). No default: a `{ playerId }` default would silently write to the player captured when the source was built (orchestrator decision after review of PR #255). | LANES rule 12 and the sprint-6 rule that a write looks the player up at write time; `FarmStore` maps the shared domains to the host. |
| Reads are one `BuildingsSnapshot` from `FarmStore.progressByDomain` over the four domains (one Room observer), with `snapshot(forPlayer)` so a co-op summary reads each player's. `builtIds()` adds the computed lower tiers and keeps ticked ids no longer in the table (iOS's per-id lookups never ask about them); ASV-473's co-op Perfection reads the raw shared `building` flag in `PerfectionCalculator`, not `builtIds`. | iOS reads synchronously from one store; ASV-470/473 build on it. |
| The race AC said two `toggleTool(pickaxe.gold)` from level 0 "end at level 0". iOS un-marks gold to steel (L − 1 = 2, `toggleTool`, and `testMarkingGold…` asserts 2), so the test asserts the two calls return {3, 2} and the stored level ends at 2 (mark, then un-mark), never 3 twice. | iOS semantics win over the AC's wording; the failure mode the AC names (3 twice) is what the test catches. |
| `togglePlanned(ref)` flips a plan target from a fresh read under `lockFor(farmId, HOST)` (the shared domain's lock), so ASV-470 never reaches into the lock map. | Optional item from the PR #255 review. |
| `everyMaterialAndBarNamesAnItem` also checks each tool row's bar item. | The iOS list subtitle names the bar too. |

## Close-out

- `BuildingsTablesTest` (2) and `BuildingsProgressTest` (8) pass: `./gradlew :app:testDebugUnitTest --tests 'com.pickledgames.stardewvalleyguide.buildings.*'`; `lintDebug` and the four Python checks pass.
- `twoConcurrentToolTogglesActOnEachOthersWrite` runs on its own database, a two-thread `io` and a two-thread pool, gated by a query callback on `TrackerProgressDao.find`; each call is `runBlocking { withTimeout(…) }`. Failed both ways: with the `withLock` replaced by `run` it failed `expected:<[3, 2]> but was:<[3]>`; with the level read moved above the lock it failed the same way.
