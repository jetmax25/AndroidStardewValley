# ASV-443: Fix the sprint-4 page follow-ups: the bundle fallback push, the museum bar title, the Books menu refresh, a citation and nits

| Status | Layer | Depends on |
|--------|-------|------------|
| done | ui | — |

**Backlog:** `docs/sprints/BACKLOG.md` 11.1.3, 11.8.9, 11.8.2, 11.10.5, 11.10.6, and the Crafting / Quests part of 11.10.2 (deleted from the backlog by the sprint-6a plan).
**Parity row:** Community Center, Museum, Raccoon requests, books, fish ponds (fixes on ticked rows)
**iOS reference (at `034ccf35`):** `Packages/MuseumFeature/Sources/MuseumFeature/MuseumDetailViewController.swift:65` (`title = item.name`); `Packages/ExtrasFeature/Sources/ExtrasFeature/ExtrasViewModels.swift:85-88` (`setKind` then `menu.refresh()`); `Packages/CommunityCenterFeature/Sources/CommunityCenterFeature/CommunityCenterViewModel.swift:46-51` (`isRemixed`); `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:3017-3022` (`makeBundleDetail(name:on:)`, pushed on the stack it was opened from). **Sprint close:** the right citation for the shopping push is `CommunityCenterListViewController.swift:154-158`, as the code cites since #244.

## Scope

- **11.1.3** a fourth Checklists-only push: `ui/checklists/communitycenter/BundleScreen.kt`'s unknown-name fallback (`if (shown != null && bundle == null) { CommunityCenterScreen(deps, tab, modifier) … }`, about line 101) hosts the Community Center list on any tab, and that list's shopping row pushes `CommunityCenterRoutes.shopping` (`CommunityCenterScreen.kt:148`), which is `tab/Checklists/communityCenter/shopping` and is registered on the Checklists graph only (`CommunityCenterRoutes.kt:27, 50`). Make the shopping list an every-tab route (`CommunityCenterRoutes.shopping(tab)`, registered in `communityCenterDestinations(tab, deps)`, the Checklists hub keeping its own path) and push it with the list's tab.
- **11.8.9** `ui/checklists/museum/MuseumDetailScreen.kt` (about lines 143–151, "This page has no bar title yet"): the bar carries the item's name as its title, with the Report button at its trailing edge, through `StardewBarTitle(name, onReport = …)` as the fish and dish pages do.
- **11.8.2** `extras/BooksModels.kt` `setKind` (about lines 271–273) calls `menu.refresh()` after setting the kind, as `crafting/CraftingListModel.kt:162` does.
- **11.10.5** `ui/checklists/communitycenter/CommunityCenterScreen.kt:99-100` cites `CommunityCenterFeature.swift:22-23` (a doc comment) for the remixed rule; cite `CommunityCenterViewModel.swift:46-51` (`isRemixed`) as `checklists/communitycenter/CommunityCenterRooms.kt:74` does.
- **11.10.6** `ui/checklists/fishing/FishDetailScreen.kt:71` (145 columns) wrapped under 120; `ui/checklists/cooking/CookingScreen.kt:191` KDoc ("kept for the dish detail's callers") also names the list's own `sprite(dish, graph)` call.
- **11.10.2 (this part)** stale KDoc: `ui/crafting/CraftingListScreen.kt` (about lines 113–116, the list says it redraws on collected choices; say the sheet redraws through `menu.refresh()`), `ui/quests/QuestsRoutes.kt` (about lines 146–151, the holder KDoc: name ASV-330's every-tab quest page and its own per-entry source, DECISIONS A18).

## Out of scope

- The co-op badge and farm line on these screens (ASV-412). "Add to to-do" on the bundle page (ASV-431).

**Files:** `…/ui/checklists/communitycenter/{BundleScreen,CommunityCenterScreen,CommunityCenterRoutes}.kt`, `…/ui/checklists/museum/MuseumDetailScreen.kt`, `…/extras/BooksModels.kt`, `…/ui/checklists/fishing/FishDetailScreen.kt` (one line), `…/ui/checklists/cooking/CookingScreen.kt` (KDoc), `…/ui/crafting/CraftingListScreen.kt` (KDoc), `…/ui/quests/QuestsRoutes.kt` (KDoc); tests `BundleScreenTest`, `MuseumDetailScreenTest`, `BooksModelsTest`; the `museum_detail_*` goldens. About 200 lines.

## Acceptance criteria

- [x] `BundleScreenTest.anUnknownBundleOnExplore_shoppingRowOpensTheShoppingListOnExplore`: route `tab/Explore/communityCenter/shopping` (or the pattern chosen), asserted with `ShellNavigator.currentRoute()`; it fails on the old push (recorded). The Checklists hub's shopping row still opens the Checklists route (`PartBChecklistsRoutesTest` green, updated only if it asserts the builder's signature). **Close-out:** the test exists on `master` and the Close-out records it red on the old code; CI `build` green on PR #224's head `e105f9cf`.
- [x] `MuseumDetailScreenTest`: the bar reads the item's name (a heading node) with the Report button beside it; `museum_detail_*` goldens re-recorded and listed in the PR. **Close-out:** the test exists on `master` (`MuseumDetailScreenTest.kt:342`, `theBar_isTheItemsName_withTheReportButtonBesideIt`); #224 re-recorded `museum_detail_light`, `museum_detail_dark` and `museum_detail_lost_book_light` and listed them in its body; CI `build` green on PR #224's head `e105f9cf`.
- [x] `BooksModelsTest.setKind_refreshesTheMenu`: `menu.revision` moves by one on `setKind`; fails without the call (recorded). **Close-out:** the test exists on `master` and the Close-out records it red on the old code; CI `build` green on PR #224's head `e105f9cf`.
- [x] No other golden changes. Validate command green. **Close-out:** #224's file list holds only the three `museum_detail_*` goldens; CI `build` green on PR #224's head `e105f9cf`.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) The shopping list becomes an every-tab route rather than the fallback pushing the Checklists tab. | Sprint-5 lesson and S6a decision 3: an every-tab page never pushes a tab-only route; iOS pushes on the stack it was opened from. |
| `CommunityCenterRoutes.shopping` (the Checklists path) stays beside the new `shopping(tab)`, and `communityCenterDestinations(tab, …)` registers the shopping list on every tab but Checklists (`perTabShopping`, as `MuseumRoutes.perTabList`), the hub's `communityCenterTabDestinations` keeping its registration. | One registration per route and graph (A11) with no edit to `ChecklistsNavGraph.kt` (ASV-400 only) or the route tests that assert `shopping` (`ChecklistsNavGraphTest`, `ShoppingListScreenTest`, `CommunityCenterScreenTest`), which stay green unchanged. |
| The museum page draws no bar while it loads. | iOS has no page before it has the item (`title = item.name` is set at init), as the Report button already did. |

## Close-out

- **11.1.3** `CommunityCenterRoutes.shopping(tab)` (`tab/<Tab>/communityCenter/shopping`; on Checklists the hub's own path), registered on every other tab by `communityCenterDestinations`; the list's shopping row pushes it with the list's tab. `BundleScreenTest.anUnknownBundleOnExplore_shoppingRowOpensTheShoppingListOnExplore` asserts `currentRoute()`; with the old push it failed `expected tab/[Explore]/communityCenter/sho… but was tab/[Checklists]/communityCenter/sho…`. `PartBChecklistsRoutesTest` 7/7, `ChecklistsNavGraphTest`, `ShoppingListScreenTest`, `CommunityCenterScreenTest` green unchanged.
- **11.8.9** `MuseumDetailContent` draws `StardewBarTitle(detail.entry.name, onReport = …)` once the entry is known. `MuseumDetailScreenTest.theBar_isTheItemsName_withTheReportButtonBesideIt`: one heading reading the name alone, the Report button on its line past its centre, above the page. `museum_detail_light`, `museum_detail_dark`, `museum_detail_lost_book_light` re-recorded (the bar now carries the name).
- **11.8.2** `BooksListModel.setKind` calls `menu.refresh()`. `BooksModelsTest.setKind_refreshesTheMenu`: the revision moves by one per call; without the call it failed `expected:<1> but was:<0>`.
- **11.10.5 / 11.10.6 / 11.10.2 part** the citation, the fish KDoc wrap, the cooking `itemSprite` KDoc, the crafting list KDoc and the quests holder KDoc (A18).
- `BundleScreenTest` 18/18, `MuseumDetailScreenTest` 11/11, `BooksModelsTest` 20/20; `verifyRoborazziDebug` and `lintDebug` green.
