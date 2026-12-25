# ASV-666: Translate the Cave Guide and Ginger Island

| Status | Layer | Depends on |
|--------|-------|------------|
| done | ui | ASV-660; every Sprint 8 ticket merged |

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

- [x] `i18n/migrated/explore.txt` lists every package above and `L10nSourceTest` passes (it fails if one string is left unwrapped or untranslated).
- [x] `ExploreL10nTest` sweeps every screen named above in pseudo and `de`: green, and it fails when one `tr(` in a drawn string is removed (close-out shows the run).
- [x] The same test has the `de` plural/positional case and the same-rows-as-English write case.
- [x] Test: in `de` walnut group ids and the Skull Cavern breakdown's lines equal the English run's ids and count.
- [x] `git diff` shows no golden change and no changed test assertion; `verifyRoborazziDebug` green.
- [x] Validate command green (`.claude/sprint-config.json`): CI `build` passed on the final head `cf776180` of #420 (run 51577731393).

## Decisions taken by agents

| Decision | Why |
|---|---|
| This package set is one lane | Files are disjoint from every other migration ticket, so up to 5 run at once. |
| Island area names except "Anywhere" and "Field Office" stay English | iOS `IslandText.swift:12-18`; they are in `allow/explore.txt`. |
| The Skull Cavern breakdown lines stay English, the luck label inside one included (guide data with no lookup) | iOS `SkullCavernRunPlanner.swift:113-117`, `SkullCavernViewModel.swift:287-292`; the match stays on the English line. |
| Walnut sections are grouped and identified by the English area or method name; the title is translated at build | `WalnutSection.id` must not follow the language. |
| Season in the Mines date stays English | iOS `MinesViewModel.swift:133` (`season.rawValue.capitalized`). |
| The food warning is counted with `trn`, English "servings" in both forms | English output unchanged; other languages get their own singular. |
| Two overlay keys: "Deepest floor reached" (stepper name) and "Ginger Island could not be loaded." | iOS has neither; the wording follows iOS's "Deepest floor reached: %@" and "Ginger Island". `needs_review`. |
| Out of the listed files: `ui/caveguide/ForgeScreen.kt`, `ui/island/IslandTraderScreen.kt` | Same owned packages; their `remember` held translated words, so the language is now a key. |

## Close-out

**Added:** `l10n/ExploreL10nTest.kt` (17 tests), `i18n/android/explore.json`, `i18n/{migrated,allow}/explore.txt`, `i18n/allow/explore-english.txt`.

**Run (local):**

| Command | Result |
|---|---|
| `testDebugUnitTest --tests '*.caveguide.*' --tests '*.island.*' --tests '*.l10n.*' assembleDebug lintDebug` | BUILD SUCCESSFUL |
| `testDebugUnitTest --tests '*.l10n.ExploreL10nTest'` (final test file) | BUILD SUCCESSFUL |
| `verifyRoborazziDebug --tests '*.ui.caveguide.*' --tests '*.ui.island.*' --tests '*.l10n.*'` | BUILD SUCCESSFUL, no golden changed |
| the five Python checks | ok |

The full validate command was not run locally; CI runs it.

**Proven to fail** (all 15 tests of the first round, one run with these mutations, then reverted: `15 tests completed, 15 failed`):

| Mutation | Fails |
|---|---|
| `tr(` removed from "Cave Guide" | `caveGuideRoot` |
| … "Bottom reached" | `minesHome` |
| … "Not reached yet" | `floorBrowserAndTreasure` |
| … "Reachable now" | `resourceFinder` |
| … "Your items" | `prepChecklist` |
| … "How this is estimated" | `skullCavern` |
| … "Dwarf shop" | `volcanoForgeAndSecretAreas` |
| … "Island Trader" | `islandTrader`, `islandRoot`, `islandRootByMethodWithSolutions` |
| … "Unlocks"; "1 walnut" | `islandChecklists`; `germanPluralsAndPositions` |
| walnut sections identified by the drawn title | `walnutGroupIdsAreTheSameInGerman` |
| a breakdown line dropped outside English | `theSkullCavernBreakdownHasTheSameLinesInGerman` |
| a language suffix on the parrot unlock's stored id | `checkOffsMadeInGermanWriteTheSameRowsAsInEnglish` |

**Review round 1** (the sweeps now also open the "Sort & filter" sheets, the elevator and luck menus and both trader pickers):

- "Volcano Dungeon" moved from `allow/explore.txt` to the sweep-only `allow/explore-english.txt`, named by the island root and checklist sweeps only. The secret areas have their own sweep, the one that excuses that area's name.
- Mutations, then reverted (`17 tests completed, 4 failed`): `tr(` removed from the Volcano's title fails `caveGuideRoot` and `volcanoAndForge`; the food warning's key changed fails `skullCavern` and `theFoodWarningIsCountedInGerman`.

**Left:** German layouts were not looked at on a screen (ASV-673); the overlay entries need a native review.
