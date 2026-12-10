# ASV-578: Build the Volcano Dungeon screen

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | S7a-ASV-500 (`ui/caveguide/CaveGuideRoutes.kt`), ASV-574 (`ui/caveguide/CaveGuideRoutes.kt`, chain #4), ASV-576 (`caveguide/VolcanoModel.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Cave guide
**iOS reference (at `034ccf35`):** `Packages/CaveGuideFeature/Sources/CaveGuideFeature/CaveAreasViews.swift:9-164` (`VolcanoView`: a list screen, placeholder "Search floors"; `VolcanoRows`: the Ginger Island banner, the Forge line, "Floors" with one row per floor or the empty state, "Dwarf shop" with a row per item that opens it, scrolled to on "Show Dwarf shop"; `VolcanoFloorRowView`; `VolcanoFloorChips`: Forge / Dwarf shop chips, resource icons, monster names), `:289-382` (`CaveAreaItemChips`; `CaveAreaRowView`: one element with a checkbox, value "Reached" / "Not reached", the toggle and a named action per chip; `CaveAreaToggleAction`); `CaveGuideFeature.swift:157-171` (`makeVolcano`: "Open Forge" pushes the Forge on the same stack). Tests ported: `Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/CaveAreasScreenTests.swift:344` `testAVolcanoFloorRowIsOneStopThatChecksAndNamesEveryChip`, `:406` `testEveryDrawnChipKindIsAButtonThatActs`, `:442` `testTheChipsIconsAndRowsAre44PointTargets`, `:470` `testTheRenderedVolcanoScreenComposesEveryPartAndItsControlsAct`, and the push half of `:179` `testTheFeatureChipsOpenTheForgeAndShowTheDwarfShop`.

## Scope

- `ui/caveguide/CaveAreaRow.kt` (new): the shared cave-area row (`StardewCheckbox` plus chips in a wrapping flow; one merged node with the row's label, state "Reached"/"Not reached" or "Done"/"Not done", the toggle as its click, one custom action per chip), the chip, icon and monster-name buttons, each at least 44 dp. Used by ASV-579 too.
- `ui/caveguide/VolcanoScreen.kt` (new): `StardewListScreen` over `VolcanoModel` with "Search floors" (`rememberSaveable`), the farm line, the banner, the Forge line, the floor rows (toggle through `launchEdit`, no go-back), the dwarf shop rows (open the item), a scroll to the shop section when the model's scroll target is set; `openForge` set from composition to push `CaveGuideRoutes.forge(tab)` (cleared on dispose); monster names push `MonstersRoutes.monster(tab, id)` when the id is in the table.
- `ui/caveguide/CaveGuideRoutes.kt` (chain #5): replace the `volcano(tab)` placeholder.

## Out of scope

- The Forge and secret-area screens (ASV-579); until then "Open Forge" lands on ASV-569's Forge placeholder.

**Files:** edited `…/ui/caveguide/CaveGuideRoutes.kt`, `test/…/ui/caveguide/{CaveGuideRoutesTest,CaveGuideScreenshotTest}.kt`; new `…/ui/caveguide/{CaveAreaRow,VolcanoScreen}.kt`, `test/…/ui/caveguide/VolcanoScreenTest.kt`; goldens `caveguide_volcano_{light,dark}.png`. About 470 lines.

## Acceptance criteria

- [ ] `VolcanoScreenTest.aVolcanoFloorRowIsOneStopThatChecksAndNamesEveryChip`: for floors 1, 5 and 10 the row is one node with the row's label and state "Not reached"; its click toggles once; its custom actions are the row's actions in order, each performing its action.
- [ ] `VolcanoScreenTest.everyDrawnChipKindIsAButtonThatActs`: each chip, resource icon and monster name, drawn apart from the row, is a clickable node with its label that performs its action (floor 1 with monsters open: 16 nodes, the last the monsters text).
- [ ] `VolcanoScreenTest.theChipsIconsAndRowsAre44dpTargets`.
- [ ] `VolcanoScreenTest.theRenderedVolcanoScreenComposesEveryPartAndItsControlsAct`: on a farm without Ginger Island: the placeholder "Search floors", the banner, the Forge line, ten floor rows, the shop; clicking floor 10 makes it "Reached" and the Forge line "Forge reached"; the "Bomb" shop row opens `(O)287`; a search with no match shows the no-matches row, whose click clears it.
- [ ] `CaveGuideRoutesTest.openForgePushesTheForgeAndShowDwarfShopPushesNothing`: "Open Forge" on floor 10 pushes `CaveGuideRoutes.forge(tab)`; "Show Dwarf shop" on floor 5 pushes nothing and brings the "Dwarf shop" section into view.
- [ ] Goldens `caveguide_volcano_light.png`, `caveguide_volcano_dark.png` (Ginger Island locked, floor 3 reached) committed.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 460 iOS lines: `CaveAreasViews.swift:9-164, 289-382` 250, the factory 15, five cases about 195. | Budget. |
| The shared row lives here (the first screen to use it); ASV-579 uses it and depends on this ticket. | One owner per file per stage. |
| iOS's "Mark done" custom action is the merged node's click on Android (a checkbox row's toggle), so the custom-action list holds the chips only. | Compose merges the checkbox's click into the row; TalkBack announces it as the row's action. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
