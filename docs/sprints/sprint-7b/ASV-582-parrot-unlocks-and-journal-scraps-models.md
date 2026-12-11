# ASV-582: Port the Parrot unlocks and Journal Scraps models

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-580, ASV-581 (two iOS cases drive both screens) |

**Parity row:** `docs/parity/MATRIX.md` → Ginger Island (+ Perfection's Golden Walnuts count and its "Ginger Island" route, deferred by S5 ASV-318 / ASV-320)
**iOS reference (at `034ccf35`):** `Packages/IslandFeature/Sources/IslandFeature/IslandViewModels.swift:325-439` (`ParrotUnlockRow` 328-351: state "Bought", "Affordable now", "Needs 1 more walnut", "Needs N more walnuts"; subtitle "<area> · N walnuts · <state>"; `ParrotUnlocksViewModel` 359-439: list id `island.parrotUnlocks`, placeholder "Search unlocks", screen name "Parrot unlocks", section titles "Next" and "Unlocks"; the pinned next = the first unbought by (in-game order, name), ignoring search and sort; search over name and area); `IslandChecklistViewModels.swift:148-231` (`JournalScrapRow` 151-159, title "Journal Scrap N"; `JournalScrapsViewModel` 166-231: list id `island.journalScraps`, placeholder "Search scraps", screen name "Journal Scraps"; A–Z by (location, number), in-game by (number, id); search title and location); tests `WalnutTrackerViewModelTests.swift:25`, `:45`, `:60`, `:283`; `IslandChecklistTests.swift:19`, `:141`, `:157`.

## Scope

- `…/island/ParrotUnlocksModel.kt` (new): rows, the pinned "Next" row, the "Unlocks" section, the counter (shared `IslandCounter`), hide completed, sorts, search, empty state, `toggle(id)` through ASV-580's source, the `trackerMenu` over `island.parrotUnlocks`.
- `…/island/JournalScrapsModel.kt` (new): rows "Journal Scrap N" with location subtitle, sorts, search, hide completed, empty state, `toggle(id)` (per player: ASV-580's source resolves the viewed player at write time), the `trackerMenu` over `island.journalScraps`.

## Out of scope

- Field Office (ASV-583). Screens (ASV-587).

**Files:** `…/island/ParrotUnlocksModel.kt`, `…/island/JournalScrapsModel.kt` (new); tests `test/…/island/ParrotUnlocksModelTest.kt`, `test/…/island/JournalScrapsModelTest.kt` (new, `RoomTestDb`). About 320 lines. No existing file is edited.

## Acceptance criteria

- [x] `ParrotUnlocksModelTest` ports by name: `theSavedKeysAndListIDsAreFrozenLiterals` (parrot half of `:25`: domain `parrotUnlocks`, list id `island.parrotUnlocks`), `buyingAnUnlockLowersAvailableByItsCost` (`:45`; "Spent 0 · Available 96", 86, "Spent 10 · Available 86", "Spent 11 · Available 85"), `affordableNowFlipsExactlyAtAvailableEqualsCost` (`:60`; "Needs 1 more walnut", "Affordable now", "Island South · 10 walnuts · Affordable now", "Needs 10 more walnuts", "Bought"), `theNextUnboughtUnlockIsPinnedAndHideCompletedHidesBoughtOnes` (`:283`). **Evidence:** the four cases pass (`ParrotUnlocksModelTest`, 7 tests, 0 failures); mutations 1-7, 14, C and D each fail a named case (PR body).
- [x] `JournalScrapsModelTest` ports by name: `theSavedKeysAndListIDsAreFrozenLiterals` (journal half of `IslandChecklistTests:19`: domain `journalScraps`, list id `island.journalScraps`, placeholder "Search scraps"), `journalScrapsHonourHideCompleted` (`:141`), `journalScrapsSortSearchAndArePerFarm` (`:157`); plus `aScrapTickedWhileViewingAFarmhandIsTheFarmhandsAlone` (A20: the host's row stays unticked). **Evidence:** the four cases pass (`JournalScrapsModelTest`, 6 tests, 0 failures); mutations 8-13 and E each fail a named case (PR body).
- [x] Validate command green (`.claude/sprint-config.json`). **Evidence:** `assembleDebug lintDebug performanceTest` and `testDebugUnitTest verifyRoborazziDebug` BUILD SUCCESSFUL (423 classes, 4149 tests, 0 failures); the four Python checks print ok.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 305 iOS lines: `IslandViewModels.swift:325-439` (115), `IslandChecklistViewModels.swift:148-231` (84), the seven cases (about 105). | PROCESS ticket size. |
| The two frozen-literal iOS cases are ported in halves, each half by the iOS name in the test class of the model it names. | Keeps each model ticket's test file its own; the four literals are all pinned (ASV-581, 582, 583). |
| Also ports the parrot half of iOS `testChecksArePerFarm` (`WalnutTrackerViewModelTests.swift:236`) as `ParrotUnlocksModelTest.checksArePerFarm`, besides the parrot half of `:25`. | Review of #350 (ASV-581 deferred both parrot halves here). |
| `SCREEN_NAME` of both models is `WalnutTrackerModel.PARROT_UNLOCKS_TITLE` / `JOURNAL_SCRAPS_TITLE`, not a new literal; each model's `theSavedKeysAndListIDsAreFrozenLiterals` pins the literal text of both. | iOS keeps one copy of each text (one catalog key); review of #350. |
| `ParrotUnlockRow` and `JournalScrapRow` are `TrackerRow`s (`inGameOrder` = the unlock's `inGameOrder` / the scrap's number; `subtitle` = iOS `subtitle` / the clue), and the menu is `trackerMenu(LIST_ID, …)`: Sort and Completed only (no row has a relevance), as iOS's plain `ListDisplayOptionsMenu`. | The Android trackers' one menu builder (ASV-583's pattern). |
| The pinned "Next" id is chosen from every unbought unlock by (in-game order, name), whatever the search, sort and hide-completed; it is drawn only while the shown list holds it (search "farm" leaves no pin). | D1: iOS `reload()` computes `nextID` before `shown(…)` and takes `next = visible.first { $0.id == nextID }`; the iOS test asserts `next` nil under that search. The ticket header's "ignoring search" describes the choice, not the drawing. |
| Sorts use Kotlin's plain `String` order, not the tracker list's `Collator`. | D1: iOS sorts with Swift's `<` on `(String, Int)` tuples (ASV-583's decision). |
| Both `toggle`s are `suspend` over `IslandSource.toggle` and never pass a player; each carries a one-line check-off comment for S8. | A20 (the source resolves the viewed player at write time); 7a LANES rule 17. |
| Tests beyond the iOS cases: `hidingEveryBoughtUnlockSaysAllDoneAndItsWayOutShowsThem`, both `theStateIsNotLoadedUntilTheFirstReadAnswers` (LANES rule 6). The A20 case ticks the scrap straight after switching to Sam (no read in between), so a write that used the drawn snapshot's player would land on the host. | The "all done" path and the loading state (rule 6); A20 at write time. |
| Main code 303 lines, tests 506. | Within the ticket's about 320 plus tests. |

## Close-out

- **Done.** `island/ParrotUnlocksModel.kt`: `ParrotUnlockRow` (`isAffordable`, `stateText`, `subtitle`; a `TrackerRow`), `ParrotUnlocksState` (`isLoaded`, `next`, `rows`, `shownRows`, `counter`, `emptyState`, `options`, `search`) and `ParrotUnlocksModel(source, displayOptions, scope)` (`search`, `menu`, `state`, `toggle(unlockId)`, `resolve(empty)`; constants `LIST_ID`, `PLACEHOLDER`, `SCREEN_NAME`, `AFFORDABLE_TEXT`, `BOUGHT_TEXT`, `NEXT_TITLE`, `REST_TITLE`). `island/JournalScrapsModel.kt`: `JournalScrapRow` (`title` "Journal Scrap N", `subtitle` the clue; a `TrackerRow`), `JournalScrapsState` (`isLoaded`, `rows`, `emptyState`, `options`, `search`) and `JournalScrapsModel(source, displayOptions, scope)` (`search`, `menu`, `state`, `toggle(scrapId)`, `resolve(empty)`; constants `LIST_ID`, `PLACEHOLDER`, `SCREEN_NAME`).
- **Tests** (13 new, `RoomTestDb`): `ParrotUnlocksModelTest` 7 (the iOS cases `theSavedKeysAndListIDsAreFrozenLiterals`, `buyingAnUnlockLowersAvailableByItsCost`, `affordableNowFlipsExactlyAtAvailableEqualsCost`, `theNextUnboughtUnlockIsPinnedAndHideCompletedHidesBoughtOnes`, `checksArePerFarm`; plus `hidingEveryBoughtUnlockSaysAllDoneAndItsWayOutShowsThem`, `theStateIsNotLoadedUntilTheFirstReadAnswers`); `JournalScrapsModelTest` 6 (the iOS cases `theSavedKeysAndListIDsAreFrozenLiterals`, `journalScrapsHonourHideCompleted`, `journalScrapsSortSearchAndArePerFarm`; plus `aScrapTickedWhileViewingAFarmhandIsTheFarmhandsAlone`, `theStateIsNotLoadedUntilTheFirstReadAnswers` and, from the review of #357, `aSearchWithNoMatchesSaysSoAndItsWayOutClearsIt`). Also from that review: the pin case searches `south` (the area only), `checksArePerFarm` reads north's "Bought" at 5 available, and the scraps case reads scrap 2's clue as its subtitle.
- **Mutations** (17 of 17 killed; table in the PR body): (1) affordable at `>`; (2) "Needs 1 more walnuts"; (3) the pin counts bought unlocks; (4) the pin is the first row shown; (5) the box writes `walnuts`; (6) hide-completed ignored; (7) parrot loaded before the first read; (8) scraps A–Z by title; (9) scraps search ignores the clue; (10) "All done" way out does nothing; (11) scraps loaded before the first read; (12) `IslandSource.toggle` writes the snapshot's player (temporary, outside the ticket's files); (13) scraps list id changed; (14) parrot screen name a new literal "Parrot Unlocks"; review of #357: (C) parrot search ignores the area; (D) "Affordable now" checked before "Bought"; (E) a scrap's subtitle is its title.
- **Validate.** `assembleDebug lintDebug performanceTest` BUILD SUCCESSFUL; `testDebugUnitTest verifyRoborazziDebug` BUILD SUCCESSFUL (423 classes, 4149 tests, 0 failures; no JDK C2 crash this run); the four Python checks print ok.
- **Locks.** None added: both writes are `IslandSource.toggle` (one transaction, ASV-580).

### Notes for dependent tickets

- ASV-587: build `ParrotUnlocksModel` / `JournalScrapsModel(source, ListDisplayOptionsStore, rememberCoroutineScope())` over the group's one `IslandSource`; draw only the header while `state.isLoaded` is false; bar titles `SCREEN_NAME`, search placeholder `PLACEHOLDER`, the field bound to `model.search`; call `toggle` through `launchEdit` (A13); the empty state's row calls `resolve(state.emptyState)`.
- ASV-587: draw both lists with `StardewListScreen` over the model's rows, not `StardewTrackerList`: its `TrackerListRules` would search the subtitle again and sort with a `Collator`, unlike iOS (the models already filter and sort as iOS `reload()`; review of #357).
- ASV-587, Parrot unlocks: the counter card from `state.counter`; a "Next" section (`NEXT_TITLE`) with `state.next` when non-null, then an "Unlocks" section (`REST_TITLE`) with `state.rows`; each row's second line is `row.subtitle` ("Island South · 10 walnuts · Affordable now").
- ASV-587, Journal Scraps: rows `row.title` with `row.subtitle` (the clue); the page has no switcher (pushed page) but its writes follow the viewed player at write time through the source.
