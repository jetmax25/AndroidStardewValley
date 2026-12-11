# ASV-581: Port the walnut tracker's model: counter, rows, solutions, grouping and the root's browse rows

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-580 |

**Parity row:** `docs/parity/MATRIX.md` → Ginger Island (+ Perfection's Golden Walnuts count and its "Ginger Island" route, deferred by S5 ASV-318 / ASV-320)
**iOS reference (at `034ccf35`):** `Packages/IslandFeature/Sources/IslandFeature/IslandViewModels.swift:1-323` (`IslandReloading` 15-19; `WalnutRow` 41-80: chips "Open <name>", detail "<facet> · N walnuts", "Needs: <unlock name>", actions Reveal solution then one Open per chip, accessibility label; `WalnutSection` 83-87; `WalnutTrackerViewModel` 100-323: list id `island.walnuts` 103, placeholder "Search walnuts" 104, extras 107-112, section keys 115-117, browse rows 124-133, `reload` 178-250, `toggle` 253-256, `reveal` 259-262 (this session only), `perform` 264-269, the three setters 272-284, `resolve` 287-293, menu sections 295-322); `IslandText.swift:9-40` (area and method names used for sections and the detail); `IslandProgress.swift:58-92` (counter); tests `Packages/IslandFeature/Tests/IslandFeatureTests/WalnutTrackerViewModelTests.swift` and `IslandChecklistTests.swift:120`, `:175`.

## Scope

- `…/island/WalnutTrackerModel.kt` (new): the walnut screen's state over ASV-580's source snapshot, the saved `island.walnuts` options (`ListDisplayOptionsStore`) and the session's search and revealed ids:
  - constants `LIST_ID = "island.walnuts"`, `PLACEHOLDER = "Search walnuts"`, extras `GROUP_KEY = "group"` / `GROUP_METHOD = "method"`, `SHOW_ALL_EXTRA = "spoilers.showAll"` / `SHOW_ALL_ON = "on"` (the same key and value as `secretnotes/SecretNotesListModel.kt` (`SHOW_ALL_EXTRA` / `SHOW_ALL_ON`), iOS gate G1), `REACHABLE_FIRST_KEY = "reachableFirst"` / `REACHABLE_FIRST_OFF = "off"`; section titles "Group by", "Solutions", "Locked areas"; choices "Area" (default) / "Method", "Hide solutions" (default) / "Show solutions", "Reachable first" (default) / "Island order";
  - `counter` (`IslandCounter`), `parrotSummary` ("X of Y bought"), `browseRows` (Parrot unlocks, Island Trader, Field Office, Journal Scraps with their destinations) and `browseSubtitles` (trades "N trades", "X of Y collections complete", "X of Y found"), `fieldOfficeHint` ("Field Office rewards earned: <n walnuts> — check the matching walnut rows", null with nothing earned), `lockedBanner` (shown while the farm's Ginger Island flag is off);
  - rows: search over hint, area and method (never the solution); hide completed; sort A–Z by (hint, in-game order) else (in-game order, hint); sections by `IslandArea` or `WalnutMethod` order; reachable first = a stable partition with rows needing an unbought unlock after; empty state through `ListEmptyState.resolve` and `resolve(state)`;
  - row actions: "Reveal solution" while hidden, then one "Open <item>" per chip; `toggle(id)` writes through the source; `reveal(id)` is session state only (never saved);
  - the "Sort & filter" menu through `trackerMenu` with the three extra sections writing `withExtra`.

## Out of scope

- Parrot unlocks, Field Office, scraps, trader models (ASV-582..584). Any Compose code (ASV-585, 586).

**Files:** `…/island/WalnutTrackerModel.kt` (new); test `test/…/island/WalnutTrackerModelTest.kt` (new, `RoomTestDb`). About 600 lines (see Decisions). No existing file is edited.

## Acceptance criteria

- [x] `WalnutTrackerModelTest` ports by name the walnut cases of `WalnutTrackerViewModelTests`: `theSavedKeysAndListIDsAreFrozenLiterals` (walnut half: domain `walnuts`, list id `island.walnuts`; the parrot half is ASV-582's), `togglingACountThreeRowRaisesAndLowersFoundByThree` (`:32`), `qisWalnutRoomUnlocksAtOneHundredNotNinetyNine` (`:81`), `solutionsAreHiddenByDefaultAndRevealedPerRow` (`:98`), `showSolutionsIsReadFromTheListsExtrasSurvivesANewModelAndIgnoresTheFarm` (`:112`; asserts the saved JSON holds `"spoilers.showAll":"on"`), `aRowsActionsAreRevealThenOneOpenPerChipAndTheyAct` (`:139`), `hideCompletedRemovesFoundRowsAndTheSortsDiffer` (`:152`), `hidingEveryFoundRowShowsAllDoneAndItsTapShowsThem` (`:167`), `rowsNeedingAnUnboughtUnlockCarryTheBadgeAndSortAfterReachableOnes` (`:180`), `tappingAnItemChipOpensThatChipsItem` (`:204`), `theGroupPillsWriteTheListsGroupExtraAndRegroup` (`:214`), `checksArePerFarm` (`:236`), `theLockedBannerFollowsTheFarmsGingerIslandFlag` (`:253`), `searchMatchesHintAreaAndMethodNotTheSolutionAndNoMatchesClears` (`:265`), `theWalnutScreensParrotSummaryCountsBoughtUnlocks` (`:304`; the unlock bought through the store). **Evidence:** the 15 named cases pass in `WalnutTrackerModelTest` (19 / 19); fixture total 106 as iOS; mutations 1–5, 7–12 below.
- [x] Ports `IslandChecklistTests.testTheWalnutCounterHintAppearsOnlyWithAnEarnedReward` (`:120`; slots donated through the store; "1 walnut", then "7 walnuts"; found stays 0; farm B shows no hint) and `testTheRootsHeaderRowsAndTheirSubtitles` (`:175`; "0 of 3 bought", "5 trades", "0 of 2 collections complete", "0 of 3 found", then "1 of 2", "1 of 3"). **Evidence:** `theWalnutCounterHintAppearsOnlyWithAnEarnedReward`, `theRootsHeaderRowsAndTheirSubtitles` pass; mutations 6, 11, 13.
- [x] `aRevealIsNeverSaved` (no `list_display_options` or tracker write after `reveal`), `aSecretNotesShowAllAndTheWalnutsShowAllAreSeparateLists` (the same extra under two list ids). **Evidence:** both pass; mutations 5, 8.
- [x] Validate command green (`.claude/sprint-config.json`). **Evidence:** see Close-out.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 590 iOS lines: `IslandViewModels.swift:1-323` (323) and the 17 test cases above (15 + 2) (about 270); re-budgeted: about 600 Kotlin lines, because the iOS model is one class whose menu, rows and counter share one reload, and splitting it would leave two tickets editing one file. | PROCESS ticket size. |
| The walnut screen's "Show solutions" saves the iOS key and value `spoilers.showAll` = `on` under its own list id `island.walnuts`. | `secretnotes/SecretNotesListModel.kt` (`SHOW_ALL_EXTRA` / `SHOW_ALL_ON`) documents the shared bytes; iOS `IslandViewModels.swift:107-112`. |
| Cross-screen iOS cases (`:304`, `IslandChecklistTests:120`, `:175`) write the other screen's rows straight to the store, not through ASV-582/583's models. | Keeps this ticket free of a dependency on those models; the assertion is on the walnut model's text. |
| "X of Y bought", "X of Y collections complete", "X of Y found", "Needs: …", the Field Office hint and the parrot, Field Office and scraps header titles live in `WalnutTrackerModel.kt`'s companion, not `IslandText.kt`; "N trades" is `IslandText.trades` and the trader title `IslandTraderModel.SCREEN_NAME` (ASV-584), one copy each as iOS (`IslandViewModels.swift:130, 193`). | `IslandText.kt` was ASV-584's while this ticket ran (one owner per file); review of #350 moved the two texts ASV-584 had added onto its copies after #348 merged. `FIELD_OFFICE_TITLE` is deduplicated with ASV-583 later by the orchestrator. |
| The menu is built with `trackerMenu` and an empty row list (`rows = { emptyList<TrackerRow>() }`): walnut rows carry no relevance, so no "Relevant now" section, as iOS's menu has none. | Ticket Scope ("through `trackerMenu`"); iOS sheet order Sort, Completed, Solutions, Locked areas (asserted). |
| A–Z compares `(hint, inGameOrder)` with plain `String` order, not the list collator other Android trackers use. | D1: iOS compares the tuples with Swift `<` (`IslandViewModels.swift:216-218`). |
| State is one `StateFlow<WalnutTrackerState>` combining `source.snapshots`, `menu.options`, `search` and the session's revealed ids; `isLoaded` is false while the snapshot is null (header-only loading, LANES rule 6). No `reload()`: Room and the menu re-emit. | The `SecretNotesListModel` pattern; iOS `reload()` is the redraw this flow replaces. |
| `onOpen` (header rows) and `openItem` (chips) are host callbacks; `open(destination)` calls `onOpen`. | iOS `open` / `dependencies.openItem`; ASV-586 wires them. |
| Main 430 lines, tests 534: over the "about 600" re-budget by about 360. | Every iOS assertion after a write needs an awaited Room emission in Kotlin (a poll helper and one line per wait); splitting the one model file across tickets would break one owner per file. |
| `IslandFeatureLocalizationTests` and the parrot halves of the iOS cases are not ported here. | D9 (S9); the parrot model is ASV-582's. |

## Close-out

- **Done.** `island/WalnutTrackerModel.kt`: `WalnutAction` (`Reveal`, `Open(itemId)`), `WalnutRowAction`, `WalnutRow` (+ `Chip`, `actions`, `accessibilityLabel`), `WalnutSection`, `WalnutBrowseRow`, `WalnutTrackerState`, and `WalnutTrackerModel(source, displayOptions, scope)`: `state`, `search`, `menu`, `toggle`, `reveal`, `perform`, `open`, `setGrouping`, `setShowsAllSolutions`, `setReachableFirst`, `resolve`, the three sections, and the companion constants, `browseRows`, texts and the pure `state(...)`.
- **Tests** (19 new; the 17 ported iOS cases (15 + 2) plus two; `WalnutTrackerModelTest`, `RoomTestDb`): the 15 iOS walnut cases by name, the two `IslandChecklistTests` cases, `aRevealIsNeverSaved`, `aSecretNotesShowAllAndTheWalnutsShowAllAreSeparateLists`.
- **Mutations** (14 of 14 killed; table in the PR body): (1) reachable-first partition removed; (2) search also matches the solution; (3) A–Z by in-game order; (4) one reveal reveals every row; (5) reveal saved as a list extra; (6) Field Office hint at 0 earned; (7) detail facet not swapped by grouping; (8) Show solutions saved as `true`; (9) Needs ignores a bought unlock; (10) Reveal action kept once revealed; (11) parrot summary counts every unlock; (12) locked banner inverted; (13) scraps subtitle counts walnut ids; (14) review of #350: `IslandText.walnuts` always plural ("1 walnuts"), killed by the count-1 detail in `theGroupPillsWriteTheListsGroupExtraAndRegroup`.
- **Validate.** `assembleDebug lintDebug performanceTest` BUILD SUCCESSFUL; `testDebugUnitTest verifyRoborazziDebug` BUILD SUCCESSFUL (414 classes, 4080 tests, 0 failures; the first run hit the known JDK 21.0.2 C2 crash, this time in `SQLiteOpenHelper.getDatabaseLocked`, and passed with that method and `rawQueryWithFactory` excluded through `JAVA_TOOL_OPTIONS` in this agent's shell only); the four Python checks print ok.
- **Locks.** None added: the one write is `IslandSource.toggle` (one transaction, ASV-580).

### Notes for dependent tickets

- ASV-585 / 586: collect `model.state` (`isLoaded` false = header only); rows from `state.sections`; a row's box calls `toggle(id)` inside `launchEdit` (A13); its custom actions are `row.actions`, run with `perform(action, row.id)`; pills via `menu.layout(listOf(WalnutTrackerModel.GROUP_SECTION_KEY))`; header rows from `WalnutTrackerModel.browseRows` with `state.browseSubtitles[destination]`; counter card from `state.counter`, `state.fieldOfficeHint`, `state.lockedBanner`; wire `openItem` and `onOpen`.
- ASV-585: name the row composable `WalnutRowView` (iOS), not `WalnutRow`, which is this model's row type (`island.WalnutRow`).
- ASV-586: build the model over the group's one `IslandSource` (same holder); `search` is the screen's `rememberSaveable` text pushed into `model.search`.
- ASV-582: the parrot halves of `theSavedKeysAndListIDsAreFrozenLiterals` and `checksArePerFarm`; set the Parrot unlocks and Journal Scraps screen names from `WalnutTrackerModel.PARROT_UNLOCKS_TITLE` / `JOURNAL_SCRAPS_TITLE`.
