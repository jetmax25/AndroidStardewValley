# ASV-463: Build the Machines root, the Machine list and the machine page

| Status | Layer | Depends on |
|--------|-------|------------|
| in review | ui | ASV-461, S6a-ASV-400 (`ui/machines/MachinesRoutes.kt` placeholders, `FarmNavGraph.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Machines / artisan
**iOS reference (at `034ccf35`):** `Packages/ArtisanFeature/Sources/ArtisanFeature/ArtisanFeature.swift:63-72` (root bar title "Machines"; rows "Machine list", "Chain calculator"), `:75-83` (`make`, `makeMachineDetail`: bar titled with the machine's name; nil for an unknown id), `:120-150` (the root re-reads on each appearance; bar "Machines" + farm line), `:154-205` (list and detail controllers); `ArtisanViews.swift:64-82` (list rows: sprite, box, opens the page), `:100-136` (page: title, source card, "Owned" toggle row, "Open <name>" row, "Recipes" plank); `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:258` (hub row "Machines", icon `Keg`), `:744-758` (`makeMachinesScreen`, `artisanDeps`), `:2168-2173` (a `machine` search result opens the page; an unknown id falls back to the Machines root); tests `ArtisanScreenTests.swift:28` `testActivatingEachRootRowPushesItsOwnScreen`, `:44` `testAMachineRowPushesItsDetailAndTheCalculatorOpensPreset` (the detail half), `:57` `testTheRenderedMachineListComposesItsPartsAndItsRowsAct`, `:112` `testTheRenderedDetailShowsOwnedAndTheRecipes`; `MachinesWiringTests.swift:44` `testTheMachinesHubRowOpensTheMachinesRoot`.

## Scope

- `ui/machines/MachinesRootScreen.kt` (new): bar "Machines" + the shell's farm line (`rememberShellFarmName()`); two rows, "Machine list" → `machines/list`, "Chain calculator" → `machines/calculator` (still S6a's Coming soon until ASV-464).
- `ui/machines/MachineListScreen.kt` (new): `StardewListScreen` over ASV-461's `MachineListModel` (amended at the ASV-461 review: not `StardewTrackerList`; see Decisions): `state.rows`, `state.emptyState` with `model.resolve`, `model.menu` (sort / show-completed sheet, search "Search machines"), `model.menu.reload()` each time the screen appears; rows with the machine sprite at a tie-free size and the Owned box (`launchEdit`); the screen owns `ArtisanTables.load`, and while it runs only the header draws (LANES rule 6).
- `ui/machines/MachinePageScreen.kt` (new): the page as iOS; Owned through `launchEdit` (the page stays open: iOS reloads in place, A12); recipe rows open their output's item page on the same tab (`ShellNavigator.openItem`). No Report button (iOS's machine detail is not a `ReportableScreen`). An unknown id falls back to the Machines root, drawn in place on that route (iOS `AppShellCoordinator.swift:2168-2173`: "an id the table no longer holds falls back to Machines"); the root is every-tab (S6a README decision 3), so it shows on any tab.
- `ui/machines/MachinesRoutes.kt` (S6a-ASV-400's file): the root and list replace their placeholders; `machine/{id}` renders the page on every tab with its own per-entry source (A18); the group (root + list) shares one source through a remembered holder, keyed on the farm id (A14, LANES rule 3).

## Out of scope

- The chain calculator screen (ASV-464, same route file, after this). The switcher (ASV-481). Any edit of `FarmNavGraph.kt`, `StardewShell.kt`, `SearchRouting.kt` (S6a-ASV-400 already routes the hub row and the MACHINE kind to `machine/{id}`).

**Files:** new `ui/machines/{MachinesRootScreen,MachineListScreen,MachinePageScreen}.kt`, `ui/machines/MachinesRoutes.kt`; tests `test/…/ui/machines/{MachinesScreenTest,MachinesScreenshotTest}.kt`; goldens `machines_root_light.png`, `machine_list_{light,dark}.png`, `machine_page_keg_light.png`. About 500 lines.

## Acceptance criteria

- [x] `MachinesScreenTest` (`RoomTestDb`): `activatingEachRootRowPushesItsOwnScreen` (asserted by `ShellNavigator.currentRoute()`: `tab/Farm/machines/list`, `tab/Farm/machines/calculator`); `aMachineRowPushesItsPage` (`tab/Farm/machine/(BC)12`); `theRenderedMachineListComposesItsPartsAndItsRowsAct` (ticking Keg stores `machines/(BC)12` completed; Back keeps the list's scroll and filters); `theRenderedPageShowsOwnedAndTheRecipes` (Owned ticks the same flag the list shows; a recipe row opens its output's item route); `aMachineSearchResultOpensItsPageOnTheSearchedTab` (Explore); `anUnknownMachineIdShowsTheMachinesRoot` (`machine/(BC)999999` on Explore draws the root's "Machine list" and "Chain calculator" rows). Evidence: `MachinesScreenTest` 8/8 pass locally (`testDebugUnitTest --tests 'com.pickledgames.stardewvalleyguide.ui.machines.*'`); the list test also asserts the search "wine" keeps Keg and Cask (what a machine makes), and that the order is the table's in-game order.
- [x] Same test: `theGroupSharesOneSource` (the list and the root read through one holder; the holder is not re-read from the entry on recomposition, A14). Evidence: hosted with a counting `backStackEntry`, one lookup per screen across three forced recompositions each, the same `MachinesSourceHolder` instance, and the list's search lands in that holder's model; plus `theGroupsSourceLivesInTheGroupsEntry` (shell: the group entry's holder is the same for root and list and survives Back).
- [x] Goldens above, exact on Linux (LANES rule 4). Evidence: `MachinesScreenshotTest` recorded with `recordRoborazziDebug`, `verifyRoborazziDebug` green locally; CI compares on Linux (see the PR). Sprites draw through `StardewArtScaler` (`drawFitted`); Keg's 16 × 32 art fits the 96 px row frame at a whole 3×.
- [x] Validate command green. Evidence: locally `verifyRoborazziDebug` over `ui.machines.*`, `ui.farm.*` (incl. `SprintSixRoutesTest`), `machines.*`, `ui.search.*` (85 tests, 0 failures) and `lintDebug` BUILD SUCCESSFUL (no issue in `ui/machines`); `check_reference_data.py`, `check_item_images.py`, `sync_ios_content.py --check`, `build_v4_id_map.py --check` exit 0; the full validate command runs in CI on the PR.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The list is `StardewListScreen` over the model's `state.rows`, `state.emptyState`, `model.resolve` and `model.menu`, not `StardewTrackerList` (Scope amended; binding correction from the ASV-461 review). | iOS `MachineListView` uses `StardewListScreen` over the view model's rows. `StardewTrackerList` re-applies `TrackerListRules`: title/subtitle-only search ("wine" would drop Keg and Cask), a collator A–Z unlike Swift's `<`, and its own hide-completed and progress bar. |
| The root and the list sit in a nested graph `machinesGroup` whose entry holds one `MachinesSourceHolder` (tables, item graph, the `MachineListModel`); the page holds its own `MachinePageHolder` (A18). The root reads the holder though it draws nothing from it. | A14 / LANES rule 3; the farm-id keying is inside `MachineListModel`. The root reading it starts the table load before the list opens and gives the AC's "one holder" a concrete reader. |
| The search text is held in the list screen's saved state and handed to the model; the empty row's "clear search" clears it there, "show completed" goes to `model.resolve`. | Crops' pattern (`CropsScreen`); keeps the field and the model in step after a process restore. |
| Row and page tags follow iOS identifiers (`artisan.machines.<id>`); "Chain calculator" and "Machines" live in `MachinesRootMetric`. | `ArtisanText` (ASV-461) holds no root words, and its file is outside this ticket's Files. |
| A row opens its page through `deps.push(MachinesRoutes.machine(tab, id))`, not `model.openMachine`. | The model is shared by the group; setting a navigator lambda on it from a screen would outlive that screen's tab binding. |
| The page draws the Owned row only once the farm's flag is read. | No unticked box flashes before the stored flag (as `AchievementDetailScreen` gates its content). |
| No co-op item on these screens. | The switcher is ASV-481's; `machines` is shared. |

## Close-out

New `ui/machines/{MachinesRootScreen,MachineListScreen,MachinePageScreen}.kt`; `MachinesRoutes.kt` replaces the root, list and machine placeholders (the calculator stays Coming soon for ASV-464). Tests `MachinesScreenTest` (8) and `MachinesScreenshotTest` (4 goldens). Only Keg has a `spriteKey` in `Items.json`, so the other machine rows draw the blank frame, as iOS's `ItemSpriteLookup` does (data, not this ticket). No edit outside the ticket's Files.
