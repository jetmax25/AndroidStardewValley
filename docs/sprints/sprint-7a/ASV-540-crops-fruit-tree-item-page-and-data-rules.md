# ASV-540: Crops parity: a fruit tree row opens the fruit's item page with the tree as its "Crops details", and the table rules iOS's loader applies (BACKLOG 13.5.3, 13.5.4)

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-538 (`itemdetail/ItemDetailViewModel.kt`: the moved to-do link, then this ticket's domain override) |

**Backlog:** `docs/sprints/BACKLOG.md` 13.5.3, 13.5.4 (deleted from the backlog by the sprint-7 plan).
**Parity row:** `docs/parity/MATRIX.md` → Crops (profit, my plantings, fruit trees, best use) (fixes on a ticked row)
**iOS reference (at `034ccf35`):**
- `Packages/CropsFeature/Sources/CropsFeature/CropsListViewController.swift:348-359`: a fruit tree row calls `openItem(tree.fruitItemID) { CropsFeatureFactory.makeFruitTreeDetail(tree, dependencies: deps) }` (the fruit's item page, the tree page as its domain detail); the direct push is only the fallback with no `openItem`.
- `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:717-721` (`cropsDeps`: `openItem: itemOpener(on: nav, domainName: "Crops")`), `:2349-2357` (`itemOpener`), `:2362-2376` (`openFindingDetail`: a detail the caller passes wins, titled with the caller's `domainName`), `:2301-2319` (`openItem`).
- `Packages/ItemDetailFeature/Sources/ItemDetailFeature/ItemDetailViewModel.swift:245-248` (`domainDetailTitle`: "<domainName> details" when a domain detail is given).
- `Packages/GuideData/Sources/GuideData/PipelineRows.swift:37-46` (`StatRow.dto`: a quality is kept only when price, energy and health all exist), `:49-63` (`QualityStatsRow.dto`), `:225-243` (`FruitTreeRow.dto`: `seasons.compactMap(GDSeason.init)`, nil when any season is unknown, the known ones in the table's order); `PipelineGuideDataLoader.swift:661-662` (`compactMap(\.dto)`: the loader drops such a tree).
- Test: `Packages/CropsFeature/Tests/CropsFeatureTests/CropsPlanningTests.swift:174` `testFruitTreesFollowTheSeasonAndNeverTheCut` (its `opened == ["(O)638"]`, "the fruit's item screen").

## Scope

- **13.5.3** A Crops fruit-tree row pushes the tree page directly (`…/ui/crops/CropsScreen.kt:131`, `onOpenTree = { row -> deps.push(CropsRoutes.fruitTree(tab, row.tree.id)) }`; the KDoc `:80-82` records the difference). The universal item route `item/{id}` is registered in `ui/shell/StardewShell.kt` (`ShellRoutes.item` `:514`, `itemPattern` `:532`, `sharedTabDestinations` `:477-494`), which no sprint-7 ticket may edit after ASV-500. So the optional domain lives in Crops' own route file, not on `item/{id}`:
  - `…/ui/crops/CropsRoutes.kt`: `CropsRoutes.fruitItem(tab, treeId)` = `tab/<key>/fruitTree/{id}/item`, registered in `cropsDestinations(tab, deps)` on every tab. It looks the tree up in `FruitTrees.json` and shows `ItemDetailScreen` for `tree.fruitItemId` with the domain override "Crops" (so the button reads "Crops details", as iOS `domainName: "Crops"`), whose domain button pushes `CropsRoutes.fruitTree(tab, treeId)`; its item links push `ShellRoutes.item(tab, id)` (`deps.openItem`) and its "Loved by" tiles `ShellRoutes.villager(tab, name)` (read, not edited). An unknown tree id shows the item page of nothing (the page's own empty state) rather than crashing.
  - `…/ui/itemdetail/ItemDetailScreen.kt`: the route-level `ItemDetailScreen(itemId, …)` (`:62-74`) takes `domainName: String? = null`, part of the `viewModel` key (`"item/$itemId"`, `:70`) when set.
  - `…/itemdetail/ItemDetailViewModel.kt`: the app constructor (`:117-130`) takes that `domainName` override and uses it before `ItemDomain(guideData).name(id)` (`:128`), as iOS's caller-given detail wins over `domainDetail(for:)`.
  - `…/ui/crops/CropsScreen.kt:131` pushes `CropsRoutes.fruitItem(tab, row.tree.id)`; the KDoc (`:80-82`) and `CropsRoutes.kt`'s header say what iOS does.
- **13.5.4** latent table rules (`…/crops/CropsRows.kt`, `…/crops/CropsListModel.kt`):
  - `CropRow.sellPrice` (`CropsRows.kt:51`, `stats.base?.price`) shows the normal quality's price even when its energy or health is missing; iOS's `StatRow.dto` drops that quality, so `stats[.common]?.price` is nil. Return null unless `base` has price, energy and health (the rule `CropPageFacts.statRows` already applies, `…/ui/crops/CropPageScreen.kt:190-204`); the Price sort (`CropsListModel.kt:52`) and the row figure (`:445`) follow.
  - A fruit tree with an unknown season name stays in the list (under All seasons, with fewer seasons drawn), where iOS's loader drops the whole tree (`FruitTreeRow.dto` nil when any season is unknown). And `knownSeasons(raw)` (`CropsRows.kt:33`, used for trees at `:39`) filters `Season.entries`, so a tree's seasons read in game order, where iOS keeps the table's order. In `CropsRows.kt` add `FruitTreeRow.isFullyKnown` (every season name is a `Season` raw value) and make `FruitTreeRow.knownSeasons` keep the table's order (`seasons.mapNotNull(Season::fromRawOrNull)`-style, never `Season.fromRaw`'s spring fallback); `CropsListModel.fruitTreeRows` (`:469-482`) drops a tree that is not fully known before the season filter, and the tree page's lookup (`…/ui/crops/FruitTreePageScreen.kt:56`, then `:122`) treats such an id as unknown (the bar "Crops" alone, as for any unknown id, `:69`), as iOS's loader never holds the tree. The tree figures (`CropsListModel.kt:485`) then draw table order with no further change. Crops keep `knownSeasons` (iOS `decodeAvailability`, `PipelineRows.swift:24-28`, is a set read back in game order).

## Out of scope

- Any edit of `ui/shell/StardewShell.kt` or of the shared `item/{id}` route (ASV-500's and the shell's).
- The Map lane's forage "Show on map" on the item page (after this ticket in `ItemDetailScreen.kt` / `ItemDetailViewModel.kt`).
- The tables themselves (synced from iOS, DECISIONS A1): nothing in the bundled `Crops.json` or `FruitTrees.json` trips either rule today.

**Files:** `…/ui/crops/CropsRoutes.kt`, `…/ui/crops/CropsScreen.kt`, `…/ui/crops/FruitTreePageScreen.kt`, `…/ui/itemdetail/ItemDetailScreen.kt`, `…/itemdetail/ItemDetailViewModel.kt`, `…/crops/CropsRows.kt`, `…/crops/CropsListModel.kt`; tests `test/…/ui/crops/CropsScreenTest.kt`, `test/…/crops/CropsListModelTest.kt`, `test/…/itemdetail/ItemDetailViewModelTest.kt`. About 260 lines.

## Acceptance criteria

- [x] `CropsScreenTest.onTheFarmTab_aCropOpensItsItem_aTreeItsPage_andMyPlantingsItsRoute` and `onTheTodayTab_…` (their shared `checkTheRoutes`, `:457-472`): a tree row lands on `tab/<key>/fruitTree/<id>/item` (was `tab/<key>/fruitTree/<id>`, `:468`), both tabs asserted by `ShellNavigator.currentRoute()`. *Evidence: `checkTheRoutes` asserts `"tab/$key/fruitTree/${tree.id}/item"`, then (review round 1) taps "Crops details" and asserts `tab/$key/fruitTree/${tree.id}`, and on Peach's fruit item page `(O)636` taps Robin's "Loved by" tile and asserts `tab/$key/villager/Robin`; both cases pass (CropsScreenTest 17/0); M9 and M10 (`ShellTab.Farm` for `tab` in those two pushes) each fail the Today case; M4 (push `fruitTree`) fails both with `expected:<…/fruitTree/(O)634[/item]> but was:<…/fruitTree/(O)634[]>`.*
- [x] `CropsScreenTest.testFruitTreesFollowTheSeasonAndNeverTheCut_opensTheFruitsItemPage` (iOS `testFruitTreesFollowTheSeasonAndNeverTheCut`'s open half): Cherry Tree's row opens the item page of `(O)638` (its bar reads "Cherry"), whose "Crops details" button pushes `tab/Farm/fruitTree/(O)638` showing the tree page; Back returns to the item page, Back again to the list. *Evidence: passes; asserts `tab/Farm/fruitTree/(O)638/item` with the header "Cherry", then `tab/Farm/fruitTree/(O)638` with the tree page's tag and "Cherry Tree", then the item route after Back and `tab/Farm/crops` after the second Back. M5 (app constructor drops the override) and M7 (domain button does nothing) each fail it (timeouts waiting for "Crops details" / the tree page).*
- [x] `ItemDetailViewModelTest.aGivenDomainName_titlesTheButton_overTheItemsOwnDomain`: the view model built with `domainName = "Crops"` for an item with no domain reads `domainDetailTitle == "Crops details"`; with none it keeps `ItemDomain`'s (existing cases green unchanged). *Evidence: passes over the shipped tables: Cherry `(O)638` null with none, "Crops details" with "Crops"; Pufferfish `(O)128` "Fishing details" with none, "Crops details" with "Crops"; an unknown id none. Built through `ItemDetailViewModel.domainLookup`, the function the app constructor uses (Decisions). M6 (`ItemDomain` first) fails it: `expected:<[Crops] details> but was:<[Fishing] details>`. ItemDetailViewModelTest and ItemStatusTest otherwise unchanged and green.*
- [x] `CropsListModelTest.aCropWhoseNormalQualityLacksEnergyOrHealth_hasNoSellPrice`: a `CropRow` whose `stats.base` has a price but no energy shows no sell figure and sorts as 0 under Price; with all three it shows the price. Fails on the old getter (recorded). *Evidence: passes; M1 (the old getter, `stats.base?.price`) fails it: `expected null, but was:<500>`.*
- [x] `CropsListModelTest.aFruitTreeWithAnUnknownSeason_isDropped`: a tree with `["spring", "monsoon"]` is in no season's list and not under All seasons. Fails on the old reader (recorded). *Evidence: passes; M2 (no `isFullyKnown` filter) fails it: `AssertionError: Spring`.*
- [x] `CropsListModelTest.aFruitTreesSeasons_readInTheTablesOrder`: a tree with `["fall", "summer"]` draws "Fall, Summer" (iOS table order). *Evidence: passes; M3 (game order, `knownSeasons(seasons)`) fails it: `expected:<[FALL, SUMMER]> but was:<[SUMMER, FALL]>`.*
- [x] `CropsListModelTest.testFruitTreesFollowTheSeasonAndNeverTheCut` (`:355`) passes unchanged; no golden changes. *Evidence: the case is not in the diff and passes; `git status` lists no `.png`; `verifyRoborazziDebug` green.*
- [x] Validate command green (`.claude/sprint-config.json`). *Evidence: Close-out "Commands".*

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) Ports about 85 iOS lines: `CropsListViewController.swift:348-359`, `AppShellCoordinator.swift:717-721, 2301-2319, 2349-2376` (the paths used), `ItemDetailViewModel.swift:245-248`, `PipelineRows.swift:37-63, 225-243`, `PipelineGuideDataLoader.swift:661-662`, and the open half of `CropsPlanningTests.swift:174`. No other iOS test covers these rules (`PipelineFieldMappingTests.testFruitTreesMapEveryField` maps the bundled rows only: not ported, Android has no pipeline decoder). | Budget (BRIEF). |
| (Plan) The fruit's item page gets its own Crops route (`fruitTree/{id}/item`) instead of an optional argument on `item/{id}`. | `item/{id}` is registered in `StardewShell.kt`, which is not this ticket's file (a hotspot edited in order ASV-500, ASV-547, ASV-524; LANES rule 14 keeps a feature's extra routes in its own route file; corrected in review round 1); a Crops-owned route needs no shell edit and keeps the same screen order as iOS (item page, then the tree page). |
| (Plan) Layer `logic`: no golden; the item page draws as today, with "Crops details" as its domain button. | BRIEF. |
| The view-model test builds the model through `ItemDetailViewModel.domainLookup(guideData, override)` (the companion function the app constructor calls, `ItemDetailViewModel.kt:392`) with the primary constructor, not the app constructor itself. | `ItemDetailViewModelTest` is a plain JVM test with no Room or Robolectric, and the app constructor needs a `FarmStore`; the end-to-end path (route, app constructor, button title) is pinned by `CropsScreenTest.testFruitTreesFollowTheSeasonAndNeverTheCut_opensTheFruitsItemPage` (mutation M5). |
| The fruit item route's lookup and the tree page treat a tree that is not fully known as unknown, through one pure lookup `List<FruitTreeRow>.known(id)` (`crops/CropsRows.kt:52-56`, review round 1); an unknown tree's item route shows the item page of the empty id. | iOS's loader never holds such a tree; the item page's own empty state ("This item isn't in the guide.") is the ticket's "item page of nothing". |
| One extra test beyond the boxes: `CropsScreenTest.anUnknownTreesItemPage_isTheItemPageOfNothing`. | Pins the Scope's "rather than crashing" (mutation M8: `first` for `firstOrNull` fails it with `NoSuchElementException`). |
| (Plan) Lands in sprint 7a after ASV-538 and before the Map lane's item-page edits (`ItemDetailScreen.kt`, `ItemDetailViewModel.kt`). | One owner per file per stage (LANES rule 1). |

## Close-out

**Changes**
- `crops/CropsRows.kt`: `FruitTreeRow.knownSeasons` keeps the table's order (`:38-44`); new `FruitTreeRow.isFullyKnown` (`:46-50`); `CropRow.sellPrice` is null unless the normal quality has price, energy and health (`:61-71`). `knownSeasons(raw)` and `CropRow.knownSeasons` unchanged (game order).
- `crops/CropsListModel.kt` `fruitTreeRows` (`:465-478`): drops a tree that is not fully known before the season filter. The Price sort (`:52`) and the row figure (`:445`) follow the getter with no edit.
- `crops/CropsRows.kt`: `List<FruitTreeRow>.known(id)` (`:52-56`), the one lookup both pages use (review round 1).
- `ui/crops/FruitTreePageScreen.kt`: the lookup (`:67-70`, `trees.known(id)`) treats a not-fully-known tree as unknown; KDoc (`:46-48`).
- `itemdetail/ItemDetailViewModel.kt`: app constructor `(itemId, guideData, farmStore, domainName: String? = null)` (KDoc `:111-117`, constructor `:118-120`), private constructor `:122-138` with `domainName = domainLookup(guideData, domainName)` (`:135`); companion `domainLookup` (`:388-393`): the override, else `ItemDomain(guideData).name(id)`.
- `ui/itemdetail/ItemDetailScreen.kt`: the route overload (`:65-79`) takes `domainName: String? = null` (`:71`), keyed `"item/$itemId"` or `"item/$itemId/domain/$domainName"` (`:74`).
- `ui/crops/CropsRoutes.kt`: header paragraph (`:35-41`); `CropsRoutes.fruitItem(tab, treeId)` = `tab/<key>/fruitTree/{id}/item` (`:64-65`), `fruitItemPattern` (`:70`); registered in `cropsDestinations` (`:93-98`); private `FruitItemScreen` (KDoc `:101-107`, body `:108-125`).
- `ui/crops/CropsScreen.kt:132` pushes `CropsRoutes.fruitItem`; KDoc `:80-83`.

**Tests added**
- `CropsScreenTest.testFruitTreesFollowTheSeasonAndNeverTheCut_opensTheFruitsItemPage` (iOS `CropsPlanningTests.testFruitTreesFollowTheSeasonAndNeverTheCut`'s open half), `CropsScreenTest.anUnknownTreesItemPage_isTheItemPageOfNothing`; `checkTheRoutes` updated.
- `ItemDetailViewModelTest.aGivenDomainName_titlesTheButton_overTheItemsOwnDomain`.
- `CropsListModelTest.aCropWhoseNormalQualityLacksEnergyOrHealth_hasNoSellPrice`, `aFruitTreeWithAnUnknownSeason_isDropped`, `aFruitTreesSeasons_readInTheTablesOrder`, `aFruitTreeWithAnUnknownSeason_isAnUnknownIdToThePages` (review round 1).

**Mutations** (each applied alone or with mutations on unrelated tests, run against `CropsListModelTest`, `CropsScreenTest`, `ItemDetailViewModelTest`, then reverted)
- M1 `sellPrice` = `stats.base?.price`: `aCropWhose…` fails, `expected null, but was:<500>`.
- M2 no `tree.isFullyKnown &&` in `fruitTreeRows`: `aFruitTreeWithAnUnknownSeason_isDropped` fails, `AssertionError: Spring`.
- M3 tree seasons in game order (`knownSeasons(seasons)`): `aFruitTreesSeasons_readInTheTablesOrder` fails, `expected:<[FALL, SUMMER]> but was:<[SUMMER, FALL]>`.
- M4 the tree row pushes `fruitTree`: both route cases fail (`…/fruitTree/(O)634[/item]` vs `[]`) and the open case times out.
- M5 the app constructor passes no override: the open case times out waiting for "Crops details".
- M6 `ItemDomain` before the override: the view-model case fails, `expected:<[Crops] details> but was:<[Fishing] details>`.
- M7 the fruit item page's domain button does nothing: the open case times out waiting for the tree page.
- M8 `first` for `firstOrNull` in `FruitItemScreen`: `anUnknownTreesItemPage_…` fails with `NoSuchElementException` (round 0; the lookup has since moved into `known`).
- M9 (review round 1) `CropsRoutes.fruitTree(ShellTab.Farm, treeId)` for the domain button: the Today route case fails, `expected:<tab/[Today]/fruitTree/(O)634> but was:<tab/[Farm]/fruitTree/(O)634>`.
- M10 (round 1) `ShellRoutes.villager(ShellTab.Farm, name)` for the tile: the Today route case fails, `expected:<tab/[Today]/villager/Robin> but was:<tab/[Farm]/villager/Robin>`.
- M11 (round 1) `known` without `it.isFullyKnown`: `aFruitTreeWithAnUnknownSeason_isAnUnknownIdToThePages` fails, `expected null, but was:<FruitTreeRow(id=(O)700, …)>`.

**Commands**
- Validate, in parts: `assembleDebug lintDebug performanceTest`: BUILD SUCCESSFUL in 1m 39s (a first run failed lint `SuspiciousIndentation` on an indent the mutation revert left in `CropsRows.kt`; fixed). `testDebugUnitTest verifyRoborazziDebug`: BUILD SUCCESSFUL in 8m 30s (3787 tests, 0 failures, 0 skipped). `check_reference_data.py` "Reference data ok.", `check_item_images.py` "missing 0", `sync_ios_content.py --check` "guidedata check ok: 79 files match MANIFEST.json", `build_v4_id_map.py --check` "v4 id map and seed databases up to date".
- After a line wrap of `FruitTreeRow.knownSeasons` (no code change): `testDebugUnitTest --tests *.crops.CropsListModelTest --tests *.ui.crops.CropsScreenTest --tests *.itemdetail.ItemDetailViewModelTest`: BUILD SUCCESSFUL (25/0, 17/0, 44/0).
- No golden changed: `git status --short` lists no `.png`.
- Review round 1 (after merging origin/master `da5fdd75`): `assembleDebug lintDebug performanceTest` BUILD SUCCESSFUL in 2m 10s; `testDebugUnitTest verifyRoborazziDebug` BUILD SUCCESSFUL in 8m 38s (3827 tests, 0 failures); the 4 Python checks print the same ok lines; no `.png` changed.

**Notes for ASV-524 (`ItemDetailScreen.kt` / `ItemDetailViewModel.kt` after this ticket)**
- `ui/itemdetail/ItemDetailScreen.kt` (229 lines): the route overload `ItemDetailScreen(itemId, onOpenItem, onOpenDomain, onOpenVillager, modifier, domainName = null)` is `:65-79` (its last parameter `domainName` `:71`, the key `:74`, the view model `:75-77`); "Show on map" adds its parameter after `domainName` (or before, with named arguments: the two callers, `StardewShell.kt`'s `sharedTabDestinations` and `CropsRoutes.kt`'s `FruitItemScreen`, use named arguments). The view-model overload is `:91`.
- `itemdetail/ItemDetailViewModel.kt` (419 lines): primary constructor `:100-109`; app constructor `:118-120` (last parameter `domainName`), private constructor `:122-137`; companion `domainLookup` `:392`. A new wiring parameter goes after `domainName` on both secondary constructors.
- `CropsRoutes.kt`'s `FruitItemScreen` (`:108-125`) is a second caller of the route-level `ItemDetailScreen` and, as written, will not pass `onShowOnMap`. Moot today (no fruit tree's fruit id is in `MapPins.json`), but iOS gives "Show on map" to every item screen, so ASV-524 should pass it there too if the parameter has no working default.
- A Crops fruit tree's item page is `CropsRoutes.fruitItem(tab, treeId)` (`tab/<key>/fruitTree/{id}/item`), not `ShellRoutes.item`: a test that walks from a tree row to the item page asserts that route.
