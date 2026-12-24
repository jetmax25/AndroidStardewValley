# ASV-612: Build the Goal Planner screen and open both planner hub rows

| Status | Layer | Depends on |
|--------|-------|------------|
| done (#400) | ui | ASV-600, ASV-611, ASV-602 (`ShellNavigator.openPro()`; `ShellHubsTest.kt`, `ShellActivityTest.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Goal planner

**iOS reference (at `034ccf35`):**
- `Packages/GoalPlannerFeature/Sources/GoalPlannerFeature/GoalPlannerView.swift` (212 lines): body 16-95, `deadlineCard` 97-145, `GoalRowView` 147-170.
- `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:268-272` (hub rows), 1306-1325 (screen factories).
- Tests: `.../GoalPlannerScreenTests.swift`, `GoalPlannerScreenWiringTests.swift`.

## Scope

- **Planner routing, once for both planners.** New `…/ui/planner/PlannerRoutes.kt` (`<tab>/goalPlanner`, `<tab>/cropPlanner`, `<tab>/cropPlanner/seasonPlan`, `<tab>/cropPlanner/layout`) and `plannerDestinations(tab, deps, isPro, onShowPaywall)`, registered on every tab by `farmDestinations`. `isPro` is a `Flow<Boolean>` and `onShowPaywall` a `() -> Unit`; `rememberFarmDependencies` supplies `isPro = ProEntitlement.get(context).isPro` and `onShowPaywall = navigator::openPro` (two new `FarmDependencies` fields, default `flowOf(false)` and no-op). `FarmHubRoute.GoalPlanner` and `CropPlanner` return their routes.
- Placeholders for the other two tickets, each in its own file: `…/ui/planner/SeasonPlanDestinations.kt` (the root and season plan routes, Coming soon until ASV-616) and `…/ui/planner/FarmLayoutDestinations.kt` (layout route, until ASV-617).
- **`…/ui/goals/GoalPlannerScreen.kt`** over `GoalPlannerModel`, shell only (D11). Bar: "Goal Planner", farm name subtitle; reload on each resume. The whole body is `StardewProGate(isPro, "Goal planner", onShowPaywall)`. A `LazyColumn`: the "Goal" menu (`StardewMenuButton`) in a card; "Loading plan…" row while loading. Kind not planned: the "Not planned yet…" row, the deadline card (season menu and a "Deadline year: N" `StardewStepperCard`, 1…99) only for Community Center, and a "Plan it" `StardewPromoButton`. Planned: the editable deadline card (Community Center) or the deadline text row ("By {deadline}" / "No deadline: planned over the next four seasons."), "Remove goal" (no confirmation, as iOS), then a plank per section, or "Everything on this goal is done.". Checkable row: checkbox row (item sprite, body opens the item, box checks off); not checkable with an item: opening row; else static row. Rows ≥ 44 dp.
- One TalkBack stop per row; only checkable rows have the box action "Mark done". Test tags as iOS: `goal.picker`, `goal.loading`, `goal.start`, `goal.remove`, `goal.deadline.season`, `goal.deadline.year`, `goal.section.<English title>`, `goal.row.<kind>.<id>`, `goal.done`. Lazy keys are unique per section and row id.
- No player switcher (iOS `CoopScreen` has no planner).

## Out of scope

- Today's goal section (ASV-613). Crop Planner screens (ASV-616, ASV-617). Search entries (iOS has none for planners). Old View screens.

**Files:** new `…/ui/planner/{PlannerRoutes,SeasonPlanDestinations,FarmLayoutDestinations}.kt`, `…/ui/goals/{GoalPlannerScreen,GoalPlannerDestinations}.kt`, tests `app/src/test/java/com/pickledgames/stardewvalleyguide/ui/goals/{GoalPlannerScreenTest,GoalPlannerScreenshotTest}.kt` and goldens; edit `…/ui/farm/FarmNavGraph.kt`, `…/ui/shell/ShellHubs.kt` (KDoc on the Coming soon rows), `app/src/test/java/com/pickledgames/stardewvalleyguide/ui/shell/ShellHubsTest.kt`, `app/src/testDebug/java/com/pickledgames/stardewvalleyguide/ui/shell/ShellActivityTest.kt` (its "Coming soon" case for the two planner rows).

## Acceptance criteria

- [x] `ShellHubsTest.farmHub_rowsOpenTheirRoutes_andThePlannersStayComingSoon` is replaced by one asserting rows 9 and 10 open `tab/Farm/goalPlanner` and `tab/Farm/cropPlanner` (authorised change of an existing test).
- [x] `GoalPlannerScreenTest` ports the 4 cases of `GoalPlannerScreenTests.swift` (title; free player sees the lock naming Goal planner and Unlock Pro calls `onShowPaywall`; new goal offers deadline and Plan it; every part composes, controls act, rows ≥ 44 dp) and, over a real farm, `plannedParsnipBoxLeavesTheScreen`, which fails if the route, model or check-off is unwired.
- [x] `GoalPlannerScreenTest.aPurchaseUnlocksTheOpenScreen`.
- [x] Goldens committed: locked, not planned, planned with all section kinds (light only per the existing golden convention), and 200% font size.
- [x] Validate command green (`.claude/sprint-config.json`): CI run 51467976757 passed on `59603238`, the head merged as #400 (ticked at the sprint close). It passed on its second attempt.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Routes live on every tab's graph. | `farmDestinations` convention. |
| One ticket owns planner routing; ASV-616/617 only fill their own files. | Keeps them parallel, no shared edits. |
| `plannerDestinations(tab, deps)`, without the Scope's `isPro` and `onShowPaywall` parameters: screens read `deps(tab).isPro` and `deps(tab).onShowPaywall`. | The Scope also puts both on `FarmDependencies`, which exists only inside a destination; passing them at graph-build time would need shell edits and a second source. The contract for ASV-616/617 is in `PlannerRoutes.kt`'s KDoc. |
| `FarmDependencies.isPro` is a `StateFlow<Boolean>` (default `MutableStateFlow(false)`), not `Flow` / `flowOf(false)`. | ASV-611's review: an owner never sees the lock flash. |
| `FarmHubRoute.route` returns a non-null `String`. | Every row now has a route. |
| The shell's openers are held in the screen's own `ViewModel` (`GoalPlannerScreenHolder`); it and the model holder are remembered once per screen. "Loading plan…" shows while `isLoading && !hasLoaded` (ASV-613's state field). | A14, A22. A farm switch under the open screen is a first load again. A first load that fails shows the not-planned screen (the model's state says neither loading nor loaded). |
| `ui/shell/StardewShell.kt`, outside the Files line: one KDoc sentence that named the planners as Coming soon. | It would have been wrong after this ticket. |
| A repeated requirement id in a section (Construction Bundle's two Wood slots) gets its occurrence number in the lazy key; test tags stay as iOS. | A duplicate lazy key crashes the list. |
| The menus read "Goal: Community Center" and "Deadline season: Winter". | `StardewMenuButton` draws only its title; as Farm Settings' menus. |

## Close-out

- Branch `parity/ASV-612-goal-planner-screen`.
- Tests: `GoalPlannerScreenTest` (19), `GoalPlannerScreenshotTest` (4 goldens), `ShellHubsTest` (the replaced case), `ShellActivityTest` (the Coming soon case now on Crop Planner; new `goalPlannerRow_opensTheLockedPlanner_andUnlockProOpensTheProPage`).
- Proven to fail by breaking the code:

| Break | Test that failed |
|---|---|
| `GoalData` without the player | the farmhand case |
| openers unset; paywall unset | the controls case; the locked case |
| gate always open | the locked and purchase cases |
| no reload on resume | the box-ticked-elsewhere case |
| loading ignores `hasLoaded` | the first-load-and-reload case |
| a holder flag in place of `hasLoaded` | the farm-switch case |
| Plan it unwired; check-off unwired; another bar title | the new-goal case; `plannedParsnipBoxLeavesTheScreen`; the title case and the 4 goldens |
| `scope.launch` for `launchEdit` | leaving-at-once: Plan it, deadline change, Remove goal |
| `scope.launch` and `GoalCheckOff` without `NonCancellable` (either alone keeps it) | leaving-at-once: check-off |
| deadline edit, Goal menu, no-deadline text, done text unwired | their four cases |
| model built in `remember`, not the `ViewModel` | the restored-screen case |
| no "not in season yet" note | `planned` (screenshot test) |
| Crop Planner on another route; paywall opener unwired | `ShellHubsTest`; the shell activity case |

- Files outside the ticket's list: `ui/shell/StardewShell.kt` (in Decisions).
- Local runs: `assembleDebug`, `lintDebug`, the goals, shell, today, farm, pro and route test classes, `verifyRoborazziDebug` for them and the Python checks; the full validate command is CI's.
- Follow-ups: quick taps on the year stepper can each step from the value drawn before the reload.

Close-out fix from the reviews: the "Goal" and deadline season menus name their value in the title only, so TalkBack says it once. `GoalPlannerScreenTest.eachMenuSaysItsValueOnce`, seen failing with the Goal menu's state put back.
