# ASV-305: Type the skills tables, and store levels, professions and mastery as iOS does

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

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

- [ ] `SkillsProgressTest`: ports every `SkillsProgressTests` case by name (`testFarmerLevelIsHalfTheSumRoundedDown`, `testTheLevelIsAClampedValueAndZeroIsNoValue`, `testChoosingRancherAfterTillerAndArtisanClearsBoth`, `testALevel10ChoiceSetsItsParentAndClearsItsSiblingAndTheOtherBranch`, `testUnchoosingALevel5ClearsItsChildrenAndALevel10KeepsItsParent`, `testChoosingAndLevelsFireNoCheckOffAndTheMasteryBoxDoes`, `testLevelsProfessionsAndMasteryOnFarmAAreAbsentOnFarmB`, `testTheBundledProfessionsAreTheToggleIds`); the lock test.
- [ ] `SkillsTextTest`: ports `testACardsFigureComesFromTheTables` and `testTheStatueLineReadsTheRespecCostFromData`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/skills/{SkillsRows,ProfessionToggle,SkillsProgress,SkillsText}.kt` (new); tests under `test/…/skills/`. About 450 lines.
