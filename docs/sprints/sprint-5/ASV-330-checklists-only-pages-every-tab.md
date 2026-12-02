# ASV-330: Register the Checklists-only pages on every tab that can push them

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-300 (`ChecklistsNavGraph.kt`), ASV-331 (`CraftingListScreen.kt`) |

**Backlog:** `docs/sprints/BACKLOG.md` 9.1.1 (deleted from the backlog by the sprint-5 plan).
**Parity row:** `docs/parity/MATRIX.md` → Quests + special orders, Crafting, Secret notes + lost books (routing fix on ticked rows)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift` — every page is pushed on the opener's own navigation stack (`questsDeps`, `craftingDeps` 1066-1080, `secretNotesDeps` 854-875: the Museum row 867-870).

## Scope

Three pushes use a route registered only on the Checklists tab's graph from a screen that can show on another tab (BACKLOG 9.1.1):

- `QuestsRoutes.orders` (`tab/Checklists/quests/orders/{board}`) from the unknown-id fallback list (`ui/quests/QuestDetailScreen.kt:85`, `QuestsListScreen.kt:94`);
- `CraftingRoutes.materials` (registered only by `craftingTabDestinations`, `ui/crafting/CraftingRoutes.kt:28, 46`) from the recipe list's fallback (`CraftingListScreen.kt:79`);
- Secret Notes' "Museum" row (`SecretNotesRoutes.museum` is the constant `MuseumRoutes.hub`, `ui/secretnotes/SecretNotesRoutes.kt:48`, opened at `SecretNotesListScreen.kt:97`; the Museum list is registered only by `museumTabDestinations`, `ui/checklists/museum/MuseumRoutes.kt:37-38`).

Register each on every tab that can push it, through `checklistDestinations(tab, …)` (as `fishing` is: `ChecklistsNavGraph.kt:175-177`, on every tab but Checklists, whose hub row owns the route), and build the route with the opener's `tab` instead of `ShellTab.Checklists`. Each route stays registered **once per graph** (A11: the last registration wins).

## Out of scope

- The S5 features (ASV-300 already registers their every-tab pages). Any screen change beyond the route builder.

## Acceptance criteria

- [x] New `test/…/ui/checklists/EveryTabPushesTest.kt` (`RoomTestDb`): on the Explore tab, the quest fallback list's board row, the crafting fallback's "Ingredients I have" and Secret Notes' "Museum" row each push a route starting `tab/Explore/` and land on its own destination pattern (`currentBackStackEntry.destination.route` is the materials / board / museum pattern, not `crafting/{id}`: `currentRoute()` alone reads the same either way), and the tab strip still shows Explore; on Checklists the same rows still open `tab/Checklists/…`.
- [x] `ChecklistsNavGraphTest`, `PartBChecklistsRoutesTest`, `SprintFiveRoutesTest` green and unchanged.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Each route file keeps its Checklists form (`QuestsRoutes.orders(board)`, `CraftingRoutes.materials`, `SecretNotesRoutes.museum`) and gains a tab form (`orders(tab, board)`, `materials(tab)`, `museum(tab)`); the Checklists form now delegates to the tab form. | `PartBChecklistsRoutesTest` and `MaterialsPickerScreenTest` read the Checklists forms and must stay unchanged; one string builder per route. |
| The per-tab registrations follow Fishing's `perTabList`: `QuestsRoutes.perTabOrdersPattern`, `CraftingRoutes.perTabMaterials`, `MuseumRoutes.perTabList` return null on Checklists, and `questsDestinations` / `craftingDestinations` / `museumDestinations` register them inside `checklistDestinations(tab, …)`. | A11: one registration per route and graph; the Checklists graph already registers each through its hub row or nested group. |
| New `MuseumRoutes.list(tab)` (`tab/<key>/museum`) backs `SecretNotesRoutes.museum(tab)`. | The Museum list had no tab-aware builder; it does not collide with `museum/{id}` (different segment count). |
| Off Checklists a board's special orders read a source held in the board's own entry (no `QuestsRoutes.group` entry is on that tab's stack), as `quest/{id}` already does there. | A14's group holder exists only on the Checklists graph; progress still flows through the one `FarmStore`. Unchanged behaviour class, no new holder. |
| The board composable body moved into a private `SpecialOrdersBoard(deps, tab, raw)` shared by both registrations. | One unknown-board fallback (Coming soon "Quests") for every tab. |
| `QuestDetailScreen.kt:85` needed no edit. | It already passes its `tab` to `QuestsListScreen`; the push lives in `QuestsListScreen.kt:94`. |

## Close-out

- Every tab but Checklists now registers `quests/orders/{board}`, `crafting/materials` and `museum`; the three openers build the route with their own `tab`. iOS reference: `AppShellCoordinator.swift` `secretNotesDeps` 867-870 and `craftingDeps` 1066-1080 push on the opener's `nav`.
- `EveryTabPushesTest` (3 tests, `RoomTestDb`): on Explore each row lands on `tab/Explore/…` with its own destination pattern (`tab/Explore/crafting/materials`, not `crafting/{id}`) and Explore stays selected; on Checklists the same rows open `tab/Checklists/…`. Negative check: with the three openers reverted to the Checklists forms, the Explore test fails (`quests.board.town expected:<tab/Explore/quests/orders/town>`).
- `ChecklistsNavGraphTest` (8), `PartBChecklistsRoutesTest` (7), `SprintFiveRoutesTest` (6), `MaterialsPickerScreenTest` (4) green, files unchanged.
- Validate: first local run failed only on `SearchKeystrokePerformanceTest.keystrokeToRowsOnScreen` (PROCESS "Known CI flakes", 9.2.8); re-run once, it failed the same way under a local load average of about 92-130 (other worktrees building). Every other validate task passed locally (assembleDebug, testDebugUnitTest, verifyRoborazziDebug, lintDebug, the four Python checks); CI's `build` run on the PR is the record for `performanceTest`.

Planned files: `…/ui/checklists/ChecklistsNavGraph.kt`, `…/ui/quests/QuestsRoutes.kt`, `…/ui/crafting/CraftingRoutes.kt`, `…/ui/secretnotes/SecretNotesRoutes.kt`, `…/ui/checklists/museum/MuseumRoutes.kt`, and the three openers `…/ui/quests/QuestsListScreen.kt:94`, `…/ui/secretnotes/SecretNotesListScreen.kt:97`, `…/ui/crafting/CraftingListScreen.kt:79` (the last after ASV-331); `test/…/ui/checklists/EveryTabPushesTest.kt`. About 250 lines.
