# ASV-613: Show today's goal items on Today for Pro farms

| Status | Layer | Depends on |
|--------|-------|------------|
| done (#397) | logic | ASV-600, ASV-611 |

**Parity row:** `docs/parity/MATRIX.md` → Goal planner

**iOS reference (at `034ccf35`):**
- `Packages/AppShell/Sources/AppShell/AppShellTodayDataSource.swift:155-195` (`goalItems`), the Pro check is the host's.
- `GoalPlannerScreenWiringTests`: `testTodaysGoalSectionIsEmptyWhenNotProAndAppearsOnUnlock`, `testNoGoalMeansNoGoalSection`, `testTodaysGoalBoxLeavesTodayAndThePlan`.

## Scope

The Today UI for goals already exists ("Goal: today", first 5 rows, "{n} more in the Goal Planner", subtitle "{goal} · {group}", `ui/today/TodaySections.kt`). Only the data is missing:

- `today/FarmTodayDataSource.goalItems(day)` (replace the empty stub and its comment): no items unless Pro and the farm has a goal; for each goal, oldest first, `GoalPlanner.todayItems` of its plan for `day`, mapped to `TodayGoalItem(goalKind raw, goalTitle, id, title, group = groupText, item)`. Pro arrives as a constructor parameter (`isPro: Boolean`, default false). A read failure empties this section only.
- `ui/today/TodayRoute.kt`: `todayDependencies` takes `isPro: Flow<Boolean>` from ASV-600, passes its current value into each day load, and implements `toggleGoalItem` with `GoalCheckOff` (viewed player at write time). Remove the "no store yet" comments.
- `today/TodayViewModel.kt`: `TodayDependencies.isPro: Flow<Boolean> = flowOf(false)`; a change of it reloads the day (as a player switch does), so a purchase shows the section without leaving Today.
- Goal edits also repaint Today: the resume reload already covers this; add nothing else.

## Out of scope

- Widgets and reminders (other groups). The check-off hook.

**Files:** edit `…/today/FarmTodayDataSource.kt`, `…/today/TodayViewModel.kt`, `…/ui/today/TodayRoute.kt`; new test `app/src/test/java/com/pickledgames/stardewvalleyguide/ui/today/TodayGoalsTest.kt`.

## Acceptance criteria

- [x] `TodayGoalsTest.sectionIsEmptyWhenNotProAndAppearsOnUnlock`, `noGoalMeansNoSection`, `goalBoxLeavesTodayAndThePlan` (fails if Today's goals are not wired), `sixItemsShowFiveAndOneMore`, `goalsComeOldestFirst`.
- [x] Existing Today tests and goldens pass unchanged.
- [x] Validate command green (`.claude/sprint-config.json`): CI run 51447685570 passed on `37cc1ac6`, the head merged as #397 (ticked at the sprint close). It passed on its second attempt.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Pro is a parameter, not read inside the data source. | iOS checks Pro in the host; keeps this independent of ASV-600. |
| `FarmTodayDataSource`, `loadTodayDay` and `todayDependencies` take a `ChecklistPlayer`; the route passes `ChecklistPlayer(environment.coop)`. | `GoalData` and `GoalCheckOff` default to the host, so a farmhand would see and tick the host's rows. |
| Goals are planned as of the day loaded, inside `withContext(buildDispatcher)`. | iOS `goalItems(_:on:)`; `gather` runs on the main thread (R44). |
| The stored-record-to-plan loop is `storedGoalPlans` in `goals/GoalPlannerModel.kt`, used by the model and by Today. | One loop, not two. |
| `toggleGoalItem` runs `NonCancellable` from the stored-farm read on. | A13: the read before the check-off must not drop the tick either. |
| ASV-611 review carries done here: a failed first load ends "loading"; `GoalPlannerState.hasLoaded`; a failed milestone read no longer loses the tick (`GoalCheckOff` takes `bundleRows`, a test seam). | Asked for in the dispatch; ASV-612 needs `hasLoaded`. |
| Files outside the Files line: `goals/GoalPlannerModel.kt`, `goals/GoalCheckOff.kt`, `goals/GoalPlannerModelTest.kt`, `goals/GoalDataTest.kt`. | The shared loop and the carries above. |

## Close-out

Implemented on `parity/ASV-613-goals-on-today` (the PR's head).

Tests: `TodayGoalsTest` (8, new), `GoalPlannerModelTest` (+4), `GoalDataTest` (+2). The five named cases are in `TodayGoalsTest`, plus: a farmhand's rows are read and ticked as theirs, planning is off the main thread, a failed goal read empties only this section.

Proven to fail by breaking the code once, then restored:

| Break | Failed |
|---|---|
| "loading" ignores a failed load | `aFailedFirstLoadStopsLoading` |
| `collect` for `collectLatest` | `aSupersededLoadIsDropped` |
| `GoalCheckOff` rethrows the milestone read | `aFailedMilestoneReadStillTicksTheSlot` |
| `GoalData` reads the host | `aViewedFarmhandsProgressIsTheirOwn`, `aFarmhandsGoalItemsAreReadAndTickedAsTheirs` |
| no Pro check | `sectionIsEmptyWhenNotProAndAppearsOnUnlock` |
| goals sorted by kind | `goalsComeOldestFirst` |
| planning not moved off main | `goalPlanningIsOffTheMainThread` |
| goal read failure rethrown | `aFailedGoalReadEmptiesOnlyThisSection` |
| `hasLoaded` always false | `hasLoadedTurnsTrueWithTheFirstPlansAndStaysThroughAReload` |
| player not watched | `aChangeOfPlayerLoadsThePlansAgain` |
| a default goal when none is stored | `noGoalMeansNoSection` |
| `toggleGoalItem` writes nothing | `goalBoxLeavesTodayAndThePlan` |
| five items per goal at most | `sixItemsShowFiveAndOneMore` |
| Pro read only once | `sectionIsEmptyWhenNotProAndAppearsOnUnlock` |

Follow-ups: Today plans with the screen's loop, so each day load also reads the goals' milestones, which Today does not draw.
