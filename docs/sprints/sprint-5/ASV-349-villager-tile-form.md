# ASV-349: Add the "villager, no gifts" tile form and move the Villagers grid onto the shared tile grid

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-345 (`ANDROID.md`, catalog files; `ui/villagers` lane order) |

**Backlog:** `docs/sprints/BACKLOG.md` 10.2.6 (deleted from the backlog by the sprint-5 plan).
**Parity row:** — (component reuse on the ticked Villagers row)
**iOS reference (at `034ccf35`):** `Packages/CoreUI/Sources/CoreUI/` `StardewTileGrid` tile forms (the composite villager tile, unframed).

## Scope

- `ui/design/StardewTileGrid.kt`: a composite "villager, no gifts" `StardewTileForm`, as iOS.
- `ui/villagers/VillagersGridScreen.kt`: uses `stardewTileItems` with that form; its own tile code goes.
- `docs/design-system/ANDROID.md:128`: correct "villager tiles are always framed" for the composite; catalog entry + golden.

## Out of scope

- Grid behaviour (long-press menu, filters) unchanged.

## Acceptance criteria

- [x] `villagers_grid*` goldens unchanged (the shared form draws the same pixels), or any difference listed and matched to iOS.
- [x] `component_tile_villager_light` (new) committed; `StardewTileGridTest` covers the form's semantics.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The composite is its own form, `StardewTileForm.VillagerComposite(name, art, aspect)`, not `Villager` with no gifts as iOS's enum does. | iOS has two renderers: UIKit draws `.villager` with no gifts as the unframed composite (`StardewTiles.swift:517-537`), SwiftUI always frames it (`:1022`). Android's `Villager` already follows SwiftUI, and Item detail's "Loved by" (`ItemLovedBy.kt`, iOS `ItemDetailView.swift:305`, SwiftUI, no gifts) must stay framed. A separate form keeps both. |
| The caller hands over `aspect` (width over height, default 2 = iOS's 0.5-tall fallback). | iOS reads it from the decoded image; a fixed value lays the tile out before the art decodes (the grid's existing `QUICK_INFO_ASPECT`), so the grid's pixels do not change. |
| `StardewTileItem` gains an optional `testTag`. | The grid's tests and `PerfectionScreenTest` find tiles by `VillagersGridMetric.TILE_TAG`; `StardewTile` clears its semantics, so the tag must be set inside them. The tag string is unchanged, so `PerfectionRoutes.kt` and `PerfectionScreenTest` need no edit. |
| The catalog shows two 126 dp tiles in an intrinsic-height row. | 126 dp at xhdpi draws each 300 x 152 composite at 252 x 128 px (21/25, 16/19: no nearest-neighbour ties), so the golden is exact on macOS and Linux with no threshold; the composite, like the framed villager tile, fills the height its row gives it. |

## Close-out

Files: `app/src/main/.../ui/design/StardewTileGrid.kt` (new `VillagerComposite` form, `StardewTileItem.testTag`), `app/src/main/.../ui/villagers/VillagersGridScreen.kt` (now `stardewTileItems` over one `StardewTileSection` of composite tiles; `VillagerTileRow` and `VillagerQuickInfoTile` removed), `docs/design-system/ANDROID.md` (the tile row's "always framed" corrected for the composite, form and item rows, ASV-349 golden line), `ComponentCatalog.kt` (section "Tile, villager composite"), `ComponentScreenshotTest.kt`, `StardewTileGridTest.kt` (two tests), golden `app/src/test/screenshots/component_tile_villager_light.png`.

Evidence: `villagers_grid_light`, `villagers_grid_dark`, `villagers_grid_romanceable_light` verify unchanged (`-Proborazzi.test.verify=true`, and `verifyRoborazziDebug` in the validate run); `everyTilesArt_isDrawnAtATieFreeSize` still finds every tile by `TILE_TAG` at 252 x 128. `VillagersGridScreenTest`, `VillagersNavGraphTest`, `PerfectionScreenTest` pass unchanged. Out of scope kept: no long-press menu, filters unchanged.
