# ASV-305: Type the skills tables, and store levels, professions and mastery as iOS does

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Skills, professions, mastery
**iOS reference (at `034ccf35`):** `Packages/GuideData/Sources/GuideData/GDSkills.swift:5-106` (Skills, Professions, Mastery, SkillRules), `GDMachines.swift:186` (`ProfessionModifiers`), `GDCrop.swift:126` (`GrowthModifiers`), `PipelineGuideDataLoader.swift:336-359`; `Packages/SkillsFeature/Sources/SkillsFeature/SkillsProgress.swift:9-92` (levels, farmer level, choose / un-choose), `SkillsText.swift:18-61` (figure, relation, locked and respec texts); `Packages/FarmStorage/Sources/FarmStorage/TrackerProgress.swift:28-84` (`skillLevel`, `mastery`, `ProfessionToggle` 30 raw ids, `artisan` and `tiller` first, text `on`), `ProgressScope.swift:55-62`; tests `SkillsFeatureTests/SkillsProgressTests.swift`.

## Scope

Under `…/skills/` (new package):

- `SkillsRows.kt`: `SkillRow`, `ProfessionRow` (id, name, skillId, level, parentId, inGameOrder, effect, percent, maxHealthBonus), `MasteryRow` (id, name, inGameOrder, effect, toolName), `SkillRulesRow` (respecCostGold, respecSourcePage, masteryRequiredSkillLevel), `ProfessionModifierRow`, `GrowthModifierRow`, typed with `GuideData.typedTable` (`Skills`, `Professions`, `Mastery`, `SkillRules`, `ProfessionModifiers`, `GrowthModifiers`).
- `ProfessionToggle.kt`: the 30 persisted ids in iOS order (`TrackerProgress.swift:64-70`); a test asserts they equal the table's ids.
- `SkillsProgress.kt`: domains `skillLevel` (int; clamp 0…10; 0 stored as absent), `professionToggles` (text `on` / absent), `mastery` (completed, a check-off), each per-player with a test on `ProgressScope.of`; `farmerLevel = (Σ clamp(level) + 0 luck) / 2` rounded down; choose: a level-10 profession also chooses its parent and clears its sibling, a level-5 one clears the other level-5 and that one's children; un-choose: a level-5 clears its children, a level-10 keeps its parent; lowering a level never clears a profession (`SkillsProgress.swift:19, 35-92`). Multi-row choose/un-choose writes run under one `Mutex` with a read inside it; a test with two concurrent opposite choices fails without it.
- `SkillsText.kt`: card figure (own `percent` "+N%", else its `ProfessionModifiers` row, else Agriculturist's growth "N% faster"; plus ", +N max health"), relations "Leads to A or B" / "Needs Tiller", locked texts, the Statue of Uncertainty line with the cost from `SkillRules` ("10,000g").

## Out of scope

- Models and screens (ASV-306…308). Save import (S6). Co-op switch (S6): the host player. The search provider (exists, `search/providers/SkillsSearchProvider.kt`).

## Acceptance criteria

- [x] `SkillsProgressTest`: ports every `SkillsProgressTests` case by name (`testFarmerLevelIsHalfTheSumRoundedDown`, `testTheLevelIsAClampedValueAndZeroIsNoValue`, `testChoosingRancherAfterTillerAndArtisanClearsBoth`, `testALevel10ChoiceSetsItsParentAndClearsItsSiblingAndTheOtherBranch`, `testUnchoosingALevel5ClearsItsChildrenAndALevel10KeepsItsParent`, `testChoosingAndLevelsFireNoCheckOffAndTheMasteryBoxDoes`, `testLevelsProfessionsAndMasteryOnFarmAAreAbsentOnFarmB`, `testTheBundledProfessionsAreTheToggleIds`); the lock test.
- [x] `SkillsTextTest`: ports `testACardsFigureComesFromTheTables` and `testTheStatueLineReadsTheRespecCostFromData`.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| `choose` / `unchoose` compute iOS's write list in iOS's order (`choosePlan`, `unchoosePlan`), then, under the `Mutex`, read the stored toggles and write only the toggles whose stored text differs from the last planned value. | The ticket asks for a read inside the lock; writing only the diff gives the same end state as iOS's unconditional writes (a stray non-`on` text is still cleared) with fewer Room writes. |
| The lock is per `SkillsProgress` instance; a screen group shares one instance (A14). | Same shape as `QuestsListModel.writes`; ASV-306's holder owns the one instance. |
| "Check-off" on Android = a completion flag (no ad hook exists): `testChoosingAndLevelsFireNoCheckOffAndTheMasteryBoxDoes` asserts no row holds a completion until the mastery box, then only `mastery/farming`. | iOS counts `setCompleted` / `toggle` calls through a wrapper store; `FarmStore` is final, and the completion slot is what those calls write. |
| `SkillsText` also carries `needs("Tiller")` (iOS writes it inline in `SkillsViewModels.swift:139`) and the root summary / level / locked texts from `SkillsText.swift`. | The ticket's Scope names "Needs Tiller" and the locked texts; one home for the words. |
| Added `SkillsRowsTest` (table orders, drops, joins) and `SkillsFixtures` (iOS `SkillsFixtures`) beside the two named tests. | Rows are typed in this ticket; the fixture numbers (77 %, 12,345g) prove where a figure comes from. |

## Close-out

Done. Files: `…/skills/{SkillsRows,ProfessionToggle,SkillsProgress,SkillsText}.kt` (new); tests under `test/…/skills/`. About 450 lines.

Tests: `SkillsProgressTest` (12: the 8 iOS cases by name, domains pinned + per-player via `ProgressScope.of`, toggle id order, a farmhand's own rows, the lock test), `SkillsTextTest` (4), `SkillsRowsTest` (3). The lock test (`twoConcurrentOppositeChoicesLeaveOneBranch`) was run with `writes.withLock` replaced by `run`: it failed (`SkillsProgressTest.kt:216`, both branches chosen) and passes with the lock.
