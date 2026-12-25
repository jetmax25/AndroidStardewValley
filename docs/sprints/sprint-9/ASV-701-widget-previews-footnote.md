# ASV-701: Widget picker previews and the Pro footnote

| Status | Layer | Depends on |
|--------|-------|------------|
| done | ui | ASV-625, ASV-668, ASV-699 |

**Parity row:** `docs/parity/MATRIX.md` → Widgets; Pro (paywall). Audit gaps G4 and G5 (ASV-699).
**iOS reference (at `034ccf35`):** `Packages/PurchasesFeature/Sources/PurchasesFeature/PurchasesFeatureViewController.swift` (the footnote), `StardewValleyGuide/StardewGuideWidgets/StardewGuideWidgets.swift` (names, descriptions, gallery snapshot).

Paths: `…/` = `app/src/main/java/com/pickledgames/stardewvalleyguide/`; `test/…/` = `app/src/test/java/com/pickledgames/stardewvalleyguide/`.

## Scope

- G4: the launcher's widget picker shows a picture of each of the three widgets with made-up sample content (never the player's), drawn by the widgets' own composable, in the device's language, light and dark.
- G4: the picker's name and description are right in all six languages (already shipped by ASV-668; now held to iOS's words by a test).
- G5: the Pro page's footnote is iOS's, with the assistant in it; every other line of the page compared with iOS.

**Files:** edit `app/src/main/res/xml/widget_{birthdays,locator,perfection}.xml`, `…/pro/ProModel.kt`, `app/src/main/assets/i18n/android/pro.json`, `test/…/widgets/WidgetScreenshotTest.kt`, `test/…/ui/pro/ProScreenTest.kt`, `test/…/l10n/ResourceTranslationTest.kt`; new `app/src/main/res/drawable[-<language>][-night]-xhdpi/widget_preview_*.webp` (42), `test/…/widgets/{WidgetPreviewTest,WidgetPickerTest,WidgetRendering}.kt`, `app/src/test/screenshots/widget_preview_*.png` (42); the Pro and German/Chinese paywall goldens.

## Out of scope

- The widgets themselves; `previewLayout`; Android 15 generated previews.
- G1 (ASV-700), G3 ("Open with", still open) and G6 (ASV-703).

## Acceptance criteria

Each new or changed test is seen failing with its behaviour broken, recorded in Close-out.

- [x] Each provider names its own `previewImage`, with a file for each of the seven languages, light and dark (`WidgetPickerTest`).
- [x] Each shipped picture is what the widget draws over the sample content (`WidgetPreviewTest`, under `verifyRoborazziDebug`), and no wiki sprite is in it (`scripts/check_sprites.py`).
- [x] The six picker strings in each language are iOS's (`ResourceTranslationTest`).
- [x] The footnote is iOS's, in English and the six languages (`ProScreenTest`).
- [x] The picker checked on the emulator: `docs/sprints/sprint-9/demo/ASV-701/`.
- [x] Validate command green (CI): CI `build` passed on the final head `8102cef0` of #444 (run 51787261618).

## Decisions taken by agents

| Decision | Why |
|---|---|
| `previewImage` only; no `previewLayout`, no generated previews | It is the one that works on every supported version (29 to 35). A `previewLayout` would be a second, hand-written copy of each widget; generated previews are 15+ and need a call at run time. |
| A picture per language and theme (42 files), lossless WebP, xhdpi | iOS's gallery draws in the device's language. 268 KB in all. |
| The golden is a PNG; the shipped WebP is made from it with `cwebp` when recording | Roborazzi writes no WebP without a new dependency, and Robolectric's encoder writes six times the bytes. Recording needs `brew install webp`; CI only reads. |
| Sample content: Spring 4, Year 2, Kent's birthday, four villagers, 42 %, Pro unlocked | iOS's gallery shows the player's own snapshot; a static picture cannot, and must not. |
| The footnote's claim checked: no assistant code reads Pro | `grep -rn 'isPro\|ProEntitlement' …/assistant …/ui/assistant` finds nothing. |
| Other Pro page lines: left as they are | Same as iOS except Google Play for App Store and iTunes, no iCloud benefit (D5), and no store error text in the restore alert (ASV-601). |

## Close-out

**Commands** (local; the full validate command is left to CI): `assembleDebug assembleRelease lintDebug testDebugUnitTest` over `widgets`, `pro`, `l10n` and `assistant`, and the Python checks. `verifyRoborazziDebug`'s goldens were recorded for the preview, Pro, language and widget screenshot classes.

**APK size** (release, unsigned): 62,182,354 → 62,514,456 bytes, +332,102 (the 42 WebP files are 267,532 of it).

**Goldens changed, opened:** `pro_{free,owned}_{light,dark}`, `l10n_paywall_{de,zh-Hans}`: the footnote now ends with the assistant and is one line longer. The widget goldens are unchanged by moving their renderer to `WidgetRendering.kt`.

**Each new or changed test seen failing:**

| Test | Broken by | Failed with |
|---|---|---|
| `eachWidgetNamesItsOwnPicture` | no `previewImage` on the Locator | 0 in its place |
| `thePicturesFollowTheLanguageAndTheTheme` | the German dark Birthdays file removed | the light file loaded |
| `WidgetPreviewTest` (shipped file) | Perfection's picture copied over Birthdays' (es); the German dark file removed | not the golden's picture |
| `WidgetPreviewTest` (golden) | the widget's padding 12 → 16 dp | all seven "is changed" |
| `theWidgetPickersWordsAreTheIosCatalogs` | a German label changed | values-de differs |
| `theFootnoteIsIosWordsInEveryLanguage` | the old `ProModel.kt` | the old English line |
