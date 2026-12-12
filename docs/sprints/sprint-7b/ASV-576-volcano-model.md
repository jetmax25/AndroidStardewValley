# ASV-576: Build the Volcano Dungeon model: floors, features, the Forge line, the dwarf shop and the Ginger Island banner

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-575 (`caveguide/VolcanoProgress.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Cave guide
**iOS reference (at `034ccf35`):** `Packages/CaveGuideFeature/Sources/CaveGuideFeature/CaveAreasViewModels.swift:14-25` (`CaveAreaAction`: item, monster, forge, dwarf shop), `:28-63` (`CaveAreasText`: feature names "Dwarf shop", "Parrot exit", "Chest", "Forge", "Caldera"; target names "Weapons", "Innate", "Rings", "Axe", "Fishing rod", "Hoe", "Pickaxe", "Watering can", "Pan"; `number` :54-62 with en_US_POSIX grouping, "1,000" in every locale), `:65-163` (`VolcanoFloorRow`: chips for Forge and Dwarf shop only (`chipFeatures` :82), other features as the subtitle, "Reached" / "Not reached", "Resources: …", "Monsters: …", the accessibility label, actions "Open Forge", "Show Dwarf shop", "Open <resource>", "Show <monster>" only when monsters open; `VolcanoShopRow` :138: "<name> recipe", price "1,000g" or "<currency> ×N", "Always in stock" / "N% chance each day" / "Some days" / "Until bought", "Limit N"), `:165-304` (`VolcanoViewModel`: `listID` `caveGuide.volcano` :168, placeholder "Search floors", screen name "Volcano Dungeon", `lockedBannerText` :171 while the farm has not unlocked Ginger Island, "Forge reached" / "Forge: not reached yet (floor 10)", "Floors" and "Dwarf shop" titles, `dwarfShopAnchor` :176; menu without a sort section, hide completed hides reached floors; search over the row's words, the shop not searched; `toggle`, `perform` (Forge → `openForge`, dwarf shop → `scrollTarget`), `openItem`, `resolve`). Tests ported: `Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/CaveAreasScreenTests.swift:54` `testVolcanoReachedFlagsPersistPerFarm`, `:76` `testTheForgeLineFollowsTheForgeFloorsFlag`, `:87` `testTheGingerIslandBannerFollowsTheFarmsFlagBothWays`, `:106` `testVolcanoHideCompletedHidesReachedFloorsDeviceWide`, `:128` `testVolcanoSearchNarrowsTheFloorsAndNoMatchesClearsIt`, `:149` `testTheFloorRowsCarryTheirFeaturesResourcesAndMonsters`, `:179` `testTheFeatureChipsOpenTheForgeAndShowTheDwarfShop` (model half), `:191` `testTheDwarfShopShowsItemPriceAndCurrency`; setup `:1-53`.

## Scope

- `…/caveguide/CaveAreasText.kt` (new): `CaveAreaAction`, the feature and target names, `number(value)` with `,` grouping in every locale (`DecimalFormat("#,##0", DecimalFormatSymbols(Locale.US))`).
- `…/caveguide/VolcanoModel.kt` (new): one `StateFlow` (floor rows, shop rows, the Forge line, the banner from the farm's `gingerIslandUnlocked` through `FarmStore.farms()`, empty state, scroll target) over `VolcanoProgress`, display options `caveGuide.volcano` (`ListDisplayOptionsMenu` with `showsSortSection = false`); `toggle(floor)`, `perform(action)` (an `openForge` callback the screen sets; the dwarf shop sets `scrollTarget`), `openItem`, nullable `showMonster`, `resolve`. Writes pass the viewed player at write time (DECISIONS A20).

## Out of scope

- The screen (ASV-578). The Forge and secret-area models (ASV-577).

**Files:** new `…/caveguide/{CaveAreasText,VolcanoModel}.kt`; test `test/…/caveguide/VolcanoModelTest.kt` (new). About 470 lines.

## Acceptance criteria

- [x] `VolcanoModelTest` ports by name, with iOS's strings: `volcanoReachedFlagsPersistPerFarm` (flag `volcano-3`; per farm), `theForgeLineFollowsTheForgeFloorsFlag`, `theGingerIslandBannerFollowsTheFarmsFlagBothWays` (the banner text exactly; gone after the farm's flag turns on through `FarmStore.updateContext`; back when off), `volcanoHideCompletedHidesReachedFloorsDeviceWide` (saved under `caveGuide.volcano`; all-done state), `volcanoSearchNarrowsTheFloorsAndNoMatchesClearsIt`, `theFloorRowsCarryTheirFeaturesResourcesAndMonsters` (floor 5: chip Dwarf shop, subtitle "Parrot exit", label "Floor 5, Dwarf shop, Parrot exit"; floor 10 "Open Forge", "Caldera"; floor 1: 15 resources, 8 monsters, 23 actions with monsters open, the last "Show Tiger Slime"), `theFeatureChipsOpenTheForgeAndShowTheDwarfShop` (model half: "Open Forge" calls `openForge` once; "Show Dwarf shop" sets the scroll target to the dwarf-shop anchor and calls nothing), `theDwarfShopShowsItemPriceAndCurrency` ("1,000g · Always in stock", "Cinder Shard ×100 · Always in stock", "Ginger Ale recipe", "1,000g · Until bought · Limit 1", "1,200g · 50% chance each day", "10,000g · Always in stock").
- [x] `VolcanoModelTest.numberGroupsInEveryLocale`: with the default locale German, `number(10000)` is "10,000".
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 480 iOS lines: `CaveAreasViewModels.swift:1-304`, eight cases about 150, setup about 25. | Budget. |
| The "Open Forge" push is the screen's (`openForge` set from composition, cleared on dispose); the model only calls it. | DECISIONS A22: a callback into the UI is set from composition. |
| Constructor `VolcanoModel(tables, store, farmId, displayOptions, scope, player: ChecklistPlayer = HOST, openItem, showMonster = null)`, the ASV-564 pattern: keyed on the farm id (A13), reads the host's flags (`volcano` is shared), writes through `VolcanoProgress`, which asks `player.forWrite(farmId)` at write time (A20). | One co-op pattern; A13, A20. |
| `state` is one `combine` of `VolcanoProgress.reachedIds()`, the farm's `gingerIslandUnlocked` (`FarmStore.farms()`, distinct), `menu.options`, `search` and the scroll target; rows call the pure `isReached` / `forgeReached` on the one flag set (ASV-575's note). No `reload()`: every change arrives through a flow. | One read per state keeps rows, the Forge line and the banner consistent. |
| iOS's farm switch in the tests becomes a second model on farm B (the model is keyed on its farm id, as ASV-564); the device-wide hide-completed is read by the farm-B model's menu. | A13. |
| `scrollTarget` is in the state and settable only by "Show Dwarf shop"; `clearScrollTarget()` is the screen's "then clears" (iOS assigns `nil`). | iOS `@Published var scrollTarget`. |
| `toggle(floor)` is a check-off (rule 17 comment); the test asserts the `volcano-3` completion flag. `toggle` of a floor the table lacks does nothing (iOS `guard`). | LANES rule 17. |
| `CaveAreasText.number` builds a new `DecimalFormat("#,##0", DecimalFormatSymbols(Locale.US))` per call. | `DecimalFormat` is not thread-safe. |
| Three Android-only cases: `numberGroupsInEveryLocale` (acceptance), `beforeTheFirstReadTheStateIsNotLoaded` (rule 6), `withNoForgeFloorTheForgeLineIsAbsent` (a table with no forge floor: no Forge line, no "Open Forge"). | Rule 6; the caller's "no forge floor" path. |

## Close-out

- **Done.** `caveguide/CaveAreasText.kt`: `CaveAreaAction` (`Target.Item`, `Monster`, `Forge`, `DwarfShop`), `CaveAreasText.featureName`, `targetName`, `number`. `caveguide/VolcanoModel.kt`: `VolcanoFloorRow` (`title`, `chipFeatures`, `subtitle`, `monstersText`, `stateText`, `accessibilityLabel`, `actions`, `CHIP_FEATURES`, `action(feature)`), `VolcanoShopRow`, `VolcanoState` (`isLoaded`, `lockedBanner`, `forgeText`, `rows`, `shopRows`, `emptyState`, `scrollTarget`, `search`, `options`, `shownFloors`), `VolcanoModel` (`state`, `menu`, `search`, `openForge`, `toggle`, `perform`, `openItem`, `clearScrollTarget`, `resolve`, `monstersOpen`; `LIST_ID`, `PLACEHOLDER`, `SCREEN_NAME`, `LOCKED_BANNER_TEXT`, `FORGE_REACHED_TEXT`, `FLOORS_TITLE`, `DWARF_SHOP_TITLE`, `DWARF_SHOP_ANCHOR`, `matches`).
- **Review of #359.** Merged `origin/master` first. `theGingerIslandBannerFollowsTheFarmsFlagBothWays` now checks that farm B keeps the banner while farm A's flag is on. `theFloorRowsCarryTheirFeaturesResourcesAndMonsters` runs "Open Copper Ore" → `opened == ["(O)378"]` (iOS `CaveAreasScreenTests.swift:335-337`). New `toggleOfAnUnknownFloorStoresNothing`. Mutants: X1 `farms.firstOrNull()` killed by `theGingerIslandBannerFollowsTheFarmsFlagBothWays`; X2 `is Target.Item -> Unit` killed by `theFloorRowsCarryTheirFeaturesResourcesAndMonsters`; X4 unknown floor toggles the last floor, killed by `toggleOfAnUnknownFloorStoresNothing`. Baseline `VolcanoModelTest` 12/12.
- **Tests added.** `VolcanoModelTest` (12, with `toggleOfAnUnknownFloorStoresNothing` from the review; first round 11): the eight iOS names in the first box, `numberGroupsInEveryLocale`, `beforeTheFirstReadTheStateIsNotLoaded`, `withNoForgeFloorTheForgeLineIsAbsent`. Targeted run: 11 tests, 0 failures.
- **Evidence.** Validate: `assembleDebug lintDebug performanceTest` BUILD SUCCESSFUL; `testDebugUnitTest verifyRoborazziDebug` BUILD SUCCESSFUL, 424 classes, 4174 tests, 0 failures. Python: `Reference data ok`, `missing 0`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`.
- **Mutations** (each applied alone by a script, `VolcanoModelTest` run, file restored; 11 of 11 killed):

  | # | Mutation | Killed by |
  |---|---|---|
  | M1 | `toggle` only sets the flag (`setReached(row, true)`) | `volcanoReachedFlagsPersistPerFarm` |
  | M2 | Forge line condition inverted | `theForgeLineFollowsTheForgeFloorsFlag` |
  | M3 | banner always shown | `theGingerIslandBannerFollowsTheFarmsFlagBothWays` |
  | M4 | hide-completed ignored | `volcanoHideCompletedHidesReachedFloorsDeviceWide` |
  | M5 | search drops monster names | `volcanoSearchNarrowsTheFloorsAndNoMatchesClearsIt` |
  | M6 | monster actions with `showMonster` null | `theFloorRowsCarryTheirFeaturesResourcesAndMonsters` |
  | M7 | "Show Dwarf shop" calls `openForge` | `theFeatureChipsOpenTheForgeAndShowTheDwarfShop` |
  | M8 | "Until purchased" | `theDwarfShopShowsItemPriceAndCurrency` |
  | M9 | `number` with the default locale's symbols | `numberGroupsInEveryLocale` |
  | M10 | Forge line falls back to the last floor | `withNoForgeFloorTheForgeLineIsAbsent` |
  | M11 | initial state `isLoaded = true` | `beforeTheFirstReadTheStateIsNotLoaded` (and three more) |

- **A19.** The merge-base diff lists the ticket's three Files and this ticket file only.

### Notes for dependent tickets

- **ASV-577 (Forge, secret areas):** `CaveAreaAction` and `CaveAreasText.targetName` (iOS order: Weapons, Innate, Rings, Axe, Fishing rod, Hoe, Pickaxe, Watering can, Pan) are in `caveguide/CaveAreasText.kt`; `number` for any figure.
- **ASV-578 (screen):** build the model on `rememberKeyedScope(farmId, …)` (A14; `state` is `SharingStarted.Eagerly`); pass `player = ChecklistPlayer(coop)`, `openItem`, `showMonster` only when the monster id is in the table; set `openForge` in a `DisposableEffect` and clear it on dispose (A22); bind the search field to `model.search` (`rememberSaveable` text); draw the header alone while `!state.isLoaded`; scroll to `DWARF_SHOP_ANCHOR` when `state.scrollTarget` is set, then call `clearScrollTarget()`; run `toggle` through `launchEdit`; menu is `model.menu` (no sort section).
