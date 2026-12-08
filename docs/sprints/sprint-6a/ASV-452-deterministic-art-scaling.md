# ASV-452: Draw pixel art identically on every machine (deterministic nearest-neighbour scaling)

| Status | Layer | Depends on |
|--------|-------|------------|
| done | ui | — |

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

- `…/ui/design/StardewArt.kt` `drawFitted` (the one drawing path of `StardewArtImage`, which every shared component and screen uses for sprites): when the fitted size is not the same whole multiple of the art on both axes, draw a copy pre-scaled in Kotlin at the device-pixel size, 1:1, through a no-op colour filter. Whole multiples (1×, 2×, …) keep Skia's own scaling, which never ties.
- New `…/ui/design/StardewArtScaler.kt`: integer nearest-neighbour sampling, cached per (decoded art, size), bounded by bytes; `StardewArtCache.clear()` clears it too.
- `test/…/ui/checklists/fishing/FishingScreenshotTest.kt`: remove the `SPRITES` threshold.
- Re-record every golden whose pixels change on the Mac, listed in the PR.

## Out of scope

- The other screenshot tests' thresholds (Today, Item detail, Museum, Search, Birthdays, Villager detail, Heart events, Cooking, Shell, the component catalog). They may now be exact; removing them is a follow-up.
- The plank's nine-slice (`StardewPlank.kt`), `StardewProGate.kt` and the blurred backdrop (`StardewBackground.kt`): they draw outside `drawFitted`.
- Who calls `StardewArtCache.clear()`: nothing in `src/main` does (only tests); wiring it to `onTrimMemory` predates this ticket.
- `ComponentCatalog.kt`, `ComponentScreenshotTest.kt`, `ANDROID.md`, `StardewHub.kt` (LANES single-writer hotspots).

**Files:** `…/ui/design/StardewArt.kt`, new `…/ui/design/StardewArtScaler.kt`, new `test/…/ui/design/StardewArtScalerTest.kt`, `test/…/ui/checklists/fishing/FishingScreenshotTest.kt`, the goldens whose pixels change (listed in the PR), this ticket.

## Acceptance criteria

- [x] `StardewArtScalerTest`: the pre-scaler's output for a fixed small bitmap and size equals a hand-computed pixel grid; the source indices at known ties (2 → 3, 4 → 3, 48 → 138) are the lower pixel; whole multiples skip the pre-scale; a bitmap's words are copied untouched; `StardewArtCache.clear()` drops the pre-scales.
- [x] `FishingScreenshotTest` has no threshold, and its goldens pass on Linux CI. (Threshold removed; ticked when CI is green on the head.) **Close-out:** CI `build` green on PR #241's head `5d94fcc4` (the full validate command on Linux).
- [x] Every golden whose pixels change on the Mac is re-recorded and listed in the PR ("deterministic scaling at tie pixels"; 45 goldens).
- [x] `verifyRoborazziDebug`, the `ui.design.*` tests and `lintDebug` green locally; Linux CI green with no threshold for these components. (Ticked when CI is green on the head.) **Close-out:** CI `build` green on PR #241's head `5d94fcc4` (the full validate command on Linux).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Sample at the pixel centre and settle a tie on the lower pixel, `((2d + 1) × src − 1) / (2 × dst)`, not the suggested left edge `(d × src) / dst`. | Skia's `FilterQuality.None` samples at the centre. A temporary Robolectric test (deleted: its answer is the platform's Skia) drew unique-colour bitmaps straight onto a bitmap canvas on the Mac at 12 sizes, both axes, offsets 0 and 7: this formula matched every pixel, ties included. The left-edge formula would shift whole columns of every scaled sprite. Inside Compose, Skia's tie choice also depends on the layer's matrix, so shots still change at tie pixels: 45 goldens with this rule (with the exact-tie variant, `((2d + 1) × src) / (2 × dst)`, a full record changed 133). |
| Draw the pre-scaled copy through a no-op colour filter (`ColorFilter.colorMatrix(ColorMatrix())`). (Review round 1.) | Without one, Skia draws an unscaled bitmap with its sprite blitter, whose blend moves half-transparent edges ±1 from the scaled draw's. Under a sheet's scrim Linux adds its own ±1, making ±2, past Roborazzi's per-pixel `maxDistance = 0.007` (PR #241's first CI run: `fishing_sheet_light` 36 px, `monsters_set_kills_light` 25 px, all checkbox edges). With the filter the Mac renders `fishing_list_light` identical to master's golden, so only tie pixels move. |
| Re-record every golden whose pixels change on the Mac, ±1 included (45, listed in the PR). (Review round 1; replaces round 0's "only the 4 verify fails".) | A golden that is the current render leaves the comparator's whole margin for the Mac/Linux difference that master already relies on. Round 0's claim that Roborazzi accepts ±1 on Linux was false under scrims. |
| The pre-scale lives in `drawFitted`, not in each component. | `StardewArtImage` → `drawFitted` is the one path every component uses; fixing it there fixes the detail header, the stats block and every scaled sprite at once. |
| Only "the same whole multiple on both axes" skips the pre-scale; a shrink (even by ½) is pre-scaled. | `(d + 0.5) / k` is never whole for an enlargement by k, so it cannot tie; a shrink by 2 samples at `2d + 1`, exactly on an edge, every pixel. |
| Pixels are copied raw (`copyPixelsToBuffer`), not through `getPixels`/`setPixels`. | One bulk copy, no per-pixel conversion. (Round 0 also claimed the premultiply round trip loses data; review round 1 showed it does not, so the claim and the test's wording were dropped.) |
| The cache keys on the decoded `ImageBitmap` by identity and the size, at a sixteenth of the heap; an entry weighs its pre-scale plus the source its key holds (review round 1). | The art cache shares one decode per drawable and sample size, so identity is stable; the key keeps the source alive after `StardewArtCache` evicts it, so it is counted. |
| A failed pre-scale (out of memory) draws the art through Skia as before. | A blank would be worse than a possible tie pixel. |
| The sprint README's ticket table is not edited. | The ticket was added mid-sprint by the orchestrator; the README is shared by every lane. |

## Close-out

Files: `…/ui/design/StardewArt.kt` (`drawFitted` pre-scales any size but the same whole multiple on both axes and draws it 1:1 through a no-op colour filter; `StardewArtCache.clear()` clears the pre-scales), new `…/ui/design/StardewArtScaler.kt`, new `test/…/ui/design/StardewArtScalerTest.kt` (6 tests), `test/…/ui/checklists/fishing/FishingScreenshotTest.kt` (`SPRITES` threshold and its import removed).

Goldens: 45 re-recorded on the Mac after a full `recordRoborazziDebug` on the tree merged with `origin/master` `e812430e`, each compared with master's: 25 change by whole pixels at ties, 20 by at most ±1 in one channel (edge blends) (the list is in the PR body).

Review round 0 → 1: PR #241's first Linux run failed `FishingScreenshotTest > sheet_light` and `MonstersScreenshotTest > setKills_light` (±2 checkbox edges under the scrim, see Decisions). Fixed by the colour filter and the full re-record.
