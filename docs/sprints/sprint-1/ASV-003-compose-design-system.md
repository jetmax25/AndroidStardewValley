# ASV-003: Add Jetpack Compose and port the iOS design tokens

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-002 |

**Parity row:** `docs/parity/MATRIX.md` → Compose + design system (decisions D3, D4, A4)
**iOS reference (at `034ccf35`):** `docs/design-system/GUIDELINES.md`, `Packages/CoreUI/Sources/CoreUI/Foundation/` (incl. `StardewArt*.swift`), the iOS fonts (Pixellari and the Upheaval display font, with their licence files)

## Scope

- Enable Compose (Kotlin Compose compiler plugin, Compose BOM, Material3 only as a base, `activity-compose`, `navigation-compose`). Introduce `gradle/libs.versions.toml` for the new dependencies.
- New package `com.pickledgames.stardewvalleyguide.ui.design`: tokens ported from iOS Foundation — colour roles (light + dark), type roles using Pixellari (already in `res/font`) and the Upheaval display font (copy from iOS with its licence), spacing, radius, elevation, motion. One `StardewTheme {}` composable. Every token cites its iOS source file in a KDoc line.
- Components and patterns are ASV-009.
- Test stack per A4: Robolectric + `compose-ui-test-junit4` + Roborazzi. A token swatch screenshot (colours, type ramp) in light and dark; goldens committed under `app/src/test/screenshots/`.
- Add a debug-only `DesignSystemCatalogActivity` that shows the tokens; ASV-009 adds components to it (not reachable in release).

## Out of scope

- Components and patterns (ASV-009); any feature screen; the app shell (ASV-007); replacing old screens.

## Acceptance criteria

- [x] `./gradlew verifyRoborazziDebug` (or the project's equivalent) passes with committed token goldens, light and dark.
- [x] `docs/design-system/ANDROID.md` exists, maps every iOS token file and every INVENTORY component (all components marked "ASV-009 / later").
- [x] Release APK does not contain `DesignSystemCatalogActivity` (manifest in `src/debug`), checked with `aapt dump xmltree` or similar.
- [x] Old screens unchanged: existing unit tests and validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| `compileSdk` 36 → 37 (`targetSdk` stays 35, `minSdk` 29). | Every Compose BOM from 2026.09.00 (Compose UI 1.12) and `navigation-compose` 2.10.2 (which pulls `lifecycle-*-compose` 2.11) refuse to build below compileSdk 37 (AAR metadata check). `navigation-compose` cannot be older than the app's `navigation-fragment` 2.10.2 (one aligned group). compileSdk changes no runtime behaviour; AGP installed platform 37 itself. |
| Compose BOM `2026.09.00` (Compose 1.12.1, Material 3 1.4.0), not the newest `2026.11.01`. | 2026.11.01 needs compileSdk 37.1, which in AGP 9 needs the minor-API `compileSdk { release(37) { minorApiLevel … } }` form. Moving to it is a one-line follow-up when wanted. |
| `activity-compose` 1.13.0, `navigation-compose` 2.10.2, Roborazzi 1.79.0, Compose compiler plugin = Kotlin 2.4.21. | Match the app's existing `activity` 1.13.0 and `navigation-*` 2.10.2; Roborazzi latest; the compiler plugin must equal the Kotlin plugin on the classpath. |
| Release runtime classpath changes besides the 50 new Compose artifacts: `emoji2` 1.3.0 → 1.4.0, `window` 1.0.0 → 1.5.0, `navigationevent` 1.0.0 → 1.1.2, `compose runtime-annotation` 1.9.0 → 1.12.1 (all transitive, minor versions). | Measured with `:app:dependencies --configuration releaseRuntimeClasspath` on `origin/master` and on this branch. No other library moved, so old screens run the same code. |
| One palette for light and dark: `StardewColors.light == StardewColors.dark`, and the light and dark goldens are the same picture. | iOS keeps one palette for both appearances (GUIDELINES "Colour roles", its 3a Q1); only the blur over the art follows the appearance, and that blur is a component (ASV-009). Inventing a dark palette would break parity. The test pair is kept so a role that starts to differ shows. |
| iOS points → dp and text points → sp, one to one. One font scale for all text; each role keeps its iOS text style as a reference. | Android has no per-style `UIFontMetrics`; sp scaling is the platform's Dynamic Type. The hard shadow's 1/2 dp rule reads the drawn size (sp × font scale), as iOS reads the drawn point size. |
| Text styles (`StardewTextStyle`) carry the iOS default sizes (largeTitle 34 … caption2 11, headline semibold in the system font). | iOS `primaryFont(textStyle:)` draws the pixel face at the style's default size; those sizes are UIKit's, not in the repo, so they are written here once. |
| Reduce Motion = the system "Remove animations" (animator duration scale 0). | Android's equivalent of iOS Reduce Motion; the token, not the caller, applies it (as iOS). |
| Upheaval: copied byte-for-byte; no licence file exists upstream, so `docs/design-system/fonts/UPHEAVAL-LICENSE.md` records provenance and the font's own copyright record. | The iOS repo at `034ccf35` has no licence or readme for it (its tree has no path containing `licen` or `upheav` but the font, and `Fonts/` holds only the three font files). Same stance as iOS (D6 for the art). Follow-up for the owner to recover Ænigma's readme. |
| Material 3 base: all 48 colour roles of Material 3 1.4.0 set from Stardew roles by the full `ColorScheme` constructor (one table for both appearances; `surfaceTint` transparent), and every type slot a Stardew face. Mapping table in `ANDROID.md` ("Material 3 base"). | "Material3 only as a base" and D3 "not Material-default". Round 1 found 29 roles left at Material's baseline (purple `surfaceTint`, near-white containers); `StardewMaterialSchemeTest` now fails if any role is not wired to a Stardew role or keeps a baseline value. Stock widgets still choose their own role combination, so ASV-009 components set the role a place needs explicitly. |
| Catalog in `src/debug` (manifest + code), exported so `adb shell am start` can open it; its tests in `src/testDebug`. | Release must not contain it (checked in the APK); a test of debug-only code compiles only for the debug unit tests. |
| Goldens written to `app/src/test/screenshots/` by explicit path, and `roborazzi.outputDir` points there too. | The ticket's location; one place for record and verify. |
| CI runs `verifyRoborazziDebug` in the same Gradle call as `testDebugUnitTest` (one test run, in verify mode) and uploads `app/build/outputs/roborazzi/` with the reports. | Without it CI would never compare the goldens. Checked: overwriting one golden with another made `testDebugUnitTest verifyRoborazziDebug` fail on exactly that test. |
| Screenshot and catalog tests run under a plain `android.app.Application`. | The real `StardewApp` starts ads, billing and Dagger, which a token shot does not need. |
| 33 new lint warnings `UseTomlInstead` (the old dependencies in `app/build.gradle`) left as warnings, not baselined and not migrated. | Scope says the catalog is for the new dependencies; moving all old ones is a separate mechanical change (Follow-up). Warnings do not gate the build. |
| Text sizes go through the screen's `Density` (`sp.toDp()`, and `dp.toSp()` for a cap), not "sp × font scale". | Android 14+ scales sp non-linearly above about 1.03; the hard-shadow rule and the bar caps read the size actually drawn (round 1). |
| `rememberReduceMotion` observes the animator-duration setting with a `ContentObserver`. | Follows a change while the screen is open, as iOS reads it on every call (round 1). |
| `material-icons-core` added (via the BOM, 1.7.8); the "open in new" glyph is not in it, so ASV-009 draws the external-link mark as its own `ImageVector`. | ASV-009 may not edit build files; `material-icons-extended` is too large for one glyph. |
| CJK fallback keys on the device's first locale, not the app's resolved localization as iOS does. Recorded in `ANDROID.md`, left for S9. | They differ only for a locale the app does not ship (`ko`, `zh-Hant`, `ja` before S9); S9 adds the languages. |
| `StardewFontBindings.swift`, `UIColorExtensions.swift`, `NibFileOwnerLoadable.swift` not ported. | UIKit re-binding, hex init and nib loading have no Compose use; Compose recomposes on a theme change. Mapped in `ANDROID.md`. |

## Close-out

- Build: `gradle/libs.versions.toml` (new), root `build.gradle` (Compose compiler and Roborazzi plugins), `app/build.gradle` (`compileSdk 37`, `compose true`, Compose BOM, `activity-compose`, `navigation-compose`, test stack, `roborazzi.outputDir`), `.github/workflows/android.yml` (adds `verifyRoborazziDebug`, uploads Roborazzi output).
- Tokens: `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/design/` — `StardewColors.kt`, `StardewTypography.kt`, `StardewSpacing.kt`, `StardewRadius.kt`, `StardewElevation.kt`, `StardewMotion.kt`, `StardewNamedSizes.kt`, `StardewArtTokens.kt`, `StardewChrome.kt`, `StardewTheme.kt`. Font: `app/src/main/res/font/upheaval.ttf` (sha256 `60ddb78d…`, identical to iOS `upheavtt.ttf`); `pixellari.ttf` already identical to iOS (sha256 `fd608a26…`).
- Catalog (debug only): `app/src/debug/AndroidManifest.xml`, `app/src/debug/java/…/ui/design/catalog/DesignSystemCatalogActivity.kt`, `DesignSystemCatalog.kt`; label in `app/src/debug/res/values/strings.xml`.
- Tests: `StardewTokensTest` (10) and `StardewMaterialSchemeTest` (2) in `app/src/test`;, `TokenScreenshotTest` (5 goldens) and `DesignSystemCatalogActivityTest` (2) in `app/src/testDebug`. Goldens: `app/src/test/screenshots/tokens_colours_{light,dark}.png`, `tokens_type_{light,dark}.png`, `tokens_type_system_light.png`.
- Docs: `docs/design-system/ANDROID.md` (all 14 iOS Foundation files; all 82 INVENTORY rows: 15 Foundation (14 mapped or not ported with a reason, `StardewBackground` ASV-009 / later), 67 components and patterns "ASV-009 / later"), `docs/design-system/fonts/UPHEAVAL-LICENSE.md`.
- `./gradlew assembleDebug testDebugUnitTest verifyRoborazziDebug lintDebug` → `BUILD SUCCESSFUL`, 49 unit tests, 0 failures; lint `Lint found 33 warnings (and 24 errors and 1988 warnings filtered by baseline lint-baseline.xml)` (the 33 are `UseTomlInstead`); baseline not regenerated. Python checks: `Reference data ok. 830 image names checked, 0 use the placeholder.`, `placeholders 0` / `missing 0`, `guidedata check ok: 79 files match MANIFEST.json`.
- Verify really compares: with `tokens_colours_light.png` overwritten by another golden, `./gradlew testDebugUnitTest verifyRoborazziDebug` → `TokenScreenshotTest > colourRoles_light FAILED`, `BUILD FAILED`; golden restored.
- Release APK: `aapt dump xmltree app-release-unsigned.apk AndroidManifest.xml | grep -c DesignSystemCatalogActivity` → `0` (debug APK → `1`); the class name occurs 0 times in the release `classes*.dex` (9 in debug).
- Round 1 fixes: full Material 3 scheme + `StardewMaterialSchemeTest`; `material-icons-core`; `verifyRoborazziDebug` added to the validate command (`.claude/sprint-config.json`, `docs/parity/PROCESS.md`); density-based drawn size; live Reduce Motion; counts and the unsourced "freeware" sentence fixed. Merged `origin/master` (ASV-005), no conflict.
- Follow-ups: move the old dependencies to the catalog (clears `UseTomlInstead`); Compose BOM 2026.11.01 with compileSdk 37.1; recover the Upheaval licence text; release has no R8 and the APK grows 39.7 → 56.3 MB with Compose (own ticket, own D11 risk); an Android counterpart of iOS `StardewFont.primary(size, relativeTo:)` for ASV-009; CJK fallback by resolved app locale (S9).
