# ASV-669: Close the languages row: whole-app coverage, per-language goldens and a live language change

| Status | Layer | Depends on |
|--------|-------|------------|
| done | ui | ASV-661, ASV-662, ASV-663, ASV-664, ASV-665, ASV-666, ASV-667, ASV-668 |

**Parity row:** `docs/parity/MATRIX.md` → 6 languages
**iOS reference (at `034ccf35`):** `scripts/check_translations.py`; `Packages/AppShell/Tests/AppShellTests/AppShellLocalizationTests.swift`; `docs/sprints/sprint-11/demo/SVG-464-de-paywall.png`, `SVG-464-de-save-import-preview.png`

## Scope

- `L10nCompleteTest`: every `.kt` file under `app/src/main/java/…` is listed by some `i18n/migrated/*.txt`, or lies in the named old or non-UI set (`activities`, `adapters`, `fragments`, `views`, `interfaces`, `dagger`, `database`, `repositories`, `models`, `managers`, `utils`, `migration`, `guidedata`, `l10n`; check each really draws nothing on the new shell and list any exception file by file). A new package then fails the build until it is migrated.
- `ShellL10nSweepTest`: walks `ShellTab.hubRows` and the fixture detail routes in the whole shell, pseudo and each of the six languages, with `misses` empty apart from the allow files.
- `LanguageScreenshotTest`: goldens in `de`, `ja`, `zh-Hans` for Today, the Fishing list, the Farm hub, the paywall and the save-import preview (15 files `l10n_<screen>_<lang>.png`), 410 x 1000 dp. Look at each: no tofu box, no clipped button, pixel face in `de`, system face in `ja`/`zh-Hans`.
- Fix what these find in the file that owns it (record each), the PR body lists the rows. Do not edit `MATRIX.md`. If a fix needs `ui/shell/StardewShell.kt` while ASV-670 is open, wait for ASV-670 to merge.

**Files:** new `app/src/test/java/com/pickledgames/stardewvalleyguide/l10n/{L10nCompleteTest,ShellL10nSweepTest,LanguageScreenshotTest}.kt`, goldens `app/src/test/screenshots/l10n_*.png`; fixes recorded in the close-out.

## Out of scope

- Native-speaker review of the drafts (owner step; iOS also ships them `needs_review`). Old View screens. The assistant and the cut-over screens (their tickets write `tr` from the start).

## Acceptance criteria

- [x] `L10nCompleteTest` passes and fails when a new `.kt` file with a literal is added to an unlisted package.
- [x] `ShellL10nSweepTest` green in pseudo and all six languages; it fails when one hub row title is drawn untranslated.
- [x] 15 goldens committed and verified on Linux CI; the CJK ones show glyphs (a test asserts two goldens `ja` and `zh-Hans` differ from `en` and `hasGlyph` for U+8A2D, U+8BBE under Robolectric).
- [x] The PR body lists the rows (MATRIX "6 languages" with the ticket list).
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Three languages in goldens | de is the longest, ja and zh-Hans prove the font fallback; es, fr, pt-BR are covered by the sweep. |
| The sweep draws the shell once a language and navigates from page to page; Today's root is an empty slot. | One composition a page would cost minutes. `ShellL10nTest` already sweeps Today's states. |
| Words a page may show in English are named on that page; only the gold unit `g` is in the sweep's own allow file (`i18n/allow/sweepshell.txt`, no `migrated/` partner). | An allowed word that is also translated text on another page would hide a miss there. |
| Search results, sheets, menus and dialogs are not walked; the planners are walked as a free player sees them (locked). | The group tests of ASV-661 to 668 sweep them. |
| The paywall and save-import goldens draw their screens alone; Today, Fishing and the Farm hub draw the whole shell. | Purchases and a picked save are test doubles; the other three show the translated tab strip. |
| The differ test compares Japanese and Chinese with English drawn in the same face. | Against plain English it would pass on the pixel face alone (seen: it passed with `ja` drawing English). |
| `L10nCompleteTest` also fails a file of the excused packages that imports Compose, Glance or `NotificationCompat` or asks for a translation, and, outside the old View app, one that uses `Toast`, `android.widget` or `android.app.Notification` (four old helpers are named one by one). | The package list is by name; a screen put in `utils` would otherwise pass. |
| `l10n/FarmL10nTest.kt`: the plantings sweep waited on the bar title; it now waits on the list's row and reads a planting row. | It drew only the empty list, and could read it before it loaded. |

## Close-out

### Coverage

Files under `app/src/main/java/…` that no `i18n/migrated/*.txt` lists: the 13 old or non-UI packages and `StardewApp.kt`.
Looked at, file by file: none draws on the new shell (no Compose, Glance, notification or `tr` call; `l10n/L10n.kt`
only declares them). Of the old packages the new code imports only `guidedata` (rows: game content, D9), `database`,
`models.Farm`, `repositories.FarmRepository`, `migration`, `utils.AssetNames`, `utils.ImageUtil`,
`interfaces.StardewObject`, `dagger` and `l10n`; their literals are table, column, file and drawable names and log
text, and `FarmRepository`'s stored farm name "Unnamed" (identity, drawn through `farmDisplayName`).

The sweep found **no untranslated screen text**, so no source file changed. The first version read 8 of its pages (and
Abigail's events) before their bodies had loaded; review of PR 423 found it. Every marker is now held to the body by two
checks: it may not be in the bar title, and it may not show while the guide data, the farm store and the database are
held (`noMarkerShowsWhileAPageLoads`; pages that draw whole, with nothing to load, are marked `whole` and skip it).
Each held page must also show it is up, by its bar title or, for the details that draw a bare background until their row
is found, by a read it asked for.
A page is also read only once it has settled (no guide or store read running, the words unchanged): the first CI run
after the review caught a villager page whose map link loads after its marker.

What the settle wait cannot catch: a part that arrives after three identical looks with no guide or store read running,
such as one that waits on a database query alone, on another dispatcher, or on a timer. Such a part is read by a run
that happens to be slow enough and missed by one that is not; only a marker on that part holds the walk to it (as for
the villager page's map link).

With the bodies read, what stays English is guide data or text iOS leaves English: the farm type's name on Farm
settings and the two farm editors (`FarmSettingsView.swift:113`, `FarmCreatorViewController.swift:116`, after ASV-674), map times ("9:00 AM",
`MapFeature.swift:19`), skill and achievement names ("Farming", "Artisan"), the season in the fruit tree's facts, and
the note's real date (formatted by the device's locale, as iOS formats it, `NotesViewModel.swift:66`; it reads English
only because the test's locale is English).

Pages walked: every hub and hub row, and the fixture detail pages, now with the achievement, monster and skill pages, the
equipment lists, row and item, both fruit tree pages, the animal entry, the editors of existing farm, animal, to-do and
note, and a planting row. Not walked: sheets, menus, dialogs and search results (group tests). The special orders pages
and the trinkets list show only their empty-filter line on day 1; their rows are swept by `ChecklistsL10nTest` and
`ProgressL10nTest`.

### Goldens

All 15 were opened. No missing glyph, no cut-off or overlapping text, no half-translated sentence beyond what iOS
leaves English (season names, guide names, "Joja", the "Lifetime Pro Pass" art). Pixel face in `de`, system face in
`ja` and `zh-Hans`.

Layout and copy, for ASV-673 (no text lost, not fixed here):

- `ja` paywall: "プランナー", "無料）" and "すでに" break inside the word.
- `ja` save-import preview: "3年目" breaks between the number and "年目".
- `ja` and `zh-Hans` save-import preview: the Community Center line joins its parts with a Latin ", ".
- `de` tab strip: the five labels leave almost no space between tabs at 410 dp.

### Known limit

Guide words that are also catalog keys (seasons, skill names, "Community Center") stay English in search rows.

### Tests proven to fail

| Broken on purpose | Failed |
|---|---|
| A new `newpkg/X.kt` with a literal | `everySourceFileIsTranslatedOrDrawsNothing` |
| A Compose import in `utils/AssetNames.kt` | `nothingExcusedDraws` |
| An exception naming a file that is not there | `everyExceptionIsAFileThatExists` |
| The listed-path match by bare prefix | `aNewPackageOrRootFileIsUncovered` |
| Compose dropped from the "draws" pattern | `anExcusedFileThatDrawsIsFound` |
| The hub row "Gifts" drawn untranslated | `ShellL10nSweepTest.pseudo` |
| English planted in the loaded bodies of the map, Abigail's events, a dish, both orders lists, plantings, the chain calculator, an animal page, the upgrade planner | `pseudo`, on each page |
| The dish's marker back to "Egg" (in the bar title "Fried Egg") | `pseudo` |
| Abigail's events marker back to the "Show all" pill | `noMarkerShowsWhileAPageLoads` |
| The note editor drawing nothing | `noMarkerShowsWhileAPageLoads` (both note editors are not up) |
| English planted in a planting row | `FarmL10nTest.cropsListPagesCalculatorAndPlantings` |
| The toast, widget and notification pattern switched off | `aToastAWidgetOrANotificationCounts_outsideTheOldViewApp` |
| The Chinese picture drawn with the Japanese words | the differ test |
| The "Coming soon" sentence's key changed to one with no translation | the six language sweeps |
| One hub row's page left out of the test | `everyHubRowHasItsPage` |
| A page's body words never appearing | `pseudo` (times out, names the page) |
| "Keg" no longer allowed on the Keg's page | `pseudo` |
| The pixel face switched off | the five `de` goldens |
| `ja` drawing English | the five `ja` goldens; the differ test |
| `hasGlyph` asked for a code point no font has | `theCjkFacesHaveTheirGlyphs` |

### Commands (local)

| Command | Result |
|---|---|
| `assembleDebug lintDebug verifyRoborazziDebug --tests '*.l10n.*'` | BUILD SUCCESSFUL |
| the five Python checks | all pass |

The full validate command was not run locally (the Mac is shared). CI passed on `ab24c48a` (run 51646626430, job 24 min,
against the merge tool's wait, then 25 min and now 50); any later commit changes only this file. The new tests take about 2 min here (sweep
about 105 s, goldens 17 s, coverage 1 s).

After merging ASV-670 (split shell) the `l10n` tests passed again with unchanged goldens. The sweep and the goldens
draw the narrow (tab strip) layout; the wide sidebar is not swept here.

### Left

- Native-speaker review (owner step).
- The launcher and widget-picker texts in `res/values/strings.xml` are English only until the cut-over (not `.kt`,
  so outside `L10nCompleteTest`).
