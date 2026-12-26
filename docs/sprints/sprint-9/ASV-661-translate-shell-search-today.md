# ASV-661: Translate the shell, the hubs, search and Today

| Status | Layer | Depends on |
|--------|-------|------------|
| done | ui | ASV-660; every Sprint 8 ticket merged |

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

- [x] `i18n/migrated/shell.txt` lists every package above and `L10nSourceTest` passes (it fails if one string is left unwrapped or untranslated).
- [x] `ShellL10nTest` sweeps every screen named above in pseudo and `de`: green, and it fails when one `tr(` in a drawn string is removed (close-out shows the run).
- [x] The same test has the `de` plural/positional case and the same-rows-as-English write case.
- [x] Test: with `de`, the tabs read "Heute", "Dorfbewohner", "Checklisten", "Farm", "Erkunden", and a hub row still opens its route.
- [x] `git diff` shows no golden change and no changed test assertion; `verifyRoborazziDebug` green.
- [x] Validate command green (`.claude/sprint-config.json`): CI `build` passed on the final head `440e24e9` of #413 (run 51551234768).

## Decisions taken by agents

| Decision | Why |
|---|---|
| This package set is one lane | Files are disjoint from every other migration ticket, so up to 5 run at once. |
| A search entry keeps its English title, subtitle and keywords and carries `DrawnText` (key and arguments), translated at draw | Matching and routing stay English, as on iOS |
| Today's season and the clock's AM/PM stay English | iOS does the same (`TodayViewModel.swift:218`, `:182`) |
| `Quarry Mine` and `Mutant Bug Lair` stay English | iOS does the same (`MonsterText.swift:17-18`) |
| Two new overlay strings (`i18n/android/shell.json`), `needs_review` | iOS has neither |
| No German screenshots | English goldens are unchanged; language goldens are ASV-669 |

## Close-out

### Commands and results (local, on this Mac)

| Command | Result |
|---|---|
| `verifyRoborazziDebug --tests` `*.l10n.*`, `*.search.*`, `*.today.*`, `*.widgets.*`, `*.reminders.*`, `*.ui.{shell,search,today,design,shops,explore,quests,checklists,villagers,farm}.*` | BUILD SUCCESSFUL; no golden changed |
| `assembleDebug lintDebug testDebugUnitTest --tests '*.l10n.*'` | BUILD SUCCESSFUL |
| `check_reference_data.py`, `check_item_images.py`, `sync_ios_content.py --check`, `build_v4_id_map.py --check`, `sync_ios_strings.py --check` | all pass |

The full validate command was not run locally (the Mac is shared and loaded); CI runs it.

### Tests added

`l10n/ShellL10nTest` (11). No existing test changed.

### Tests proven to fail

Each was broken once, then restored.

| Removed or broken | Failed |
|---|---|
| `tr` on Today's "Crops" title | `todayWithEverySection`, `todayBirthdaysAndPlaceholders` |
| `trc` on the tab titles | `tabStripAndHubs`, `aHubWithItsSearchUp`, `germanTabs_andAHubRowStillOpensItsRoute` |
| `trc` on a hub group | `tabStripAndHubs` |
| `trc` in Coming soon | `comingSoon` |
| `tr` on search's Cancel | `aHubWithItsSearchUp` |
| `tr` on the field's Clear | `searchMessagesAndField` |
| A result row drawing the English subtitle | `searchResultsOfEveryKind` |
| `tr` on "Today could not be loaded." | `todayBirthdaysAndPlaceholders` |
| `trn` on days left | `todayWithEverySection`, `germanPluralsAndPositions` |
| A goal row storing a translated kind | `checkOffsMadeInGermanWriteTheSameRowsAsInEnglish` |
| A translated search keyword | `anEnglishQueryFindsItsRowsInGerman_andOpensOne` |
| A hub row that opens nothing | `germanTabs_andAHubRowStillOpensItsRoute` |

### Left

- ASV-663: `ui/quests/QuestsRoutes.kt:101` passes `QuestsScreenStrings.TITLE` to `ComingSoonScreen`, which expects English; `SecretNoteSearchRow.title` is English and also drawn by the secret notes screens.
- ASV-665: `MonsterSearchProvider.AREAS` is now `L(…)`; the monsters screens translate it at draw.
- ASV-668: goal item titles and groups (`goals` package); `reminders/ReminderPlanner.kt:154-155` puts the now translated stock label in an English sentence; `widgets/WidgetSnapshot.kt:77` and `widgets/WidgetRefresher.kt:90` store translated text in widget state.
- ASV-673 / ASV-669: guide-data words that are also catalog keys ("Known from the start", skill names) are drawn in English in search rows.
