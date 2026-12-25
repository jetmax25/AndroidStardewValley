# ASV-702: Test what the parity audit found untested

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | test | ASV-699 (its Close-out lists the rows) |

**Parity row:** `docs/parity/MATRIX.md` → rows ASV-699 marks without a test, or partly tested (BACKLOG 19.5)
**iOS reference (at `034ccf35`):** `Packages/FarmCreationFeature/Sources/FarmCreationFeature/{FarmSettingsView,FarmSettingsViewModel}.swift`; `Packages/{ExtrasFeature,PerfectionFeature,QuestsFeature,SecretNotesFeature,CraftingFeature}` view models; `Packages/NotesFeature/Sources/NotesFeature/NotesEditorModels.swift`; `Packages/GiftsFeature/Sources/GiftsFeature/GiftsViewModel.swift`; `Packages/CoreUI/Sources/CoreUI/Patterns/List/Tracker/TrackerListState.swift`; `Packages/CaveGuideFeature/Sources/CaveGuideFeature/MinesViewModel.swift`

## Scope

Tests that tap the real screen and check what is stored, data-changing controls first:

- no test before: Farm Settings' farm type, Remixed Bundles and Ginger Island; the Cave Guide "Possible:" floor line;
- never tapped on screen: the boxes on the Quests, Shipping, Books and Raccoon lists, "Solved", "Learned"; the Farms sheet's Edit Farm and Cancel, Submit in farm edit mode, the to-do editor's Delete, co-op rename and the duplicate warning;
- model only: season, year and players controls; villager gift sort; shop stock sort; skill respec text; quest facts;
- partly pinned: map drag, Today's Bookseller, banner fade, two widget sizes, app icon.

A bug found on the way: a one or two line fix with its test; anything larger is reported, not fixed.

**Files:** tests only (`app/src/test/`), one new golden, this ticket.

## Out of scope
- Tab icons as drawn; co-op chrome with the real bars.
- The files PRs #439 and #441 change (their main code).

## Acceptance criteria
- [x] Every row of the scope has a test, or Close-out says why not.
- [x] Each new test is seen failing with its behaviour broken.
- [x] No existing test is weakened; no wait on wall-clock time is added.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents
| Decision | Why |
|---|---|
| Tests go into the screens' existing test classes | Reuses their hosts; none of those classes is changed by #439 or #441 |
| The "Possible:" line is pinned by a one-row golden, in a new class | The row clears its children's semantics, so no semantics query sees the drawn words |
| Today's Bookseller is pinned at the data source, over the bundled table | The drawn row is already tested; only the real calendar day was missing |

## Close-out

**Result:** 22 new tests, about 9.5 s of test time on a Mac Studio. No production code changed.

**Bugs:** none found. Compared with iOS `034ccf35` by reading: the Farm Settings controls and the co-op dialogs
(farmhands are ordered by id on both), the list and detail boxes, the to-do Delete, the two sorts, the floor line and
the icon art.

**Still without a test**
- Banner fade: the alpha is seen rising; its duration is not pinned.
- Map: the fling after a drag.
- Tab icons as drawn, and the co-op chrome with the real bars: not in this ticket's scope.

**Commands (local)**
- `verifyRoborazziDebug` over the 19 test classes touched: `BUILD SUCCESSFUL in 1m 42s`
- `assembleDebug lintDebug`: `BUILD SUCCESSFUL in 2m 33s`
- `tools/sync_ios_content.py --check`, `tools/build_v4_id_map.py --check`, `tools/sync_ios_strings.py --check`,
  `scripts/check_sprites.py`: all passed
- The full validate command was not run here; CI runs on the PR.

**Each new test seen failing**
| Test | Broken by |
|---|---|
| `FarmSettingsScreenTest.farmType_remixedBundles_andGingerIsland_saveWhatIsTapped` | farm type not written; Remixed switch sends the Island change; Island flag not written (three runs) |
| `FarmSettingsScreenTest.season_year_andPlayers_saveWhatIsTapped` | season not written; year step ignored; player step ignored (three runs) |
| `FarmSettingsScreenTest.renamingAPlayer_savesTheName_andADuplicateOfAnImportedOneIsWarned` | Rename writes nothing; warning not drawn |
| `FarmsScreenTest.theSheetsCancelAndEditFarm_andSubmitInTheEditor` | Cancel switches farm; Edit Farm switches instead of opening; Submit creates a new farm |
| `NotesScreenTest.theEditorsDeleteButton_removesThatToDoAndGoesBack` | Delete does nothing |
| `QuestsListScreenTest.aStoryQuestsBox_onTheList_ticksIt` | list box does nothing |
| `PerfectionListsScreenTest.parsnipsBox_onTheShippingList_marksItShipped` | list box does nothing |
| `BooksScreenTest.aBooksBox_onTheList_marksItRead_andUnread` | list box does nothing |
| `RaccoonScreenTest.request1sBox_onTheList_marksItDone_andRequest2GetsTheBox` | list box does nothing |
| `SecretNotesScreenTest.theSolvedBox_savesAndClearsTheSolvedFlag` | Solved does nothing |
| `CraftingDetailScreenTest.learned_togglesTheLearnedRowAlone` | Learned toggles Crafted |
| `VillagerDetailScreenTest.choosingAToZ_reordersTheGiftTiles_andIsSaved` | sort not passed to the tiles |
| `ShopsScreenTest.choosingAToZ_onAShopsStock_reordersTheRows` | tracker list ignores A to Z |
| `SkillsScreenTest.aSkillsPage_drawsTheStatueLine` | respec card not drawn |
| `QuestDetailScreenTest.anOrdersPage_drawsItsFacts` | only the first fact drawn |
| `SpecialFloorsLineScreenshotTest.aFloorThatCanTurnSpecial_drawsThePossibleLine` | the line always absent (`verifyRoborazziDebug`) |
| `MapScreenTest.aDragPansTheZoomedMapAndItsPins_andStopsAtTheEdge` | drag movement ignored |
| `FarmTodayDataSourceTest.spring11MayBringTheBookseller_andSpring10Not` | Bookseller entry dropped |
| `AdHostTest.anArrivingBannerFadesIn` | banner drawn at full alpha at once |
| `WidgetSizeTest.theBirthdaysWidget_isTwoByTwo_andDrawsItsNamesWholeAtThatSize` | target cell width 3; 100 dp pushes the words out |
| `WidgetSizeTest.thePerfectionWidget_isTwoByTwo_andDrawsItsPercentWholeAtThatSize` | target cell width 3; 100 dp pushes the words out |
| `LauncherTest.theShippedLauncherIcon_isDrawnAtEveryDensity` | the 192 px art replaced by the 48 px one |
