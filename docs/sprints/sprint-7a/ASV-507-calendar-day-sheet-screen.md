# ASV-507: Draw the Calendar's day sheet: its rows, one card of facts and Done

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-506 (`ui/calendar/CalendarScreen.kt`, `ui/calendar/CalendarRoutes.kt` calendar destination), ASV-500 (`ui/explore/ExploreNavGraph.kt` `ExploreDependencies` `openVillager` / `openItem`) |

**Parity row:** `docs/parity/MATRIX.md` → Calendar + festivals
**iOS reference (at `034ccf35`):** `Packages/CalendarFeature/Sources/CalendarFeature/CalendarViews.swift:355-401` (`CalendarDaySheetView`: the date as its title ("Spring 7 · Sunday"), a row per `CalendarDaySheet.Row` (title, subtitle; one stop whose spoken and input label is the title; a tap performs it), the facts as one card read as one stop, a "Done" button that closes); `CalendarViewModel.swift:242-249` (`perform` closes the sheet first, then opens); `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:596-607` (a birthday opens the villager's page, a recipe the item page, a festival its detail, each on the Calendar's stack). Tests: `CalendarScreenTests.swift:166` `testTheDaySheetDrawsItsRowsAndOneCardOfFactsAndEachActs`, `:192` `testAClosureDaysSheetShowsTheNoteInItsCard`; `Packages/AppShell/Tests/AppShellTests/CalendarWiringTests.swift:71` `testABirthdayOpensTheVillagerAndARecipeOpensItsItem`.

## Scope

- `ui/calendar/CalendarDaySheet.kt` (new): a `ModalBottomSheet` shown while `CalendarModel.daySheet` is non-null: the title, the rows (`StardewRow`-style, one merged semantics node named by the title, a tap calls `perform`), the facts in one `StardewFactCard` (`ui/design/StardewFactCard.kt:39`, one spoken label), "Done" (`closeSheet`). Dismissing the sheet by dragging also closes it in the model.
- `ui/calendar/CalendarScreen.kt` (ASV-506's file, edit): shows the sheet.

## Out of scope

- The festival screens the festival row pushes (ASV-508). The sheet's content rules (ASV-505).

**Files:** new `ui/calendar/CalendarDaySheet.kt`; edit `ui/calendar/CalendarScreen.kt`; tests edit `test/…/ui/calendar/{CalendarScreenTest,CalendarScreenshotTest}.kt`; goldens `calendar_day_sheet_light.png`, `calendar_day_sheet_dark.png`. About 200 lines.

## Acceptance criteria

- [ ] `CalendarScreenTest`: `theDaySheetDrawsItsRowsAndOneCardOfFactsAndEachActs` (Spring 7 of the fixture: the title; the row "Queen of Sauce: <recipe>" opens the recipe; the facts are one node holding the cart's note; "Done" closes), `aClosureDaysSheetShowsTheNoteInItsCard` (Spring 2: the card holds the Tuesday shop's note).
- [ ] Same test: `aBirthdayOpensTheVillagerAndARecipeOpensItsItem` (real tables: a birthday row → `ShellNavigator.currentRoute()` = `ShellRoutes.villager(Explore, <name>)`'s route, the row titled "<name>'s birthday"; after Back and "Back to today", the season's year-1 Queen of Sauce day's recipe row → the item route `tab/Explore/item/<recipe id>`, its title holding no "("); the sheet is closed after each).
- [ ] Goldens `calendar_day_sheet_{light,dark}.png` (Spring 7, Year 1, the real tables), exact on Linux.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 130 iOS lines: `CalendarViews.swift:355-401` 47, `CalendarScreenTests.swift:166-203` 38, `CalendarWiringTests.swift:69-95` 27, `AppShellCoordinator.swift:596-607` 12. | Budget (PROCESS); split from ASV-506 to keep that ticket near budget. |
| The sheet is a `ModalBottomSheet`. | iOS presents the day as a sheet over the grid; the filter sheet (`StardewFilterSheet.kt:70`) is the Android precedent. |
| A12: following a row closes the sheet and pushes; nothing goes back. | iOS `perform` sets `daySheet = nil` then opens (`CalendarViewModel.swift:242-249`). |

## Close-out

(Implementer fills.)
