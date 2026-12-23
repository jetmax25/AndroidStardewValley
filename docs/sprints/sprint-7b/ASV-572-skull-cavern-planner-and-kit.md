# ASV-572: Port the Skull Cavern run planner and store the last kit and today's luck

| Status | Layer | Depends on |
|--------|-------|------------|
| done | logic | ASV-561 (`caveguide/CaveAreaTables.kt`: `LuckTier`, `SkullCavernPlannerConstants`, `QiFloorTarget`; `CaveAreaFixtures`), ASV-562 (`caveguide/CaveGuideDomains.kt`: `skullCavern`, `skullLuck`, the daily registration) |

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

- [x] `SkullCavernRunPlannerTest` ports all 18 iOS cases by name (`neutralLuckTenStaircasesSixBombs` … `saturatingHelpers`), with iOS's numbers (`Int.max` → `Long.MAX_VALUE`). Evidence: `testDebugUnitTest --tests '*SkullCavern*'` → `SkullCavernRunPlannerTest` tests="18" failures="0" errors="0"; mutations M7–M12 below.
- [x] `SkullCavernProgressTest.lastKitPerFarmAndLuckResetsOnDayAdvance` (through `FarmStore.advanceDay`: luck back to neutral, the kit's counts kept, the other farm untouched), `bestTierWinsWhenSeveralLuckFlagsAreSet`, `storageShapes` (the text is exactly `{"bombs":6,"cherryBombs":0,"foodServings":0,"megaBombs":0,"staircases":10}`; `skullLuck` holds only `luck.good`; very bad leaves only `luck.veryBad`; neutral leaves none; `{"staircases":4}` reads 4 and zeros; `not json` reads empty; `clear` stores no text). Evidence: `SkullCavernProgressTest` tests="6" failures="0"; mutations M3–M6, M13–M15 below.
- [x] `SkullCavernProgressTest.twoKitChangesOnTwoThreadsBothLand`: two `update { it.copy(staircases = it.staircases + 1) }` from 10 on **two real threads** (a store with `io = Dispatchers.IO`, never `RoomTestDb.io`), gated so both read before either writes when unlocked, end at 12; it fails with the lock removed or the read moved above the lock (close-out records how). Evidence: mutations M1, M2 below (`AssertionError at SkullCavernProgressTest.kt:197`, both writers read 10).
- [x] Every test here that advances the day calls `DailyDomainRegistrations.registerAll()` first (`farm/DailyDomainRegistrations.kt:16`; as `DailyDomainRegistrationsTest` does), so `FarmStore.advanceDay` knows `minesPrep` and `skullLuck` as daily domains. Evidence: both day-advancing tests, `lastKitPerFarmAndLuckResetsOnDayAdvance` and `aKitOnlyUpdateNeverRestoresLuckTheDayAdvanceCleared`, call it first; mutation M13 (`skullLuck` dropped from the registrations) fails it.
- [x] Validate command green (`.claude/sprint-config.json`). Evidence: close-out below.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Re-budgeted: about 535 iOS lines (`SkullCavernRunPlanner.swift` 150, `SkullCavernProgress.swift` 95, `SkullCavernRunPlannerTests.swift` 219, three progress cases about 65, fixture helper 4), because the 18 planner cases are short table checks and splitting the planner from its kit store would put the luck tier ids in two tickets. | Budget rule. |
| `SkullCavernProgressTests.swift:8` and `:17` are ASV-562's (domain strings and daily registration). | They test the shared domain constants. |
| `Long` arithmetic, not `Int`: Swift's `Int` is 64-bit and the saturation tests use `Int.max`. | Same overflow points as iOS. |
| `CaveAreaFixtures.planner(constants)` is an extension function at the top of `SkullCavernRunPlannerTest.kt`, not a member of `CaveAreaFixtures.kt`. | "Beside the test" and A19: the merge-base diff then lists only this ticket's four files. ASV-573 and later tests call it the same way (`CaveAreaFixtures.planner()`), same package. |
| `verdictBelowAHugeTargetDoesNotTrap`: the planner-path half uses a row target of `Int.MAX_VALUE / 2`, and iOS's `Int.max / 2` target is checked through `SkullCavernRunPlanner.verdict(target - 1, target)` directly. | Android's `QiFloorTarget.targetFloor` is the table's `Int` (ASV-561), so a row cannot hold iOS's 64-bit target; `verdict` is the function the planner calls, so the overflow iOS pins is still pinned (mutation M8). |
| The 80% test uses `BigInteger`, not `Math.multiplyHigh`. | Both exact; `BigInteger` is plainer to read and the cost is a few objects per Qi row. |
| `RunKit` counts are `Long`, so the stored JSON can hold any 64-bit count; the decoder reads each known key as a JSON number into a `Long` (Moshi `nextLong`), null as missing, any other type, a non-object or trailing text as unreadable (the empty kit with today's luck). | iOS's `StoredKit` (`Int?` keys, `JSONDecoder`): a wrong type fails the whole decode, an unknown key is ignored. |
| Public API: `observe()`, `setLastKit`, `setLuck`, `update`, `clear`; the companion's `kit(text, luck)`, `luck(rows)`, `encode(kit)`, `luckId(tier)` are public for ASV-573's model tests. | iOS's `luckToday` getter is `observe().first().luck` here; there is no separate luck flow. |
| `update` reads the text with `FarmStore.slots` (the `TrackerProgressDao.find` query the race test gates on) and the luck with `FarmStore.rows`, both inside the lock. | The gate needs one recognisable read; the luck read is inside the same lock. |
| An extra Android test, `aWriteAfterASwitchToAFarmhandLandsOnTheFarm` (A20), beside the four the ticket names. | The sprint's co-op rule, as `MinesProgressTest`. |
| Review of #354: `update` writes the luck flags only when the transform changed the luck; a kit-only change writes the text alone. Test `aKitOnlyUpdateNeverRestoresLuckTheDayAdvanceCleared` runs `FarmStore.advanceDay` from inside the transform (between the update's read and its write) and asserts no luck row comes back (mutant M14, always rewrite the luck, fails it). Both directions are pinned in `bestTierWinsWhenSeveralLuckFlagsAreSet`: `update { it }` leaves all four stray flags, `update { it.copy(luck = BAD) }` leaves only `luck.bad` (mutants A, B and M14b fail it). | `FarmStore.advanceDay` takes no lock of ours, so rewriting the luck read before it would bring yesterday's luck back. Differs from iOS's `lastKit` setter (always writes the luck), which runs on the main actor where no day advance can interleave. `setLastKit` still writes both, as iOS. One more difference: iOS's stepper, through that setter, trims stray luck flags to one on every count edit, while Android's kit-only update leaves them; no visible difference, since both read the best set tier and no Android writer sets more than one. |
| Review of #354: the race gate holds each read up to `GATE_SECONDS` = 3 s. | As ASV-568: a 1 s gate let an unlocked mutant pass on a loaded machine. M1 and M2 re-run with it: both fail. |
| Review of #354: `storageShapes` also pins `{"bombs":6,"staircases":"4"}` (wrong type: the whole kit unreadable, `bombs` too, as iOS's `JSONDecoder`) and `{"staircases":4} x` (trailing text) as the empty kit (mutants M15, quoted numbers accepted, and E, a wrong-type value skipped, fail it). | The decoder claims in the row above, now tested. |

## Close-out

Commands (Mac, JDK 21, `--no-daemon -Xmx4g`, base `origin/master` `17c356bb`):

| Command | Result |
|---|---|
| `./gradlew assembleDebug lintDebug performanceTest` | `BUILD SUCCESSFUL in 2m 20s` (lint: no new issue beyond the baseline) |
| `./gradlew testDebugUnitTest verifyRoborazziDebug` | `BUILD SUCCESSFUL in 9m 51s`; 4118 tests, 0 failures, 0 errors |
| `python3 tools/check_reference_data.py` | `Reference data ok.` |
| `python3 scripts/check_item_images.py` | `missing 0` |
| `python3 tools/sync_ios_content.py --check` | `guidedata check ok: 79 files match MANIFEST.json` |
| `python3 tools/build_v4_id_map.py --check` | `v4 id map and seed databases up to date` |

Tests added: `SkullCavernRunPlannerTest` (18, iOS's names and numbers), `SkullCavernProgressTest` (6: the three iOS cases, `twoKitChangesOnTwoThreadsBothLand`, the A20 case `aWriteAfterASwitchToAFarmhandLandsOnTheFarm`, and `aKitOnlyUpdateNeverRestoresLuckTheDayAdvanceCleared` from the review of #354). No screenshots (logic layer).

Mutations (each applied alone, the named test run, then reverted; scratch script outside the repo):

| # | Mutation | Failing test |
|---|---|---|
| M1 | `update` without `lockFor(farmId).withLock` | `twoKitChangesOnTwoThreadsBothLand` (`AssertionError at SkullCavernProgressTest.kt:197`: both read 10, 11 stored) |
| M2 | `update`'s read moved above the lock (write still locked) | `twoKitChangesOnTwoThreadsBothLand` (same line) |
| M3 | `luck(rows)` picks the worst set tier | `bestTierWinsWhenSeveralLuckFlagsAreSet` |
| M4 | the luck setter never clears the other flags | `storageShapes` |
| M5 | a luck flag written to `skullCavern` instead of `skullLuck` | `lastKitPerFarmAndLuckResetsOnDayAdvance` |
| M6 | the kit's JSON keys in declaration order, not sorted | `storageShapes` |
| M7 | `saturatingMultiply` as a plain `a * b` | `saturatingHelpers` |
| M8 | the 80% test in 64-bit `Long` | `verdictBelowAHugeTargetDoesNotTrap` |
| M9 | negative cherry bombs not read as 0 | `negativeExplosivesAndFoodReadAsZero` |
| M10 | Qi targets not filtered to the Skull Cavern | `qiVerdictThresholds` |
| M11 | the divisor always the neutral tier's | `eachTierReadsItsOwnEntry` |
| M12 | the food ceiling rounds down | `foodWarning` |
| M13 | `skullLuck` dropped from `DailyDomainRegistrations.DOMAINS` | `lastKitPerFarmAndLuckResetsOnDayAdvance` |
| M14 | `update` always rewrites the luck it read | `aKitOnlyUpdateNeverRestoresLuckTheDayAdvanceCleared` (`AssertionError`, yesterday's luck back) |
| M15 | the decoder accepts a quoted number | `storageShapes` |
| A | `update`'s luck branch deleted (never writes a luck change) | `bestTierWinsWhenSeveralLuckFlagsAreSet` (only `luck.bad` expected) |
| B | a kit-only `update` writes neutral luck | `bestTierWinsWhenSeveralLuckFlagsAreSet` (four flags expected) |
| M14b | M14 again, against the both-directions test | `bestTierWinsWhenSeveralLuckFlagsAreSet` |
| E | a wrong-type value skipped (`else -> reader.skipValue()`) instead of failing the decode | `storageShapes` (`{"bombs":6,"staircases":"4"}` must read empty) |

The tests in `runBlocking { }` report the line of their `fun` declaration (Kotlin's coroutine frame): A, B, M14b at `:106`, M14 at `:89`, E and M15 at `:127`. The race test is not, and reports its assertion line, `:197`.

Review of #354: after merging `origin/master`, M1 and M2 were re-run with the 3 s gate and still fail (`AssertionError at SkullCavernProgressTest.kt:197`); `testDebugUnitTest --tests '*SkullCavern*'` → 18 + 6 tests, 0 failures. Second review (delta of `3cbdfba8`): mutants A, B, M14b, E added; M1 and M2 re-run, both fail at `:197`; the SkullCavern tests pass again.

Notes for dependent tickets:
- ASV-573: build the planner with `SkullCavernRunPlanner(tables.caveAreas.skullCavernPlannerConstants, tables.caveAreas.qiFloorTargets)`, an empty constants table standing in for a missing one (no `!!`, ASV-573 Decisions) (it filters to the Skull Cavern itself); a stepper writes through `SkullCavernProgress.update { it.copy(...) }`, the luck picker through `setLuck`; read with `observe()`. Counts and estimates are `Long`. `RunEstimate.breakdown` is iOS's engine text, to be rewritten by the model. Test helper: `CaveAreaFixtures.planner()` (extension in `SkullCavernRunPlannerTest.kt`).
- ASV-590: the lock map is `SkullCavernProgress.lockFor(farmId)` (`internal`, companion `ConcurrentHashMap<Long, Mutex>` named `locks`).
- Nothing left.
