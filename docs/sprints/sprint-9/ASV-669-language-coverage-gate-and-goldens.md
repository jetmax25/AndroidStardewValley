# ASV-669: Close the languages row: whole-app coverage, per-language goldens and a live language change

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-661, ASV-662, ASV-663, ASV-664, ASV-665, ASV-666, ASV-667, ASV-668 |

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

- [ ] `L10nCompleteTest` passes and fails when a new `.kt` file with a literal is added to an unlisted package.
- [ ] `ShellL10nSweepTest` green in pseudo and all six languages; it fails when one hub row title is drawn untranslated.
- [ ] 15 goldens committed and verified on Linux CI; the CJK ones show glyphs (a test asserts two goldens `ja` and `zh-Hans` differ from `en` and `hasGlyph` for U+8A2D, U+8BBE under Robolectric).
- [ ] The PR body lists the rows (MATRIX "6 languages" with the ticket list).
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Three languages in goldens | de is the longest, ja and zh-Hans prove the font fallback; es, fr, pt-BR are covered by the sweep. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
