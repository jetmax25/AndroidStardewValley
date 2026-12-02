# ASV-314: Port the weapon comparison and the Compare weapons model

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-312 |

**Parity row:** `docs/parity/MATRIX.md` → Equipment (+ compare weapons)
**iOS reference (at `034ccf35`):** `Packages/EquipmentFeature/Sources/EquipmentFeature/WeaponComparison.swift:8-86` (stats Damage, Speed, Crit. chance, Crit. power, Defense, Precision; damage = mean of min and max, nil for a slingshot; precision may be nil; higher is better for every stat; ties return every tied weapon; a weapon with no value takes no part; fewer than two valued weapons → no best; texts "60–80" or one number when equal, signed speed and defense, "2.5%", "—"); `EquipmentViewModels.swift:128-153` (session state only; prompt "Pick two or three weapons to compare them side by side."; placeholder "Search weapons"), 217-266 (candidates by `order`, filtered by Type All / Sword / Dagger / Club / Slingshot and search, never gated by farm; a picked row's detail "Comparing"; a tap picks or unpicks in place; a 4th pick drops the oldest, max 3; empty state: clear search, else reset Type); tests `WeaponComparisonTests.swift`, `EquipmentViewModelTests.swift` (comparison cases).

## Scope

Under `…/equipment/`:

- `WeaponComparison.kt`: the stat rules and cell texts above.
- `CompareWeaponsModel.kt`: picks (ordered, max 3, oldest dropped), Type filter and search as session state (restorable by the screen through `rememberSaveable`, as Crafting's filters), candidates, the table (column heads in pick order; per stat a label then one cell per weapon, `isBest`), the prompt below two picks, the empty state. Writes nothing.

## Out of scope

- The screen (ASV-316). Owned flags (the comparison never reads or writes them).

## Acceptance criteria

- [x] `WeaponComparisonTest`: ports all six `WeaponComparisonTests` cases by name.
- [x] `CompareWeaponsModelTest`: ports `testTheComparisonOffersAnIslandOnlyWeaponOnAFreshFarm`, `testThePicksMakeTheTableAndTheBestDamageCellIsHighlighted`, `testTheTypeFilterNarrowsTheCandidates`, `testComparisonPicksAndFiltersWriteNothing` (no `tracker_progress` row after picks and filters).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| `EquipmentCatalog.damageText` is deleted. `summary` calls `WeaponComparison.text(DAMAGE, …)`. Round 1 had kept it as a delegate while #166 called it; after #166 merged and the page model was reconciled, nothing calls it. | ASV-312 review amendment: one copy of the stat texts. Orchestrator's round-1 addendum allowed deleting it once it had no callers. |
| Reconciled the duplicates from ASV-313 (merged as #166), outside this ticket's Files on the orchestrator's instruction. `EquipmentPageModel.facts` builds the six weapon stat lines from `WeaponComparison.Stat.entries` (`"${stat.title}: ${WeaponComparison.text(stat, weapon)}"`), and Knockback uses `WeaponComparison.signed`. Its local `MISSING`, `signed` and `percent` are deleted. `EquipmentRootModel.COMPARE_TITLE` and `COMPARE_KEY` are deleted, and the root row uses `CompareWeaponsModel.TITLE` / `KEY`. `EquipmentModelsTest` (`:205-206`, `:404`) now points at `WeaponComparison` and `CompareWeaponsModel`. | Review round 1 addendum: one copy of each stat text and of the comparison's title and key. The page's lines are unchanged. |
| `CompareWeaponsModel(catalog: EquipmentCatalog)` takes the loaded catalog, holds no store and no scope; state is a `MutableStateFlow` rebuilt synchronously on each change (as `ScheduleScreenModel`). | The comparison writes nothing (R21) and reads no farm; the screen (ASV-316) builds it once the catalog has loaded. |
| Session state is one `CompareWeaponsSession(picks, type, search)`, read through `session` and put back through `restore` (unknown ids dropped, last 3 kept). | One value for the screen's `rememberSaveable` saver, as Crafting's `CraftingFilters`. |
| The Type filter is a `ListDisplayOptionsMenu.sessionOnly` menu with one section ("Type": All, Sword, Dagger, Club, Slingshot). | iOS uses the menu as a choice model only (`unsavedMenuID`); `sessionOnly` is the Android form that writes nothing (Schedule). |
| `CompareCandidate.detail` is "Comparing" when picked, else null; `CompareWeaponsState.prompt` is the prompt while the table is empty. | iOS's view decides both (`EquipmentViews.swift:107, 117`); moving them into the model lets ASV-316 draw without logic and tests can pin them. |
| Model tests run on the bundled 62 weapons, not iOS's 5-weapon fixture: Dagger → 16 candidates (carving-knife among them), All → 62, "galaxy" → sword, dagger, hammer. Picks and cell texts are iOS's. | As ASV-312's `EquipmentCatalogTest`; tests never read the iOS repo. |
| Added `EquipmentRowsTest.aWeaponOfAnUnknownTypeOrARingWithAnUnknownStatIsDropped` (`EquipmentRows.kt` weapon `type`, ring `stat`/`unit` drop rules). | Optional item from the ASV-312 review, cheap. |

## Close-out

Files: `…/equipment/WeaponComparison.kt` (new, 86 lines), `…/equipment/CompareWeaponsModel.kt` (new, 192), `…/equipment/EquipmentCatalog.kt` (`damageText` deleted, `summary` calls `WeaponComparison`), `…/equipment/{EquipmentPageModel,EquipmentRootModel}.kt` and `test/…/equipment/EquipmentModelsTest.kt` (reconciled with ASV-313, see Decisions); tests `test/…/equipment/WeaponComparisonTest.kt` (6, iOS names), `CompareWeaponsModelTest.kt` (4 iOS names + `theFrozenStringsAreTheIosOnes`, `theSessionRestoresPicksTypeAndSearch`), `EquipmentRowsTest.kt` (+1 drop-rule case).

- `WeaponComparisonTest`: the six iOS cases by name, plus equal min/max ("25") and a whole percent ("2%").
- `CompareWeaponsModelTest.testComparisonPicksAndFiltersWriteNothing`: after picks, every Type choice, `menu.reload()` and a search, `tracker_progress.allRows(farm)` is empty, no owned id, the menu `isSessionOnly`, no preference written.
- Validate command green (see the PR for the result lines).
- Follow-up for ASV-316: restore `CompareWeaponsSession` with a `rememberSaveable` saver (`WeaponKind.raw` for the type).
