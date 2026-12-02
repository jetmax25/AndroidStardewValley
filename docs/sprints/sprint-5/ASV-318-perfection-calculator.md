# ASV-318: Port the Perfection calculator and the next best step

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-301, ASV-305, ASV-309, ASV-317 |

**Parity row:** `docs/parity/MATRIX.md` → Perfection calculator
**iOS reference (at `034ccf35`):** `Packages/PerfectionFeature/Sources/PerfectionFeature/PerfectionProgress.swift:18-47` (`PerfectionCategory`; Stardrops, Monster Slayer and Golden Clock all-or-nothing; Obelisks per unit), 79-124 (summary; a nil count is "Unavailable" and leaves the overall; overall = Σ weight × scored fraction / Σ tracked weight, floored with 1e-9), 192-246 (calculator; "Other Checklists": Community Center Bundles, Museum Donations, Lost Books); `PerfectionFeature.swift:177-265` (count per kind; next-step candidates: first doable stardrop, shipping row or fish; walnuts only with Ginger Island; fixed labels "Befriend another villager" …); `NextBestStep.swift:47-72` (gain per unit; all-or-nothing gains only on the last unit; Obelisks and Clock only when nothing else is left; ties to tracker order; "Label (+0.14%)" / "Label (N left for +W%)"); `Packages/AppShell/Sources/AppShell/PerfectionCounts.swift:20-57` (farmer level over `skillLevel`, Monster Slayer = goals with kills ≥ target, crafting, walnuts, buildings); tests `PerfectionCalculatorTests.swift`, `PerfectionProgressTests.swift`, `NextBestStepTests.swift`, `PerfectionCategoryCountsTests.swift`, `PerfectionOverallPercentTests.swift`.

## Scope

Under `…/perfection/`:

- `PerfectionCalculator.kt`: per category kind a count: produce shipped, Great Friends, stardrops, cooking, crafting, fish (ASV-309, ASV-317); farmer level from ASV-305's `SkillsProgress.farmerLevel` over 25; Monster Slayer from ASV-301's `EradicationProgress` (kills ≥ `killTarget`, **not** claimed); **Obelisks, Golden Clock and Golden Walnuts return null** (no Android `building` / `walnuts` writer before S6/S7; README deferred). Summary (rows in `inGameOrder`, "c / t · p%" or "Unavailable", "W% of Perfection"), overall percent or null, "X of 11 categories tracked in this app", Other Checklists (`ccStandard` bundles, museum donations, Lost Books from `secretnotes/LostBooks.kt`).
- `NextBestStep.kt`: the gain rules, candidate order and label texts above; a suggestion names what it opens (item id, list, category).
- `PerfectionSource.kt`: one source (A14) recomputing on any read domain's change for the current farm.

## Out of scope

- Screens (ASV-320). Co-op `highest` (S6). Widget / milestones / Goal Planner consumers (S8).

## Acceptance criteria

- [ ] `PerfectionCalculatorTest`: ports by name the `PerfectionCalculatorTests` and `PerfectionProgressTests` cases that do not need a building or walnut writer (ids and order from the table; 3/7 stardrops change nothing; 7/7 add 10; 11/12 monsters add 0; total 0 → Unavailable; overall is the weighted average of tracked categories, null when none, floored); Obelisks, Golden Clock and Golden Walnuts read null and leave the overall's weight at 81; a fresh farm reports "8 of 11 categories tracked".
- [ ] `NextBestStepTest`: ports every `NextBestStepTests` case except the Clock-only one (no Clock count before S6; recorded, with the iOS name); a fresh farm suggests "Befriend another villager" with its gain.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/perfection/{PerfectionCalculator,NextBestStep,PerfectionSource}.kt` (new); tests under `test/…/perfection/`. About 550 lines.
