# ASV-463: Build the Machines root, the Machine list and the machine page

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-461, S6a-ASV-400 (`ui/machines/MachinesRoutes.kt` placeholders, `FarmNavGraph.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Machines / artisan
**iOS reference (at `034ccf35`):** `Packages/ArtisanFeature/Sources/ArtisanFeature/ArtisanFeature.swift:63-72` (root bar title "Machines"; rows "Machine list", "Chain calculator"), `:75-83` (`make`, `makeMachineDetail`: bar titled with the machine's name; nil for an unknown id), `:120-150` (the root re-reads on each appearance; bar "Machines" + farm line), `:154-205` (list and detail controllers); `ArtisanViews.swift:64-82` (list rows: sprite, box, opens the page), `:100-136` (page: title, source card, "Owned" toggle row, "Open <name>" row, "Recipes" plank); `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:258` (hub row "Machines", icon `Keg`), `:744-758` (`makeMachinesScreen`, `artisanDeps`), `:2168-2173` (a `machine` search result opens the page; an unknown id falls back to the Machines root); tests `ArtisanScreenTests.swift:28` `testActivatingEachRootRowPushesItsOwnScreen`, `:44` `testAMachineRowPushesItsDetailAndTheCalculatorOpensPreset` (the detail half), `:57` `testTheRenderedMachineListComposesItsPartsAndItsRowsAct`, `:112` `testTheRenderedDetailShowsOwnedAndTheRecipes`; `MachinesWiringTests.swift:44` `testTheMachinesHubRowOpensTheMachinesRoot`.

## Scope

- `ui/machines/MachinesRootScreen.kt` (new): bar "Machines" + the shell's farm line (`rememberShellFarmName()`); two rows, "Machine list" → `machines/list`, "Chain calculator" → `machines/calculator` (still S6a's Coming soon until ASV-464).
- `ui/machines/MachineListScreen.kt` (new): `StardewTrackerList` over ASV-461's `MachineListModel` (sort / show-completed sheet, search "Search machines"), rows with the machine sprite at a tie-free size and the Owned box (`launchEdit`); while loading only the header draws (LANES rule 6).
- `ui/machines/MachinePageScreen.kt` (new): the page as iOS; Owned through `launchEdit` (the page stays open: iOS reloads in place, A12); recipe rows open their output's item page on the same tab (`ShellNavigator.openItem`). No Report button (iOS's machine detail is not a `ReportableScreen`). An unknown id falls back to the Machines root, drawn in place on that route (iOS `AppShellCoordinator.swift:2168-2173`: "an id the table no longer holds falls back to Machines"); the root is every-tab (S6a README decision 3), so it shows on any tab.
- `ui/machines/MachinesRoutes.kt` (S6a-ASV-400's file): the root and list replace their placeholders; `machine/{id}` renders the page on every tab with its own per-entry source (A18); the group (root + list) shares one source through a remembered holder, keyed on the farm id (A14, LANES rule 3).

## Out of scope

- The chain calculator screen (ASV-464, same route file, after this). The switcher (ASV-481). Any edit of `FarmNavGraph.kt`, `StardewShell.kt`, `SearchRouting.kt` (S6a-ASV-400 already routes the hub row and the MACHINE kind to `machine/{id}`).

**Files:** new `ui/machines/{MachinesRootScreen,MachineListScreen,MachinePageScreen}.kt`, `ui/machines/MachinesRoutes.kt`; tests `test/…/ui/machines/{MachinesScreenTest,MachinesScreenshotTest}.kt`; goldens `machines_root_light.png`, `machine_list_{light,dark}.png`, `machine_page_keg_light.png`. About 500 lines.

## Acceptance criteria

- [ ] `MachinesScreenTest` (`RoomTestDb`): `activatingEachRootRowPushesItsOwnScreen` (asserted by `ShellNavigator.currentRoute()`: `tab/Farm/machines/list`, `tab/Farm/machines/calculator`); `aMachineRowPushesItsPage` (`tab/Farm/machine/(BC)12`); `theRenderedMachineListComposesItsPartsAndItsRowsAct` (ticking Keg stores `machines/(BC)12` completed; Back keeps the list's scroll and filters); `theRenderedPageShowsOwnedAndTheRecipes` (Owned ticks the same flag the list shows; a recipe row opens its output's item route); `aMachineSearchResultOpensItsPageOnTheSearchedTab` (Explore); `anUnknownMachineIdShowsTheMachinesRoot` (`machine/(BC)999999` on Explore draws the root's "Machine list" and "Chain calculator" rows).
- [ ] Same test: `theGroupSharesOneSource` (the list and the root read through one holder; the holder is not re-read from the entry on recomposition, A14).
- [ ] Goldens above, exact on Linux (LANES rule 4).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
