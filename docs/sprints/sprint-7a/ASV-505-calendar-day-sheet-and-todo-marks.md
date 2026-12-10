# ASV-505: Port the Calendar's day sheet and its to-do marks

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-504 (`calendar/CalendarModel.kt`, `test/…/calendar/CalendarTestBed.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Calendar + festivals
**iOS reference (at `034ccf35`):** `Packages/CalendarFeature/Sources/CalendarFeature/CalendarEntry.swift:47` (`case todo(id:title:)`), `:59` (its kind `.todo`); `CalendarViewModel.swift:37-64` (`CalendarDaySheet`: `Row(title, subtitle, target: villager / item / festival)`, title "Spring 4 · Monday", facts, "Nothing on this day"), `:160-175` (`day(…)` and `withTodos`: the farm's to-dos due that day appended last while `filter.todo` is on), `:228-289` (`select(day)`, `open(upcoming)`, `perform` closes the sheet then opens the villager, the recipe's item or the festival; `sheet(for:)`: a birthday, a named recipe and (with a festival opener) a festival are rows, the festival's subtitle its location; closures, a to-do, a rerun, the Bookseller, the cart, Krobus and the Night Market are facts, "<name> · <note>"; `closureFact` "<shop> closed · <the day's dated note> · <the shop's note>"), `:309-320` (`note(of:)`: "An earlier recipe, chosen at random", "One of the season's possible days; the visit days are random", the recurring event's own note); `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:584-614` (`calendarDeps`; `todosDue` :610-612), `:616-619` (`todosDue(on:)` = `todoStore.dueOn(date.absoluteDay)` as `CalendarTodo(id, title)`). Tests: `CalendarViewModelTests.swift:67` `testHidingAKindRemovesItsIconsFromEveryCellAndItsRowsFromTheSheet`, `:137` `testABirthdayRowShowsTheVillagerAndARecipeRowOpensItsItem`, `:153` `testARerunAndAFestivalWithoutItsDetailAreFactsNotRows`, `:198` `testAClosureShowsItsShopsNoteAndTheDaysNote`, `:213` `testFridaysAndSundaysDrawTheCart`, `:223` `testUpcomingListsTheNextSevenDaysThatHaveSomethingOn`; `CalendarTodoTests.swift:26` `testTheDaysWithTodosDueCarryTheTodoKindAndNoOtherDayDoes`, `:34` `testACellsVoiceOverLabelNamesEachTodo`, `:43` `testTappingTheDayListsItsTodos`, `:52` `testUpcomingSevenDaysListsADueTodo`, `:63` `testACompletedTodoLosesItsMark`, `:79` `testHideTodosTakesTheMarksAwayAndIsSavedUnderFilterTodo`, `:95` `testTheFilterSheetHasATodosSection`, `:103` `testATodoIsMarkedOnlyInItsOwnYear`; `CalendarScreenTests.swift:304` `testTheRealCartAndTheBlacksmithsQualifiedClosure` (a model test over the real tables); `Packages/AppShell/Tests/AppShellTests/TodoLinkWiringTests.swift:108` `testATodoDueSummer9MarksTheCalendarUntilItIsDone`.

## Scope

- `…/calendar/CalendarEntry.kt` (edit): `CalendarEntry.Todo(id, title)` (kind `TODO`, added by ASV-501).
- `…/today/FarmTodayDataSource.kt` (edit; the exhaustive `when (entry)` at :198-211 on `c3204d5b`; ASV-534 edits the same file after this ticket): `is CalendarEntry.Todo -> Unit` (the engine never makes one; the branch only keeps the `when` exhaustive). Nothing else in the file changes.
- `…/calendar/CalendarModel.kt` (ASV-504's file, edit): `CalendarDaySheet` and its `Row` / `Target`; `daySheet: StateFlow<CalendarDaySheet?>`, `select(day)`, `open(upcoming)`, `closeSheet()`, `perform(row)` (closes, then `showVillager(id)`, `openItem(id)`, or `showFestival(id)`: callbacks the route wires, `showFestival` nullable as iOS's); the open sheet is rebuilt on every reload (a hidden kind leaves it at once); `todosDue: suspend (Season, Int, Int) -> List<CalendarTodo>` applied to every cell, upcoming day and sheet while `filter.todo` is on; the model re-reads when the farm's to-dos change.
- `…/calendar/CalendarTodos.kt` (new): `calendarTodosDue(todoStore: TodoStore): suspend (Season, Int, Int) -> List<CalendarTodo>` = `todoStore.dueOn(FarmDate(day, season, year).absoluteDay)` mapped to `CalendarTodo(id, title)` (iOS `todosDue(on:)`; `notes/TodoStore.kt:176` `dueOn(day)`; `farm/FarmDate.kt:29` `absoluteDay`), and the flow the model watches (`TodoStore.todos()`, `TodoStore.kt:80`). Reads only: ticking a to-do stays Notes & To-dos' box (iOS `sheet(for:)` `.todo` case).

## Out of scope

- The screen and the sheet's drawing (ASV-506, ASV-507). Writing to-dos.

**Files:** edit `…/calendar/{CalendarModel,CalendarEntry}.kt`, `…/today/FarmTodayDataSource.kt`, `test/…/calendar/CalendarTestBed.kt`; new `…/calendar/CalendarTodos.kt`; tests new `test/…/calendar/{CalendarDaySheetTest,CalendarTodoTest}.kt`. About 330 lines.

## Acceptance criteria

- [ ] `CalendarDaySheetTest` (the ASV-504 test bed): `hidingAKindRemovesItsIconsFromEveryCellAndItsRowsFromTheSheet`, `aBirthdayRowShowsTheVillagerAndARecipeRowOpensItsItem` (the sheet is closed after `perform`), `aRerunAndAFestivalWithoutItsDetailAreFactsNotRows` (no festival opener: "shut-fest" is a fact; with one: a row, subtitle "Town"), `aClosureShowsItsShopsNoteAndTheDaysNote`, `fridaysAndSundaysDrawTheCart`, `upcomingListsTheNextSevenDaysThatHaveSomethingOn`; over the real tables: `theRealCartAndTheBlacksmithsQualifiedClosure` (Spring 5 facts hold "Blacksmith closed · The Friday closure starts only after the Community Center is restored." and a line starting "Traveling Cart · Parked in Cindersap Forest"; with no festival opener, Summer 11's first fact is "Luau").
- [ ] `CalendarTodoTest` (a fixed `todosDue`, as iOS's bed): `theDaysWithTodosDueCarryTheTodoKindAndNoOtherDayDoes`, `aCellsVoiceOverLabelNamesEachTodo` (iOS "VoiceOver label" is the cell's content description), `tappingTheDayListsItsTodos`, `upcomingSevenDaysListsADueTodo`, `aCompletedTodoLosesItsMark`, `hideTodosTakesTheMarksAwayAndIsSavedUnderFilterTodo` (`{"filter.todo": "off"}`, then `{}`), `theFilterSheetHasATodosSection`, `aTodoIsMarkedOnlyInItsOwnYear`.
- [ ] Same test over a real `TodoStore` (`RoomTestDb`): `aTodoDueSummer9MarksTheCalendarUntilItIsDone` (a to-do due Summer 9 marks cell 9 and the label holds "To-do: Buy melon seeds"; once toggled done the mark goes).
- [ ] Every existing `today/` test stays green (`./gradlew testDebugUnitTest`).
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 360 iOS lines: `CalendarEntry.swift:47,59` 2, `CalendarViewModel.swift:37-64,160-175,228-289,309-320` about 120, `AppShellCoordinator.swift:610-619` 10, `CalendarViewModelTests.swift:67-89,137-173,198-244` about 107, `CalendarTodoTests.swift` 109, `CalendarScreenTests.swift:299-325` 27, `TodoLinkWiringTests.swift:106-131` 26. | Budget (PROCESS). |
| `testTheRealCartAndTheBlacksmithsQualifiedClosure` is ported here, not with the screens. | Its body is the model's (`days(showing:)`, `select`, `daySheet.facts`); iOS files it under `CalendarScreenTests.swift` only. Its last assertion (iOS's model has no festival opener there, so the Luau is the first fact) is ported as iOS wrote it: no opener, first fact "Luau". |
| `CalendarEntry.Todo` and the `FarmTodayDataSource.kt` branch land here; ASV-534 (BACKLOG 13.3.4) edits `today/FarmTodayDataSource.kt` after this ticket (orchestrator's ordering: the backlog ticket waits, so the Calendar lane is not held behind ASV-534's six dependencies). | One owner per file per stage. |
| `TodoLinkWiringTests.swift:108`'s check-off count (`adHooks.checkOffs`) is not asserted. | Android has no ad hook until S8 (as ASV-471); the to-do toggle is Notes & To-dos' code. |
| The model re-reads on a to-do change rather than on the screen's appearance. | iOS reloads on `viewWillAppear` (`CalendarFeature.swift:153-160`); Android observes `TodoStore.todos()`. |

## Close-out

(Implementer fills.)
