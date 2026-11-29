# ASV-128: Port the Stardew backdrop

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-127 |

**Parity row:** component gap for Today, item detail and the hubs (`docs/sprints/BACKLOG.md` 2.9)
**iOS reference (at `034ccf35`):** `Packages/CoreUI/Sources/CoreUI/Foundation/StardewTheme+SwiftUI.swift:225-263` (`StardewBackground`, `stardewBackground()`, `StardewBackdrop`); `Foundation/StardewTheme.swift:634-660` (`makeBackdropView`: `screenBackground` colour, `splash_bg` aspect-fill, blur at `blurAlpha` following appearance); Android token `ui/design/StardewArtTokens.kt` `Backdrop`.

## Scope

- `ui/design/StardewBackground.kt`: `Modifier.stardewBackground()` / `StardewBackground { }`: `surfaceScreen` colour, `splash_bg` aspect-fill (through `StardewArtCache`), blur (`Modifier.blur` on API 31+, a pre-blurred downsample below) at `StardewArtTokens.Backdrop` alpha; hidden from TalkBack.
- Catalog section, `ANDROID.md` row `StardewBackground` → ported, goldens.

Files: `ui/design/StardewBackground.kt`, `ComponentCatalog.kt`, `ComponentScreenshotTest.kt`, `docs/design-system/ANDROID.md`, goldens `component_backdrop_{light,dark}.png`.

## Out of scope

- Applying it to screens (ASV-131, ASV-134, ASV-143 do).

## Acceptance criteria

- [ ] Goldens committed (a small tolerance like `MAP_SPRITE` allowed only if Linux/macOS sampling differs; recorded in Decisions).
- [ ] A test: the backdrop adds no TalkBack node.
- [ ] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
