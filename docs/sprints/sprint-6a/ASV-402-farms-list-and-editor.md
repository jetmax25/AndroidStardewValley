# ASV-402: Build the Farms list and the farm editor, and pop the other tabs to their roots on a farm switch (BACKLOG 11.1.2)

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-400, ASV-401 |

**Parity row:** `docs/parity/MATRIX.md` → Farms list, farm settings
**Backlog:** `docs/sprints/BACKLOG.md` 11.1.2 (deleted from the backlog by the sprint-6 plan).
**iOS reference (at `034ccf35`):** `Packages/FarmCreationFeature/Sources/FarmCreationFeature/FarmCreationListViewController.swift:29` (title "Farms"), `:54-56` ("Add New Farm", plank "Your Farms", "Current"), `:70-73` (`typeLine`: "<Type> Farm" / "<Type> Farm · Current"), `:87-100` (the footer button opens the editor), `:106-114` (tapping the current farm opens its editor; another farm opens the action sheet), `:116-129` (delete only where `canDelete`, no confirmation; deleting the current farm reports a switch), `:133-144` (sheet titled with the farm's display name: "Switch to This Farm", "Edit Farm", "Cancel"), `:146-149` (`switchFarm` reports once); `FarmCreatorViewController.swift:37-45` ("New Farm" / "Edit Farm", "Cancel", "Submit"), `:57-66` ("Farm Name", "Farm Type", placeholder "Farm name"), `:115-116` ("Farm type: <X>" menu), `:125-138` (create or update, then back; never a switch); `Farm.swift:7-55` (type names: "Forest" for the stored `forrest`, "Four Corners", else the raw value capitalised); `AppShellCoordinator.swift:2006-2033` (builders), `:2039-2046` (`popOtherTabsToRoot`), `:2983-2986` (`farmDidSwitch`); tests `FarmCreationFeatureTests/FarmCreationFeatureTests.swift`.

## Scope

- New `…/farm/FarmsListModel.kt`: rows from `FarmStore.farms()` + `currentFarm()` (display name, type line, current mark, can-delete); `switchTo(id)`, `delete(id)`, `save(id?, name, type)` through ASV-401's API, each a `launchEdit` write (A13).
- New `…/ui/farm/FarmsScreen.kt`: bar "Farms"; plank "Your Farms"; one centred row per farm (title = display name, subtitle = type line), the current one selected; "Add New Farm" under the list; tap current → editor; tap another → a sheet titled with its name: "Switch to This Farm" / "Edit Farm" / "Cancel"; delete by swipe or long-press action, only where `canDelete`, no confirmation (README decision 7).
- New `…/ui/farm/FarmEditorScreen.kt`: "New Farm" / "Edit Farm"; "Farm Name" field (placeholder "Farm name"); "Farm Type" menu button "Farm type: <X>" over every `FarmType` (Beach, Meadowlands and Four Corners included); "Cancel" / "Submit"; Submit saves and goes back; no name validation (blank shows "Unnamed Farm").
- `…/ui/farm/FarmRoutes.kt` (ASV-400's): `farms` and `farms/edit/{farmId}` render these.
- `…/ui/shell/StardewShell.kt` (11.1.2, after ASV-400): when the current farm **id** changes (`currentFarm().map { it?.id }.distinctUntilChanged()`), every tab except the selected one pops to its root (iOS `popOtherTabsToRoot`, 2039-2046), so Schedule cannot restore farm A's filters over farm B (`ScheduleScreen.kt` keys only on the villager). A day change or rename pops nothing.

## Out of scope

- Farm Settings (ASV-403). The old Edit Farms screens (D11: unchanged). A Pro gate on adding farms (README decision 7: none).

**Files:** `…/ui/farm/FarmRoutes.kt`, new `…/ui/farm/{FarmsScreen,FarmEditorScreen}.kt`, new `…/farm/FarmsListModel.kt`, `…/ui/shell/StardewShell.kt`; tests new `test/…/farm/FarmsListModelTest.kt`, `test/…/ui/farm/{FarmsScreenTest,FarmsScreenshotTest}.kt`, `test/…/ui/shell/FarmSwitchPopTest.kt`; goldens `farms_list_{light,dark}`, `farm_editor_light`. About 550 lines.

## Acceptance criteria

- [x] `FarmsListModelTest` ports by name: `testViewModelCreateAddsFarm`, `testBeachMeadowlandsAndFourCornersAreSelectable`, `testATypeShowsItsNameAndSavesItsStoredString`, `testAnEditSubmitsTheChange`, `testSwitchReportsTheNewFarmToTheHost`, `testSwitchToTheCurrentFarmDoesNotStep`, `testDeletingTheCurrentFarmRepaintsAndReportsTheSwitch`, `testDeletingAnotherFarmReportsNoSwitch`, `testSavingAFarmReportsNoSwitch`.
- [x] `FarmsScreenTest` (`RoomTestDb`): `testTheAddNewFarmButtonIsUnderTheListAndOpensTheCreator`, `testTappingTheCurrentFarmOpensItsEditor`, `testTappingAnotherFarmOffersTheSwitch` (Switch → the hub's Farm Settings subtitle reads the new farm), `testChoosingAFarmTypeRelabelsTheButtonAndIsWhatSaves`; the primary farm offers no delete.
- [x] `FarmSwitchPopTest`: with Villagers → Abigail → Schedule open, switching farm on the Farm tab leaves the Villagers tab at its root (`ShellNavigator.currentRoute()` after reselecting it) and the Farm tab's stack unchanged; advancing the day pops nothing. Fails on the old shell.
- [x] Goldens `farms_list_light`, `farms_list_dark`, `farm_editor_light` (tie-free sprite sizes).
- [x] Validate command green (`testDebugUnitTest verifyRoborazziDebug lintDebug`: BUILD SUCCESSFUL, after merging master with ASV-405; CI runs the rest).

## Decisions taken by agents

| Decision | Why |
|---|---|
| The pop keys on the farm id, not the farm value. | LANES rule 3: a day change must not reset other tabs. |
| List order: iOS's, by name (binary), then by id (`FarmsListModel.ORDER`). | Orchestrator decision; `SDFarmService.swift:284-289` sorts `($0.name, $0.key) <`. |
| Delete hand-over left as `FarmStore.deleteFarm` does it (to the primary farm); iOS hands over to the first farm by name. Not fixed here. | Orchestrator decision: `FarmStore.kt` is ASV-405's file now; recorded as a follow-up in the PR body. The model test names its farms so both rules agree. |
| Group holder: the Farms list and the editor share one `FarmsListModel` in a `farmsGroup` nested graph's entry (`rememberFarmsModel`, A14); its current mark follows `FarmStore.currentFarmId()` (`currentFarm().map { it?.id }.distinctUntilChanged()`). | Orchestrator decision (A14, LANES rule 3). |
| The pop happens when a left-behind tab is next selected: the shell marks every tab but the selected one when the current farm id changes, and on its next selection restores its saved stack and pops it to its root before a frame draws. | A tab not shown is not composed, so the result is the same as iOS's immediate pop; Navigation has no public way to clear the start tab's saved stack without popping the selected tab (`clearBackStack` pops down to the start tab's graph). |
| The shell's farm-id watch starts with the first destination that reads the shell environment through a dependencies provider. | The hub goldens draw the shell without a `ShellEnvironment` (`ShellScreenshotTest`), and `ShellActivity.kt` is ASV-405's file; every screen that can switch farms is such a destination. |
| Delete: a swipe toward the leading edge or a long press shows a trailing "Delete" on a deletable row; it is also the row's TalkBack action; no confirmation. | Ticket Scope ("swipe or long-press action"); iOS's swipe action. |
| The editor's type menu is `StardewMenuButton` (the fill button look), not iOS's row-glass leading-aligned button. | The existing design-system menu button; layout polish is later work. |
| An editor id that names no farm shows empty fields and its Submit writes nothing. | `SprintSixRoutesTest` pushes `farms/edit/3`; `updateFarm` of a missing row changes nothing. |

## Close-out

- **Model** (`farm/FarmsListModel.kt`): rows from `FarmStore.farms()` in iOS's name order, the current mark from the new `FarmStore.currentFarmId()` extension (`currentFarm().map { it?.id }.distinctUntilChanged()`, in this file because `FarmStore.kt` is ASV-405's), `canDelete` from `FarmStore.canDelete`; `switchTo`, `delete`, `save` each a `launchEdit` write. `FarmType.displayName` is the stored string (Android stores "Forest", "Four Corners").
- **Screens**: `ui/farm/FarmsScreen.kt` (bar, plank, centred two-line rows, Add New Farm, the other farm's sheet, swipe / long-press / TalkBack Delete) and `ui/farm/FarmEditorScreen.kt` (card, name field, type menu, Cancel / Submit). `FarmRoutes.kt` puts both in a `farmsGroup` nested graph on every tab, one model in the group entry.
- **Shell**: `StardewShell.kt` watches `currentFarmId()` (started by the first destination that reads the environment) and marks every other tab; a marked tab is restored and popped to its root on its next selection.
- **Evidence**: `FarmsListModelTest` (10 tests), `FarmsScreenTest` (5), `FarmSwitchPopTest` (2) and `SprintSixRoutesTest` pass. With the pop line removed from `StardewShell.kt`, `FarmSwitchPopTest.aSwitchOnTheFarmTab_sendsTheOtherTabsToTheirRoots` fails: `expected:<tab/Villagers/[root]> but was:<tab/Villagers/[villager/Abigail/schedule]>`.
- **Goldens**: `farms_list_light`, `farms_list_dark`, `farm_editor_light`, no threshold; they draw no sprite (backdrop and plank sign only, as the exact `quests_*` goldens at the same density).
- **Follow-up** (not done, `FarmStore.kt` is ASV-405's): `FarmStore.deleteFarm` hands the selection to the primary farm; iOS hands it to the first farm by name.
