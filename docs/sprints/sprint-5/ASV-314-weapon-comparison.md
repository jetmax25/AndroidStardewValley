# ASV-314: Port the weapon comparison and the Compare weapons model

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-312 |

**Parity row:** `docs/parity/MATRIX.md` → Equipment (+ compare weapons)
**iOS reference (at `034ccf35`):** `Packages/EquipmentFeature/Sources/EquipmentFeature/WeaponComparison.swift:8-86` (stats Damage, Speed, Crit. chance, Crit. power, Defense, Precision; damage = mean of min and max, nil for a slingshot; precision may be nil; higher is better for every stat; ties return every tied weapon; a weapon with no value takes no part; fewer than two valued weapons → no best; texts "60–80" or one number when equal, signed speed and defense, "2.5%", "—"); `EquipmentViewModels.swift:128-153` (session state only; prompt "Pick two or three weapons to compare them side by side."; placeholder "Search weapons"), 217-266 (candidates by `order`, filtered by Type All / Sword / Dagger / Club / Slingshot and search, never gated by farm; a picked row's detail "Comparing"; a tap picks or unpicks in place; a 4th pick drops the oldest, max 3; empty state: clear search, else reset Type); tests `WeaponComparisonTests.swift`, `EquipmentViewModelTests.swift` (comparison cases).

## Scope

Under `…/equipment/`:

- `WeaponComparison.kt`: the stat rules and cell texts above.
- `CompareWeaponsModel.kt`: picks (ordered, max 3, oldest dropped), Type filter and search as session state (restorable by the screen through `rememberSaveable`, as Crafting's filters), candidates, the table (column heads in pick order; per stat a label then one cell per weapon, `isBest`), the prompt below two picks, the empty state. Writes nothing.

## Out of scope

- The screen (ASV-316). Owned flags (the comparison never reads or writes them).

## Acceptance criteria

- [ ] `WeaponComparisonTest`: ports all six `WeaponComparisonTests` cases by name.
- [ ] `CompareWeaponsModelTest`: ports `testTheComparisonOffersAnIslandOnlyWeaponOnAFreshFarm`, `testThePicksMakeTheTableAndTheBestDamageCellIsHighlighted`, `testTheTypeFilterNarrowsTheCandidates`, `testComparisonPicksAndFiltersWriteNothing` (no `tracker_progress` row after picks and filters).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/equipment/{WeaponComparison,CompareWeaponsModel}.kt` (new); tests under `test/…/equipment/`. About 350 lines.
