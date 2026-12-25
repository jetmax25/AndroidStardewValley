# ASV-667: Translate Import from Save

| Status | Layer | Depends on |
|--------|-------|------------|
| done | ui | ASV-660; every Sprint 8 ticket merged |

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

- [x] `i18n/migrated/saveimport.txt` lists every package above and `L10nSourceTest` passes (it fails if one string is left unwrapped or untranslated).
- [x] `SaveimportL10nTest` sweeps every screen named above in pseudo and `de`: green, and it fails when one `tr(` in a drawn string is removed (close-out shows the run).
- [x] The same test has the `de` plural/positional case and the same-rows-as-English write case.
- [x] Test: importing the fixture save in `de` writes the same rows as in English, and the preview's unmapped notes still appear.
- [x] `git diff` shows no golden change and no changed test assertion; `verifyRoborazziDebug` green.
- [x] Validate command green (`.claude/sprint-config.json`): CI `build` passed on the final head `ddf5717f` of #419 (run 51565110484).

## Decisions taken by agents

| Decision | Why |
|---|---|
| This package set is one lane | Files are disjoint from every other migration ticket, so up to 5 run at once. |
| The model keeps what makes a preview (`SaveImportPreviewSource`: snapshot, diff, farm state, item names, farmhands), the stored farm name, and lambdas for a failed or applied card's words; all are read in the installed language. | No translated string may outlive a language change. `preview`, `farmName`, `title`, `message` and `lines` keep their types, so no assertion changed. |
| `SaveImportCurrentFarm(storedName, state)`; `name` applies `farmDisplayName` when read. | Same reason. A name ending in "farm" is shown as is, so the test bed's "Elm Farm" is unchanged. |
| Recipe and Secret Note names are translated in the preview; the cached empty farm holds English only, a note's name built from its number and not from `SecretNoteRow.title`. | iOS translates them (`SaveImportMapping+Pipeline.swift:138-139`, `GDSecretNote.swift:23`); the empty farm is cached for the process and written from. They are sorted by the translated name, as iOS. |
| The remixed entry is drawn as `"%@: %@"` (`SaveImportFeature`'s). | French puts a space before the colon. |
| The "iPhone and iPad" help card reads "iOS and iPadOS" in the other languages, its path "Files → On my device → Stardew Valley". | No translation says iPhone (ticket); the card is still about Apple's devices. English is ASV-673's. |

## Close-out

### Commands and results (local)

| Command | Result |
|---|---|
| `testDebugUnitTest --tests '*.l10n.*' '*.saveimport.*' '*.ui.saveimport.*' '*.ui.farm.*' verifyRoborazziDebug` | 506 tests after merging `origin/master` (ASV-662), BUILD SUCCESSFUL; no golden changed |
| `assembleDebug lintDebug` | BUILD SUCCESSFUL |
| the five Python checks | all pass |

The full validate command was not run locally (the Mac is shared); CI runs it. Its box was ticked at the sprint-9 close from that CI run.

### Tests added

`l10n/SaveimportL10nTest.kt`, 12 tests: sweeps of the intro and help sheet, reading, every failure, two previews (every category, player row and warning; the clearing words), up to date, applied, created and refused; German counts and positions; a kept model over a language change; the cached empty farm, built in one language and drawn in the other; no "iPhone" in any translation; the same save imported in German and English into new and existing farms.

No screenshot was added: English draws as before.

### Tests proven to fail

| Removed or broken | Failed |
|---|---|
| `tr` on the Switch/consoles text | `introAndHelp` |
| `tr` on "Reading your save…" | `reading` |
| `tr` on "Save too large" | `everyReadFailure` |
| `tr` on "Not tracked by the app yet" | `previewWithEveryCategoryPlayerAndWarning`, `upToDate` |
| `tr` on "spouse cleared" | `previewThatClearsAndRemoves` |
| `tr` on "Already up to date" | `upToDate` |
| `tr` on "Created “%@”" | `appliedCreatedAndRefused` |
| the villagers' plural, the "Learned:" translation | `germanCountsAndPositions` and both preview sweeps |
| the Secret Note translation | `germanCountsAndPositions`, `importingInGermanStoresWhatEnglishStores` |
| the preview cache ignores the language; the model keeps translated farm names, failures and applied lines | `aKeptModelFollowsTheLanguage` |
| the "iPhone and iPad" overlay entry | `noTranslationSaysIPhone` |
| the empty farm caches a translated Secret Note name; the preview draws the cached name as is | `theCachedEmptyFarmIsEnglishAndThePreviewIsDrawnInTheLanguageOfNow` |
| a new farm named with a translated word | `importingInGermanStoresWhatEnglishStores` |

### Left

- New overlay strings are `needs_review`.
- iOS's own sentences read a plural section name with a singular verb ("%@ isn't in this save"); kept as iOS has them.
- The season in the date line stays English, as iOS.
