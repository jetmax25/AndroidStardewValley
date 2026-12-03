# ASV-418: Store plantings as iOS does, and show crops ready on Today

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-415 |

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

- [ ] `PlantingHarvestsTest` ports `testAOneShotIsReadyFromItsHarvestDayUntilMarkedHarvestedOrItsSeasonEnds` and `testARegrowingCropIsReadyOnEachHarvestDayOnly`.
- [ ] `PlantingsStoreTest` ports `testAPlantingIsKeptPerFarm` and `testThePlantingFormatIsTheIndexAndOneJSONTextPerUUID`, pinning the exact stored text of one planting with and without `quantity` / `fertilizerId`; `removeLeavesTheCompletedFlag`; `anUnreadableIdIsSkippedAndPrunedOnTheNextWrite`.
- [ ] `PlantingsStoreTest.twoAddsOnTwoThreadsKeepBothInTheIndex`: two stores on one farm add at once on two real threads (`Dispatchers.IO`); both ids end in the index. The close-out records that it fails with the lock removed.
- [ ] `FarmTodayDataSourceTest`: ports `testPlantingsReadyFollowTheirHarvestDays` (a planting stepped to its harvest day appears, a Harvested one-shot does not); a planting of an unknown crop id is skipped, not a load failure.
- [ ] Validate command green.
- [ ] Every race test in this ticket runs its writers on two real threads: each `FarmStore` it races is built with `io = Dispatchers.IO` (or over a database the test opens itself), never with `io = RoomTestDb.io`, which is one thread (`RoomTestDb.kt` about lines 48–71): a store built on it queues the second write behind the first, hiding the race (sprint-6a LANES rule 2).

## Decisions taken by agents

| Decision | Why |
|---|---|
| The lock is per farm, not per player: `plantings` is a shared domain. | LANES rule 2; `ProgressScope.kt` classes `plantings` as shared. |

## Close-out

(Implementer fills.)
