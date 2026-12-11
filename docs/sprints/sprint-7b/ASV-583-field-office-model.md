# ASV-583: Port the Field Office model: donations per slot and each collection's walnut reward

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-580 |

**Parity row:** `docs/parity/MATRIX.md` → Ginger Island (+ Perfection's Golden Walnuts count and its "Ginger Island" route, deferred by S5 ASV-318 / ASV-320)
**iOS reference (at `034ccf35`):** `Packages/IslandFeature/Sources/IslandFeature/IslandChecklistViewModels.swift:1-146` (`FieldOfficeSlotRow` 14-30: quantity "×N" only above one, chip action "Open <name>", accessibility "<name>, N to donate"; `FieldOfficeSection` 33-39; `FieldOfficeViewModel` 48-146: list id `island.fieldOffice`, placeholder "Search fossils", screen name "Field Office", "Earned"; reward lines "<collection>: <n walnuts> · Earned" or "· X of Y donated" in in-game order; total "Earned X of Y walnuts"; A–Z sorts collections and slots by name; search over the collection name or the item name); `IslandProgress.swift:25-47` (`FieldOfficeProgress`, ASV-580); tests `IslandChecklistTests.swift:19`, `:34`, `:55`, `:70`, `:101`, `:109`.

## Scope

- `…/island/FieldOfficeModel.kt` (new): sections per collection (progress "X of Y donated"), slot rows (item chip, quantity), reward lines, reward total, hide completed, sorts, search, empty state, `toggle(slotId)` through ASV-580's source (`fieldOffice` is shared: the host's row), the `trackerMenu` over `island.fieldOffice`.

## Out of scope

- The screen (ASV-587). Ticking the matching walnut rows when a reward is earned: iOS only hints (`IslandChecklistTests:120`, ASV-581).

**Files:** `…/island/FieldOfficeModel.kt` (new); test `test/…/island/FieldOfficeModelTest.kt` (new, `RoomTestDb`). About 260 lines. No existing file is edited.

## Acceptance criteria

- [x] `FieldOfficeModelTest` ports by name: `theSavedKeysAndListIDsAreFrozenLiterals` (Field Office half of `:19`: domain `fieldOffice`, list id `island.fieldOffice`, placeholder "Search fossils", slot id `large.(O)823`), `aCollectionIsEarnedOnlyWhenEverySlotIsDonated` (`:34`), `donatedSlotsPersistPerFarm` (`:55`), `fieldOfficeRowsSortHideAndSearch` (`:70`), `aSlotsChipOpensItsItem` (`:101`), `theBundledSlotIDsAreUnique` (`:109`; 4 collections, 9 slot ids). Evidence: all six pass (`FieldOfficeModelTest`, 7 tests, 0 failures); mutations 1-8 and 10 each fail one or more of them.
- [x] `theRewardLinesAndTotalReadTheDonations` ("Bat: 1 walnut · Earned", "Earned 1 of 11 walnuts" on the bundled tables; iOS `IslandWiringTests.swift:39`'s "Earned 0 of 11 walnuts"). Evidence: passes; mutations 6 and 9 fail it.
- [x] Validate command green (`.claude/sprint-config.json`). Evidence: `assembleDebug lintDebug performanceTest` and `testDebugUnitTest verifyRoborazziDebug` BUILD SUCCESSFUL (414 classes, 4068 tests, 0 failures); the four Python checks print ok.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 250 iOS lines: `IslandChecklistViewModels.swift:1-146` (146) and the six cases (about 100). | PROCESS ticket size. |
| The model's new words (placeholder, screen name, "Earned", "X of Y donated", "Earned X of Y walnuts", the row's action and accessibility words) live in `FieldOfficeModel.kt`'s companion and row, not in `island/IslandText.kt`; the reward line's "N walnuts" reuses `IslandText.walnuts`. | ASV-584 edits `IslandText.kt` at the same time (one owner per file per stage); A19 keeps this diff to the ticket's two files. |
| The menu is `trackerMenu(LIST_ID, …)` with `FieldOfficeSlotRow` as a `TrackerRow` (title = name, completed = donated, `linkedItemId` = item, `inGameOrder` = table index); no row has a relevance, so the menu is Sort and Completed only, as iOS's plain `ListDisplayOptionsMenu`. | Ticket Scope; the Android trackers' one menu builder. |
| `resolve` ports iOS literally (`AllDone` shows completed, `NoMatches` clears the search) instead of `trackerResolve`. | D1; with no "Relevant now", `NoMatches` only arises with an active search, so both read the same. |
| Sorts by name use Kotlin's plain `String` order (then `inGameOrder` for collections, the id for slots), not the tracker list's `Collator`. | D1: iOS `FieldOfficeViewModel.reload()` sorts with Swift's `<` on `String`, not a localized compare. |
| `toggle(slotId)` is `suspend` over `IslandSource.toggle(IslandDomains.FIELD_OFFICE, id)` and never passes a player; the row is the host's (shared domain), resolved at write time. A one-line comment names it a check-off for S8. | ASV-580 notes; A20; 7a LANES rule 17. |
| The state is `null`-snapshot aware: `isLoaded` false until `source.snapshots` answers. | LANES rule 6 (header-only loading). |
| `FieldOfficeSection.progressText` ("1 of 2 donated") added for the plank. | Ticket Scope ("progress 'X of Y donated'"); iOS draws it from `donated`/`total` in the view. |
| iOS `IslandWiringTests.swift` lives in `Packages/AppShell/Tests/AppShellTests/`; the "Earned 0 of 11 walnuts" assertion is at `:54` (the ticket cites `:39`, the test's start). Ported as the first half of `theRewardLinesAndTotalReadTheDonations`. | Cite by content (LANES rule); the citation is corrected here. |
| Main code 204 lines, tests 239. | Within the ticket's about 260 plus tests. |

## Close-out

- **Done.** `island/FieldOfficeModel.kt`: `FieldOfficeSlotRow` (`quantityText`, `actionName`, `accessibilityLabel`; a `TrackerRow`), `FieldOfficeSection` (`donated`, `total`, `progressText`), `FieldOfficeState` (`isLoaded`, `sections`, `rows`, `rewardLines`, `rewardTotal`, `emptyState`, `options`, `search`) and `FieldOfficeModel(source, displayOptions, scope)` (`search`, `menu`, `openItem`, `state`, `toggle(slotId)`, `open(itemId)`, `resolve(empty)`; constants `LIST_ID`, `PLACEHOLDER`, `SCREEN_NAME`, `EARNED_TEXT`).
- **Tests** (7 new, `FieldOfficeModelTest` on `RoomTestDb`): the six iOS cases by name and `theRewardLinesAndTotalReadTheDonations`.
- **Mutations** (10 of 10 killed; table in the PR body).
- **Validate.** Both Gradle runs BUILD SUCCESSFUL (414 classes, 4068 tests, 0 failures); the four Python checks ok.
- **Locks.** None added (the write is `IslandSource.toggle`'s one transaction).

### Notes for dependent tickets

- ASV-587: build `FieldOfficeModel(source, ListDisplayOptionsStore, rememberCoroutineScope())` over the group's `IslandSource`; draw only the header while `state.isLoaded` is false; set `openItem` to the item route; call `toggle` through `launchEdit` (A13); the search field binds `model.search` with placeholder `FieldOfficeModel.PLACEHOLDER`; bar title `SCREEN_NAME`; the rewards card is `rewardLines` + `rewardTotal`; each plank is `section.title` + `section.progressText`; the row's chip uses `actionName`, its content description `accessibilityLabel`, its trailing `quantityText`.
- The model's texts are in `FieldOfficeModel.kt`, not `IslandText.kt`; a later ticket may move them once ASV-584 has merged.
