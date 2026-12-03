# ASV-418: Store plantings as iOS does, and show crops ready on Today

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-415 |

**Parity row:** `docs/parity/MATRIX.md` → Crops (my plantings); Today (crops ready, MATRIX Today row note)
**iOS reference (at `034ccf35`):** `Packages/CropsFeature/Sources/CropsFeature/Planting.swift:12` (domain `plantings`), `:17-77` (`Planting`: `id` UUID, `cropItemId`, `plantedOn{day, season, year}`, `modifiers{fertilizerId?, agriculturist, paddyNearWater}`, `location` `outdoor` / `greenhouse` / `island`, `quantity?`), `:86-156` (`PlantingsStore`: text id `index` :89 = JSON array of ids oldest first; each planting a sorted-key text under its UUID; `add` :121 writes the planting then the index; `remove` :130 writes the index then clears the text, leaving the completed flag on purpose; "Harvested" = the completed slot; an unreadable id is skipped and pruned on the next write), `PlantingHarvests.swift:7-44` (`init?` :19 maps the stored modifiers back to rows through `catalog.fertilizers`; `isReady(on:isHarvested:)` :39: a one-shot crop is ready from its harvest day until its season ends unless Harvested, a regrowing one on harvest days only); `Packages/AppShell/Sources/AppShell/AppShellTodayDataSource.swift:128-138` (`harvests(on:)`); tests `CropsFeatureTests/PlantingHarvestsTests.swift`, `CropsPlanningTests.swift` (`testAPlantingIsKeptPerFarm`, `testThePlantingFormatIsTheIndexAndOneJSONTextPerUUID`), `AppShellTests/TodayDataSourceWiringTests.swift` (`testPlantingsReadyFollowTheirHarvestDays`), `CropsWiringTests.swift` (`testHarvestedIsACheckOffAndAddingAndProfessionsAreNot`).

## Scope

- `…/crops/Planting.kt`: the record, with an encoder writing iOS's bytes: sorted keys at every level, nil keys left out, `season` the raw lowercase `Season.raw`, `location` `FarmLocation`'s raw value (ASV-415), the UUID upper case (LANES rule 10).
- `…/crops/PlantingsStore.kt`: domain `plantings` (shared; a test asserts `ProgressScope.of("plantings") == SHARED`), `plantings(farmId): Flow<List<Planting>>` in index order (unreadable ids skipped), `add`, `remove`, `setHarvested` / `isHarvested` on the completed slot, through `FarmStore` (`setText`, `setCompleted`, `progress`). **Lock:** `add` and `remove` read the index and rewrite it; both run under one process-wide `Mutex` per farm (a `companion object` map keyed by farm id, LANES rule 2) and read the index fresh inside it.
- `…/crops/PlantingHarvests.kt`: harvest days and `isReady` from `HarvestPlanner` (ASV-415), regrowing only when `regrowthDays > 0`.
- `today/FarmTodayDataSource.kt` `harvests(day)` (now `= emptyList()`, about line 200): each planting whose crop is in `Crops.json` (by item id) and `isReady` on the farm's day, as `TodayHarvest` (`today/TodaySnapshot.kt:84`), through the file's `safely(...)` guard so a bad planting row blanks only this section. Today's section and strings already exist (`TodaySection.CropsReady`).

## Out of scope

- The Crops screens and the calculator that adds plantings (ASV-420…424). Ticking "Harvested" from Today (iOS Today lists ready crops only). `openCrops` (ASV-400).

**Files:** new `…/crops/{Planting,PlantingsStore,PlantingHarvests}.kt`, `today/FarmTodayDataSource.kt` (first S6 editor, LANES hotspots); tests `test/…/crops/{PlantingsStoreTest,PlantingHarvestsTest}.kt`, `test/…/today/FarmTodayDataSourceTest.kt` (added cases). About 450 lines.

## Acceptance criteria

- [x] `PlantingHarvestsTest` ports `testAOneShotIsReadyFromItsHarvestDayUntilMarkedHarvestedOrItsSeasonEnds` and `testARegrowingCropIsReadyOnEachHarvestDayOnly`.
- [x] `PlantingsStoreTest` ports `testAPlantingIsKeptPerFarm` and `testThePlantingFormatIsTheIndexAndOneJSONTextPerUUID`, pinning the exact stored text of one planting with and without `quantity` / `fertilizerId`; `removeLeavesTheCompletedFlag`; `anUnreadableIdIsSkippedAndPrunedOnTheNextWrite`.
- [x] `PlantingsStoreTest.twoAddsOnTwoThreadsKeepBothInTheIndex`: two stores on one farm add at once on two real threads (`Dispatchers.IO`); both ids end in the index. The close-out records that it fails with the lock removed.
- [x] `FarmTodayDataSourceTest`: ports `testPlantingsReadyFollowTheirHarvestDays` (a planting stepped to its harvest day appears, a Harvested one-shot does not); a planting of an unknown crop id is skipped, not a load failure.
- [x] Validate command green.
- [x] Every race test in this ticket runs its writers on two real threads: each `FarmStore` it races is built with `io = Dispatchers.IO` (or over a database the test opens itself), never with `io = RoomTestDb.io`, which is one thread (`RoomTestDb.kt` about lines 48–71): a store built on it queues the second write behind the first, hiding the race (sprint-6a LANES rule 2).

## Decisions taken by agents

| Decision | Why |
|---|---|
| The lock is per farm, not per player: `plantings` is a shared domain. | LANES rule 2; `ProgressScope.kt` classes `plantings` as shared. |
| `PlantingsStore(store)` takes the farm id per call (`plantings(farmId)`, `add(farmId, …)`, `remove(farmId, …)`, `setHarvested(farmId, …)`, `isHarvested(farmId, …)`, plus `harvestedIds(farmId)` for Today's one read). | The ticket's `plantings(farmId)` signature; the lock is keyed on the id either way. |
| The domain constant is `CropsDomains.PLANTINGS` in `Planting.kt`. | Constants live in the feature files (LANES hotspots, `ProgressScope.kt` row); no new file. |
| `Planting.location` is the stored `String` (as iOS), with `farmLocation` reading an unknown value as outdoors. | iOS keeps the raw string so an unknown value round-trips; `FarmLocation.raw` writes it. |
| The index is read alone (iOS `indexedIDs`), not `TrackerDomainIndex`'s union; its encode/decode companions are reused, and strings go through `notes/IosJson.quote`. | iOS `PlantingsStore` has no union read; no new escaper (shared one is backlog). |
| Decoding is Moshi's `JsonReader` with Swift's type rules: a quoted number is not an int, `0`/`1` are not bools, a missing required key is unreadable, unknown keys and `null` optionals are fine. | Moshi alone reads `"3"` as an int and a number as a string; iOS `try? JSONDecoder` does not. |
| The season matches `Season.raw` exactly; an unknown or differently-cased name is no date (the planting is skipped). | ASV-415 review: never `Season.fromRaw` (spring fallback). |
| Today caches `FarmCalcCatalog` once per source, as the calendar engine. | iOS `coordinator.farmCalcCatalog` is built once. |

## Close-out

Done. New `…/crops/{Planting,PlantingsStore,PlantingHarvests}.kt`; `today/FarmTodayDataSource.kt` `harvests(day)` reads the plantings (plus a cached `FarmCalcCatalog`), nothing else in the file changed. Tests: new `test/…/crops/{PlantingsStoreTest,PlantingHarvestsTest}.kt`, three cases added to `test/…/today/FarmTodayDataSourceTest.kt`.

- `./gradlew testDebugUnitTest --tests '*.crops.*' --tests '*.today.FarmTodayDataSourceTest' --tests '*.notes.*' --tests '*.farmcalc.*'`: `PlantingsStoreTest` 13/13, `PlantingHarvestsTest` 5/5, `FarmTodayDataSourceTest` 22/22 (19 + `testPlantingsReadyFollowTheirHarvestDays`, `aPlantingOfAnUnknownCropOrAnUnreadableRowIsSkipped`, `aFailingStoreGivesNoCropsReady`). BUILD SUCCESSFUL.
- Ported by name: `testAOneShotIsReadyFromItsHarvestDayUntilMarkedHarvestedOrItsSeasonEnds`, `testARegrowingCropIsReadyOnEachHarvestDayOnly` (bundled Parsnip for iOS's 4-day Quickleaf fixture, bundled Green Bean), `testAPlantingIsKeptPerFarm`, `testThePlantingFormatIsTheIndexAndOneJSONTextPerUUID` (exact text with `fertilizerId` + `quantity`; `aPlantingWithNoFertilizerOrQuantityLeavesThoseKeysOut` pins it without), `testPlantingsReadyFollowTheirHarvestDays`. ASV-415 review: `theStoredLocationsAreOutdoorGreenhouseAndIsland` pins the three raw values in a stored row; `anUnreadableDateOrNoHarvestGivesNoSchedule` covers `"Spring"` / `"monsoon"` as no season. `aSlashIsEscapedAsIosWritesIt` pins `\/`. `aHarvestedTickDoesNotReEmitThePlantings` covers `distinctUntilChanged()`.
- **Race test fails without the lock:** with `add` / `remove`'s `lockFor(farmId).withLock {` replaced by `run {`, `twoAddsOnTwoThreadsKeepBothInTheIndex` failed `expected:<[A, B]> but was:<[A]>` (both writers read the empty index through the gate, the second write dropped the first id). Lock restored; the test passes in about 1.1 s (the first reader's gate wait times out while the second writer waits on the lock). It runs on its own database with `FarmStore(io = Dispatchers.IO)`, one store per writer, on a two-thread pool; the gate holds `observeDomain`'s read (`SELECT * FROM tracker_progress WHERE farmId = ? AND domain = ? AND playerId = ?`).
- Validate command (`assembleDebug testDebugUnitTest verifyRoborazziDebug lintDebug performanceTest` + the four checks): `BUILD SUCCESSFUL in 6m 16s`; `checked 1466 image references … missing 0`; `guidedata check ok: 79 files match MANIFEST.json`; `v4 id map and seed databases up to date`; exit 0.
- Left: nothing. ASV-419 reads `PlantingsStore`; ASV-429 and ASV-411 edit `FarmTodayDataSource.kt` next.
