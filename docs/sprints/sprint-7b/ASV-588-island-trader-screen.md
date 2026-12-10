# ASV-588: Build the Island Trader screen

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-584, ASV-585 (`IslandChip`), ASV-587 (`ui/island/IslandRoutes.kt` chain: 586 → 587 → 588) |

**Parity row:** `docs/parity/MATRIX.md` → Ginger Island (+ Perfection's Golden Walnuts count and its "Ginger Island" route, deferred by S5 ASV-318 / ASV-320)
**iOS reference (at `034ccf35`):** `Packages/IslandFeature/Sources/IslandFeature/IslandTraderViews.swift:1-285` (`IslandTraderView` 9-20; `IslandTraderRows` 24-84: "What do I need?" with the Trade menu, the Want stepper and the result card; "What can I get?" with the Item menu, the "I have" number field and the answers; "All trades" with each trade's line and badge; `IslandMenuRow` 88-118; `IslandStepperRow` 121-154; `IslandNumberRow` 157-189: empty at 0, prompt "0", digits only, at most 4; `IslandResultCard` 192-215; `IslandChipLineView` / `IslandChipLineContent` 220-285: text, second line, badge, chips); `IslandFeature.swift:98-103` (`makeTrader`: bar title "Island Trader", no menu); tests `IslandScreenTests.swift:334`, `:404`, `:516`; `IslandWiringTests.swift:132`, `:156`.

## Scope

- `…/ui/island/IslandTraderScreen.kt` (new): the three planks over ASV-584's model, the picks (trade id, want, item id, have) in `rememberSaveable` (A13), chips through ASV-585's `IslandChip` calling `ExploreDependencies.openItem`, `StardewStepperCard` for Want, a digits-only field for "I have"; bar `StardewBarTitle("Island Trader", farm = rememberShellFarmName())` with no co-op chrome (sprint-7a LANES rule 15; iOS `AppShellCoop.swift:141-142`), no "Sort & filter", no Report button. The farm's day comes from the group's source (ASV-586's holder).
- `…/ui/island/IslandRoutes.kt` (edit, after ASV-587): the `island/trader` placeholder draws this screen. No placeholder is left in the file.

## Out of scope

- Saving the picks (iOS saves nothing).

**Files:** `…/ui/island/IslandTraderScreen.kt` (new), `…/ui/island/IslandRoutes.kt` (edit); tests `test/…/ui/island/IslandTraderScreenTest.kt` (new), `test/…/ui/island/IslandScreenshotTest.kt` (add one case), goldens `island_trader_{light,dark}.png`. About 430 lines. Existing files edited: `ui/island/IslandRoutes.kt`, `test/…/ui/island/IslandScreenshotTest.kt` (both this sprint's).

## Acceptance criteria

- [ ] `IslandTraderScreenTest` (`RoomTestDb`) ports by name: `theRenderedTraderComposesEveryPartAndItsControlsAct` (`:334`), `aChipLineDrawsEachPart` (`:404`), `theNewRowsAndControlsAre44PointTargets` (`:516`, trader half, at 48 dp).
- [ ] Ports `IslandWiringTests` by name, in halves: `theSlotAndScrapBoxesAreCheckOffsAndTheTradersControlsAreNot` (`:132`, trader half: on the bundled tables the Trade menu set to Bluebird Mask, Want 3, the item `(O)830` and "I have" 60 reads "Give 90 Taro Root · 3 trades", and no trader control writes a tracker row), `traderAndSlotChipsOpenTheSharedItemDetail` (`:156`, trader half: the bluebird-mask line's chips read "Taro Root", "Bluebird Mask", and tapping "Taro Root" opens `tab/Explore/item/(O)830`).
- [ ] `thePicksSurviveARecreation` (`StateRestorationTester`: trade, want, item and have kept); `theIHaveFieldTakesDigitsOnlyAndAtMostFour`.
- [ ] `IslandScreenshotTest`: `island_trader_{light,dark}.png` recorded on Linux and listed in the PR.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 420 iOS lines: `IslandTraderViews.swift` (285), `IslandFeature.swift:98-103` (6), the three `IslandScreenTests` cases (about 100), two `IslandWiringTests` halves (about 30). | PROCESS ticket size. |
| iOS's ad-hook "check-off" counts (`IslandWiringTests.swift:132`) are asserted as the completion flag written, and "no check-off" as no tracker row written. | Android has no ad hook until S8, as ASV-461 and ASV-471 recorded. |
| (Gate review) The trader shows the farm line and no co-op chrome, like the other pushed island pages; it reads no per-player row. | iOS hosts it in the same `IslandListHostingController` (`IslandFeature.swift:98-103`), but `coopScoped` registers only the island root (`AppShellCoordinator.swift:520`, `AppShellCoop.swift:133-137`) and `installCoopChrome` returns early for any other screen (`:141-142`); sprint-7a LANES rule 15. |

## Close-out

(filled at close)
