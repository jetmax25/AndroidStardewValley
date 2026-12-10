# ASV-508: Build the Festivals list and the festival page with its "Bring this" checklist

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-507 (`ui/calendar/CalendarRoutes.kt` after the calendar destination), ASV-503 (`calendar/FestivalDetailModel.kt`), ASV-500 (`ui/calendar/CalendarRoutes.kt` `festival` / `festivals` placeholders; `ui/search/SearchRouting.kt` FESTIVAL; `ui/today/TodayRoute.kt` `openFestival`) |

**Parity row:** `docs/parity/MATRIX.md` → Calendar + festivals
**iOS reference (at `034ccf35`):** `Packages/CalendarFeature/Sources/CalendarFeature/FestivalViews.swift:10-46` (`FestivalsView`: the shared list screen, placeholder "Search festivals", "Sort & filter", a row per festival (name, subtitle; one stop read "<name>, <subtitle>", input label the name; a tap opens it), the shared no-matches row), `:48-113` (`FestivalDetailView`: the facts card, "Bring this" and its rows, the prize shop (ASV-509), "Shop" and its rows, "Tips" in one card; every part only when it has content), `:115-137` (`FestivalCard`), `:139-193` (`FestivalBringRowView`: one stop whose activation is the box, custom actions "Mark done" / "Mark not done" then "Open <item>" per chip, input labels the heading and each "Open <item>"), `:195-207` (`FestivalChip`: at least 44 pt, its name, a tap opens the item), `:328-364` (`FestivalFlow`, the chips' wrapping layout); `CalendarFeature.swift:113-130` (`makeFestivals`, `makeFestivalDetail` nil for an unknown id), `:165-219` (bars "Festivals" / the festival's name, each with the farm line; back titles; re-read on appearance); `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:668-673` (Today's `openFestival` pushes the detail), `:2161-2167` (a `festival` search result opens its detail, an unknown id the Festivals list). Not a `ReportableScreen`. Tests: `FestivalScreenTests.swift:16` `testTheListComposesItsHeaderAndRowsAndARowOpens`, `:44` `testTheNoMatchesRowIsTheSharedOneAndClearsTheSearch`, `:60` `testTheDetailComposesEveryPartAndEachControlActs`, `:104` `testABringChipIsDrawnForTouchAtLeast44PointsWithItsNameAndActs`; `Packages/AppShell/Tests/AppShellTests/FestivalsWiringTests.swift:18` `testTheFestivalsRowPushesTheListAndEachRowItsOwnDetail`, `:39` `testTheLuausDayOpensItsDetailWithTheBringChecklist`; `SearchTests.swift:776` `testALuauSearchOpensTheFestivalsDetail`, `:793` `testEveryFestivalOpensItsOwnDetail`, `:807` `testAFestivalNoLongerInTheTablesFallsBackToTheFestivalList`; `TodayScreenWiringTests.swift:148` `testAFestivalRowPushesItsDetail`.

## Scope

- `ui/calendar/FestivalsListScreen.kt` (new): bar "Festivals" + the farm line (no co-op chrome: a pushed page); `StardewListScreen` with "Search festivals", "Sort & filter" (`StardewFilterSheet` over ASV-502's menu), the rows (one merged node, content description "<name>, <subtitle>", at least 44 dp, a tap opens `CalendarRoutes.festival(tab, id)`), `StardewListEmptyState` (a tap calls `resolve`). Header-only while loading.
- `ui/calendar/FestivalDetailScreen.kt` (new): bar = the festival's name + the farm line, no chrome; the facts in one `StardewFactCard`; "Bring this" plank and rows (a box toggled through `launchEdit` (A13), stays on the page (A12); custom accessibility actions "Mark done" / "Mark not done" and "Open <item>"; the chips in a `FlowRow`, each at least 44 dp, opening the item page); "Shop" plank and rows (each opens its item); "Tips" in one card. The prize shop slot is left for ASV-509.
- `ui/calendar/CalendarRoutes.kt` (edit): the `festivals` destination renders the list; `festival/{id}` renders the page with a `FestivalDetailModel` per back-stack entry (A22) keyed on the farm id (A13); an id the tables do not hold draws the Festivals list in place on that route (iOS search falls back to the list, `:2161-2167`). Both on every tab (Today and search push from their own tabs).

## Out of scope

- The prize shop section (ASV-509, same files after this). The route builders, `SearchRouting`'s and Today's calls (ASV-500).

**Files:** new `ui/calendar/{FestivalsListScreen,FestivalDetailScreen}.kt`; edit `ui/calendar/CalendarRoutes.kt`; tests new `test/…/ui/calendar/{FestivalScreenTest,FestivalScreenshotTest}.kt`; goldens `calendar_festivals_light.png`, `calendar_festivals_dark.png`, `calendar_festival_detail_light.png`, `calendar_festival_detail_dark.png`. About 480 lines.

## Acceptance criteria

- [ ] `FestivalScreenTest` (Robolectric, `RoomTestDb`): `theListComposesItsHeaderAndRowsAndARowOpens` (the search field's placeholder "Search festivals"; "Sort & filter" opens the sheet; each row's node "<name>, <subtitle>", at least 44 dp; Luau → `ShellNavigator.currentRoute()` = `tab/Explore/festival/luau`), `theNoMatchesRowIsTheSharedOneAndClearsTheSearch`, `theDetailComposesEveryPartAndEachControlActs` (Egg Festival: one facts node holding "9am–2pm"; "Bring this", "Shop", "Tips"; the bring row's actions "Mark done", "Open Strawberry Seeds"; a tap checks it and it stays drawn; each stock row opens its item route), `aBringChipIsDrawnForTouchAtLeast44DpWithItsNameAndActs`.
- [ ] Same test: `theFestivalsRowPushesTheListAndEachRowItsOwnDetail` (from the Calendar, every real festival's row pushes `festival/<id>` and its bar is its name), `theLuausDaysRowOpensItsDetailWithTheBringChecklist` (Calendar → "Next season" → day 11 → the "Luau" row → bar "Luau", one bring row), `aLuauSearchOpensTheFestivalsDetail` (search "luau" on Explore → `tab/Explore/festival/luau`, bar "Luau"), `everyFestivalOpensItsOwnDetail` (11 real festivals), `aFestivalNoLongerInTheTablesFallsBackToTheFestivalList` (`festival/nobody` draws the bar "Festivals"), `aFestivalRowOnTodayPushesItsDetail` (Today on Spring 13 → the Egg Festival row → `tab/Today/festival/egg-festival`, bar "Egg Festival").
- [ ] Goldens `calendar_festivals_{light,dark}.png` (Spring 1, Year 1) and `calendar_festival_detail_{light,dark}.png` (the Luau, Summer 1, Year 1), exact on Linux.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 470 iOS lines: `FestivalViews.swift:10-208,328-364` 236, `CalendarFeature.swift:113-130,165-219` 73, `FestivalScreenTests.swift:16-118` 103, `FestivalsWiringTests.swift:16-52` 37, `SearchTests.swift:776-813` 38, `TodayScreenWiringTests.swift:147-155` 9. | Budget (PROCESS). |
| `FestivalScreenTests.swift:159-234` (the hosting harness): not ported. | UIKit accessibility plumbing; Compose tests read semantics nodes. |
| The festival pages carry no co-op chrome. | iOS mounts `coopScoped` on the Calendar root only (`AppShellCoordinator.swift:579-582`); brief "Co-op": pushed pages carry no switcher. |
| An unknown festival id on `festival/{id}` draws the list in place. | iOS falls back to the list for a stale search result; ASV-471 drew its fallback the same way on its own route. |
| The bring box stays on the page (A12). | iOS `toggle` reloads in place. |

## Close-out

(Implementer fills.)
