# ASV-475: Collect a save's progress into a snapshot, for the host and each farmhand

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-474 |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** `Packages/SaveImport/Sources/SaveImport/SaveProgressCollector.swift` (the `SaveXMLEventSink` 4-8 riding ASV-474's pass; `Section` 24-32 in warning order: `CommunityCenter`, `LibraryMuseum`, `bundleData`, `mailReceived`, `fishCaught`, `cookingRecipes`, `recipesCooked`, `craftingRecipes`, `basicShipped`, `goldenWalnutsFound`, `collectedNutTracker`, `secretNotesSeen`, `friendshipData`, `specificMonstersKilled`, `achievements`, then the never-warned `bundles`, `areasComplete`, `museumPieces`, `Values`; `farmhandLimit = 64` 37; `playerRoot` 148-157: `SaveGame/player` (host), `SaveGame/farmhands/Farmer` (1.6), a pre-1.6 cabin's `…/indoors/farmhand`; `snapshot(header:)` 209-245 with the skip reasons; `build` 247-360: item ids qualified, flags trimmed to the slot count, hearts, roommate, mastery nil on 1.5 at 354-356); `SaveSnapshot.swift:7-125` (`SaveSnapshot`, `SaveFarmhand` 95, `SaveSkippedFarmhand.Reason` 110-119: `blankCabin`, `noUniqueMultiplayerID`, `duplicateID`, `overLimit`); `SaveProgressValues.swift` (`SaveItemID.normalise` 4-23 → `(O)<id>`, `SaveFriendshipStatus` 26-44, `SaveFriendship.hearts(points:)` 59-62 = points / 250 clamped 0–14, `SaveBundleSlot` 65, `SaveBundleDefinition` 80-130 with `isComplete(flags:)` 124); tests `SaveProgressRulesTests.swift`, `CoopSaveRulesTests.swift` (read half), `StardewValleyGuideTests/SaveImportProgressTests.swift`.

## Scope

Under `…/saveimport/`:

- `SaveSnapshot.kt`: `SaveSnapshot` (header, per-player sections, world sections read once: `bundleData`, `collectedNutTracker`, the `CommunityCenter` / `LibraryMuseum` locations told apart by their `xsi:type` attribute, `goldenWalnutsFound` at any depth; `warnings`, `unmappedKeys` as `field:raw`), `SaveFarmhand`, `SaveSkippedFarmhand` with the four reasons.
- `SaveProgressValues.kt`: `SaveItemId.normalise`, `SaveFriendshipStatus` (an unknown status kept as written), `SaveFriendship.hearts(points)`, `SaveBundleSlot`, `SaveBundleDefinition` (parse slots and the required count; an unparsable definition kept raw and listed unmapped), `isComplete(flags)`.
- `SaveProgressCollector.kt`: the event sink; player sections read relative to each player root; farmhands up to 64, skipped as iOS says; a missing section → a `missingSection` warning and its category is never touched (an **empty** section is no warning); `Married` + `RoommateMarriage=true` reads as roommate; `mastery` nil on a 1.5 save, 0 on a 1.6 save without the stat.
- `SaveFolderReader.snapshot(…)` (ASV-474's file, this ticket's addition): header and snapshot from the one pass.

## Out of scope

- Comparing with the farm (ASV-476), mapping to Android ids (477). Walnuts and achievements are read for the preview's information rows only.

**Files:** new `…/saveimport/{SaveSnapshot,SaveProgressValues,SaveProgressCollector}.kt`, `…/saveimport/SaveFolderReader.kt` (adds `snapshot`); new `test/…/saveimport/{SaveProgressRulesTest,SaveImportProgressTest,CoopSaveRulesTest}.kt` (`CoopSaveRulesTest` gets its read cases here; ASV-476 adds the diff cases). About 550 lines.

## Acceptance criteria

- [ ] `SaveProgressRulesTest` ports every `SaveProgressRulesTests` case by name: `testBareIdsQualifyAndQualifiedIdsAreKept`, `testAWordIdQualifiesAndAnUnusableKeyGoesToUnmappedKeysWithItsField`, `testHeartsAreQuarterThousandPointsFlooredAndClamped`, `testAnUnknownStatusIsKeptAsWritten`, `testABundleDefinitionParsesSlotsAndRequiredCount`, `testFourSlotsRequiredThreeCompleteWithThreeFlagsNotTwo`, `testAnUnparsableBundleDefinitionIsKeptRawAndListedUnmapped`, `testAnEmptySectionIsNoWarningAndAnAbsentOneIs`, `testMasteryIsNilOn15AndZeroOn16WithoutTheStat`, `testTheHeaderReadIsTheSameWithAndWithoutTheProgressPass`, `testBundleFlagsAreTrimmedToTheSlotCount`, `testRoommateMarriageReadsAsRoommate`.
- [ ] `SaveImportProgressTest` (fixtures) ports `SaveImportProgressTests` by name: `testThePCFixtureSnapshotEqualsItsWrittenValues`, `testTheHostSnapshotIsUnchangedOnEveryFixture`, `testTheMobileFixtureSnapshotEqualsPC`, `testV15BareIdsQualifyToTheSameKeysAsV16`, `testFriendshipPointsToHearts`, `testABundleWithFourSlotsRequiredThreeIsCompleteWithThreeFlags`, `testAMissingCommunityCenterYieldsEmptyBundlesAndAWarning`, `testIsJojaMemberOnlyWhenTheHostHasTheMailFlag`, `testGoldenWalnutsFoundIsReadUnderAnyParent`, `testAnAbsentSectionWarnsAndAnEmptyOneDoesNot`; `testATenMegabyteFarmFileSnapshotsInUnderFiveSeconds` (generated file, `performanceTest` if it must move; record).
- [ ] `CoopSaveRulesTest` read half: `testTheCoopSaveYieldsThreePlayersWithTheirOwnFriendshipAndFish`, `testWalnutsAndBundlesAreReadOnceAsShared`, `testTheHostSnapshotIgnoresFarmhands`, `testAFarmhandWithoutAnIdOrWithARepeatedIdIsSkipped`, `testTheFarmhandCapHoldsAndParsingStaysQuick`, `testAPre16CabinFarmhandImportsThroughTheUnchangedReader`; the co-op XML is built in the test from `pc16.farm.xml` as iOS builds it (`CoopSaveFixture`, `CoopSaveImportTests.swift` header comment from line 10: pc16's `<farmhands>` block replaced by Ben `111111`, Ana `222222` and one empty cabin; inline XML in `CoopSaveRulesTests.swift`), in a shared test helper `test/…/saveimport/CoopSaveFixture.kt`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
