# ASV-663: Translate the checklists, Crafting, Quests, Secret notes and Extras

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-660; every Sprint 8 ticket merged |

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

- [ ] `i18n/migrated/checklists.txt` lists every package above and `L10nSourceTest` passes (it fails if one string is left unwrapped or untranslated).
- [ ] `ChecklistsL10nTest` sweeps every screen named above in pseudo and `de`: green, and it fails when one `tr(` in a drawn string is removed (close-out shows the run).
- [ ] The same test has the `de` plural/positional case and the same-rows-as-English write case.
- [ ] `QuestsStrings.daysLeft(1)` returns "1 day left".
- [ ] `git diff` shows no golden change and no changed test assertion; `verifyRoborazziDebug` green.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| "1 days left" is fixed here | BACKLOG 9.3.8 is tagged S9; iOS has a plural. |
| This package set is one lane | Files are disjoint from every other migration ticket, so up to 5 run at once. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
