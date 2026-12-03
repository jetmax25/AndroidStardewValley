# ASV-402: Build the Farms list and the farm editor, and pop the other tabs to their roots on a farm switch (BACKLOG 11.1.2)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-400, ASV-401 |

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

- [ ] `FarmsListModelTest` ports by name: `testViewModelCreateAddsFarm`, `testBeachMeadowlandsAndFourCornersAreSelectable`, `testATypeShowsItsNameAndSavesItsStoredString`, `testAnEditSubmitsTheChange`, `testSwitchReportsTheNewFarmToTheHost`, `testSwitchToTheCurrentFarmDoesNotStep`, `testDeletingTheCurrentFarmRepaintsAndReportsTheSwitch`, `testDeletingAnotherFarmReportsNoSwitch`, `testSavingAFarmReportsNoSwitch`.
- [ ] `FarmsScreenTest` (`RoomTestDb`): `testTheAddNewFarmButtonIsUnderTheListAndOpensTheCreator`, `testTappingTheCurrentFarmOpensItsEditor`, `testTappingAnotherFarmOffersTheSwitch` (Switch → the hub's Farm Settings subtitle reads the new farm), `testChoosingAFarmTypeRelabelsTheButtonAndIsWhatSaves`; the primary farm offers no delete.
- [ ] `FarmSwitchPopTest`: with Villagers → Abigail → Schedule open, switching farm on the Farm tab leaves the Villagers tab at its root (`ShellNavigator.currentRoute()` after reselecting it) and the Farm tab's stack unchanged; advancing the day pops nothing. Fails on the old shell.
- [ ] Goldens `farms_list_light`, `farms_list_dark`, `farm_editor_light` (tie-free sprite sizes).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The pop keys on the farm id, not the farm value. | LANES rule 3: a day change must not reset other tabs. |

## Close-out

(Implementer fills.)
