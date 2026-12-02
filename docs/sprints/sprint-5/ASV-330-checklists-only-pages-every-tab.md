# ASV-330: Register the Checklists-only pages on every tab that can push them

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-300 (`ChecklistsNavGraph.kt`), ASV-331 (`CraftingListScreen.kt`) |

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

- [ ] New `test/…/ui/checklists/EveryTabPushesTest.kt` (`RoomTestDb`): on the Explore tab, the quest fallback list's board row, the crafting fallback's "Ingredients I have" and Secret Notes' "Museum" row each push a route starting `tab/Explore/` and land on its own destination pattern (`currentBackStackEntry.destination.route` is the materials / board / museum pattern, not `crafting/{id}`: `currentRoute()` alone reads the same either way), and the tab strip still shows Explore; on Checklists the same rows still open `tab/Checklists/…`.
- [ ] `ChecklistsNavGraphTest`, `PartBChecklistsRoutesTest`, `SprintFiveRoutesTest` green and unchanged.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/ui/checklists/ChecklistsNavGraph.kt`, `…/ui/quests/QuestsRoutes.kt`, `…/ui/crafting/CraftingRoutes.kt`, `…/ui/secretnotes/SecretNotesRoutes.kt`, `…/ui/checklists/museum/MuseumRoutes.kt`, and the three openers `…/ui/quests/QuestsListScreen.kt:94`, `…/ui/secretnotes/SecretNotesListScreen.kt:97`, `…/ui/crafting/CraftingListScreen.kt:79` (the last after ASV-331); `test/…/ui/checklists/EveryTabPushesTest.kt`. About 250 lines.
