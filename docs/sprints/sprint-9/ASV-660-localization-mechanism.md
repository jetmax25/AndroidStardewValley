# ASV-660: Add the translation mechanism: iOS catalogs, a run-time lookup keyed by the English text, and the coverage checks

| Status | Layer | Depends on |
|--------|-------|------------|
| done | infra | every Sprint 8 ticket merged |

**Parity row:** `docs/parity/MATRIX.md` → 6 languages
**iOS reference (at `034ccf35`):** all 49 `*.xcstrings` (`Packages/*/Sources/*/Resources/Localizable.xcstrings`, `Packages/GuideData/Resources/Localizable.xcstrings`, `StardewValleyGuide/StardewGuideWidgets/Localizable.xcstrings`, `StardewValleyGuide/StardewValleyGuide/{Localizable,InfoPlist,AppShortcuts}.xcstrings`); `scripts/check_translations.py`; `Packages/CoreUI/Sources/CoreUI/Foundation/StardewTheme.swift:300-320` (`pixelFaceDraws`); `docs/sprints/sprint-11/SVG-462-string-catalogs.md`, `SVG-463-spanish.md`, `SVG-464-more-languages.md`, `SVG-540-cjk-languages.md` (close-out glossaries)

## Scope

### Mechanism (settled here; do not reopen)

Kotlin keeps the English text at the call site, written as the iOS catalog key, and a run-time catalog translates it. With no catalog installed (JVM tests, English devices) the English comes back, so existing tests and goldens do not change.

Compared with generated `strings.xml` + `R.string` (rejected):

| Point | `R.string` | run-time catalog (chosen) |
|---|---|---|
| Sites (measured at `d7b15b33`: about 2,580 visible-looking literals, 530 of them templates, about 1,550 distinct) | every site changes shape; names must be invented | every site is wrapped; the key is the text |
| Pure-Kotlin models that build text (`*Text`, `*Strings`, `*Model`) | need a `Context` or `Resources`: model signatures and their JVM tests change (477 test files, about 3,700 assertions quoting text) | unchanged |
| Reuse of iOS translations (1,149 of 1,545 distinct Android strings equal an iOS catalog value) | name mapping table | direct key lookup |
| `%@`, `%lld`, `%1$@`, `%#@name@` | converted to `%1$s`, plurals split into `<plurals>` | kept as in iOS |
| Widgets, notifications | native | work: `Application.onCreate` installs the catalog first |
| Missing translation | lint `MissingTranslation` | `L10nCatalogTest` + `L10nSourceTest` + pseudo-language sweep |
| Android 13 per-app language | `locales_config` | `locales_config` (same) |

### Build

- `tools/sync_ios_strings.py` (standard library; same shape as `tools/sync_ios_content.py`): `sync [--ios PATH] [--commit 034ccf35]` reads every catalog with `git show` (never a checkout) and writes `app/src/main/assets/i18n/ios/{es,pt-BR,de,fr,zh-Hans,ja}.json` plus `MANIFEST.json` (commit, sha256 per file); `--check` (no iOS repo) fails on a hand edit; `--find "<English>"` prints the key(s) and tables for an English value. `InfoPlist` and `AppShortcuts` catalogs are skipped (Siri is skipped, D5).
- Per-language file: `{"strings": {key: value}, "tables": {table: {key: value}}}`. A value is a string, `{"plural": {"one","other"}}`, or `{"value": "…%#@name@…", "subs": {name: {"arg": n, "plural": {…}}}}` (mirrors the xcstrings). `table` = the iOS package name (`AppShell`, `CoreUI`, …; `StardewValleyGuide` and `StardewGuideWidgets` for the targets). `tables` holds only keys whose translations differ between catalogs (27 today, e.g. `Done`, `Today`, `Time`, `Search`); the `strings` entry for such a key is the value used by most tables, ties by table name.
- Android-only and reworded strings: `app/src/main/assets/i18n/android/<group>.json`, one file per migration ticket: `{"<key>": {"es":…, "pt-BR":…, "de":…, "fr":…, "zh-Hans":…, "ja":…, "state": "needs_review"}}`. An overlay entry wins over iOS. The same key in two overlay files must be identical.
- Specifier rule (all six languages): a plural `one` form may omit specifiers (a subset of the key's, as iOS's `%lld chores left today` → "1 chore left today"); `%#@name@` counts as its sub's specifier; every other form has the key's multiset.
- Specifier rule (all six languages): a plural `one` form may omit specifiers (a subset of the key's, as iOS's `%lld chores left today` → "1 chore left today"); `%#@name@` counts as its sub's specifier; every other form has the key's multiset.
- `l10n/L10n.kt` (package `com.pickledgames.stardewvalleyguide.l10n`): `tr(key, vararg args)`, `trc(table, key, vararg args)`, `trn(count, one, other, vararg args)` (catalog key = `other`, the iOS key such as `%lld animals`; with no `args` the count is the one argument), `L(key)` (returns `key`; marks a key translated later with `tr(variable)`, e.g. an enum title), and `object L10n` (`install(context)`, `language`, `pseudo`, `misses`, test loader). Formatting: `%@`, `%lld`, `%ld`, `%d`, `%n$…`, `%%`; numbers by `toString()`. Plural category: `es`, `de`, `en` one iff n = 1; `fr`, `pt-BR` one iff n is 0 or 1; `ja`, `zh-Hans` always other. Language from the configuration's first locale: `es*`→es, `pt*`→pt-BR, `de*`, `fr*`, `ja*`, `zh` unless script Hant or region TW/HK/MO→zh-Hans, anything else English. A key missing from a non-English catalog returns the English and is added to `misses`. `pseudo` (tests only) wraps every result in `⟦…⟧`.
- `StardewApp.kt`: `L10n.install(this)` in `onCreate` and `onConfigurationChanged`.
- `app/src/debug/…/ui/shell/ShellActivity.kt`: install before `setContent`; save the language in the instance state and, when a re-created activity finds it changed, `viewModelStore.clear()` before `setContent`, so no screen model keeps old-language text.
- `ui/design/StardewTypography.kt`: every `TextStyle` carries `localeList = LocaleList(language)` (BACKLOG 3.8: Japanese on a Chinese device must draw Japanese glyph forms). `pixelFaceDraws` already sends `zh`/`ja` to the system font, as iOS.
- Shared words, migrated here so that ASV-661 to 668 are independent and their sweeps can pass, as the worked example: every file of `ui/design/` (including any Sprint 8 added, and `StardewComponentStrings.kt`, BACKLOG 2.11) and `farm/FarmDisplayName.kt`, with `i18n/android/component.json`. `ui/design/StardewReportButton.kt:88`: `const val LABEL` becomes a getter (it copies an item-detail constant that ASV-662 turns into one).
- Per-app language list, **debug builds only** (release still shows the English-only old screens; ASV-683, the cut-over, moves both to `main`): `app/src/debug/res/xml/locales_config.xml` (en, es, pt-BR, de, fr, zh-Hans, ja) and `android:localeConfig` on `<application>` in `app/src/debug/AndroidManifest.xml`.
- `app/build.gradle`: `lint.disable "MissingTranslation"` (comment: the old `strings.xml` is English only and goes at cut-over) and `bundle { language { enableSplit = false } }`. No in-app language picker: iOS has none.
- `.claude/sprint-config.json` validate command: add `&& python3 tools/sync_ios_strings.py --check`.
- Test support in `app/src/test/java/…/l10n/`: `L10nSweep` (harness: render a screen in English, switch `pseudo` on, recreate it, walk the unmerged semantics tree (text, contentDescription, stateDescription, click and custom-action labels, placeholders, dialogs); after removing `⟦…⟧` spans, every literal in the group's `i18n/allow/<group>.txt` (e.g. `stardewvalleywiki.com`, `more/MoreModel.kt`), guide-data strings and the test's own seeded names, no letter may remain; then render in `de` and assert `L10n.misses` holds only allowed keys) and `L10nSourceTest`. A JUnit rule `L10nReset` restores language, `pseudo`, `misses` and the loader after each test that touches `L10n`.
- `L10nSourceTest` reads every `app/src/test/resources/i18n/migrated/<group>.txt` (one path per line, directory or file under `app/src/main/java/…`) and `i18n/allow/<group>.txt` (`literal<TAB>reason`). It fails on: a `tr`/`trc`/`trn`/`L` literal key absent in any of the six languages or breaking the specifier rule; a conflicting key called with `tr` instead of `trc`; in listed paths, a string literal holding two or more letters that contains a space or starts upper-case and is not inside one of those calls, an allow entry, `require`/`check`/`error`/`Log`, a test tag or a route; a `val` in an `object`, `companion` or at top level whose initialiser calls `tr`/`trc`/`trn` anywhere (directly, in `listOf(…)`, in `by lazy`) without a getter.

### Rules every migration ticket follows (ASV-661 to 668, and any later ticket that adds text)

1. English output is byte-identical: existing tests and goldens stay as they are. The only test edits allowed are compile fixes where `const val` became a getter.
2. Where iOS has the string, the key is iOS's key exactly (`--find`), so iOS's translation is reused; use `trc` for a conflicting key. Otherwise add it to the group's overlay file in all six languages, `needs_review`, using the game terms of the iOS glossaries (SVG-463, 464, 540 close-outs).
3. Identity is never translated: ids, route arguments, persisted values, titles used to match or route (`onOpenDomain`, `ChecklistsRoutes.domainRoute`), prefixes matched in code, search keywords and the search index (iOS matches English; SVG-560 is not in `034ccf35`). Translate only where it is drawn or spoken.
4. `const val X = "…"` becomes `val X: String get() = tr("…")`. No `tr` result is stored in a `val` (also not inside `listOf(tr(…))` or `by lazy`, in objects and at top level), enum constructor or companion; a `remember` holding one is keyed on the configuration.
5. Counts go through `trn` with iOS's plural key; no `"s"` built by hand.
6. Not translated: game content names from the guide data, farm and player names, and text iOS itself leaves English at `034ccf35` (list those in the allow file with the iOS `file:line`).
7. Each ticket adds `i18n/android/<group>.json`, `i18n/migrated/<group>.txt`, `i18n/allow/<group>.txt` and `<Group>L10nTest`: a sweep of every screen, sheet and dialog of the group; one `de` case with a plural and a positional format; one case showing a check-off or save made in `de` writes the same rows as in English.

**Files:** new `tools/sync_ios_strings.py`, `app/src/main/java/com/pickledgames/stardewvalleyguide/l10n/L10n.kt`, `app/src/main/assets/i18n/ios/*.json`, `app/src/main/assets/i18n/android/component.json`, `app/src/debug/res/xml/locales_config.xml`, `app/src/test/java/com/pickledgames/stardewvalleyguide/l10n/{L10nTest,L10nCatalogTest,L10nSourceTest,L10nSweep,L10nSweepTest,L10nFontTest,L10nShellActivityTest,ComponentL10nTest}.kt`, `app/src/test/resources/i18n/{migrated,allow}/component.txt`; edit `app/src/main/java/com/pickledgames/stardewvalleyguide/StardewApp.kt`, `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/design/*.kt`, `app/src/main/java/com/pickledgames/stardewvalleyguide/farm/FarmDisplayName.kt`, `app/src/debug/java/com/pickledgames/stardewvalleyguide/ui/shell/ShellActivity.kt`, `app/src/debug/AndroidManifest.xml`, `app/build.gradle`, `.claude/sprint-config.json`.

## Out of scope

- Migrating any other text (ASV-661 to 668). Old View screens and `res/values/strings.xml` (deleted by the cut-over). Translating game content names (D9). Localized list joins, season and weekday names and clock words that iOS has not done (SVG-555, 556).

## Acceptance criteria

- [x] `python3 tools/sync_ios_strings.py --check` passes, and fails after one byte of a generated file is changed (close-out shows both).
- [x] `L10nTest`: positional reorder, `%#@name@`, the four plural rules at n = 0, 1, 2, `trc` over `strings`, overlay over iOS, English fallback with a recorded miss, every locale mapping above.
- [x] `L10nCatalogTest`: every generated and overlay entry has all six languages and obeys the specifier rule (negative fixtures: a specifier missing from an `other` form, one added to a `one` form); duplicate overlay keys are equal; the manifest sha256 match.
- [x] `L10nSourceTest` has a negative fixture per rule (missing key, unwrapped literal, cached `val` in its direct, `listOf` and `by lazy` forms, conflicting key through `tr`) and each fails it.
- [x] `L10nSweepTest`: a fixture screen with one literal `Text` fails the harness; the same screen with `tr` passes.
- [x] `L10nFontTest` parses `res/font/pixellari.ttf`'s cmap: every character of every es, pt-BR, de and fr value is in it or in the fallback set U+2013 2014 2018 2019 201C 201D 201E 2022 2026 202F 2192 2212; `ja` and `zh-Hans` styles use `FontFamily.Default` with the matching `localeList`. A new missing letter fails it.
- [x] `L10nShellActivityTest`: `ShellActivity` re-created from `en` to `de` shows the German component strings and new screen models.
- [x] `i18n/migrated/component.txt` lists `ui/design` and `farm/FarmDisplayName.kt`; `ComponentL10nTest` sweeps the design-kit components and the farm line in pseudo and `de`.
- [x] The merged release manifest has no `localeConfig`; the debug one has it.
- [x] `git diff` shows no golden change and no changed assertion (only `const` → getter compile fixes).
- [x] Validate command green (`.claude/sprint-config.json`): CI `build` passed on the final head `69d9021f` of #411 (run 51539793326).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Run-time catalog keyed by the English text, not `R.string` | Table above; a jury is not needed for an engineering choice. |
| Numbers formatted with `toString()`, no locale grouping | Keeps today's English bytes; iOS groups thousands, recorded as a small gap. |
| No in-app language setting; Android 13+ per-app setting and the device language | iOS has only the system's per-app setting. |
| The keys that differ between iOS tables are 29 at `034ccf35`, not 27. | Recounted by the sync run (1,416 keys a language). |
| `Done`, `Completed` and `All` are `trc("CoreUI", …)`. | They differ between tables and these are CoreUI's own words. |
| An allow reason starting `id:` excuses the literal in `L10nSourceTest` only, not in a sweep. | Identity literals (`Today`, art names) must not hide the same word drawn untranslated. |
| `StardewReportButton.LABEL` draws the English `Report incorrect info` until ASV-662. | It copies an item-detail constant outside this ticket; the allow file lists it. |
| The catalog is read on a background thread (`l10n-load`); a lookup made earlier waits for it; English reads nothing. | Keeps `Application.onCreate`, which also starts billing and ads, cheap. |
| `zh` with region TW, HK or MO is English even with script Hans. | The ticket's rule read literally. |
| The key check and the stored-translation check run over all of `src/main`; the unwrapped-literal check only over listed paths. A listed path that does not exist fails. | A bad key or a cached translation is wrong anywhere. |
| Extra test file `l10n/L10nReset.kt` (the rule, the asset and in-memory sources, the allow-file reader); the application's install is tested in `L10nShellActivityTest`. | Shared by the nine tickets' tests; `StardewApp` had no test for the new calls. |
| Added `trnc(table, count, one, other, …)` to the API. | A counted string whose key differs between tables (`%@: %lld hearts`; ASV-661, 667) could not be written. |
| `ShellActivity` saves the language it drew, and on a change restores from a parcel copy of the saved state. | Saving `L10n.language` misses a change the application installed first; clearing the models emptied the maps the new screens restored from, losing typed text. |
| `pseudo` wraps the translation's own text, never its arguments (replaces "wraps every result"). | An English argument inside a translated string was invisible to the sweep. |
| The sweep excuses no guide string that is also a catalog key and skips metadata fields; it excuses Material 3's own dialog, sheet and tooltip words. | English titles such as `Quests` passed. A real exception goes in an allow file. |
| `.github/workflows/android.yml` (outside the Files line) runs `sync_ios_strings.py --check`. | CI does not run the validate command; it lists its checks. |
| The source test does not follow copies of getters (`A(Words.DONE)`, `val ROWS = build()`). | It would need the call graph across files; the worked example says to use a getter. |
| `L10nReset` leaves English after a test, not the state before it. | An application under a German qualifier installs before the rules run; restoring that left German for later tests in the sandbox (10 `ui/design` tests failed). |
| Out-of-list test edit: `crops/CropsListModelTest.kt`, two `private const val` to `private val`. | Compile fix for `const` to getter; no assertion changed. |

## Close-out

### Commands and results (local, on this Mac)

| Command | Result |
|---|---|
| `verifyRoborazziDebug --tests '*.ui.design.*' '*.ui.shell.*' '*.farm.*' '*.ui.farm.*' '*.crops.*' '*.widgets.*' '*.l10n.*'` | BUILD SUCCESSFUL; no golden changed |
| `testDebugUnitTest --tests '*.l10n.*'` | 52 tests, BUILD SUCCESSFUL |
| `assembleDebug lintDebug processReleaseMainManifest` | BUILD SUCCESSFUL |
| `check_reference_data.py`, `check_item_images.py`, `sync_ios_content.py --check`, `build_v4_id_map.py --check`, `sync_ios_strings.py --check` | all pass |
| `sync_ios_strings.py --check` after appending one space to `ios/de.json` | `edited by hand: de.json`, exit 1; restored: exit 0 |
| Second `sync` run | byte-identical |
| `localeConfig` in merged manifests | release 0, debug 1 |

The full validate command was not run locally (the Mac is shared and loaded); CI runs it.

### Install cost

Method: a temporary Robolectric test (removed) timed `L10n.install(context, Locale.GERMANY)` on the calling thread and then the first lookup, 12 rounds, on the host JVM (not a device).

- `install` on the caller's thread: 0.1 to 0.5 ms.
- Catalog read and parse (background thread; a lookup made before it ends waits): 4 to 14 ms.

### Old release screens on a German phone

Nothing changes: they draw from `res/values/strings.xml` and never call `tr`. The widgets and reminders are off in release (`new_app_surfaces_enabled` false). Installing only records the language and reads the catalog in the background.

### Tests proven to fail

Each of the first 42 tests in the eight `l10n` classes failed with its behaviour removed, then passed restored:

| Removed or broken | Failed |
|---|---|
| Positional order, `fr`/`pt-BR` plural rule, `trc` table, miss record, script Hant check, pseudo wrap, overlay order, substitution argument, count in `trn`, `%%` | the matching `L10nTest` cases (all 10) |
| Catalog specifier check, overlay language check; a key without `ja`, a second overlay with another value, a hand-edited `de.json` | all 6 `L10nCatalogTest` |
| Scan's missing-key, specifier, conflict, literal and stored checks; a new `tr` key, a stored `val` and unwrapped text in `main` | all 7 `L10nSourceTest` |
| Sweep's `Text`, `contentDescription`, custom-action, extra-window, miss and empty-screen checks; `tr` not wrapping | all 8 `L10nSweepTest` |
| Font fallback set, a CJK letter in a German value, `localeList` on the styles | all 3 `L10nFontTest` |
| `viewModelStore.clear()`, debug `localeConfig`, `install` in `onCreate`, `install` in `onConfigurationChanged` | all 3 `L10nShellActivityTest` |
| Unwrapped badge, switcher, farm line, sort-menu and empty-state words; `trc` table ignored | all 5 `ComponentL10nTest` |

After the review of `ba3e407d`, each new guard was broken once and failed, then passed restored:

| Removed or broken | Failed |
|---|---|
| The parcel copy of the saved state | `aNoteBeingTyped_survivesTheChange` |
| Saving the drawn language | `theApplicationInstallingFirst_stillGivesNewModels` |
| `resources.configuration` in `onConfigurationChanged` | `theApplicationInstallsItsLanguage_andFollowsAChange` |
| `trnc`'s table | `trncReadsACountedStringFromItsTable` |
| The early return while a language loads | `aLanguageStillLoadingIsNotReadAgain` |
| `trnc` in the scan | `aCountedStringNamesItsTableThroughTrnc` |
| The tag exemption's limit | `aTagOrRouteNameExcusesOnlyItsOwnString` |
| Metadata skip, catalog-key rule, library words, arguments left unmarked | the four new `L10nSweepTest` cases (and `pseudoWrapsEveryResultOnce`) |

The two activity tests also failed on the code of `ba3e407d` before the fix.

### Worked example for ASV-661 to 668

No shared file needs an edit: each ticket adds its own four files.

```kotlin
// Source (English stays the key)
val TITLE: String get() = tr("Shops")                        // was const val
Text(trc("CoreUI", "Done"))                                  // differs between iOS tables
Text(trn(count, "%lld animal", "%lld animals"))              // no "s" built by hand
trnc("SaveImportFeature", hearts, "%@: %lld heart", "%@: %lld hearts", name, hearts)  // counted and differs
enum class Tab(val title: String) { TODAY(L("Today")) }      // draw with tr(tab.title) or trc(table, tab.title)
```

```
app/src/main/assets/i18n/android/shops.json    only strings iOS lacks (all six languages, needs_review)
app/src/test/resources/i18n/migrated/shops.txt shops            (one per line, under .../stardewvalleyguide/)
                                               ui/shops
app/src/test/resources/i18n/allow/shops.txt    literal<TAB>reason   ("id: …" = source test only)
```

```kotlin
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h4000dp")
class ShopsL10nTest {
    @get:Rule val reset = L10nReset()
    @get:Rule val compose = createComposeRule()
    // Name "component" too: its allow entries cover what the design kit draws.
    private val sweep by lazy { L10nSweep(compose, "shops", "component", seeded = listOf("Sunny")) }

    @Test
    fun list() = sweep.screen(open = { /* open a sheet or dialog, or wait for data */ }) {
        StardewTheme(darkTheme = false) { /* the screen; build its models here with remember { … } */ }
    }

    @Test
    fun germanCounts() {
        L10nTestAssets.use("de")
        // assert a plural and a positional format
    }
}
```

- `python3 tools/sync_ios_strings.py --find "<English>"` gives the iOS key and tables.
- `ListDisplayOptionsMenu.Section(title, choices)` uses the title as its saved key: with a translated title, use `Section(key, title, choices)` and keep the English key.
- The source test cannot see a stored copy of a translating getter (`val X = StardewComponentStrings.DONE`, `A(Words.DONE)` in an enum entry, `val ROWS = build()`): write `get()`.
- The sweep no longer excuses a guide-data string that is also a catalog key (`Summer`, `Fishing`, `Community Center`). Where the screen really draws guide data, add it to the group's allow file with the reason.
- A value passed into `tr` must itself be translated, or be a seeded name, guide data or a number: the sweep sees it.
- It scans `src/main` only, not `src/debug` (`ShellActivity`).

### For ASV-668: widgets and notifications get no sweep

`L10nSweep` walks Compose semantics, so it reaches neither. Test them like this, with `L10nReset`:

- Widgets (`runGlanceAppWidgetUnitTest`, as `WidgetContentTest`): `L10n.pseudo = true`, then assert each line with `onNode(hasTextEqualTo(tr("…")))`: an unwrapped literal does not match.
- Notifications (as `ReminderReceiversTest`): with `pseudo` on, take `EXTRA_TITLE` and `EXTRA_TEXT`, remove the `⟦…⟧` spans and seeded names, and assert no letter is left.
- Both: run again after `L10nTestAssets.use("de")` and assert `L10n.misses` is empty.

### Left over

- Widgets are not redrawn on a language change (ASV-668).
- `FestivalsListModel`'s next-first sort words are a companion `val` (ASV-662 wraps them with a getter).
- Numbers are not grouped by locale (existing decision).
- All new overlay strings are `needs_review`.
- No screenshot was added: English draws as before.
