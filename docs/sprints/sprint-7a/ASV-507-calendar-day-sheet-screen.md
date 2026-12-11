# ASV-507: Draw the Calendar's day sheet: its rows, one card of facts and Done

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-506 (`ui/calendar/CalendarScreen.kt`, `ui/calendar/CalendarRoutes.kt` calendar destination), ASV-500 (`ui/explore/ExploreNavGraph.kt` `ExploreDependencies` `openVillager` / `openItem`) |

**Parity row:** `docs/parity/MATRIX.md` → Calendar + festivals
**iOS reference (at `034ccf35`):** `Packages/CalendarFeature/Sources/CalendarFeature/CalendarViews.swift:355-401` (`CalendarDaySheetView`: the date as its title ("Spring 7 · Sunday"), a row per `CalendarDaySheet.Row` (title, subtitle; one stop whose spoken and input label is the title; a tap performs it), the facts as one card read as one stop, a "Done" button that closes); `CalendarViewModel.swift:242-249` (`perform` closes the sheet first, then opens); `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:596-607` (a birthday opens the villager's page, a recipe the item page, a festival its detail, each on the Calendar's stack). Tests: `CalendarScreenTests.swift:166` `testTheDaySheetDrawsItsRowsAndOneCardOfFactsAndEachActs`, `:192` `testAClosureDaysSheetShowsTheNoteInItsCard`; `Packages/AppShell/Tests/AppShellTests/CalendarWiringTests.swift:71` `testABirthdayOpensTheVillagerAndARecipeOpensItsItem`.

## Scope

- `ui/calendar/CalendarDaySheet.kt` (new): a `ModalBottomSheet` shown while `CalendarModel.daySheet` is non-null: the title, the rows (`StardewRow`-style, one merged semantics node named by the title, a tap calls `perform`), the facts in one `StardewFactCard` (`ui/design/StardewFactCard.kt:39`, one spoken label), "Done" (`closeSheet`). Dismissing the sheet by dragging also closes it in the model.
- `ui/calendar/CalendarScreen.kt` (ASV-506's file, edit): shows the sheet.

## Out of scope

- The festival screens the festival row pushes (ASV-508). The sheet's content rules (ASV-505).

**Files:** new `ui/calendar/CalendarDaySheet.kt`; edit `ui/calendar/CalendarScreen.kt`; tests edit `test/…/ui/calendar/{CalendarScreenTest,CalendarScreenshotTest}.kt`; goldens `calendar_day_sheet_light.png`, `calendar_day_sheet_dark.png`. About 200 lines.

## Acceptance criteria

- [x] `CalendarScreenTest`: `theDaySheetDrawsItsRowsAndOneCardOfFactsAndEachActs` (Spring 7 of the fixture: the title; the row "Queen of Sauce: <recipe>" opens the recipe; the facts are one node holding the cart's note; "Done" closes), `aClosureDaysSheetShowsTheNoteInItsCard` (Spring 2: the card holds the Tuesday shop's note). *Evidence:* both green in `CalendarScreenTest` (28/28); the first taps the cell, reads the plank "Spring 7 · Sunday", the recipe row (one node, content description exactly the title, a Button, no children), one card node holding "Traveling Cart" and `CART_NOTE`, the tap → `itemsOpened == [(O)1001]` and the sheet gone from the model and the screen, then "Done" closes; killed M1-M4, M7, M8.
- [x] Same test: `aBirthdayOpensTheVillagerAndARecipeOpensItsItem` (real tables: a birthday row → `ShellNavigator.currentRoute()` = `ShellRoutes.villager(Explore, <name>)`'s route, the row titled "<name>'s birthday"; after Back and "Back to today", the season's year-1 Queen of Sauce day's recipe row → the item route `tab/Explore/item/<recipe id>`, its title holding no "("); the sheet is closed after each). *Evidence:* green, by taps on the drawn sheet over the real tables (Kent, Spring 4 → `ShellRoutes.villager(Explore, "Kent")`; "Next season" then "Back to today"; Spring 7's Stir Fry row → `tab/Explore/item/<id>`, both through `ShellRoutes`); killed M1, M2, M6, M8. Also `everyRowOfTheDrawnSheetPushesOnTheCalendarsTab` (festival, birthday, recipe rows tapped on Farm and Today) and `aBirthdayRowOnTheVillagersTabPushesTheVillagerThere`.
- [x] Goldens `calendar_day_sheet_{light,dark}.png` (Spring 7, Year 1, the real tables), exact on Linux. *Evidence:* recorded with `recordRoborazziDebug` (`captureScreenRoboImage`, the sheet is its own window), each looked at (the plank, Lewis's birthday and Queen of Sauce: Stir Fry rows, the cart card, Done); no threshold; `verifyRoborazziDebug` exit 0 locally, CI `build` on Linux.
- [x] Validate command green (`.claude/sprint-config.json`). *Evidence:* `assembleDebug lintDebug performanceTest` exit 0; `testDebugUnitTest verifyRoborazziDebug` exit 0 (3946 tests, 0 failures); the four Python checks exit 0.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 130 iOS lines: `CalendarViews.swift:355-401` 47, `CalendarScreenTests.swift:166-203` 38, `CalendarWiringTests.swift:69-95` 27, `AppShellCoordinator.swift:596-607` 12. | Budget (PROCESS); split from ASV-506 to keep that ticket near budget. |
| The sheet is a `ModalBottomSheet`. | iOS presents the day as a sheet over the grid; the filter sheet (`StardewFilterSheet.kt:70`) is the Android precedent. |
| Following a row closes the sheet and pushes; nothing goes back. | iOS `perform` sets `daySheet = nil` then opens (`CalendarViewModel.swift:242-249`). |
| (Implementer; review round 1) The sheet opens at half the window and drags to its full height, with a drag handle: the backdrop is `fillMaxHeight()`, since Material gives a half-height state only to a sheet taller than half the window (a short day's sheet otherwise opened at about 35 % and could not be dragged up). | iOS `.presentationDetents([.medium, .large])` (`CalendarViews.swift:32`); a resizable iOS sheet shows its grabber. The filter sheet has one detent and no handle (`StardewFilterSheetMetric.DETENT_FRACTION`). |
| (Review round 1) The handle is one TalkBack stop carrying Material's handle actions: Dismiss (hide, then `closeSheet`), Expand at half height, Collapse at full height; a tap cycles. | Material's slot is not used, so its handle semantics are added by hand; a bare handle was a stop with no action. |
| (Review round 1) No content insets on the `ModalBottomSheet` (`contentWindowInsets = { WindowInsets(0) }`); the backdrop pads itself with `BottomSheetDefaults.windowInsets` after `stardewBackground()`. | The art fills the sheet to its edges, with no plain band under the system bars. `modalWindowInsets` is not in material3 1.4.0 (the BOM's); `windowInsets` is that version's sheet default. |
| (Review round 1) "Done" and the handle's Dismiss slide the sheet down (`hide()`), then call `closeSheet`; rows stay `perform`-only. | Done is a close, so it can animate; a row's `perform` closes the model itself. |
| (Implementer) The drag handle and content sit on one `stardewBackground` (Material's own handle slot set to null). | With Material's slot the handle sat on a bare strip of the container colour above the art. |
| (Implementer) A row tap calls `onPerform(row)` alone; the sheet leaves when `daySheet` turns null, with no hide animation first. | `perform` is a no-op once closed (ASV-505); animating `hide()` first would need `perform` after the close. |
| (Implementer) Rows are tagged and keyed by their place (`CalendarDaySheetMetric.rowTag(index)`). | Two rows can share a title (`Row.id` is the title). |
| (Implementer) "Done" is `CalendarButton` (made `internal` in `CalendarScreen.kt`), so it reads `calendar.button.Done`. | iOS uses its `CalendarButton` for Done. |
| (Implementer) The wiring port taps "Next season" then "Back to today" for iOS's `showToday()`. | "Back to today" shows only while paged away. |

## Close-out

- **Done.** `ui/calendar/CalendarDaySheet.kt` (new): `CalendarDaySheetMetric` ("Done", tags), `CalendarDaySheetView` (the `ModalBottomSheet`, half the window then full; `onDismissRequest` = close: swipe down, scrim, Back; "Done" and the handle's Dismiss hide, then close), `CalendarDaySheetHandle` (Dismiss / Expand / Collapse) and `CalendarDaySheetContent` (plank, rows, one `StardewFactCard` when there are facts, "Done"). `ui/calendar/CalendarScreen.kt`: collects `model.daySheet` and draws the sheet while it is non-null, `perform` / `closeSheet` its callbacks; `CalendarButton` now `internal`. The openers stay `rememberCalendarModel`'s.
- **Tests.** `CalendarScreenTest` +7 (25 in all): `theDaySheetDrawsItsRowsAndOneCardOfFactsAndEachActs`, `aClosureDaysSheetShowsTheNoteInItsCard`, `aSwipeDownOrBackClosesTheSheetInTheModel`, `aTabSwitchAndBackDrawTheOpenDaysSheetAgain` (the sheet-visible variant; ASV-506's `aTabSwitchAndBackKeepThePageAndTheOpenDay` still green), `aBirthdayOpensTheVillagerAndARecipeOpensItsItem`, `everyRowOfTheDrawnSheetPushesOnTheCalendarsTab` (Farm and Today), `aBirthdayRowOnTheVillagersTabPushesTheVillagerThere`; review round 1 (+3, 28 in all): `aShortDaysSheetOpensAtHalfTheWindowAndASwipeUpTakesItToTheTop`, `theHandleIsOneStopThatExpandsCollapsesAndDismisses`, `backOnTheSheetClosesItAndStaysOnTheCalendar`; every tapped row's spoken label (title, then the festival's location) checked. `CalendarScreenshotTest` +2 (re-recorded in review round 1: the sheet at half the window, its art to the bottom edge): `calendar_day_sheet_light`, `calendar_day_sheet_dark`.
- **Mutations** (11 of 11 killed, each run against `CalendarScreenTest`, table in the PR body): the sheet never drawn; a row tap closing before `perform`; facts as one text node each; "Done" inert; a dismissal not closing the model; only the first row drawn; no facts card on a day with rows; `daySheet` read once, not collected; review round 1: no `fillMaxHeight()`; the handle without Dismiss; the handle without Expand.
- **Size.** About 470 lines (code 170, tests 300) against about 200: the carries' tests (every-tab pushes, the Villagers tab, the sheet-visible tab switch, the dismissals) were not in the estimate.
- **Locks.** None added: the sheet only reads and calls the model.

### Notes for the next tickets

- **ASV-508:** the festival row of the sheet already pushes `CalendarRoutes.festival(tab, id)` (asserted on Farm and Today by `everyRowOfTheDrawnSheetPushesOnTheCalendarsTab`); replacing the placeholder must keep that route. When the festival page lands, the sheet stays closed on Back (the model cleared it in `perform`).
- **Sheets elsewhere:** `CalendarDaySheetView` shows the pattern for a model-driven sheet: draw while the model's value is non-null, `onDismissRequest` to the model's close, and no `hide()` before an action that closes the model itself. A golden of a sheet needs `captureScreenRoboImage` (its own window).
