# ASV-578: Build the Volcano Dungeon screen

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | S7a-ASV-500 (`ui/caveguide/CaveGuideRoutes.kt`), ASV-574 (`ui/caveguide/CaveGuideRoutes.kt`, chain #4), ASV-576 (`caveguide/VolcanoModel.kt`) |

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

- [x] `VolcanoScreenTest.aVolcanoFloorRowIsOneStopThatChecksAndNamesEveryChip`: for floors 1, 5 and 10 the row is one node with the row's label and state "Not reached"; its click toggles once; its custom actions are the row's actions in order, each performing its action. Evidence: `VolcanoScreenTest` passes (one node with no children, label, state, selected, one toggle, the actions in order); mutations 7, 8, 16 fail it.
- [x] `VolcanoScreenTest.everyDrawnChipKindIsAButtonThatActs`: each chip, resource icon and monster name, drawn apart from the row, is a clickable node with its label that performs its action (floor 1 with monsters open: 23 nodes, 15 icons and 8 names; the plain model, with no `showMonster`: 16 nodes, the last the monsters text). Evidence: `VolcanoScreenTest` passes (23 and 16 nodes asserted).
- [x] `VolcanoScreenTest.theChipsIconsAndRowsAre44dpTargets`. Evidence: passes; mutation 9 (22 dp targets) fails it.
- [x] `VolcanoScreenTest.theRenderedVolcanoScreenComposesEveryPartAndItsControlsAct`: on a farm without Ginger Island: the placeholder "Search floors", the banner, the Forge line, ten floor rows, the shop; clicking floor 10 makes it "Reached" and the Forge line "Forge reached"; the "Bomb" shop row opens `(O)287`; a search with no match shows the no-matches row, whose click clears it. Evidence: passes; mutation 14 (no banner) fails it.
- [x] `CaveGuideRoutesTest.openForgePushesTheForgeAndShowDwarfShopPushesNothing`: "Open Forge" on floor 10 pushes `CaveGuideRoutes.forge(tab)`; "Show Dwarf shop" on floor 5 pushes nothing. The scroll that brings the "Dwarf shop" section into view is pinned by `VolcanoScreenTest.showDwarfShopScrollsToTheShopOnceAndPushesNothing`. Evidence: `CaveGuideRoutesTest` passes on Explore and Villagers; mutation 12 fails it; the scroll is pinned by `VolcanoScreenTest.showDwarfShopScrollsToTheShopOnceAndPushesNothing` (mutations 3, 10, 15 fail it/its index test).
- [x] Goldens `caveguide_volcano_light.png`, `caveguide_volcano_dark.png` (Ginger Island locked, floor 3 reached) committed. Evidence: `app/src/test/screenshots/caveguide_volcano_{light,dark}.png`, `verifyRoborazziDebug` green locally and in CI.
- [x] Validate command green (`.claude/sprint-config.json`). Evidence: `assembleDebug lintDebug performanceTest`, `testDebugUnitTest verifyRoborazziDebug` and the 4 Python checks green; CI `build` green at the head.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 460 iOS lines: `CaveAreasViews.swift:9-164, 289-382` 250, the factory 15, five cases about 195. | Budget. |
| The shared row lives here (the first screen to use it); ASV-579 uses it and depends on this ticket. | One owner per file per stage. |
| iOS's "Mark done" custom action is the merged node's click on Android (a checkbox row's toggle), so the custom-action list holds the chips only. | Compose merges the checkbox's click into the row; TalkBack announces it as the row's action. |
| The list is a hand-drawn `LazyColumn` over `StardewListScrollState` plus `StardewListHeader` (the layout of `StardewListScreen`, as `FloorBrowserScreen` does), not one `StardewListScreen` call. | The scroll to the "Dwarf shop" plank needs the list's `LazyListState`, which `StardewListScreen` keeps private; editing `StardewList.kt` is outside this ticket's Files (A19). The header is item 0, so `restoreWhenRowsArrive` and the saved scroll behave as in `StardewListScreen`. |
| The 16-node count of the "every drawn chip kind" AC is the case WITHOUT `showMonster` (15 icons + the monsters text, last node the text), as iOS asserts (`CaveAreasScreenTests.swift:433-438`, `plain` model); with monsters opening floor 1 has 23 nodes (15 icons, 8 names; iOS `actions.count`). Both are asserted. | The AC's words "with monsters open: 16 nodes, the last the monsters text" contradict themselves; D1 reads iOS literally. |
| The floor box is a check-off, not an edit: the write site's comment says so (LANES rule 17) and a test asserts the `volcano-<n>` completion flag written. | iOS `CaveGuideWiringTests.swift:98` `testVolcanoAndSecretAreaBoxesAreCheckOffsAndForgePillsAreNot`; the model's `toggle` KDoc says the same. A search and the menu write nothing to the tracker. |
| Banner and Forge line are `StardewCenteredRow`s (iOS `StardewRow(form: .centered)`), in one list item; the shop rows are `StardewRow` with `sprite` = `ItemSprite.of(items, id, row.title)` and the default opening arrow, no `detail:`/`value:`. | iOS `VolcanoRows`. |
| Not ported: `StardewAdaptiveColumns` (the iPad's multi-column rows) and the trailing `bubbleClearance` spacer (the assistant bubble). | Neither exists on Android yet (no other Cave Guide screen draws them); tablet layout and the assistant are sprint 9 (D5). |
| Not ported: iOS Voice Control input labels and "Mark done" / "Mark not done" as named actions. | No Android API for the first; the second is the row's click (see above). |
| A row's touch target is its box, chips, icons and monster names; a touch on the row's own text does nothing. | As iOS: only `StardewCheckboxView` takes a touch; the row's activation is a VoiceOver action. |
| The floor chips and the rows' parts carry Android-only test tags (`VolcanoTags.chip/icon/monster/monstersText`, `CaveAreaTags.box`). | iOS's chips carry no identifiers; the 44 dp test measures the tagged clickable's own bounds. |
| `CaveAreaRow` takes optional `isChecked`/`stateText`/`onToggle` (null for the Forge's rows) and `CaveAreaItemChips` ships here with it, tested apart ([theItemChipsAreButtonsThatOpenTheirItem]). | ASV-579's Forge and secret-area rows reuse both. |

## Close-out

- `assembleDebug lintDebug performanceTest`: BUILD SUCCESSFUL. `testDebugUnitTest verifyRoborazziDebug`: EXIT 0 (goldens recorded on this Mac with `recordRoborazziDebug --tests '*CaveGuideScreenshotTest.volcano*'`; Linux CI verifies). The 4 Python checks (`check_reference_data.py`, `check_item_images.py`, `sync_ios_content.py --check`, `build_v4_id_map.py --check`): all ok.
- Tests added: `VolcanoScreenTest` (22 cases: the four ported iOS cases, the shared item chips, the boxes' write, whitespace search, header-only loading with an unloaded model, tables-null, farm line, no Report button, the dwarf-shop scroll consumed once, the shop plank index, saved search / sheet / scroll, `menu.reload()` on resume, openers and `openForge` cleared on leaving, an unknown monster, a farm switch); `CaveGuideRoutesTest` (+3: `openForgePushesTheForgeAndShowDwarfShopPushesNothing`, icon and monster name on both tabs, Back keeps the scroll); `CaveGuideScreenshotTest` (+2 goldens).
- Goldens: `caveguide_volcano_{light,dark}.png` (Ginger Island locked, floor 3 reached).
- Left: ASV-579 (Forge, secret areas) replaces the two remaining `soon(...)` routes; "Open Forge" lands on the Coming soon placeholder until then.
- CI history: the first run failed on two unrelated flakes (`CoopPlayersTest.testAddingTheViewedPlayerHereIsReadAtOnce`; `FloorBrowserAndTreasureScreenTest.aRestoredFloorBrowserKeepsItsOpenFloorsAndScroll...:357`). The rerun failed on this PR's own `CaveGuideRoutesTest.aVolcanoIconAndMonsterNameOpenTheirPagesOnTheSameTab`: the list is header-only after `back()` until the model reloads, so `performScrollToNode` found no row; fixed by a scroll retry (that keeps the last failure in its message). CI is green after it.
- Review fixes (tests and docs only): the routes test no longer claims to pin the scroll (`VolcanoScreenTest.showDwarfShopScrollsToTheShopOnceAndPushesNothing` does, and now also asserts the plank is on screen and floor 10 is not; mutation 15, plank index + 1, fails it); the one-stop test asserts the row node has no children (mutation 16 fails it); the farm-switch test uses the retrying scroll.
- Carries: (N6) `CaveAreaTags.itemChip` is unused until ASV-579 uses it (removing it edits `app/src/main`); (N5) the goldens end at Floor 6, so the "Dwarf shop" plank is not pinned visually; (N7) the hand-drawn list is duplicated in `FloorBrowserScreen.kt` and `VolcanoScreen.kt`: BACKLOG candidate, an optional scroll-state parameter on `StardewListScreen`.
