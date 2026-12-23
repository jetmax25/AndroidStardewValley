# ASV-666: Translate the Cave Guide and Ginger Island

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-660; every Sprint 8 ticket merged |

**Parity row:** `docs/parity/MATRIX.md` → 6 languages
**iOS reference (at `034ccf35`):** catalogs `CaveGuideFeature`, `IslandFeature`

## Scope

Migrate every visible and spoken string of these packages to `tr` / `trc` / `trn`, following ASV-660 "Rules every migration ticket follows" (English bytes unchanged; iOS key where iOS has the string; identity never translated; getters, not `const` or cached `val`; `trn` for counts). About 296 candidate literals at `d7b15b33` (upper bound; some are ids). Group name: `explore`.

Screens and surfaces: cave guide root, Mines home, floor browser, treasure, resource finder, prep checklist, Skull Cavern and kit, Volcano, Forge, secret areas; island root, parrots, field office, journal scraps, trader.

- `caveguide/SkullCavernModel.kt` picks lines by the prefix `Explosives:`: carry a flag or keep the match on the English key (rule 3).
- `island/WalnutTrackerModel.kt` groups by label: group by the English key.

**Files** (all under `app/src/main/java/com/pickledgames/stardewvalleyguide/`; the lane owns every file of these packages, including ones Sprint 8 added; listed are those with strings at `d7b15b33`): `caveguide/{CaveAreaTables,CaveAreasText,FloorBrowserModel,ForgeModel,MinesFloorRow,MinesHomeModel,MinesProgress,MinesTables,PrepChecklistModel,ResourceFinderModel,SecretAreasModel,SkullCavernModel,SkullCavernRunPlanner,TreasureListModel,VolcanoModel}.kt`, `island/{FieldOfficeModel,IslandProgress,IslandTables,IslandText,IslandTraderModel,JournalScrapsModel,ParrotUnlocksModel,WalnutTrackerModel}.kt`, `ui/caveguide/{CaveAreaRow,CaveGuideRootScreen,FloorBrowserScreen,MinesFloorRow,MinesHomeScreen,PrepChecklistScreen,ResourceFinderScreen,SkullCavernScreen,VolcanoScreen}.kt`, `ui/island/{IslandRootScreen,IslandRoutes,WalnutRow}.kt`. New: `app/src/main/assets/i18n/android/explore.json`, `app/src/test/resources/i18n/{migrated,allow}/explore.txt`, `app/src/test/java/com/pickledgames/stardewvalleyguide/l10n/ExploreL10nTest.kt`. Existing tests: compile fixes only.

Packages owned (all files, listed in `i18n/migrated`): `caveguide`, `ui/caveguide`, `island`, `ui/island`, `ui/explore`.

## Out of scope

- Packages owned by the other migration tickets (ASV-661 to 668); layout changes (ASV-673); multi-column lists (ASV-672).

## Acceptance criteria

- [ ] `i18n/migrated/explore.txt` lists every package above and `L10nSourceTest` passes (it fails if one string is left unwrapped or untranslated).
- [ ] `ExploreL10nTest` sweeps every screen named above in pseudo and `de`: green, and it fails when one `tr(` in a drawn string is removed (close-out shows the run).
- [ ] The same test has the `de` plural/positional case and the same-rows-as-English write case.
- [ ] Test: in `de` walnut group ids and the Skull Cavern breakdown's lines equal the English run's ids and count.
- [ ] `git diff` shows no golden change and no changed test assertion; `verifyRoborazziDebug` green.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| This package set is one lane | Files are disjoint from every other migration ticket, so up to 5 run at once. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
