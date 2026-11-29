# ASV-003: Add Jetpack Compose and port the iOS design tokens

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-002 |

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

- [ ] `./gradlew verifyRoborazziDebug` (or the project's equivalent) passes with committed token goldens, light and dark.
- [ ] `docs/design-system/ANDROID.md` exists, maps every iOS token file and every INVENTORY component (all components marked "ASV-009 / later").
- [ ] Release APK does not contain `DesignSystemCatalogActivity` (manifest in `src/debug`), checked with `aapt dump xmltree` or similar.
- [ ] Old screens unchanged: existing unit tests and validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out
