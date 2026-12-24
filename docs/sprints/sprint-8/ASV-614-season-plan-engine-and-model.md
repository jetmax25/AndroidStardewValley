# ASV-614: Port the season planner engine, its screen model and Commit to farm

| Status | Layer | Depends on |
|--------|-------|------------|
| done (#385) | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Crop / layout planner

**iOS reference (at `034ccf35`):**
- `Packages/FarmPlannerFeature/Sources/FarmPlannerFeature/CropPlanner.swift` (213 lines): types 6-104, `seasonalCrops` 129, `lastSafePlantingDay` 145, `evaluate` 152-201, `drafts` 203-213. `PlantingDraft.swift`.
- `.../SeasonPlanViewModel.swift` (292 lines): whole file; `setSeason` 146, `addDraft` 157, `remove` 165, `commit` 173, rows 248-292.
- `.../FarmPlannerFeature.swift:75-98` (`PlanText`); `.../Resources/Localizable.xcstrings` (plurals).
- `Packages/AppShell/Sources/AppShell/AppShellCropPlanner.swift:17-47` (tables, `commitPlan`).
- Tests: `CropPlannerTests.swift`, `ReplantTerminationTests.swift`, `PlannerScreenModelTests.swift` (`SeasonPlanViewModelTests`), `Packages/AppShell/Tests/AppShellTests/CropPlanCommitTests.swift`.

## Scope

In `…/planner/`, over the ported `farmcalc/` (`HarvestPlanner`, `ProfitCalculator`, `FarmCalcCatalog`, `GrowthCalculator`); port no calculator twice.

- **Engine.** `PlantingLine(cropItemId, count, plantDay, fertilizerId?, replant)`, `SeasonPlan(season, year, lines)`, `PlanOptions(quality, agriculturist=false, tiller=false)`. Seasonal crops: not `(O)90` Cactus Fruit or `(O)815` Tea Leaves and at least one consecutive season. Evaluate, first match: unknown crop; invalid (day outside 1…28, count < 1, year < 1); out of season; after last safe day (no day or later). Else `replantedHarvests` or `harvests` (outdoor, never paddy); unit value = raw price at the quality (`ProfitCalculator.unitValue`, no artisan); seed = (seedCost or 0) × count × plantings; revenue = harvests × count × items per harvest × (value or 0); flag no price; profit = revenue − seed. `drafts`: one `(cropItemId, plantedOn, fertilizerId, agriculturist, quantity)` per planting of each line that has harvests.
- **Commit.** Each draft → `crops/PlantingsStore.add` with `Planting(newId, cropItemId, plantedOn, modifiers(fertilizerId, agriculturist, paddyNearWater=false), location "outdoor", quantity)`. Never a check-off.
- **`SeasonPlanModel`** (A14 holder): farm flow, `isPro`, `onShowPaywall`, guide tables, commit. The plan is visit-only, never persisted (survives rotation in the holder). Season defaults to the farm's; an earlier season than today's is next year; changing season clears lines and draft. Crop menu = seasonal crops by name; draft default Parsnip else first; count 1 (1…999); day = today if current season and year else 1; no fertilizer; no replant. Add clamps and does not reset the draft. Commit writes only lines not yet committed, once; removing a committed line lowers the mark; a quality change never re-enables commit. Totals = sum of the rounded row values.
- **Texts, exact:** "Season plan", "Season", "Sell quality" (Base, Silver, Gold, Iridium), "Crop", "How many", "Plant day", "Fertilizer", "None", "Re-plant" ("No" / "After each harvest"), "Add planting", "Cancel", "Re-planting buys seed again for each planting.", "Add to plan", "Commit to farm", "Remove", "No plantings yet: tap Add planting.", "No crops to plant in this season.", "Season total: {g} profit", "Seed {g} · sales {g}", "Includes harvests after {Season}: {crop} until {date}, ….", "Added 1 planting to My plantings." / "Added {n} plantings to My plantings.". Row title "10 Parsnip"; subtitle joined " · ": "Planted Spring 1", then "too late to harvest: plant by Spring {d}" / "too late to harvest this season" / "does not grow in {Season}" / "cannot be planned", or ["re-planted 1 time"/"re-planted {n} times"], "1 harvest: X" / "{n} harvests: X to Y" / "no harvest", "seed {g}", ["no sell price"]; "profit {g}" when there are harvests. Gold "1,200g", "-50g"; date "Spring 5", plus ", Year N" when the year differs.

## Out of scope

- Screens (ASV-616); coverage and layout (ASV-615).

**Files:** new `…/planner/{CropPlanner,SeasonPlanModel,PlanText}.kt`, tests `app/src/test/java/com/pickledgames/stardewvalleyguide/planner/{CropPlannerTest,ReplantTerminationTest,SeasonPlanModelTest,CropPlanCommitTest}.kt`. No existing file edited.

## Acceptance criteria

- [x] `CropPlannerTest` ports all 13 cases of `CropPlannerTests.swift` with the same numbers (10 parsnips on Spring 1: seed 200, revenue 350, profit 150 — fails if the engine is wrong; quality prices 350/430/520/700; 7 drafts).
- [x] `ReplantTerminationTest` ports both cases (Fiber replant; every crop × replant option ends, ≤ `HarvestPlanner.MAX_REPLANTINGS`, sorted, unique).
- [x] `SeasonPlanModelTest` ports all 12 `SeasonPlanViewModelTests` (including "Includes harvests after Summer: Corn until Fall 27.").
- [x] `CropPlanCommitTest` ports `CropPlanCommitTests` (plantings returned by `PlantingsStore`; one per planting day; not a check-off; reaches Today's crops ready).
- [x] Validate command green (`.claude/sprint-config.json`): CI run 51384368702 passed on `e202d957`, the head merged as #385 (ticked at the sprint close).

## Decisions taken by agents

| Decision | Why |
|---|---|
| `PlanText` formats gold with the US grouping while English only. | D9: other languages are S9. |
| `SeasonPlanModel` takes `isPro: StateFlow<Boolean>` and a `commitDrafts(farmId, drafts)` function; `CropPlanner.commitDrafts` writes through `PlantingsStore`. | ASV-600 (the Pro flow) is not a dependency; ASV-616 wires both. |
| A different farm starts a new plan; a new day on the same farm keeps the plan and its season's year, and serves the next season change. | A plan made for one farm must not be committed to another; iOS reads the date when the screen is built. |
| `commit()` marks the lines committed before it writes and reports "Added …" after the write. | The store write is suspending (iOS's is synchronous), so a second tap must not write twice. |

## Close-out

- Commit: see the PR for ASV-614.
- Tests: `CropPlannerTest` 13, `ReplantTerminationTest` 2, `SeasonPlanModelTest` 14 (iOS's 12, plus a write under way and a farm switch), `CropPlanCommitTest` 6 (iOS's 5, plus the model's commit into the store).
- Proven to fail: with re-planting ignored, commits written to the greenhouse and the committed mark not set, 11 of the 35 failed, in all four classes (restored after).
- Run locally: the four planner classes, `assembleDebug`, `lintDebug`, the four Python checks. The full validate command was not run locally (the machine is shared and loaded); CI runs it.
- Deviations: none. Follow-ups: none for BACKLOG.
- For ASV-616: hold the model in a `ViewModel` holder (A14), run `commit()` through `launchEdit` (A13), gate the screen on `state.isPro`.
