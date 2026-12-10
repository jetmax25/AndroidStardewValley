# ASV-579: Build the Forge and secret-area screens

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | S7a-ASV-500 (`ui/caveguide/CaveGuideRoutes.kt`), ASV-578 (`ui/caveguide/CaveGuideRoutes.kt`, chain #5; `ui/caveguide/CaveAreaRow.kt`), ASV-577 (`caveguide/ForgeModel.kt`, `SecretAreasModel.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Cave guide
**iOS reference (at `034ccf35`):** `Packages/CaveGuideFeature/Sources/CaveGuideFeature/CaveAreasViews.swift:165-224` (`ForgeView`: a list screen, placeholder "Search enchantments", the "Applies to" pills in its header; `ForgeRows`; `ForgeRowView`: one element with name, effect, "For: …" and cost chips, each chip "Open <item>"), `:225-288` (`SecretAreasView`: placeholder "Search areas"; `SecretAreasRows`; `SecretAreaRowView`: the shared row with "Done" / "Not done" and "Open <unlock item>"); `CaveGuideFeature.swift:174-189` (`makeForge`, `makeSecretAreas`: list hosts with the farm line). Tests ported: `Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/CaveAreasScreenTests.swift:372` `testAForgeRowAndASecretAreaRowAreOneStopWithTheirChips`, `:524` `testTheRenderedForgeScreenDrawsThePillsAndAPillNarrowsTheList`, `:550` `testTheRenderedSecretAreasScreenListsEveryAreaAndChecksOne`; `Packages/AppShell/Tests/AppShellTests/CaveGuideWiringTests.swift:98` `testVolcanoAndSecretAreaBoxesAreCheckOffsAndForgePillsAreNot` (in part), `:122` `testAForgeCostChipOpensTheSharedItemDetail`.

## Scope

- `ui/caveguide/ForgeScreen.kt` (new): `StardewListScreen` over `ForgeModel` with "Search enchantments" (`rememberSaveable`), the "Applies to" pills (`StardewPill`), the farm line, rows (one merged node, cost chips as custom actions opening `deps.openItem`), the sheet with "By item" / A–Z.
- `ui/caveguide/SecretAreasScreen.kt` (new): `StardewListScreen` over `SecretAreasModel` with "Search areas", ASV-578's `CaveAreaRow` (toggle through `launchEdit`, no go-back), empty states.
- `ui/caveguide/CaveGuideRoutes.kt` (chain #6, last): replace the `forge(tab)` and `secretAreas(tab)` placeholders. After this ticket the file registers no placeholder.

## Out of scope

- The check-off counts iOS's wiring test asserts (S8: BACKLOG 8.3.6, 10.5.1).

**Files:** edited `…/ui/caveguide/CaveGuideRoutes.kt`, `test/…/ui/caveguide/{CaveGuideRoutesTest,CaveGuideScreenshotTest}.kt`; new `…/ui/caveguide/{ForgeScreen,SecretAreasScreen}.kt`, `test/…/ui/caveguide/ForgeAndSecretAreasScreenTest.kt`; goldens `caveguide_forge_{light,dark}.png`, `caveguide_secret_areas_{light,dark}.png`. About 380 lines.

## Acceptance criteria

- [ ] `ForgeAndSecretAreasScreenTest.aForgeRowAndASecretAreaRowAreOneStopWithTheirChips`: the Forge row (fixture) is one node with its label and custom actions "Open Prismatic Shard", "Open Cinder Shard" (the second opens `(O)848`); the Sewers row is one node with state "Not done", custom action "Open Rusty Key" (opens `(UNSOURCED)RustyKey`), and its click toggles once.
- [ ] `ForgeAndSecretAreasScreenTest.theRenderedForgeScreenDrawsThePillsAndAPillNarrowsTheList`: the placeholder "Search enchantments", the "Applies to" pills, 26 rows; clicking "Rings" leaves only "Combined Rings" and saves `ring-combine`.
- [ ] `ForgeAndSecretAreasScreenTest.theRenderedSecretAreasScreenListsEveryAreaAndChecksOne`: the placeholder "Search areas", every area row; clicking "Quarry Mine" stores `quarry-mine` in `caveAreas` and shows "Done".
- [ ] `ForgeAndSecretAreasScreenTest.theVolcanoAndSecretAreaBoxesWriteTheStore` (the write half of iOS `CaveGuideWiringTests:98`): a pill and a search write nothing to the tracker; the Volcano floor 10 box stores `volcano-10` and the Forge line reads "Forge reached"; the Sewers box stores `sewers`.
- [ ] `CaveGuideRoutesTest.aForgeCostChipOpensTheSharedItemDetail`: with "All" picked, "Artful"'s "Open Cinder Shard" opens the item page for `(O)848` on the same tab; every root row now reaches a real screen, none the Coming soon placeholder.
- [ ] Goldens `caveguide_forge_light.png`, `caveguide_forge_dark.png` (All), `caveguide_secret_areas_light.png`, `caveguide_secret_areas_dark.png` (Quarry Mine done) committed.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 250 iOS lines: `CaveAreasViews.swift:165-288` 124, the two factories 16, three cases about 80, two wiring cases about 35. | Budget (under). |
| The secret-area row's "Mark done" is the merged node's click, as in ASV-578. | Same rule. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
