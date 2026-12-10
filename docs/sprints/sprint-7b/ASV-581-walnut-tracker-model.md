# ASV-581: Port the walnut tracker's model: counter, rows, solutions, grouping and the root's browse rows

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-580 |

**Parity row:** `docs/parity/MATRIX.md` → Ginger Island (+ Perfection's Golden Walnuts count and its "Ginger Island" route, deferred by S5 ASV-318 / ASV-320)
**iOS reference (at `034ccf35`):** `Packages/IslandFeature/Sources/IslandFeature/IslandViewModels.swift:1-323` (`IslandReloading` 15-19; `WalnutRow` 41-80: chips "Open <name>", detail "<facet> · N walnuts", "Needs: <unlock name>", actions Reveal solution then one Open per chip, accessibility label; `WalnutSection` 83-87; `WalnutTrackerViewModel` 100-323: list id `island.walnuts` 103, placeholder "Search walnuts" 104, extras 107-112, section keys 115-117, browse rows 124-133, `reload` 178-250, `toggle` 253-256, `reveal` 259-262 (this session only), `perform` 264-269, the three setters 272-284, `resolve` 287-293, menu sections 295-322); `IslandText.swift:9-40` (area and method names used for sections and the detail); `IslandProgress.swift:58-92` (counter); tests `Packages/IslandFeature/Tests/IslandFeatureTests/WalnutTrackerViewModelTests.swift` and `IslandChecklistTests.swift:120`, `:175`.

## Scope

- `…/island/WalnutTrackerModel.kt` (new): the walnut screen's state over ASV-580's source snapshot, the saved `island.walnuts` options (`ListDisplayOptionsStore`) and the session's search and revealed ids:
  - constants `LIST_ID = "island.walnuts"`, `PLACEHOLDER = "Search walnuts"`, extras `GROUP_KEY = "group"` / `GROUP_METHOD = "method"`, `SHOW_ALL_EXTRA = "spoilers.showAll"` / `SHOW_ALL_ON = "on"` (the same key and value as `secretnotes/SecretNotesListModel.kt:299-301`, iOS gate G1), `REACHABLE_FIRST_KEY = "reachableFirst"` / `REACHABLE_FIRST_OFF = "off"`; section titles "Group by", "Solutions", "Locked areas"; choices "Area" (default) / "Method", "Hide solutions" (default) / "Show solutions", "Reachable first" (default) / "Island order";
  - `counter` (`IslandCounter`), `parrotSummary` ("X of Y bought"), `browseRows` (Parrot unlocks, Island Trader, Field Office, Journal Scraps with their destinations) and `browseSubtitles` (trades "N trades", "X of Y collections complete", "X of Y found"), `fieldOfficeHint` ("Field Office rewards earned: <n walnuts> — check the matching walnut rows", null with nothing earned), `lockedBanner` (shown while the farm's Ginger Island flag is off);
  - rows: search over hint, area and method (never the solution); hide completed; sort A–Z by (hint, in-game order) else (in-game order, hint); sections by `IslandArea` or `WalnutMethod` order; reachable first = a stable partition with rows needing an unbought unlock after; empty state through `ListEmptyState.resolve` and `resolve(state)`;
  - row actions: "Reveal solution" while hidden, then one "Open <item>" per chip; `toggle(id)` writes through the source; `reveal(id)` is session state only (never saved);
  - the "Sort & filter" menu through `trackerMenu` with the three extra sections writing `withExtra`.

## Out of scope

- Parrot unlocks, Field Office, scraps, trader models (ASV-582..584). Any Compose code (ASV-585, 586).

**Files:** `…/island/WalnutTrackerModel.kt` (new); test `test/…/island/WalnutTrackerModelTest.kt` (new, `RoomTestDb`). About 600 lines (see Decisions). No existing file is edited.

## Acceptance criteria

- [ ] `WalnutTrackerModelTest` ports by name the walnut cases of `WalnutTrackerViewModelTests`: `theSavedKeysAndListIDsAreFrozenLiterals` (walnut half: domain `walnuts`, list id `island.walnuts`; the parrot half is ASV-582's), `togglingACountThreeRowRaisesAndLowersFoundByThree` (`:32`), `qisWalnutRoomUnlocksAtOneHundredNotNinetyNine` (`:81`), `solutionsAreHiddenByDefaultAndRevealedPerRow` (`:98`), `showSolutionsIsReadFromTheListsExtrasSurvivesANewModelAndIgnoresTheFarm` (`:112`; asserts the saved JSON holds `"spoilers.showAll":"on"`), `aRowsActionsAreRevealThenOneOpenPerChipAndTheyAct` (`:139`), `hideCompletedRemovesFoundRowsAndTheSortsDiffer` (`:152`), `hidingEveryFoundRowShowsAllDoneAndItsTapShowsThem` (`:167`), `rowsNeedingAnUnboughtUnlockCarryTheBadgeAndSortAfterReachableOnes` (`:180`), `tappingAnItemChipOpensThatChipsItem` (`:204`), `theGroupPillsWriteTheListsGroupExtraAndRegroup` (`:214`), `checksArePerFarm` (`:236`), `theLockedBannerFollowsTheFarmsGingerIslandFlag` (`:253`), `searchMatchesHintAreaAndMethodNotTheSolutionAndNoMatchesClears` (`:265`), `theWalnutScreensParrotSummaryCountsBoughtUnlocks` (`:304`; the unlock bought through the store).
- [ ] Ports `IslandChecklistTests.testTheWalnutCounterHintAppearsOnlyWithAnEarnedReward` (`:120`; slots donated through the store; "1 walnut", then "7 walnuts"; found stays 0; farm B shows no hint) and `testTheRootsHeaderRowsAndTheirSubtitles` (`:175`; "0 of 3 bought", "5 trades", "0 of 2 collections complete", "0 of 3 found", then "1 of 2", "1 of 3").
- [ ] `aRevealIsNeverSaved` (no `list_display_options` or tracker write after `reveal`), `aSecretNotesShowAllAndTheWalnutsShowAllAreSeparateLists` (the same extra under two list ids).
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 590 iOS lines: `IslandViewModels.swift:1-323` (323) and the 16 test cases above (about 270); re-budgeted: about 600 Kotlin lines, because the iOS model is one class whose menu, rows and counter share one reload, and splitting it would leave two tickets editing one file. | PROCESS ticket size. |
| The walnut screen's "Show solutions" saves the iOS key and value `spoilers.showAll` = `on` under its own list id `island.walnuts`. | `secretnotes/SecretNotesListModel.kt:299-301` documents the shared bytes; iOS `IslandViewModels.swift:107-112`. |
| Cross-screen iOS cases (`:304`, `IslandChecklistTests:120`, `:175`) write the other screen's rows straight to the store, not through ASV-582/583's models. | Keeps this ticket free of a dependency on those models; the assertion is on the walnut model's text. |

## Close-out

(filled at close)
