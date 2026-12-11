# ASV-575: Store reached Volcano floors and opened secret areas, and browse the Forge

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-561 (`caveguide/CaveAreaTables.kt`, `CaveAreaFixtures`), ASV-562 (`caveguide/CaveGuideDomains.kt`: `volcano`, `caveAreas`) |

**Parity row:** `docs/parity/MATRIX.md` → Cave guide
**iOS reference (at `034ccf35`):** `Packages/CaveGuideFeature/Sources/CaveGuideFeature/VolcanoProgress.swift:6-64` (domain `volcano` :9; a reached floor is the flag whose id is the floor row's id (`volcano-<n>`); flags independent; `setReached`, `toggle`, `reachedFloors`, `forgeFloor` / `dwarfShopFloor` from the floor's features, never a fixed number; `forgeReached` follows the forge floor's flag), `CaveSecretAreasChecklist.swift:6-67` (domain `caveAreas` :9; an opened area is the flag whose id is the area id; areas in `(inGameOrder, id)`; `rows(showCompleted:sortAlphabetically:)`: completed dropped unless shown; A–Z by name case-insensitively, then id), `ForgeBrowser.swift:1-52` (entries by name case-insensitively, then id; cost lines with the item's name or its raw id; `entries(appliesTo:search:)`: target filter, name search case- and diacritic-insensitive, blank = none). Tests ported: all 10 of `Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/VolcanoForgeAreasTests.swift` (`:10` `testFloorFlagsPerFarmAndForgeReached`, `:41` `testForgeFloorComesFromTheData`, `:59` `testFilterByAppliesToReturnsOnlyMatches`, `:67` `testFilterOverRealTable`, `:77` `testSearchAndCostLines`, `:91` `testSearchIsDiacriticInsensitive`, `:102` `testNameOrderIsCaseInsensitive`, `:119` `testHideCompletedAndSortModes`, `:144` `testAlphabeticalIsCaseInsensitive`, `:157` `testRealAreasInGameOrder`).

## Scope

- `…/caveguide/VolcanoProgress.kt` (new): reads as a `Flow` of reached floor ids; `setReached`, `toggle` (`FarmStore.toggleCompleted`, one transaction); `forgeFloor`, `dwarfShopFloor`, `forgeReached`.
- `…/caveguide/CaveSecretAreasChecklist.kt` (new): reads, `setCompleted`, `toggle` (one transaction), `rows(showCompleted, sortAlphabetically)`.
- `…/caveguide/ForgeBrowser.kt` (new): the pure browser. Case-insensitive name order uses a `java.text.Collator` for `Locale.US` at secondary strength (case ignored, accents kept), as `localizedCaseInsensitiveCompare`; search folds case and diacritics as `ui/design/StardewList.kt:78-81`.
- Writes pass the viewed player at write time (DECISIONS A20; both domains shared).

## Out of scope

- The screen models (ASV-576, 577) and screens (ASV-578, 579). The check-off hook iOS's wrapper fires for these boxes (S8: BACKLOG 8.3.6, 10.5.1).

**Files:** new `…/caveguide/{VolcanoProgress,CaveSecretAreasChecklist,ForgeBrowser}.kt`; test `test/…/caveguide/VolcanoForgeAreasTest.kt` (new). About 360 lines.

## Acceptance criteria

- [x] `VolcanoForgeAreasTest` ports all 10 iOS cases by name: `floorFlagsPerFarmAndForgeReached` (flag `volcano-10` for the forge floor; per farm; after `FarmStore.advanceDay` the forge stays reached: `volcano` is not daily), `forgeFloorComesFromTheData`, `filterByAppliesToReturnsOnlyMatches`, `filterOverRealTable`, `searchAndCostLines`, `searchIsDiacriticInsensitive`, `nameOrderIsCaseInsensitive`, `hideCompletedAndSortModes`, `alphabeticalIsCaseInsensitive`, `realAreasInGameOrder`. Evidence: `testDebugUnitTest --tests '*VolcanoForgeAreasTest'` 11 tests, 0 failures (the 10 iOS cases by name plus Android's A20 case `writesAfterASwitchToAFarmhandLandOnTheFarm`); 10 mutations each failed a named case (PR body).
- [x] Validate command green (`.claude/sprint-config.json`). Evidence: `assembleDebug lintDebug performanceTest` BUILD SUCCESSFUL; `testDebugUnitTest verifyRoborazziDebug` BUILD SUCCESSFUL (4106 tests, 0 failures); the 4 Python checks exit 0.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 350 iOS lines: `VolcanoProgress.swift` 64, `CaveSecretAreasChecklist.swift` 67, `ForgeBrowser.swift` 52, `VolcanoForgeAreasTests.swift` 164. | Budget. |
| Toggles are one transaction (`FarmStore.toggleCompleted`), as iOS's `store.toggle`. | LANES rule 2 needs no extra lock for a one-row toggle. |
| Engines take `(store, farmId, player)` like `MinesProgress`; iOS's computed reads (`reachedFloors`, `forgeReached`, `isReached`, `rows`) become pure functions of the flag set read from `reachedIds()` / `completedIds()` (a `Flow<Set<String>>`), plus `rows(showCompleted, sortAlphabetically): Flow<List<Row>>`. Note for ASV-576/577: combine the flow with display options and call the pure functions. | iOS reads the store synchronously; Android's store is a Flow, and one read per state keeps a model's rows consistent. |
| iOS's `store.switchFarm` in the tests becomes a second farm's engine on the same Room store; iOS `TrackerDailyDomains.resetAll` becomes `FarmStore.advanceDay` after `DailyDomainRegistrations.registerAll()`. | Android's engines are bound to a farm id (no "current farm" store). |
| Name order is one shared `internal object CaveNameOrder` in `ForgeBrowser.kt` (Collator `Locale.US`, SECONDARY, then id), used by both the browser and the checklist; a collator per comparator. | iOS uses `localizedCaseInsensitiveCompare` in both; `Collator` is not thread-safe. |
| Reads name `ProgressScope.HOST` (both domains are shared); writes ask `ChecklistPlayer.forWrite` (A20). One Android test (`writesAfterASwitchToAFarmhandLandOnTheFarm`) is added beyond the 10 iOS cases. | As `MinesProgress` (ASV-562). |
| The A–Z collator is fixed to `Locale.US` (Scope), where iOS's `localizedCaseInsensitiveCompare` follows the device locale; the order is the same on every shipped name. JVM tests run the JDK collator, devices Android's ICU one (KDoc on `CaveNameOrder`). `realAreasInGameOrder` also pins the shipped A–Z by name (review N1 of #353: an id sort used to pass). | Review N2 of #353. |
| No process-wide lock: every write is a single-row write or one-transaction toggle. Note for ASV-590: nothing from this ticket joins the teardown lock check. | LANES rule 2. |

## Close-out

- `./gradlew assembleDebug lintDebug performanceTest`: BUILD SUCCESSFUL in 2m 23s.
- `./gradlew testDebugUnitTest verifyRoborazziDebug`: BUILD SUCCESSFUL in 10m 16s; 4106 tests, 0 failures.
- `python3 tools/check_reference_data.py`, `scripts/check_item_images.py`, `tools/sync_ios_content.py --check` ("guidedata check ok: 79 files match MANIFEST.json"), `tools/build_v4_id_map.py --check` ("v4 id map and seed databases up to date"): all exit 0.
- Tests added: `test/…/caveguide/VolcanoForgeAreasTest.kt` (11 cases: the 10 iOS cases by name, plus the A20 co-op write case).
- Mutation testing: 10 mutations, each failed at least one named case, then reverted (table in the PR body).
- No screenshots (logic layer). Nothing left.
