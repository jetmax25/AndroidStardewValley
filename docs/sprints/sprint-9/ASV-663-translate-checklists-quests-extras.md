# ASV-663: Translate the checklists, Crafting, Quests, Secret notes and Extras

| Status | Layer | Depends on |
|--------|-------|------------|
| done | ui | ASV-660; every Sprint 8 ticket merged |

**Parity row:** `docs/parity/MATRIX.md` → 6 languages
**iOS reference (at `034ccf35`):** catalogs `CommunityCenterFeature`, `MuseumFeature`, `FishingFeature`, `CookingFeature`, `CraftingFeature`, `QuestsFeature`, `SecretNotesFeature`, `ExtrasFeature`

## Scope

Migrate every visible and spoken string of these packages to `tr` / `trc` / `trn`, following ASV-660 "Rules every migration ticket follows" (English bytes unchanged; iOS key where iOS has the string; identity never translated; getters, not `const` or cached `val`; `trn` for counts). About 302 candidate literals at `d7b15b33` (upper bound; some are ids). Group name: `checklists`.

Screens and surfaces: Community Center (bundles, shopping list, Joja), Museum, Fishing, Cooking, Crafting and materials, Quests and special orders, Secret notes and lost books, Raccoon, Books, Fish ponds.

- BACKLOG 9.3.8: "1 days left" (`quests/QuestsStrings.kt`) becomes a `trn` of iOS's plural key; this one English fix is allowed, with its test updated.

**Files** (all under `app/src/main/java/com/pickledgames/stardewvalleyguide/`; the lane owns every file of these packages, including ones Sprint 8 added; listed are those with strings at `d7b15b33`): `checklists/communitycenter/{BundleItemNames,BundleShoppingList,CommunityCenterJoja,CommunityCenterListModel}.kt`, `checklists/cooking/CookingModel.kt`, `checklists/fishing/{FishFilters,FishingModel}.kt`, `checklists/museum/MuseumModel.kt`, `crafting/{CraftingDetailModel,CraftingListModel,CraftingStrings,MaterialsPickerModel}.kt`, `extras/{BooksModels,ExtrasRows,ExtrasStrings,FishPondModels,RaccoonModels}.kt`, `quests/{QuestDetailModel,QuestsCatalog,QuestsListModel,QuestsRows,QuestsStrings,SpecialOrdersListModel}.kt`, `secretnotes/{SecretNoteDetailModel,SecretNotesData,SecretNotesListModel}.kt`, `ui/checklists/communitycenter/{BundleScreen,CommunityCenterScreen,CommunityCenterStrings}.kt`, `ui/checklists/cooking/{CookingDetailScreen,CookingScreen,CookingStrings}.kt`, `ui/checklists/fishing/{FishDetailScreen,FishingStrings}.kt`, `ui/checklists/museum/{MuseumDetailScreen,MuseumScreen,MuseumStrings}.kt`, `ui/extras/{ExtrasRoutes,FishPondsRoutes}.kt`, `ui/quests/QuestsRoutes.kt`, `ui/secretnotes/{SecretNoteDetailScreen,SecretNotesRoutes}.kt`. New: `app/src/main/assets/i18n/android/checklists.json`, `app/src/test/resources/i18n/{migrated,allow}/checklists.txt`, `app/src/test/java/com/pickledgames/stardewvalleyguide/l10n/ChecklistsL10nTest.kt`. Existing tests: compile fixes only.

Packages owned (all files, listed in `i18n/migrated`): `checklists` (its root files and subpackages), `ui/checklists` (root and subpackages), `quests`, `ui/quests`, `secretnotes`, `ui/secretnotes`, `extras`, `ui/extras`, `crafting`, `ui/crafting`.

## Out of scope

- Packages owned by the other migration tickets (ASV-661 to 668); layout changes (ASV-673); multi-column lists (ASV-672).

## Acceptance criteria

- [x] `i18n/migrated/checklists.txt` lists every package above and `L10nSourceTest` passes (it fails if one string is left unwrapped or untranslated).
- [x] `ChecklistsL10nTest` sweeps every screen named above in pseudo and `de`: green, and it fails when one `tr(` in a drawn string is removed (close-out shows the run).
- [x] The same test has the `de` plural/positional case and the same-rows-as-English write case.
- [x] `QuestsStrings.daysLeft(1)` returns "1 day left".
- [x] `git diff` shows no golden change and no changed test assertion; `verifyRoborazziDebug` green.
- [x] Validate command green (`.claude/sprint-config.json`): CI `build` passed on the final head `f0b8dd8d` of #417 (run 51583133863).

## Decisions taken by agents

| Decision | Why |
|---|---|
| "1 days left" is fixed here | BACKLOG 9.3.8 is tagged S9; iOS has a plural. |
| This package set is one lane | Files are disjoint from every other migration ticket, so up to 5 run at once. |
| "%@ days left" has an overlay entry with a `one` form in all six languages; the call is `trn(days, "%@ day left", "%@ days left")` | iOS's catalog has one plain form ("Noch %@ Tage"), which reads wrong for 1. |
| "Not donated" is in the overlay (`android/checklists.json`, `needs_review`) | iOS has no such string. |
| Season words in filters stay English; the shopping line "Next in %@" and dates translate them | As iOS: `FishingViewModel.swift:49`, `CommunityCenterViewModel.swift:193` draw the raw name; `CommunityCenterShoppingViewModel.swift:145-148` translates. |
| Bundle, room, reward, item, dish, fish, book, quest, order and Joja project names, crafting categories and unlock text, and fish behaviour stay English | iOS draws them from the guide data as read: `CommunityCenterListViewController.swift:227`, `CraftingViewModels.swift:124`, `CommunityCenterJoja.swift:83`, `FishDetailViewController.swift:117`. |
| "AM", "PM", "checked", "not checked" stay English (allow list) | As iOS: `CoreKit/StringExtension.swift:12-20`, `StardewFontBindings.swift:279-280`. |
| Section keys, the Fish Ponds rows' keys, table and art names and report contexts stay English (`id:` in the allow list) | Identities and assets, never drawn. |
| The Books kind filter compares the book's kind, not the section title | The title is now translated. |
| The allow list excuses "Add to to-do" and "Added", marked temporary | `notes/TodoLink.kt` belongs to ASV-664; delete both entries once it has merged. |
| `SecretNoteRow.title` stays English; screens draw `drawnTitle` | It is the name search matches (`SecretNoteSearchRow.title`), so it never follows the language. The save import builds its own "Secret Note #n" since ASV-667. |
| The four season words are in a sweep-only file, `allow/checklists-seasons.txt`, named only by the Community Center and Fishing sweeps | A plain entry in `allow/checklists.txt` would also excuse an unwrapped season word in the source scan. |
| An unknown orders board hands Coming soon the English `L("Quests")` | `ComingSoonScreen` translates what it is handed (ASV-661). |

## Close-out

**Tests added:** `l10n/ChecklistsL10nTest.kt` (20 tests): sweeps (pseudo and `de`) of every screen in Scope, every filter sheet and the remixed "Change" menu; the words a sweep cannot see, asserted in `de`; `de` plural and positional strings; "1 day left" in English; the note title search matches staying English; an unknown orders board's title translated once; a check-off on ten trackers writing the same rows in `de` as in English; and every Checklists hub row opening its route in `de`. No existing test or golden changed.

**Commands**

| Command | Result |
|---|---|
| `testDebugUnitTest --rerun --tests '*.ChecklistsL10nTest' --tests '*.l10n.L10nSourceTest' --tests '*.l10n.L10nCatalogTest'`, twice | `BUILD SUCCESSFUL` both runs |
| `verifyRoborazziDebug` for `checklists`, `quests`, `secretnotes`, `extras`, `crafting`, `l10n`, `goals`, `search` | `BUILD SUCCESSFUL` |
| `assembleDebug lintDebug` | `BUILD SUCCESSFUL` |
| `check_reference_data.py`, `check_item_images.py`, `sync_ios_content.py --check`, `build_v4_id_map.py --check`, `sync_ios_strings.py --check` | all exit 0 |

The full validate command was not run locally; CI runs it.

**Each guard broken once (the test failed, then the code was restored)**

| Broken | Failing test and message |
|---|---|
| `tr` removed: "Details" | `communityCenter_listAndBundle` (named `communityCenter_bundlesAndShoppingList` then): left over `Details` |
| "Remixed bundles — change in Farm Settings" | `communityCenter_remixed` |
| Joja "Search projects" | `communityCenter_joja` |
| Museum "Description" | `museum_listAndDetails` |
| "Behavior" | `fishing_listAndDetail` |
| "Recipe" | `cooking_listAndDetail` |
| "I have the materials" | `crafting_listDetailAndMaterials` |
| "Requirements" | `quests_listBoardsAndDetail` |
| "Hint" | `secretNotes_listAndDetail` |
| "Read" | `raccoonAndBooks` |
| "Pond capacity" | `fishPonds_rootListsAndPond` |
| `daysLeft` back to `"$days days left"` | `english_oneDayLeftIsSingular` (`1 days left`), `german_pluralsAndPositionalArguments` |
| Museum toggle writes `rowId + tr("Cooking")` | `aCheckOffInGerman_writesTheRowsOneInEnglishWrites`: `emeraldCooking` against `emeraldKochen` |
| Hub route null unless "Cooking" reads in English | `inGerman_everyChecklistsHubRowOpensItsScreen`: `soon/0` |
| Each untranslated literal above | `L10nSourceTest.migratedPathsHaveNoUnwrappedText` names it |

**Guards added after review, each broken once**

| Broken | Failing test |
|---|---|
| Hub row matched by its English title | `inGerman_everyChecklistsHubRowOpensItsScreen` |
| Special orders' day count unwrapped (drawn on a board's rows) | `quests_listBoardsAndDetail` |
| "Spring" unwrapped in `QuestsStrings` | `L10nSourceTest`, `german_wordsTheSweepCannotSee`, `german_pluralsAndPositionalArguments` |
| "Ocean" unwrapped | `german_wordsTheSweepCannotSee` |
| "Kind" (Books), "Solutions" (Secret notes) unwrapped | `raccoonAndBooks`, `secretNotes_listAndDetail` |
| `SecretNoteRow.title` translated | `inGerman_theNoteTitleSearchMatchesStaysEnglish` |
| `tr` removed from all 24 translated words whose literal an `id:` entry excuses | `spanish_wordsThatAreAlsoIds` (all 24 read in English) |
| "Summer" unwrapped in the shopping list | `L10nSourceTest` |
| Coming soon handed the translated title | `inSpanish_anUnknownOrdersBoardIsComingSoonWithItsTitleTranslatedOnce` |

**Sweep limits:** each sweep waits for something only the loaded body draws (a bar title is drawn before the body), and the special orders boards are swept both empty and with their rows. A UI word that is also a drawn guide-data name ("Fish", "Ocean", "Lost Book") is excused by the sweep; those are asserted directly. "Secret Note" is such a word: its titles are asserted by `secretNoteTitlesAreGermanOnTheListAndThePage` (ASV-674).

**Allow entries:** the plain entries left in `allow/checklists.txt` ("AM", "PM", "checked", "not checked", "g", and the temporary "Add to to-do", "Added") are not translated text anywhere in these packages.

**Left**

- German, French and other layouts were not looked at for fit (ASV-673).
- Strings these screens draw from other packages: `notes/TodoLink.kt:32,35` (ASV-664); hub row titles (`ui/shell/ShellHubs.kt`, ASV-661).
- Corrected by ASV-674: search results draw the translated title (`SecretNotesSearchProvider.drawnTitle`). Only `SecretNoteSearchRow.title`, which search matches, stays English. The notes screens translate at `secretnotes/SecretNotesData.kt`.
