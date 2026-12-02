# ASV-344: Keep Schedule's filters across a tab switch and drop its filter mirror

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-331 (the session-filter signal), ASV-336 (`ui/villagers` lane order) |

**Backlog:** `docs/sprints/BACKLOG.md` 10.1.4, 10.2.4 (deleted from the backlog by the sprint-5 plan).
**Parity row:** `docs/parity/MATRIX.md` → Schedules (ticked; parity fix)
**iOS reference (at `034ccf35`):** `Packages/ScheduleFeature/Sources/ScheduleFeature/` (the screen keeps its season, weekday and weather while it is on the stack).

## Scope

- `ui/villagers/ScheduleScreen.kt`: season, weekday and weather are `rememberSaveable` (A13), so a tab switch or a rotation keeps them.
- Drop the `scheduleFilters` mirror (`ScheduleMetric.FILTERS_EXTRA`, `:131-132, 215`) and bump ASV-331's session-filter signal instead, so the open sheet redraws on the feature's own state.

## Out of scope

- Schedule layout at large text (10.5.2, S9).

## Acceptance criteria

- [x] `ScheduleScreenTest`: pick Fall, Tuesday, Rain; switch to Today and back: the same filters and rows show; recreate the activity: the same; the open sheet shows a filter change at once. Each fails on the old code.
- [x] `grep -n FILTERS_EXTRA app/src/main` finds nothing; `schedule_*` goldens unchanged.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Keep every choice the person makes (season, weekday, weather, Variants, world facts, search) in one `rememberSaveable` `ScheduleChoices`, not only season, weekday and weather. | iOS keeps its whole view model while the screen is on the stack; A13 names search text as screen-held state too. Leaving the screen (Back) still starts again from the farm. |
| The whole filter state is kept and put back (`ScheduleScreenModel.restore(filters, search)`), the farm date taken at push included (round 1 review of #186). Hearts and seen events are read again on each return. | iOS keeps its view model, farm date included, while the screen is on the stack, so Today's Next day leaves it as it was. Round 1 laid the kept season/weekday over a re-read date, which dropped the day of the month and changed the rows under unchanged pills. |
| A farm switch while a schedule waits on another tab is not handled (the kept state is keyed on the villager only). | iOS pops other tabs to their roots on a farm switch; Android has no equivalent yet (pre-existing). Logged as a follow-up in the PR. |
| The model, not the screen, calls `menu.refresh()` on each filter choice (and on `restore`); the search does not. | Same place as Crafting's session filters (ASV-331); the sheet redraws in the frame that draws the choice. |
| "At once" is tested with the frame clock paused: one frame after the tap the sheet shows Rain on. | The old mirror also redrew the sheet, a frame later (an effect wrote the options); one frame is what tells them apart. |
| ASV-331 carry-overs skipped: the `refresh()` never-calls-`onChange` test and the `StardewTrackerList` KDoc warning. | This ticket calls the menu but edits neither `ListDisplayOptionsMenu.kt` nor `StardewTrackerList.kt`; both stay for a ticket that owns those files. |
| Model tests added in `test/…/villagers/schedule/ScheduleScreenModelTest.kt` (every choice bumps `revision`; `restore`). | The refresh lives in `villagers/schedule/ScheduleScreenModel.kt`, which the Files line allows. |

## Close-out

- `…/ui/villagers/ScheduleScreen.kt`: `ScheduleChoices` (the whole `ScheduleFilters`, farm date included, and the search; + its `Saver`) held in `rememberSaveable` keyed on the villager, restored onto each load and updated from the model's state; the `FILTERS_EXTRA` mirror and its `LaunchedEffect` are gone.
- `…/villagers/schedule/ScheduleScreenModel.kt`: each filter choice calls `menu.refresh()`; new `restore(filters, search)`.
- `test/…/ui/villagers/ScheduleScreenTest.kt`: `aTabSwitchKeepsTheFiltersAndRows` (shell, Explore → Today → Explore), `aRecreatedActivityKeepsTheFiltersAndRows` (`StateRestorationTester`), `theOpenSheetShowsAFilterChangeAtOnce` (paused clock, one frame). All three fail on `origin/master`'s screen (rows reset to Wednesday; Rain not selected after one frame) and pass now. Review round 1: `aDayChangeDuringATabSwitchKeepsTheSameScreen` (Spring 11 on Explore, Today, Next day, Explore: still the day-11 card and Thu; fails on round 1's head `6babb08` with the any-other-day card), `backThenOpeningAgainResetsTheFilters` (real `popBackStack` then push again; replaces the composed-flag test, which could not fail), `theChoicesSaverRoundTripsEveryField` (facts, search, farm date).
- `test/…/villagers/schedule/ScheduleScreenModelTest.kt`: `everyFilterChoiceRefreshesTheMenu`, `restorePutsBackTheKeptFiltersAndTheirFarmDate`.
- `grep -n FILTERS_EXTRA app/src/main`: no match. `schedule_*` goldens unchanged (no PNG in the diff; `verifyRoborazziDebug` green).

Planned files: `…/ui/villagers/ScheduleScreen.kt` (and `villagers/schedule/*` if the metric lives there); `test/…/ui/villagers/ScheduleScreenTest.kt`. About 150 lines.
