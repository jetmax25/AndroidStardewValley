# ASV-702: Test what the parity audit found untested

| Status | Layer | Depends on |
|--------|-------|------------|
| done | test | ASV-699 (its Close-out lists the rows) |

**Parity row:** `docs/parity/MATRIX.md` → rows ASV-699 marks without a test, or partly tested (BACKLOG 19.5)
**iOS reference (at `034ccf35`):** `Packages/FarmCreationFeature/Sources/FarmCreationFeature/{FarmSettingsView,FarmSettingsViewModel}.swift`; `Packages/{ExtrasFeature,PerfectionFeature,QuestsFeature,SecretNotesFeature,CraftingFeature}` view models; `Packages/NotesFeature/Sources/NotesFeature/NotesEditorModels.swift`; `Packages/GiftsFeature/Sources/GiftsFeature/GiftsViewModel.swift`; `Packages/CoreUI/Sources/CoreUI/Patterns/List/Tracker/TrackerListState.swift`; `Packages/CaveGuideFeature/Sources/CaveGuideFeature/MinesViewModel.swift`

## Scope

Tests that check what is stored or drawn, data-changing controls first (most tap the screen; the Bookseller and icon tests touch none):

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
- [x] Validate command green (`.claude/sprint-config.json`), by CI on `cbe118c5`:
      [run 51789110977](https://github.com/jetmax25/AndroidStardewValley/actions/runs/51789110977), passed in 20m33s.

## Decisions taken by agents
| Decision | Why |
|---|---|
| Tests go into the screens' existing test classes | Reuses their hosts; none of those classes is changed by #439 or #441 |
| The "Possible:" line is pinned by a one-row golden, in a new class | The row clears its children's semantics, so no semantics query sees the drawn words |
| Today's Bookseller is pinned at the data source, over the bundled table | The drawn row is already tested; only the real calendar day was missing. This test touches no screen |
| The icon is pinned by the shipped files' SHA-256 | Size and colour checks passed with old or wrong art. This test reads files and the manifest, no screen |
| Quest facts and respec lines as drawn stay with the existing goldens | The card clears its children's semantics; `quest_detail_*` and `skill_page_*` already draw them |
| The Kill goals sort is in a new class | PR #439 changes `KillGoalsScreenTest` |

## Close-out

**Result:** 27 new tests (22, then 5 sort taps after review). No production code changed.

**Bugs:** none found. Compared with iOS `034ccf35` by reading: the Farm Settings controls and the co-op dialogs
(farmhands are ordered by id on both), the list and detail boxes, the to-do Delete, the sorts, the floor line and
the icon art.

**Still model only (no screen test taps the control and reads the result)**
- "Show all seasons" on the item page: the screenshot test taps it for a golden; what it lists is asserted on the
  model.
- The Mines gear card: its content is asserted on the model; a golden draws it.

The sorts for Community Center, Fishing, Cooking energy and health, Crafting and Kill goals were model only and are
now tapped on screen.

**Still without a test**
- Banner fade: the alpha is seen rising; its duration is not pinned.
- Map: the fling after a drag.
- Tab icons as drawn, and the co-op chrome with the real bars: not in this ticket's scope.

**Drawn lines of the two fact cards:** with `StardewFactCard` drawing none of its first line, the two spoken-label
tests stay green and `quest_detail_light`, `quest_detail_dark`, `quest_detail_active_light`, `skill_page_level10_light`
and `skill_page_four_cards_light` fail (`verifyRoborazziDebug`).

**Commands (local)**
- `verifyRoborazziDebug` over the touched test classes, after the review changes: `BUILD SUCCESSFUL in 1m 45s`
- `lintDebug`: `BUILD SUCCESSFUL in 2m 6s`; `assembleDebug` (first round): `BUILD SUCCESSFUL`
- `tools/sync_ios_content.py --check`, `tools/build_v4_id_map.py --check`, `tools/sync_ios_strings.py --check`,
  `scripts/check_sprites.py`: all passed
- The full validate command was not run here; CI ran its Gradle tasks and checks (run above).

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
| `LauncherTest.theShippedLauncherIcon_isTheKnownArtAtEveryDensity` | one byte added to the 192 px file |

**Tightened after review, seen failing again**
| Test | Broken by |
|---|---|
| `FarmSettingsScreenTest.farmType_remixedBundles_andGingerIsland_saveWhatIsTapped` | switches drawn stale (always off) |
| `MapScreenTest.aDragPansTheZoomedMapAndItsPins_andStopsAtTheEdge` | axes swapped; twice the speed; far edge not clamped |
| `ShopsScreenTest.choosingAToZ_onAShopsStock_reordersTheRows` | choice not saved; choice does not reach the list |
| `WidgetSizeTest.theBirthdaysWidget_isTwoByTwo_andDrawsItsNamesWholeAtThatSize` | name in 20 dp on one line |
| `WidgetSizeTest.thePerfectionWidget_isTwoByTwo_andDrawsItsPercentWholeAtThatSize` | percent in 20 dp on one line |
| `CommunityCenterScreenTest.choosingAToZ_inTheSheet_reordersABundlesRows_andIsSaved` | not saved; not applied |
| `FishingScreenTest.choosingAToZ_inTheSheet_reordersTheFish_andIsSaved` | not saved; not applied |
| `CookingScreenTest.sortEnergyThenHealth_highToLow_reordersTheDishes_andIsSaved` | not saved; not applied |
| `CraftingListScreenTest.choosingAToZ_inTheSheet_reordersTheRecipes_andIsSaved` | not saved; not applied |
| `KillGoalsSortScreenTest.choosingAToZ_inTheSheet_reordersTheCards_andIsSaved` | not saved; not applied |
