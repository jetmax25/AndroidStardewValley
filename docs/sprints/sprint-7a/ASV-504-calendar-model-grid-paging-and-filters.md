# ASV-504: Port the Calendar model: the grid, paging, Upcoming, the kind filters and the Festivals row

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-501 (`calendar/CalendarFilters.kt`, `CalendarText.kt`, engine `filters`), ASV-502 (`calendar/FestivalText.kt`, `FestivalTables.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Calendar + festivals
**iOS reference (at `034ccf35`):** `Packages/CalendarFeature/Sources/CalendarFeature/CalendarViewModel.swift:12-35` (`CalendarCell`: day, weekday, kinds after the filters in kind order, `isToday`, label; `CalendarUpcomingDay`: title "Spring 12 · Tuesday", subtitle the entries' names joined ", "), `:67-130` (list id `calendar`; titles "Calendar", "Upcoming 7 days", "Nothing in the next 7 days", "Previous season", "Next season", "Back to today", "Festivals"; `season` / `year` / `cells` / `upcoming`; `followsFarm`; the menu with no Sort and no Completed section, one section per kind; `filters` read from the saved extras; `monthTitle`; `isPagedAway`; `canGoBack` false on Spring of year 1), `:131-158` (`reload`: follow the farm's season while `followsFarm`; cells from `engine.month(…, filters)`; today only on the farm's own season and year; upcoming = the 7 days after the farm's day that have something on), `:177-192` (`festivalsSubtitle` "Next: <name> · <countdown>", the minimum by (`daysUntil`, `inGameOrder`); `showFestivals`), `:194-226` (paging: Winter's next is Spring of the next year, Spring's previous is Winter of the year before; landing on the farm's season follows it again; `showToday`), `:291-336` (`name(of:)` per kind: "<id>'s birthday", the festival's name, "<shop> closed", "Queen of Sauce: <recipe name>", "Queen of Sauce rerun", "Bookseller may visit", "Traveling Cart", "Krobus's special", "Night Market", "To-do: <title>"; `cellLabel` "Spring 4, Thursday, today: a; b"; `kinds(of:)`), `:338-363` (filter sections "Show <noun>" (default) / "Hide <noun>"; `setShown` writes `filter.<kind>` = `"off"` or removes it). Tests: `CalendarViewModelTests.swift:15` `testTheGridOpensOnTheFarmsSeasonAndHighlightsTheFarmsDay`, `:28` `testANewDayMovesTheHighlightAndCarriesTheGridIntoTheNextSeason`, `:39` `testPagingAwayShowsNoTodayAndStaysPutOnANewDay`, `:90` `testAHiddenKindIsSavedDeviceWideUnderTheCalendarListID`, `:111` `testTheSavedNamesArePinned`, `:117` `testTheFilterSheetHasOneSectionPerKindWithNamedShowAndHideChoices`, `:174` `testEachCellsLabelNamesTheDayAndItsEntries`, `:187` `testHidingOneKindOfAMixedDayLeavesTheOtherInItsLabel`, `:245` `testAppearingAgainRereadsAFilterSavedElsewhere`; `FestivalViewModelTests.swift:242` `testTheCalendarsFestivalsRowNamesTheNextAndOpensTheList`; test bed `CalendarTestBed.swift` (the fixture farm, recipe name, notes).

## Scope

- `…/calendar/CalendarModel.kt` (new): iOS `CalendarViewModel` minus the day sheet and the to-dos (ASV-505): `CalendarCell`, `CalendarUpcomingDay`, `CalendarModelState(season, year, monthTitle, cells, upcoming, isPagedAway, canGoBack, festivalsSubtitle)`, the `ListDisplayOptionsMenu` over `ListDisplayOptionsStore` list id `calendar` (`showsSortSection = false`, `showsCompletedSection = false`, nine kind sections), `setShown(shown, kind)`, `showPreviousSeason` / `showNextSeason` / `showToday`, `showFestivals` through an `openFestivals` callback, `name(entry)`, the cell label. Inputs: `CalendarEngine`, `FestivalTables`, the calendar tables' recurring events and shop closures (`guidedata/CalendarRows.kt` `CalendarTables`), the item graph's names, and the current farm's `FarmContext` from `FarmStore.currentFarm()`; the saved options are observed (`ListDisplayOptionsStore.observe`, `ListDisplayOptions.kt:116`), so a filter saved by another copy of the list redraws the model (iOS re-reads on appearance). The paged season, year and `followsFarm` are state the screen's holder keeps across a configuration change (A13, A22).

## Out of scope

- The day sheet, its rows and facts, `select` / `open(upcoming)` / `perform`, and the to-do marks (ASV-505, same file after this). The screen (ASV-506).

**Files:** new `…/calendar/CalendarModel.kt`; tests new `test/…/calendar/{CalendarTestBed,CalendarModelTest}.kt`. About 450 lines.

## Acceptance criteria

- [ ] `CalendarModelTest` (Robolectric, `RoomTestDb`; the fixture engine of `CalendarEngineTest` and the five fixture festivals; Kotlin copies of `CalendarTestBed.swift`'s values): `theGridOpensOnTheFarmsSeasonAndHighlightsTheFarmsDay` ("Summer · Year 2", today = [10], label starts "Summer 10, Wednesday, today"), `aNewDayMovesTheHighlightAndCarriesTheGridIntoTheNextSeason`, `pagingAwayShowsNoTodayAndStaysPutOnANewDay`, `aHiddenKindIsSavedDeviceWideUnderTheCalendarListId` (saved extras `{"filter.birthday": "off"}`, then `{}`), `theSavedNamesArePinned`, `theFilterSheetHasOneSectionPerKindWithNamedShowAndHideChoices` (the nine titles and eighteen choices of iOS `:117-135`), `eachCellsLabelNamesTheDayAndItsEntries`, `hidingOneKindOfAMixedDayLeavesTheOtherInItsLabel`, `appearingAgainRereadsAFilterSavedElsewhere` (another `ListDisplayOptionsMenu` on list id `calendar` hides festivals; the model's festival days become []), `theCalendarsFestivalsRowNamesTheNextAndOpensTheList` (Summer 6: "Next: Luau · in 5 days").
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Re-budgeted: about 540 iOS lines (`CalendarViewModel.swift:12-35,67-158,177-226,291-363` about 265, tests `CalendarViewModelTests.swift:15-66,90-136,174-196,245-256` about 135, `FestivalViewModelTests.swift:242-253` 12, `CalendarTestBed.swift` 114), because the test bed (114) is shared with ASV-505 and counted once, here. | Budget (PROCESS); splitting the bed would copy it. |
| `testAppearingAgainRereadsAFilterSavedElsewhere` is ported at the model; its bar-title and back-title asserts are ASV-506's (`theCalendarHubRowOpensTheCalendar`). | Android re-reads by observing the store, not on appearance. |
| The model takes the farm's date from the current `StoredFarm.context`, re-read on every farm change. | iOS `CalendarFarmObserver` (`:365-377`) reloads on a new day, a date edit or a farm switch. |
| The kind filters are device-wide (no farm in the key). | iOS list ids are device-wide (`ListDisplayOptions`); `CalendarViewModel.swift:10`. |

## Close-out

(Implementer fills.)
