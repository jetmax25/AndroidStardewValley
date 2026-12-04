# ASV-452: Draw pixel art identically on every machine (deterministic nearest-neighbour scaling)

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | — |

**Origin:** an orchestrator-created design-lane follow-up to ASV-449, added to sprint 6a mid-sprint. It unblocks ASV-421 (PR #236, the crop page), whose goldens differ on Linux CI and which must not add a threshold.
**Parity row:** — (design system on ticked rows)
**iOS reference (at `034ccf35`):** `Packages/CoreUI/Sources/CoreUI/Foundation/StardewArtTokens.swift` (`HubIcon.magnificationFilter = .nearest`): pixel art is drawn nearest-neighbour.

## Problem

- LANES rule 4: goldens are exact on Linux, and no golden threshold is raised to pass.
- Some shared components draw sprite art at sizes that are not a whole multiple of the art, and no density makes them tie-free:
  - `StardewDetailHeader`: 48 px or 96 px art in a 138 px box.
  - `StardewStatsBlock`: the Health and Energy icons, 48 px art drawn at 36 px.
- Compose's `FilterQuality.None` scaling (Skia, floating point) picks a different source pixel on the Mac and on Linux CI where a destination pixel's centre lands exactly on a source pixel's edge (a tie), so the goldens differ by about 100 px.
- `FishingScreenshotTest` works around it with a 0.05 % per-shot threshold (`SPRITES`) on its detail shots.

## Scope

- `…/ui/design/StardewArt.kt` `drawFitted` (the one drawing path of `StardewArtImage`, which every shared component and screen uses for sprites): when the fitted size is not the same whole multiple of the art on both axes, draw a copy pre-scaled in Kotlin at the device-pixel size, 1:1. Whole multiples (1×, 2×, …) keep Skia's own scaling, which never ties.
- New `…/ui/design/StardewArtScaler.kt`: integer nearest-neighbour sampling, cached per (decoded art, size), bounded by bytes; `StardewArtCache.clear()` clears it too.
- `test/…/ui/checklists/fishing/FishingScreenshotTest.kt`: remove the `SPRITES` threshold.
- Re-record every golden whose pixels change (tie pixels only), listed in the PR.

## Out of scope

- The other screenshot tests' thresholds (Today, Item detail, Museum, Search, Birthdays, Villager detail, Heart events, Cooking, Shell, the component catalog). They may now be exact; removing them is a follow-up, as several of those test files belong to open PRs.
- The plank's nine-slice (`StardewPlank.kt`), `StardewProGate.kt` and the blurred backdrop (`StardewBackground.kt`): they draw outside `drawFitted`.
- `ComponentCatalog.kt`, `ComponentScreenshotTest.kt`, `ANDROID.md`, `StardewHub.kt` (ASV-407 holds them; LANES single-writer hotspots).

**Files:** `…/ui/design/StardewArt.kt`, new `…/ui/design/StardewArtScaler.kt`, new `test/…/ui/design/StardewArtScalerTest.kt`, `test/…/ui/checklists/fishing/FishingScreenshotTest.kt`, the goldens whose tie pixels change (listed in the PR), this ticket.

## Acceptance criteria

- [x] `StardewArtScalerTest`: the pre-scaler's output for a fixed small bitmap and size equals a hand-computed pixel grid; the source indices at known ties (2 → 3, 4 → 3, 48 → 138) are the exact answers; whole multiples skip the pre-scale; a bitmap's premultiplied words are copied untouched.
- [x] `FishingScreenshotTest` has no threshold, and its goldens pass on Linux CI.
- [x] Every golden whose pixels change at a tie is re-recorded and listed in the PR with the reason ("deterministic scaling at tie pixels"); ±1 blend differences the comparator accepts are left as recorded (see Decisions).
- [x] `verifyRoborazziDebug`, the `ui.design.*` tests and `lintDebug` green locally; Linux CI green with no threshold for these components.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Sample at the pixel centre and settle a tie on the lower pixel, `((2d + 1) × src − 1) / (2 × dst)`, not the suggested left edge `(d × src) / dst`. | Skia's `FilterQuality.None` samples at the centre. A temporary Robolectric test (deleted: its answer is the platform's Skia) drew unique-colour bitmaps straight onto a bitmap canvas on the Mac at 12 sizes (48 → 36, 48 → 138, 96 → 138, 16 → 36, 48 → 24, 64 → 50, 256 → 100, 48 → 60, 128 → 96, 48 → 72, 16 → 26, 32 → 87; both axes, at offsets 0 and 7): this formula matched every pixel, ties included, so most Mac goldens keep their pixels. The left-edge formula would shift whole columns of every scaled sprite. Inside Compose, Skia's tie choice also depends on the layer's matrix, so a few shots still differ at tie pixels (the four goldens below). |
| Re-record only the goldens `verifyRoborazziDebug` fails (4), not all 133 a full `recordRoborazziDebug` rewrites. | A 1:1 draw goes through Skia's sprite blitter instead of the scaled one, so half-transparent edge pixels of pre-scaled art blend ±1 in one channel (measured: `fishing_list_light`, 160 px, all ±1). Roborazzi's comparator already treats those as equal on the Mac and on Linux (the 1× art has always used that blitter), so rewriting them would only add binary conflicts with every open PR's goldens (#236, #237, #227 …). Every golden that changes by a whole pixel (a tie) fails verify and is re-recorded. |
| The pre-scale lives in `drawFitted`, not in each component. | `StardewArtImage` → `drawFitted` is the one path every component uses; fixing it there fixes the detail header, the stats block and every scaled sprite at once. |
| Only "the same whole multiple on both axes" skips the pre-scale; a shrink (even by ½) is pre-scaled. | `(d + 0.5) / k` is never whole for an enlargement by k, so it cannot tie; a shrink by 2 samples at `2d + 1`, exactly on an edge, every pixel. |
| Pixels are copied raw (`copyPixelsToBuffer`), not through `getPixels`/`setPixels`. | `getPixels` unpremultiplies and `setPixels` premultiplies again, which can change a half-transparent pixel. |
| The cache keys on the decoded `ImageBitmap` by identity and the size, at a sixteenth of the heap. | The art cache already shares one decode per drawable and sample size, so identity is stable; rows of one sprite at one size share one pre-scale. |
| A failed pre-scale (out of memory) draws the art through Skia as before. | A blank would be worse than a possible tie pixel. |
| The sprint README's ticket table is not edited. | The ticket was added mid-sprint by the orchestrator; the README is shared by every lane. |

## Close-out

Done. Files: `…/ui/design/StardewArt.kt` (`drawFitted` pre-scales any size but the same whole multiple on both axes and draws 1:1; `StardewArtCache.clear()` clears the pre-scales), new `…/ui/design/StardewArtScaler.kt`, new `test/…/ui/design/StardewArtScalerTest.kt` (5 tests), `test/…/ui/checklists/fishing/FishingScreenshotTest.kt` (`SPRITES` threshold and its import removed).

Goldens re-recorded ("deterministic scaling at tie pixels"; whole-pixel changes at the rows and columns where a sample lands on an edge):
- `fish_detail_light.png`, `fish_detail_dark.png`: 124 px each, the stats block's Health and Energy icons (48 → 36) and the 42 × 30 location art at 96 × 69.
- `fish_detail_legendary_light.png`: 281 px, the same icons and art.
- `museum_detail_lost_book_light.png`: 185 px on 4 rows, the detail header's 48 px art in 138 px.

What was seen:
- Local (after merging `origin/master` at `19de3eb4`): `verifyRoborazziDebug` over the whole suite (2675 tests, every `ui.design.*` test and every golden) passed but for one non-screenshot test per run, a different one each time under the full-suite load (`FishPondsScreenTest.theCriteriaWalk…` line 150, then `EquipmentScreenTest.tickingGalaxySword…` line 164), each green when re-run alone; `lintDebug` green (no new error; two `UseKtx` warnings on `Bitmap.createBitmap`, as the rest of the tree).
- With the exact-tie rounding (`((2d + 1) × src) / (2 × dst)`) a full record changed 133 goldens (up to 22 919 px in `heart_events_light`); with the lower-pixel rule only these four fail verify.
