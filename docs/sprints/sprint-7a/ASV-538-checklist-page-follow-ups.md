# ASV-538: Checklist page follow-ups: the quest page's "Add to to-do" never throws, the to-do link leaves the item page's ViewModel, and two routing KDocs (BACKLOG 13.4.5, 13.4.6)

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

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

- [x] `QuestDetailModelTest.addToTodo_aFreshReadThatThrows_changesNothingAndDoesNotThrow`: a page whose progress read throws on the add's fresh read (a throwing `progress` flow or a fake source); `addToTodo()` returns normally, the fake link records no add, and the page's to-do title is re-read once. Run on the old order it throws (recorded in the close-out).
- [x] `QuestDetailModelTest.addToTodo_cancelledDuringTheFreshRead_rethrows`: cancelling the add while the fresh read is suspended (a gated `progress` flow) ends it with `CancellationException`, never swallowed.
- [x] `TodoLinkTest.currentFarm_isNullWithNoFarm_andFollowsAFarmSwitch`: with no farm the flow emits null; with farm A current it emits A's link (not added); after an add on A it re-emits added; after a switch to farm B it emits B's link (not added); a day change on A builds no second store (the farm-id key, A14).
- [x] `grep -rn "ItemDetailViewModel" app/src/main/java/com/pickledgames/stardewvalleyguide/ui/quests app/src/main/java/com/pickledgames/stardewvalleyguide/ui/checklists/communitycenter` finds nothing (output recorded in the close-out).
- [x] The existing `QuestDetailModelTest`, `ItemDetailViewModelTest`, `BundleTodoTest`, `BundleScreenTest` and `QuestDetailScreenTest` cases pass unchanged; no golden changes.
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) Ports about 25 iOS lines: `QuestsViewModels.swift:322-326`, `AppShellCoordinator.swift:1361-1379`. No iOS test is ported: iOS's `addToTodo` has no failing path, and the link is shell wiring (`AppShellTests`' to-do cases were ported by ASV-430 / ASV-431). | Budget (BRIEF). |
| (Plan) The link moves to `notes/TodoLink.kt` (beside `TodoLink.forEntity`), not to a new file. | iOS builds the link from the to-do store in the shell, never in the item page. |
| (Plan) Lands in sprint 7a before the Map lane's item-page "Show on map", which edits `ItemDetailViewModel.kt`; ASV-540 (also `ItemDetailViewModel.kt`) follows this ticket. | One owner per file per stage (LANES rule 1). |
| (Plan) A failed fresh read still re-reads the title. | The existing `catch` comment ("the re-read below shows the stored state"), as the bundle page does. |
| (Impl) The failing and the gated fresh read come from a fake source: a `QuestsSource` whose context flow reads, throws or suspends on each new collection (the page's drawn state collects it once at the start; the add's `QuestsSource.read` collects it again). | The progress flow is a replayed `SharedFlow` (`QuestsSource.progress`), so it cannot throw on the second read; the context is part of the same fresh read ("the farm's progress and date"); the ticket allows "a fake source". |
| (Impl) `TodoLinkTest.currentFarm_…` proves "a day change builds no second store" from the emissions: a second store's `todos()` would emit the link once more; the day change gets a 500 ms quiet window (after `currentFarm()` shows the new day) before the farm switch. | `currentFarm` builds its `TodoStore` internally; no hook counts stores without changing the moved body ("same body"). Mutation M3 (no farm-id key) fails it with `[null, false, true, true]`. |
| (Impl) No file outside **Files** was edited. | — |

## Close-out

**Changes**
- `quests/QuestDetailModel.kt` `addToTodo()` (`:131-143`): the fresh read (`state(freshCatalog())`) and the `isDoable` check moved inside the `try`; `CancellationException` still rethrows first; a failed read or add falls through to `todoReads.value += 1` (`:142`). KDoc (`:122-130`) cites iOS `QuestsViewModels.swift:322-326`.
- `notes/TodoLink.kt`: `TodoLink.currentFarm(farmStore, entityId)` (KDoc `:54-61`, body `:62-70`) with the same body as the old `ItemDetailViewModel.currentFarmTodoLink`, KDoc citing iOS `AppShellCoordinator.todoLink(entityId:)` (`:1372-1379`).
- `itemdetail/ItemDetailViewModel.kt`: the companion's `currentFarmTodoLink` and its KDoc removed (and the then-unused `NotesSource` import); the app constructor's link is `TodoLink.currentFarm(farmStore, itemId)` (`:128`), KDoc `:114`.
- `ui/checklists/communitycenter/BundleScreen.kt` (`:81`, `:126`) and `ui/quests/QuestDetailScreen.kt` (`:76`, `:91`) call `TodoLink.currentFarm`; neither imports `itemdetail`.
- `ui/checklists/ChecklistsNavGraph.kt` KDoc: the Checklists-only pages paragraph says the shopping list is also an every-tab route since ASV-443 (`:177-180`); the ASV-330 bullet names `communityCenter/shopping` (`:222-227`).

**Tests added**
- `QuestDetailModelTest.addToTodo_aFreshReadThatThrows_changesNothingAndDoesNotThrow`, `QuestDetailModelTest.addToTodo_cancelledDuringTheFreshRead_rethrows`, `TodoLinkTest.currentFarm_isNullWithNoFarm_andFollowsAFarmSwitch`. No iOS test is ported (Decisions: iOS has no failing path; the link is shell wiring).

**Mutations (each run against the named test class; every one fails at least one new test)**
- M1, the old order (fresh read and `isDoable` before the `try`): `addToTodo_aFreshReadThatThrows_…` fails with `java.lang.IllegalStateException: the fresh read failed` (the old order throws, as the box asks).
- M2, no `catch (e: CancellationException) { throw e }`: `addToTodo_cancelledDuringTheFreshRead_rethrows` fails, `the cancellation was swallowed expected:<cancelled> but was:<returned>`.
- M3, `currentFarm` keyed on the farm value (no `map { it?.id }.distinctUntilChanged()`): `currentFarm_…` fails, `a day change built a second store expected:<[null, false, true]> but was:<[null, false, true, true]>`.
- M4, `flatMapConcat` for `flatMapLatest` in `currentFarm`: `currentFarm_…` times out waiting for B's link.
- M5, no `todoReads.value += 1` after the add: `addToTodo_aFreshReadThatThrows_…` times out waiting for the re-read (and two ASV-431 cases).

**Commands**
- `./gradlew testDebugUnitTest --tests '*QuestDetailModelTest' --tests '*.notes.TodoLinkTest' --tests '*ItemDetailViewModelTest' --tests '*BundleTodoTest' --tests '*BundleScreenTest' --tests '*QuestDetailScreenTest'`: ItemDetailViewModelTest 43/0 failures, BundleTodoTest 6/0, TodoLinkTest 5/0, QuestDetailModelTest 18/0, QuestDetailScreenTest 11/0, BundleScreenTest 18/0. No golden changed (`git status` lists no `.png`).
- `grep -rn "ItemDetailViewModel" app/src/main/java/com/pickledgames/stardewvalleyguide/ui/quests app/src/main/java/com/pickledgames/stardewvalleyguide/ui/checklists/communitycenter`: no output (exit 1).
- Validate, in parts: `assembleDebug lintDebug performanceTest`: BUILD SUCCESSFUL in 2m 17s. `testDebugUnitTest verifyRoborazziDebug`: BUILD SUCCESSFUL in 8m 13s (3545 tests, 0 failures, 0 skipped). `check_reference_data.py`, `check_item_images.py`, `sync_ios_content.py --check`, `build_v4_id_map.py --check`: each exit 0 ("Reference data ok.", "missing 0", "guidedata check ok: 79 files match MANIFEST.json", "v4 id map and seed databases up to date").

**Notes for ASV-540 and ASV-524 (`ItemDetailViewModel.kt` / `ItemDetailScreen.kt` after this ticket)**
- `ItemDetailViewModel.kt` is 404 lines: primary constructor `:100-109` (last parameter `todoLink`, `:108`); app constructor KDoc `:112-115`, constructor `:116-118`; private constructor `:120-129` (`todoLink = TodoLink.currentFarm(farmStore, itemId)` at `:128`); `addToTodo()` `:208`; companion `:348`, its last helpers `currentFarmStatus` `:369`, `currentFarmContext` `:381`, `seasonName` `:384`. The to-do link no longer lives here: a new wiring parameter goes on the constructors above, and nothing in the companion is shared with other pages any more.
- `ui/itemdetail/ItemDetailScreen.kt` (224 lines) is unchanged by this ticket: the ViewModel is built at `:71`, "Add to to-do" runs through `launchEdit` at `:108`, the paired buttons at `:164`.
- A page that needs the current farm's to-do link calls `TodoLink.currentFarm(farmStore, entityId)` (`notes/TodoLink.kt:63`), never the item page.
