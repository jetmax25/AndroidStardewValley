# ASV-472: Build the upgrade planner

| Status | Layer | Depends on |
|--------|-------|------------|
| done | ui | ASV-471 (`BuildingsRoutes.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Buildings, tools, renovations
**iOS reference (at `034ccf35`):** `Packages/BuildingsFeature/Sources/BuildingsFeature/BuildingsViews.swift:134-173` (planner: "Targets" plank with each target's cost text and " · Done"; "Clint's Blacksmith" plank with one line per tool target; "Gold: Xg"; "Shopping list" plank; the empty text), `BuildingsViewModels.swift:210-280` (`UpgradePlannerViewModel`), `BuildingsFeature.swift:100-108` (`makePlanner`); tests `BuildingsScreenTests.swift:104` `testTheRenderedPlannerDrawsTargetsClintGoldAndMaterialsWhichOpenTheirItems`, `:134` `testAnEmptyPlannerSaysHowToAddATarget`.

## Scope

- `ui/buildings/UpgradePlannerScreen.kt` (new): bar "Upgrade planner" + farm line, over ASV-470's planner model; a target row pushes its upgrade page, a material row its item page, on the same tab; the Clint lines follow the farm's date; the empty text when there are no targets. Read-only screen (no writes).
- `ui/buildings/BuildingsRoutes.kt`: `buildings/planner` (S6a-ASV-400) renders this screen on every tab, sharing the Buildings group's source where it sits in the group.

## Out of scope

- Perfection (ASV-473). The switcher (ASV-481).

**Files:** new `ui/buildings/UpgradePlannerScreen.kt`, `ui/buildings/BuildingsRoutes.kt`; tests `test/…/ui/buildings/{UpgradePlannerScreenTest,BuildingsScreenshotTest}.kt`; goldens `upgrade_planner_light.png`, `upgrade_planner_empty_light.png`. About 300 lines.

## Acceptance criteria

- [x] `UpgradePlannerScreenTest` (`RoomTestDb`): `theRenderedPlannerDrawsTargetsClintGoldAndMaterialsWhichOpenTheirItems` (iOS's three targets, Coop, Big Coop and Copper Pickaxe: the Clint line, the gold total, Wood in the shopping list opens Wood's item route; first written "Big Coop and Pickaxe Gold planned on Spring 27", corrected at the sprint-6b close, see Decisions; the ticket's pair is `bigCoopAndTheGoldPickaxeOnSpring27DrawClintTheGoldAndWood`); `anEmptyPlannerSaysHowToAddATarget`; `planningOnThePageShowsHereAfterBack` (tick "In upgrade plan" on a page, Back to the list, open the planner: the target is listed, the list row shows "Planned").
- [x] Goldens above, exact on Linux.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The planner model is built per visit (`remember(loaded, deps, tab)`, on the screen's `rememberCoroutineScope()`), with `openRow` set where it is built; the group's holder keeps nothing of this screen, so there is no `DisposableEffect` to clear. | A14: a page's own model uses the page's scope. A per-visit model cannot carry a closed screen's navigator (the stale-callback finding of #270). |
| The planner reads `rememberBuildingsSource(deps, tab)` and only `source.reads`, `source.catalog` and `source.graph`, never `source.list`. | It sits in the group's nested graph, so it shares the group's holder over the list (A14); pushed from the list drawn in place of an unknown upgrade it is the group's only screen, and must not build a list model nobody draws. |
| `openRow` pushes only an id the catalog names (`UpgradeRef.parse` then `catalog.name`). | iOS `makePlanner`'s `guard let detail = makeDetail(...) else { return }`. |
| The bar carries the farm line. | iOS `UpgradePlannerHostingController.viewWillAppear` calls `setStardewBarTitle(screen:farm:)`, unlike the upgrade page. |
| While the catalog loads or before the farm's progress is read once, the bar alone draws (not the empty text). | LANES rule 6; the empty text before the first read would flash on a farm with targets. |
| The planner has its own private `PlannerFactCard` (one `StardewCard`, one `Text`, one TalkBack stop); the upgrade page's facts card was not extracted into a shared composable. | `UpgradePageScreen.kt` is not in this ticket's Files; the card is eight lines, and an edit there would be an out-of-ticket change for no behaviour. |
| A material row's tag is the page's `UpgradePageMetric.materialTag` (`buildings.material.<itemId>`); the targets, Clint's card and the gold card carry iOS's identifiers (`buildings.target.<rowId>`, `buildings.clint`, `buildings.gold`); the scrolling column and the empty card have Android-only tags (`buildings.planner.content`, `buildings.planner.empty`). | iOS uses the same material identifier on both screens; the two Android-only tags let a test tell "loaded and empty" from "still loading". |
| The planner ends with `space.l` under the last row, not iOS's `assistantBubbleClearance` spacer. | As the upgrade page (ASV-471): Android has no assistant bubble. |
| `theRenderedPlannerDrawsTargetsClintGoldAndMaterialsWhichOpenTheirItems` plans iOS's three targets (Coop, Big Coop, Copper Pickaxe: "Gold: 16,000g", "Wood × 700", "Copper Bar × 5"), not the ticket's "Big Coop and Pickaxe Gold"; the ticket's pair has its own test, `bigCoopAndTheGoldPickaxeOnSpring27DrawClintTheGoldAndWood` ("Gold: 20,000g", "Wood × 400"). | The iOS test at `034ccf35` is the reference and its texts are matched exactly; the ticket's wording is kept as a second test so neither reading is dropped. |
| `planningOnThePageShowsHereAfterBack` ticks Coop's page, not Big Coop's. | With "Relevant now" on (the default) the list hides Big Coop until Coop is built; the ticket names no row. |
| The planner golden plans Coop and the Copper Pickaxe on top of the shared setup (Coop built, Big Coop planned); the empty golden unplans Big Coop. Both inside their own test, the shared `setUp` unchanged. | The golden then shows every part of the screen (" · Done", Clint's plank, three materials); the four ASV-471 goldens keep their setup and bytes. |
| Tests beyond the AC: `noToolTargetDrawsNoClintPlankAndABuiltTargetSaysDone`, `clintsLinesFollowTheFarmsDate`, `whileItLoadsOnlyTheBarDraws`, `thePlannerOverTheListSharesTheGroupsSource`, `thePlannerAloneInItsGroupHoldsTheGroupsSource`, `theEntryIsLookedUpOncePerScreen`. | Each pins an iOS branch (`clintLines.isEmpty`, the date re-read), the loading rule or A14 / A18, and each fails under a mutation below. |
| iOS's "at least 44 pt" check is kept for the Wood row (`assertHeightIsAtLeast(44.dp)`). | The one size iOS's planner test asserts. |
| No co-op planner test here (added at the sprint-6b close, review of #272). | The planner has no switcher of its own; the co-op cases (a tool target's " · Done" following the viewed player) are ASV-481's, which mounts the switcher (`SprintSixCoopChromeTest.thePlannersToolDoneFollowsTheViewedPlayer`). |

## Close-out

- Tests: `UpgradePlannerScreenTest` 10, `BuildingsScreenshotTest` 6 (two new), `BuildingsScreenTest` 16 (untouched), all pass; goldens recorded with `./gradlew recordRoborazziDebug --tests '*BuildingsScreenshotTest'` (only `upgrade_planner_light.png` and `upgrade_planner_empty_light.png` appeared; no other golden changed).
- Validate command run locally on `origin/master` `c5f47cb0`, each with `--no-daemon -Dorg.gradle.jvmargs=-Xmx4g -Pkotlin.daemon.jvmargs=-Xmx4g`: `./gradlew assembleDebug testDebugUnitTest verifyRoborazziDebug lintDebug --stacktrace` BUILD SUCCESSFUL (11 m 10 s); `./gradlew performanceTest --stacktrace` BUILD SUCCESSFUL (26 s); `python3 tools/check_reference_data.py` ("Reference data ok"), `python3 scripts/check_item_images.py` ("missing 0"), `python3 tools/sync_ios_content.py --check` (79 files match), `python3 tools/build_v4_id_map.py --check` (up to date) all exit 0.
- The planner writes nothing; the tests that tick a page's box wait in `@After` for `BuildingsProgress.lockFor(farmId, HOST)` through `compose.waitUntil`; every `runBlocking` is under `withTimeout`; every wait holds the condition the next line asserts.
- Mutations (each applied to `UpgradePlannerScreen.kt`, `UpgradePlannerScreenTest` run, failed, reverted; the file compared equal to its copy afterwards):
  - the empty card never shown (`state.targets.size < 0` for `state.targets.isEmpty()`): `anEmptyPlannerSaysHowToAddATarget`, `whileItLoadsOnlyTheBarDraws`, `thePlannerOverTheListSharesTheGroupsSource`, `theEntryIsLookedUpOncePerScreen` FAILED.
  - Clint's plank always shown (`state.clintLines.size >= 0` for `isNotEmpty()`): `noToolTargetDrawsNoClintPlankAndABuiltTargetSaysDone` FAILED.
  - the bar-only gate removed (`state != null` without `&& state.isLoaded`): `whileItLoadsOnlyTheBarDraws` FAILED.
  - a target pushed on the Farm tab whatever the tab (`BuildingsRoutes.upgrade(ShellTab.Farm, rowId)`): `thePlannerAloneInItsGroupHoldsTheGroupsSource` FAILED.
  - the planner never shares the group's holder (`rememberBuildingsSource(deps, tab, shareGroup = false)`): `thePlannerOverTheListSharesTheGroupsSource`, `thePlannerAloneInItsGroupHoldsTheGroupsSource`, `theEntryIsLookedUpOncePerScreen` FAILED.
  - the bar without its farm line (`farm = farmName` dropped): `theRenderedPlannerDrawsTargetsClintGoldAndMaterialsWhichOpenTheirItems`, `anEmptyPlannerSaysHowToAddATarget`, `whileItLoadsOnlyTheBarDraws`, `theEntryIsLookedUpOncePerScreen` FAILED.
- Outside the ticket's Files: none.
