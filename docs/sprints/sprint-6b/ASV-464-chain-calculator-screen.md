# ASV-464: Build the chain calculator

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-462, ASV-463 (`MachinesRoutes.kt`), S6a-ASV-423 (the harvest calculator's "See all" that `seeAllFromTheHarvestCalculatorLandsHere` taps) |

**Parity row:** `docs/parity/MATRIX.md` → Machines / artisan
**iOS reference (at `034ccf35`):** `Packages/ArtisanFeature/Sources/ArtisanFeature/ArtisanViews.swift:155-211` (the calculator: search field "Item to process…", results list, an input plank, a Quality menu card, an "Artisan" toggle row, the raw fact card "Sell raw: <g> each", the no-rows card, the rows; empty prompt "Search for an item to see what the machines make from it"); `ArtisanFeature.swift:86-89` (`makeCalculator(inputItemID:)`), `:210-233` (bar "Chain calculator" + farm line, re-read on appearance); `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:730-735` (Crops' best use "See all" pushes the calculator preset to the crop's item); tests `ArtisanScreenTests.swift:44` `testAMachineRowPushesItsDetailAndTheCalculatorOpensPreset` (the calculator half), `:87` `testTheRenderedCalculatorShowsItsRowsAndTheArtisanToggleActs`; `MachinesWiringTests.swift:60` `testOwnedIsACheckOffAndTheCalculatorsControlsAreNot`, `:80` `testSeeAllPushesTheCalculatorPresetToTheCropsItem`.

## Scope

- `ui/machines/ChainCalculatorScreen.kt` (new): the iOS layout over ASV-462's model; the search text and the quality are `rememberSaveable` (A13); a candidate tap sets the input; a row tap opens its output's item page on the same tab; the Artisan toggle writes through the model (`launchEdit`).
- `ui/machines/MachinesRoutes.kt`: `machines/calculator` (and its optional `input` argument, as S6a-ASV-400 registered it, `Uri.encode`d item id) renders the screen on every tab, replacing the placeholder. S6a-ASV-423's "See all" already pushes `machines/calculator?input=<item id>`; this ticket makes it land on the real screen.

## Out of scope

- The model (ASV-462). The switcher (ASV-481).

**Files:** new `ui/machines/ChainCalculatorScreen.kt`, `ui/machines/MachinesRoutes.kt`; tests `test/…/ui/machines/{ChainCalculatorScreenTest,MachinesScreenshotTest}.kt` (adds shots to ASV-463's file); goldens `chain_calculator_empty_light.png`, `chain_calculator_ancient_fruit_light.png`. About 350 lines.

## Acceptance criteria

- [x] `ChainCalculatorScreenTest` (`RoomTestDb`): `theRootRowOpensTheCalculator` (route `tab/Farm/machines/calculator`, screen shows the empty prompt); `theCalculatorOpensPreset` (route `…/machines/calculator?input=(O)454` shows Ancient Fruit with a Keg row, with Keg → Cask after the single steps (Dehydrator is first, as on iOS)); `theRenderedCalculatorShowsItsRowsAndTheArtisanToggleActs` (Artisan on raises the Wine row by the Artisan percent and stores only `professionToggles/artisan`); `theCalculatorsControlsAreNotCompletions` (quality, Artisan and search write no completion flag); `seeAllFromTheHarvestCalculatorLandsHere` (S6a's crop calculator "See all" for Ancient Fruit on the Today tab ends on `tab/Today/machines/calculator?input=(O)454` showing its rows). Evidence: the five tests pass; routes are read with `ShellNavigator.currentRoute()`; Ancient Fruit's four rows are pinned as words (Dehydrator, Keg, Preserves Jar, Keg → Cask) and rows are found by title, never by "Wine"; Artisan on moves Keg's 1650g to 2310g (the table's 40 %), and the farm's only stored row is `professionToggles/artisan = on`, not completed.
- [x] Same test: the search text and quality survive a configuration change and Back from an item page (A13). Evidence: `aConfigurationChange_keepsTheInputTheQualityAndTheSearch` (`StateRestorationTester`) and `backFromAnItemPage_keepsTheInputTheQualityAndTheSearch` (the shell; the Keg row's item page, then a page pushed over a typed search): the picked input (Grape) stays over the route's `(O)454`, the quality's figure is checked ("Sell raw: 120g each" at Gold, 160g at Iridium), the field keeps its text and still filters.
- [x] Goldens above, exact on Linux. Evidence: `chain_calculator_empty_light.png` and `chain_calculator_ancient_fruit_light.png` recorded with `recordRoborazziDebug --tests '*MachinesScreenshotTest.calculator*'` (no other golden changed) and looked at: the bar with its farm line, the field, then the prompt; and the plank, "Quality: Normal", Artisan off, "Sell raw: 550g each" and the four rows, Dehydrator first. Neither draws a sprite, so nothing is scaled (LANES rule 4); CI compares on Linux (see the PR).
- [x] Validate command green. Evidence: locally `./gradlew assembleDebug testDebugUnitTest verifyRoborazziDebug lintDebug`, `./gradlew performanceTest` and the four Python checks, all exit 0 (3117 tests; a first run had one failure in an untouched test, `FarmsListModelTest.testATypeShowsItsNameAndSavesItsStoredString`, which passed alone and in the full rerun); CI on the PR.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The calculator keeps its tables in its own back-stack entry (the machine page's `MachinePageHolder`, which holds only `ArtisanTables`), and builds its `ChainCalculatorModel` per visit with `remember` and `rememberCoroutineScope()`. | A18: the route sits outside `machinesGroup` and is pushed on any tab ("See all"). The model takes the tab's `openItem`; a `ViewModel`-lived model would outlive that navigator. One holder class for both per-entry screens avoids a second copy of the same four lines. |
| The chosen input is `rememberSaveable` too (the ticket names the search text and the quality). It starts as the route's `input` and follows every pick. | Without it a rotation or Back from an item page would put the route's item back over the one the player picked; iOS keeps its view model alive across both. |
| The field draws from the first frame; nothing draws under it until `state.isLoaded`. | LANES rule 6, and a preset route must never show "Search for an item…" before its rows (`aPresetRoute_drawsNothingUnderTheFieldUntilTheFarmIsRead` holds Room's thread to prove it). |
| The Artisan switch ignores the Boolean it is handed and calls `model.flipArtisan()` in `launchEdit`; the player is `ChecklistPlayer(LocalShellEnvironment.current.coop)`. | ASV-497 / A20: the write flips the stored value for the player viewed when it runs. `twoQuickTapsOnArtisan_endWhereTheyBegan` and `coop_artisanLandsOnThePlayerViewedAtWriteTime` fail otherwise. |
| The screen is one `LazyColumn` (the field is its first item), where iOS has a `ScrollView` over a `VStack`. | The search can list every item a machine takes; a plain column would compose them all with their sprites. The order and insets are iOS's. |
| Quality is a `StardewMenuButton` reading "Quality: Normal", full width; Artisan is a `StardewSwitch`. iOS draws a card holding a menu label, and a `StardewToggleRow`. | The harvest calculator (ASV-423) draws the same two iOS controls this way; Android has no card-menu or toggle-row component, and `ComponentCatalog.kt` takes no 6b edit (LANES). |
| Picking a result clears the field as well as the model's search. iOS keeps the typed text in its field (its UIKit field is one-way: `select` empties only the view model's search). | Android's field shows the screen's saved text, which is handed back to the model on every rebuild: left in place it would re-open the closed search after Back or a rotation. |
| TalkBack hears the Quality button as "Quality: Normal" with the state "Normal"; iOS's label is "Quality" and its value "Normal". | `StardewMenuButton` names itself by its title, as the harvest calculator's menus do; the doubled value is S9 polish, not this ticket's component. |
| The list's scroll is a saved `StardewListScrollState`, settled by `restoreWhenRowsArrive()` (review of #274, B1). | The model is rebuilt per visit, so the first frame after Back or a rotation holds the field alone and a plain saved `LazyListState` clamps to it (the ASV-332 defect class). The helper's one-header-item assumption fits: the field is the list's one item before its parts. `backFromAnItemPage_keepsTheScroll` and `aConfigurationChange_keepsTheScroll` fail without it. |
| The column ends with `space.l` of padding, where iOS leaves the assistant bubble's clearance. | Android has no assistant bubble yet. |
| `ChainCalculatorScreen(deps, input)` takes no tab. | `FarmDependencies` is already bound to the tab it was built for (`openItem`); the screen pushes no route of its own. |
| Tests beyond the ticket's names: the first-frame gate, two quick taps, the co-op write, the no-results row. Option rows are read by tag prefix and matched by title. | Orchestrator notes from the ASV-462 reviews; two rows read "Wine". |
| The gate test's wait on the tables' holder pumps the main looper itself (`shadowOf(Looper.getMainLooper()).idle()`); only that wait needs it (the holder's `viewModelScope` resumes on the main thread), not the Artisan lock's. | Seen in the gate test: with a condition that reads no node, `compose.waitUntil` timed out with every worker idle, and the tables' read (which resumes on the main thread) finished as soon as the condition pumped the looper. |
| Left as they are: the "Coming soon until ASV-464" notes in `MachinesRootScreen.kt`'s KDoc and `HarvestCalculatorScreenTest.seeAll_landsOnTheMachinesCalculatorOnTheSameTab`'s KDoc. | Neither file is in this ticket's Files line; both tests still pass (they assert the route). For the sprint close or ASV-481. |

## Close-out

- **Built:** `ChainCalculatorScreen.kt` (the screen, its drawing, its tags); `MachinesRoutes.kt` (the calculator route draws the screen on every tab; the placeholder and its two imports are gone; KDoc).
- **Tests:** `ChainCalculatorScreenTest` (14): the five named, the two A13 tests, the no-results row, the first-frame gate, two quick taps, the co-op write; after the review of #274, the scroll kept on Back and on a configuration change (a 480 dp window), and Back at once not cancelling the Artisan write. `MachinesScreenshotTest` gains `calculator_empty_light` and `calculator_ancient_fruit_light`.
- **Mutation proof** (each applied to `ChainCalculatorScreen.kt`, `ChainCalculatorScreenTest` run, then reverted):

| Mutation | Failed |
|---|---|
| The switch writes the drawn value's opposite (`setToggle(!state.artisan)` on the drawn farm, host) | `twoQuickTapsOnArtisan_endWhereTheyBegan` (the second tap wrote nothing: the wait for two writes timed out), `coop_artisanLandsOnThePlayerViewedAtWriteTime` (Sam's row never written) |
| The `isLoaded` gate removed (`val shown = state`) | `aPresetRoute_drawsNothingUnderTheFieldUntilTheFarmIsRead` ("the empty prompt drew before the farm was read") |
| The saved input loses to the route's (`inputItemId = input ?: savedInput`) | `aConfigurationChange_…`, `backFromAnItemPage_…` (the Grape plank never came back) |
| The quality not saved (`savedQuality = quality` removed) | `aConfigurationChange_…`, `backFromAnItemPage_…` ("the quality was lost") |
| The search not handed back to the rebuilt model (`.also { built.search.value = search }` removed) | `aConfigurationChange_…`, `backFromAnItemPage_…` (the result row never came back) |
| The list's scroll state is the default one (`state = scroll.list` removed; the head before the review of #274) | `backFromAnItemPage_keepsTheScroll` ("Keg → Cask" at y 338 before, 660 after Back), `aConfigurationChange_keepsTheScroll` (400 before, 660 after) |
| The Artisan write in `scope.launch` in place of `launchEdit` | `backAtOnce_cannotCancelTheArtisanWrite` (the row was never stored) |

- **Edits outside the ticket:** none.
- **Seen once, not from this ticket:** `MachinesScreenTest.theRenderedPageShowsOwnedAndTheRecipes` failed once locally in a first cold run (`artisan.machine.open` not found straight after Back, `MachinesScreenTest.kt` about line 370: no wait between `back()` and the scroll) and passed on every later run; that file and `MachinePageScreen.kt` are unchanged here.
