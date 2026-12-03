# ASV-489: Pin the save snapshot on the fixtures: PC, mobile, 1.5 and a ten-megabyte farm

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-488 (the collector and `SaveFolderReader.snapshot`), ASV-482 (`skippedFarmhands`: the `Decoy` case of `testTheHostSnapshotIsUnchangedOnEveryFixture`) |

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

- [ ] `SaveImportProgressTest` ports `SaveImportProgressTests` by name: `testThePCFixtureSnapshotEqualsItsWrittenValues`, `testTheHostSnapshotIsUnchangedOnEveryFixture`, `testTheMobileFixtureSnapshotEqualsPC`, `testV15BareIdsQualifyToTheSameKeysAsV16`, `testFriendshipPointsToHearts`, `testABundleWithFourSlotsRequiredThreeIsCompleteWithThreeFlags`, `testAMissingCommunityCenterYieldsEmptyBundlesAndAWarning`, `testIsJojaMemberOnlyWhenTheHostHasTheMailFlag`, `testGoldenWalnutsFoundIsReadUnderAnyParent`, `testAnAbsentSectionWarnsAndAnEmptyOneDoesNot`, `testATenMegabyteFarmFileSnapshotsInUnderFiveSeconds` (generated file; record whether it moved under `performanceTest`).
- [ ] No test reads the iOS repo. Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) The fixture tests are their own ticket, after the collector. About 290 iOS lines. | Plan review of #204 (round 2, finding 3): with the collector they ported about 1,050 lines. The collector ticket (ASV-488) is covered by the inline-XML rules tests; these pin it on the real fixtures. |

## Close-out

(Implementer fills.)
