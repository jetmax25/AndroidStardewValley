# ASV-569: Build the Cave Guide root and the Mines home screen

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | S7a-ASV-500 (`ui/caveguide/CaveGuideRoutes.kt` placeholders, `ui/explore/ExploreNavGraph.kt` `ExploreDependencies`), ASV-564 (`caveguide/MinesHomeModel.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Cave guide (co-op switcher, iOS `coopScoped`, `CoopScreen.CAVE_GUIDE`, `AppShellCoordinator.swift:476` at `034ccf35`)
**iOS reference (at `034ccf35`):** `Packages/CaveGuideFeature/Sources/CaveGuideFeature/CaveGuideFeature.swift:113-135` (`CaveGuideFeatureFactory`: title "Cave Guide", `Destination`, `rootRows` :122-128 "The Mines", "Skull Cavern", "Volcano Dungeon", "Forge", "Secret areas"), `:237-266` (the root pushes each row's screen on its own stack), `:271-307` (the Mines home: bar title "The Mines" with the farm line, read again on each appearance; the four Browse rows push their screens); `MinesViews.swift:10-39` (`CaveGuideMetric`, `CaveGuideRootView`), `:41-161` (`MinesHomeView`: closed banner, the progress card with the "Deepest floor reached: N" stepper 0…120, "Jump to elevator" menu ("Entrance", "Floor N"), progress bar with "37 / 120", "Dangerous mode" switch; the next-elevator line; "Next floors" plank with the new-area warning and five floor rows; "Recommended gear" plank (a row with an item opens it); "Browse" plank), `:163-308` (`MinesFloorRowView`: one accessibility element with the row's label and a named action per icon and monster; `MinesItemIconButton`, `MinesMonsterNameButton`, `CaveGuideFlow`); `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:468-477` (`makeCaveGuideScreen`: `coopScoped(.caveGuide, …)`), `:479-511` (`showMonster` pushes the monster's detail on the same stack), `:620-624` (an unknown id pushes nothing); `Packages/AppShell/Sources/AppShell/AppShellCoop.swift:63-64` (the six Cave Guide domains), `:82-85` (all shared, so the Shared badge, not the switcher). Tests ported: `Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/SkullCavernScreenTests.swift:58` `testActivatingEachRootRowPushesItsOwnScreen`; `MinesScreenTests.swift:87` `testTheFourBrowseRowsOpenTheirOwnScreens`, the rendered half of `:293` `testANextFloorRowIsOneElementWithACustomActionPerIconAndMonster`, `:321` `testAnItemIconIsA44PointTarget`, `:359` `testAMonsterNameButtonIsA44PointTarget`; `Packages/AppShell/Tests/AppShellTests/MonstersWiringTests.swift:101` `testACaveGuideMonsterNameOpensItsDetailOnTheSameStack`.

## Scope

- `ui/caveguide/CaveGuideRoutes.kt` (ASV-500's file; this ticket is the first of the chain ASV-569 → 570 → 571 → 574 → 578 → 579): add the route builders `mines(tab)` = `tab/<key>/caveGuide/mines`, `floors(tab)`, `treasure(tab)`, `finder(tab)`, `prep(tab)`, `skull(tab)`, `volcano(tab)`, `forge(tab)`, `secretAreas(tab)` (each `tab/<key>/caveGuide/<name>`), register Coming soon placeholders for the ones later tickets build, and replace the `caveGuide(tab)` and `mines(tab)` placeholders with the screens below. `caveGuide(tab)` and `floor(tab, area, floor)` keep ASV-500's patterns. S7a-ASV-500's `SprintSevenRoutesTest` asserts only the Cave Guide row's route and title, so it is not edited (7b LANES "Routes tests").
- `ui/caveguide/CaveGuideRootScreen.kt` (new): the five root rows, each pushing its route; bar `StardewBarTitle("Cave Guide", coop = rememberCoopChrome(CoopScreen.CAVE_GUIDE))` (`ui/shell/CoopScreens.kt:73`, `:104`): every domain is shared, so it draws the Shared badge. Pushed pages carry no co-op chrome (iOS mounts it on the root only).
- `ui/caveguide/MinesHomeScreen.kt` (new): the Mines home over `MinesHomeModel`, with the farm line (`rememberShellFarmName()`, `ui/shell/ShellFarmName.kt:18`). Stepper with `StardewStepperCard`, the elevator menu with `StardewMenuButton`, a progress bar, `StardewSwitch` for Dangerous mode; writes through `launchEdit` (`ui/design/StardewEdits.kt:23`); no go-back after a write (iOS stays). The model is held per entry (DECISIONS A18), keyed on the farm id.
- `ui/caveguide/MinesFloorRow.kt` (new): the floor row composable, one merged semantics node whose content description is the row's label and whose custom actions are the row's actions ("Open Copper Ore", "Show Normal Earth"); icon buttons and monster-name buttons at least 44 dp; monster names open `MonstersRoutes.monster(tab, id)` through `deps.push`, and only when the id is in the monster table (iOS pushes nothing for an unknown id). Item icons open `deps.openItem`.

## Out of scope

- The floor browser, treasure, floor route and the monster page hook (ASV-570); the finder and prep screens (ASV-571); Skull Cavern, Volcano, Forge and secret areas (ASV-574, 578, 579). The hub row itself (ASV-500).

**Files:** edited `…/ui/caveguide/CaveGuideRoutes.kt`; new `…/ui/caveguide/{CaveGuideRootScreen,MinesHomeScreen,MinesFloorRow}.kt`; tests `test/…/ui/caveguide/{CaveGuideRoutesTest,MinesHomeScreenTest,CaveGuideScreenshotTest}.kt` (new); `test/…/caveguide/MinesFixtures.kt` (edited: the shared `tables(items)`, `REAL`, `NAMES`, `MONSTERS`) with `MinesHomeModelTest.kt` and `FloorBrowserAndTreasureModelTest.kt` (edited: their copies removed); goldens `app/src/test/screenshots/caveguide_root_{light,dark}.png`, `caveguide_mines_{light,dark}.png`. About 520 lines.

## Acceptance criteria

- [x] `CaveGuideRoutesTest.activatingEachRootRowPushesItsOwnScreen`: the root lists "The Mines", "Skull Cavern", "Volcano Dungeon", "Forge", "Secret areas" in order; clicking each makes `ShellNavigator.currentRoute()` that row's route (on the Explore tab and on one other tab).
- [x] `CaveGuideRoutesTest.theFourBrowseRowsOpenTheirOwnScreens`: the Mines home's Browse rows "Floor browser", "Treasure", "Resource finder", "Prep checklist" each push their route.
- [x] `CaveGuideRoutesTest.aMonsterNameOpensItsDetailOnTheSameStack`: on the Mines home at floor 0, the "Show Green Slime" action pushes `MonstersRoutes.monster(tab, "green-slime")` on the same tab; an id missing from the table pushes nothing.
- [x] `MinesHomeScreenTest.theRootCarriesTheSharedBadgeAndAWriteAfterASwitchLandsOnTheFarm`: with co-op on and a farmhand viewed, the root's bar shows the Shared badge, not the switcher; the Mines home's "+" stores deepest floor 1 on `playerId ""`.
- [x] `MinesHomeScreenTest.aNextFloorRowIsOneElementWithAnActionPerIconAndMonster`: the row is one node whose description is the row's label; its custom actions are "Open Copper Ore" and "Show Normal Earth"; running "Open Copper Ore" opens `(O)378`.
- [x] `MinesHomeScreenTest.anItemIconIsA44dpTarget` and `aMonsterNameButtonIsA44dpTarget`: each at least 44 × 44 dp; the monster button's click shows the monster once.
- [x] `MinesHomeScreenTest.theStepperTheElevatorMenuAndTheSwitchWrite`: "+" twice from 35 (picked in "Jump to elevator") sets the stepper's state to "37" (the visible text "Deepest floor reached: 37" is in the goldens, not the semantics tree) and shows "37 / 120" and "Next elevator: floor 40 — 3 floors to go"; the Dangerous mode switch stores `"true"`; the bar reads "The Mines" with the farm's name.
- [x] Goldens `caveguide_root_light.png`, `caveguide_root_dark.png`, `caveguide_mines_light.png`, `caveguide_mines_dark.png` (Mines home at deepest 37 on the shipped tables) committed, from `CaveGuideScreenshotTest`.
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 470 iOS lines: `CaveGuideFeature.swift:113-135, 237-307` about 95, `MinesViews.swift:10-308` about 300, five cases about 75. | Budget. |
| All sub-route builders are added here at once, with placeholders, so the later screen tickets only replace a placeholder and each push in this ticket's tests has a real route. | One owner per file per stage: the chain edits the route file one ticket at a time. |
| Root rows push routes on the current tab's graph; the root is reached from the Explore hub row on every tab (ASV-500, DECISIONS A11/A18). | iOS pushes on the opener's stack. |
| A monster name checks the id against the monster table before pushing, so an unknown id pushes nothing (iOS `pushMonsterDetail`). | Without the check Android would push an empty monster page. |
| The iOS "one VoiceOver stop" tests become Compose semantics tests (merged node, custom actions); `accessibilityUserInputLabels` (Voice Control) has no Android equivalent and is not ported. | No Android API. |
| `Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/CaveGuideFeatureLocalizationTests.swift:38` `testItsCatalogHoldsTheKeysItsCodeAsksFor` and `:47` `testItsPluralKeysCarryOneAndOtherForms` are not ported: string catalogs and localization are D9 / S9; this sprint ships iOS's English strings. | DECISIONS D9. |
| Pushed pages show the farm line but no co-op chrome. | iOS `coopScoped` wraps the root only; `CaveGuideListHostingController` sets the farm line. |
| No Report button on the root or the Mines home (the sprint review asked for one "per rule 7"). | LANES rule 7 allows it only on iOS `ReportableScreen`s; none exists for the Cave Guide (`git grep ReportableScreen 034ccf35` over `Packages/CaveGuideFeature` and AppShell's sources). A test pins its absence. |
| The root shows no farm line; the Mines home does. | iOS `CaveGuideRootHostingController` sets only the title; `MinesHostingController` sets the farm line. |
| `MinesFixtures.kt` already existed (ASV-563); this ticket adds `tables(items)`, `REAL`, `NAMES` and `MONSTERS` to it and removes the copies from `MinesHomeModelTest` and `FloorBrowserAndTreasureModelTest`. All three are in Files. | Review note: dedupe the copied fixtures. |
| `showMonster = { MonstersRoutes.monster(tab, it) }` (ASV-564's note) only builds a route; the screen pushes it through `deps.push` inside `pushMonster`, after the monster-table check. | Review note. |
| The Mines home has no `menu.reload()` on return: `MinesHomeModel` has no saved list choices and its state is a flow over the store, so a write on a pushed page shows on Back. The lists (ASV-570, 571) call `model.menu.reload()` as `FestivalsListScreen` does. | iOS `viewModel.reload()` has nothing to re-read here. |
| The model is built on `rememberKeyedScope(farmId)`; its openers are set in a `DisposableEffect` and cleared by identity (A14, A22). The tables load once per visit through `rememberCaveGuideTables` (internal; ASV-570+ reuse it); a load failure logs and draws the bar alone. | Review note; LANES rule 6. |
| The stepper card's text "Deepest floor reached: N" is not in the semantics tree (`StardewStepperCard` merges to the name "Deepest floor reached" with state "N"), so the test asserts the state; the text is in the goldens. | Design-system behaviour, not edited here. |
| The elevator picker draws only its title "Jump to elevator": `StardewMenuButton` has no value slot (iOS draws "Jump to elevator … Entrance|Floor N"). The value is the button's TalkBack state and the check mark in the open menu. | Design system not edited here. |
| Card layout: Android draws the stepper card, the menu and progress card and the switch card separately where iOS has one `StardewCard`. | Layout is S9, alpha-fenced. |
| A missing item art (Copper Ore has `spriteKey` None) draws nothing on Android, a glass square on iOS; the icon's KDoc says so. | Alpha fence; the 44 dp target is kept. |
| No `StardewListSearch`: iOS has no search on the root or the Mines home. | Review note does not apply to these two screens. |

## Close-out

- `assembleDebug lintDebug performanceTest`: BUILD SUCCESSFUL. `testDebugUnitTest verifyRoborazziDebug`: BUILD SUCCESSFUL. The four Python checks: `Reference data ok`, `missing 0`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`.
- Tests added: `CaveGuideRoutesTest` (3), `MinesHomeScreenTest` (7); goldens `caveguide_{root,mines}_{light,dark}.png` from `CaveGuideScreenshotTest`.
- Mutations (9, each failed the named test and was reverted): table in the PR body.
- For dependent tickets: `CaveGuideRoutes.kt` registers Coming soon for floors, treasure, finder, prep, skull, volcano, forge and secretAreas (each a `soon(route, SCREEN_NAME)` call to replace). `rememberCaveGuideTables(deps)`, `MinesFloorRowView(row, sprite, perform)` and `CaveGuideMetric` are reusable (ASV-570 draws the floor browser's open row with them). `pushMonster(tables, tab, id, push)` is the monster-name push.
