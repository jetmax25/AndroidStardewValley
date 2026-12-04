# ASV-414: Score Perfection by the highest player on a co-op farm

| Status | Layer | Depends on |
|--------|-------|------------|
| done | logic | ASV-405, ASV-441, ASV-448 (perfection files order) |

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

- [x] `CoopPerfectionTest` ports the four `CoopPerfectionTests` cases by name (bundled weights from `PerfectionCategories.json`; host Farming 10 and Sam Fishing 10 score each category at the higher; a single-player farm scores exactly as `PerfectionCalculatorTest`'s fixtures; a tie keeps the host, no counts → null).
- [x] `PerfectionCalculatorTest`: every existing case green and unchanged; new `aFarmhandsCompletedMonsterSlayerScoresOneWhileTheHostHasElevenOfTwelve` (all-or-nothing).
- [x] `CoopPerfectionTest.removingAFarmhandDropsItsCountsFromTheNextEmission` (ASV-405's remove).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Both the switcher and the highest-player counts. | README decision 11 (D1). |

## Close-out

**Built.**
- New `perfection/CoopPerfection.kt`:
  - `CoopPerfection.highest` ports iOS `PerfectionCounting.highest`. It compares Swift's `(score, fraction)` tuple with a strict `>`.
  - `playerCounts` builds one player's counts from that player's `DOMAINS` rows. `DOMAINS` lists the ten domains read by one `FarmStore.progressByDomain` query per player.
- `PerfectionCalculator`:
  - `summary(farm)` is now `summary(farm, roster(farm.id))`. The new `summary(farm, players)` maps the roster to progress ids (`PlayerRecord.progressPlayerId`, host → `""`, at most `ROW_LIMIT + 1`). It keys on the ids with `distinctUntilChanged` and `flatMapLatest`, so a rename re-reads nothing and an add or a remove recomputes.
  - With fewer than 2 players the summary is the old combine (`singlePlayerSummary`), unchanged apart from two helpers it now shares: `sharedCounts`, `otherGoals`.
  - With 2 or more players, `coopSummary` takes `highest` per kind over every player's counts. The shared kinds (Obelisks, Gold Clock, Walnuts) are added to each player's counts, as iOS does. The other checklists (Community Center on the standard set per ASV-448, Museum, Lost Books) are read once because they are shared.
- `PerfectionCounting`: adds `dishIds` (`dishesCooked` now uses it) and `Tables` (the id lists, read once). No counting rule changed.

**Deviation.** The roster reaches the calculator as a constructor lambda, `roster: (Long) -> Flow<List<PlayerRecord>>`. By default it reads the `coopPlayer` rows through `CoopRoster.players`, the same reader `CoopPlayers.players` uses. A caller holding a `CoopPlayers` can pass `coopPlayers::players`. The reason: `PerfectionSource.kt` is outside this ticket's Files, and `CoopPlayers` needs a preference and a scope that the calculator does not have. Because of the default, production Perfection already scores co-op without wiring. The viewed player still decides the Stardrops list (`stardropStatuses`) and the next-best-step feed, as before.

**Tests** (`CoopPerfectionTest`: 6, `PerfectionCalculatorTest`: 23, all green; the 22 existing calculator cases are unchanged). Each test was run against these mutations:

| Test | Mutation | Failure |
|---|---|---|
| `aCoopFarmScoresEachCategoryAtTheHighestAnyOnePlayerReached` | always the single-player path | expected 29 but was 4 |
| `removingAFarmhandDropsItsCountsFromTheNextEmission` | always single; roster read once (`players.take(1)`) | times out waiting for the farmhand's 149 / 149 (both) |
| `eachPlayersCountsAreTheOnesTheSinglePlayerCalculatorReads` (added) | always single; dishes counted over the `fish` domain in `playerCounts` | summaries differ (both) |
| `aFarmhandsCompletedMonsterSlayerScoresOneWhileTheHostHasElevenOfTwelve` | always single | expected 12 / 12 but was 11 / 12 |
| `theHighestCountKeepsTheEarlierPlayerOnATieAndNilWhenNoneCounts` | tie-break `>=` | expected 3 / 6 but was 6 / 12 |
| `theBundledWeightsAreTheOnesTheExpectedPercentsUse` | `PerfectionCategories.json` cooking weight 10 → 11 | map differs |
| `aSinglePlayerFarmScoresAsBefore` | same weight edit | 0.0494 vs 0.0488 |

`aSinglePlayerFarmScoresAsBefore` and `theBundledWeightsAreTheOnesTheExpectedPercentsUse` are iOS's no-regression pins. They pass on master's calculator by design: the behaviour they pin must not change. Routing a one-player farm through the co-op path also passes them, because both paths give the same counts.

**Restated figures.** Golden Walnuts, Obelisks and the Gold Clock have no tracker before S6 and S7, so the tracked weight is 81, not 100:
- co-op: iOS 26 % becomes 24 / 81 → 29 %;
- single player: iOS 6 % becomes 4 / 81 → 4 %.
