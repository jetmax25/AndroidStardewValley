# ASV-483: Port the Community Center and friendship import diffs

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-476 (`FarmImportDiff.kt`, `FarmImportDiffTest.kt`) |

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

- [x] `FarmImportDiffTest` ports these `FarmImportDiffTests` cases by name: `testStandardBundlesMapFlagsToSlotKeys`, `testSlotsArePairedByItemNotPosition`, `testANonStandardBundleSetsRemixedAndIsUnmapped`, `testQualityIsPartOfTheMatch`, `testMoneySlotsMatchByGold`, `testAStandardSaveClearsRemixedAndOnlyMatchedSlotsUncomplete`, `testRouteFollowsJojaMembershipAndUnparsedBundleDataIsListed`, `testABundleThatFailsToParseSetsRemixedBundles`, `testUnparsedBundleProgressEntriesAreUnmapped`, `testFriendshipHeartsSpouseAndDating`, `testRoommateIsSpouseEngagedIsDatingDivorcedIsNeither`, `testAVillagerAbsentFromTheSaveIsClearedVisiblyInTheDiff`, `testAnEngagedRoommateIsNeverToCompleteSoAReimportIsEmpty`, `testUnparsedFriendshipEntriesAreUnmapped`.
- [x] ASV-476's nine cases (its eight iOS ports and its one Android-only `applying` case) still pass unchanged.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) One file per sub-diff. | Each later ticket edits only its own file plus one call line in `make`. |
| (ASV-483) The second box read "ASV-476's ten cases"; it now reads nine. | ASV-476 merged nine cases (#266): eight iOS ports and the Android-only `applyingOnlyTheSelectedCategoryLeavesTheOthersUntouched`. All nine are untouched in this diff and pass. |
| (ASV-483) `make` is not edited. Its two private stubs keep their coverage gates and now call the new files' `internal` top-level functions: `communityCenterDiff` calls `communityCenterImportDiff` (the bundle work, iOS 436-469) and `CategoryDiff.withRoute` (iOS `make` 361-363); `friendshipDiff` calls `friendshipImportDiff` (iOS 562-596). `slotKeys` and `remixedEntry` are `internal` too, as iOS's are. The stubs' `@Suppress("UNUSED_PARAMETER")` is gone and the comment over the stub block is reworded. | ASV-476's decision: each ticket fills its own function. A later ticket (ASV-484) edits only its own stubs. |
| (ASV-483) The remix words live in `CommunityCenterImportDiff.kt` as the public top-level constant `REMIXED_BUNDLES_NOTE = "Remixed bundles aren't imported yet"` (iOS `FarmImportDiff.remixedBundlesNote`, the same text); an entry is `"$REMIXED_BUNDLES_NOTE: <name>"`. It is a Kotlin constant, not a string resource. | Its only writer is the Community Center diff, which is pure Kotlin with no `Context`; ASV-479's `displayName(unmapped:)` tells a remixed entry by this prefix, so the writer and the reader must share one value. The other languages are sprint 9's (D9): the constant is then the one place to change. |
| (ASV-483) The route rule, as iOS `make` 356-365: with `mailReceived` but without `CommunityCenter` or `bundleData`, the diff is the route change alone (no bundle is matched, no flag read, `remixedBundles` kept, nothing listed); with the section but without the mail, the bundle work alone. The route change is first in `changed`, before `RemixedBundles`. | iOS behaviour. iOS tests only the order (`testRouteFollowsJojaMembershipAndUnparsedBundleDataIsListed`), so two Android-only cases cover the two halves: `aSaveWithTheMailButNoCommunityCenterSectionCarriesTheRouteChangeOnly` (run once per missing section) and `aSaveWithoutTheMailKeepsTheFarmsRouteAndStillDoesTheBundleWork`. |
| (ASV-483) Hearts: `SaveFriendship.hearts` (0…14) is capped again at `SaveFriendship.MAX_HEARTS` (14) for the spouse or roommate and at 10 (`MAX_HEARTS_UNMARRIED`, private to `FriendshipImportDiff.kt`) for anyone else, whatever the status. One Android-only case, `heartsAboveTenAreCappedForAnyoneButTheSpouseAndACappedFarmIsUpToDate`, covers a divorced and an engaged villager above 10, a spouse below 14, and the re-import being empty. | iOS `friendshipDiff` 586-587. iOS's own case covers only a dating villager at 11 and a spouse at 14. |
| (ASV-483) Order is Kotlin's `sorted()` (by UTF-16 code unit) where iOS uses Swift's `sorted()`. | The same order for the game's villager names, bundle names and the snapshot's keys (ASCII); they could differ only on names outside the game's. |
| (ASV-483) About 615 added lines (122 + 62 new production lines, 9 net in `FarmImportDiff.kt`, 422 in the test) against the planned about 480. | The seventeen cases at one argument per line; the three Android-only cases are about 90 of them. |

## Close-out

- **Files:** new `app/src/main/java/com/pickledgames/stardewvalleyguide/saveimport/CommunityCenterImportDiff.kt` (`REMIXED_BUNDLES_NOTE`, `remixedEntry`, `communityCenterImportDiff`, `CategoryDiff.withRoute`, `slotKeys`, the private slot signature); new `…/saveimport/FriendshipImportDiff.kt` (`friendshipImportDiff`); `…/saveimport/FarmImportDiff.kt` (the bodies of the two stubs and the comment over them; `make` untouched); `app/src/test/java/com/pickledgames/stardewvalleyguide/saveimport/FarmImportDiffTest.kt` (the fourteen named cases with iOS's values, three Android-only cases, the `bundle` helper); this ticket. No other file touched.
- **Evidence:** `FarmImportDiffTest` 26/26 pass (ASV-476's nine, the fourteen ports, three Android-only). The full CI validate command (`assembleDebug testDebugUnitTest verifyRoborazziDebug lintDebug`, then `performanceTest`, the Robolectric download check and the four Python checks) green locally.
- **Mutation proofs** (each applied alone, `FarmImportDiffTest` run, the file restored byte-for-byte; every one failed the run):
  1. `FriendshipImportDiff.kt`, the cap for anyone but the spouse removed (`else MAX_HEARTS_UNMARRIED` → `else SaveFriendship.MAX_HEARTS + MAX_HEARTS_UNMARRIED`): `testFriendshipHeartsSpouseAndDating` and `heartsAboveTenAreCappedForAnyoneButTheSpouseAndACappedFarmIsUpToDate` failed.
  2. The spouse capped at 10 too: `testFriendshipHeartsSpouseAndDating`, `testRoommateIsSpouseEngagedIsDatingDivorcedIsNeither` and `heartsAboveTenAreCapped…` failed.
  3. `CommunityCenterImportDiff.kt`, the route change appended instead of put first (`listOf(Route) + changed` → `changed + listOf(Route)`): `testRouteFollowsJojaMembershipAndUnparsedBundleDataIsListed` failed.
  4. `FarmImportDiff.kt`, the mail alone doing the bundle work (`if (ccCovered)` → `if (ccCovered || mailCovered)`): `aSaveWithTheMailButNoCommunityCenterSectionCarriesTheRouteChangeOnly` failed.
  5. `FarmImportDiff.kt`, the route written without `mailReceived` (`if (mailCovered)` → `if (mailCovered || ccCovered)`): `aSaveWithoutTheMailKeepsTheFarmsRouteAndStillDoesTheBundleWork` failed.
  6. Quality dropped from the slot signature: `testQualityIsPartOfTheMatch` failed.
  7. A roommate allowed to be dated (`courting && id !in mapping.roommates` → `courting || id in mapping.roommates`): `testAnEngagedRoommateIsNeverToCompleteSoAReimportIsEmpty` failed.
  8. Standard bundles the save does not hold un-completed (`current.communityCenter.done.intersect(reachable) - done` → `current.communityCenter.done - done`): `testAStandardSaveClearsRemixedAndOnlyMatchedSlotsUncomplete` failed.
  9. Slots paired by position: `testSlotsArePairedByItemNotPosition` failed.
  10. An unparsed definition listed but not making the save remixed: `testABundleThatFailsToParseSetsRemixedBundles` and `testRouteFollowsJojaMembershipAndUnparsedBundleDataIsListed` failed.
- **Divergence from iOS:** none in behaviour. The sort order note and the constant's home are in Decisions.
- **For ASV-484:** the stubs it fills are `craftingDiff`, `shippedDiff`, `secretNotesDiff`, `monstersDiff` and `masteryDiff` in `FarmImportDiff.kt`, each already holding its gate; `flagDiff` is `internal` on the companion. The friendship and Community Center categories now write real changes, so `testApplyingTheDiffThenDiffingAgainIsEmpty` can run over them: `applying` already handles `Route`, `RemixedBundles`, `Hearts`, `Spouse` and the dating set. The test file has the `bundle(key, value)` helper and a shared `springCrops` definition.
- **For ASV-479:** tell a remixed entry with `startsWith(REMIXED_BUNDLES_NOTE)` (package `saveimport`).
