# ASV-430: Add "Add to to-do" to the item page

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-426 |

**Parity row:** `docs/parity/MATRIX.md` → Notes & to-dos ("Add to to-do" deferred on the S2 item page)
**iOS reference (at `034ccf35`):** `Packages/ItemDetailFeature/Sources/ItemDetailFeature/ItemDetailViewModel.swift:54-87` (`isOnTodoList`, re-read on reload), `:267-280` (`addToTodoTitle`: "Add to to-do" / "Added", nil without a link or for an id holding `UNSOURCED`), `ItemDetailView.swift:149, 183-203` (the button shares a line with the domain button, stacked at accessibility sizes); `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:1361-1367` (`addToTodoLink(for:)`: nil for unknown or `UNSOURCED` ids; link = the raw item id, e.g. `(O)128`, title = the item name, no due day; "Added" stays tappable and the store's dedupe makes a repeat tap a no-op); tests `ItemDetailFeatureTests/ItemDetailViewModelTests.swift` (`testAddToTodoAppearsOnlyWithALinkAddsTheItemAndReadsAdded`, `testAddToTodoIsHiddenForAnUnsourcedID`), `AppShellTests/NotesWiringTests.swift` (`testAddToTodoOnItemDetailAddsOneToDoUnderNoDate`, `testAddToTodoIsHiddenForAnUnsourcedItem`).

## Scope

- `itemdetail/ItemDetailViewModel.kt`: an `addToTodoTitle` in the state (null for an `UNSOURCED` id or an id the item graph does not know), `isOnTodoList` from `TodoLink.isAdded()` (ASV-426) re-read with the item's status, and `addToTodo()` through `TodoLink.add(itemId, itemName)` (the store's lock and dedupe decide; the model never decides from the drawn title).
- `ui/itemdetail/ItemDetailScreen.kt`: the button in the button column (`ItemDetailScreen.kt:145-146`, beside the domain button `state.domainDetailTitle`), on one row with it, stacked at large font scale; the tap goes through `launchEdit` (`ui/design/StardewEdits.kt`).
- The item page reads the farm id it already keys on (A13); the to-do goes to the current farm.

## Out of scope

- Bundle and quest pages (ASV-431). Opening a linked to-do's item (ASV-429, Today).

**Files:** `itemdetail/ItemDetailViewModel.kt`, `ui/itemdetail/ItemDetailScreen.kt`; tests `test/…/itemdetail/ItemDetailViewModelTest.kt` (added cases), `test/…/ui/itemdetail/ItemDetailScreenTest.kt` (added cases), the item goldens that gain the button (re-recorded, listed in the PR). About 300 lines.

## Acceptance criteria

- [ ] `ItemDetailViewModelTest` ports `testAddToTodoAppearsOnlyWithALinkAddsTheItemAndReadsAdded` and `testAddToTodoIsHiddenForAnUnsourcedID`.
- [ ] `ItemDetailScreenTest` (`RoomTestDb`) ports `testAddToTodoOnItemDetailAddsOneToDoUnderNoDate` (Parsnip: one `todo` row linked `(O)24`, no `dueDay`, the button then reads "Added") and `testAddToTodoIsHiddenForAnUnsourcedItem`; two quick taps store one to-do.
- [ ] Re-recorded item goldens listed in the PR; no other golden changes.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
