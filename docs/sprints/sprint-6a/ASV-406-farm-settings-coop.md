# ASV-406: Add the Co-op section to Farm Settings

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-403, ASV-405 |

**Parity row:** `docs/parity/MATRIX.md` → Co-op players, per-player/shared progress
**iOS reference (at `034ccf35`):** `Packages/FarmCreationFeature/Sources/FarmCreationFeature/FarmSettingsView.swift:16` ("Co-op"), `:23-29` (role caption "Host" — none for an unnamed host — or "Farmhand"), `:137-231` (rows; duplicate-name warning row; "Add Player" disabled at 8; add alert "Name", "Add" / "Cancel" with the message that a player added here is not matched to a save import; row tap → dialog "Rename", "Remove <name>" (not for the host), "Cancel", message "The host can be renamed, not removed." / "Removing deletes this player's progress on this farm. It can't be undone."; rename alert "Save" / "Cancel"; error alert "Couldn't change the players"); `FarmSettingsViewModel.swift:84-145` (`duplicateWarning` 92-99, writes 101-116, re-read and the count rule 129-136, error messages 138-145); `AppShellCoordinator.swift:2031` (the section always shows in the app); tests `FarmCreationFeatureTests/FarmSettingsCoopTests.swift`.

## Scope

- `…/farm/FarmSettingsModel.kt` (ASV-403's): roster rows from `CoopPlayers.players`, `canAdd`, `duplicateWarning`, `addPlayer` / `renamePlayer` / `removePlayer` through ASV-405 (each `launchEdit`, A13), the error message per `WriteError`; `farmRows` hides Players while the roster has more than one player.
- `…/ui/farm/FarmSettingsScreen.kt`: plank "Co-op" under Content Packs with the rows, captions, warning row, "Add Player" and the iOS alerts and dialog as Compose dialogs (no confirmation beyond iOS's dialog).
- Roster writes never write a progress completion flag (no check-off).

## Out of scope

- The switcher (ASV-407). Save-import farmhands (6b ASV-480): the "not matched to a save import" text only.

**Files:** `…/farm/FarmSettingsModel.kt`, `…/ui/farm/FarmSettingsScreen.kt`; tests `test/…/farm/FarmSettingsModelTest.kt`, `test/…/ui/farm/{FarmSettingsScreenTest,FarmSettingsScreenshotTest}.kt`; golden new `farm_settings_coop_light`. About 400 lines.

## Acceptance criteria

- [x] `FarmSettingsModelTest` ports `FarmSettingsCoopTests` by name: `testTheHostCaptionFollowsABlankNameNotTheWordHost`, `testAddingAThirdPlayerWritesThreeAndHidesTheStepper`, `testRemovingBackToOnePlayerShowsTheStepperAtOne`, `testASinglePlayerFarmsSettingsAreUnchanged`, `testAddStopsAtTheGamesLimitAndALargerImportReadsEight`, `testRenameKeepsTheCountAndTheHostCannotBeRemoved`, `testReloadAppliesTheRuleToPlayersAddedElsewhere`, `testAHandAddedPlayerNamedLikeAnImportedOneIsWarnedAbout`.
- [x] `FarmSettingsScreenTest`: Add Player `Sam` → a "Sam" row captioned "Farmhand" and no Players stepper; the host's dialog has no Remove; Remove Sam → back to one row and the stepper at 1.
- [x] Golden `farm_settings_coop_light` (host + one farmhand); `farm_settings_{light,dark}` re-recorded once (the Co-op plank shows on every farm, host row and "Add Player", as the app at `:2031`), no other golden changes.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The model takes `CoopPlayers?` (null = no Co-op section, iOS `coop: nil`); the page passes the shell's `ShellEnvironment.coop`, or makes its own over the same store and the app's preferences when the host has none (a test shell) | iOS shows the section on every farm in the app (`AppShellCoordinator.swift:2031`); roster writes share `CoopPlayers.lockFor` either way. `FarmNavGraph.kt` (lane R) is not touched. |
| The 8-player limit of "Add Player" is checked on a roster read inside a new process-wide per-farm lock, `FarmSettingsModel.addLockFor`, held across `CoopPlayers.addPlayer` (whose own lock is not re-entrant and checks only the 64-row cap) | LANES rule 2: two adds at 7 from two tabs stopped at 9 without it. `twoAddsAtSevenPlayersOnTwoThreads_stopAtEight` fails without the lock (`expected:<8> but was:<9>`). Lock order: add lock, then the roster lock; `CoopPlayers` never takes the add lock. |
| iOS `reload()`'s count rule is `FarmSettingsModel.reload()`, run by the page on appear and on a farm switch (`LaunchedEffect` on the farm id). It decides inside `FarmStore.updateContext` from `ctx` and the roster rows read on the transaction's connection (`rowsNow`), and writes nothing when the count is already right | LANES rule 13. Roster writes through `CoopPlayers` already store the count; this covers rows written straight (a save import or another device), as `testReloadAppliesTheRuleToPlayersAddedElsewhere` does. No lock of its own: the decision is inside the farm-row transaction (ASV-401's `FarmContextWriteTest`). |
| The roster in `state` is tagged with the farm it was read for; the state is null (bar only) until the roster of the current farm is read | A farm switch never draws the previous farm's players for a frame (LANES rule 3: keyed on the farm id with `distinctUntilChanged`). |
| The dialogs are full-window Compose `Dialog`s with the screen's own card (the Kill goals "Set kills" prompt's pattern, ASV-445), not Material `AlertDialog` | Material's text field never let Robolectric idle (ASV-303); matches the design system's other alert. The row dialog stacks its buttons as iOS's action sheet; no confirmation beyond it. |
| ASV-403 review follow-up 1: Farm Settings' three menu rows (Season, Farm Type, Route) are the design system's `StardewMenuButton` with `StardewMenuOption(isChosen)`, titled "<Title>: <value>" as the farm editor's farm-type button; the private `SettingsMenuRow` drop-down without a chosen mark is gone | The drop-down now checks the chosen entry (iOS's menu `Picker`). The rows' TalkBack name becomes "Route: Joja" (state "Joja"); `routeJoja_thenCommunityCenterShowsTheJojaList` matches the new name. Goldens changed: `farm_settings_light`, `farm_settings_dark`, `farm_settings_packs_light`. |
| ASV-403 review follow-up 2: the bar's farm line ("Home Farm" under "Farm Settings") is kept; iOS Farm Settings has none (`FarmCreationFeature.swift:54-62`) | A deliberate difference: ASV-403's ticket asks for the bar "Farm Settings" + farm line (iOS `makeFarmSettingsScreen`), as the sprint-6 pages carry the shell's farm line (ASV-411 to 413); ASV-406 does not ask to remove it. |
| `FarmSettingsModelTest` builds its own A15 teardown for `writesDb` instead of using `RoomTestDb` | The count tests need a query callback on every statement (to count `UPDATE Farm` and to gate reads), and the race tests need Room on two or more threads. `RoomTestDb` has no callback and runs Room on one thread, which would queue the second writer behind the first (LANES rule 2). So `writesDb` repeats the rule's teardown: its own Room pool, tasks handed after shutdown dropped, and the scope cancelled, the looper idled and every pool drained before close. |
| `farm_settings_packs_light` changes too (the ticket names only light and dark) | The Co-op plank shows on every farm, and the menu-row switch above changes all three ASV-403 goldens. |

## Close-out

- Model: `FarmSettingsState.players` (the roster, host first) replaces ASV-403's `players: Int`; `showsCoop`, `canAddPlayer`, `duplicateWarning`; `FarmSettingsModel.addPlayer` / `renamePlayer` / `removePlayer` (each `launchEdit` through `CoopPlayers`), `reload()`, `rosterError` / `dismissRosterError()`, `message(WriteError)`; iOS's strings verbatim.
- Screen: the "Co-op" plank after Content Packs (player rows with "Host" / "Farmhand" captions, the warning row, "Add Player" off at 8) and the four dialogs; the menu rows on `StardewMenuButton`.
- Tests: `FarmSettingsModelTest` 22 (the 8 iOS `FarmSettingsCoopTests` by name, a no-check-off test, the add-limit race, two reload races); `FarmSettingsScreenTest` 7; `FarmSettingsScreenshotTest` 4. The add race fails without the add lock (`expected:<8> but was:<9>`).
- Review round 1:
  - `aReloadCountRacingADayStep_keepsBoth` pins `reload()` deciding inside the transaction. With the write changed to the pre-read context, `updateContext(id) { farm.context.copy(playerCount = …) }`, it fails with `the day step expected:<2> but was:<1>`.
  - A15: `writesDb` now runs Room on a two-thread pool the test owns, and drops anything handed to it after teardown. `@After` cancels the scope, idles the main looper, then shuts down every pool and waits for it before closing the database.
  - Any other roster-write failure now shows iOS's "That change couldn't be saved." instead of crashing.
  - A tap outside the Add Player, Rename or error alert no longer closes it, as iOS alerts do. The row's dialog still closes on an outside tap, as iOS's confirmation dialog does.
- Review round 2:
  - `aReloadCountsTheRosterItsTransactionReads` pins the roster half of `reload()`. The reload is held after its check, where it hands its farm-row write to its store's thread (outside any transaction, holding no connection), and a third farmhand is added meanwhile; the test expects a count of 4. Holding at `BEGIN … TRANSACTION` did not work: Room 2.8.5 reports `BEGIN` to the query callback only after the transaction has taken the connection, so the add waited for the reload and the test read 3 with and without the fix. With the reviewer's change, `playerCount(players, …)` in the transaction (the roster the check read), it fails with `the roster the transaction read expected:<4> but was:<3>`.
  - A failure of `rosterEdit`'s current-farm read now shows the message too: the read moved inside the `try`.
- Goldens: new `farm_settings_coop_light`; re-recorded `farm_settings_light`, `farm_settings_dark`, `farm_settings_packs_light`.
