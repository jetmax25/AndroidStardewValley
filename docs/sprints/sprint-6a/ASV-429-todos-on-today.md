# ASV-429: Show to-dos on Today, tick them there and open their editor

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-418 (`FarmTodayDataSource.kt`), ASV-426, ASV-428 (editor route) |

**Parity row:** `docs/parity/MATRIX.md` → Notes & to-dos; Today (to-dos, MATRIX Today row note)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:655-667` (Today's `toggleTodo` → `todoStore.toggleDone`; `openTodo` → `pushTodoEditor`), `:1383-1386` (`pushTodoEditor`), `:1839-1870` (`openTodoEntries`: open to-dos ranked overdue, due today, the rest, stable within a rank; `linkedItem` only when `linkedEntityId` resolves to an item; `isUnanchoredDue` :1866, a never-ticked repeat due today and every period after), `AppShellTodayDataSource.swift:149-155` (`todos(on:)` → `TodayTodo`); `Packages/TodayFeature/Sources/TodayFeature/TodayViewModel.swift:163-169` (a linked item opens its page, anything else, `bundle:` and `quest:` links included, opens the editor); tests `AppShellTests/TodayDataSourceWiringTests.swift` (`testOverdueAndDueToDosAppearAndADoneOneDoesNot`), `TodoLinkWiringTests.swift` (`testTodaysTodoBodyOpensTheEditorAndIsNoCheckOff`), `NotesTodosCheckOffTests.swift` (`testEveryRealBoxTapOfAReopenedTodoGivesTheSameFeedback`).

## Scope

- `today/FarmTodayDataSource.kt` `todos(day)` (now `= emptyList()`, about line 217): `openTodoEntries` and `isUnanchoredDue` ported over `TodoStore` (ASV-426), each as `TodayTodo` (`today/TodaySnapshot.kt:103`) with `linkedItem` resolved through the item graph, inside the file's `safely(...)` guard. Today's aggregator, section and strings already exist (`TodaySection.Todos`, `TodayViewModel.toggleTodo` :210 and `openTodoRow` :232).
- `ui/today/TodayRoute.kt`: `toggleTodo = {}` (about line 141) calls `TodoStore.toggleDone` for the current farm; `openTodo` already pushes `todo/{id}` (ASV-400) and now lands on ASV-428's editor.

## Out of scope

- The co-op switcher on Today (ASV-411, after this). Calendar marks (S7). Goals (S8).

**Files:** `today/FarmTodayDataSource.kt` (after ASV-418), `ui/today/TodayRoute.kt` (after ASV-400); tests `test/…/today/FarmTodayDataSourceTest.kt` (added cases), `test/…/ui/today/TodayTodosTest.kt` (new). About 300 lines.

## Acceptance criteria

- [ ] `FarmTodayDataSourceTest` ports `testOverdueAndDueToDosAppearAndADoneOneDoesNot`; ranks overdue, due today, then the rest; a never-ticked weekly to-do shows today and seven days later; a `(O)24` link has `linkedItem` Parsnip, a `bundle:` link none.
- [ ] `TodayTodosTest` (`RoomTestDb`): ports `testTodaysTodoBodyOpensTheEditorAndIsNoCheckOff` (the body lands on `tab/Today/todo/<id>`, `ShellNavigator.currentRoute()`, and writes no flag) and `testEveryRealBoxTapOfAReopenedTodoGivesTheSameFeedback`; the box tick writes the completion day and the row leaves Today.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| A `bundle:` or `quest:` link opens the editor from Today, not its page, as iOS. | D1 (`TodayViewModel.swift:163-169`). |

## Close-out

(Implementer fills.)
