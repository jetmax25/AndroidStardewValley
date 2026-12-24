# ASV-674: Fix the review follow-ups of the translation tickets

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-660, ASV-661, ASV-662, ASV-663, ASV-664, ASV-665, ASV-666, ASV-667, ASV-668 |

**Parity row:** `docs/parity/MATRIX.md` → 6 languages
**iOS reference (at `034ccf35`):** `Packages/FarmCreationFeature/Sources/FarmCreationFeature/Farm.swift:28-38`, `FarmCreatorViewController.swift:116-118`, `FarmSettingsView.swift:109-113` (farm type names); `SaveImportFeature/SaveImportPreview.swift:214-226` (the import preview translates them); `MonsterText.swift:16-17`

Paths: `…/` = `app/src/main/java/com/pickledgames/stardewvalleyguide/`; `l10n/` = `app/src/test/java/com/pickledgames/stardewvalleyguide/l10n/`; `allow/` = `app/src/test/resources/i18n/allow/`.

## Scope

The non-blocking findings of the reviews of ASV-660 to 668. Each claim was confirmed first; where one did not hold, nothing changed.

1. A goal add and check-off, "Commit to farm" and a layout save made in German write what English writes.
2. An existing reminder channel takes its name in the new language; none is created where none exists.
3. The `LOCALE_CHANGED` intent filter of `LocaleChangedReceiver` is pinned by a test.
4. A plain allow entry may not equal a word its group translates; the ones that did are moved to sweep-only files or removed.
5. "Geheime Notiz #1" is asserted on the list row and the detail title.
6. Farm type names are English in the farm list, the editor and Farm Settings, as iOS.
7. The temporary allow entries "Add to to-do" and "Added" are removed.
8. `goals/GoalData.kt`'s use of `pickNote` is checked.
9. Save-import sweeps assert the phase reached; the write test covers a switched-off category, a switched-off player and an existing co-op player.
10. Cave Guide and Ginger Island sweeps assert that sheets, menus and pickers opened.
11. Farm sweeps: the four seasons of Notes in German, a search waits for its no-match row, and each screen names only the sweep-only allow files it needs.
12. Special orders under way are swept.
13. A German reaction pill tap, every closed-shop reason and the to-do calendar entry are covered.
14. A Perfection goal and a Walnut Room goal are swept.
15. `compareWeapons` no longer names `progress-island`; the "Level %@" lines are asserted in German.
16. The second of two language changes during a load wins (test).
17. The source scan's `route` default exemption stops at the next parameter; its messages name `trnc`; its limits are written down.
18. Overlay fixes in `shell`, `villagers`, `saveimport` and `pro`.
19. A shop's hours line has a key of its own, apart from iOS's verb "Open %@".
20. Test-only constructors and `L10n.pseudo` are kept out of app code.
21. The Perfection screen draws its failure row when the item graph cannot be read.
22. A farm layout is recounted only when the words changed.
23. `values-*/strings_l10n.xml` no longer override `app_name`.
24. A stacked doc comment and two iOS line citations.
25. Wrong lines in the Close-outs of ASV-662, 663 and 664.

**Files:** `…/{StardewApp,reminders/ReminderScheduler,ui/farm/FarmEditorScreen,ui/farm/FarmSettingsScreen,crops/CropsText,l10n/L10n,planner/FarmLayoutModel,ui/perfection/PerfectionScreen,shops/ShopStockModel,saveimport/SaveImportModel,saveimport/SaveImportPreview}.kt`; `app/src/main/assets/i18n/android/{farm,pro,saveimport,shell,villagers}.json`; `app/src/main/res/values-*/strings_l10n.xml`; `l10n/{Checklists,Explore,Farm,L10nSource,L10n,Pro,Progress,ResourceTranslation,Saveimport,Shell,Villagers}*Test.kt`; `allow/{checklists,shell,villagers-english}.txt`; `l10n/L10nSweep.kt`; `allow/{farm,villagers-names}.txt`; new `allow/{farm-typenames,shell-seasons,villagers-dates,villagers-names}.txt`; `tools/sync_ios_strings.py` (message only); the three Close-outs.

## Out of scope

- ASV-669's coverage gate and language screenshot tests.
- `widgets/`, `review/`, `goals/` (checked only), the planting editor (ASV-693); the shell and the Farms screen (ASV-670).
- Layout fit of translated words (ASV-673).

## Acceptance criteria

- [x] 1: `ProL10nTest.plannerWritesInGermanStoreWhatEnglishStores`.
- [x] 2: `ProL10nTest.aLanguageChangeRenamesTheReminderChannelThatExists`, `aProcessStartedAfterALanguageChangeRenamesTheReminderChannel`.
- [x] 3: `ProL10nTest.theLocaleReceiverIsRegisteredForTheLanguageBroadcast`.
- [x] 4: `L10nSourceTest.noAllowEntryExcusesAWordItsGroupTranslates`.
- [x] 5: `ChecklistsL10nTest.secretNoteTitlesAreGermanOnTheListAndThePage`.
- [x] 6: `FarmL10nTest.theFarmTypeIsEnglishInTheEditorAndSettings`.
- [x] 7: the two entries are gone and `ChecklistsL10nTest` passes.
- [x] 8: recorded below; no change.
- [x] 9: `SaveimportL10nTest` sweeps assert the phase tag; `importingInGermanStoresWhatEnglishStores` covers the three cases.
- [x] 10: `ExploreL10nTest` waits for the second root after a sheet, menu or picker.
- [x] 11: `FarmL10nTest.theSeasonMenuInNotesIsGerman`; `search()` waits for the no-match row; `L10nSweep.screen(also = …)` names the sweep-only files per screen, and the sweeps stay green without the rest (`farm-typelines` on the editor passes, `farm-keg` on the machines root, `farm-seasons` on the buildings list among them).
- [x] 12: `ChecklistsL10nTest.quests_anOrderUnderWay`.
- [x] 13: `VillagersL10nTest.aGermanPillTapKeepsThatReactionsGifts`, `everyReasonAShopIsClosed`, `aToDoInTheCalendar`.
- [x] 14: `ProL10nTest.goalPlannerPerfectionAndWalnutRoom`.
- [x] 15: `ProgressL10nTest.compareWeapons`, `levelLinesAreGerman`.
- [x] 16: `L10nTest.theSecondOfTwoLanguageChangesDuringALoadWins`.
- [x] 17: `L10nSourceTest.aRouteParameterDoesNotExcuseTheNextDefault`, `aConflictNamesTrcAndTrnc`.
- [x] 18: the overlay strings are changed; `L10nCatalogTest` passes.
- [x] 19: `VillagersL10nTest.theHoursLineIsNotTheVerb`; English unchanged.
- [x] 20: `lintDebug` passes with `@VisibleForTesting`; `SaveImportPreview` reads `L10n.wording`.
- [x] 21: `ProgressL10nTest`'s failed-load case throws on the `Items` table.
- [x] 22: `ProL10nTest.aLayoutIsCountedAgainOnlyForAnotherLanguage`.
- [x] 23: `ResourceTranslationTest` fails when a language folder holds `app_name`.
- [x] 24, 25: comments and documents only.
- [x] Validate command green (`.claude/sprint-config.json`): CI run 51626308953 on `bd66ad62`.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Item 6 replaces what ASV-664's ticket says about farm types: its new screens no longer draw the names through `tr`. | See the next row. |
| Farm type names are English on the list, the editor and Farm Settings (item 6). The `Hilltop` overlay entry and its test are removed. | iOS draws `GDFarmType.displayName` on all three: "game names: they stay English". One farm type has one name. |
| The Save Import preview keeps translating farm type names. | iOS does the same (`SaveImportPreview.swift:214-226`). |
| Item 8 does not hold: nothing stores or compares the pick note, and it is redrawn after a language change. | It is read only through `groupText`, for display; to-do and goal ids are bundle and slot names; the models are cleared by `ShellActivity` on a language change. |
| The channel is renamed from `StardewApp` (start-up and every configuration change), off the main thread, not from the receiver. | It runs for a killed and a running app alike, and `widgets/` belongs to ASV-693. The receiver may install the language first, so the rename does not depend on seeing a change. The name waits for the catalog, which must not hold up a start (ASV-660). |
| The hours line's key is `Open %1$@`. | It reads the same in English and is distinct from iOS's verb key `Open %@`. |
| With only `Items.json` unreadable the page is not "fully loaded": the tables load, but the category counts fail, so the failure row is right. The separate item-graph flag stays and adds no second row. | Seen in a test: the page draws its title and the failure row only. The `catch` only keeps the screen's own read from crashing it. |
| A sweep-only allow file of no `migrated/` group is held to every group's words, a `trn` `one` form included. | Such a file (a sweep of its own) must not excuse a translated word either. |
| Season, weekday and a few guide-data words are excused by sweep-only files. | They are translated elsewhere in the same group, so the group's own file must not excuse them. |

## Close-out

**Commands** (local; the full Validate command is CI's and was not run here)

| Command | Result |
|---|---|
| `verifyRoborazziDebug assembleDebug lintDebug` | BUILD SUCCESSFUL, no golden change; the last run, over every package after the review fixes, had 5484 tests, 0 failed |
| `check_reference_data.py`, `check_item_images.py`, `sync_ios_content.py --check`, `build_v4_id_map.py --check`, `sync_ios_strings.py --check` | all exit 0 |

**Each new or changed test seen failing** (behaviour broken, then restored)

| Broken | Test that failed |
|---|---|
| `renameChannel` does nothing | both channel tests |
| `renameChannel` always creates the channel | `aLanguageChangeRenamesTheReminderChannelThatExists` ("no channel is made") |
| The manifest action renamed | `theLocaleReceiverIsRegisteredForTheLanguageBroadcast` |
| The bundle check-off stores a translated suffix | `plannerWritesInGermanStoreWhatEnglishStores` (also `checkOffsMadeInGermanWriteTheSameRowsAsInEnglish`) |
| `Spring` added to `allow/shell.txt` | `noAllowEntryExcusesAWordItsGroupTranslates` |
| Secret note title untranslated | `secretNoteTitlesAreGermanOnTheListAndThePage` |
| Farm type names translated in the editor's menu and Settings | `theFarmTypeIsEnglishInTheEditorAndSettings` |
| A switched-off player and category still written | `importingInGermanStoresWhatEnglishStores` |
| Apply does nothing; up-to-date shown as the preview; a picker failure stays on the intro | `appliedCreatedAndRefused`, `upToDate`, `everyReadFailure` |
| The filter sheet does not open | seven `ExploreL10nTest` sheet cases |
| The island picker does not open | `islandTrader` |
| "Fall" untranslated in Notes | `theSeasonMenuInNotesIsGerman` |
| A search hides nothing | the Farm sweeps that search |
| "Complete" untranslated | `quests_anOrderUnderWay` |
| The pill's title matches no reaction | `aGermanPillTapKeepsThatReactionsGifts` |
| "Closed for the %@" untranslated | `everyReasonAShopIsClosed` |
| "To-do: %@" untranslated | `aToDoInTheCalendar` |
| "Golden Walnuts" and "Milestones" untranslated | `goalPlannerPerfectionAndWalnutRoom` |
| "Compare weapons" untranslated | `compareWeapons` |
| Either "Level %@" untranslated | `levelLinesAreGerman` |
| `install` ignores a change during a load | `theSecondOfTwoLanguageChangesDuringALoadWins` |
| The old type skip and the old message | `aRouteParameterDoesNotExcuseTheNextDefault`, `aConflictNamesTrcAndTrnc` |
| Farm sweeps ignore the per-screen allow files | six `FarmL10nTest` sweeps |
| The channel rename back inside the language-changed `if` | `aLanguageChangeRenamesTheReminderChannelThatExists` (receiver-first step) |
| The rename back on the main thread | `aStartDoesNotWaitForTheCatalogToRenameTheChannel` |
| A finished load installs its own language | `theSecondOfTwoLanguageChangesDuringALoadWins` |
| The layout row's "protects" sentence untranslated | `aLayoutIsCountedAgainOnlyForAnotherLanguage`, `migratedPathsHaveNoUnwrappedText` |
| The allow test drops the `one` words | `aSweepOnlyFileWithNoGroupIsHeldToEveryGroupsWords` |
| A museum donation stored translated | `importingInGermanStoresWhatEnglishStores` |
| The rename thread no longer catches | `aFailedChannelRenameDoesNotCrashTheApp` |
| The hours line back on `Open %@` | `theHoursLineIsNotTheVerb` |
| The item graph read throws through | the failed-load case of `ProgressL10nTest` |
| Recount in the same language | `aLayoutIsCountedAgainOnlyForAnotherLanguage` |
| `app_name` back in `values-de` | `everyStringAManifestOrAppWidgetNamesIsInAllSixLanguages` |
| Calendar title and "Monday" untranslated | `calendarAndItsDaySheet`, `aToDoInTheCalendar` (the narrow `villagers-*` files do not excuse them) |
| "Sunday" untranslated on Today | `todayWithEverySection`, `germanPluralsAndPositions` |

**Left**

- Items 18 and 20 have no test of their own: the overlay words are checked by the catalog test and the annotations by lint.
- No translated layout was looked at (ASV-673).
