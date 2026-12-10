# ASV-574: Build the Skull Cavern planner screen

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | S7a-ASV-500 (`ui/caveguide/CaveGuideRoutes.kt`), ASV-571 (`ui/caveguide/CaveGuideRoutes.kt`, chain #3), ASV-573 (`caveguide/SkullCavernModel.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Cave guide
**iOS reference (at `034ccf35`):** `Packages/CaveGuideFeature/Sources/CaveGuideFeature/SkullCavernViews.swift:11-31` (`SkullCavernView`: a list screen, placeholder "Search targets", the model's menu), `:33-98` (`SkullCavernRows`: the locked banner, "Luck today", the five count rows, the estimate card, "Qi targets" plank with badge rows or the empty state, "Facts"), `:100-128` (`SkullCavernBannerView`: one element with "Open Skull Key"), `:130-164` (`SkullCavernLuckPicker`: a menu of the five labels, value the current label), `:166-213` (`SkullCavernCountRowView`: one adjustable element, label the item, value the count, "+" / "−" at least 44 pt, "Open <name>" when the row has an item), `:215-262` (`SkullCavernEstimateCardView`: "Estimate" with the floor, the caption, the breakdown lines, the food warning, the "How this is estimated" disclosure); `CaveGuideFeature.swift:148-154` (`makeSkullCavern`: a list host with the farm line). Tests ported: `Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/SkullCavernScreenTests.swift:221` `testTheRenderedCardLabelsTheFigure`, `:414` `testACountRowIsOneAdjustableElementWithItsOpenAction`, `:448` `testTheBannerIsOneElementWithOpenSkullKey`, `:468` `testTheControlsAre44PointTargets`, `:485` `testTheRenderedScreenComposesEveryPartAndItsControlsAct`; `Packages/AppShell/Tests/AppShellTests/CaveGuideWiringTests.swift:136` `testTheSkullCavernKitAndLuckAreEditsNotCheckOffs` (in part), `:156` `testABombLabelOpensTheSharedItemDetail`.

## Scope

- `ui/caveguide/SkullCavernScreen.kt` (new): `StardewListScreen` over `SkullCavernModel` with "Search targets" (`rememberSaveable`), the bar title "Skull Cavern" with the farm line; the banner row (merged node, custom action "Open Skull Key"); the luck picker (`StardewMenuButton`, the five labels); five count rows built on `StardewStepperCard` (one merged node, progress-bar-range semantics so TalkBack's adjust gestures step it, content description the item name, state the count, "+" and "−" at least 44 dp, custom action "Open <name>" except food); the estimate card (`StardewFactCard`-style card, content description "Estimate: Floor N", the caption, breakdown lines, food warning, an expandable "How this is estimated"); the Qi rows with badges and `ListEmptyState`; the facts. Writes through `launchEdit`; no go-back.
- `ui/caveguide/CaveGuideRoutes.kt` (chain #4): replace the `skull(tab)` placeholder.

## Out of scope

- The check-off / edit distinction (iOS sends the kit and luck to the edit store): no check-off hook on Android until S8 (BACKLOG 8.3.6, 10.5.1).

**Files:** edited `…/ui/caveguide/CaveGuideRoutes.kt`, `test/…/ui/caveguide/{CaveGuideRoutesTest,CaveGuideScreenshotTest}.kt`; new `…/ui/caveguide/SkullCavernScreen.kt`, `test/…/ui/caveguide/SkullCavernScreenTest.kt`; goldens `caveguide_skull_{light,dark}.png`. About 470 lines.

## Acceptance criteria

- [ ] `SkullCavernScreenTest.theRenderedCardLabelsTheFigure`: with the demo kit (ordinary luck, 10 staircases, 6 bombs) a node described "Estimate: Floor 14" shows, with the caption and the "How this is estimated" row.
- [ ] `SkullCavernScreenTest.aCountRowIsOneAdjustableElementWithItsOpenAction`: "Staircase" is one node with state "10", a range for adjust gestures, and the custom action "Open Staircase" (running it opens `(BC)71`); "Food servings" has no custom action.
- [ ] `SkullCavernScreenTest.theBannerIsOneElementWithOpenSkullKey`: at deepest 119 the banner node "Reach the bottom of the Mines for the Skull Key" has the action "Open Skull Key", which opens `(UNSOURCED)SkullKey`; at 120 the banner is gone.
- [ ] `SkullCavernScreenTest.theControlsAre44dpTargets`: each "+" / "−" and the luck picker at least 44 × 44 dp.
- [ ] `SkullCavernScreenTest.theRenderedScreenComposesEveryPartAndItsControlsAct`: the search placeholder "Search targets", the banner, "Luck today" with "Ordinary luck", the five count rows with 10, 0, 6, 0, 0, "Estimate: Floor 14" with every breakdown line, the Qi rows with "Short"; "+" on Staircase makes 11 and "Estimate: Floor 15"; choosing "Very lucky day" stores `luck.veryGood`.
- [ ] `SkullCavernScreenTest.theKitAndLuckReachTheStore` (the write half of iOS `CaveGuideWiringTests:136`): after the stepper and luck taps, `skullLuck` holds `luck.good` and `skullCavern` holds the kit text; back to ordinary luck the card reads "Floor 14".
- [ ] `CaveGuideRoutesTest.aBombLabelOpensTheSharedItemDetail`: "Open Mega Bomb" opens the item page for `(O)288`, then "Open Skull Key" for `(UNSOURCED)SkullKey`, on the same tab.
- [ ] Goldens `caveguide_skull_light.png`, `caveguide_skull_dark.png` (demo kit at deepest 119, banner shown) committed.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Re-budgeted: about 560 iOS lines (`SkullCavernViews.swift` 262, five rendered cases about 245 (one is 156 lines, most of it UIKit hosting and refresh helpers), two wiring cases about 40, the factory 7), because the rendered-screen case is one test and splitting the screen would leave half a screen per ticket. | Budget rule. |
| iOS's "adjustable" trait becomes Compose `progressBarRangeInfo` with `setProgress`, the Android pattern for a stepper TalkBack can adjust. | Nearest Android semantics. |
| The ad-hook counts of `testTheSkullCavernKitAndLuckAreEditsNotCheckOffs` are not ported. | No check-off hook until S8. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
