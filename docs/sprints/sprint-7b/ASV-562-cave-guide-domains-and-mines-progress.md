# ASV-562: Store the deepest Mines floor, dangerous mode and opened chests, and make the prep checks and today's luck daily

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Cave guide (+ the `mines`/`deepestFloor` writer, deferred by S5 ASV-304)
**iOS reference (at `034ccf35`):** `Packages/CaveGuideFeature/Sources/CaveGuideFeature/MinesProgress.swift:6-12` (domains `mines`, `minesPrep`), `:15-24` (`CaveGuideDomains.registerDaily`: `minesPrep` and `skullLuck` only), `:27-46` (`MinesState`: `maxFloor` 120, `clamp`), `:55-99` (`MinesProgress`: `deepestFloor` int slot `deepestFloor` clamped on read and write, lowering allowed; `dangerousMode` text `"true"` / `"false"`, absent = false; treasure flags `treasure.<floor>`); `SkullCavernProgress.swift:8, 11` (`skullCavern`, `skullLuck`), `VolcanoProgress.swift:9` (`volcano`), `CaveSecretAreasChecklist.swift:9` (`caveAreas`); the app's registration `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:144`. Tests ported: `Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/MinesPlannerTests.swift:106` `testTreasureCollectionPersistsPerFarm`, `:131` `testStorageShapes`; `SkullCavernProgressTests.swift:8` `testDomainRawValuesArePinned`, `:17` `testRegisterDailyCoversLuckOnly`; `Packages/AppShell/Tests/AppShellTests/CaveGuideWiringTests.swift:18` `testTheCoordinatorRegistersTheCaveGuidesDailyDomains`; `MonstersWiringTests.swift:143` `testNotReachedYetReadsTheCaveGuidesDeepestFloor`; `StardewValleyGuide/StardewValleyGuideTests/TrackerProgressStoreTests.swift:249` `testTheAppsDayAdvanceClearsTheCaveGuidesDailyDomains`.

## Scope

- `…/caveguide/CaveGuideDomains.kt` (new): the six domain strings `mines`, `minesPrep`, `skullCavern`, `skullLuck`, `volcano`, `caveAreas` (all SHARED in `farm/ProgressScope.kt:112-139`).
- `…/caveguide/MinesProgress.kt` (new): `MinesState` (`MAX_FLOOR = 120`, `clamp`); `MinesProgress(store: FarmStore, farmId: Long)` with `observe(): Flow<MinesState>` (absent deepest = 0, clamped; dangerous = text `"true"`; treasure floors from `treasure.<n>` flags), `setDeepestFloor(n)` (clamped write), `stepDeepestFloor(delta)`, `setDangerousMode(on)` (text `"true"` / `"false"`, never null), `setTreasureCollected(floor, on)`, `toggleTreasure(floor)` (`FarmStore.toggleCompleted`, one transaction). Slot and id strings are iOS's and equal `monsters/MonsterReach.kt:36-37` (`MINES_DOMAIN`, `DEEPEST_FLOOR_ID`), which this ticket makes reference the new constants.
- `stepDeepestFloor` is a read-modify-write: it runs under a **process-wide per-farm lock** (`companion object` map of `Mutex`, `internal` `lockFor(farmId)`, which ASV-590 adds to the teardown lock check, as `crops/PlantingsStore.kt:90`) and reads the stored floor inside it (iOS's stepper reads the published `deepestFloor` and writes ±1).
- Every write here writes the host row (`playerId ""`, `ProgressScope.HOST`): `mines`, `minesPrep` and `skullLuck` are shared domains, so `FarmStore` maps any write to the host whoever is viewed. The code still passes the write-time lookup (`ChecklistPlayer.forWrite(farmId)`, DECISIONS A20), so a later change of scope needs no edit here.
- `farm/DailyDomainRegistrations.kt:11-14`: add `CaveGuideDomains.MINES_PREP` and `CaveGuideDomains.SKULL_LUCK` to `DOMAINS` (iOS registers both at launch).

## Out of scope

- The planner (ASV-563), the prep checklist (ASV-568) and the Skull Cavern kit and luck (ASV-572), which use the constants here. A check-off hook: Android has none until S8 (BACKLOG 8.3.6, 10.5.1).

**Files:** new `…/caveguide/{CaveGuideDomains,MinesProgress}.kt`; edited `…/farm/DailyDomainRegistrations.kt`, `…/monsters/MonsterReach.kt` (the two constants point at the new ones; values unchanged); tests `test/…/caveguide/MinesProgressTest.kt` (new), `test/…/farm/DailyDomainRegistrationsTest.kt` (one case added). About 320 lines.

## Acceptance criteria

- [x] `MinesProgressTest.domainRawValuesArePinned`: the six strings, six distinct values, each `ProgressScope.of(...) == SHARED`.
- [x] `MinesProgressTest.storageShapes`: dangerous absent = false; on writes text `"true"`, off writes `"false"`; deepest 64 writes int 64 in slot `deepestFloor`; treasure 90 writes flag `treasure.90`; domains `mines` and `minesPrep`.
- [x] `MinesProgressTest.deepestFloorClampsAndLowers` (the progress half of iOS `testDeepestFloorClampsAtBothEnds`, `MinesPlannerTests.swift:36`; the planner half is ASV-563's): 121 reads 120, −3 reads 0, 77 then 12 reads 12.
- [x] `MinesProgressTest.treasureCollectionPersistsPerFarm`: farm 1's floor 40 chest, deepest 37 and dangerous mode are not seen on farm 2; back on farm 1 they are; clearing the chest empties the set.
- [x] `MinesProgressTest.twoStepsOnTwoThreadsBothLand`: two `stepDeepestFloor(+1)` from 10 on **two real threads** (a store with `io = Dispatchers.IO`, never `RoomTestDb.io`), gated so both read before either writes when unlocked, end at 12; the test fails with the lock removed or the read moved above the lock (close-out records how).
- [x] `MinesProgressTest.aWriteAfterASwitchToAFarmhandLandsOnTheFarm`: with co-op on and a farmhand viewed, `setDeepestFloor(30)` stores on `playerId ""` (`ProgressScope.HOST`), and the host reads 30.
- [x] `MinesProgressTest.notReachedYetReadsTheCaveGuidesDeepestFloor`: `MonsterReach.observe` for `metal-head` (Mines floors 81–119 only) is not reached at 0, reached after `setDeepestFloor(81)`, not reached after `setDeepestFloor(80)`.
- [x] `MinesProgressTest.theAppsDayAdvanceClearsTheCaveGuidesDailyDomains`: after `FarmStore.advanceDay` (`farm/FarmStore.kt:160`) a `minesPrep` flag and a `skullLuck` flag are gone, a `minesPrep` text stays, and the `mines` deepest floor stays.
- [x] `DailyDomainRegistrationsTest.theCaveGuidesPrepAndLuckAreDailyAndItsOtherDomainsAreNot` (iOS `testRegisterDailyCoversLuckOnly` and `testTheCoordinatorRegistersTheCaveGuidesDailyDomains`): `minesPrep` and `skullLuck` are in `DailyDomains.all` after app start; `mines`, `skullCavern`, `volcano`, `caveAreas` are not.
- [x] Every test here that advances the day calls `DailyDomainRegistrations.registerAll()` first (`farm/DailyDomainRegistrations.kt:16`; as `DailyDomainRegistrationsTest` does), so `FarmStore.advanceDay` knows `minesPrep` and `skullLuck` as daily domains.
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 190 iOS lines: `MinesProgress.swift` 99, four domain lines, three `MinesPlannerTests` cases about 45, two `SkullCavernProgressTests` cases 17, three AppShell / app cases about 40. | Budget. |
| The two iOS cases about registration are one Android case: Android registers in one list (`DailyDomainRegistrations`), not in a feature function and a coordinator. | No `CaveGuideDomains.registerDaily` call site to test apart from the list. |
| `DailyDomainRegistrations.kt` and its test are shared files; no other sprint-7b ticket edits them. | One owner per file per stage; the orchestrator checks sprint 7a does not edit them in the same stage. |
| Treasure toggles use `FarmStore.toggleCompleted` (one transaction) rather than iOS's read-then-set. | Same result; LANES rule 2 (a toggle of a value read first). |
| The iOS check-off / edit split (the treasure box a check-off, the stepper and switch edits) is not ported: Android has no check-off hook until S8. Comments on the write functions say which is which, for S8. | BACKLOG 8.3.6, 10.5.1. |
| (Implementer) `MinesProgress(store, farmId, player: ChecklistPlayer = ChecklistPlayer.HOST)`: the third parameter is the A20 write-time lookup (`player.forWrite(farmId)` inside every write). Reads use `ProgressScope.HOST` (every `mines` row is the host's). | Scope names `MinesProgress(store: FarmStore, farmId: Long)`; the default keeps that call shape, and ASV-564 passes `ChecklistPlayer(coop)` ("passing the viewed player at write time"). |
| (Implementer) `stepDeepestFloor` reads the stored int with `FarmStore.slots` (one row) under `MinesProgress.lockFor(farmId)`, then `setValue`; it returns the floor written. `FarmStore.updateValue` (one transaction) is not used. | The Scope asks for the per-farm lock, which ASV-590 adds to the teardown check; one owner for the slot's read-modify-write. |
| (Review of #346, N1) `setDeepestFloor` also runs under `MinesProgress.lockFor(farmId)`, so a set never lands between a step's read and its write (the step would overwrite it from the old floor). Tested by `aSetDuringAStepIsNeverLost`: the step's write transaction is held at its `BEGIN` (the query callback runs before each statement) until a set started only then has returned; locked, the set waits and the floor ends at 50 (step-then-set); with the set outside the lock it ends at 11. The race helper `race(start, onQuery, calls)` is shared with `twoStepsOnTwoThreadsBothLand`. | Precedent `EradicationProgress.setKills` (ASV-302): every writer of a slot that a locked read-modify-write owns takes the same lock. The gate lets Room's own `arch_disk_io_*` invalidation transactions through: holding one of those instead would not order the step's write. |
| (Implementer) `MinesState` is a plain class with hand-written `equals` / `hashCode` / `toString`, not a `data class`. | The clamp runs in the constructor (iOS `init`); a data class would expose an unclamped `copy`. |
| (Implementer) `CaveGuideDomains.ALL` lists the six domains in iOS's order. | Read by `domainRawValuesArePinned`; no persisted effect. |
| (Implementer) The co-op test cannot tell `forWrite` from a fixed host write: `mines` is shared, so both store under the host. It kills the mutation that makes `mines` per-player in `ProgressScope`. | As ASV-503 recorded; A20's lookup stays in the code. |
| (Implementer) `notReachedYetReadsTheCaveGuidesDeepestFloor` reads Metal Head from the shipped `Monsters.json` (`MonstersTables(GuideDataTestFiles.guideData())`), as iOS reads the harness's bundled table. | D1; tests never read the iOS repo. |

## Close-out

- **Done.** `caveguide/CaveGuideDomains.kt`: the six domain strings (`mines`, `minesPrep`, `skullCavern`, `skullLuck`, `volcano`, `caveAreas`) and `ALL`. `caveguide/MinesProgress.kt`: `MinesState` (`MAX_FLOOR` 120, public `clamp`, the constructor clamps); `MinesProgress(store, farmId, player = ChecklistPlayer.HOST)` with `observe()`, `setDeepestFloor`, the locked `stepDeepestFloor` (returns the floor written), `setDangerousMode`, `setTreasureCollected`, `toggleTreasure`; companion `DEEPEST_FLOOR_ID`, `DANGEROUS_MODE_ID`, `TREASURE_PREFIX`, `treasureId(floor)`, `state(rows)` and `internal fun lockFor(farmId)` over a process-wide `ConcurrentHashMap<Long, Mutex>`. `DailyDomainRegistrations.DOMAINS` gains `MINES_PREP` and `SKULL_LUCK`. `MonsterReach.MINES_DOMAIN` / `DEEPEST_FLOOR_ID` now equal `CaveGuideDomains.MINES` / `MinesProgress.DEEPEST_FLOOR_ID` (values unchanged).
- **Tests added.** `MinesProgressTest` (9): `domainRawValuesArePinned`, `storageShapes`, `deepestFloorClampsAndLowers`, `treasureCollectionPersistsPerFarm`, `twoStepsOnTwoThreadsBothLand`, `aSetDuringAStepIsNeverLost` (review of #346), `aWriteAfterASwitchToAFarmhandLandsOnTheFarm`, `notReachedYetReadsTheCaveGuidesDeepestFloor`, `theAppsDayAdvanceClearsTheCaveGuidesDailyDomains` (calls `DailyDomainRegistrations.registerAll()` first). `DailyDomainRegistrationsTest.theCaveGuidesPrepAndLuckAreDailyAndItsOtherDomainsAreNot` (1).
- **Evidence.** Targeted run after review round 1 (#346): BUILD SUCCESSFUL; `MinesProgressTest` 9/9, `DailyDomainRegistrationsTest` 3/3, `MonsterReachTest` 4/4. The full-suite figures below are from before review round 1 (round 1 changed only `MinesProgress.kt` and `MinesProgressTest.kt`; CI re-runs the whole suite). Validate in its two Gradle halves on this tree: `assembleDebug lintDebug performanceTest` BUILD SUCCESSFUL; `testDebugUnitTest verifyRoborazziDebug` BUILD SUCCESSFUL, 410 classes, 4041 tests, 0 failures (the first full run had one failure outside this ticket, `CoopPlayersTest.testAddingTheViewedPlayerHereIsReadAtOnce`: `ComparisonFailure: Dana, not a stale host expected:<[player-added-here]> but was:<[]>` at `CoopPlayersTest.kt:109`, under machine load; it passed on the re-run and touches no file here: a flake for the orchestrator to log); the four Python checks print ok (`Reference data ok`, `missing 0`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`).
- **The race test** (`twoStepsOnTwoThreadsBothLand`): its own in-memory database with a query callback that holds each `TrackerProgressDao.find` of `deepestFloor` (armed after the setup write) until both steppers have read or 1 s passes; two `MinesProgress` on two `FarmStore`s with `io = Dispatchers.IO`, each `stepDeepestFloor(+1)` submitted to a two-thread pool. With the lock the second read waits for the first write: 12. Lock removed (`withLock` → `run`): fails `a step was lost: both read 10 expected:<12> but was:<11>`. Read moved above the lock (the `slots` read before `lockFor(farmId).withLock`): fails with the same message.
- **Mutations** (each applied alone, the named test run, the file restored; all 11 killed):

  | # | Mutation | Killed by |
  |---|---|---|
  | M1 | `stepDeepestFloor` without the lock | `twoStepsOnTwoThreadsBothLand` (12 → 11) |
  | M2 | the read taken above the lock | `twoStepsOnTwoThreadsBothLand` (12 → 11) |
  | M3 | Dangerous off clears the text instead of `"false"` | `storageShapes` |
  | M4 | `setDeepestFloor` without the clamp | `deepestFloorClampsAndLowers` (`clamped on write` 120 → 121) |
  | M5 | `observe()` reads farm 1 whatever the farm | `treasureCollectionPersistsPerFarm` |
  | M6 | `mines` per-player in `ProgressScope` | `aWriteAfterASwitchToAFarmhandLandsOnTheFarm` (row under the farmhand), `domainRawValuesArePinned` |
  | M7 | `MonsterReach.DEEPEST_FLOOR_ID` a different slot | `notReachedYetReadsTheCaveGuidesDeepestFloor` |
  | M8 | `SKULL_LUCK` left out of `DOMAINS` | `theAppsDayAdvanceClearsTheCaveGuidesDailyDomains`, `DailyDomainRegistrationsTest.theCaveGuidesPrepAndLuckAreDailyAndItsOtherDomainsAreNot` |
  | R1 | `DANGEROUS_MODE_ID = "dangerous"` (review of #346: the test now pins the literal `"dangerousMode"`) | `storageShapes` (`expected:<true> but was:<null>`) |
  | R2 | `setDeepestFloor` outside the lock | `aSetDuringAStepIsNeverLost` (`the set was lost: 11`) |
  | R3 | `stepDeepestFloor` clamps only the sum (`clamp(stored + delta)`) | `deepestFloorClampsAndLowers` (stored 500, step −1: `expected:<119> but was:<120>`) |

- **A19.** The merge-base diff lists only the ticket's Files plus this ticket file.

### Notes for dependent tickets (checked against this branch)

- **ASV-563 (planner):** take `MinesState` (`deepestFloor` already clamped, `dangerousMode`, `treasureCollected: Set<Int>`); `MinesState.MAX_FLOOR` and `MinesState.clamp` are public. The planner half of iOS `testDeepestFloorClampsAtBothEnds` is yours.
- **ASV-564 (Mines home):** build `MinesProgress(store, farmId, ChecklistPlayer(coop))` so writes ask the viewed player at write time (A20); collect `observe()`. `stepUp` / `stepDown` call `stepDeepestFloor(+1 / -1)` (locked, fresh read, returns the floor written); `jumpToElevator` and the field call `setDeepestFloor` (clamps; locked too); the switch calls `setDangerousMode`. Each write's KDoc names it a check-off or an edit (S8).
- **ASV-565 / treasure list:** the box calls `toggleTreasure(floor)` (one `FarmStore.toggleCompleted` transaction, a check-off) or `setTreasureCollected(floor, on)`.
- **ASV-566:** `MinesState.clamp(floor)` is public in the companion.
- **ASV-568 / ASV-572:** use `CaveGuideDomains.MINES_PREP`, `SKULL_CAVERN`, `SKULL_LUCK`; both daily domains are already in `DailyDomainRegistrations.DOMAINS` (do not add them again). A test that advances the day calls `DailyDomainRegistrations.registerAll()` first.
- **ASV-575:** use `CaveGuideDomains.VOLCANO` and `CAVE_AREAS` (not daily).
- **ASV-590:** the lock is `MinesProgress.lockFor(farmId: Long): Mutex`, `internal` in the companion, keyed by farm id only (`mines` is shared), taken by `stepDeepestFloor` and `setDeepestFloor`; `MinesProgressTest`'s two race tests use their own database, not `RoomTestDb`.
