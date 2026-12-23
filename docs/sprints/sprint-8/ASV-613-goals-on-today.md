# ASV-613: Show today's goal items on Today for Pro farms

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-600, ASV-611 |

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

- [ ] `TodayGoalsTest.sectionIsEmptyWhenNotProAndAppearsOnUnlock`, `noGoalMeansNoSection`, `goalBoxLeavesTodayAndThePlan` (fails if Today's goals are not wired), `sixItemsShowFiveAndOneMore`, `goalsComeOldestFirst`.
- [ ] Existing Today tests and goldens pass unchanged.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Pro is a parameter, not read inside the data source. | iOS checks Pro in the host; keeps this independent of ASV-600. |

## Close-out

(Implementer fills: commit, test counts, deviations, follow-ups added to BACKLOG.)
