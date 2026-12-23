# ASV-665: Translate Skills, Perfection, Achievements, Equipment, Monsters and More

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-660; every Sprint 8 ticket merged |

**Parity row:** `docs/parity/MATRIX.md` → 6 languages
**iOS reference (at `034ccf35`):** catalogs `SkillsFeature`, `PerfectionFeature`, `AchievementsFeature`, `EquipmentFeature`, `MonstersFeature`, `MoreFeature`

## Scope

Migrate every visible and spoken string of these packages to `tr` / `trc` / `trn`, following ASV-660 "Rules every migration ticket follows" (English bytes unchanged; iOS key where iOS has the string; identity never translated; getters, not `const` or cached `val`; `trn` for counts). About 258 candidate literals at `d7b15b33` (upper bound; some are ids). Group name: `progress`.

Screens and surfaces: skills and mastery, Perfection and its lists and Next best step, achievements, equipment and compare weapons, monsters and kill goals, More, the feedback email and its alert.

- BACKLOG 11.6.2: Next best step's inline labels (`perfection/NextBestStep.kt`).
- The feedback email's subject and body: translate only what iOS translates (`MoreFeature` catalog); the diagnostics lines and the support address stay as they are.

**Files** (all under `app/src/main/java/com/pickledgames/stardewvalleyguide/`; the lane owns every file of these packages, including ones Sprint 8 added; listed are those with strings at `d7b15b33`): `achievements/{AchievementCounter,AchievementsModels,AchievementsRows}.kt`, `equipment/{CompareWeaponsModel,EquipmentCatalog,EquipmentPageModel,EquipmentRows,WeaponComparison}.kt`, `feedback/{FeedbackComposer,FeedbackMessage}.kt`, `monsters/{KillGoalsModel,MonsterDetailModel,MonsterListModel,MonsterText,MonstersRows}.kt`, `more/MoreModel.kt`, `perfection/{NextBestStep,PerfectionCalculator,PerfectionCounting,PerfectionListModels,PerfectionRows,PerfectionTrackers}.kt`, `skills/{MasteryListModel,SkillPageModel,SkillsRootModel,SkillsRows,SkillsText}.kt`, `ui/achievements/AchievementsRoutes.kt`, `ui/equipment/EquipmentRoutes.kt`, `ui/monsters/{MonsterDetailScreen,MonstersRoutes}.kt`, `ui/perfection/{PerfectionRoutes,PerfectionScreen}.kt`, `ui/skills/{SkillsRootScreen,SkillsRoutes}.kt`. New: `app/src/main/assets/i18n/android/progress.json`, `app/src/test/resources/i18n/{migrated,allow}/progress.txt`, `app/src/test/java/com/pickledgames/stardewvalleyguide/l10n/ProgressL10nTest.kt`. Existing tests: compile fixes only.

Packages owned (all files, listed in `i18n/migrated`): `skills`, `ui/skills`, `perfection`, `ui/perfection`, `achievements`, `ui/achievements`, `equipment`, `ui/equipment`, `monsters`, `ui/monsters`, `more`, `ui/more`, `feedback`, `settings`.

## Out of scope

- Packages owned by the other migration tickets (ASV-661 to 668); layout changes (ASV-673); multi-column lists (ASV-672).

## Acceptance criteria

- [ ] `i18n/migrated/progress.txt` lists every package above and `L10nSourceTest` passes (it fails if one string is left unwrapped or untranslated).
- [ ] `ProgressL10nTest` sweeps every screen named above in pseudo and `de`: green, and it fails when one `tr(` in a drawn string is removed (close-out shows the run).
- [ ] The same test has the `de` plural/positional case and the same-rows-as-English write case.
- [ ] Test: in `fr` the More screen is translated and the support address is unchanged.
- [ ] `git diff` shows no golden change and no changed test assertion; `verifyRoborazziDebug` green.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| This package set is one lane | Files are disjoint from every other migration ticket, so up to 5 run at once. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
