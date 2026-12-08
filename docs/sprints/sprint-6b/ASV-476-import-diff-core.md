# ASV-476: Port the import diff's core: categories, state, date and type, and the fish, museum and cooking diffs

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-475 |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** `Packages/SaveImport/Sources/SaveImport/FarmImportDiff.swift` (`ImportCategory` 10-21: `date, farmType, communityCenter, museum, fish, cooking, friendship, crafting, shipped, secretNotes, monsters, mastery`, `perPlayer` 18-20; `SaveImportMapping` 120-165; `CategoryState` 167; `CurrentFarmState` 206-248; `FarmImportChange` 250; `ImportInformation` 265 (walnuts, achievements: information only); `CategoryDiff` 271; `FarmImportDiff.make` 340-412: "save is truth" per covered category, un-completing only keys some save id can reach; `itemDiff` 420; `CurrentFarmState.applying` 602-635, the pure model of an apply); tests `FarmImportDiffTests.swift`.

## Scope

Under `…/saveimport/`, pure Kotlin (no `FarmStore`, no `GuideData`: the mapping and the current state are inputs; ASV-477 and ASV-493 build them):

- `FarmImportDiff.kt`: `ImportCategory` (raw values as iOS), `SaveFarmDate`, `SaveImportMapping` (every field iOS declares, including the Community Center, friendship, crafting, monster and mastery fields that ASV-483 and ASV-484 fill), the state types, `FarmImportChange`, `ImportInformation`, `CategoryDiff`, `FarmImportDiff.make(current, incoming, mapping)` with the date, farm-type (an unrecognised type is no change), fish, museum and cooking diffs (`itemDiff`), and `CurrentFarmState.applying(diff, categories)`. `make` calls one function per remaining category; until ASV-483 and ASV-484 fill them they return "no change", so every later ticket edits only its own sub-diff.
- The diff's keys are opaque strings here: ASV-477's mapping decides them (Android's ASV-008 ids, README decision 5), so the tests use iOS's fixture mapping (`FarmImportDiffTests.swift` builds its own) translated to Kotlin.

## Out of scope

- The Community Center and friendship sub-diffs (ASV-483); crafting, shipped, secret notes, monsters, mastery and the farmhand diff (ASV-484). Building the mapping (477), writing (478), the preview's words (479).

**Files:** new `…/saveimport/FarmImportDiff.kt`; new `test/…/saveimport/FarmImportDiffTest.kt`. About 450 lines (see Decisions).

## Acceptance criteria

- [x] `FarmImportDiffTest` ports these `FarmImportDiffTests` cases by name: `testFishSaveIsTruth`, `testMuseumAndCookingSaveIsTruthAndUnknownIdsAreUnmapped`, `testAKeyNoSaveIdMapsToIsNeverUncompleted`, `testAMissingSectionLeavesItsCategoryUntouched`, `testDateAndFarmTypeChange`, `testAnUnrecognisedFarmTypeIsNoChange`, `testWalnutsAreInformationalOnly`, `testAchievementsAreInformationalOnly`. (`testApplyingTheDiffThenDiffingAgainIsEmpty` and `testApplyingOnlyTheSelectedCategories` are ASV-484's, over all twelve categories.)
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) The diff is pure and key-agnostic; Android ids enter only through the mapping (ASV-477). | Lets the iOS diff tests port unchanged and keeps ASV-008's persisted ids in one place. |
| (Planning) Split in three (476 core, 483 Community Center and friendship, 484 trackers and farmhands) along iOS's sub-diff functions. | Plan review of #204 (finding 10): about 1,350 lines in one ticket. |
| (Planning) `testApplyingTheDiffThenDiffingAgainIsEmpty` and `testApplyingOnlyTheSelectedCategories` (about 65 iOS lines) move to ASV-484, which runs them over every category; this ticket ports about 575 iOS lines (`FarmImportDiff.swift` 1-24, 77-177, 206-431, 472-478, 599-641 about 400, test helpers 75, eight cases about 100). | Plan review of #204 (round 3, finding 3). |
| (ASV-476) Each ASV-483 / ASV-484 sub-diff function (`communityCenterDiff`, `friendshipDiff`, `craftingDiff`, `shippedDiff`, `secretNotesDiff`, `monstersDiff`, `masteryDiff`) holds its category's coverage gate (iOS `make`'s section checks: null = no entry) and returns an empty `CategoryDiff` when covered. The Community Center's route change (iOS `make` 361-363) is inside `communityCenterDiff`, so ASV-483 ports it there. | Each later ticket edits only its own function, `make` stays untouched; a covered stub writes nothing (`isEmpty`), so no applied state differs from iOS for the ported categories. Until ASV-483/484 land, a covered category shows an empty diff where iOS shows its changes: the stubs are not shipped behind any screen (the preview is ASV-479+). |
| (ASV-476) `remixedBundlesNote` (iOS 298-299, `String(localized:)`) and `journalScrapIndex` (414-416) are left to their only callers, ASV-483 (Community Center) and ASV-484 (secret notes). `CraftingImportKey` and `SaveMonsterName` (iOS 23-74) are ASV-484's, outside this ticket's line ranges. | No unused constant here; the remix words are user-facing copy whose home (a resource or a constant) is the preview ticket's call with ASV-483. |
| (ASV-476) Kotlin shapes: `ImportCategory` is an enum with `raw` (iOS raw values, same `allCases` order); `FarmImportChange` and `ImportInformation` are sealed classes; `CurrentFarmState.applying` returns a copy; `FarmImportDiff.make` is on the companion; `get(category)` is the subscript. `FarmImportChange.Hearts(to = null)` removes the entry, as Swift's `dict[id] = nil`. | Idiomatic Kotlin for the same values; equality is by value as iOS `Equatable`. |
| (ASV-476) About 680 lines in all (417 in `FarmImportDiff.kt`, 260 in `FarmImportDiffTest.kt`) against the planned about 450: over the estimate. `flagDiff` is ported now (iOS 472-477) as `internal`, so ASV-484's `TrackerImportDiff.kt` can call it. | The ported iOS line ranges are the planned ones; the excess is Kotlin's one-argument-per-line formatting of the fixture mapping and the state types, and the seven stub functions with their coverage gates. |
| (ASV-476, review of #266) `applying`'s parameter is named `categories`, as iOS's `categories:` label, so ASV-484 calls it by name. One Android-only test, `applyingOnlyTheSelectedCategoryLeavesTheOthersUntouched`, covers selection until ASV-484 ports iOS's `testApplyingOnlyTheSelectedCategories`. | Review of #266. |

## Close-out

- **Files:** new `app/src/main/java/com/pickledgames/stardewvalleyguide/saveimport/FarmImportDiff.kt` (`ImportCategory` with `perPlayer`, `SaveFarmDate`, `MappedSlot`, `MappedBundle`, `SaveImportMapping` with every iOS field, `CategoryState`, `KillsState`, `FriendshipState`, `CurrentFarmState` with `applying`, `FarmImportChange`, `ImportInformation`, `CategoryDiff`, `FarmImportDiff.make` with the date, farm-type, museum, fish and cooking diffs (`itemDiff`), `flagDiff`, and one stub per ASV-483 / ASV-484 category); new `app/src/test/java/com/pickledgames/stardewvalleyguide/saveimport/FarmImportDiffTest.kt` (the eight named cases, iOS's fixture mapping translated, plus one Android-only `applying` selection case). No other file touched.
- **Missing sections** come from `incoming.warnings.filterIsInstance<SaveParseWarning.MissingSection>()` (the snapshot's progress warnings, not the header's), as iOS `incoming.warnings`.
- **Evidence:** `FarmImportDiffTest` 9/9 pass; the full CI validate command (`assembleDebug testDebugUnitTest verifyRoborazziDebug lintDebug`, then `performanceTest` and the four Python checks) green locally.
- **Mutation proofs** (each applied to `FarmImportDiff.kt`, the test run, then the file restored byte-for-byte):
  1. Fish ignores its missing section (`if ("fishCaught" !in missing)` → `if (true)`): `testAMissingSectionLeavesItsCategoryUntouched` failed, `FISH expected null, but was: CategoryDiff(toUncomplete=[A], …)`.
  2. An unrecognised farm type reported as a change (`header.farmType?.let` → `(header.farmType ?: SaveFarmType.MEADOWLANDS).let`): `testAnUnrecognisedFarmTypeIsNoChange` failed, `expected null, but was: CategoryDiff(changed=[FarmType(from=STANDARD, to=MEADOWLANDS)])`.
  3. `itemDiff` un-completes keys no save id reaches (`state.done.intersect(reachable) - done` → `state.done - done`): `testAKeyNoSaveIdMapsToIsNeverUncompleted` failed, `expected:<[A]> but was:<[A, Legacy Fish]>`.
  4. `applying` ignores the selection (the `if (category !in categories) continue` line deleted): `applyingOnlyTheSelectedCategoryLeavesTheOthersUntouched` failed, `fish is not selected expected:<[A]> but was:<[C]>`.
  5. `applying` drops the fish part (`ImportCategory.FISH -> farm.copy(fish = farm.fish.applied(part))` → `ImportCategory.FISH -> farm`): the same test failed, `expected:<[C]> but was:<[A]>`.
- **Divergence from iOS:** none in behaviour for the ported categories; the stubbed categories are recorded in Decisions.
