# ASV-660: Add the translation mechanism: iOS catalogs, a run-time lookup keyed by the English text, and the coverage checks

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | infra | every Sprint 8 ticket merged |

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

- [ ] `python3 tools/sync_ios_strings.py --check` passes, and fails after one byte of a generated file is changed (close-out shows both).
- [ ] `L10nTest`: positional reorder, `%#@name@`, the four plural rules at n = 0, 1, 2, `trc` over `strings`, overlay over iOS, English fallback with a recorded miss, every locale mapping above.
- [ ] `L10nCatalogTest`: every generated and overlay entry has all six languages and obeys the specifier rule (negative fixtures: a specifier missing from an `other` form, one added to a `one` form); duplicate overlay keys are equal; the manifest sha256 match.
- [ ] `L10nSourceTest` has a negative fixture per rule (missing key, unwrapped literal, cached `val` in its direct, `listOf` and `by lazy` forms, conflicting key through `tr`) and each fails it.
- [ ] `L10nSweepTest`: a fixture screen with one literal `Text` fails the harness; the same screen with `tr` passes.
- [ ] `L10nFontTest` parses `res/font/pixellari.ttf`'s cmap: every character of every es, pt-BR, de and fr value is in it or in the fallback set U+2013 2014 2018 2019 201C 201D 201E 2022 2026 202F 2192 2212; `ja` and `zh-Hans` styles use `FontFamily.Default` with the matching `localeList`. A new missing letter fails it.
- [ ] `L10nShellActivityTest`: `ShellActivity` re-created from `en` to `de` shows the German component strings and new screen models.
- [ ] `i18n/migrated/component.txt` lists `ui/design` and `farm/FarmDisplayName.kt`; `ComponentL10nTest` sweeps the design-kit components and the farm line in pseudo and `de`.
- [ ] The merged release manifest has no `localeConfig`; the debug one has it.
- [ ] `git diff` shows no golden change and no changed assertion (only `const` → getter compile fixes).
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Run-time catalog keyed by the English text, not `R.string` | Table above; a jury is not needed for an engineering choice. |
| Numbers formatted with `toString()`, no locale grouping | Keeps today's English bytes; iOS groups thousands, recorded as a small gap. |
| No in-app language setting; Android 13+ per-app setting and the device language | iOS has only the system's per-app setting. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
