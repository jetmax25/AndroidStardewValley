# ASV-487: Show a co-op save's players in the import preview, each with its own switch

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-480 (known players, farmhand writes), ASV-486 (`SaveImportScreen.kt`, `SaveImportRoutes.kt`; ASV-492 and ASV-479 under it) |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker); Co-op players, per-player/shared progress
**iOS reference (at `034ccf35`):** `Packages/SaveImportFeature/Sources/SaveImportFeature/SaveImportViewModel.swift:46` (`turnedOffPlayers`) and the farmhand diffs made off the main actor; `SaveImportPreview.swift:267-275` ("Players: 2 new, 1 updated"), the skipped-farmhand warning lines (`:286-299`); `SaveImportViews.swift` (the Players card on a co-op save only); tests `SaveImportFeatureTests/SaveImportCoopTests.swift`.

## Scope

- `…/saveimport/SaveImportModel.kt` (after ASV-492): the farmhand diffs (ASV-484's `FarmhandImport.make` over ASV-480's known players) made off the main thread; one switch per farmhand, on by default, none for a removed one; "Apply" enabled when any category or any farmhand writes; the switched-on farmhands handed to the one apply.
- `…/saveimport/SaveImportPreview.kt` (after ASV-479): the Players card rows (the farmhand's name, "New" / the existing player's name / "Removed"), the applied line "Players: N new, M updated", skipped farmhands listed as warnings (blank cabin, no id, repeated id, over the limit).
- `ui/saveimport/SaveImportScreen.kt` (after ASV-486): the Players card on a co-op save only.

## Out of scope

- The writes themselves (ASV-480). Hand-adding or renaming players (S6a-406).

**Files:** `…/saveimport/{SaveImportModel,SaveImportPreview}.kt`, `ui/saveimport/SaveImportScreen.kt`; new `test/…/saveimport/SaveImportCoopTest.kt`; `test/…/ui/saveimport/SaveImportScreenshotTest.kt` (after ASV-486), `save_import_coop_light` golden. About 350 lines.

## Acceptance criteria

- [x] `SaveImportCoopTest` ports `SaveImportCoopTests` by name: `testACoopSavePreviewListsThreePlayers`, `testApplyHandsTheFarmhandsLeftOnToTheSameWrite`, `testATurnedOffFarmhandIsNotWritten`, `testAFarmhandAloneMakesThePreviewApplicable`, `testASinglePlayerSaveShowsNoPlayers`, `testFarmhandDiffsAreMadeOffTheMainActor` (off the main thread), `testReadingShowsBeforeAnyStoreRead`, `testASinglePlayerSaveReadsNoCoopPlayers`, `testARemovedPlayerRowSaysSoAndHasNoSwitch`. Evidence: all nine pass over `SaveImportTestBed`, with iOS's names, save (Mira; Ben known; Ana new with a Sunfish; a blank cabin; Decoy without an id) and assertions; each of mutations 2-10 below fails at least one of them or the Android-only cases.
- [x] Golden `save_import_coop_light` (ASV-482's co-op save against an empty farm), exact on Linux. Evidence: recorded with `recordRoborazziDebug --tests '*SaveImportScreenshotTest.coop_light'` (the committed `coop16` save through the app's real wiring and reader, on the first farm "Unnamed Farm") and looked at: the facts, then "Players" with "Mira: host" (text), "Ben: new player, 2 changes" and "Ana: new player, 2 changes" (switches, on), then the categories; no blank cabin. `verifyRoborazziDebug` on the Mac kept the other three `save_import_*` goldens unchanged; CI's run on Linux is the exactness check (see the PR).
- [x] Validate command green. Evidence: the PR body.

## Decisions taken by agents

| Decision | Why |
|---|---|
| `SaveImportDependencies.knownPlayers: suspend (Set<String>) -> KnownCoopPlayers`, default "knows no one"; `forFarm` wires it as `{ ids -> SaveImportFarmState(store, guideData).knownCoopPlayers(farmId, ids) }`. | iOS `AppShellCoordinator.swift:1460-1462`; ASV-480's note. A suspend seam because the store's reads are suspend. |
| **Out-of-ticket edit:** `ui/saveimport/SaveImportRoutes.kt`, `saveImportDependencies`'s `.copy(…)` gains `knownPlayers = { ids -> current()?.knownPlayers?.invoke(ids) ?: KnownCoopPlayers() }`; the `NO_FARM` KDoc lists it. | ASV-486's NO_FARM trap: `forFarm(NO_FARM)` alone would query farm -1 and every farmhand would preview as new. Proven end to end by `aCoopReimportAfterCreatingANewFarmMatchesTheNewFarmsPlayers` (mutation 1). Supersedes ASV-480's "the routes file is untouched" (written before ASV-486 built that copy). |
| **Out-of-ticket edit:** `test/…/saveimport/SaveImportTestBed.kt` gains iOS's co-op lines: `known`, `knownReads`, `knownReadsOnMain`, the `knownPlayers` seam, and `isOnMain()`. Defaults unchanged (the farm knows no player). | ASV-491's note (PROCESS "Edits outside the ticket"). |
| The farmhand diffs (against the farm's players and against no players) run in `readAndDiff` on the IO dispatcher, after `currentFarm`; `knownPlayers` is asked there only for a save with farmhands, with the save's ids. | iOS `diffOffMain` (196-209) and 158-172 (gate B1). iOS reads the co-op players on the main actor between the two detached steps; on Android every store read is suspend and stays off the main thread. |
| `SaveImportRead` carries `farmhands` / `freshFarmhands` (default empty); `turnedOffPlayers` lives in `SaveImportUiState`, so every pick's fresh state resets it, as `turnedOff`. | iOS model vars 53-54 and `handlePickerResult` 130. |
| `canApply` = a category left on, or `selectedFarmhands(read.farmhands)` not empty; Apply passes `selectedFarmhands(read.farmhands)`, Create `selectedFarmhands(read.freshFarmhands)`; both applied line lists end with `playersSummary`; "Already up to date" needs the host's diff empty **and** no farmhand that writes. | iOS 96-103, 224, 254, 262, 270, 280; ASV-492's note. |
| A farmhand is written whatever the host's category switches say; the Players card uses iOS's words verbatim ("Players", "<name>: new player, N changes", …), none of which mention the categories. | ASV-480's note; iOS `selectedFarmhands` filters only on `writes` and the player's switch. Proven by `theFarmhandsIgnoreTheCategorySwitchesAndAMatchedCoopSaveIsUpToDate`. |
| `SaveImportPreview.make(snapshot, diff, farm, itemName, farmhands = emptyList())` and the data class's `players = emptyList()` come **last**. | iOS puts `farmhands` before `itemName` and `players` after `facts`; last keeps every earlier positional call unchanged. |
| `skippedWarnings` follows iOS 252-265 (the ticket's `:286-299` cite is the warning section; ASV-482's note): no line for a blank cabin or an over-limit slot, one line per no-id / duplicate-id slot, then one "Only the first 64 farmhands in this save are imported." line if any slot is over the limit. It is appended for every save, as iOS. | iOS `init` 71. pc16's decoy farmhand (no id) now adds a warning to its preview; `save_import_preview_light` is unchanged because the Warnings card is below its 1000 dp capture (verified by `verifyRoborazziDebug`). |
| The Players card is drawn in the Preview branch only, after the facts and before the categories; a switch row is a `StardewSwitch` (as a category), a text row one merged TalkBack stop of at least 44 dp; tags `saveImport.players` and `saveImport.player.<id>` (`host` for the host). | iOS `SaveImportViews.swift:59-61`, 106-133 (no Players card on up to date); `StardewToggleRow`, `minHeight: SaveImportMetric.target`, `saveImport.player.<id>`. |
| "Off the main thread" is proven by a fish table that records the thread of every read of its values (each diff reads it once) and by the co-op player read's thread. | iOS's test checks only the parse's thread; a farmhand diff moved to the main thread would still pass that check (mutation 5). |
| `SaveImportCoopTest` runs under Robolectric with `RoomTestDb` (A15). Its app-wiring case drives the model on the bed's main thread over a scope it cancels and joins (`cancelAndJoin`) before Room is torn down. | The end-to-end case goes through `saveImportDependencies` over Room (ASV-486's note). |
| `SaveImportModel`'s KDoc now says the model lives in `SaveImportModelHolder`'s `viewModelScope`. | ASV-486's note: the old text said `rememberCoroutineScope`. |

## Close-out

- **Files:** `app/src/main/java/com/pickledgames/stardewvalleyguide/saveimport/SaveImportModel.kt` (`knownPlayers`, the farmhand diffs, `turnedOffPlayers`, `isPlayerOn`, `setPlayer`, `selectedFarmhands`, `canApply`, the writes, `appliedLines`), `SaveImportPreview.kt` (`players`, `Player`, `PLAYERS_TITLE`, `HOST_ID`, `player`, `skippedWarnings`, `playersSummary`), `ui/saveimport/SaveImportScreen.kt` (the Players card, `SaveImportTags.PLAYERS` / `player(id)`), `ui/saveimport/SaveImportRoutes.kt` (out of ticket, recorded); tests: new `app/src/test/java/com/pickledgames/stardewvalleyguide/saveimport/SaveImportCoopTest.kt` (14 cases), `SaveImportTestBed.kt` (out of ticket, recorded), `ui/saveimport/SaveImportScreenTest.kt` (`theRenderedPlayersCardHasOneSwitchPerFarmhandThatWrites`), `ui/saveimport/SaveImportScreenshotTest.kt` (`coop_light`); new golden `app/src/test/screenshots/save_import_coop_light.png`; this ticket. No other file changed.
- **Tests beyond the ports:** `aRemovedPlayerIsListedButNeverWritten`; `aNewPickTurnsEveryFarmhandOnAgain`; `theFarmhandsIgnoreTheCategorySwitchesAndAMatchedCoopSaveIsUpToDate`; `thePlayersSummaryCountsNewAndUpdated` (with the duplicate-id and single over-limit lines); `aCoopReimportAfterCreatingANewFarmMatchesTheNewFarmsPlayers` (the app's `saveImportDependencies`, the real reader over `coop16`, Room: both farmhands new against the first farm; Create → "Players: 2 new", a new current farm; the same save again → `Existing("Ben")`, `Existing("Ana")`, both "already up to date"); `theRenderedPlayersCardHasOneSwitchPerFarmhandThatWrites` (no card for a single-player save; host and up-to-date rows are text, Ana a switch, on; the card between the facts and the categories; the switch turns Ana off and on; Apply with her off writes no farmhand). `testTheRenderedPreviewComposesEveryPartAndItsControlsAct` and `theButtonsFollowThePhase` pass unchanged.
- **Mutation proofs (10):** `app/build/mut/run.sh` applied each mutation alone, ran `SaveImportCoopTest` and `SaveImportScreenTest`, restored the file from a pristine copy and checked it with `cmp` (identical each time); after the runs, the three source files matched their `shasum` from before. Every mutation failed:
  1. `knownPlayers` left out of the routes `.copy(…)`: `aCoopReimportAfterCreatingANewFarmMatchesTheNewFarmsPlayers`.
  2. A turned-off farmhand written (`selectedFarmhands` ignores the switch): `testATurnedOffFarmhandIsNotWritten`, `testAFarmhandAloneMakesThePreviewApplicable`, `theRenderedPlayersCardHasOneSwitchPerFarmhandThatWrites`.
  3. A removed player given a switch: `testARemovedPlayerRowSaysSoAndHasNoSwitch`, `aRemovedPlayerIsListedButNeverWritten`.
  4. A farmhand alone not applicable (`canApply` without farmhands): `testAFarmhandAloneMakesThePreviewApplicable`, `theFarmhandsIgnoreTheCategorySwitchesAndAMatchedCoopSaveIsUpToDate`.
  5. The farmhand diffs on the main thread (`withContext` of the model scope's dispatcher): `testFarmhandDiffsAreMadeOffTheMainActor`. The first run of this mutation did not compile (`CoroutineDispatcher` key needs opt-in); re-run with the `ContinuationInterceptor` key, it failed the test.
  6. A single-player save reads co-op players (`knownPlayers` asked with no ids): `testASinglePlayerSaveReadsNoCoopPlayers`.
  7. `playersSummary` missing from the applied lines: `testApplyHandsTheFarmhandsLeftOnToTheSameWrite`, `testATurnedOffFarmhandIsNotWritten`, `theFarmhandsIgnore…`, `aCoopReimport…`.
  8. `turnedOffPlayers` kept across a new pick: `aNewPickTurnsEveryFarmhandOnAgain`.
  9. Up to date ignoring the farmhands: `testAFarmhandAloneMakesThePreviewApplicable`, `theFarmhandsIgnore…`.
  10. Skipped-farmhand warnings missing: `testACoopSavePreviewListsThreePlayers`.
- **Divergence from iOS:** the co-op players are read off the main thread (iOS: on the main actor after the parse); `make`'s `farmhands` and the `players` field come last. Both in Decisions. Words are iOS's.
- **For the sprint close:** this is sprint 6b's last ticket. The ticket's iOS cite `SaveImportPreview.swift:286-299` should read `252-265` (ASV-482's note, used here). The pc16 preview now carries "The farmhand Decoy has no player id in this save, so they aren't imported." as iOS does (below the golden's fold). ASV-486's BACKLOG items (plain pop on a double tap; the help's iPhone words) are still open.
