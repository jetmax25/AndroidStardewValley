# ASV-572: Port the Skull Cavern run planner and store the last kit and today's luck

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-561 (`caveguide/CaveAreaTables.kt`: `LuckTier`, `SkullCavernPlannerConstants`, `QiFloorTarget`; `CaveAreaFixtures`), ASV-562 (`caveguide/CaveGuideDomains.kt`: `skullCavern`, `skullLuck`, the daily registration) |

**Parity row:** `docs/parity/MATRIX.md` → Cave guide
**iOS reference (at `034ccf35`):** `Packages/CaveGuideFeature/Sources/CaveGuideFeature/SkullCavernRunPlanner.swift:17-37` (`RunKit`: luck, staircases, cherry bombs, bombs, mega bombs, food servings; `empty`), `:39-60` (`QiVerdict` onTrack / stretch / short, `QiTargetVerdict`, `RunEstimate`), `:62-150` (`SkullCavernRunPlanner`: only Skull Cavern Qi targets; negative counts read as 0; cherry-bomb equivalents with saturating multiply and add; floors = equivalents ÷ the luck tier's divisor, rounded down, 0 for a missing or zero divisor; the engine's breakdown lines; servings one per 10 floors rounded up; verdict on track ≥ target, stretch when estimate × 5 ≥ target × 4 in 128-bit, else short; `saturatingAdd`, `saturatingMultiply`), `SkullCavernProgress.swift:6-12` (domains), `:26-95` (`SkullCavernProgress`: text `skull.lastKit` :29, a sorted-keys JSON object `{"bombs":6,"cherryBombs":0,"foodServings":0,"megaBombs":0,"staircases":10}`, missing keys 0, unreadable = empty; luck flag `luck.<tier>` :30, :94 in domain `skullLuck`, neutral = no flag, at most one written, the best tier wins when several are set :47-61; setting the kit writes the text, then the luck; `clear` :89-92). Fixture helper `Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/CaveAreaFixtures.swift:27-30`. Tests ported: all 18 of `SkullCavernRunPlannerTests.swift` (`:10` `testNeutralLuckTenStaircasesSixBombs`, `:18` `testVeryGoodLuckSameKit`, `:24` `testZeroKit`, `:32` `testEveryExplosiveIsWeightedAndDivisionRoundsDown`, `:42` `testNegativeCountsReadAsZero`, `:48` `testNegativeExplosivesAndFoodReadAsZero`, `:62` `testZeroDivisorGivesNoExplosiveFloors`, `:71` `testMissingTierAndMissingWeightAreSafe`, `:89` `testDemoKitOverRealConstants`, `:97` `testEachTierReadsItsOwnEntry`, `:109` `testQiVerdictThresholds`, `:119` `testQiVerdictsOverRealRows`, `:137` `testFoodWarning`, `:150` `testHugeCountsInEveryFieldSaturate`, `:170` `testHugeMegaBombsAloneSaturate`, `:178` `testHugeKitIsOnTrackForEveryRealQiTarget`, `:192` `testVerdictBelowAHugeTargetDoesNotTrap`, `:207` `testSaturatingHelpers`); `SkullCavernProgressTests.swift:27` `testLastKitPerFarmAndLuckResetsOnDayAdvance`, `:54` `testBestTierWinsWhenSeveralLuckFlagsAreSet`, `:66` `testStorageShapes`.

## Scope

- `…/caveguide/SkullCavernRunPlanner.kt` (new): a pure port on `Long` (Swift's 64-bit `Int`): `saturatingAdd` / `saturatingMultiply` clamp to `Long.MAX_VALUE` / `MIN_VALUE`; the stretch test compares `estimate × 5` with `target × 4` without overflow (`Math.multiplyHigh` or `BigInteger`), as iOS's `Int128`. The engine's breakdown strings are kept as iOS's (the screen rewrites them, ASV-573).
- `…/caveguide/SkullCavernProgress.kt` (new): `observe(): Flow<RunKit>`; `setLastKit(kit)`, `setLuck(tier)`, `update(transform)` (a kit change read fresh) and `clear()`, each a multi-row write (the kit text, then the five luck flags) under a **process-wide per-farm lock** (`companion object` map of `Mutex`, `internal` `lockFor(farmId)`, which ASV-590 adds to the teardown lock check) deciding from a read inside it. The JSON is exactly Foundation's sorted-keys output (LANES rule 10). Writes pass the viewed player at write time (DECISIONS A20; both domains shared, so the farm's row).
- `CaveAreaFixtures.planner(constants)` helper beside the test.

## Out of scope

- The screen model and its text (ASV-573). iOS sends the kit and luck through its edit store (not a check-off); Android has no check-off hook until S8 (BACKLOG 8.3.6, 10.5.1), so the code comment says so and nothing else changes.

**Files:** new `…/caveguide/{SkullCavernRunPlanner,SkullCavernProgress}.kt`; tests `test/…/caveguide/{SkullCavernRunPlannerTest,SkullCavernProgressTest}.kt` (new). About 520 lines.

## Acceptance criteria

- [ ] `SkullCavernRunPlannerTest` ports all 18 iOS cases by name (`neutralLuckTenStaircasesSixBombs` … `saturatingHelpers`), with iOS's numbers (`Int.max` → `Long.MAX_VALUE`).
- [ ] `SkullCavernProgressTest.lastKitPerFarmAndLuckResetsOnDayAdvance` (through `FarmStore.advanceDay`: luck back to neutral, the kit's counts kept, the other farm untouched), `bestTierWinsWhenSeveralLuckFlagsAreSet`, `storageShapes` (the text is exactly `{"bombs":6,"cherryBombs":0,"foodServings":0,"megaBombs":0,"staircases":10}`; `skullLuck` holds only `luck.good`; very bad leaves only `luck.veryBad`; neutral leaves none; `{"staircases":4}` reads 4 and zeros; `not json` reads empty; `clear` stores no text).
- [ ] `SkullCavernProgressTest.twoKitChangesOnTwoThreadsBothLand`: two `update { it.copy(staircases = it.staircases + 1) }` from 10 on **two real threads** (a store with `io = Dispatchers.IO`, never `RoomTestDb.io`), gated so both read before either writes when unlocked, end at 12; it fails with the lock removed or the read moved above the lock (close-out records how).
- [ ] Every test here that advances the day calls `DailyDomainRegistrations.registerAll()` first (`farm/DailyDomainRegistrations.kt:16`; as `DailyDomainRegistrationsTest` does), so `FarmStore.advanceDay` knows `minesPrep` and `skullLuck` as daily domains.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Re-budgeted: about 535 iOS lines (`SkullCavernRunPlanner.swift` 150, `SkullCavernProgress.swift` 95, `SkullCavernRunPlannerTests.swift` 219, three progress cases about 65, fixture helper 4), because the 18 planner cases are short table checks and splitting the planner from its kit store would put the luck tier ids in two tickets. | Budget rule. |
| `SkullCavernProgressTests.swift:8` and `:17` are ASV-562's (domain strings and daily registration). | They test the shared domain constants. |
| `Long` arithmetic, not `Int`: Swift's `Int` is 64-bit and the saturation tests use `Int.max`. | Same overflow points as iOS. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
