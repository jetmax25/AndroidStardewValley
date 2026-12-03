# ASV-406: Add the Co-op section to Farm Settings

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-403, ASV-405 |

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

- [ ] `FarmSettingsModelTest` ports `FarmSettingsCoopTests` by name: `testTheHostCaptionFollowsABlankNameNotTheWordHost`, `testAddingAThirdPlayerWritesThreeAndHidesTheStepper`, `testRemovingBackToOnePlayerShowsTheStepperAtOne`, `testASinglePlayerFarmsSettingsAreUnchanged`, `testAddStopsAtTheGamesLimitAndALargerImportReadsEight`, `testRenameKeepsTheCountAndTheHostCannotBeRemoved`, `testReloadAppliesTheRuleToPlayersAddedElsewhere`, `testAHandAddedPlayerNamedLikeAnImportedOneIsWarnedAbout`.
- [ ] `FarmSettingsScreenTest`: Add Player `Sam` → a "Sam" row captioned "Farmhand" and no Players stepper; the host's dialog has no Remove; Remove Sam → back to one row and the stepper at 1.
- [ ] Golden `farm_settings_coop_light` (host + one farmhand); `farm_settings_{light,dark}` re-recorded once (the Co-op plank shows on every farm, host row and "Add Player", as the app at `:2031`), no other golden changes.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
