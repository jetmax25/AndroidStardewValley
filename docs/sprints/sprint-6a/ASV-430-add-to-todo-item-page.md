# ASV-430: Add "Add to to-do" to the item page

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-426 |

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

- [x] `ItemDetailViewModelTest` ports `testAddToTodoAppearsOnlyWithALinkAddsTheItemAndReadsAdded` and `testAddToTodoIsHiddenForAnUnsourcedID`.
- [x] `ItemDetailScreenTest` (`RoomTestDb`) ports `testAddToTodoOnItemDetailAddsOneToDoUnderNoDate` (Parsnip: one `todo` row linked `(O)24`, no `dueDay`, the button then reads "Added") and `testAddToTodoIsHiddenForAnUnsourcedItem`; two quick taps store one to-do.
- [x] Re-recorded item goldens listed in the PR; no other golden changes.
- [x] Validate command green. (Locally: `verifyRoborazziDebug lintDebug` with a 4 GB heap, every unit test and golden: BUILD SUCCESSFUL in 14m 49s; the rest of the validate command runs on CI.)

## Decisions taken by agents

| Decision | Why |
|---|---|
| With no farm the button is hidden. | Android's to-dos live per farm id (`TodoStore(farmId)`); with no farm there is no store to add to. iOS always has a tracker. |
| The link is a `Flow<TodoLink?>` built per farm id (`currentFarm().map { id }.distinctUntilChanged()` → one `TodoStore`), re-emitted on each change of that farm's to-dos. | A14: a farm switch builds the new farm's link, a day change or rename keeps it; "Added" follows a to-do ticked or removed on another tab. |
| "Added" is re-read on every farm emission (iOS `reload` on `farmContextDidChange`), on every link emission and after each add. | The model never decides from the drawn title; every tap goes to `TodoStore.add`, which dedupes under its lock. |
| Alone (no domain button), "Add to to-do" sits centred at its own width; the domain button alone still fills the line. | iOS `pairedWithTodo`: `todoButton.fixedSize(horizontal: true)` in an `HStack`. Android has no "Show on map". |
| Stacking uses the item page's existing `isAccessibilityTextSize()` (body at 28 pt, AX1). | The same test `SellPrices` already uses for iOS `dynamicTypeSize.isAccessibilitySize`. |
| `ItemDetailScreenshotTest.kt` passes a to-do link (file outside the Files line). | The goldens can only gain the button if their view model has a link; no assertion changed. |

## Close-out

Files: `…/itemdetail/ItemDetailViewModel.kt`, `…/ui/itemdetail/ItemDetailScreen.kt`; tests `test/…/itemdetail/ItemDetailViewModelTest.kt`, `test/…/ui/itemdetail/ItemDetailScreenTest.kt`, `test/…/ui/itemdetail/ItemDetailScreenshotTest.kt` (recorded above); goldens re-recorded (each gains "Add to to-do"): `item_coffee_bean_light`, `item_fried_egg_light`, `item_parsnip_dark`, `item_parsnip_light`, `item_parsnip_needed_light`, `item_prismatic_shard_light`, `item_pufferfish_status_dark`, `item_pufferfish_status_light`. Unchanged: `item_missing_light` (no item, no button) and `item_parsnip_all_seasons_light` (the buttons are below its frame).

Tests:
- `ItemDetailViewModelTest` (+5): `testAddToTodoAppearsOnlyWithALinkAddsTheItemAndReadsAdded` and `testAddToTodoIsHiddenForAnUnsourcedID` by name; `anUnknownIdHasNoButtonAndAddsNothing`, `aNewLinkIsReReadAndTakesTheNextAdd` (farm switch), `aLinkReadOrAddThatFailsChangesNothing`. 43/43 pass.
- `ItemDetailScreenTest` (+4, shell wiring, `RoomTestDb` with a `FarmStore` on `Dispatchers.IO`, LANES rule 2): `testAddToTodoOnItemDetailAddsOneToDoUnderNoDate` (Parsnip: two taps in one frame store one `todo` linked `(O)24`, no `dueDay`, grouped "No date", the button then reads "Added"); `testAddToTodoIsHiddenForAnUnsourcedItem` (`(UNSOURCED)Goby`); `noFarm_hasNoAddToTodo`; `aFarmSwitch_readsAndAddsOnTheNewFarm` (each farm stores its own one to-do). 16/16 pass. With `TodoStore`'s lock removed (`private val writes: Mutex get() = Mutex()`), both two-tap tests failed on the duplicate check (two to-dos); restored, they pass.

