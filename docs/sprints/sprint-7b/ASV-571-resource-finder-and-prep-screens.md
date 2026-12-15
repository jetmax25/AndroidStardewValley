# ASV-571: Build the resource finder and prep checklist screens

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | S7a-ASV-500 (`ui/caveguide/CaveGuideRoutes.kt`), ASV-570 (`ui/caveguide/CaveGuideRoutes.kt`, chain #2), ASV-567 (`caveguide/ResourceFinderModel.kt`), ASV-568 (`caveguide/PrepChecklistModel.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Cave guide
**iOS reference (at `034ccf35`):** `Packages/CaveGuideFeature/Sources/CaveGuideFeature/MinesFinderViews.swift:9-135` (`MinesResourceFinderView`: the "I need…" field; chips while empty; result rows while typing, or "No results for …"; the picked item's header (opens the item), "Best floors" lines and a "Monster drops" section whose names open the monster when wired; `CaveGuideSearchField`), `:137-225` (`MinesPrepView`: a "Reset" button, "Add an item" row with an alert ("Item" field, **Add**, **Cancel**), sections with "Your items" last; `MinesPrepRowView`: one element, checkbox, item opens, "Remove <line>" action and button on a custom row), `:227-281` (`MinesFinderChip`, `CaveGuideChipWidth`: a chip wraps its name rather than overflow; `MinesPrepRemoveButton`); `CaveGuideFeature.swift:348-372` (the finder host: bar title with the farm line, re-read on appearing). Tests ported: `Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/MinesFinderPrepScreenTests.swift:379` `testAPrepRowIsOneElementWithItsNamedActions`, `:411` `testAChipAndTheRemoveButtonAre44PointTargets`, `:424` `testThePrepViewsListIsItsPlaceholderMenuAndRows`; `MinesScreenTests.swift:495` `testTheMinesHomeAndTheResourceFinderBarsCarryTheFarmLine`, `:522` `testAtTheLargestTextSizeAFinderChipRowFitsTheScreen`; `Packages/AppShell/Tests/AppShellTests/CaveGuideWiringTests.swift:174` `testAPrepBoxIsACheckOffAndRemovingALineIsNot` (in part), `:219` `testAnOreIconOpensTheSharedItemDetail`.

## Scope

- `ui/caveguide/ResourceFinderScreen.kt` (new): the finder over `ResourceFinderModel`; search text and the picked item id are `rememberSaveable` (DECISIONS A13); chips in a wrapping flow row, each at least 44 dp and wrapping its name at the largest font scale; result rows; the picked item's header row opens `deps.openItem`; drop names push `MonstersRoutes.monster(tab, id)` when the id is in the table; the farm line in the bar.
- `ui/caveguide/PrepChecklistScreen.kt` (new): `StardewListScreen` with "Search prep items", the model's menu, a **Reset** button, an "Add an item" row opening a dialog (field "Item", buttons **Add** and **Cancel**), checkbox rows (writes through `launchEdit`, no go-back), a custom row's remove button (at least 44 dp) and a "Remove <line>" custom action, empty states.
- `ui/caveguide/CaveGuideRoutes.kt` (chain #3): replace the `finder(tab)` and `prep(tab)` placeholders.

## Out of scope

- The finder deep link from an item page (iOS never wires `makeResourceFinder(itemId:)`). The check-off counts iOS's wiring test asserts (S8).

**Files:** edited `…/ui/caveguide/CaveGuideRoutes.kt`, `test/…/ui/caveguide/{CaveGuideRoutesTest,CaveGuideScreenshotTest}.kt`; new `…/ui/caveguide/{ResourceFinderScreen,PrepChecklistScreen}.kt`, `test/…/ui/caveguide/FinderAndPrepScreenTest.kt`; goldens `caveguide_finder_{light,dark}.png`, `caveguide_prep_{light,dark}.png`. About 480 lines planned; 775 production lines written (the finder 313, the prep screen 462, with its alert and remove button).

## Acceptance criteria

- [x] `FinderAndPrepScreenTest.aPrepRowIsOneElementWithItsNamedActions`: a custom "Torch" row is one merged node whose custom actions are "Remove Torch" (running it removes the line) plus the checkbox's toggle; the suggested "Bread" row has only the toggle. Evidence: `FinderAndPrepScreenTest.aPrepRowIsOneElementWithItsNamedActions` passes; killed by M1.
- [x] `FinderAndPrepScreenTest.aChipAndTheRemoveButtonAre44dpTargets`. Evidence: passes; killed by M2.
- [x] `FinderAndPrepScreenTest.thePrepListIsItsPlaceholderMenuAndRows`: the placeholder "Search prep items", **Reset**, and every shown row title. Evidence: passes (placeholder, Reset, every row title, the sheet's choice reaches the model's own menu).
- [x] `FinderAndPrepScreenTest.theMinesHomeAndTheResourceFinderBarsCarryTheFarmLine`: each bar reads its title and "Pelican Farm"; after renaming the farm to "Second Farm" both bars read it. Evidence: passes (Mines home, finder and prep bars); killed by M6.
- [x] `FinderAndPrepScreenTest.atTheLargestFontScaleAFinderChipRowFitsTheScreen`: at font scale 2.0 on a 402 dp wide screen, the eight chip names plus "Dwarvish Translation Guide" lay out no wider than the screen. Evidence: passes (native graphics); killed by M3.
- [x] `FinderAndPrepScreenTest.addResetAndRemoveWriteTheStore` (the write half of iOS `CaveGuideWiringTests:174`): adding "Torch" through the dialog, ticking it, removing it, adding and ticking it again, then **Reset**, leaves `custom.Torch` unchecked and the line kept. Evidence: passes; killed by M4 (Reset no-op); M11 (Add does nothing) is killed by `theAddAlertTakesATrimmedNewLineOnly`.
- [x] `CaveGuideRoutesTest.anOreIconOpensTheSharedItemDetail`: at deepest 1 on the shipped tables, the Mines home's "Open Copper Ore" opens the shared item page for `(O)378` on the same tab (`deps.openItem`'s route). Evidence: `CaveGuideRoutesTest` passes on Explore and Villagers; killed by M12.
- [x] Goldens `caveguide_finder_light.png`, `caveguide_finder_dark.png` (Gold Ore picked at deepest 37), `caveguide_prep_light.png`, `caveguide_prep_dark.png` (one custom line) committed. Evidence: all four committed in `app/src/test/screenshots/` (viewed); the existing eight Cave Guide goldens are unchanged.
- [x] Validate command green (`.claude/sprint-config.json`). Evidence: see Close-out.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 470 iOS lines: `MinesFinderViews.swift` 281, the finder host 25, five screen cases about 110 (the chip-row case's body only; its 100 lines of UIKit hosting helpers have no Android counterpart), two wiring cases about 45. | Budget. |
| Voice Control input labels (`accessibilityUserInputLabels`, "Reset checks") are not ported. | No Android API. |
| The ad-hook counts of `testAPrepBoxIsACheckOffAndRemovingALineIsNot` are not ported; its writes are. | No check-off hook until S8 (BACKLOG 8.3.6, 10.5.1). |
| iOS's 44 pt becomes 44 dp, as earlier sprints did (`StardewPlayerSwitcherTest`). | Existing practice. |
| The "Add an item" alert is a private `Dialog` in `PrepChecklistScreen.kt` (a third copy of the Set kills / Co-op prompt shape), not a shared component. | A19: extracting one would edit `KillGoalsScreen.kt` and `FarmSettingsScreen.kt`, outside this ticket's Files. Candidate for a later extraction. |
| Carried over from the prompt shape this alert copies, not fixed here: its **Cancel**/**Add** are Material `TextButton`s with Material's ripple (D3 says no ripple); its field is not focused on open as iOS's is; the alert has no `imePadding`. | A19 and alpha fence. BACKLOG 15.7 (one `StardewAlert`) and 11.2.1 (field focus) are the rows to extract it under; BACKLOG is outside this ticket's Files, so nothing is added there. |
| One doc-comment line in `caveguide/ResourceFinderModel.kt` is corrected: the screen mirrors only the picked item back, the field is the screen's own. | The review found the comment wrong; no code changed. The one extra file in the A19 diff. |
| The finder's scroll is `StardewListScrollState.Saver` with `restoreWhenRowsArrive()` (as `FloorBrowserScreen`), so Back keeps it although the rows arrive after the first measure. | Review B1. |
| No `LifecycleResumeEffect` on the finder; the prep list has one (`menu.reload()`, pinned by `aListTakesTheSavedChoicesWhenItResumes`). | The finder has no saved list choices; its Dangerous mode follows the progress flow (`aDangerousModeSwitchedElsewhereShowsInTheFinder`). |
| No `value:`/`detail:` text is drawn: iOS passes neither on any finder or prep row. | Checked against `MinesFinderViews.swift:9-225` (ASV-570 review B1). |
| `StardewAdaptiveColumns` (columns on a regular width) is not ported: prep rows are one column. | iOS gives one column on every compact width; Android has no regular-width shell yet. |
| The finder's header shows only the field (CoreUI's header without "Sort & filter"): `StardewSearchField` with the list header's padding. | `StardewListHeader` has no switch to leave the sort button out; A19. |
| Neither screen has a Report button, pinned by `neitherScreenHasAReportButton`. | iOS has no `ReportableScreen` for the Cave Guide. |
| The finder keeps the field text screen-side and the pick mirrored from the model; chips are `StardewButton` under `width(IntrinsicSize.Max)` (iOS `CaveGuideChipWidth`). | A13; the intrinsic width is held inside the offered width, so a long name wraps. |

## Close-out

- `testDebugUnitTest --tests '*FinderAndPrepScreenTest' --tests '*CaveGuideRoutesTest'`: 26 cases, exit 0. `recordRoborazziDebug --tests '*CaveGuideScreenshotTest'` wrote the four new goldens only.
- `assembleDebug lintDebug performanceTest`: exit 0. Full `testDebugUnitTest verifyRoborazziDebug`: exit 0 (447 result files). The four Python checks: all ok.
- Tests added: 20 in `FinderAndPrepScreenTest` (the six named acceptance tests plus whitespace-only, restore, loading, openers cleared, resume, Dangerous mode, empty states, alert, no Report button), `CaveGuideRoutesTest.anOreIconOpensTheSharedItemDetail`, four goldens.
- 12 mutations, each failing its named test and reverted: table in the PR body.
- The prep goldens are scrolled to "Add an item" and show no list header.
- Notes for ASV-574 (same `CaveGuideRoutes.kt`): the `finder` and `prep` placeholders are replaced; `soon(...)` remains for skull, volcano, forge and secretAreas; the `PrepChecklistScreen(deps)` call takes no tab. `rememberCaveGuideTables`, `pushMonster` and `MinesFixtures` are reused as-is.
