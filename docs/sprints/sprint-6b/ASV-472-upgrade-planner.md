# ASV-472: Build the upgrade planner

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-471 (`BuildingsRoutes.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Buildings, tools, renovations
**iOS reference (at `034ccf35`):** `Packages/BuildingsFeature/Sources/BuildingsFeature/BuildingsViews.swift:134-173` (planner: "Targets" plank with each target's cost text and " · Done"; "Clint's Blacksmith" plank with one line per tool target; "Gold: Xg"; "Shopping list" plank; the empty text), `BuildingsViewModels.swift:210-280` (`UpgradePlannerViewModel`), `BuildingsFeature.swift:100-108` (`makePlanner`); tests `BuildingsScreenTests.swift:104` `testTheRenderedPlannerDrawsTargetsClintGoldAndMaterialsWhichOpenTheirItems`, `:134` `testAnEmptyPlannerSaysHowToAddATarget`.

## Scope

- `ui/buildings/UpgradePlannerScreen.kt` (new): bar "Upgrade planner" + farm line, over ASV-470's planner model; a target row pushes its upgrade page, a material row its item page, on the same tab; the Clint lines follow the farm's date; the empty text when there are no targets. Read-only screen (no writes).
- `ui/buildings/BuildingsRoutes.kt`: `buildings/planner` (S6a-ASV-400) renders this screen on every tab, sharing the Buildings group's source where it sits in the group.

## Out of scope

- Perfection (ASV-473). The switcher (ASV-481).

**Files:** new `ui/buildings/UpgradePlannerScreen.kt`, `ui/buildings/BuildingsRoutes.kt`; tests `test/…/ui/buildings/{UpgradePlannerScreenTest,BuildingsScreenshotTest}.kt`; goldens `upgrade_planner_light.png`, `upgrade_planner_empty_light.png`. About 300 lines.

## Acceptance criteria

- [ ] `UpgradePlannerScreenTest` (`RoomTestDb`): `theRenderedPlannerDrawsTargetsClintGoldAndMaterialsWhichOpenTheirItems` (Big Coop and Pickaxe Gold planned on Spring 27: the Clint line, the gold total, Wood in the shopping list opens Wood's item route); `anEmptyPlannerSaysHowToAddATarget`; `planningOnThePageShowsHereAfterBack` (tick "In upgrade plan" on a page, Back to the list, open the planner: the target is listed, the list row shows "Planned").
- [ ] Goldens above, exact on Linux.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
