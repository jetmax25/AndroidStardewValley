# ASV-484: Port the crafting, shipping, secret note, monster and mastery diffs, and the farmhand diff

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-483 (`FarmImportDiff.kt`, `FarmImportDiffTest.kt`), ASV-482 (`CoopSaveRulesTest.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker); Co-op players, per-player/shared progress (farmhand diff)
**iOS reference (at `034ccf35`):** `Packages/SaveImport/Sources/SaveImport/FarmImportDiff.swift` (`CraftingImportKey` 25-40; `SaveMonsterName.slug` 52-74 with its aliases ("Dust Spirit" → `dust-sprite`); `KillsState` 178; `craftingDiff` 479 (learned and crafted, save is truth); `monstersDiff` 501 (kills summed by the name-to-slug rule); shipped collection items only; secret notes by number, journal scraps skipped; mastery by the game's skill index, none on a 1.5 save); `FarmhandImport.swift:9-100` (`KnownCoopPlayers` 9-30; `FarmhandImport.Status` 35-42 `new`, `existing(name)`, `removed`; `writes` 60-66; `make` 71-99: at most 64, a removed player never re-imported, per-player categories only); tests `FarmImportDiffTests.swift`, `CoopSaveRulesTests.swift` (diff half).

## Scope

- New `…/saveimport/TrackerImportDiff.kt`: `CraftingImportKey`, `SaveMonsterName`, the crafting, shipped, secret notes, monsters and mastery sub-diffs.
- New `…/saveimport/FarmhandImport.kt`: `KnownCoopPlayers`, `FarmhandImport`, `make(farmhands, known, empty, mapping)`.
- `…/saveimport/FarmImportDiff.kt` (after ASV-483): `make` calls the five sub-diffs.

## Out of scope

- Building the mapping and the known players from the store (ASV-477, ASV-480). Writing (478, 485, 480).

**Files:** new `…/saveimport/{TrackerImportDiff,FarmhandImport}.kt`; `…/saveimport/FarmImportDiff.kt`; `test/…/saveimport/FarmImportDiffTest.kt` (after ASV-483), `test/…/saveimport/CoopSaveRulesTest.kt` (diff cases, after ASV-482). About 450 lines.

## Acceptance criteria

- [ ] `FarmImportDiffTest` ports these `FarmImportDiffTests` cases by name: `testCraftingKeysLearnedAndCraftedAndSaveIsTruth`, `testShippedMapsCollectionItemsOnly`, `testSecretNotesByNumberAndJournalScrapsAreSkipped`, `testMonsterGoalKillsAreSummedByTheNameToSlugRule`, `testMasteryByTheGamesSkillIndexAndNotOnA15Save`; and `testApplyingTheDiffThenDiffingAgainIsEmpty` and `testApplyingOnlyTheSelectedCategories` (moved here from ASV-476), over all twelve categories. With ASV-476 and ASV-483, every one of the 29 `FarmImportDiffTests` cases is ported.
- [ ] `CoopSaveRulesTest` diff half: `testFarmhandDiffsCarryOnlyPerPlayerCategories`, `testARemovedPlayerIsNeverReimported`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
