# ASV-128: Port the Stardew backdrop

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-127 |

**Parity row:** component gap for Today, item detail and the hubs (`docs/sprints/BACKLOG.md` 2.9)
**iOS reference (at `034ccf35`):** `Packages/CoreUI/Sources/CoreUI/Foundation/StardewTheme+SwiftUI.swift:225-263` (`StardewBackground`, `stardewBackground()`, `StardewBackdrop`); `Foundation/StardewTheme.swift:634-660` (`makeBackdropView`: `screenBackground` colour, `splash_bg` aspect-fill, blur at `blurAlpha` following appearance); Android token `ui/design/StardewArtTokens.kt` `Backdrop`.

## Scope

- `ui/design/StardewBackground.kt`: `Modifier.stardewBackground()` / `StardewBackground { }`: `surfaceScreen` colour, `splash_bg` aspect-fill (through `StardewArtCache`), blur (`Modifier.blur` on API 31+, a pre-blurred downsample below) at `StardewArtTokens.Backdrop` alpha; hidden from TalkBack.
- Catalog section, `ANDROID.md` row `StardewBackground` → ported, goldens.

Files: `ui/design/StardewBackground.kt`, `ComponentCatalog.kt`, `ComponentScreenshotTest.kt`, `docs/design-system/ANDROID.md`, goldens `component_backdrop_{light,dark}.png`.

## Out of scope

- Applying it to screens (ASV-131, ASV-134, ASV-143 do).

## Acceptance criteria

- [x] Goldens committed (a small tolerance like `MAP_SPRITE` allowed only if Linux/macOS sampling differs; recorded in Decisions).
- [x] A test: the backdrop adds no TalkBack node.
- [x] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The blur is a software blur (three box passes ≈ Gaussian, then saturation and tint, then 90% over the sharp art), made once per size and appearance in the art's own pixels on `Dispatchers.Default`, cached, on **every** API level; `Modifier.blur` / `RenderEffect` is not used, so no below-31 fallback is needed. | Works on minSdk 29 with one code path; the same pixels on every API level and in Robolectric (a `RenderEffect` is not applied by a software-canvas capture, so a 31+ golden could show unblurred art); no live full-screen effect each frame. |
| `UIBlurEffect(style: .regular)` is approximated with the values the system styles are known to use: light σ 30 dp, white at 30%; dark σ 20 dp, grey 0.11 at 73%; saturation 1.8 in both (`StardewBackdropBlur`). | iOS does not publish the effect's parameters, and the iOS tests only check the style and the 0.90 alpha. |
| The art and the blur are composited into one bitmap in the art's pixels, then drawn aspect-fill with bilinear filtering. | Blending and bilinear scaling are both linear, so this equals blending on screen, at one draw per frame. |
| The no-TalkBack-node test is a new file, `StardewBackgroundTest.kt`, not a case in `StardewComponentsTest`. | Keeps the ticket off a file other open tickets may edit. |
| Goldens are exact; no tolerance. | CI on Linux matched the macOS goldens exactly (PR #64, run 46321763279). |

## Close-out

- `ui/design/StardewBackground.kt`: `StardewBackground { }`, `Modifier.stardewBackground()`, `StardewBackdropBlur`. Art through `SpriteResolver` → `StardewArtCache` (`rememberStardewBitmap`), the blurred composite made off the main thread and tracked by `StardewArtCache.isIdle`.
- Catalog section "Backdrop"; goldens `component_backdrop_{light,dark}.png`; `ANDROID.md` row `StardewBackground` → ported, count line updated.
- Tests: `StardewBackgroundTest` (no TalkBack node with `StardewBackground` or the modifier; blur maths).
- Validate command green locally (`BUILD SUCCESSFUL`; the four Python checks ok). CI green on PR #64 (build, 3m16s).
