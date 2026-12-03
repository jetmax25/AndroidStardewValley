# ASV-483: Port the Community Center and friendship import diffs

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-476 (`FarmImportDiff.kt`, `FarmImportDiffTest.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** `Packages/SaveImport/Sources/SaveImport/FarmImportDiff.swift` (`MappedSlot` / `MappedBundle` in `SaveImportMapping` 120-165; `remixedEntry` 432; `communityCenterDiff` 436-470 with the slot signatures 526-556: an unmatched or unparsable bundle sets `remixedBundles` and is listed "Remixed bundles aren't imported yet: X"; quality is part of a match; money slots match by gold; the route follows the host's `JojaMember` mail flag; `FriendshipState` 189; `friendshipDiff` 562-600: hearts capped 14 for the spouse, 10 otherwise, a roommate never dated, a villager absent from the save cleared visibly); tests `FarmImportDiffTests.swift`.

## Scope

- New `…/saveimport/CommunityCenterImportDiff.kt`: the slot pairing by item (not position), quality and gold matching, the remixed rule and its unmapped line, the route rule; on a standard save `remixedBundles` is cleared and only matched slots un-complete.
- New `…/saveimport/FriendshipImportDiff.kt`: spouse, hearts and dating with iOS's caps and rules; unparsed entries listed as unmapped.
- `…/saveimport/FarmImportDiff.kt` (after ASV-476): `make` calls the two sub-diffs in place of their "no change" stubs.

## Out of scope

- Crafting, shipped, secret notes, monsters, mastery and the farmhand diff (ASV-484). Writing (478).

**Files:** new `…/saveimport/{CommunityCenterImportDiff,FriendshipImportDiff}.kt`; `…/saveimport/FarmImportDiff.kt`; `test/…/saveimport/FarmImportDiffTest.kt` (after ASV-476). About 480 lines.

## Acceptance criteria

- [ ] `FarmImportDiffTest` ports these `FarmImportDiffTests` cases by name: `testStandardBundlesMapFlagsToSlotKeys`, `testSlotsArePairedByItemNotPosition`, `testANonStandardBundleSetsRemixedAndIsUnmapped`, `testQualityIsPartOfTheMatch`, `testMoneySlotsMatchByGold`, `testAStandardSaveClearsRemixedAndOnlyMatchedSlotsUncomplete`, `testRouteFollowsJojaMembershipAndUnparsedBundleDataIsListed`, `testABundleThatFailsToParseSetsRemixedBundles`, `testUnparsedBundleProgressEntriesAreUnmapped`, `testFriendshipHeartsSpouseAndDating`, `testRoommateIsSpouseEngagedIsDatingDivorcedIsNeither`, `testAVillagerAbsentFromTheSaveIsClearedVisiblyInTheDiff`, `testAnEngagedRoommateIsNeverToCompleteSoAReimportIsEmpty`, `testUnparsedFriendshipEntriesAreUnmapped`.
- [ ] ASV-476's ten cases still pass unchanged.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) One file per sub-diff. | Each later ticket edits only its own file plus one call line in `make`. |

## Close-out

(Implementer fills.)
