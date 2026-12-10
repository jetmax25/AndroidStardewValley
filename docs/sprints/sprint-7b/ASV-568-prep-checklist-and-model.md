# ASV-568: Port the Mines prep checklist: suggested items, own lines, Reset and the daily clear

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-560 (`caveguide/MinesTables.kt`: `MinePrepCategory`), ASV-561 (`caveguide/CaveGuideTables.kt`), ASV-562 (`caveguide/CaveGuideDomains.kt`, the daily registration) |

**Parity row:** `docs/parity/MATRIX.md` → Cave guide
**iOS reference (at `034ccf35`):** `Packages/CaveGuideFeature/Sources/CaveGuideFeature/MinesPrepChecklist.swift:10-105` (storage: a suggested item's check is flag `item.<item id>` :103, a custom line's check flag `custom.<line>` :104, the custom lines text `custom` :17 a JSON array of strings (`JSONEncoder`, no sorting), absent or unreadable = none, an empty list stores nil; `addCustomItem` trims, ignores blank and duplicate lines; `removeCustomItem` drops the line and clears its flag only when set, through the edit store; `resetChecks` = `store.resetDaily(.minesPrep)`, custom lines stay), `MinesPrepViewModel.swift:1-182` (`listID` `caveGuide.prep` :25, placeholder "Search prep items", screen name "Prep checklist", custom section "Your items" :29 always kept; row action "Remove <line>" :53; sections per category in `inGameOrder`, sort in-game / A–Z inside a category, hide completed, search; `toggle`, `addCustomItem`, `removeCustomItem`, `reset`, `resolve`, `openItem`). Tests ported: all 4 of `Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/MinesPrepChecklistTests.swift` (`:14` `testDayAdvanceClearsChecksButKeepsCustomItems`, `:38` `testCategoriesComeFromTheDataInOrder`, `:47` `testCustomItemsStorageShape`, `:69` `testResetChecksAndPerFarmIsolation`); `MinesFinderPrepScreenTests.swift:272` `testPrepChecksPersistTheSameDayClearOnTheDayAdvanceAndCustomLinesSurvive`, `:298` `testResetClearsChecksAtOnceAndKeepsCustomLines`, `:309` `testPrepChecksArePerFarm`, `:320` `testPrepHideCompletedAndAToZAreSavedUnderTheListID`, `:340` `testResolvingAllDoneShowsCompletedWithoutMatchingTheMenuWords`, `:355` `testASuggestedRowOpensItsItem`, `:363` `testRemovingACustomLineClearsItsCheckThroughTheEditStore`.

## Scope

- `…/caveguide/MinesPrepChecklist.kt` (new): the storage above on domain `minesPrep` with iOS's exact ids and JSON (`["Torches","Ladder \"spare\""]`: Foundation's `JSONEncoder` output, which escapes `/` as `\/`; the Kotlin encoder reproduces that, LANES rule 10). `toggle` is `FarmStore.toggleCompleted` (one transaction). `addCustomItem` and `removeCustomItem` read the array, change it and write it back; `resetChecks` reads the domain's completed ids and clears each (Android's `FarmStore` has no single-domain reset; `resetDailyDomains` in `farm/DayAdvance.kt:12` needs the DAO); all three run under a **process-wide per-farm lock** (`companion object` map of `Mutex`, `internal` `lockFor(farmId)`, which ASV-590 adds to the teardown lock check) and decide from a read inside it.
- `…/caveguide/PrepChecklistModel.kt` (new): sections, rows (title, checked, item id or custom line, the "Remove <line>" action), "Your items" always present, display options under `caveGuide.prep` (`ListDisplayOptionsStore`), search, `emptyState` / `resolve`, `openItem`. Writes pass the viewed player at write time (DECISIONS A20).

## Out of scope

- The screen and its add-line sheet (ASV-571). The check-off / edit split (iOS sends the remove through an edit store so the ad hook stays quiet): Android has no check-off hook until S8 (BACKLOG 8.3.6, 10.5.1); the remove's code comment says it is an edit.

**Files:** new `…/caveguide/{MinesPrepChecklist,PrepChecklistModel}.kt`; tests `test/…/caveguide/{MinesPrepChecklistTest,PrepChecklistModelTest}.kt` (new). About 480 lines.

## Acceptance criteria

- [ ] `MinesPrepChecklistTest` ports by name: `dayAdvanceClearsChecksButKeepsCustomItems` (through `FarmStore.advanceDay`: item and custom checks cleared, the line kept, the `mines` deepest floor 50 and chest 50 kept), `categoriesComeFromTheDataInOrder`, `customItemsStorageShape` (text `custom` is exactly `["Torches","Ladder \"spare\""]`; duplicates and blanks ignored; removing the last line stores null; `not json` reads as none), `resetChecksAndPerFarmIsolation`.
- [ ] `MinesPrepChecklistTest.twoAddsOnTwoThreadsKeepBothLines`: two `addCustomItem` calls ("Torch", "Rope") on **two real threads** (a store with `io = Dispatchers.IO`, never `RoomTestDb.io`), gated so both read the empty array before either writes when unlocked, leave both lines; it fails with the lock removed or the read moved above the lock (close-out records how).
- [ ] `PrepChecklistModelTest` ports by name: `prepChecksPersistTheSameDayClearOnTheDayAdvanceAndCustomLinesSurvive` (sections "Food", "Bombs", "Your items"; checks stored as `item.(O)1` and `custom.Torch`; after the day advance none checked, "Torch" kept), `resetClearsChecksAtOnceAndKeepsCustomLines`, `prepChecksArePerFarm`, `prepHideCompletedAndAToZAreSavedUnderTheListId`, `resolvingAllDoneShowsCompletedWithoutMatchingTheMenuWords`, `aSuggestedRowOpensItsItem` (`(O)3`), `removingACustomLineClearsItsCheck` (the flag is cleared, the section empties, the line added again is unchecked; the iOS count of check-off calls is not ported, see Decisions).
- [ ] Every test here that advances the day calls `DailyDomainRegistrations.registerAll()` first (`farm/DailyDomainRegistrations.kt:16`; as `DailyDomainRegistrationsTest` does), so `FarmStore.advanceDay` knows `minesPrep` and `skullLuck` as daily domains.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 470 iOS lines: `MinesPrepChecklist.swift` 105, `MinesPrepViewModel.swift` 182, `MinesPrepChecklistTests.swift` 82, seven screen-test cases about 100. | Budget. |
| `testRemovingACustomLineClearsItsCheckThroughTheEditStore` is ported without its "the check-off store saw no second call" assertion (renamed `removingACustomLineClearsItsCheck`): Android has one write path until S8's check-off hook. | BACKLOG 8.3.6, 10.5.1. |
| Reset clears each completed `minesPrep` flag under the prep lock instead of adding a single-domain reset to `FarmStore.kt`. | Keeps a shared file out of this sprint; same result as iOS's `resetDaily(.minesPrep)` for the farm's row. |
| Custom-line text is a set (`FarmStore.setText`) of the whole array, as iOS. | iOS storage shape. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
