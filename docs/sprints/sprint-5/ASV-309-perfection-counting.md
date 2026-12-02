# ASV-309: Port Perfection's shared counts: fish species, dishes cooked, museum donations, recipes crafted

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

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

- [x] `PerfectionCountingTest` (`RoomTestDb`, bundled tables): a fresh farm reads fish 0 / 72, dishes 0 / 81, museum 0 / 95, crafted 0 / 149; catching Son of Crimsonfish changes nothing, catching Pufferfish gives 1 / 72; a Lost Book donation does not count; `counted(0, 0)` is null; `wholePercent` of 0.29999999999 is 30 (epsilon).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| `PerfectionCounting` is a plain class over `FarmStore` + `GuideData` + `playerId`, each count a `Flow<ProgressCount?>` taking the farm id (not a `StoredFarm`) | Callers (ASV-310, 318) hold a farm id; iOS reads on demand, a flow keeps the Android screens live on writes like every S4 model. |
| Museum rows counted are those `MuseumModel` shows (`MuseumCategory.fromRaw(kind) != null`) less `LOST_BOOK`, read from `Museum.json` directly instead of through `MuseumModel.snapshot` | Same ids and domain as the Museum list; `snapshot` needs a `StoredFarm` and builds the item graph, which a count does not need. |
| Dish ids come from `CookingModel.dishRows` through `Dish.entityId`; fish ids from `Fish.json` as `FishingModel.caught` reads them; crafting through `CraftingProgress.snapshot` + `craftedCount` | "Never re-read stored keys differently": each count goes through the checklist's own id mapping. |
| `ProgressCount.wholePercent(fraction)` sits on `ProgressCount`'s companion (iOS has it on `PerfectionSummary`) | `PerfectionSummary` is ASV-318's; the calculator can call this one. |

## Close-out

Files: `app/src/main/java/com/pickledgames/stardewvalleyguide/perfection/PerfectionCounting.kt` (new, 117 lines); `app/src/test/java/com/pickledgames/stardewvalleyguide/perfection/PerfectionCountingTest.kt` (new, 10 tests). The tests write through the checklists' own paths (`MuseumModel.toggle`, `CookingModel.toggle`, `CraftingProgress.setCrafted`, the `fish` domain by `Fish.json` id) and check the bundled totals 72 / 81 / 95 / 149; a fresh-farm total read without the exclusions would be 77 fish / 116 museum rows.
