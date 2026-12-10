# ASV-562: Store the deepest Mines floor, dangerous mode and opened chests, and make the prep checks and today's luck daily

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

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

- [ ] `MinesProgressTest.domainRawValuesArePinned`: the six strings, six distinct values, each `ProgressScope.of(...) == SHARED`.
- [ ] `MinesProgressTest.storageShapes`: dangerous absent = false; on writes text `"true"`, off writes `"false"`; deepest 64 writes int 64 in slot `deepestFloor`; treasure 90 writes flag `treasure.90`; domains `mines` and `minesPrep`.
- [ ] `MinesProgressTest.deepestFloorClampsAndLowers` (the progress half of iOS `testDeepestFloorClampsAtBothEnds`, `MinesPlannerTests.swift:36`; the planner half is ASV-563's): 121 reads 120, −3 reads 0, 77 then 12 reads 12.
- [ ] `MinesProgressTest.treasureCollectionPersistsPerFarm`: farm 1's floor 40 chest, deepest 37 and dangerous mode are not seen on farm 2; back on farm 1 they are; clearing the chest empties the set.
- [ ] `MinesProgressTest.twoStepsOnTwoThreadsBothLand`: two `stepDeepestFloor(+1)` from 10 on **two real threads** (a store with `io = Dispatchers.IO`, never `RoomTestDb.io`), gated so both read before either writes when unlocked, end at 12; the test fails with the lock removed or the read moved above the lock (close-out records how).
- [ ] `MinesProgressTest.aWriteAfterASwitchToAFarmhandLandsOnTheFarm`: with co-op on and a farmhand viewed, `setDeepestFloor(30)` stores on `playerId ""` (`ProgressScope.HOST`), and the host reads 30.
- [ ] `MinesProgressTest.notReachedYetReadsTheCaveGuidesDeepestFloor`: `MonsterReach.observe` for `metal-head` (Mines floors 81–119 only) is not reached at 0, reached after `setDeepestFloor(81)`, not reached after `setDeepestFloor(80)`.
- [ ] `MinesProgressTest.theAppsDayAdvanceClearsTheCaveGuidesDailyDomains`: after `FarmStore.advanceDay` (`farm/FarmStore.kt:160`) a `minesPrep` flag and a `skullLuck` flag are gone, a `minesPrep` text stays, and the `mines` deepest floor stays.
- [ ] `DailyDomainRegistrationsTest.theCaveGuidesPrepAndLuckAreDailyAndItsOtherDomainsAreNot` (iOS `testRegisterDailyCoversLuckOnly` and `testTheCoordinatorRegistersTheCaveGuidesDailyDomains`): `minesPrep` and `skullLuck` are in `DailyDomains.all` after app start; `mines`, `skullCavern`, `volcano`, `caveAreas` are not.
- [ ] Every test here that advances the day calls `DailyDomainRegistrations.registerAll()` first (`farm/DailyDomainRegistrations.kt:16`; as `DailyDomainRegistrationsTest` does), so `FarmStore.advanceDay` knows `minesPrep` and `skullLuck` as daily domains.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 190 iOS lines: `MinesProgress.swift` 99, four domain lines, three `MinesPlannerTests` cases about 45, two `SkullCavernProgressTests` cases 17, three AppShell / app cases about 40. | Budget. |
| The two iOS cases about registration are one Android case: Android registers in one list (`DailyDomainRegistrations`), not in a feature function and a coordinator. | No `CaveGuideDomains.registerDaily` call site to test apart from the list. |
| `DailyDomainRegistrations.kt` and its test are shared files; no other sprint-7b ticket edits them. | One owner per file per stage; the orchestrator checks sprint 7a does not edit them in the same stage. |
| Treasure toggles use `FarmStore.toggleCompleted` (one transaction) rather than iOS's read-then-set. | Same result; LANES rule 2 (a toggle of a value read first). |
| The iOS check-off / edit split (the treasure box a check-off, the stepper and switch edits) is not ported: Android has no check-off hook until S8. Comments on the write functions say which is which, for S8. | BACKLOG 8.3.6, 10.5.1. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
