# ASV-672: Lay rows out in columns on wide windows

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-670, ASV-661, ASV-662, ASV-663, ASV-664, ASV-665, ASV-666 |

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

- [ ] `StardewColumnsTest` ports `StardewListColumnsTests`: 390 compact → 1; 1024 regular → 3; 874 → 2; 514 → 1; 0 and infinity → 1; maximum 2; no column under 320.
- [ ] A test shows one column draws pixel-identically to the old list, so no existing golden changes.
- [ ] A test ticks a row in a two-column list: it persists and does not change column unless hide-completed is on.
- [ ] Three wide goldens show >= 2 columns (Today exactly 2); the close-out lists every adopted screen with the grep used.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| A lazy-list row-chunking helper, not `LazyVerticalGrid` | Lists keep their full-width headers, planks and scroll restore; iOS uses its own layout for the same reason. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
