# ASV-318: Port the Perfection calculator: category counts, summary, overall and other checklists

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-301, ASV-305, ASV-309, ASV-317 |

**Parity row:** `docs/parity/MATRIX.md` → Perfection calculator
**iOS reference (at `034ccf35`):** `Packages/PerfectionFeature/Sources/PerfectionFeature/PerfectionProgress.swift:18-47` (`PerfectionCategory`; Stardrops, Monster Slayer and Golden Clock all-or-nothing; Obelisks per unit), 65-69 and 79-124 (summary; a nil count is "Unavailable" and leaves the overall; overall = Σ weight × scored fraction / Σ tracked weight, floored with 1e-9), 192-246 (calculator; "Other Checklists": Community Center Bundles over the farm's bundle set, `communityCenterService.rooms()` at 232, remixed on a remixed farm; Museum Donations; Lost Books); `PerfectionFeature.swift:131-134, 163-196` (count per kind; Obelisks and Gold Clock from the `building` flags, 171-175, 181-182); `Packages/AppShell/Sources/AppShell/PerfectionCounts.swift:20-57` (farmer level over `skillLevel`, Monster Slayer = goals with kills ≥ target, crafting, walnuts, buildings 49-52); tests `PerfectionCalculatorTests.swift`, `PerfectionProgressTests.swift`, `PerfectionCategoryCountsTests.swift`, `PerfectionOverallPercentTests.swift`.

## Scope

Under `…/perfection/`:

- `PerfectionCalculator.kt`: per category kind a count: produce shipped, Great Friends, stardrops (ASV-317's trackers), cooking, crafting, fish (ASV-309); farmer level from ASV-305's `SkillsProgress.farmerLevel` over 25; Monster Slayer from ASV-301's `EradicationProgress` (kills ≥ `killTarget`, **not** claimed); **Obelisks, Golden Clock and Golden Walnuts return null** (no Android `building` / `walnuts` writer before S6/S7; README "Deferred": a deferral, not parity). Summary (rows in `inGameOrder`, "c / t · p%" or "Unavailable", "W% of Perfection"), overall percent or null, "X of 11 categories tracked in this app", Other Checklists: Community Center bundles over the farm's own bundle set through S4's `checklists/communitycenter/CommunityCenterRooms.kt` (remixed bundles on a remixed farm, not `ccStandard` alone), museum donations (ASV-309), Lost Books (`secretnotes/LostBooks.kt`).
- `PerfectionSource.kt`: the one source of the Perfection screen group (A14; ASV-320's holder keeps it): recomputes when any read domain changes for the current farm, and exposes ASV-317's trackers (stardrop and shipped toggles, under one `Mutex` with a read inside it, a test failing without it) so ASV-319's list models write through it.

## Out of scope

- The next best step (ASV-353). Screens (ASV-320, 321). Co-op `highest` (S6). Widget / milestones / Goal Planner consumers (S8).
- The cases ASV-317 already ports (the stardrop, flag and gate cases): not repeated here.

## Acceptance criteria

- [ ] `PerfectionCalculatorTest`: ports by name the `PerfectionCalculatorTests`, `PerfectionProgressTests`, `PerfectionCategoryCountsTests` and `PerfectionOverallPercentTests` cases that ASV-317 did not port and that need no building or walnut writer (ids and order from the table; 7/7 stardrops add 10; 11/12 monsters add 0; total 0 → Unavailable; overall is the weighted average of tracked categories, null when none, floored; Great Friends reads the current farm). Every case left out is listed in the close-out with its iOS name and reason.
- [ ] Obelisks, Golden Clock and Golden Walnuts read null and leave the overall's tracked weight at 81; a fresh farm reports "8 of 11 categories tracked".
- [ ] A remixed farm's Community Center row counts its remixed bundle set (a test with a remixed farm and one remixed-only bundle ticked).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/perfection/{PerfectionCalculator,PerfectionSource}.kt` (new); tests under `test/…/perfection/`. About 500 lines.
