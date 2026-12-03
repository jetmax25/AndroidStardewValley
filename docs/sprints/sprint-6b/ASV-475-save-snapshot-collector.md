# ASV-475: Collect a save's progress into a snapshot: the host's sections and the world's

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-474 |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** `Packages/SaveImport/Sources/SaveImport/SaveProgressCollector.swift` (the `SaveXMLEventSink` 4-8 riding ASV-474's pass; `Section` 24-32 in warning order: `CommunityCenter`, `LibraryMuseum`, `bundleData`, `mailReceived`, `fishCaught`, `cookingRecipes`, `recipesCooked`, `craftingRecipes`, `basicShipped`, `goldenWalnutsFound`, `collectedNutTracker`, `secretNotesSeen`, `friendshipData`, `specificMonstersKilled`, `achievements`, then the never-warned `bundles`, `areasComplete`, `museumPieces`, `Values`; `playerRoot` 148-157 for the host root `SaveGame/player`; `build` 247-360: item ids qualified, flags trimmed to the slot count, hearts, roommate, mastery nil on 1.5 at 354-356); `SaveSnapshot.swift:7-125` (`SaveSnapshot`; the farmhand types `SaveFarmhand` 95 and `SaveSkippedFarmhand.Reason` 110-119 are declared here so ASV-482 adds no type file); `SaveProgressValues.swift` (`SaveItemID.normalise` 4-23 → `(O)<id>`, `SaveFriendshipStatus` 26-44, `SaveFriendship.hearts(points:)` 59-62 = points / 250 clamped 0–14, `SaveBundleSlot` 65, `SaveBundleDefinition` 80-130 with `isComplete(flags:)` 124); tests `SaveProgressRulesTests.swift`, `StardewValleyGuideTests/SaveImportProgressTests.swift`.

## Scope

Under `…/saveimport/`:

- `SaveSnapshot.kt`: `SaveSnapshot` (header; the host's per-player sections; world sections read once: `bundleData`, `collectedNutTracker`, the `CommunityCenter` / `LibraryMuseum` locations told apart by their `xsi:type` attribute, `goldenWalnutsFound` at any depth; `warnings`; `unmappedKeys` as `field:raw`), plus the farmhand types `SaveFarmhand` and `SaveSkippedFarmhand` with the four reasons (`blankCabin`, `noUniqueMultiplayerID`, `duplicateID`, `overLimit`), filled by ASV-482.
- `SaveProgressValues.kt`: `SaveItemId.normalise`, `SaveFriendshipStatus` (an unknown status kept as written), `SaveFriendship.hearts(points)`, `SaveBundleSlot`, `SaveBundleDefinition` (slots and the required count; an unparsable definition kept raw and listed unmapped), `isComplete(flags)`.
- `SaveProgressCollector.kt`: the event sink; the host's player sections read relative to `SaveGame/player`; the world sections; a missing section → a `missingSection` warning and its category is never touched (an **empty** section is no warning); `Married` + `RoommateMarriage=true` reads as roommate; `mastery` nil on a 1.5 save, 0 on a 1.6 save without the stat. The player-root function is shaped so ASV-482 only adds the farmhand roots.
- `SaveFolderReader.snapshot(…)` (ASV-474's file; this ticket adds it): header and snapshot from the one pass.

## Out of scope

- Farmhands (ASV-482: their roots, the cap and skip reasons, the co-op fixture). Comparing with the farm (ASV-476), mapping (477). Walnuts and achievements are read for the preview's information rows only.

**Files:** new `…/saveimport/{SaveSnapshot,SaveProgressValues,SaveProgressCollector}.kt`, `…/saveimport/SaveFolderReader.kt` (adds `snapshot`, after ASV-474); new `test/…/saveimport/{SaveProgressRulesTest,SaveImportProgressTest}.kt`. About 500 lines.

## Acceptance criteria

- [ ] `SaveProgressRulesTest` ports every `SaveProgressRulesTests` case by name: `testBareIdsQualifyAndQualifiedIdsAreKept`, `testAWordIdQualifiesAndAnUnusableKeyGoesToUnmappedKeysWithItsField`, `testHeartsAreQuarterThousandPointsFlooredAndClamped`, `testAnUnknownStatusIsKeptAsWritten`, `testABundleDefinitionParsesSlotsAndRequiredCount`, `testFourSlotsRequiredThreeCompleteWithThreeFlagsNotTwo`, `testAnUnparsableBundleDefinitionIsKeptRawAndListedUnmapped`, `testAnEmptySectionIsNoWarningAndAnAbsentOneIs`, `testMasteryIsNilOn15AndZeroOn16WithoutTheStat`, `testTheHeaderReadIsTheSameWithAndWithoutTheProgressPass`, `testBundleFlagsAreTrimmedToTheSlotCount`, `testRoommateMarriageReadsAsRoommate`.
- [ ] `SaveImportProgressTest` (fixtures) ports `SaveImportProgressTests` by name: `testThePCFixtureSnapshotEqualsItsWrittenValues`, `testTheHostSnapshotIsUnchangedOnEveryFixture`, `testTheMobileFixtureSnapshotEqualsPC`, `testV15BareIdsQualifyToTheSameKeysAsV16`, `testFriendshipPointsToHearts`, `testABundleWithFourSlotsRequiredThreeIsCompleteWithThreeFlags`, `testAMissingCommunityCenterYieldsEmptyBundlesAndAWarning`, `testIsJojaMemberOnlyWhenTheHostHasTheMailFlag`, `testGoldenWalnutsFoundIsReadUnderAnyParent`, `testAnAbsentSectionWarnsAndAnEmptyOneDoesNot`; `testATenMegabyteFarmFileSnapshotsInUnderFiveSeconds` (generated file; under `performanceTest` if it must move; record which).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) Split from the farmhand half (ASV-482) for size; the farmhand types live in `SaveSnapshot.kt` here so ASV-482 edits only the collector. | Plan review of #204 (finding 10): about 1,200 lines in one ticket. |

## Close-out

(Implementer fills.)
