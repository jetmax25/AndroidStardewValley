# ASV-506: Build the Calendar screen: grid, paging, Upcoming, the Festivals row and the Shared badge

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-505 (`calendar/CalendarModel.kt` day sheet and to-dos), ASV-500 (`ui/calendar/CalendarRoutes.kt` placeholders, `ui/explore/ExploreNavGraph.kt` `ExploreDependencies`) |

**Parity row:** `docs/parity/MATRIX.md` → Calendar + festivals (co-op chrome, iOS `coopScoped`, `CoopScreen.CALENDAR`, `AppShellCoordinator.swift:580`)
**iOS reference (at `034ccf35`):** `Packages/CalendarFeature/Sources/CalendarFeature/CalendarViews.swift:12-57` (`CalendarMetric`; `CalendarScreen`: the controls row, the "Festivals" row, the "Upcoming 7 days" plank and rows, the month header, the 4 × 7 grid, top to bottom), `:59-90` (controls row: "Sort & filter" only, no search), `:92-116` (`CalendarUpcomingSection`: a row per day, "Nothing in the next 7 days" when none; a row opens its day), `:118-156` (`CalendarMonthHeader` "Spring · Year 1", "Previous season" (absent on Spring of year 1), "Next season", "Back to today" while paged away), `:158-209` (`CalendarButtonFlow`: the buttons wrap at large text), `:211-247` (`CalendarMonthGrid`: weekday heads `shortWeekday`, 28 cells), `:249-313` (`CalendarDayCell`: the day number, up to three kind sprites then "+n", the farm's day outlined, one accessibility stop named by `CalendarCell.accessibilityLabel`, at least 44 pt, tap opens the day), `:315-353` (`CalendarIconFlow`, the bubble clearance); `CalendarFeature.swift:86-101` (`CalendarKindIcon`: `CakeIcon`, `Gift_Icon`, `sign`, `Fried_Egg`, `Lost Book`, `Traveling_Cart`, `Krobus`, `Midnight_Squid`, `Dwarf_Scroll_II`), `:104-111` (`make`, bar title "Calendar"), `:132-163` (`CalendarHostingController`: bar "Calendar" + the farm line, back title "Calendar", the Festivals row pushes the list, re-reads on appearance); `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:575-582` (`makeCalendarScreen` wrapped in `coopScoped(.calendar, …)`), `:584-614` (`calendarDeps`); `AppShellCoop.swift:19`, `:69` (`.calendar: [.domain("festivalBring")]`: a shared domain, so the chrome is the Shared badge). Not a `ReportableScreen` (no match in `Packages/CalendarFeature`). Tests: `CalendarScreenTests.swift:17` `testTheRenderedScreenComposesEveryPartAndItsControlsAct`, `:81` `testSortAndFilterCountsTheHiddenKinds`, `:92` `testACellIsOneStopNamedForItsEntriesAtLeast44PointsThatOpensItsDay`, `:117` `testACellDrawsItsKindsSpritesAndNotAHiddenOnes`, `:133` `testADayWithATodoDrawsTheTodoSpriteAndNotOnceHidden`, `:146` `testEveryKindHasItsGuidelinesSprite`, `:153` `testAtTheLargestTextSizeTheSeasonButtonsFitTheScreen`; `Packages/AppShell/Tests/AppShellTests/CalendarWiringTests.swift:18` `testTheTablesComeFromTheTypedLoader`, `:37` `testTheDefaultDependenciesCarryTheBundledTables`, `:55` `testTheCalendarHubRowOpensTheCalendar`.

## Scope

- `ui/calendar/CalendarScreen.kt` (new): bar `StardewBarTitle("Calendar", farm = …, coop = rememberCoopChrome(CoopScreen.CALENDAR))` (`ui/shell/CoopScreens.kt:77`, `:104`; on a multi-player farm this is the Shared badge, since `festivalBring` is shared, `farm/ProgressScope.kt:134`); then, as iOS: the "Sort & filter" button (`StardewSortAndFilterButton` with the menu's changed count, opening `StardewFilterSheet`), the "Festivals" row (title "Festivals", subtitle `festivalsSubtitle`, pushes `CalendarRoutes.festivals(tab)`), the "Upcoming 7 days" plank and its rows (or "Nothing in the next 7 days"), the month header ("Spring · Year 1"; "Previous season", "Next season", "Back to today" in a `FlowRow` that wraps at large text), the weekday heads and the 28 cells (sprites by iOS name through `StardewArt`, at most three then "+n", the farm's day outlined; each cell one semantics node whose content description is the cell label, at least 44 dp tall, a tap selects the day). A cell or Upcoming tap calls the model's `select` / `open`; the sheet itself is ASV-507's. Header-only while the tables load (LANES rule 6).
- `ui/calendar/CalendarKindIcon.kt` (new): iOS `CalendarKindIcon` names.
- `ui/calendar/CalendarRoutes.kt` (ASV-500's file): the `calendar` destination renders `CalendarScreen` on every tab, with a `CalendarModel` held per back-stack entry (A22) keyed on the farm id (A13), built from `ExploreDependencies.guideData` (engine, `CalendarTables`, `FestivalTables`), `farmStore`, `listDisplayOptions`, a `TodoStore` for the current farm (ASV-505's `calendarTodosDue`) and the opens (`openVillager`, `openItem`, `push(CalendarRoutes.festival(tab, id))`, `push(CalendarRoutes.festivals(tab))`).

## Out of scope

- The day sheet's drawing (ASV-507). The festival screens (ASV-508, ASV-509; their destinations stay ASV-500's placeholders until then). The Explore hub row, its icon `Jack-O-Lantern` and its order (ASV-500).

**Files:** new `ui/calendar/{CalendarScreen,CalendarKindIcon}.kt`; edit `ui/calendar/CalendarRoutes.kt`; tests new `test/…/ui/calendar/{CalendarScreenTest,CalendarScreenshotTest}.kt`; goldens `calendar_root_light.png`, `calendar_root_dark.png`, `calendar_root_paged_light.png`. About 520 lines.

## Acceptance criteria

- [ ] `CalendarScreenTest` (Robolectric, `RoomTestDb`): `theRenderedScreenComposesEveryPartAndItsControlsAct` (the bar, "Sort & filter", "Festivals" with "Next: …", "Upcoming 7 days", "Spring · Year 1", 28 cells; "Next season" pages, "Back to today" returns), `sortAndFilterCountsTheHiddenKinds`, `aCellIsOneStopNamedForItsEntriesAtLeast44DpThatOpensItsDay` (the model's sheet is set after the tap), `aCellDrawsItsKindsSpritesAndNotAHiddenOnes`, `aDayWithATodoDrawsTheTodoSpriteAndNotOnceHidden`, `everyKindHasItsGuidelinesSprite` (the nine iOS names, each resolving through `StardewArt`), `atTheLargestTextSizeTheSeasonButtonsFitTheScreen` (font scale 2: the header's buttons wrap and stay inside the screen width).
- [ ] Same test: `theCalendarHubRowOpensTheCalendar` (from the Explore hub, `ShellNavigator.currentRoute()` = `tab/Explore/calendar`, bar "Calendar"); `theDefaultDependenciesCarryTheBundledTables` (the route-built model over the real assets: Spring's cart days [5, 7, 12, 14, 19, 21, 26, 28]; the Festivals row has a subtitle); `theFestivalsRowPushesTheFestivalsRoute` (`currentRoute()` = `tab/Explore/festivals`).
- [ ] Co-op, same test: `theCalendarBarShowsTheSharedBadgeOnACoopFarm` (a two-player farm: the bar draws the Shared badge and no player switcher; a single-player farm draws neither).
- [ ] Goldens `calendar_root_{light,dark}.png` (Spring 1, Year 1, the real tables) and `calendar_root_paged_light.png` (Summer, with "Back to today"), exact on Linux.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Re-budgeted: about 610 iOS lines counted (`CalendarViews.swift:12-353` 342, `CalendarFeature.swift:86-111,132-163` about 58, `CalendarScreenTests.swift:17-163` 147, `CalendarWiringTests.swift:18-67` 50, `AppShellCoordinator.swift:575-582` 8), about 520 to port, because the two custom SwiftUI `Layout`s (`CalendarButtonFlow` :158-209, `CalendarIconFlow` :315-347) and the UIKit button bridge (:77-90) become Compose `FlowRow` and the shared `StardewSortAndFilterButton`. | Budget (PROCESS). |
| `CalendarWiringTests.swift:18` `testTheTablesComeFromTheTypedLoader`: not ported. | iOS checks the coordinator injects its loader into the deps; Android has one `GuideData` that the route reads (`ExploreDependencies.guideData`), and a missing table throws (`FileGuideDataSource.open`), so the empty-folder contrast has no Android meaning. `theDefaultDependenciesCarryTheBundledTables` covers what it guards. |
| The chrome is the Shared badge, never a switcher. | `CoopScreen.CALENDAR` lists `festivalBring` only, which is shared on both platforms (`ProgressScope.kt:134`, iOS `ProgressScope.swift:91`); `CoopScreens.kt` draws the badge when no domain is per-player. |
| iOS's 44 pt sizes are asserted as 44 dp. | As sprint 6b did (`ASV-468`'s `theRenderedFormSavesAndItsControlsAreAtLeast44dp`). |
| A cell's semantics are one merged node with the iOS label as content description. | iOS reads one stop per cell (`:92`). |
| No Report button. | Not a `ReportableScreen` on iOS. |

## Close-out

(Implementer fills.)
