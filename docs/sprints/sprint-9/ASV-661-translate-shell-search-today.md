# ASV-661: Translate the shell, the hubs, search and Today

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-660; every Sprint 8 ticket merged |

**Parity row:** `docs/parity/MATRIX.md` → 6 languages
**iOS reference (at `034ccf35`):** catalogs `AppShell`, `CoreUI`, `TodayFeature`, `SearchFeature`

## Scope

Migrate every visible and spoken string of these packages to `tr` / `trc` / `trn`, following ASV-660 "Rules every migration ticket follows" (English bytes unchanged; iOS key where iOS has the string; identity never translated; getters, not `const` or cached `val`; `trn` for counts). About 353 candidate literals at `d7b15b33` (upper bound; some are ids). Group name: `shell`.

Screens and surfaces: the tab strip and four hubs, Coming soon, co-op switcher, global search and its results, Today.

- `ShellTab.title` and hub row titles (`ui/shell/ShellHubs.kt`): keep the English as identity (`L("…")`), translate at draw; the tabs use table `AppShell`.
- BACKLOG 8.2.4 (Today strings) and 8.4.6 (search subtitles). Search matching stays English.

**Files** (all under `app/src/main/java/com/pickledgames/stardewvalleyguide/`; the lane owns every file of these packages, including ones Sprint 8 added; listed are those with strings at `d7b15b33`): `search/{CoreSearchEntities,SearchStrings,SearchViewModel}.kt`, `search/providers/{AchievementsSearchProvider,AnimalSearchProvider,BuildingsSearchProvider,CraftingSearchProvider,FestivalSearchProvider,HeartEventsSearchProvider,MachineSearchProvider,MonsterSearchProvider,ProgressSearchRows,QuestsSearchProvider,SecretNotesSearchProvider,ShopsSearchProvider,SkillsSearchProvider,WorldSearchRows}.kt`, `today/{FarmTodayDataSource,TodaySnapshot,TodayStrings}.kt`, `ui/search/SearchRouting.kt`, `ui/shell/{ContentPackApplier,ShellHubs,StardewShell}.kt`, `ui/sprites/{SpriteIndex,SpriteResolver}.kt`. New: `app/src/main/assets/i18n/android/shell.json`, `app/src/test/resources/i18n/{migrated,allow}/shell.txt`, `app/src/test/java/com/pickledgames/stardewvalleyguide/l10n/ShellL10nTest.kt`. Existing tests: compile fixes only.

Packages owned (all files, listed in `i18n/migrated`): `ui/shell`, `ui/search`, `ui/today`, `ui/sprites`, `search`, `today` (not `ui/design`: ASV-660).

## Out of scope

- Packages owned by the other migration tickets (ASV-661 to 668); layout changes (ASV-673); multi-column lists (ASV-672).

## Acceptance criteria

- [ ] `i18n/migrated/shell.txt` lists every package above and `L10nSourceTest` passes (it fails if one string is left unwrapped or untranslated).
- [ ] `ShellL10nTest` sweeps every screen named above in pseudo and `de`: green, and it fails when one `tr(` in a drawn string is removed (close-out shows the run).
- [ ] The same test has the `de` plural/positional case and the same-rows-as-English write case.
- [ ] Test: with `de`, the tabs read "Heute", "Dorfbewohner", "Checklisten", "Farm", "Erkunden", and a hub row still opens its route.
- [ ] `git diff` shows no golden change and no changed test assertion; `verifyRoborazziDebug` green.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| This package set is one lane | Files are disjoint from every other migration ticket, so up to 5 run at once. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
