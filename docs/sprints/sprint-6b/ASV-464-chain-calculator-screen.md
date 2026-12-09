# ASV-464: Build the chain calculator

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-462, ASV-463 (`MachinesRoutes.kt`), S6a-ASV-423 (the harvest calculator's "See all" that `seeAllFromTheHarvestCalculatorLandsHere` taps) |

**Parity row:** `docs/parity/MATRIX.md` → Machines / artisan
**iOS reference (at `034ccf35`):** `Packages/ArtisanFeature/Sources/ArtisanFeature/ArtisanViews.swift:155-211` (the calculator: search field "Item to process…", results list, an input plank, a Quality menu card, an "Artisan" toggle row, the raw fact card "Sell raw: <g> each", the no-rows card, the rows; empty prompt "Search for an item to see what the machines make from it"); `ArtisanFeature.swift:86-89` (`makeCalculator(inputItemID:)`), `:210-233` (bar "Chain calculator" + farm line, re-read on appearance); `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:730-735` (Crops' best use "See all" pushes the calculator preset to the crop's item); tests `ArtisanScreenTests.swift:44` `testAMachineRowPushesItsDetailAndTheCalculatorOpensPreset` (the calculator half), `:87` `testTheRenderedCalculatorShowsItsRowsAndTheArtisanToggleActs`; `MachinesWiringTests.swift:60` `testOwnedIsACheckOffAndTheCalculatorsControlsAreNot`, `:80` `testSeeAllPushesTheCalculatorPresetToTheCropsItem`.

## Scope

- `ui/machines/ChainCalculatorScreen.kt` (new): the iOS layout over ASV-462's model; the search text and the quality are `rememberSaveable` (A13); a candidate tap sets the input; a row tap opens its output's item page on the same tab; the Artisan toggle writes through the model (`launchEdit`).
- `ui/machines/MachinesRoutes.kt`: `machines/calculator` (and its optional `input` argument, as S6a-ASV-400 registered it, `Uri.encode`d item id) renders the screen on every tab, replacing the placeholder. S6a-ASV-423's "See all" already pushes `machines/calculator?input=<item id>`; this ticket makes it land on the real screen.

## Out of scope

- The model (ASV-462). The switcher (ASV-481).

**Files:** new `ui/machines/ChainCalculatorScreen.kt`, `ui/machines/MachinesRoutes.kt`; tests `test/…/ui/machines/{ChainCalculatorScreenTest,MachinesScreenshotTest}.kt` (adds shots to ASV-463's file); goldens `chain_calculator_empty_light.png`, `chain_calculator_ancient_fruit_light.png`. About 350 lines.

## Acceptance criteria

- [ ] `ChainCalculatorScreenTest` (`RoomTestDb`): `theRootRowOpensTheCalculator` (route `tab/Farm/machines/calculator`, screen shows the empty prompt); `theCalculatorOpensPreset` (route `…/machines/calculator?input=(O)454` shows Ancient Fruit with a Keg row, with Keg → Cask after the single steps (Dehydrator is first, as on iOS)); `theRenderedCalculatorShowsItsRowsAndTheArtisanToggleActs` (Artisan on raises the Wine row by the Artisan percent and stores only `professionToggles/artisan`); `theCalculatorsControlsAreNotCompletions` (quality, Artisan and search write no completion flag); `seeAllFromTheHarvestCalculatorLandsHere` (S6a's crop calculator "See all" for Ancient Fruit on the Today tab ends on `tab/Today/machines/calculator?input=(O)454` showing its rows).
- [ ] Same test: the search text and quality survive a configuration change and Back from an item page (A13).
- [ ] Goldens above, exact on Linux.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
