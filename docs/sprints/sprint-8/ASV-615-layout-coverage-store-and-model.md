# ASV-615: Port farm layout coverage, its stored grid and the layout model

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Crop / layout planner

**iOS reference (at `034ccf35`):**
- `Packages/FarmPlannerFeature/Sources/FarmPlannerFeature/FarmCoverage.swift` (137 lines): types 4-78, `coverage` 85-113, `crops` 115, `cropTiles` 123-137.
- `.../FarmLayoutViewModel.swift` (192 lines): `reload` 71, `tap` 86, `remove` 97, `resize` 110-126, item rows 128-170, `name` 171, `mark` 183; `Resources/Localizable.xcstrings` (plurals).
- `Packages/FarmStorage/Sources/FarmStorage/CropGrid.swift` (78 lines); `AppShellCropPlanner.swift:49-64`.
- Tests: `FarmCoverageTests.swift`, `PlannerScreenModelTests.swift` (`FarmLayoutViewModelTests`), `Packages/FarmStorage/Tests/FarmStorageTests/CropGridStoreTests.swift`, `CropPlannerScreenWiringTests` (`testTheLayoutIsStoredPerFarmInTheCropGridDomain`, `testAStoredToolThisBuildDoesNotKnowIsDropped`).

## Scope

In `…/planner/`:

- **Coverage.** `GridPoint(x, y)`, (0,0) top left. A tool never covers its own tile: Sprinkler 4 orthogonal; Quality 8 around; Iridium 24 (5×5); Scarecrow dx²+dy² < 81 (248 tiles); Deluxe Scarecrow < 289 (888); clipped to the grid. Crop tiles = union of coverage minus occupied tiles (∩ tillable when given).
- **`CropGridStore`**, iOS bytes: domain `cropGrid` (already shared), one text under entity id `layout`: sorted-keys JSON `{"height":h,"items":[{"kind":k,"x":x,"y":y}],"width":w}`; `kind` is `sprinkler`, `qualitySprinkler`, `iridiumSprinkler`, `scarecrow`, `deluxeScarecrow`. Missing or undecodable reads as empty and is not rewritten until an edit. Unknown kinds are dropped by the model. Clear layout saves an empty `items` list.
- **`FarmLayoutModel`** (A14 holder): farm flow, `isPro`, `onShowPaywall`, store. Sides 5…30, default 15×15; selected tool `iridiumSprinkler`, not persisted. Load clamps, drops outside placements, keeps the first of duplicates, writes nothing. Tap inside the grid: occupied removes, empty places the chosen tool. Shrink drops outside placements. Every edit recounts and saves, in edit order (one writer; a later edit is never overwritten by an earlier one). Rows in reading order (y, then x). No undo, no drag (iOS has neither). Recount off the main thread when needed; a stale result is dropped.
- **Texts, exact:** "Farm layout", "Place", "Width", "Height", "Clear layout", "Remove", "Layout grid", "Tap a tile to place the tool; tap a placed tool to remove it.", "Making the grid smaller removes what is outside it.", "Nothing placed yet.", "15 by 15"; "{n} tiles watered, {m} protected" ("1 tile watered, …"); rows "{Name}, waters {n} tiles" / "protects {n} tiles" (singular "1 tile"), subtitle "Column {x+1}, row {y+1}"; names Sprinkler, Quality Sprinkler, Iridium Sprinkler, Scarecrow, Deluxe Scarecrow.

## Out of scope

- Screen and grid drawing (ASV-617). Importing a layout from a save (iOS does not).

**Files:** new `…/planner/{FarmCoverage,CropGridStore,FarmLayoutModel,LayoutText}.kt`, tests `app/src/test/java/com/pickledgames/stardewvalleyguide/planner/{FarmCoverageTest,CropGridStoreTest,FarmLayoutModelTest,FarmCoveragePerformanceTest}.kt`. No existing file edited.

## Acceptance criteria

- [ ] `FarmCoverageTest` ports all 7 iOS cases with their counts and boundary points (fails if a radius is off by one).
- [ ] `FarmLayoutModelTest` ports the 8 `FarmLayoutViewModelTests` (24 watered for one iridium sprinkler; place/remove; shrink and clamp; every edit saved and reloaded; empty 15×15; "Scarecrow, protects 248 tiles"; "24 tiles watered, 248 protected"; distinct marks; live unlock) plus `rapidTapsEndWithTheLastLayoutStored`.
- [ ] `CropGridStoreTest` ports the iOS store cases, pins the exact stored bytes, is per farm, and drops an unknown tool.
- [ ] `FarmCoveragePerformanceTest`: coverage of a 30×30 grid holding 900 Deluxe Scarecrows, and one tap recount, within a budget set from the measured time (run by `performanceTest`; iOS reference 256 ms).
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Coverage may use a `BooleanArray` instead of a set of points. | Same result, meets the 30×30 budget. |
| No lock for `cropGrid`. | One whole-value text, one writer (the model). |

## Close-out

(Implementer fills: commit, test counts, deviations, follow-ups added to BACKLOG.)
