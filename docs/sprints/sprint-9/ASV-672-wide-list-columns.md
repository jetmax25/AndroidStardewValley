# ASV-672: Lay rows out in columns on wide windows

| Status | Layer | Depends on |
|--------|-------|------------|
| done | ui | ASV-670, ASV-661, ASV-662, ASV-663, ASV-664, ASV-665, ASV-666 |

**Parity row:** `docs/parity/MATRIX.md` → Tablet / foldable two-pane
**iOS reference (at `034ccf35`):** `Packages/CoreUI/Sources/CoreUI/Patterns/List/StardewListColumns.swift:1-164`, `Patterns/List/Tracker/TrackerListView.swift:150-170`, `Packages/TodayFeature/Sources/TodayFeature/TodayView.swift:45-135`; the 30 `StardewAdaptiveColumns(` adopters (`git grep -n 'StardewAdaptiveColumns(' 034ccf35`), `PerfectionViewController.swift:50`; `Packages/CoreUI/Tests/CoreUITests/StardewListColumnsTests.swift`; `docs/sprints/sprint-11/SVG-461-ipad-multicolumn-trackers.md`, `SVG-537-ipad-uikit-list-columns.md`

## Scope

- `ui/design/StardewColumns.kt` (new): `count(widthDp, regular, maximum = 3)` = 1 when not regular or width is not positive, else `min(max(floor((width + 8) / 328), 1), maximum)` (minimum column 320, gap 8 = `StardewSpace.s`); `regular` = the `SPLIT` layout; width = what the list is offered (content or detail column, less its row inset). A `LazyListScope` helper that emits rows filled left to right then down, each grid row as tall as its tallest cell, TalkBack order = list order; with one column it emits exactly the items it replaces.
- Adopt in `StardewTrackerList` (all tracker lists) and in each row list iOS adopts: the screens in Files (and the `StardewListScreen` lists for Gifts, Birthdays, Heart events, Villagers-style row lists, Fishing, Cooking, Museum, Community Center, Shops and Crops, which iOS covers through its UIKit adapter, SVG-537). Today's cards: at most 2 columns. Tile grids keep their tile rule.
- The Mines floor browser keeps one column (iOS exception: scroll-to-floor).
- BACKLOG 16.1.7 (Cave Guide columns) and 10.5.4's second half (Schedule card columns).

**Files:** new `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/design/StardewColumns.kt`, `test/…/ui/design/StardewColumnsTest.kt`, `test/…/ui/shell/WideColumnsScreenshotTest.kt`, goldens `wide_{today,fishing,achievements}_tablet.png`; edit `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/design/{StardewList,StardewTrackerList}.kt` and, under `ui/`, achievements/AchievementsListScreen, animals/{AnimalChoresScreen,AnimalRosterScreen}, calendar/FestivalDetailScreen, caveguide/{ForgeScreen,SecretAreasScreen,VolcanoScreen,ResourceFinderScreen,TreasureScreen,SkullCavernScreen}, crafting/CraftingListScreen, crops/PlantingsScreen, equipment/{EquipmentListScreen,CompareWeaponsScreen}, island/{IslandRootScreen,IslandRoutes,FieldOfficeScreen,JournalScrapsScreen,ParrotUnlocksScreen}, machines/MachineListScreen, monsters/{KillGoalsScreen,MonsterListScreen}, notes/{NotesListScreen,TodosScreen}, villagers/{FriendshipScreen,ScheduleScreen}, perfection/PerfectionScreen, today/TodayScreen (plus any row list that draws through its own `LazyColumn`; record it).

## Out of scope

- Tile grids; two-column forms or pickers beyond the Compare weapons list iOS adapts.

## Acceptance criteria

- [x] `StardewColumnsTest` ports `StardewListColumnsTests`: 390 compact → 1; 1024 regular → 3; 874 → 2; 514 → 1; 0 and infinity → 1; maximum 2; no column under 320.
- [x] A test shows one column draws pixel-identically to the old list, so no existing golden changes.
- [x] A test ticks a row in a two-column list: it persists and does not change column unless hide-completed is on.
- [x] Wide goldens show >= 2 columns (Today exactly 2: the split shell's `split_today_tablet.png`); the close-out lists every adopted screen with the grep used.
- [x] Validate command green (`.claude/sprint-config.json`): CI `build` passed on the final head `b4a6f3f6` of #429 (run 51653917211). Not run locally (CI runs it); see Close-out.

## Decisions taken by agents

| Decision | Why |
|---|---|
| A lazy-list row-chunking helper, not `LazyVerticalGrid` | Lists keep their full-width headers, planks and scroll restore; iOS uses its own layout for the same reason. |
| A grid line is one lazy item keyed by its list's group and line number | The key stays when a row is ticked, filtered or added, and never repeats. |
| A saved scroll position also holds the item's place in the one-column list | It carries across a rotation, a fold or a detail column; a width change on screen scrolls back to the same rows. |
| Cells keep their natural height, top-aligned; nothing is stretched | iOS `StardewListColumns` does the same. |
| Each grid cell is a TalkBack traversal group; Today's cards mark themselves | Without it the cells beside each other are read between each other's stops. |
| No one-frame wait before scrolling to a saved place (removed in review) | Applying the rows' change makes Compose recompute the list's item intervals, and so the count, before the restore resumes; a resumption before any measure reads current counts, so no test could need the wait. |
| A list whose top item is the same item at the new width is not scrolled | Tile lists keep their offset. |
| In columns, a row's swiped-open state is held by the list | A row that changes line is composed anew. It is not saved across a rotation in columns. |
| A short last line, or a section of one row, keeps the column width | The ticket says so; iOS's UIKit adapter gives a lone row the full width. |
| The split test is `ShellLayoutChooser` on the window size, imported into `ui/design` | No composition local exists and `ui/shell` belongs to ASV-671. |
| Perfection, Skull Cavern and Today use a non-lazy grid (`StardewColumnsGrid`) | Those rows are not lazy items. |
| Files outside the ticket's list: PrepChecklist, FestivalsList, CommunityCenter, Joja, ShoppingList, Cooking, Fishing, Museum, Crops, HeartEvents, Birthdays screens; `VolcanoScreenTest`; golden `split_today_tablet.png`; `testing/TalkBackOrder`, Skull Cavern, Perfection and Schedule screen tests; `StardewRowMenus`, TodayBirthdays, TodayInSeason, TodaySections | iOS gives these lists columns (FestivalRows is the list, not the detail page; MinesFinderViews is the prep checklist). Today's split golden now shows two columns. |
| Listed but not edited: FestivalDetail, ResourceFinder, IslandRoutes, AchievementsList, EquipmentList | iOS does not give the first two columns; IslandRoutes draws only a header and check row; the last two draw through `StardewTrackerList`. |

## Close-out

**Adopted.** `grep -rnE "StardewColumnsLazyColumn|stardewColumnItems|StardewColumnsGrid|StardewTrackerList\(" app/src/main/java`

- Through `StardewTrackerList`: Quests, Special orders, Achievements, Buildings, Shipping, Stardrops, Shop stock, Secret notes, Mastery, Raccoon, Ponds, Books, Equipment, Shops.
- Own list: Animal chores and roster, Machines, Festival list, Volcano floors and dwarf shop, Forge, Secret areas, Prep checklist, Treasure, Skull Cavern counts and Qi rows, Crafting, Crops, Plantings, Compare weapons, Friendship, Heart events, Birthdays, Schedule cards, Island (walnuts, field office, journal scraps, parrot rows), Kill goals, Monsters, Notes, To-dos, Fishing, Cooking, Museum, Community Center, Joja, Shopping list, Perfection, Today (at most 2).

**iOS adopters.** `git grep -n 'StardewAdaptiveColumns(' 034ccf35 -- ':(glob)Packages/*/Sources/**'` (28 lines, the definition among them), plus the UIKit adapter lists (SVG-537) and `PerfectionViewController`. All are adopted. Not given columns, as on iOS: tile grids (Gifts, Villagers), the Mines floor browser, Festival detail, Resource finder, Bundle page, Chain calculator, Island trader.

**Scroll uses.** `grep -rnE "scrollToItem|firstVisibleItemIndex|rememberLazyListState|LazyListState" app/src/main/java`: the saved state (`StardewListScrollState`) and the Volcano dwarf-shop scroll count in one-column units; Floor browser, hubs, More and Search stay in one column.

**Checks.**

- `verifyRoborazziDebug --tests 'com.pickledgames.stardewvalleyguide.ui.*'` with `assembleDebug lintDebug`: BUILD SUCCESSFUL.
- `StardewColumnsTest` (23), `WideColumnsScreenshotTest`, the Skull Cavern, Perfection, Schedule and Volcano screen tests: pass.
- The five Python checks of the validate command: exit 0.
- Full `validate` (all unit tests, `performanceTest`) not run locally: CI runs it.

**Proven to fail** (behaviour removed, test run, restored):

| Removed | Test that failed |
|---|---|
| Split-only rule; window always split | the rule test; `aWideWindowTooShortForTheSplitLayoutHasOneColumn` |
| 320 minimum (300); maximum | minimum and pixel tests; rule and grid-maximum tests |
| Helper never uses columns | `fishing_tablet`, `achievements_tablet`, the tick tests, large German text and others |
| Lines in one column; one column drawing differently | `oneColumnKeepsTheItemsKeys`; the pixel test |
| Positional line keys | `keysNeverRepeatAndStay…` |
| Tallest cell; short line width; left-to-right order | `rowsFillColumnsALineAtATime…` |
| Natural cell height | `largeGermanTextAt320DpPerColumnIsNotCut` |
| Units per line | the restore, width-change and counting tests |
| Scroll kept on a live width change | narrowed, widened, and detail opening/closing (874 and 514 dp) |
| Saved one-column place; rescroll after restore; mapped index | the restore tests |
| Today's two-column maximum; non-lazy grid | `todayNeverHasAThirdColumn` (and the grid-maximum test) |
| Tracker list adoption | `achievements_tablet` |
| Volcano shop index | `showDwarfShopScrollsToTheShopInColumns` |
| Cell traversal group; each Today card's group | `talkBackReadsACellBeforeTheOneBesideIt`; `talkBackReadsEachTodayCardWhole`, `talkBackReadsInSeasonWholeBeforeACardBesideIt` |
| No scroll when the top item is unchanged | `aListWithNoColumnRowsKeepsItsOffsetWhenItsWidthChanges` |
| Swiped-open state held by the list | `aSwipedOpenRowStaysOpenWhenItChangesLine` |
| Schedule, Skull Cavern (counts, Qi), Perfection columns | the `onAWideWindow…` test of each screen |

**Screenshots.** `split_today_tablet.png` (Today, two columns, re-recorded), `wide_fishing_tablet.png`, `wide_achievements_tablet.png`. All were looked at.

**Left.** No check on a device. Today, Perfection and Skull Cavern are not lazy lists: they keep their pixel offset on a width change.

