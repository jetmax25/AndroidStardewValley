# ASV-667: Translate Import from Save

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-660; every Sprint 8 ticket merged |

**Parity row:** `docs/parity/MATRIX.md` → 6 languages
**iOS reference (at `034ccf35`):** catalogs `SaveImport`, `SaveImportFeature`

## Scope

Migrate every visible and spoken string of these packages to `tr` / `trc` / `trn`, following ASV-660 "Rules every migration ticket follows" (English bytes unchanged; iOS key where iOS has the string; identity never translated; getters, not `const` or cached `val`; `trn` for counts). About 222 candidate literals at `d7b15b33` (upper bound; some are ids). Group name: `saveimport`.

Screens and surfaces: Import from Save screen, help sheet, pickers, preview (all sections, player switches, warnings), summary and errors.

- BACKLOG 14.1.11: `SECRET_NOTE_UNMAPPED_PREFIX` and `REMIXED_BUNDLES_NOTE` are matched by prefix; keep the English as identity and translate in `SaveImportPreview` when drawn.
- The help text's "iPhone" wording is changed by ASV-673; here translate it with Android wording in the overlay so no translation says iPhone.
- XML element names and values from the save are never translated.

**Files** (all under `app/src/main/java/com/pickledgames/stardewvalleyguide/`; the lane owns every file of these packages, including ones Sprint 8 added; listed are those with strings at `d7b15b33`): `saveimport/{CommunityCenterImportDiff,FarmImportDiff,SaveFolderReader,SaveHeader,SaveImportApplier,SaveImportItems,SaveImportMapping,SaveImportModel,SaveImportPreview,SaveProgressCollector,SaveProgressValues,TrackerImportDiff}.kt`, `ui/saveimport/{SaveImportPickers,SaveImportRoutes,SaveImportScreen}.kt`. New: `app/src/main/assets/i18n/android/saveimport.json`, `app/src/test/resources/i18n/{migrated,allow}/saveimport.txt`, `app/src/test/java/com/pickledgames/stardewvalleyguide/l10n/SaveimportL10nTest.kt`. Existing tests: compile fixes only.

Packages owned (all files, listed in `i18n/migrated`): `saveimport`, `ui/saveimport`.

## Out of scope

- Packages owned by the other migration tickets (ASV-661 to 668); layout changes (ASV-673); multi-column lists (ASV-672).

## Acceptance criteria

- [ ] `i18n/migrated/saveimport.txt` lists every package above and `L10nSourceTest` passes (it fails if one string is left unwrapped or untranslated).
- [ ] `SaveimportL10nTest` sweeps every screen named above in pseudo and `de`: green, and it fails when one `tr(` in a drawn string is removed (close-out shows the run).
- [ ] The same test has the `de` plural/positional case and the same-rows-as-English write case.
- [ ] Test: importing the fixture save in `de` writes the same rows as in English, and the preview's unmapped notes still appear.
- [ ] `git diff` shows no golden change and no changed test assertion; `verifyRoborazziDebug` green.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| This package set is one lane | Files are disjoint from every other migration ticket, so up to 5 run at once. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
