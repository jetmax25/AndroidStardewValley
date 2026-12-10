# ASV-540: Crops parity: a fruit tree row opens the fruit's item page with the tree as its "Crops details", and the table rules iOS's loader applies (BACKLOG 13.5.3, 13.5.4)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-538 (`itemdetail/ItemDetailViewModel.kt`: the moved to-do link, then this ticket's domain override) |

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

- [ ] `CropsScreenTest.onTheFarmTab_aCropOpensItsItem_aTreeItsPage_andMyPlantingsItsRoute` and `onTheTodayTab_…` (their shared `checkTheRoutes`, `:457-472`): a tree row lands on `tab/<key>/fruitTree/<id>/item` (was `tab/<key>/fruitTree/<id>`, `:468`), both tabs asserted by `ShellNavigator.currentRoute()`.
- [ ] `CropsScreenTest.testFruitTreesFollowTheSeasonAndNeverTheCut_opensTheFruitsItemPage` (iOS `testFruitTreesFollowTheSeasonAndNeverTheCut`'s open half): Cherry Tree's row opens the item page of `(O)638` (its bar reads "Cherry"), whose "Crops details" button pushes `tab/Farm/fruitTree/(O)638` showing the tree page; Back returns to the item page, Back again to the list.
- [ ] `ItemDetailViewModelTest.aGivenDomainName_titlesTheButton_overTheItemsOwnDomain`: the view model built with `domainName = "Crops"` for an item with no domain reads `domainDetailTitle == "Crops details"`; with none it keeps `ItemDomain`'s (existing cases green unchanged).
- [ ] `CropsListModelTest.aCropWhoseNormalQualityLacksEnergyOrHealth_hasNoSellPrice`: a `CropRow` whose `stats.base` has a price but no energy shows no sell figure and sorts as 0 under Price; with all three it shows the price. Fails on the old getter (recorded).
- [ ] `CropsListModelTest.aFruitTreeWithAnUnknownSeason_isDropped`: a tree with `["spring", "monsoon"]` is in no season's list and not under All seasons. Fails on the old reader (recorded).
- [ ] `CropsListModelTest.aFruitTreesSeasons_readInTheTablesOrder`: a tree with `["fall", "summer"]` draws "Fall, Summer" (iOS table order).
- [ ] `CropsListModelTest.testFruitTreesFollowTheSeasonAndNeverTheCut` (`:355`) passes unchanged; no golden changes.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) Ports about 85 iOS lines: `CropsListViewController.swift:348-359`, `AppShellCoordinator.swift:717-721, 2301-2319, 2349-2376` (the paths used), `ItemDetailViewModel.swift:245-248`, `PipelineRows.swift:37-63, 225-243`, `PipelineGuideDataLoader.swift:661-662`, and the open half of `CropsPlanningTests.swift:174`. No other iOS test covers these rules (`PipelineFieldMappingTests.testFruitTreesMapEveryField` maps the bundled rows only: not ported, Android has no pipeline decoder). | Budget (BRIEF). |
| (Plan) The fruit's item page gets its own Crops route (`fruitTree/{id}/item`) instead of an optional argument on `item/{id}`. | `item/{id}` is registered in `StardewShell.kt`, which no sprint-7 feature ticket edits after ASV-500 (BRIEF routing contract); a Crops-owned route needs no shell edit and keeps the same screen order as iOS (item page, then the tree page). |
| (Plan) Layer `logic`: no golden; the item page draws as today, with "Crops details" as its domain button. | BRIEF. |
| (Plan) Lands in sprint 7a after ASV-538 and before the Map lane's item-page edits (`ItemDetailScreen.kt`, `ItemDetailViewModel.kt`). | One owner per file per stage (LANES rule 1). |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
