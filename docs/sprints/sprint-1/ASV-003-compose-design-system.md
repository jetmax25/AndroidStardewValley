# ASV-003: Add Jetpack Compose and port the iOS design system

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-002 |

**Parity row:** `docs/parity/MATRIX.md` → Compose + design system (decisions D3, D4, A4)
**iOS reference (at `034ccf35`):** `docs/design-system/GUIDELINES.md`, `docs/design-system/INVENTORY.md`, `Packages/CoreUI/Sources/CoreUI/Foundation/`, `Packages/CoreUI/Sources/CoreUI/Components/`, `Packages/CoreUI/Sources/CoreUI/Patterns/`

## Scope

- Enable Compose (Kotlin Compose compiler plugin, Compose BOM, Material3 only as a base, `activity-compose`, `navigation-compose`). Introduce `gradle/libs.versions.toml` for the new dependencies.
- New package `com.pickledgames.stardewvalleyguide.ui.design`: tokens ported from iOS Foundation — colour roles (light + dark), type roles using the existing Pixellari font (`res/font`), spacing, radius, elevation, motion. One `StardewTheme {}` composable. Every token cites its iOS source file in a KDoc line.
- Components and patterns, Compose equivalents of the iOS ones listed in INVENTORY.md that S2–S3 need first: wooden tab strip, hub screen + `HubRow`, list screen (search, controls row, display toggles), standard row with sprite lead, detail header, section header, check-off row, empty state, Pro badge. Write `docs/design-system/ANDROID.md` mapping each iOS component → Compose component (and listing the ones not yet ported).
- Test stack per A4: Robolectric + `compose-ui-test-junit4` + Roborazzi. One screenshot test per component in light and dark; goldens committed under `app/src/test/screenshots/`.
- Add a debug-only `DesignSystemCatalogActivity` that shows every component (not reachable in release).

## Out of scope

- Any real feature screen; the app shell (ASV-007); replacing old screens.

## Acceptance criteria

- [ ] `./gradlew verifyRoborazziDebug` (or the project's equivalent) passes with committed goldens for every component, light and dark.
- [ ] `docs/design-system/ANDROID.md` maps every iOS INVENTORY component, marking ported / later.
- [ ] Release APK does not contain `DesignSystemCatalogActivity` (manifest in `src/debug`), checked with `aapt dump xmltree` or similar.
- [ ] Old screens unchanged: existing unit tests and validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out
