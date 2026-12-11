# ASV-568: Port the Mines prep checklist: suggested items, own lines, Reset and the daily clear

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-560 (`caveguide/MinesTables.kt`: `MinePrepCategory`), ASV-561 (`caveguide/CaveGuideTables.kt`), ASV-562 (`caveguide/CaveGuideDomains.kt`, the daily registration) |

**Parity row:** `docs/parity/MATRIX.md` → Cave guide
**iOS reference (at `034ccf35`):** `Packages/CaveGuideFeature/Sources/CaveGuideFeature/MinesPrepChecklist.swift:10-105` (storage: a suggested item's check is flag `item.<item id>` :103, a custom line's check flag `custom.<line>` :104, the custom lines text `custom` :17 a JSON array of strings (`JSONEncoder`, no sorting), absent or unreadable = none, an empty list stores nil; `addCustomItem` trims, ignores blank and duplicate lines; `removeCustomItem` drops the line and clears its flag only when set, through the edit store; `resetChecks` = `store.resetDaily(.minesPrep)`, custom lines stay), `MinesPrepViewModel.swift:1-182` (`listID` `caveGuide.prep` :25, placeholder "Search prep items", screen name "Prep checklist", custom section "Your items" :29 always kept; row action "Remove <line>" :53; sections per category in `inGameOrder`, sort in-game / A–Z inside a category, hide completed, search; `toggle`, `addCustomItem`, `removeCustomItem`, `reset`, `resolve`, `openItem`). Tests ported: all 4 of `Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/MinesPrepChecklistTests.swift` (`:14` `testDayAdvanceClearsChecksButKeepsCustomItems`, `:38` `testCategoriesComeFromTheDataInOrder`, `:47` `testCustomItemsStorageShape`, `:69` `testResetChecksAndPerFarmIsolation`); `MinesFinderPrepScreenTests.swift:272` `testPrepChecksPersistTheSameDayClearOnTheDayAdvanceAndCustomLinesSurvive`, `:298` `testResetClearsChecksAtOnceAndKeepsCustomLines`, `:309` `testPrepChecksArePerFarm`, `:320` `testPrepHideCompletedAndAToZAreSavedUnderTheListID`, `:340` `testResolvingAllDoneShowsCompletedWithoutMatchingTheMenuWords`, `:355` `testASuggestedRowOpensItsItem`, `:363` `testRemovingACustomLineClearsItsCheckThroughTheEditStore`.

## Scope

- `…/caveguide/MinesPrepChecklist.kt` (new): the storage above on domain `minesPrep` with iOS's exact ids and JSON (`["Torches","Ladder \"spare\""]`: Foundation's `JSONEncoder` output, which escapes `/` as `\/`; the Kotlin encoder reproduces that, LANES rule 10). `toggle` is `FarmStore.toggleCompleted` (one transaction). `addCustomItem` and `removeCustomItem` read the array, change it and write it back; `resetChecks` reads the domain's completed ids and clears each (Android's `FarmStore` has no single-domain reset; `resetDailyDomains` in `farm/DayAdvance.kt:12` needs the DAO); all three run under a **process-wide per-farm lock** (`companion object` map of `Mutex`, `internal` `lockFor(farmId)`, which ASV-590 adds to the teardown lock check) and decide from a read inside it.
- `…/caveguide/PrepChecklistModel.kt` (new): sections, rows (title, checked, item id or custom line, the "Remove <line>" action), "Your items" always present, display options under `caveGuide.prep` (`ListDisplayOptionsStore`), search, `emptyState` / `resolve`, `openItem`. Writes pass the viewed player at write time (DECISIONS A20).

## Out of scope

- The screen and its add-line sheet (ASV-571). The check-off / edit split (iOS sends the remove through an edit store so the ad hook stays quiet): Android has no check-off hook until S8 (BACKLOG 8.3.6, 10.5.1); the remove's code comment says it is an edit.

**Files:** new `…/caveguide/{MinesPrepChecklist,PrepChecklistModel}.kt`; tests `test/…/caveguide/{MinesPrepChecklistTest,PrepChecklistModelTest}.kt` (new). About 480 lines.

## Acceptance criteria

- [x] `MinesPrepChecklistTest` ports by name: `dayAdvanceClearsChecksButKeepsCustomItems` (through `FarmStore.advanceDay`: item and custom checks cleared, the line kept, the `mines` deepest floor 50 and chest 50 kept), `categoriesComeFromTheDataInOrder`, `customItemsStorageShape` (text `custom` is exactly `["Torches","Ladder \"spare\""]`; duplicates and blanks ignored; removing the last line stores null; `not json` reads as none), `resetChecksAndPerFarmIsolation`.
  - Evidence: `MinesPrepChecklistTest` 5/5 green (the four ports plus the race test); killed mutations M3–M7 in the Close-out.
- [x] `MinesPrepChecklistTest.twoAddsOnTwoThreadsKeepBothLines`: two `addCustomItem` calls ("Torch", "Rope") on **two real threads** (a store with `io = Dispatchers.IO`, never `RoomTestDb.io`), gated so both read the empty array before either writes when unlocked, leave both lines; it fails with the lock removed or the read moved above the lock (close-out records how).
  - Evidence: green with the lock (about 3 s: the first read waits out the gate once while the second add is blocked on the lock). Killed by M1 (lock removed) and M2 (read above the lock); see Close-out.
- [x] `PrepChecklistModelTest` ports by name: `prepChecksPersistTheSameDayClearOnTheDayAdvanceAndCustomLinesSurvive` (sections "Food", "Bombs", "Your items"; checks stored as `item.(O)1` and `custom.Torch`; after the day advance none checked, "Torch" kept), `resetClearsChecksAtOnceAndKeepsCustomLines`, `prepChecksArePerFarm`, `prepHideCompletedAndAToZAreSavedUnderTheListId`, `resolvingAllDoneShowsCompletedWithoutMatchingTheMenuWords`, `aSuggestedRowOpensItsItem` (`(O)3`), `removingACustomLineClearsItsCheck` (the flag is cleared, the section empties, the line added again is unchecked; the iOS count of check-off calls is not ported, see Decisions).
  - Evidence: `PrepChecklistModelTest` 7/7 green; killed mutations M3, M6–M11 in the Close-out.
- [x] Every test here that advances the day calls `DailyDomainRegistrations.registerAll()` first (`DailyDomainRegistrations.registerAll` in `farm/DailyDomainRegistrations.kt`; as `DailyDomainRegistrationsTest` does), so `FarmStore.advanceDay` knows `minesPrep` and `skullLuck` as daily domains.
  - Evidence: the two tests that call `FarmStore.advanceDay` (`dayAdvanceClearsChecksButKeepsCustomItems`, `prepChecksPersistTheSameDayClearOnTheDayAdvanceAndCustomLinesSurvive`) call `DailyDomainRegistrations.registerAll()` on their first line.
- [x] Validate command green (`.claude/sprint-config.json`).
  - Evidence: see Close-out (both Gradle halves BUILD SUCCESSFUL, the four Python checks ok).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 470 iOS lines: `MinesPrepChecklist.swift` 105, `MinesPrepViewModel.swift` 182, `MinesPrepChecklistTests.swift` 82, seven screen-test cases about 100. | Budget. |
| `testRemovingACustomLineClearsItsCheckThroughTheEditStore` is ported without its "the check-off store saw no second call" assertion (renamed `removingACustomLineClearsItsCheck`): Android has one write path until S8's check-off hook. | BACKLOG 8.3.6, 10.5.1. |
| Reset clears each completed `minesPrep` flag under the prep lock instead of adding a single-domain reset to `FarmStore.kt`. | Keeps a shared file out of this sprint; same result as iOS's `resetDaily(.minesPrep)` for the farm's row. |
| Custom-line text is a set (`FarmStore.setText`) of the whole array, as iOS. | iOS storage shape. |
| `removeCustomItem` and `resetChecks` clear a flag with `FarmStore.toggleCompletedIf(…) { it }` (flip only while set, one transaction), not a read then `setCompleted(false)`. | iOS's "clear only when set" with no gap for a concurrent box tap to land in; an unset flag writes no row (the DAO leaves an unchanged row alone). |
| The model's custom-line box calls a new `MinesPrepChecklist.toggleCustom(line)` (`FarmStore.toggleCompleted`, one transaction) where iOS calls `setCustomChecked(line, !isCustomChecked(line))`; `setCustomChecked` stays for the ported tests. | Same result; the box flips the stored flag, never one a screen drew (as `MinesProgress.toggleTreasure`). |
| `MinesPrepChecklist.observe()` reads the host's rows, as `MinesProgress.observe()`; every write asks `ChecklistPlayer.forWrite(farmId)` at write time. | `minesPrep` is shared (`ProgressScope`), so every row is the host's whoever is viewed; A20 for the writes. |
| The lines' JSON is written with `IosJson.quote` (ASV-542's one iOS JSON writer) and read by a strict Moshi `JsonReader`: a JSON array of strings and nothing after it, else none. | LANES rule 10; iOS `JSONDecoder().decode([String].self, …)` reads any other shape as none. |
| The race test's gate waits up to 3 s, not `MinesProgressTest`'s 1 s. | With 1 s the read-above-the-lock mutation once passed on a loaded machine (the second thread's first read came after the gate opened); the locked run waits the gate out once. |
| The model follows the current farm (`FarmStore.currentFarm()`, keyed on its id, A13); a write lands on the farm current when it runs; with no farm nothing is checked and nothing is written. | iOS's store is the current farm's and the model reloads on `farmContextDidChange`. |

## Close-out

- **Done.** `caveguide/MinesPrepChecklist.kt`: `MinesPrepSnapshot` (`checkedIds`, `customItems`, `isChecked`, `isCustomChecked`); `MinesPrepChecklist(store, farmId, categories, player = ChecklistPlayer.HOST)` with `categories` (by `inGameOrder`), `observe()`, `isChecked` / `setChecked` / `toggle` (item), `customItems()`, `addCustomItem` (returns whether added), `removeCustomItem`, `isCustomChecked` / `setCustomChecked` / `toggleCustom`, `resetChecks`; companion `CUSTOM_ID` (`custom`), `ITEM_PREFIX` (`item.`), `itemCheckId`, `customCheckId`, `snapshot(rows)`, `encode` / `decode`, and `internal fun lockFor(farmId): Mutex` over a process-wide `ConcurrentHashMap<Long, Mutex>` (add, remove and Reset decide from a read inside it). `caveguide/PrepChecklistModel.kt`: `PrepChecklistState` (`isLoaded`, `farmId`, `sections`, `emptyState`, `search`, `options`, `shownTitles`); `PrepChecklistModel(categories, itemName, store, farm, player, displayOptions, scope)` and `PrepChecklistModel.of(tables, store, player, displayOptions, scope)`, with `Row` (`kind` Suggested / Custom, `title`, `isChecked`, `id`, `itemId`, `line`, `extraActionNames` = `["Remove <line>"]`), `Section` (`id`, `title`, `purpose`, `rows`), `search`, `menu` (saved under `caveGuide.prep`), `openItem`, suspend `toggle(row)`, `addCustomItem(line)`, `removeCustomItem(line)`, `reset()`, and `resolve(empty)`, `openItem(itemId)`; constants `LIST_ID`, `PLACEHOLDER` ("Search prep items"), `SCREEN_NAME` ("Prep checklist"), `CUSTOM_SECTION_TITLE` ("Your items"), `CUSTOM_SECTION_ID`, `removeActionName(line)`.
- **Tests added (17; 12, then 5 from the review of #355).** `MinesPrepChecklistTest` (5): `dayAdvanceClearsChecksButKeepsCustomItems`, `categoriesComeFromTheDataInOrder`, `customItemsStorageShape` (also pins `["Rope\/ladder"]`), `resetChecksAndPerFarmIsolation`, `twoAddsOnTwoThreadsKeepBothLines`; review: `aSecondToggleUnticks`, `customLinesThatAreNotAJsonArrayOfStringsReadAsNone`, `aWriteAfterASwitchToAFarmhandLandsOnTheFarm`, and `customItemsStorageShape` now removes an unchecked line too. `PrepChecklistModelTest` (7 + review `aToZSortsYourItemsToo`, `withNoFarmNothingIsWritten`): `prepChecksPersistTheSameDayClearOnTheDayAdvanceAndCustomLinesSurvive`, `resetClearsChecksAtOnceAndKeepsCustomLines`, `prepChecksArePerFarm`, `prepHideCompletedAndAToZAreSavedUnderTheListId`, `resolvingAllDoneShowsCompletedWithoutMatchingTheMenuWords`, `aSuggestedRowOpensItsItem`, `removingACustomLineClearsItsCheck`.
- **The race test** (`twoAddsOnTwoThreadsKeepBothLines`): its own in-memory database with a query callback that holds each `TrackerProgressDao.find` of the `custom` row (armed after the farm insert) until both adders have read or 3 s pass; two `MinesPrepChecklist`s on two `FarmStore`s with `io = Dispatchers.IO`, each `addCustomItem` submitted to a two-thread pool as a `Callable`. With the lock the second read waits for the first write: both lines. Lock removed (M1: `lockFor(farmId).withLock` → `Mutex().withLock`, a fresh lock per call) and read moved above the lock (M2: the `customItemsFor` read taken before `lockFor(farmId).withLock`, the lambda using it): both fail `a line was lost: both read the empty array` (one line stored). M2 once passed with the 1 s gate `MinesProgressTest` uses (the second thread's first read came late on a loaded machine); with 3 s it fails.
- **Mutations** (each applied alone, both test classes run, the file restored; all 18 killed: M1–M11, then R1–R6 after the review of #355):

  | # | Mutation | Killed by |
  |---|---|---|
  | M1 | `addCustomItem` without the lock (a fresh `Mutex()` per call) | `twoAddsOnTwoThreadsKeepBothLines` |
  | M2 | `addCustomItem`'s read taken above the lock | `twoAddsOnTwoThreadsKeepBothLines` |
  | M3 | no duplicate check (`trimmed in lines` dropped) | `customItemsStorageShape`, `prepChecksPersistTheSameDayClearOnTheDayAdvanceAndCustomLinesSurvive` |
  | M4 | an empty list stores `[]`, not null | `customItemsStorageShape` |
  | M5 | the encoder quotes without `IosJson.quote` (`/` not escaped) | `customItemsStorageShape` (`ComparisonFailure`) |
  | M6 | `resetChecks` clears nothing | `resetChecksAndPerFarmIsolation`, `resetClearsChecksAtOnceAndKeepsCustomLines` |
  | M7 | `removeCustomItem` leaves the line's flag | `customItemsStorageShape`, `removingACustomLineClearsItsCheck` |
  | M8 | the empty "Your items" section dropped | `prepChecksPersistTheSameDayClearOnTheDayAdvanceAndCustomLinesSurvive`, `removingACustomLineClearsItsCheck` |
  | M9 | A–Z ignored | `prepHideCompletedAndAToZAreSavedUnderTheListId` |
  | M10 | `resolve(AllDone)` writes nothing | `resolvingAllDoneShowsCompletedWithoutMatchingTheMenuWords` |
  | M11 | `openItem` calls nothing | `aSuggestedRowOpensItsItem` |
  | R1 | `removeCustomItem` clears with `toggleCompletedIf { true }` (flips an unchecked line on) | `customItemsStorageShape` |
  | R3a | the item box always sets the flag true | `aSecondToggleUnticks` |
  | R3b | the line box always sets the flag true | `aSecondToggleUnticks` |
  | R2a | `decode` skips a non-string element instead of reading none | `customLinesThatAreNotAJsonArrayOfStringsReadAsNone` |
  | R2b | `decode` accepts text after the array | `customLinesThatAreNotAJsonArrayOfStringsReadAsNone` |
  | R5 | the model writes to farm 1 when there is no farm | `withNoFarmNothingIsWritten` |
  | R6 | `minesPrep` per-player in `ProgressScope` | `aWriteAfterASwitchToAFarmhandLandsOnTheFarm` |

- **Validate.** Validate in its two Gradle halves on this tree (`bcf568cd`): `assembleDebug lintDebug performanceTest` BUILD SUCCESSFUL in 2m 15s; `testDebugUnitTest verifyRoborazziDebug` BUILD SUCCESSFUL in 9m 42s, 420 classes, 4107 tests, 0 failures, 0 errors; the four Python checks print ok (`Reference data ok. 830 image names checked …`, `missing 0`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`). No JDK C2 crash was hit.
- **Review of #355.** `origin/master` merged in (`9ba232e4`); after the review's tests the two classes run 8/8 and 9/9 green.
- **A19.** The merge-base diff lists only the ticket's Files plus this ticket file.

### Notes for dependent tickets (checked against this branch)

- **ASV-571 (prep screen):** build the model with `PrepChecklistModel.of(tables, store, ChecklistPlayer(coop), displayOptions, scope)` in the screen's holder (A14). Draw only the header while `state.isLoaded` is false (LANES rule 6); `sections` always ends with "Your items" (`CUSTOM_SECTION_ID`), where the "Add an item" row goes; the empty-state row is `state.emptyState`, its tap `resolve(it)`. Writes are suspend: `toggle(row)`, `addCustomItem(line)` (false for a blank or listed line), `removeCustomItem(line)` and `reset()`, through `launchEdit` (A13). A suggested row's tap is `openItem(row.itemId)` (set `model.openItem`); a custom row's tap toggles it, and `row.extraActionNames` is its "Remove <line>" action. Bar title `SCREEN_NAME`, search placeholder `PLACEHOLDER`, the field writes `model.search`. For S8's comments: the box is a check-off; add, remove and Reset are edits.
- **ASV-590 (teardown lock check):** the lock is `MinesPrepChecklist.lockFor(farmId: Long): Mutex`, `internal` in the companion, keyed by farm id only (`minesPrep` is shared), taken by `addCustomItem`, `removeCustomItem` and `resetChecks`; `twoAddsOnTwoThreadsKeepBothLines` uses its own database, not `RoomTestDb`.
- **Exit demo step 9:** a checked suggested item is the `minesPrep` row `item.<item id>` (host, `playerId ""`); the lines are the `custom` text row, which Next day keeps.
