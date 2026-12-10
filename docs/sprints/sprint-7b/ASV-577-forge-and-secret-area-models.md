# ASV-577: Build the Forge and secret-area list models

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-576 (`caveguide/CaveAreasText.kt`: `CaveAreaAction`, target names), ASV-575 (`caveguide/ForgeBrowser.kt`, `CaveSecretAreasChecklist.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Cave guide
**iOS reference (at `034ccf35`):** `Packages/CaveGuideFeature/Sources/CaveGuideFeature/CaveAreasViewModels.swift:306-347` (`ForgeRow`: name, effect, "For: Axe, Hoe", cost chips "Cinder Shard ×20", label with "Cost: …", actions "Open <cost item>"), `:349-444` (`ForgeViewModel`: `listID` `caveGuide.forge` :352, placeholder "Search enchantments", screen name "Forge"; the "Applies to" pills stored in the list's `extras` under `appliesTo` :356 with the target's raw value, none for "All"; section key "Applies to" :358; in-game sort titled "By item" :361 (grouped by target order), A–Z by name; no completed section; `setAppliesTo` :429; search by name only), `:446-563` (`SecretAreaRow`: "Done" / "Not done", "Needs: …", "Open <item>"; `SecretAreasViewModel`: `listID` `caveGuide.secretAreas` :489, placeholder "Search areas", screen name "Secret areas"; hide completed, A–Z; `toggle` :545, `perform`, `resolve`). Tests ported: `Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/CaveAreasScreenTests.swift:208` `testForgePillsRestrictTheListAndAreSaved`, `:237` `testForgeSearchMatchesByNameOnly`, `:256` `testForgeSortsInGameByTargetAndAToZByName`, `:273` `testAForgeRowShowsEffectTargetsAndCostChips`, `:284` `testSecretAreasHideCompletedAndSort`, `:314` `testSecretAreasOverTheShippedTable`, `:328` `testTappingACostItemCallsOpenItemWithItsID`.

## Scope

- `…/caveguide/ForgeModel.kt` (new): rows over `ForgeBrowser`, the pill section ("All", then the nine targets in order) through `ListDisplayOptionsMenu`'s `extraSections` and `update` (`extras["appliesTo"]` = raw value, removed for "All"), sort "By item" / A–Z, search, empty state, `perform` (cost chips open `openItem`).
- `…/caveguide/SecretAreasModel.kt` (new): rows over `CaveSecretAreasChecklist`, display options `caveGuide.secretAreas` (sort and completed sections), search, `toggle(id)`, `perform`, empty state. Writes pass the viewed player at write time (DECISIONS A20).

## Out of scope

- The screens (ASV-579).

**Files:** new `…/caveguide/{ForgeModel,SecretAreasModel}.kt`; test `test/…/caveguide/ForgeAndSecretAreasModelTest.kt` (new). About 420 lines.

## Acceptance criteria

- [ ] `ForgeAndSecretAreasModelTest` ports by name, with iOS's strings: `forgePillsRestrictTheListAndAreSaved` (26 rows; pills "All", "Weapons", "Innate", "Rings", "Axe", "Fishing rod", "Hoe", "Pickaxe", "Watering can", "Pan"; Axe shows "Efficient", "Powerful", "Shaving", "Swift" and saves `extras["appliesTo"] = "axe"`; Rings saves `ring-combine` and a new model reads it; All saves no key; the sheet's sections are the sort section only), `forgeSearchMatchesByNameOnly`, `forgeSortsInGameByTargetAndAToZByName`, `aForgeRowShowsEffectTargetsAndCostChips`, `secretAreasHideCompletedAndSort`, `secretAreasOverTheShippedTable`, `tappingACostItemCallsOpenItemWithItsId`.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 390 iOS lines: `CaveAreasViewModels.swift:306-563` 258, seven cases about 130. | Budget. |
| The pill choice is saved in the list's `extras` with iOS's key and raw values (`ui/design/ListDisplayOptions.kt:90-125`: `{"extras":{"appliesTo":"axe"}}`). | Persisted names are iOS's. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
