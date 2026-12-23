# ASV-588: Build the Island Trader screen

| Status | Layer | Depends on |
|--------|-------|------------|
| done | ui | ASV-584, ASV-585 (`IslandChip`), ASV-587 (`ui/island/IslandRoutes.kt` chain: 586 → 587 → 588) |

**Parity row:** `docs/parity/MATRIX.md` → Ginger Island (+ Perfection's Golden Walnuts count and its "Ginger Island" route, deferred by S5 ASV-318 / ASV-320)
**iOS reference (at `034ccf35`):** `Packages/IslandFeature/Sources/IslandFeature/IslandTraderViews.swift:1-285` (`IslandTraderView` 9-20; `IslandTraderRows` 24-84: "What do I need?" with the Trade menu, the Want stepper and the result card; "What can I get?" with the Item menu, the "I have" number field and the answers; "All trades" with each trade's line and badge; `IslandMenuRow` 88-118; `IslandStepperRow` 121-154; `IslandNumberRow` 157-189: empty at 0, prompt "0", digits only, at most 4; `IslandResultCard` 192-215; `IslandChipLineView` / `IslandChipLineContent` 220-285: text, second line, badge, chips); `IslandFeature.swift:98-103` (`makeTrader`: bar title "Island Trader", no menu); tests `IslandScreenTests.swift:334`, `:404`, `:516`; `IslandWiringTests.swift:132`, `:156`.

## Scope

- `…/ui/island/IslandTraderScreen.kt` (new): the three planks over ASV-584's model, the picks (trade id, want, item id, have) in `rememberSaveable` (A13), chips through ASV-585's `IslandChip` calling `ExploreDependencies.openItem`, `StardewStepperCard` for Want, a digits-only field for "I have"; bar `StardewBarTitle("Island Trader", farm = rememberShellFarmName())` with no co-op chrome (sprint-7a LANES rule 15; iOS `AppShellCoop.swift:141-142`), no "Sort & filter", no Report button. The farm's day comes from the group's source (ASV-586's holder).
- `…/ui/island/IslandRoutes.kt` (edit, after ASV-587): the `island/trader` placeholder draws this screen. No placeholder is left in the file.

## Out of scope

- Saving the picks (iOS saves nothing).

**Files:** `…/ui/island/IslandTraderScreen.kt` (new), `…/ui/island/IslandRoutes.kt` (edit); tests `test/…/ui/island/IslandTraderScreenTest.kt` (new), `test/…/ui/island/IslandScreenshotTest.kt` (add one case), goldens `island_trader_{light,dark}.png`. About 430 lines. Existing files edited: `ui/island/IslandRoutes.kt`, `test/…/ui/island/IslandScreenshotTest.kt` (both this sprint's).

## Acceptance criteria

- [x] `IslandTraderScreenTest` (`RoomTestDb`) ports by name: `theRenderedTraderComposesEveryPartAndItsControlsAct` (`:334`), `aChipLineDrawsEachPart` (`:404`), `theNewRowsAndControlsAre44PointTargets` (`:516`, trader half, at 48 dp). Evidence: all three green in `IslandTraderScreenTest` (the page hosted over `IslandFixtures`: day 1, a Monday; the 44 pt case hosts a chip line, the Want stepper, a picker and the "I have" row and asserts 44 dp laid out and 48 dp touched).
- [x] Ports `IslandWiringTests` by name, in halves: `theSlotAndScrapBoxesAreCheckOffsAndTheTradersControlsAreNot` (`:132`, trader half: on the bundled tables the Trade menu set to Bluebird Mask, Want 3, the item `(O)830` and "I have" 60 reads "Give 90 Taro Root · 3 trades", and no trader control writes a tracker row), `traderAndSlotChipsOpenTheSharedItemDetail` (`:156`, trader half: the bluebird-mask line's chips read "Taro Root", "Bluebird Mask", and tapping "Taro Root" opens `tab/Explore/item/(O)830`). Evidence: both names green in the shell over the bundled tables: the Trade menu set to Bluebird Mask, Want 3, the item Taro Root and "I have" 60 reads "Give 90 Taro Root · 3 trades" with "Up to 2 Bluebird Mask · 2 trades" beneath, and no `walnuts`, `parrotUnlocks`, `fieldOffice` or `journalScraps` row written; the `bluebird-mask` line's actions read "Open Taro Root", "Open Bluebird Mask", its chips are found by name, and the "Taro Root" chip lands on `tab/Explore/item/(O)830`.
- [x] `thePicksSurviveARecreation` (`StateRestorationTester`: trade, want, item and have kept); `theIHaveFieldTakesDigitsOnlyAndAtMostFour`. Evidence: both green (Volcano Photo, Want 3, Taro Root, 60 come back after `emulateSavedInstanceStateRestore`; "12abc345" reads "1234", a further digit and letters change nothing, 0 reads empty with its "0" prompt).
- [x] `IslandScreenshotTest`: `island_trader_{light,dark}.png` committed, verified on Linux CI and listed in the PR. Evidence: recorded on the Mac (820 x 2000, an exact multiple of the 410 x 1000 dp frame at xhdpi, PROCESS "Before reporting"), viewed, matched by `verifyRoborazziDebug`; the Linux CI result is in the PR. (The ticket says "recorded on Linux": the other island goldens were recorded on the Mac and verified by Linux CI, and the Mac renders the same pixels, as ASV-587 recorded.)
- [x] Validate command green (`.claude/sprint-config.json`). Evidence: Validate green (see Close-out).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 420 iOS lines: `IslandTraderViews.swift` (285), `IslandFeature.swift:98-103` (6), the three `IslandScreenTests` cases (about 100), two `IslandWiringTests` halves (about 30). | PROCESS ticket size. |
| iOS's ad-hook "check-off" counts (`IslandWiringTests.swift:132`) are asserted as the completion flag written, and "no check-off" as no tracker row written. | Android has no ad hook until S8, as ASV-461 and ASV-471 recorded. |
| (Gate review) The trader shows the farm line and no co-op chrome, like the other pushed island pages; it reads no per-player row. | iOS hosts it in the same `IslandListHostingController` (`IslandFeature.swift:98-103`), but `coopScoped` registers only the island root (`AppShellCoordinator.swift:520`, `AppShellCoop.swift:133-137`) and `installCoopChrome` returns early for any other screen (`:141-142`); sprint-7a LANES rule 15. |
| The page is built on `IslandPage` and `IslandChip` only. Its helper composables (`IslandMenuRow`, `IslandStepperRow`, `IslandNumberRow`, `IslandResultCard`, `IslandChipLineView`, `IslandChipLineContent`) live in `IslandTraderScreen.kt`. | A19 lists only the screen and the route file; ASV-587's close-out says `IslandLoadingHeader` (a search field, an inert "Sort & filter") and `IslandCheckRow` do not fit the trader. |
| While the source (or its first snapshot, which holds the farm's day) loads, only the bar and farm line draw. | LANES rule 6: the header alone; the trader has no search and no "Sort & filter" (iOS gives it `menu: nil`), so its header is the bar. |
| No `rememberKeyedScope` and no `model.menu.reload()`. The model is `remember(source)` (it holds the tables and two functions, no flow and no scope); the chip opener is set in a `DisposableEffect` and cleared by identity (A22). | A14's keys apply to a model with a scope; this one has none, and the trader has no saved list choices to re-read (`makeTrader` passes `menu: nil`). Pinned by `theModelIsBuiltOncePerVisit`. |
| The farm's day is `source.snapshots.value.context` (the group's one source, ASV-586's holder), read through `collectAsState`. | The ticket's Scope; pinned by `theTradeBadgesFollowTheFarmsDay`. |
| The Trade and Item pickers are drawn here: a row (title, value, glass) that opens a drop-down of plain choices with no check mark, scrolled when long. | iOS `IslandMenuRow` is a `Menu` of plain buttons (no `.on` state), which `StardewMenuButton` (a button look, a check on the chosen entry) does not draw and `StardewPopupMenu` (no scroll) cannot hold 20-odd items for; both are design-system files outside this ticket's Files. One TalkBack stop: a button named by its title, the pick as its state, as iOS's label and value. |
| Want is `StardewStepperCard` ("Want: N", − and +), as the Scope says; iOS draws the title, the count and a system `Stepper` on a row. | The design system's stepper is iOS's `PondCapacityCard`-style adjustable card; one TalkBack stop named "Want" with the count as its state. The buttons dim at 1 and 999 where iOS's `Stepper` stays live and `setWant` clamps; the value written is the same. |
| "I have" is a `BasicTextField` over `islandHaveText` / `islandHaveValue`: empty at 0 with the prompt "0", digits only, the first four, an empty field is 0. The number keyboard is set (`KeyboardType.Number`); a Robolectric test cannot read it, so it is not asserted. | iOS `IslandNumberRow.text`; pinned by `theIHaveFieldTakesDigitsOnlyAndAtMostFour`. |
| No Report button. | iOS has no `ReportableScreen` conformer in `Packages/IslandFeature` at `034ccf35` (`grep` finds none; the only mention in `AppShell` is the generic check at `AppShellCoordinator.swift:2823`); `theTraderDrawsTheFarmLineAndNoChrome` pins its absence. |
| The three planks are one `LazyColumn` of three bodies, not one item per row. | iOS's `ScrollView` of one `VStack`; each body is a short fixed column, and the tests' 2400 dp frame composes all of it. |
| The shot waits for a row tagged `island.trader.row.`; the page is cut at the golden's 1000 dp (the planks, the menus' values and the first trades). | As ASV-587's shots over the bundled tables. |

## Close-out

- **Done.** `ui/island/IslandTraderScreen.kt`: `IslandTraderScreen(deps, tab)` plus an internal overload over a source, `TraderRows`, `IslandMenuRow`, `IslandStepperRow`, `IslandNumberRow` (`islandHaveText`, `islandHaveValue`), `IslandResultCard`, `IslandChipLineView`, `IslandChipLineContent` and `IslandTraderTags`. `ui/island/IslandRoutes.kt`: the `trader` route draws it; no placeholder is left in the file (the `ComingSoonScreen` and `WalnutTrackerModel` imports go).
- **Tests:** `IslandTraderScreenTest` 14 (`theRenderedTraderComposesEveryPartAndItsControlsAct`, `aChipLineDrawsEachPart`, `theNewRowsAndControlsAre44PointTargets`, the two `IslandWiringTests` halves, `thePicksSurviveARecreation`, `theIHaveFieldTakesDigitsOnlyAndAtMostFour`, `thePickersListTheirChoicesAndPickingOneReComputesTheAnswers`, `theTradeBadgesFollowTheFarmsDay`, `noTraderControlWritesAnything`, `theModelIsBuiltOncePerVisit`, `theTraderDrawsTheFarmLineAndNoChrome`, `theTraderDrawsOnlyItsBarWhileTheSourceLoads`, `aSourceThatFailsToLoadDrawsTheFailureRow`); `IslandScreenshotTest` 2 more goldens.
- **Mutations:** 10 of 10 killed (table in the PR body).
- **Validate:** see PR body.

### Notes for dependent tickets

- ASV-589: the trader is registered on every tab's group like the other pages (`rememberIslandHolder(deps, tab)`); nothing there changes. The island group has no placeholder left.
- Left for the close-out extraction (sprint 7b): the four island pages and the root repeat the bar, farm line and failure row through `IslandPage`; `IslandMenuRow` is the first picker row drawn as iOS's `Menu` (a title, a value, plain choices) and may move to the design system if another screen needs it (the Skull Cavern's luck, ASV-574).
