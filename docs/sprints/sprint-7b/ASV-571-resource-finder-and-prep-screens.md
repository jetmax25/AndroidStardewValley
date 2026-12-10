# ASV-571: Build the resource finder and prep checklist screens

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | S7a-ASV-500 (`ui/caveguide/CaveGuideRoutes.kt`), ASV-570 (`ui/caveguide/CaveGuideRoutes.kt`, chain #2), ASV-567 (`caveguide/ResourceFinderModel.kt`), ASV-568 (`caveguide/PrepChecklistModel.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Cave guide
**iOS reference (at `034ccf35`):** `Packages/CaveGuideFeature/Sources/CaveGuideFeature/MinesFinderViews.swift:9-135` (`MinesResourceFinderView`: the "I need…" field; chips while empty; result rows while typing, or "No results for …"; the picked item's header (opens the item), "Best floors" lines and a "Monster drops" section whose names open the monster when wired; `CaveGuideSearchField`), `:137-225` (`MinesPrepView`: a "Reset" button, "Add an item" row with an alert ("Item" field, **Add**, **Cancel**), sections with "Your items" last; `MinesPrepRowView`: one element, checkbox, item opens, "Remove <line>" action and button on a custom row), `:227-281` (`MinesFinderChip`, `CaveGuideChipWidth`: a chip wraps its name rather than overflow; `MinesPrepRemoveButton`); `CaveGuideFeature.swift:348-372` (the finder host: bar title with the farm line, re-read on appearing). Tests ported: `Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/MinesFinderPrepScreenTests.swift:379` `testAPrepRowIsOneElementWithItsNamedActions`, `:411` `testAChipAndTheRemoveButtonAre44PointTargets`, `:424` `testThePrepViewsListIsItsPlaceholderMenuAndRows`; `MinesScreenTests.swift:495` `testTheMinesHomeAndTheResourceFinderBarsCarryTheFarmLine`, `:522` `testAtTheLargestTextSizeAFinderChipRowFitsTheScreen`; `Packages/AppShell/Tests/AppShellTests/CaveGuideWiringTests.swift:174` `testAPrepBoxIsACheckOffAndRemovingALineIsNot` (in part), `:219` `testAnOreIconOpensTheSharedItemDetail`.

## Scope

- `ui/caveguide/ResourceFinderScreen.kt` (new): the finder over `ResourceFinderModel`; search text and the picked item id are `rememberSaveable` (DECISIONS A13); chips in a wrapping flow row, each at least 44 dp and wrapping its name at the largest font scale; result rows; the picked item's header row opens `deps.openItem`; drop names push `MonstersRoutes.monster(tab, id)` when the id is in the table; the farm line in the bar.
- `ui/caveguide/PrepChecklistScreen.kt` (new): `StardewListScreen` with "Search prep items", the model's menu, a **Reset** button, an "Add an item" row opening a dialog (field "Item", buttons **Add** and **Cancel**), checkbox rows (writes through `launchEdit`, no go-back), a custom row's remove button (at least 44 dp) and a "Remove <line>" custom action, empty states.
- `ui/caveguide/CaveGuideRoutes.kt` (chain #3): replace the `finder(tab)` and `prep(tab)` placeholders.

## Out of scope

- The finder deep link from an item page (iOS never wires `makeResourceFinder(itemId:)`). The check-off counts iOS's wiring test asserts (S8).

**Files:** edited `…/ui/caveguide/CaveGuideRoutes.kt`, `test/…/ui/caveguide/{CaveGuideRoutesTest,CaveGuideScreenshotTest}.kt`; new `…/ui/caveguide/{ResourceFinderScreen,PrepChecklistScreen}.kt`, `test/…/ui/caveguide/FinderAndPrepScreenTest.kt`; goldens `caveguide_finder_{light,dark}.png`, `caveguide_prep_{light,dark}.png`. About 480 lines.

## Acceptance criteria

- [ ] `FinderAndPrepScreenTest.aPrepRowIsOneElementWithItsNamedActions`: a custom "Torch" row is one merged node whose custom actions are "Remove Torch" (running it removes the line) plus the checkbox's toggle; the suggested "Bread" row has only the toggle.
- [ ] `FinderAndPrepScreenTest.aChipAndTheRemoveButtonAre44dpTargets`.
- [ ] `FinderAndPrepScreenTest.thePrepListIsItsPlaceholderMenuAndRows`: the placeholder "Search prep items", **Reset**, and every shown row title.
- [ ] `FinderAndPrepScreenTest.theMinesHomeAndTheResourceFinderBarsCarryTheFarmLine`: each bar reads its title and "Pelican Farm"; after renaming the farm to "Second Farm" both bars read it.
- [ ] `FinderAndPrepScreenTest.atTheLargestFontScaleAFinderChipRowFitsTheScreen`: at font scale 2.0 on a 402 dp wide screen, the eight chip names plus "Dwarvish Translation Guide" lay out no wider than the screen.
- [ ] `FinderAndPrepScreenTest.addResetAndRemoveWriteTheStore` (the write half of iOS `CaveGuideWiringTests:174`): adding "Torch" through the dialog, ticking it, removing it, adding and ticking it again, then **Reset**, leaves `custom.Torch` unchecked and the line kept.
- [ ] `CaveGuideRoutesTest.anOreIconOpensTheSharedItemDetail`: at deepest 1 on the shipped tables, the Mines home's "Open Copper Ore" opens the shared item page for `(O)378` on the same tab (`deps.openItem`'s route).
- [ ] Goldens `caveguide_finder_light.png`, `caveguide_finder_dark.png` (Gold Ore picked at deepest 37), `caveguide_prep_light.png`, `caveguide_prep_dark.png` (one custom line) committed.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 470 iOS lines: `MinesFinderViews.swift` 281, the finder host 25, five screen cases about 110 (the chip-row case's body only; its 100 lines of UIKit hosting helpers have no Android counterpart), two wiring cases about 45. | Budget. |
| Voice Control input labels (`accessibilityUserInputLabels`, "Reset checks") are not ported. | No Android API. |
| The ad-hook counts of `testAPrepBoxIsACheckOffAndRemovingALineIsNot` are not ported; its writes are. | No check-off hook until S8 (BACKLOG 8.3.6, 10.5.1). |
| iOS's 44 pt becomes 44 dp, as earlier sprints did (`StardewPlayerSwitcherTest`). | Existing practice. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
