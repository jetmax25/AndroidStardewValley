# ASV-664: Translate Farm settings, Crops, Machines, Animals, Buildings and Notes

| Status | Layer | Depends on |
|--------|-------|------------|
| done | ui | ASV-660; every Sprint 8 ticket merged |

**Parity row:** `docs/parity/MATRIX.md` → 6 languages
**iOS reference (at `034ccf35`):** catalogs `FarmCreationFeature`, `FarmStorage`, `CropsFeature`, `ArtisanFeature`, `AnimalsFeature`, `BuildingsFeature`, `NotesFeature`

## Scope

Migrate every visible and spoken string of these packages to `tr` / `trc` / `trn`, following ASV-660 "Rules every migration ticket follows" (English bytes unchanged; iOS key where iOS has the string; identity never translated; getters, not `const` or cached `val`; `trn` for counts). About 358 candidate literals at `d7b15b33` (upper bound; some are ids). Group name: `farm`.

Screens and surfaces: farms list, farm editor and settings (farm types, content packs, co-op), crops, plantings, fruit trees, harvest calculator, machines and chains, animals and chores, buildings and upgrade planner, notes and to-dos.

- Farm type names the new screens draw go through `tr` with the stored enum name unchanged.
- Text of user-made notes and to-dos is never translated; a to-do created from a page stores what was drawn, as iOS.

**Files** (all under `app/src/main/java/com/pickledgames/stardewvalleyguide/`; the lane owns every file of these packages, including ones Sprint 8 added; listed are those with strings at `d7b15b33`): `animals/{AnimalChoresModel,AnimalRows,AnimalsBook,AnimalsText,RosterEntry}.kt`, `buildings/{BuildingsCatalog,BuildingsListModel,BuildingsTables,BuildingsText,UpgradePageModel,UpgradePlanner,UpgradePlannerModel}.kt`, `crops/{CropsListModel,CropsRows,CropsText,PlantingsModel}.kt`, `farm/{CommunityCenterSlots,CoopPlayers,CoopRoster,FarmDate,FarmSettingsModel,FarmStore,FarmsListModel,PlayerRecord}.kt`, `farmcalc/{MachineRecipeRows,ProfitCalculator}.kt`, `machines/{ArtisanText,ChainCalculatorModel,MachineRows}.kt`, `notes/{NotesText,TodoLink,TodosListModel,TrackerDomainIndex}.kt`, `ui/animals/AnimalsRoutes.kt`, `ui/buildings/BuildingsRoutes.kt`, `ui/crops/{CropPageScreen,CropsScreen,FruitTreePageScreen,PlantingsScreen}.kt`, `ui/farm/{FarmRoutes,FarmSettingsScreen}.kt`, `ui/machines/{MachinesRootScreen,MachinesRoutes}.kt`, `ui/notes/NotesRoutes.kt`. New: `app/src/main/assets/i18n/android/farm.json`, `app/src/test/resources/i18n/{migrated,allow}/farm.txt`, `app/src/test/java/com/pickledgames/stardewvalleyguide/l10n/FarmL10nTest.kt`. Existing tests: compile fixes only.

Packages owned (all files, listed in `i18n/migrated`): `farm` (not `FarmDisplayName.kt`: ASV-660), `ui/farm`, `farmcalc`, `enums`, `crops`, `ui/crops`, `machines`, `ui/machines`, `animals`, `ui/animals`, `buildings`, `ui/buildings`, `notes`, `ui/notes`.

## Out of scope

- Packages owned by the other migration tickets (ASV-661 to 668); layout changes (ASV-673); multi-column lists (ASV-672).

## Acceptance criteria

- [x] `i18n/migrated/farm.txt` lists every package above and `L10nSourceTest` passes (it fails if one string is left unwrapped or untranslated).
- [x] `FarmL10nTest` sweeps every screen named above in pseudo and `de`: green, and it fails when one `tr(` in a drawn string is removed (close-out shows the run).
- [x] The same test has the `de` plural/positional case and the same-rows-as-English write case.
- [x] Test: a farm saved in `ja` stores the same farm type, season and date values as in English.
- [x] `git diff` shows no golden change and no changed test assertion; `verifyRoborazziDebug` green.
- [x] Validate command green (`.claude/sprint-config.json`): CI `build` passed on the final head `9e2aecdf` of #414 (run 51580321400).

## Decisions taken by agents

| Decision | Why |
|---|---|
| This package set is one lane | Files are disjoint from every other migration ticket, so up to 5 run at once. |
| The farm row's type line ("Standard Farm") stays English, as iOS (`FarmCreationListViewController.swift:71`) | `%@ Farm` doubles the word in Japanese (ビーチの牧場牧場). |
| `Day`, `Year`, `Planted` are new overlay words; `Hilltop` carries iOS's `Hill-top` values (`i18n/android/farm.json`, `needs_review`) | iOS has no `Day`, `Year` or `Planted` key. It has `Hill-top`, so the import preview and the farm screens use one name; the English stays "Hilltop". |
| Text iOS leaves English stays English (`i18n/allow/farm.txt`, iOS `file:line`), season names included: crop screens, harvest calculator, Farm Settings' season menu, Clint's ready date. Notes translate them, as iOS. | ASV-660 rule 6. |
| A crop page's one-season icon takes `Season.displayName` (the art name), no longer `CropsText.seasonTitle` | An art name is an identity, not a title. |
| `remember`s holding menu layouts or figure lines are keyed on the configuration | ASV-660 rule 4. |

## Close-out

**Added:** `FarmL10nTest` (17 tests): eight sweeps (farms; farm settings and co-op; crops, plantings and fruit tree; the harvest calculator; machines and chains; animals; buildings and planner; notes and to-dos), `de` counts, a farm saved in `ja`, a to-do written in `de`, a farm made in German read in English, a player added unnamed in German, the type line, `Hilltop`, English season names, the season art name. The sweeps include the roster error alert, the duplicate-player warning, the "Added …" line and the no-match states.

**Each test seen failing** (behaviour removed, then restored):

| Removed | Test that failed |
|---|---|
| `tr(` of "Submit" | `farmsListSheetAndEditor` (`not translated (left over: [Submit])`) |
| `tr(` of "Year" (Farm Settings) | `farmSettingsWithPacksMenusAndCoop` |
| `tr(` of "%@ gold a day" | `cropsListPagesCalculatorAndPlantings` |
| `trn(` of the recipe count | `machinesListPageAndChainCalculator` |
| `tr(` of "Mark all petted" | `animalChoresRosterEditorAndPages` |
| `tr(` of "Clint's Blacksmith" | `buildingsUpgradePagesAndPlanner` |
| `tr(` of "Add note" | `todosNotesAndEditors` |
| `tr(` of "Day %@" (notes) | `germanCountsAndPlacedArguments` |
| `FarmsListModel.save` stores the translated default name | `aFarmSavedInJapaneseStoresWhatEnglishStores`, `aFarmMadeInGermanReadsInEnglishAfterSwitching` |
| `addPlayer` stores the translated default name | `aPlayerAddedUnnamedInGermanIsStoredBlankAndReadsInEnglishAfterSwitching` |
| The editor stores a translated word in the to-do's title | `aToDoWrittenInGermanStoresTheRowEnglishStores` |

Review round:

| Removed | Test that failed |
|---|---|
| `typeLine` translated again | `theFarmTypeLineIsEnglishForEveryTypeAsIos` |
| `Hilltop` German back to "Hügel" | `hilltopIsNamedAsIosNamesHillTopInEveryLanguage` (removed by ASV-674: the name is English everywhere) |
| `seasonTitle` translated | `seasonNamesAreEnglishWhereIosLeavesThem`, `germanCountsAndPlacedArguments` |
| Clint's `dateText` season translated | `seasonNamesAreEnglishWhereIosLeavesThem` |
| Farm Settings' season menu translated | `seasonNamesAreEnglishWhereIosLeavesThem`, `aFarmSavedInJapaneseStoresWhatEnglishStores` |
| `seasonIcon` translated | `aOneSeasonCropsIconIsTheEnglishArtNameInGerman` |
| "Added …" not translated | `harvestCalculatorAndItsMenus` |
| Duplicate warning not translated | `farmSettingsWithPacksMenusAndCoop` |
| "The host can't be removed." not translated | `farmSettingsWithPacksMenusAndCoop` |

**Allowed words that are also translated text** sit in sweep-only files (no `migrated/` partner), named only by the sweeps that need them: `allow/farm-seasons.txt`, `farm-typelines.txt`, `farm-keg.txt`. None of the plain entries in `allow/farm.txt` is translated screen text in these packages (each was looked up as a `tr` / `trc` literal); `${} Farm` there is a source-scan shape only, and `farmDisplayName`'s "%@ Farm" stays guarded by the sweeps.

| Removed | Test that failed |
|---|---|
| `tr(` of the "Keg" processing title | `germanCountsAndPlacedArguments` (the calculator's sweep excuses the machine named Keg) |
| `tr(` of "Spring" (Notes) | `todosNotesAndEditors` (after adding the dated to-do's editor: no Notes sweep had drawn a season before) |
| `tr(` of "%@ Farm" (`farmDisplayName`) | all eight sweeps |

No test covers the configuration keys (the sweep draws each pass from scratch).

**Commands (on the branch head):**
- `testDebugUnitTest -Proborazzi.test.verify=true` over the owned packages, `l10n` and the neighbours that read them: `BUILD SUCCESSFUL`, 1995 tests, 0 failed (goldens unchanged).
- `assembleDebug lintDebug`: `BUILD SUCCESSFUL`.
- `check_reference_data.py`, `check_item_images.py`, `sync_ios_content.py --check`, `build_v4_id_map.py --check`, `sync_ios_strings.py --check`: all exit 0.

**Left:** the full validate command was not run locally (CI runs it). German layout was not checked by eye (ASV-673). Nothing else.
