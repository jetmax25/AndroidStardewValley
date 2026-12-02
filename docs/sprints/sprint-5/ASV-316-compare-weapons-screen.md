# ASV-316: Build Compare weapons

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-314, ASV-315 (`EquipmentRoutes.kt`), ASV-331 (the filter sheet redraws on a session filter) |

**Parity row:** `docs/parity/MATRIX.md` → Equipment (+ compare weapons)
**iOS reference (at `034ccf35`):** `Packages/EquipmentFeature/Sources/EquipmentFeature/EquipmentViews.swift:74-200` (`StardewListScreen` with the inline "Type" pill; prompt card below two picks; table card: column heads = picked names in pick order, per stat a label line then one cell per weapon, the best cell outlined **and** labelled "Best", never colour alone; plank "Weapons" with every weapon, a picked row's detail "Comparing"); `EquipmentViewModels.swift:128-266`; tests `EquipmentScreenTests.swift` (`testTheRenderedComparisonDrawsTheTableAndThePicker`).

## Scope

- `ui/equipment/CompareWeaponsScreen.kt`: bar "Compare weapons"; search "Search weapons"; Type pill (session filter; ASV-331's signal redraws the sheet, so no pill-key workaround); prompt or table; plank "Weapons" with every candidate (sprite, name, "Comparing" when picked); a tap picks or unpicks in place. Search, Type and picks are `rememberSaveable` (A13); nothing is written.
- `ui/equipment/WeaponComparisonTable.kt` (feature-local): the table card; a best cell has an outline and the word "Best"; each cell one accessibility node ("Damage, Galaxy Sword, 60–80, best").
- `ui/equipment/EquipmentRoutes.kt`: `equipment/compare` renders it.

## Out of scope

- Adaptive columns for the picker (S9; one column here).

## Acceptance criteria

- [ ] `CompareWeaponsScreenTest` (`RoomTestDb`: the screen opens the database through the shell): the prompt shows with no picks; picking Galaxy Sword and Lava Katana draws two columns in pick order and marks "Best" on the higher damage; a fourth pick drops the first; Type = Slingshot narrows the list and the open sheet shows the new Type at once; Back to the root and return keeps nothing (session state ends with the screen, iOS) while a rotation keeps the picks; no `tracker_progress` row is written.
- [ ] Goldens `compare_weapons_prompt_light`, `compare_weapons_table_{light,dark}` (three picks, one tie).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/ui/equipment/{CompareWeaponsScreen,WeaponComparisonTable}.kt` (new), `…/ui/equipment/EquipmentRoutes.kt`; tests `test/…/ui/equipment/{CompareWeaponsScreenTest,CompareWeaponsScreenshotTest}.kt`, goldens. About 450 lines.
