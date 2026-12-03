# ASV-414: Score Perfection by the highest player on a co-op farm

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-405, ASV-441, ASV-448 (perfection files order) |

**Parity row:** `docs/parity/MATRIX.md` → Perfection calculator (the "co-op highest player S6" note), Co-op players
**iOS reference (at `034ccf35`):** `Packages/PerfectionFeature/Sources/PerfectionFeature/PerfectionProgress.swift:39` (`allOrNothingKinds`: stardrops, monsterSlayer, goldenClock), `:157-174` (`highest`: per category, the highest score any one player reached; an all-or-nothing kind scores 1 only when one player completed it; ties keep the earlier player, the host first; shared categories read the same for every player; nil when no player has a count); `PerfectionFeature.swift:256-265` (`scoredCounts`: a single-player farm as before; with two or more players (roster bounded by `rowLimit + 1`) each category is `highest` over every player's providers); tests `PerfectionFeatureTests/CoopPerfectionTests.swift` (`testTheBundledWeightsAreTheOnesTheExpectedPercentsUse`, `testACoopFarmScoresEachCategoryAtTheHighestAnyOnePlayerReached`, `testASinglePlayerFarmScoresAsBefore`, `testTheHighestCountKeepsTheEarlierPlayerOnATieAndNilWhenNoneCounts`).

## Scope

- New `…/perfection/CoopPerfection.kt`: `highest(counts: List<ProgressCount?>, kind): ProgressCount?` — pure, iOS's score pair `(allOrNothing ? complete ? 1 : 0 : fraction, fraction)`, strict greater-than so the earlier player wins a tie; uses `ALL_OR_NOTHING_KINDS` (`perfection/PerfectionCalculator.kt:31`).
- `…/perfection/PerfectionCalculator.kt` (after ASV-441): `summary()` takes the roster (`CoopPlayers.players(farmId)`, ASV-405); one player → today's path, unchanged; two or more → each category's count is `highest` over a calculator per player (`progressPlayerId` mapping, host → `""`), the overall and the "Other checklists" from those counts. Every player's domains are read through `FarmStore.progressByDomain` per player (one query each, ASV-448's shape), never one flow per row.
- `…/perfection/PerfectionCounting.kt`: only what the per-player read needs (no counting rule changes).
- The viewed player still decides the Stardrops / Shipping lists and next best step candidates (ASV-413 passes it; README decision 11).

## Out of scope

- The switcher on Perfection (ASV-413). Obelisks and Golden Clock (6b ASV-473: shared, so they count once). Golden Walnuts (S7).

**Files:** new `…/perfection/CoopPerfection.kt`; `…/perfection/{PerfectionCalculator,PerfectionCounting}.kt`; tests new `test/…/perfection/CoopPerfectionTest.kt`, `test/…/perfection/PerfectionCalculatorTest.kt` (added cases only). About 350 lines.

## Acceptance criteria

- [ ] `CoopPerfectionTest` ports the four `CoopPerfectionTests` cases by name (bundled weights from `PerfectionCategories.json`; host Farming 10 and Sam Fishing 10 score each category at the higher; a single-player farm scores exactly as `PerfectionCalculatorTest`'s fixtures; a tie keeps the host, no counts → null).
- [ ] `PerfectionCalculatorTest`: every existing case green and unchanged; a co-op farm whose farmhand completed Monster Slayer (all-or-nothing) scores it 1 while the host has 11 of 12 goals.
- [ ] Removing a farmhand (ASV-405) drops its counts from the next emission.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Both the switcher and the highest-player counts. | README decision 11 (D1). |

## Close-out

(Implementer fills.)
