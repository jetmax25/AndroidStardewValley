# ASV-665: Translate Skills, Perfection, Achievements, Equipment, Monsters and More

| Status | Layer | Depends on |
|--------|-------|------------|
| done | ui | ASV-660; every Sprint 8 ticket merged |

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

- [x] `i18n/migrated/progress.txt` lists every package above and `L10nSourceTest` passes (it fails if one string is left unwrapped or untranslated).
- [x] `ProgressL10nTest` sweeps every screen named above in pseudo and `de`: green, and it fails when one `tr(` in a drawn string is removed (close-out shows the run).
- [x] The same test has the `de` plural/positional case and the same-rows-as-English write case.
- [x] Test: in `fr` the More screen is translated and the support address is unchanged.
- [x] `git diff` shows no golden change and no changed test assertion; `verifyRoborazziDebug` green.
- [x] Validate command green (`.claude/sprint-config.json`): CI `build` passed on the final head `3d59be76` of #418 (run 51574485290).

## Decisions taken by agents

| Decision | Why |
|---|---|
| This package set is one lane | Files are disjoint from every other migration ticket, so up to 5 run at once. |
| No `trn` in this group: counted lines use iOS's `%@` keys with positional arguments | iOS has no plural key for any of these strings; the `de` case checks a four-argument positional sentence. |
| Stay English, as iOS: "Quarry Mine", "Mutant Bug Lair", equipment's "Ginger Island" badge, the Shipping list's season names, both feedback subjects, the diagnostics and item-report lines, the "or" in "Leads to …" | iOS leaves each unlocalized (file:line in `i18n/allow/progress.txt`). |
| Bar titles of Monsters and Perfection are `tr` calls in this group, not the hub row's title | The hub rows belong to ASV-663; same key, same English. |
| Overlay keys: the five "… could not be loaded." rows and the Contact footer with "Android version" | iOS has no such rows, and says "iOS version". All `needs_review`. |
| Equipment summaries and section titles are still built when the catalog loads | The catalog lives in a screen's view model, which ASV-660 clears on a language change. |
| Identity literals that are also titles (table names, `EquipmentCollection.key`, stat keys) are `id:` allow entries | They feed tags and saved keys and stay English. |
| "%@ to go" reads the same for one kill left as for many | iOS has one `%@` key for it and no plural. |
| `Perfection` and `Slingshot` are allowed only by the sweeps that draw those guide names (`progress-names`), and the island badge only by the equipment sweeps (`progress-island`) | As plain entries of `progress.txt` they hid an untranslated screen title, slingshot kind and island word from both checks. |
| `FeedbackMessage.body`: two line breaks moved into their own literals | The allow file cannot hold a line break; the bytes are the same. |

## Close-out

**Added:** `l10n/ProgressL10nTest` (16 tests), `i18n/migrated/progress.txt`, `i18n/allow/progress{,-names,-island}.txt`, `assets/i18n/android/progress.json`.

**Runs (local, Robolectric):**

- `verifyRoborazziDebug` filtered to this group's packages plus `l10n`, `ui/checklists`, `ui/design`, `today`, `search`, `goals`: `BUILD SUCCESSFUL` (before the merge of `origin/master`).
- After the merge (with ASV-661 and ASV-662): `testDebugUnitTest` for `l10n`, `ui/checklists`, `monsters`, `ui/monsters`, `ui/perfection`, with `assembleDebug lintDebug`: `BUILD SUCCESSFUL`.
- Data and translation checks (`check_reference_data.py`, `check_item_images.py`, `sync_ios_content.py --check`, `build_v4_id_map.py --check`, `sync_ios_strings.py --check`): pass.
- The full validate command was not run locally; CI runs it.

**Proven to fail (behaviour broken, run, restored):**

| Test | Break | Failure |
|---|---|---|
| `skills` | "Farmer level" unwrapped | left over `Farmer level 0` |
| `perfection` | "Overall (tracked categories)" unwrapped | left over the header |
| `achievements` | "Requirement" unwrapped | left over `Requirement` |
| `equipmentRootAndLists` | the owned line unwrapped | left over `0 / 62 owned` |
| `equipmentPages` | "Stats" unwrapped | left over `Stats` |
| `compareWeapons` | the prompt unwrapped | left over the prompt |
| `monsters` | "Cancel" in Set kills unwrapped | left over `Cancel` |
| `moreAndItsAlerts` | "Copy Address" unwrapped | left over `Copy Address` |
| `loadFailedRows` | the Skills failure row unwrapped | timed out waiting for the translated row |
| `perfection`, `loadFailedRows`, `L10nSourceTest` | the bar title `tr("Perfection")` unwrapped | left over `Perfection`; source: `PerfectionScreen.kt:126` |
| `perfection`, `L10nSourceTest` | the overall card's `tr("Perfection")` unwrapped | left over `Perfection`; source: `PerfectionScreen.kt:131` |
| `aSlingshotPage_…`, `L10nSourceTest` | the slingshot kind unwrapped | left over `Slingshot`; source: `EquipmentCatalog.kt:272` |
| `perfection` | the Shipping list's "Ginger Island" unwrapped | left over `Island` |
| `skills` (level 10 page) | "Choose %@" unwrapped | the level 10 pass leaves the card's words untranslated |
| `aComputedAchievement` | the computed note unwrapped | timed out waiting for it |
| `theAlertForAReportedItem_…` | the Subject line unwrapped | left over `Subject:` |
| `frenchMoreIsTranslated_…` | "Sound effects" unwrapped | no `Effets sonores` on screen |
| `japaneseMasteryRow_…` | "%@ of %@ claimed" unwrapped | timed out waiting for `5中0受け取り済み` |
| `germanKillGoal_…` | the card's spoken label back to English interpolation | timed out waiting for the German label |
| `aCheckOffInGerman…` | a kill step one larger when the language is not English | rows differ (`intValue` 10 and 11) |

The first `equipmentPages` waited on the entry's name, which the bar draws before the page loads, and passed with "Stats" unwrapped; every detail page now waits for something in its body.

**Positional order:** no German sentence of this group reorders its arguments; the Japanese "%@ of %@ claimed" does and is asserted as drawn.

**After the review:** `testDebugUnitTest` for `l10n` run again; the full validate command is CI's.

**Left open:** overlay rows need review; long German text was not inspected on a device (ASV-673).
