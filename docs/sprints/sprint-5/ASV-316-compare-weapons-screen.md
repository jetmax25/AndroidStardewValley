# ASV-316: Build Compare weapons

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-314, ASV-315 (`EquipmentRoutes.kt`), ASV-331 (the filter sheet redraws on a session filter) |

**Parity row:** `docs/parity/MATRIX.md` → Equipment (+ compare weapons)
**iOS reference (at `034ccf35`):** `Packages/EquipmentFeature/Sources/EquipmentFeature/EquipmentViews.swift:74-200` (`StardewListScreen` with the inline "Type" pill; prompt card below two picks; table card: column heads = picked names in pick order, per stat a label line then one cell per weapon, the best cell outlined **and** labelled "Best", never colour alone; plank "Weapons" with every weapon, a picked row's detail "Comparing"); `EquipmentViewModels.swift:128-266`; tests `EquipmentScreenTests.swift` (`testTheRenderedComparisonDrawsTheTableAndThePicker`).

## Scope

- `ui/equipment/CompareWeaponsScreen.kt`: bar "Compare weapons"; search "Search weapons"; Type pill (session filter; ASV-331's signal redraws the sheet, so no pill-key workaround); prompt or table; plank "Weapons" with every candidate (sprite, name, "Comparing" when picked); a tap picks or unpicks in place. Search, Type and picks are `rememberSaveable` (A13); nothing is written.
- `ui/equipment/WeaponComparisonTable.kt` (feature-local): the table card; a best cell has an outline and the word "Best"; each cell one accessibility node ("Damage, Galaxy Sword, 60–80, best").
- `ui/equipment/EquipmentRoutes.kt`: `equipment/compare` renders it.

## Out of scope

- Adaptive columns for the picker (S9; one column here).

## Acceptance criteria

- [x] `CompareWeaponsScreenTest` (`RoomTestDb`: the screen opens the database through the shell): the prompt shows with no picks; picking Galaxy Sword and Lava Katana draws two columns in pick order and marks "Best" on the higher damage; a fourth pick drops the first; Type = Slingshot narrows the list and the open sheet shows the new Type at once; Back to the root and return keeps nothing (session state ends with the screen, iOS) while a rotation keeps the picks; no `tracker_progress` row is written.
- [x] Goldens `compare_weapons_prompt_light`, `compare_weapons_table_{light,dark}` (three picks, one tie).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| **Amendment (a)** (orchestrator, binding): `equipment/CompareWeaponsModel.kt` is added to this ticket's Files. Its private `set()` calls `menu.refresh()` when the Type changes, so an open filter sheet shows the new Type at once. Tests: `CompareWeaponsModelTest.aTypeChange_refreshesTheMenu_andNothingElseDoes` (a pick, a search, an unchanged Type and a same-Type restore do not refresh), and the screen case `typeSlingshot_inTheOpenSheet_showsAtOnce_andNarrowsTheList`. With the `refresh()` line removed, both fail. | iOS `setType` calls `menu.refresh()` (`EquipmentViewModels.swift:246-249`). The Type is not a saved option, so nothing else redraws the sheet. |
| **Amendment (b)**: `CompareWeaponsTags.sessionSaver` (a `listSaver`) saves the picks in pick order, the Type as `WeaponKind.raw` (null for All) and the search. A raw value that names no kind restores as All. The screen holds the session in `rememberSaveable(stateSaver = …)` and restores it into a new model. Tests: `theSessionSaver_roundTripsPicksTypeAndSearch`, plus `aRecreation_keepsThePicksTheTypeAndTheSearch` (`StateRestorationTester` over the whole shell). | A13: screen-held state survives recreation. The raw value is the enum's stable form. |
| **Amendment (c)**: two A14 holder tests were added to `EquipmentScreenTest.kt`, modelled on Books'. (1) `aListRedrawn_afterItsGroupEntryIsDestroyed_neverReadsThatEntryAgain`: a `DestroyableOwner` stands in for the group entry, and it throws once destroyed; the list redraws on two ticks; the store is read once. (2) `openedFromTheRoot_thenTheGroupPopped_theHolderIsNotReadAgain`: the group is popped while the Weapons list is on top, the tab is reselected mid-fade, and an owned flag is written mid-fade; the test ends on the tab's root with the group gone. Both use the Weapons list, not the comparison. | The comparison writes nothing, so it has no write to redraw it mid-fade. The list reads the same group holder through the same `rememberEquipmentSource`. |
| **Amendment (d)**: before the absence checks, the Explore half of `anUnknownIdOrCollection_showsTheBarAlone` now waits until the page's own `EquipmentSourceHolder` (the current entry's; Explore has no group) has a non-null source. | Without the wait, "no page" could only mean "still loading", so the check proved nothing. |
| The candidate rows draw **no sprite** (name, summary subtitle, "Comparing" when picked, in-place accessory). The ticket's Scope says "sprite"; this follows iOS instead. | iOS `WeaponComparisonContent` passes no `image:` to `StardewRow` (`EquipmentViews.swift:120-123`). D1 makes iOS the target, and with no sprite there is no scaled art in the goldens. |
| A cell reads "Galaxy Sword, Damage 60–80, best", with state description "best" and the selected flag; a cell that is not best reads "Rusty Sword, Damage 2–5". The Scope's example used another word order; this follows iOS. | iOS `WeaponComparisonCell.label` and `accessibilityValue`, as asserted in `testTheRenderedComparisonDrawsTheTableAndThePicker`. |
| The Type is an inline pill row (`CompareWeaponsTags.PILLS = ["Type"]`). "Sort & filter" opens `StardewFilterSheet(menu)` with every section, so the sheet shows Type too. The button's count is 0, because the pill rows are excluded. | iOS `WeaponComparisonView.pills = [Type]`. Its host calls `menu.presentSheet`, which leaves out only the pill titles registered with the menu, and this SwiftUI screen registers none. So the iOS sheet shows Type, and the criterion "the open sheet shows the new Type" needs it. |
| The outline on a best cell is `StardewSpace.xxs` wide, in `progressFill`, with corner `StardewRadius.field`. The column heads are headings. The stat label line is hidden from TalkBack. | iOS `strokeBorder(StardewPalette.progressTint, lineWidth: xxs)`, where iOS `progressTint` is the `progressFill` role. iOS also marks the heads `.isHeader` and hides the label line from accessibility. |
| The search field reads the saved session, which takes each keystroke at once, and also calls `model.setSearch`. The model's state is collected back into the saved session. | A field fed only from a `StateFlow` lags a frame behind typing. The saved session is the single held copy. |
| The "no `tracker_progress` row" check runs as an `@After` on every `CompareWeaponsScreenTest` case (`allRows(farmId)` is empty). | The criterion then holds after every interaction the tests make, not only one. |
| Goldens: three picks, Galaxy Sword, Lava Katana and Dragontooth Cutlass. Galaxy Sword and Dragontooth Cutlass tie on crit. chance (2%), and all three tie on precision (0). Picks are tapped in the test, then the list scrolls to index 0. | This gives a tie and single bests in one shot. Tapping uses the real path, with no test-only parameter on the screen. |

## Close-out

Files:
- New: `…/ui/equipment/{CompareWeaponsScreen,WeaponComparisonTable}.kt`.
- Changed: `…/ui/equipment/EquipmentRoutes.kt` (`equipment/compare` renders `CompareWeaponsScreen`; the doc comments are updated) and `…/equipment/CompareWeaponsModel.kt` (amendment (a)).
- Tests, new: `test/…/ui/equipment/{CompareWeaponsScreenTest,CompareWeaponsScreenshotTest}.kt`.
- Tests, extended: `test/…/equipment/CompareWeaponsModelTest.kt` (a) and `test/…/ui/equipment/EquipmentScreenTest.kt` ((c) and (d)).
- Three goldens: `compare_weapons_prompt_light`, `compare_weapons_table_light` and `compare_weapons_table_dark`. None draws a sprite, so nothing is scaled.

`CompareWeaponsScreenTest` has 5 cases, run through the shell with `RoomTestDb`. After each case, an `@After` check finds no `tracker_progress` row.
1. With no picks the prompt shows. Picking Galaxy Sword then Lava Katana draws the table; the Damage cells sit left to right in pick order. "Galaxy Sword, Damage 60–80, best" reads state "best", and "Lava Katana, Damage 55–64" has none. Both rows say "Comparing". After Rusty Sword and Carving Knife, Galaxy Sword is dropped and the order is Lava, Rusty, Carving. A tap on a picked row unpicks it, and the route stays.
2. Choosing Slingshot in the open sheet marks Slingshot selected and All not selected at once. The list loses Galaxy Sword and Rusty Sword and shows Slingshot and Master Slingshot.
3. Going Back to the root and returning shows the prompt again, with no table and nothing marked "Comparing".
4. A recreation (`StateRestorationTester` over the shell) keeps the picks in order, the table and Type = Sword.
5. The saver round-trips the session.

The validate command passed locally: `BUILD SUCCESSFUL in 4m 15s`, then `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`, exit 0.
