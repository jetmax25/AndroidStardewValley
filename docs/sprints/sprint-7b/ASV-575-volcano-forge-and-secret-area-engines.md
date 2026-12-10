# ASV-575: Store reached Volcano floors and opened secret areas, and browse the Forge

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-561 (`caveguide/CaveAreaTables.kt`, `CaveAreaFixtures`), ASV-562 (`caveguide/CaveGuideDomains.kt`: `volcano`, `caveAreas`) |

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

- [ ] `VolcanoForgeAreasTest` ports all 10 iOS cases by name: `floorFlagsPerFarmAndForgeReached` (flag `volcano-10` for the forge floor; per farm; after `FarmStore.advanceDay` the forge stays reached: `volcano` is not daily), `forgeFloorComesFromTheData`, `filterByAppliesToReturnsOnlyMatches`, `filterOverRealTable`, `searchAndCostLines`, `searchIsDiacriticInsensitive`, `nameOrderIsCaseInsensitive`, `hideCompletedAndSortModes`, `alphabeticalIsCaseInsensitive`, `realAreasInGameOrder`.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 350 iOS lines: `VolcanoProgress.swift` 64, `CaveSecretAreasChecklist.swift` 67, `ForgeBrowser.swift` 52, `VolcanoForgeAreasTests.swift` 164. | Budget. |
| Toggles are one transaction (`FarmStore.toggleCompleted`), as iOS's `store.toggle`. | LANES rule 2 needs no extra lock for a one-row toggle. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
