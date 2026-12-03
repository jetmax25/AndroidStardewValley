# ASV-476: Port the import diff's core: categories, state, date and type, and the fish, museum and cooking diffs

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-475 |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** `Packages/SaveImport/Sources/SaveImport/FarmImportDiff.swift` (`ImportCategory` 10-21: `date, farmType, communityCenter, museum, fish, cooking, friendship, crafting, shipped, secretNotes, monsters, mastery`, `perPlayer` 18-20; `SaveImportMapping` 120-165; `CategoryState` 167; `CurrentFarmState` 206-248; `FarmImportChange` 250; `ImportInformation` 265 (walnuts, achievements: information only); `CategoryDiff` 271; `FarmImportDiff.make` 340-412: "save is truth" per covered category, un-completing only keys some save id can reach; `itemDiff` 420; `CurrentFarmState.applying` 602-660, the pure model of an apply); tests `FarmImportDiffTests.swift`.

## Scope

Under `…/saveimport/`, pure Kotlin (no `FarmStore`, no `GuideData`: the mapping and the current state are inputs; ASV-477 and ASV-493 build them):

- `FarmImportDiff.kt`: `ImportCategory` (raw values as iOS), `SaveFarmDate`, `SaveImportMapping` (every field iOS declares, including the Community Center, friendship, crafting, monster and mastery fields that ASV-483 and ASV-484 fill), the state types, `FarmImportChange`, `ImportInformation`, `CategoryDiff`, `FarmImportDiff.make(current, incoming, mapping)` with the date, farm-type (an unrecognised type is no change), fish, museum and cooking diffs (`itemDiff`), and `CurrentFarmState.applying(diff, categories)`. `make` calls one function per remaining category; until ASV-483 and ASV-484 fill them they return "no change", so every later ticket edits only its own sub-diff.
- The diff's keys are opaque strings here: ASV-477's mapping decides them (Android's ASV-008 ids, README decision 5), so the tests use iOS's fixture mapping (`FarmImportDiffTests.swift` builds its own) translated to Kotlin.

## Out of scope

- The Community Center and friendship sub-diffs (ASV-483); crafting, shipped, secret notes, monsters, mastery and the farmhand diff (ASV-484). Building the mapping (477), writing (478), the preview's words (479).

**Files:** new `…/saveimport/FarmImportDiff.kt`; new `test/…/saveimport/FarmImportDiffTest.kt`. About 450 lines.

## Acceptance criteria

- [ ] `FarmImportDiffTest` ports these `FarmImportDiffTests` cases by name: `testFishSaveIsTruth`, `testMuseumAndCookingSaveIsTruthAndUnknownIdsAreUnmapped`, `testAKeyNoSaveIdMapsToIsNeverUncompleted`, `testAMissingSectionLeavesItsCategoryUntouched`, `testDateAndFarmTypeChange`, `testAnUnrecognisedFarmTypeIsNoChange`, `testWalnutsAreInformationalOnly`, `testAchievementsAreInformationalOnly`, `testApplyingTheDiffThenDiffingAgainIsEmpty`, `testApplyingOnlyTheSelectedCategories` (the last two over the categories this ticket diffs; ASV-484 re-runs them over all twelve).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) The diff is pure and key-agnostic; Android ids enter only through the mapping (ASV-477). | Lets the iOS diff tests port unchanged and keeps ASV-008's persisted ids in one place. |
| (Planning) Split in three (476 core, 483 Community Center and friendship, 484 trackers and farmhands) along iOS's sub-diff functions. | Plan review of #204 (finding 10): about 1,350 lines in one ticket. |

## Close-out

(Implementer fills.)
