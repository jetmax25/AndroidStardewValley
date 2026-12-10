# ASV-538: Checklist page follow-ups: the quest page's "Add to to-do" never throws, the to-do link leaves the item page's ViewModel, and two routing KDocs (BACKLOG 13.4.5, 13.4.6)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

**Backlog:** `docs/sprints/BACKLOG.md` 13.4.5, 13.4.6 (deleted from the backlog by the sprint-7 plan).
**Parity row:** `docs/parity/MATRIX.md` → Quests + special orders (fixes on a ticked row)
**iOS reference (at `034ccf35`):** `Packages/QuestsFeature/Sources/QuestsFeature/QuestsViewModels.swift:322-326` (`addToTodo()`: `guard addToTodoTitle != nil, let todoLink`, then `todoLink.add(…)` and `reloadTodo()`; nothing on that path can throw); `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:1361-1367` (`addToTodoLink(for:)`, the item page's link) and `:1372-1379` (`todoLink(entityId:)`, the link the bundle and quest pages share: the link belongs to the shell and the to-do store, not to the item page).

## Scope

- **13.4.6 (the failed read)** `…/quests/QuestDetailModel.kt` `addToTodo()` (`:129-141` on `c3204d5b`): `val fresh = state(freshCatalog())` (`:131`) runs before the `try` (`:133-139`), so a fresh read that throws (a table or Room failure) escapes `launchEdit`, where the bundle page and the item page swallow theirs. Move the fresh read and the `isDoable` check inside the `try`, so a failed read adds nothing and still bumps `todoReads` (the re-read shows the stored state); `CancellationException` still rethrows first. iOS has no failing path here (`QuestsViewModels.swift:322-326`); "nothing changes" is the Android equivalent.
- **13.4.6 (the link's home)** `currentFarmTodoLink(farmStore, itemId)` lives in `…/itemdetail/ItemDetailViewModel.kt` (companion, KDoc `:381-386`, body `:387-394`), so the bundle page (`…/ui/checklists/communitycenter/BundleScreen.kt:127`, KDoc `:81-82`) and the quest page (`…/ui/quests/QuestDetailScreen.kt:91`, KDoc `:76`) import the item page's ViewModel. Move it to `…/notes/TodoLink.kt`'s companion as `TodoLink.currentFarm(farmStore, entityId)` with the same body (one `TodoStore` per farm id through `map { it?.id }.distinctUntilChanged()`, then `flatMapLatest` to `TodoLink.forEntity`), its KDoc citing iOS `todoLink(entityId:)` (`:1372-1379`). `ItemDetailViewModel`'s app constructor (`:129`) and KDoc (`:115`), `BundleScreen` and `QuestDetailScreen` call the new home; neither page imports `itemdetail` any more. No behaviour change.
- **13.4.5** KDoc only, `…/ui/checklists/ChecklistsNavGraph.kt`:
  - `:177` lists "the shopping list" among each feature's Checklists-only pages; since ASV-443 the shopping list is also an every-tab route (`CommunityCenterRoutes.perTabShopping`, `…/ui/checklists/communitycenter/CommunityCenterRoutes.kt:42`, registered by `communityCenterDestinations` at `:77`). Say so.
  - The ASV-330 bullet (`:220-223`) names the per-tab pages an every-tab page's fallback list pushes on its own tab but omits `communityCenter/shopping` (`perTabShopping`, every tab but Checklists). Add it (A11: one registration per route and graph).

## Out of scope

- The item page's forage "Show on map" (Map lane, sprint 7), which edits `ItemDetailViewModel.kt` after this ticket.
- What "Add to to-do" shows or writes; the to-do store's lock (ASV-431's).

**Files:** `…/quests/QuestDetailModel.kt`, `…/notes/TodoLink.kt`, `…/itemdetail/ItemDetailViewModel.kt` (the moved function and its one call), `…/ui/checklists/communitycenter/BundleScreen.kt`, `…/ui/quests/QuestDetailScreen.kt`, `…/ui/checklists/ChecklistsNavGraph.kt` (KDoc); tests `test/…/quests/QuestDetailModelTest.kt`, `test/…/notes/TodoLinkTest.kt`. About 120 lines.

## Acceptance criteria

- [ ] `QuestDetailModelTest.addToTodo_aFreshReadThatThrows_changesNothingAndDoesNotThrow`: a page whose progress read throws on the add's fresh read (a throwing `progress` flow or a fake source); `addToTodo()` returns normally, the fake link records no add, and the page's to-do title is re-read once. Run on the old order it throws (recorded in the close-out).
- [ ] `QuestDetailModelTest.addToTodo_cancelledDuringTheFreshRead_rethrows`: cancelling the add while the fresh read is suspended (a gated `progress` flow) ends it with `CancellationException`, never swallowed.
- [ ] `TodoLinkTest.currentFarm_isNullWithNoFarm_andFollowsAFarmSwitch`: with no farm the flow emits null; with farm A current it emits A's link (not added); after an add on A it re-emits added; after a switch to farm B it emits B's link (not added); a day change on A builds no second store (the farm-id key, A14).
- [ ] `grep -rn "ItemDetailViewModel" app/src/main/java/com/pickledgames/stardewvalleyguide/ui/quests app/src/main/java/com/pickledgames/stardewvalleyguide/ui/checklists/communitycenter` finds nothing (output recorded in the close-out).
- [ ] The existing `QuestDetailModelTest`, `ItemDetailViewModelTest`, `BundleTodoTest`, `BundleScreenTest` and `QuestDetailScreenTest` cases pass unchanged; no golden changes.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) Ports about 25 iOS lines: `QuestsViewModels.swift:322-326`, `AppShellCoordinator.swift:1361-1379`. No iOS test is ported: iOS's `addToTodo` has no failing path, and the link is shell wiring (`AppShellTests`' to-do cases were ported by ASV-430 / ASV-431). | Budget (BRIEF). |
| (Plan) The link moves to `notes/TodoLink.kt` (beside `TodoLink.forEntity`), not to a new file. | iOS builds the link from the to-do store in the shell, never in the item page. |
| (Plan) Lands in sprint 7a before the Map lane's item-page "Show on map", which edits `ItemDetailViewModel.kt`; ASV-540 (also `ItemDetailViewModel.kt`) follows this ticket. | One owner per file per stage (LANES rule 1). |
| (Plan) A failed fresh read still re-reads the title. | The existing `catch` comment ("the re-read below shows the stored state"), as the bundle page does. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
