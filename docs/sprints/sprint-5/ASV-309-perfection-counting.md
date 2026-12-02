# ASV-309: Port Perfection's shared counts: fish species, dishes cooked, museum donations, recipes crafted

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Perfection calculator, Achievements (both read these counts)
**iOS reference (at `034ccf35`):** `Packages/PerfectionFeature/Sources/PerfectionFeature/PerfectionProgress.swift:56-78` (`ProgressCount`: `counted` returns nil for a total of 0, "Unavailable"; floor percent), 128-188 (`PerfectionCounting`: the 5 "Extended Family" fish left out, so 72 of 77; dishes over `Recipes.json`; museum donations = every museum row but Lost Books, 95), 162-173 (`highest`, co-op; not ported here); `Packages/AppShell/Sources/AppShell/PerfectionCounts.swift:40-43` (crafting via `craftedCount`, `countsForPerfection`, 149); `AchievementProgressProvider.swift:27-43` (Achievements reuses these, "one fact, one place"); tests `PerfectionFeatureTests/PerfectionCalculatorTests.swift` (fish exclusion), `PerfectionProgressTests.swift` (`legendaries excluded`).

## Scope

New `…/perfection/PerfectionCounting.kt`:

- `ProgressCount(completed, total)` with `counted(c, t)` (null when `t == 0`), `fraction`, `wholePercent` (floor with iOS's 1e-9 epsilon, `PerfectionProgress.swift:121-124`), `isComplete`.
- `PerfectionCounting` flows per farm and player (host): `fishCaught` (the `fish` domain, `TrackerDomains.FISH`, ids are `Fish.json` ids, ASV-008: exclude the five rows whose **names** are in iOS's set), `dishesCooked` (`eventIds` over `Recipes.json`, reuse `CookingModel`'s cooked-id read), `museumDonations` (`museum` over `Museum.json` minus `kind == lostBook`), `craftedRecipes` (reuse `CraftingProgress.craftedCount`, `crafting/CraftingProgress.kt:121-128`). Each returns `ProgressCount?`.
- Reads only: no write, no new domain.

## Out of scope

- The calculator and screens (ASV-318, 320). Achievements' counter (ASV-310 calls this). Co-op `highest` (S6).

## Acceptance criteria

- [ ] `PerfectionCountingTest` (`RoomTestDb`, bundled tables): a fresh farm reads fish 0 / 72, dishes 0 / 81, museum 0 / 95, crafted 0 / 149; catching Son of Crimsonfish changes nothing, catching Pufferfish gives 1 / 72; a Lost Book donation does not count; `counted(0, 0)` is null; `wholePercent` of 0.29999999999 is 30 (epsilon).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/perfection/PerfectionCounting.kt` (new); `test/…/perfection/PerfectionCountingTest.kt`. About 300 lines.
