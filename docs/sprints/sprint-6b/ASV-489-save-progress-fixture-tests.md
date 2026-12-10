# ASV-489: Pin the save snapshot on the fixtures: PC, mobile, 1.5 and a ten-megabyte farm

| Status | Layer | Depends on |
|--------|-------|------------|
| done | logic | ASV-488 (the collector and `SaveFolderReader.snapshot`), ASV-482 (`skippedFarmhands`: the `Decoy` case of `testTheHostSnapshotIsUnchangedOnEveryFixture`) |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** `StardewValleyGuide/StardewValleyGuideTests/SaveImportProgressTests.swift` (287 lines: the fixture snapshots against their written values, mobile against PC, 1.5 bare ids against 1.6, friendship points to hearts, a four-slot bundle needing three, a missing Community Center, Joja membership from the host's mail, walnuts under any parent, an absent versus an empty section, the ten-megabyte timing); fixtures `StardewValleyGuide/StardewValleyGuideTests/Fixtures/Saves/` (copied by ASV-474).

## Scope

- New `test/…/saveimport/SaveImportProgressTest.kt` over `app/src/test/resources/saves/` (ASV-474's copies): the expected snapshot values written out in the test, as iOS writes them, so a collector change that moves a value fails here.
- The ten-megabyte farm file is generated in the test (iOS generates it too); if the timing case must run apart, it goes to a `*PerformanceTest` class run by `performanceTest` (record which).
- This ticket never edits `SaveProgressCollector.kt` (ASV-482 owns it after ASV-488, and the two are unordered): a collector defect found while porting is reported to the orchestrator as a fix for the collector's current owner, and the failing fixture test is left out with its name recorded.

## Out of scope

- Farmhands (ASV-482 ports the co-op read tests). The diff (ASV-476 on).

**Files:** new `test/…/saveimport/SaveImportProgressTest.kt` (and `test/…/saveimport/SaveSnapshotPerformanceTest.kt` if the timing case moves). About 350 lines.

## Acceptance criteria

- [x] `SaveImportProgressTest` ports `SaveImportProgressTests` by name: `testThePCFixtureSnapshotEqualsItsWrittenValues`, `testTheHostSnapshotIsUnchangedOnEveryFixture`, `testTheMobileFixtureSnapshotEqualsPC`, `testV15BareIdsQualifyToTheSameKeysAsV16`, `testFriendshipPointsToHearts`, `testABundleWithFourSlotsRequiredThreeIsCompleteWithThreeFlags`, `testAMissingCommunityCenterYieldsEmptyBundlesAndAWarning`, `testIsJojaMemberOnlyWhenTheHostHasTheMailFlag`, `testGoldenWalnutsFoundIsReadUnderAnyParent`, `testAnAbsentSectionWarnsAndAnEmptyOneDoesNot`, `testATenMegabyteFarmFileSnapshotsInUnderFiveSeconds` (generated file; record whether it moved under `performanceTest`). Evidence: the ten iOS cases above are in `SaveImportProgressTest` (11 run, 0 failed, with the Android-only `aFarmhandsGoldenWalnutsFoundIsLeftOut`); the timing case moved to `SaveSnapshotPerformanceTest` (1 run, 0 failed, 0.13 s locally).
- [x] No test reads the iOS repo (`SaveFixtures` reads `app/src/test/resources/saves/` only). Validate command green (see Close-out).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) The fixture tests are their own ticket, after the collector. About 290 iOS lines. | Plan review of #204 (round 2, finding 3): with the collector they ported about 1,050 lines. The collector ticket (ASV-488) is covered by the inline-XML rules tests; these pin it on the real fixtures. |
| The timing case `testATenMegabyteFarmFileSnapshotsInUnderFiveSeconds` moved to the new `SaveSnapshotPerformanceTest` (run by `./gradlew performanceTest`), with iOS's whole-snapshot equality and its 5 s limit; a 60 s JUnit timeout guards a hang. | ASV-109: wall-clock checks stay out of `testDebugUnitTest`; the precedent is `SaveImportHeaderPerformanceTest`. |
| Fixtures are read through the folder form `SaveFolderReader.snapshot(folderName, entries)` (iOS `snapshot(ofFixture:)`, folder `Mira_413298771`); edited texts through `SaveImportReader.read(items)` with the farm file picked on its own (iOS `snapshot(saveGameInfo: nil, farmFile:)`). The folder helper and `FOLDER_NAME` live in `SaveFixtures.kt` (shared by the unit and performance classes). | Orchestrator note: read as production does; one loader for both classes. |
| `testTheHostSnapshotIsUnchangedOnEveryFixture` and `testTheMobileFixtureSnapshotEqualsPC` compare whole snapshots, as iOS; the mobile check still holds because both fixtures carry and skip the `Decoy` farmhand. | iOS's assertions. |
| Android additions to the iOS cases (assertions only, no case renamed): the whole `SaveFixtures.pcHeader`; bundles 98 (Farm location) and 99 (nested Community Center) absent; `(O)999` and `Kent` absent from the host; `farmhands = []` and `skippedFarmhands = [Decoy, NO_UNIQUE_MULTIPLAYER_ID]` on pc16; the host-unchanged loop asserts which fixtures carry the decoy (pc16, mobile16, v15) and that meadowlands16 has no farmhand and no skipped one; v14's refusal names `1.4.5`. | Orchestrator note: pin what earlier reviews found unpinned; a leak names itself instead of failing a whole-map diff. |
| Android-only case `aFarmhandsGoldenWalnutsFoundIsLeftOut`: pc16 with `<goldenWalnutsFound>77</goldenWalnutsFound>` in the decoy (before the save's own 12 in document order): the host reads 12 whether the decoy is skipped or imported (an id added); the imported farmhand's snapshot has 0; with the save's own count removed, 0 and `MissingSection("goldenWalnutsFound")`. | ASV-482 closed ASV-488's note (a farmhand's walnuts are excluded); no fixture had a farmhand walnut count. `CoopSaveRulesTest.testWalnutsAndBundlesAreReadOnceAsShared` (ASV-482) pins the rule too, with a farmhand's 99 after the host; this case adds the decoy before the host's count and the farmhand's own snapshot (corrected by ASV-549). |
| `coop16` is not pinned here. | `CoopSaveRulesTest.theCommittedCoopSaveIsTheFixture` (ASV-482) pins it. |
| No `runBlocking` in either class: the readers are synchronous. | Nothing to wrap in `withTimeout`. |

## Close-out

- Files: new `test/…/saveimport/SaveImportProgressTest.kt` (11 cases), new `test/…/saveimport/SaveSnapshotPerformanceTest.kt` (1 case), `test/…/saveimport/SaveFixtures.kt` (adds `FOLDER_NAME` and `snapshot(name)`), this ticket. No production file changed.
- No collector defect found: every iOS assertion holds on Android unedited.
- Divergences from iOS: none in values. The timing case lives in a `*PerformanceTest` class (ASV-109); Kotlin `Set`s and `Map`s compare as Swift's do (unordered).
- Mutation proof (`app/build/asv489/mutate.py` + `run.sh`, throwaway, not committed): each mutation applied to `SaveProgressCollector.kt`, `SaveImportProgressTest` run, the file restored and `cmp`'d byte-identical with a pristine copy; `git status` clean on `app/src/main` after.

| Mutation | Result |
|---|---|
| Museum id `(O)60` dropped (`id != "(O)60"` added to the museum read) | `testThePCFixtureSnapshotEqualsItsWrittenValues`, `testV15BareIdsQualifyToTheSameKeysAsV16` fail |
| Farm bundle 98 counted (the Farm location's children matched as the Community Center's) | `testThePCFixtureSnapshotEqualsItsWrittenValues`, `testAMissingCommunityCenterYieldsEmptyBundlesAndAWarning` fail |
| Decoy not skipped (the `NO_UNIQUE_MULTIPLAYER_ID` branch removed) | `testThePCFixtureSnapshotEqualsItsWrittenValues`, `testTheHostSnapshotIsUnchangedOnEveryFixture`, `aFarmhandsGoldenWalnutsFoundIsLeftOut` fail |
| A farmhand's walnuts read (`player?.isHost != false` removed from the walnut rule) | `aFarmhandsGoldenWalnutsFoundIsLeftOut` fails (and `CoopSaveRulesTest.testWalnutsAndBundlesAreReadOnceAsShared`, which pinned it first; noted by ASV-549) |
| Bundle flags not trimmed to the slot count | `testThePCFixtureSnapshotEqualsItsWrittenValues`, `testABundleWithFourSlotsRequiredThreeIsCompleteWithThreeFlags` fail |

- Validate: `./gradlew assembleDebug testDebugUnitTest verifyRoborazziDebug lintDebug` and `./gradlew performanceTest` (`--no-daemon -Dorg.gradle.jvmargs=-Xmx4g -Pkotlin.daemon.jvmargs=-Xmx4g`) and the four Python checks green locally.
