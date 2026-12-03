# ASV-443: Fix the sprint-4 page follow-ups: the bundle fallback push, the museum bar title, the Books menu refresh, a citation and nits

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | — |

**Backlog:** `docs/sprints/BACKLOG.md` 11.1.3, 11.8.9, 11.8.2, 11.10.5, 11.10.6, and the Crafting / Quests part of 11.10.2 (deleted from the backlog by the sprint-6a plan).
**Parity row:** Community Center, Museum, Raccoon requests, books, fish ponds (fixes on ticked rows)
**iOS reference (at `034ccf35`):** `Packages/MuseumFeature/Sources/MuseumFeature/MuseumDetailViewController.swift:65` (`title = item.name`); `Packages/ExtrasFeature/Sources/ExtrasFeature/ExtrasViewModels.swift:85-88` (`setKind` then `menu.refresh()`); `Packages/CommunityCenterFeature/Sources/CommunityCenterFeature/CommunityCenterViewModel.swift:46-51` (`isRemixed`); `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:3017-3022` (`makeBundleDetail(name:on:)`, pushed on the stack it was opened from).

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

- [ ] `BundleScreenTest.anUnknownBundleOnExplore_shoppingRowOpensTheShoppingListOnExplore`: route `tab/Explore/communityCenter/shopping` (or the pattern chosen), asserted with `ShellNavigator.currentRoute()`; it fails on the old push (recorded). The Checklists hub's shopping row still opens the Checklists route (`PartBChecklistsRoutesTest` green, updated only if it asserts the builder's signature).
- [ ] `MuseumDetailScreenTest`: the bar reads the item's name (a heading node) with the Report button beside it; `museum_detail_*` goldens re-recorded and listed in the PR.
- [ ] `BooksModelsTest.setKind_refreshesTheMenu`: `menu.revision` moves by one on `setKind`; fails without the call (recorded).
- [ ] No other golden changes. Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) The shopping list becomes an every-tab route rather than the fallback pushing the Checklists tab. | Sprint-5 lesson and S6a decision 3: an every-tab page never pushes a tab-only route; iOS pushes on the stack it was opened from. |

## Close-out

(Implementer fills.)
