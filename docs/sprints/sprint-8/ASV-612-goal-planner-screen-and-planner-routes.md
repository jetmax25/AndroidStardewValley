# ASV-612: Build the Goal Planner screen and open both planner hub rows

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-600, ASV-611, ASV-602 (`ShellNavigator.openPro()`; `ShellHubsTest.kt`, `ShellActivityTest.kt`) |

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

- [ ] `ShellHubsTest.farmHub_rowsOpenTheirRoutes_andThePlannersStayComingSoon` is replaced by one asserting rows 9 and 10 open `tab/Farm/goalPlanner` and `tab/Farm/cropPlanner` (authorised change of an existing test).
- [ ] `GoalPlannerScreenTest` ports the 4 cases of `GoalPlannerScreenTests.swift` (title; free player sees the lock naming Goal planner and Unlock Pro calls `onShowPaywall`; new goal offers deadline and Plan it; every part composes, controls act, rows ≥ 44 dp) and, over a real farm, `plannedParsnipBoxLeavesTheScreen`, which fails if the route, model or check-off is unwired.
- [ ] `GoalPlannerScreenTest.aPurchaseUnlocksTheOpenScreen`.
- [ ] Goldens committed: locked, not planned, planned with all section kinds (light only per the existing golden convention), and 200% font size.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Routes live on every tab's graph. | `farmDestinations` convention. |
| One ticket owns planner routing; ASV-616/617 only fill their own files. | Keeps them parallel, no shared edits. |

## Close-out

(Implementer fills: commit, test counts, deviations, follow-ups added to BACKLOG.)
