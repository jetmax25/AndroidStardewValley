# ASV-476: Port the import diff and the farmhand diff

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-475 |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker); Co-op players, per-player/shared progress (farmhand diff)
**iOS reference (at `034ccf35`):** `Packages/SaveImport/Sources/SaveImport/FarmImportDiff.swift` (`ImportCategory` 10-21: `date, farmType, communityCenter, museum, fish, cooking, friendship, crafting, shipped, secretNotes, monsters, mastery`, `perPlayer` 18-20; `CraftingImportKey` 25-40; `SaveMonsterName.slug` 52-74 with its aliases ("Dust Spirit" → `dust-sprite`); `SaveImportMapping` 120-165; `CategoryState` 167, `KillsState` 178, `FriendshipState` 189, `CurrentFarmState` 206-248; `FarmImportChange` 250, `ImportInformation` 265 (walnuts, achievements: information only), `CategoryDiff` 271, `FarmImportDiff.make` 340-412: "save is truth" per covered category, un-completing only keys some save id can reach; `itemDiff` 420, `communityCenterDiff` 436-470 (slot signatures 526-556; an unmatched or unparsable bundle sets `remixedBundles` and is listed "Remixed bundles aren't imported yet: X", `remixedEntry` 432), `craftingDiff` 479, `monstersDiff` 501, `friendshipDiff` 562-600 (hearts capped 14 for the spouse, 10 otherwise; a roommate is never dated); `CurrentFarmState.applying` 602-660, the pure model of an apply); `FarmhandImport.swift:9-100` (`KnownCoopPlayers` 9-30; `FarmhandImport.Status` 35-42 `new`, `existing(name)`, `removed`; `writes` 60-66; `make` 71-99: at most 64, removed never re-imported, per-player categories only); tests `FarmImportDiffTests.swift`, `CoopSaveRulesTests.swift` (diff half).

## Scope

Under `…/saveimport/`, pure Kotlin (no `FarmStore`, no `GuideData`: the mapping and the current state are inputs; ASV-477 builds them):

- `FarmImportDiff.kt`: `ImportCategory` (raw values as iOS), `CraftingImportKey`, `SaveMonsterName`, `SaveFarmDate`, `MappedSlot`, `MappedBundle`, `SaveImportMapping`, the state types, `FarmImportChange`, `ImportInformation`, `CategoryDiff`, `FarmImportDiff.make(current, incoming, mapping)`, and `CurrentFarmState.applying(diff, categories)`. The route follows the host's `JojaMember` mail flag; an unrecognised farm type is no change; quality is part of a Community Center match; money slots match by gold.
- `FarmhandImport.kt`: `KnownCoopPlayers`, `FarmhandImport`, `make(farmhands, known, empty, mapping)`.
- The diff's keys are opaque strings to this ticket: ASV-477's mapping decides them (Android's ASV-008 ids, README decision 5), so the tests here use iOS's fixture mapping (`FarmImportDiffTests.swift` builds its own) translated to Kotlin.

## Out of scope

- Building the mapping from the tables and reading the farm (ASV-477); writing (478); the preview's words (479).

**Files:** new `…/saveimport/{FarmImportDiff,FarmhandImport}.kt`; new `test/…/saveimport/FarmImportDiffTest.kt`, `test/…/saveimport/CoopSaveRulesTest.kt` (diff cases added after ASV-475's). About 600 lines.

## Acceptance criteria

- [ ] `FarmImportDiffTest` ports every `FarmImportDiffTests` case by name: `testFishSaveIsTruth`, `testMuseumAndCookingSaveIsTruthAndUnknownIdsAreUnmapped`, `testAKeyNoSaveIdMapsToIsNeverUncompleted`, `testAMissingSectionLeavesItsCategoryUntouched`, `testDateAndFarmTypeChange`, `testAnUnrecognisedFarmTypeIsNoChange`, `testStandardBundlesMapFlagsToSlotKeys`, `testSlotsArePairedByItemNotPosition`, `testANonStandardBundleSetsRemixedAndIsUnmapped`, `testQualityIsPartOfTheMatch`, `testMoneySlotsMatchByGold`, `testAStandardSaveClearsRemixedAndOnlyMatchedSlotsUncomplete`, `testRouteFollowsJojaMembershipAndUnparsedBundleDataIsListed`, `testABundleThatFailsToParseSetsRemixedBundles`, `testFriendshipHeartsSpouseAndDating`, `testRoommateIsSpouseEngagedIsDatingDivorcedIsNeither`, `testAVillagerAbsentFromTheSaveIsClearedVisiblyInTheDiff`, `testAnEngagedRoommateIsNeverToCompleteSoAReimportIsEmpty`, `testUnparsedFriendshipEntriesAreUnmapped`, `testUnparsedBundleProgressEntriesAreUnmapped`, `testCraftingKeysLearnedAndCraftedAndSaveIsTruth`, `testShippedMapsCollectionItemsOnly`, `testSecretNotesByNumberAndJournalScrapsAreSkipped`, `testMonsterGoalKillsAreSummedByTheNameToSlugRule`, `testMasteryByTheGamesSkillIndexAndNotOnA15Save`, `testWalnutsAreInformationalOnly`, `testAchievementsAreInformationalOnly`, `testApplyingTheDiffThenDiffingAgainIsEmpty`, `testApplyingOnlyTheSelectedCategories`.
- [ ] `CoopSaveRulesTest` diff half: `testFarmhandDiffsCarryOnlyPerPlayerCategories`, `testARemovedPlayerIsNeverReimported`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) The diff is pure and key-agnostic; Android ids enter only through the mapping (ASV-477). | Lets the iOS diff tests port unchanged and keeps ASV-008's persisted ids in one place. |

## Close-out

(Implementer fills.)
