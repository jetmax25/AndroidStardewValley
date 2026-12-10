# ASV-576: Build the Volcano Dungeon model: floors, features, the Forge line, the dwarf shop and the Ginger Island banner

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-575 (`caveguide/VolcanoProgress.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Cave guide
**iOS reference (at `034ccf35`):** `Packages/CaveGuideFeature/Sources/CaveGuideFeature/CaveAreasViewModels.swift:14-25` (`CaveAreaAction`: item, monster, forge, dwarf shop), `:28-63` (`CaveAreasText`: feature names "Dwarf shop", "Parrot exit", "Chest", "Forge", "Caldera"; target names "Weapons", "Innate", "Rings", "Axe", "Fishing rod", "Hoe", "Pickaxe", "Watering can", "Pan"; `number` :54-62 with en_US_POSIX grouping, "1,000" in every locale), `:65-163` (`VolcanoFloorRow`: chips for Forge and Dwarf shop only (`chipFeatures` :82), other features as the subtitle, "Reached" / "Not reached", "Resources: …", "Monsters: …", the accessibility label, actions "Open Forge", "Show Dwarf shop", "Open <resource>", "Show <monster>" only when monsters open; `VolcanoShopRow` :138: "<name> recipe", price "1,000g" or "<currency> ×N", "Always in stock" / "N% chance each day" / "Some days" / "Until bought", "Limit N"), `:165-304` (`VolcanoViewModel`: `listID` `caveGuide.volcano` :168, placeholder "Search floors", screen name "Volcano Dungeon", `lockedBannerText` :171 while the farm has not unlocked Ginger Island, "Forge reached" / "Forge: not reached yet (floor 10)", "Floors" and "Dwarf shop" titles, `dwarfShopAnchor` :176; menu without a sort section, hide completed hides reached floors; search over the row's words, the shop not searched; `toggle`, `perform` (Forge → `openForge`, dwarf shop → `scrollTarget`), `openItem`, `resolve`). Tests ported: `Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/CaveAreasScreenTests.swift:54` `testVolcanoReachedFlagsPersistPerFarm`, `:76` `testTheForgeLineFollowsTheForgeFloorsFlag`, `:87` `testTheGingerIslandBannerFollowsTheFarmsFlagBothWays`, `:106` `testVolcanoHideCompletedHidesReachedFloorsDeviceWide`, `:128` `testVolcanoSearchNarrowsTheFloorsAndNoMatchesClearsIt`, `:149` `testTheFloorRowsCarryTheirFeaturesResourcesAndMonsters`, `:179` `testTheFeatureChipsOpenTheForgeAndShowTheDwarfShop` (model half), `:191` `testTheDwarfShopShowsItemPriceAndCurrency`; setup `:1-53`.

## Scope

- `…/caveguide/CaveAreasText.kt` (new): `CaveAreaAction`, the feature and target names, `number(value)` with `,` grouping in every locale (`DecimalFormat("#,##0", DecimalFormatSymbols(Locale.US))`).
- `…/caveguide/VolcanoModel.kt` (new): one `StateFlow` (floor rows, shop rows, the Forge line, the banner from the farm's `gingerIslandUnlocked` through `FarmStore.farms()`, empty state, scroll target) over `VolcanoProgress`, display options `caveGuide.volcano` (`ListDisplayOptionsMenu` with `showsSortSection = false`); `toggle(floor)`, `perform(action)` (an `openForge` callback the screen sets; the dwarf shop sets `scrollTarget`), `openItem`, nullable `showMonster`, `resolve`. Writes pass the viewed player at write time (DECISIONS A20).

## Out of scope

- The screen (ASV-578). The Forge and secret-area models (ASV-577).

**Files:** new `…/caveguide/{CaveAreasText,VolcanoModel}.kt`; test `test/…/caveguide/VolcanoModelTest.kt` (new). About 470 lines.

## Acceptance criteria

- [ ] `VolcanoModelTest` ports by name, with iOS's strings: `volcanoReachedFlagsPersistPerFarm` (flag `volcano-3`; per farm), `theForgeLineFollowsTheForgeFloorsFlag`, `theGingerIslandBannerFollowsTheFarmsFlagBothWays` (the banner text exactly; gone after the farm's flag turns on through `FarmStore.updateContext`; back when off), `volcanoHideCompletedHidesReachedFloorsDeviceWide` (saved under `caveGuide.volcano`; all-done state), `volcanoSearchNarrowsTheFloorsAndNoMatchesClearsIt`, `theFloorRowsCarryTheirFeaturesResourcesAndMonsters` (floor 5: chip Dwarf shop, subtitle "Parrot exit", label "Floor 5, Dwarf shop, Parrot exit"; floor 10 "Open Forge", "Caldera"; floor 1: 15 resources, 8 monsters, 23 actions with monsters open, the last "Show Tiger Slime"), `theFeatureChipsOpenTheForgeAndShowTheDwarfShop` (model half: "Open Forge" calls `openForge` once; "Show Dwarf shop" sets the scroll target to the dwarf-shop anchor and calls nothing), `theDwarfShopShowsItemPriceAndCurrency` ("1,000g · Always in stock", "Cinder Shard ×100 · Always in stock", "Ginger Ale recipe", "1,000g · Until bought · Limit 1", "1,200g · 50% chance each day", "10,000g · Always in stock").
- [ ] `VolcanoModelTest.numberGroupsInEveryLocale`: with the default locale German, `number(10000)` is "10,000".
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 480 iOS lines: `CaveAreasViewModels.swift:1-304`, eight cases about 150, setup about 25. | Budget. |
| The "Open Forge" push is the screen's (`openForge` set from composition, cleared on dispose); the model only calls it. | DECISIONS A22: a callback into the UI is set from composition. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
