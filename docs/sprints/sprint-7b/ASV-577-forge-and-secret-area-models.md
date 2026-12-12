# ASV-577: Build the Forge and secret-area list models

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-576 (`caveguide/CaveAreasText.kt`: `CaveAreaAction`, target names), ASV-575 (`caveguide/ForgeBrowser.kt`, `CaveSecretAreasChecklist.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Cave guide
**iOS reference (at `034ccf35`):** `Packages/CaveGuideFeature/Sources/CaveGuideFeature/CaveAreasViewModels.swift:306-347` (`ForgeRow`: name, effect, "For: Axe, Hoe", cost chips "Cinder Shard ×20", label with "Cost: …", actions "Open <cost item>"), `:349-444` (`ForgeViewModel`: `listID` `caveGuide.forge` :352, placeholder "Search enchantments", screen name "Forge"; the "Applies to" pills stored in the list's `extras` under `appliesTo` :356 with the target's raw value, none for "All"; section key "Applies to" :358; in-game sort titled "By item" :361 (grouped by target order), A–Z by name; no completed section; `setAppliesTo` :429; search by name only), `:446-563` (`SecretAreaRow`: "Done" / "Not done", "Needs: …", "Open <item>"; `SecretAreasViewModel`: `listID` `caveGuide.secretAreas` :489, placeholder "Search areas", screen name "Secret areas"; hide completed, A–Z; `toggle` :545, `perform`, `resolve`). Tests ported: `Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/CaveAreasScreenTests.swift:208` `testForgePillsRestrictTheListAndAreSaved`, `:237` `testForgeSearchMatchesByNameOnly`, `:256` `testForgeSortsInGameByTargetAndAToZByName`, `:273` `testAForgeRowShowsEffectTargetsAndCostChips`, `:284` `testSecretAreasHideCompletedAndSort`, `:314` `testSecretAreasOverTheShippedTable`, `:328` `testTappingACostItemCallsOpenItemWithItsID`.

## Scope

- `…/caveguide/ForgeModel.kt` (new): rows over `ForgeBrowser`, the pill section ("All", then the nine targets in order) through `ListDisplayOptionsMenu`'s `extraSections` and `update` (`extras["appliesTo"]` = raw value, removed for "All"), sort "By item" / A–Z, search, empty state, `perform` (cost chips open `openItem`).
- `…/caveguide/SecretAreasModel.kt` (new): rows over `CaveSecretAreasChecklist`, display options `caveGuide.secretAreas` (sort and completed sections), search, `toggle(id)`, `perform`, empty state. Writes pass the viewed player at write time (DECISIONS A20).

## Out of scope

- The screens (ASV-579).

**Files:** new `…/caveguide/{ForgeModel,SecretAreasModel}.kt`; test `test/…/caveguide/ForgeAndSecretAreasModelTest.kt` (new). About 420 lines.

## Acceptance criteria

- [x] `ForgeAndSecretAreasModelTest` ports by name, with iOS's strings: `forgePillsRestrictTheListAndAreSaved` (26 rows; pills "All", "Weapons", "Innate", "Rings", "Axe", "Fishing rod", "Hoe", "Pickaxe", "Watering can", "Pan"; Axe shows "Efficient", "Powerful", "Shaving", "Swift" and saves `extras["appliesTo"] = "axe"`; Rings saves `ring-combine` and a new model reads it; All saves no key; the sheet's sections are the sort section only), `forgeSearchMatchesByNameOnly`, `forgeSortsInGameByTargetAndAToZByName`, `aForgeRowShowsEffectTargetsAndCostChips`, `secretAreasHideCompletedAndSort`, `secretAreasOverTheShippedTable`, `tappingACostItemCallsOpenItemWithItsId`.
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 390 iOS lines: `CaveAreasViewModels.swift:306-563` 258, seven cases about 130. | Budget. |
| The pill choice is saved in the list's `extras` with iOS's key and raw values (the stored JSON carries `{"extras":{"appliesTo":"axe"}}`, `ListDisplayOptionsStore.save`). | Persisted names are iOS's. |
| Constructors: `ForgeModel(tables, displayOptions, scope, openItem)` (no store or farm: nothing on the Forge is per farm) and `SecretAreasModel(tables, store, farmId, displayOptions, scope, player = ChecklistPlayer.HOST, openItem)`, the ASV-576 pattern. | A13 (secret areas keyed on the farm id), A20 (write player at write time); iOS's `ForgeViewModel` reads no farm state (the screen still draws the farm line: iOS `makeForge` passes the farm name). |
| `ForgeModel.state` holds its real first value from construction (no `isLoaded`): the rows come from tables already in memory. `SecretAreasState.isLoaded` is false until the first flag read. | Rule 6 header-only loading applies to the list that waits on the store only. |
| The "By item" sort is `ListDisplayOptionsMenu.InGameSort(title = "By item")` (stored value `inGame`); the rank is the first target's `ForgeTarget` ordinal, a stable sort over `ForgeBrowser`'s by-name order. | iOS `ForgeViewModel.reload()` ranks by the minimum `Target.allCases` index. |
| `resolve(AllDone)` on the Forge does nothing; `resolve(NoMatches)` clears the pill and the search. An unknown saved pill value reads as "All". | iOS `guard state == .noMatches`; `Target(rawValue:)` is nil for an unknown value. |
| `toggle(id)` of an unknown area writes nothing (iOS `guard`). The box is a check-off (rule 17 comment); the test asserts the `caveAreas` completion flag. | LANES rule 17. |
| Only an item target opens anything in both models; monster, Forge and dwarf-shop targets are the Volcano screen's. | iOS `perform` matches `.item` only. |
| The Volcano half of `testTappingACostItemCallsOpenItemWithItsID` ("Open Copper Ore" opens `(O)378`) is in `VolcanoModelTest.theFloorRowsCarryTheirFeaturesResourcesAndMonsters` (ASV-576's review) and is repeated in this ticket's `tappingACostItemCallsOpenItemWithItsId`, so the test file has all three of iOS's assertions. | The ASV-576 review said ASV-577 may need to cover it. |
| `forgeReachedWithNoForgeFloorIsFalse` (ASV-575's note): `VolcanoProgress.forgeReached` is false on a table with no forge floor, with every floor reached. | Closes the untested branch. |

## Close-out

- **Done.** `caveguide/ForgeModel.kt`: `ForgeRow` (`Cost.chipTitle`, `appliesToText`, `accessibilityLabel`, `actions`), `ForgeState` (`rows`, `emptyState`, `appliesTo`, `search`, `options`, `shownNames`), `ForgeModel` (`state`, `menu`, `search`, `setAppliesTo`, `perform`, `resolve`; `LIST_ID`, `PLACEHOLDER`, `SCREEN_NAME`, `APPLIES_TO_EXTRA`, `APPLIES_TO_SECTION_KEY`, `ALL_TITLE`, `IN_GAME_SORT_TITLE`). `caveguide/SecretAreasModel.kt`: `SecretAreaRow` (`stateText`, `accessibilityLabel`, `actions`), `SecretAreasState` (`isLoaded`, `rows`, `emptyState`, `search`, `options`, `shownNames`), `SecretAreasModel` (`state`, `menu`, `search`, `toggle(id)`, `perform`, `resolve`; `LIST_ID`, `PLACEHOLDER`, `SCREEN_NAME`).
- **Tests added.** `ForgeAndSecretAreasModelTest` (20): the seven iOS names in the first box, plus Android's `onlyAnItemTargetOpensAnythingOnTheForgeAndTheAreas`, `anAreasBoxWritesItsFlagOnItsOwnFarmOnly` (two farms), `toggleOfAnUnknownAreaStoresNothing`, `aWriteAfterASwitchToAFarmhandLandsOnTheHost` (A20), `searchComparesTrimmedText`, `anUnknownItemKeepsItsRawIdAsItsName`, `anUnknownSavedPillShowsAll`, `resolveAllDoneChangesNothingOnTheForge`, `theForgeHasItsRowsFromConstruction`, `beforeTheFirstReadTheAreasStateIsNotLoaded`, `forgeReachedWithNoForgeFloorIsFalse`, `aPillThatMatchesNothingIsNoMatchesAndResolveClearsIt`, `theScreenWordsAndSavedIds`. Targeted run: 20 tests, 0 failures.
- **Evidence.** `assembleDebug lintDebug performanceTest`: BUILD SUCCESSFUL in 1m 56s. `testDebugUnitTest verifyRoborazziDebug`: BUILD SUCCESSFUL in 9m 27s, 434 classes, 4269 tests, 0 failures. Python: `Reference data ok`, `missing 0`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`.
- **Mutations:** 13 of 13 killed (table in the PR body). Review round: Y1 (`LIST_ID = "caveGuide.forge2"`) killed by `forgePillsRestrictTheListAndAreSaved`, `resolveAllDoneChangesNothingOnTheForge`, `theScreenWordsAndSavedIds`; X5 (`filtersActive` ignores the pill) killed by `aPillThatMatchesNothingIsNoMatchesAndResolveClearsIt`.
- **Follow-up (N8).** `CaveNameOrder` uses the JDK `Collator` in JVM tests and Android's ICU one on a device; the A-Z order "+1-2 Defense", "+1-3 Crit. Chance", "+1-5 Attack" is asserted on the JVM only. Check it on a device in the Forge screen ticket or the exit demo.
- **No screenshots** (logic layer). Nothing left.

### Notes for dependent tickets

- **ASV-579 (screens):** `ForgeModel(tables, displayOptions, scope, openItem)` on `rememberKeyedScope` (A14; `state` is `SharingStarted.Eagerly`, first value already real); `SecretAreasModel(tables, store, farmId, displayOptions, scope, player = ChecklistPlayer(coop), openItem)`, header alone while `!state.isLoaded`; `toggle(id)` through `launchEdit`. Both menus are `model.menu`: the Forge's pills come from `menu.layout(listOf(ForgeModel.APPLIES_TO_SECTION_KEY)).pills` (its sheet holds the sort only); the secret areas' are the standard "Sort" and "Completed" sections. Bind the search fields to `model.search`; a row's chips call `model.perform(action)`; the empty row calls `model.resolve(state.emptyState)`. The Forge model has no farm; the screen still draws the farm line (iOS `makeForge` passes `farmName`). The search text is the screen's `rememberSaveable` pushed into `model.search` (A13); the model never holds it across a screen rebuild. Row accessibility: `ForgeRow.accessibilityLabel` / `actions`, `SecretAreaRow.stateText` ("Done" / "Not done") / `accessibilityLabel` / `actions`.

