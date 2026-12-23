# ASV-579: Build the Forge and secret-area screens

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | S7a-ASV-500 (`ui/caveguide/CaveGuideRoutes.kt`), ASV-578 (`ui/caveguide/CaveGuideRoutes.kt`, chain #5; `ui/caveguide/CaveAreaRow.kt`), ASV-577 (`caveguide/ForgeModel.kt`, `SecretAreasModel.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Cave guide
**iOS reference (at `034ccf35`):** `Packages/CaveGuideFeature/Sources/CaveGuideFeature/CaveAreasViews.swift:165-224` (`ForgeView`: a list screen, placeholder "Search enchantments", the "Applies to" pills in its header; `ForgeRows`; `ForgeRowView`: one element with name, effect, "For: …" and cost chips, each chip "Open <item>"), `:225-288` (`SecretAreasView`: placeholder "Search areas"; `SecretAreasRows`; `SecretAreaRowView`: the shared row with "Done" / "Not done" and "Open <unlock item>"); `CaveGuideFeature.swift:174-189` (`makeForge`, `makeSecretAreas`: list hosts with the farm line). Tests ported: `Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/CaveAreasScreenTests.swift:372` `testAForgeRowAndASecretAreaRowAreOneStopWithTheirChips`, `:524` `testTheRenderedForgeScreenDrawsThePillsAndAPillNarrowsTheList`, `:550` `testTheRenderedSecretAreasScreenListsEveryAreaAndChecksOne`; `Packages/AppShell/Tests/AppShellTests/CaveGuideWiringTests.swift:98` `testVolcanoAndSecretAreaBoxesAreCheckOffsAndForgePillsAreNot` (in part), `:122` `testAForgeCostChipOpensTheSharedItemDetail`.

## Scope

- `ui/caveguide/ForgeScreen.kt` (new): `StardewListScreen` over `ForgeModel` with "Search enchantments" (`rememberSaveable`), the "Applies to" pills (`StardewPill`), the farm line, rows (one merged node, cost chips as custom actions opening `deps.openItem`), the sheet with "By item" / A–Z.
- `ui/caveguide/SecretAreasScreen.kt` (new): `StardewListScreen` over `SecretAreasModel` with "Search areas", ASV-578's `CaveAreaRow` (toggle through `launchEdit`, no go-back), empty states.
- `ui/caveguide/CaveGuideRoutes.kt` (chain #6, last): replace the `forge(tab)` and `secretAreas(tab)` placeholders. After this ticket the file registers no placeholder.

## Out of scope

- The check-off counts iOS's wiring test asserts (S8: BACKLOG 8.3.6, 10.5.1).

**Files:** edited `…/ui/caveguide/CaveGuideRoutes.kt`, `…/caveguide/ForgeModel.kt` (review fix B1, ASV-577's file), `test/…/ui/caveguide/{CaveGuideRoutesTest,CaveGuideScreenshotTest}.kt`; new `…/ui/caveguide/{ForgeScreen,SecretAreasScreen}.kt`, `test/…/ui/caveguide/ForgeAndSecretAreasScreenTest.kt`; goldens `caveguide_forge_{light,dark}.png`, `caveguide_secret_areas_{light,dark}.png`. About 380 lines.

## Acceptance criteria

- [x] `ForgeAndSecretAreasScreenTest.aForgeRowAndASecretAreaRowAreOneStopWithTheirChips`: the Forge row (fixture) is one node with its label and custom actions "Open Prismatic Shard", "Open Cinder Shard" (the second opens `(O)848`); the Sewers row is one node with state "Not done", custom action "Open Rusty Key" (opens `(UNSOURCED)RustyKey`), and its click toggles once. Evidence: the named test (also pins no click, state, role or box on a Forge row); mutation 18.
- [x] `ForgeAndSecretAreasScreenTest.theRenderedForgeScreenDrawsThePillsAndAPillNarrowsTheList`: the placeholder "Search enchantments", the "Applies to" pills, 26 rows; clicking "Rings" leaves only "Combined Rings" and saves `ring-combine`. Evidence: the named test; mutations 1, 2.
- [x] `ForgeAndSecretAreasScreenTest.theRenderedSecretAreasScreenListsEveryAreaAndChecksOne`: the placeholder "Search areas", every area row; clicking "Quarry Mine" stores `quarry-mine` in `caveAreas` and shows "Done". Evidence: the named test; mutation 16.
- [x] `ForgeAndSecretAreasScreenTest.theVolcanoAndSecretAreaBoxesWriteTheStore` (the write half of iOS `CaveGuideWiringTests:98`): a pill and a search write nothing to the tracker; the Volcano floor 10 box stores `volcano-10` and the Forge line reads "Forge reached"; the Sewers box stores `sewers`. Evidence: the named test (no `CaveGuideDomains` domain written by the pill or search).
- [x] `CaveGuideRoutesTest.aForgeCostChipOpensTheSharedItemDetail`: with "All" picked, "Artful"'s "Open Cinder Shard" opens the item page for `(O)848` on the same tab; every root row now reaches a real screen, none the Coming soon placeholder. Evidence: the named test on Explore and Villagers, plus `everyRootRowReachesARealScreen` on both tabs; mutations 17, 19.
- [x] Goldens `caveguide_forge_light.png`, `caveguide_forge_dark.png` (All), `caveguide_secret_areas_light.png`, `caveguide_secret_areas_dark.png` (Quarry Mine done) committed. Evidence: 4 PNGs under `app/src/test/screenshots/`.
- [x] Validate command green (`.claude/sprint-config.json`). Evidence: Close-out.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 250 iOS lines: `CaveAreasViews.swift:165-288` 124, the two factories 16, three cases about 80, two wiring cases about 35. | Budget (under). |
| The secret-area row's "Mark done" is the merged node's click, as in ASV-578. | Same rule. |
| iOS `StardewAdaptiveColumns` (a second column on a regular-width screen) is not ported. | Android has no regular-width shell. |
| iOS `bubbleClearance` (space under the last row for the assistant bubble) is not ported; the last row has `space.m` under it. | No assistant bubble on these screens. |
| While the tables load, the Forge header draws inert "Applies to" pills with the saved pick on. | iOS has no load step; the header stays the same height when rows arrive. |
| The empty-state row is `StardewListScreen`'s own, in place of the rows (iOS draws it above an empty list). | Same result: there are no rows when it shows. |
| The Forge model is keyed on the tables and the display-options store, not on a farm. | It reads nothing per farm; a pill is device-wide. |
| Deleting the secret areas' `loaded` guard alone is not observable (the unloaded model state has no rows and no empty state). The loading test is pinned by drawing an empty-state row before load (mutation 9). | The guard stays (LANES rule 6). |
| Forge pills are asserted 44 dp tall only. | Robolectric measures text too narrow for a short pill's width to mean anything; `StardewPill` is the design system's. |
| `ForgeModel` (ASV-577's file) takes `initialSearch`, before `openItem` (A19, review fix B1). | The model's first state was unfiltered, so a searched Forge lost its place after Back: the restored scroll settled on all 26 rows before the filter applied. The saved "Applies to" pick was already in the first state. |
| Tests outnumber the ticket's line budget. | Review rules ask for restore, resume, loading and leave tests per screen. |

## Close-out

- `assembleDebug lintDebug performanceTest`: BUILD SUCCESSFUL. `testDebugUnitTest verifyRoborazziDebug`: BUILD SUCCESSFUL (goldens recorded on this Mac with `recordRoborazziDebug --tests '*CaveGuideScreenshotTest'`; only the four new files changed; Linux CI verifies). The 4 Python checks (`check_reference_data.py`, `check_item_images.py`, `sync_ios_content.py --check`, `build_v4_id_map.py --check`): all pass.
- Tests added: `ForgeAndSecretAreasScreenTest` (37 cases); `CaveGuideRoutesTest` (+3: `everyRootRowReachesARealScreen`, `aForgeCostChipOpensTheSharedItemDetail`, `backFromAPageKeepsTheForgesScroll`); `CaveGuideScreenshotTest` (+4 goldens).
- 24 mutations, each run alone against its named test: each failed it and was reverted (table in the PR body).
- Review fixes: B1 (both `aRestoredForgeSearchedFor*KeepsItsScroll` tests failed on the old code: the list moved by one row, and pass now); pins for the "Sort & filter" count, the secret-area write's `launchEdit` and the model's keyed scope; a box assertion that could not fail removed; scroll failure messages; two comments. Re-run: `testDebugUnitTest --tests '*caveguide*'` (includes `ForgeAndSecretAreasModelTest`), `verifyRoborazziDebug --tests '*CaveGuideScreenshotTest'` (goldens unchanged), `assembleDebug lintDebug`: all BUILD SUCCESSFUL.
- `CaveGuideRoutes.kt` registers no placeholder; `soon(...)` and its imports are removed.
- Left for the sprint close-out (outside this ticket's files): `docs/parity/MATRIX.md` "Cave guide" row is still unticked; the sprint-7b README status column still reads `todo`.
