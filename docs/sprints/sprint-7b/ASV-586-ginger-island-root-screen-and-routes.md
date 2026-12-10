# ASV-586: Build the Ginger Island root: the walnut tracker on every tab, its co-op switcher and its group's one source

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-581, ASV-585, S7a-ASV-500 (`ui/island/IslandRoutes.kt` placeholder, `ExploreDependencies`) |

**Parity row:** `docs/parity/MATRIX.md` → Ginger Island (+ Perfection's Golden Walnuts count and its "Ginger Island" route, deferred by S5 ASV-318 / ASV-320)
**iOS reference (at `034ccf35`):** `Packages/IslandFeature/Sources/IslandFeature/IslandFeature.swift:66-95` (title "Ginger Island" 69; `make` 73-84: the root is the walnut tracker, its browse rows push their screens; `screen(for:)` 87-95), `:136-169` (`IslandListHostingController`: the bar title with the farm line, `menu.reload` and `model.reload` on every appear); `IslandViews.swift:18-86` (`WalnutTrackerView` and `WalnutRows`: placeholder, the "Group by" pill, the locked banner, the counter card, the four browse rows, the empty state, a plank per section); `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:194-195` (hub row "Ginger Island", icon `Mango_Sticky_Rice`), `:513-540` (`makeGingerIslandScreen`, `coopScoped(.gingerIsland, …)` at `:520`; dependencies 524-539); tests `IslandScreenTests.swift:23`, `:41`, `:265`, `:292`, `:309`; `Packages/AppShell/Tests/AppShellTests/IslandWiringTests.swift:39`, `:58`, `:73`, `:102`, `:116`.

## Scope

- `…/ui/island/IslandRoutes.kt` (S7a-ASV-500's placeholder; this ticket replaces its body, keeping `IslandRoutes.island(tab)` = `tab/<key>/island` and `NavGraphBuilder.islandDestinations(tab, deps)`, registered on every tab, A11 / A18): a nested graph `tab/<key>/islandGroup` whose entry holds `IslandSourceHolder` (A14: ASV-580's source, remembered once through `rememberIslandSource`, keyed on the farm id, keyed on the farm id only: the source follows the viewed player itself through `coop.viewedPlayer(farmId)` (6a LANES rule 12's per-farm flow); the holder does not rebuild it per player through `CoopViewer.sourcePerPlayer`), start destination `island(tab)`; the four pushed routes `island/parrotUnlocks`, `island/trader`, `island/fieldOffice`, `island/journalScraps` (under `island(tab)`) registered in the group as `ComingSoonScreen` placeholders, each replaced by its screen ticket (ASV-587, 588). The group pattern of `ui/monsters/MonstersRoutes.kt`.
- `…/ui/island/IslandRootScreen.kt` (new): `StardewListScreen` with "Search walnuts", the "Group by" pill, the locked banner, `IslandCounterCard`, the four browse rows (`StardewRow` with the opens accessory, ASV-581's subtitles) pushing their routes, a `StardewPlank` per section of `WalnutRow`s, the empty state; the "Sort & filter" sheet over ASV-581's menu. Bar: `StardewBarTitle("Ginger Island", farm = rememberShellFarmName(), coop = rememberCoopChrome(CoopScreen.GINGER_ISLAND))`: the co-op switcher (`journalScraps` is per player); no Report button (IslandFeature has no iOS `ReportableScreen`; LANES rule 8). Chip taps call `ExploreDependencies.openItem` (the item detail on the same tab). While the source loads only the header draws (LANES rule 7). Back on the root re-reads the store by construction (the source is a flow).
- Test tags: the four browse rows carry iOS's identifiers (`IslandText.swift:93-103`, `browseIdentifier`): `island.parrotUnlocks`, `island.trader`, `island.fieldOffice`, `island.journalScraps`, as `IslandRootTags` constants; the tests find the rows by them.

## Out of scope

- The four pushed screens (ASV-587, 588). Perfection's route to this screen (ASV-589). `StardewShell.kt`, `ShellHubs.kt`, `SearchRouting.kt`, `ExploreNavGraph.kt`, `SprintSevenRoutesTest.kt`, `ListDisplayOptions.kt` (S7a-ASV-500's; not edited).

**Files:** `…/ui/island/IslandRoutes.kt` (edit, S7a-ASV-500's placeholder), `…/ui/island/IslandRootScreen.kt` (new); tests `test/…/ui/island/IslandRootScreenTest.kt`, `test/…/ui/island/IslandScreenshotTest.kt` (new), goldens `island_root_{light,dark}.png`. About 450 lines. Existing file edited: `ui/island/IslandRoutes.kt`.

## Acceptance criteria

- [ ] `IslandRootScreenTest` (`RoomTestDb`) ports by name: `theRootIsTheWalnutTrackerAndItsParrotRowPushesTheUnlocks` (`IslandScreenTests:23`; lands on `tab/Explore/island/parrotUnlocks`), `theRenderedWalnutScreenComposesEveryPartAndItsControlsAct` (`:41`), `activatingEachBrowseRowPushesItsOwnScreen` (`:265`; each of the four routes, then Back), `theFieldOfficeHintIsDrawnOnTheWalnutCounterOnly` (`:292`; the root half, the parrot half is ASV-587's), `theRootRereadsTheStoreWhenAPushedScreenIsPoppedBackTo` (`:309`; a `fieldOffice` write while the pushed screen is open shows on the root's hint and subtitle after Back).
- [ ] Ports `IslandWiringTests` by name: `theDefaultDependenciesCarryTheBundledTables` (`:39`; "Found 0 of 130 walnuts"; the "Earned 0 of 11 walnuts" half is ASV-583's), `theGingerIslandHubRowOpensTheWalnutTracker` (`:58`; the Explore hub row "Ginger Island" lands on `tab/Explore/island` with the bar title "Ginger Island"), `theBoxesAreCheckOffsAndNothingElseIs` (`:73`; ticking banana-shrine and buying islandNorth reads "Spent 1 · Available 2"), `aWalnutItemChipOpensTheSharedItemDetail` (`:102`; `tab/Explore/item/(O)91`), `theLockedBannerReadsTheFarmsGingerIslandFlag` (`:116`).
- [ ] `theRootWorksOnEveryTab` (the root on Explore and on Villagers; LANES rule 5); `aScrapTickAfterASwitchWritesTheViewedPlayersRow` (A20: the switcher shows on a co-op farm; after switching to a farmhand the root's "Journal Scraps" subtitle reads the farmhand's rows); `aPageRedrawnAfterItsGroupEntryIsDestroyedNeverReadsThatEntryAgain` (the holder pattern's case).
- [ ] `IslandScreenshotTest`: `island_root_{light,dark}.png` (a fresh farm with Ginger Island on) recorded on Linux and listed in the PR.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 445 iOS lines: `IslandFeature.swift:66-169` (104), `IslandViews.swift:18-86` (69), `AppShellCoordinator.swift:513-540` (28), the five `IslandScreenTests` cases (about 130), five `IslandWiringTests` cases (about 75), helpers (about 40). | PROCESS ticket size. |
| The pushed routes are registered here as placeholders; ASV-587 then ASV-588 replace them in this one file, in a chain (586 → 587 → 588). | The routing contract: `IslandRoutes.kt` is edited by one screen ticket at a time; the root's browse rows need a destination to push. |
| The island group is one nested graph whose holder serves the root and the four pushed screens. | A14; iOS hands every island screen the same tracker (`AppShellCoordinator.swift:524-539`). |
| The farm line is on every island screen; no Report button. | iOS `IslandListHostingController` sets the farm on all five (`IslandFeature.swift:136-169`); no `ReportableScreen` in IslandFeature (LANES rule 8). |
| (Gate review) One viewed-player path: the source reads `coop.viewedPlayer(farmId)`; the holder keys on the farm only. | ASV-580's source already follows the per-farm flow (6a LANES rule 12); `CoopViewer.viewedPlayer` is the same farm's flow (`ui/shell/CoopViewer.kt:24-28`), so a holder that also rebuilt the source per player through `CoopViewer.sourcePerPlayer` would follow that one flow twice and rebuild a source that already re-keys itself. |
| (Gate review) The browse rows' test tags are iOS's `browseIdentifier` strings. | Ported, so a test reads the same ids on both platforms. |

## Close-out

(filled at close)
