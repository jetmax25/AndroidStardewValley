# ASV-349: Add the "villager, no gifts" tile form and move the Villagers grid onto the shared tile grid

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-345 (`ANDROID.md`, catalog files; `ui/villagers` lane order) |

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

- [ ] `villagers_grid*` goldens unchanged (the shared form draws the same pixels), or any difference listed and matched to iOS.
- [ ] `component_tile_villager_light` (new) committed; `StardewTileGridTest` covers the form's semantics.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/ui/design/StardewTileGrid.kt`, `…/ui/villagers/VillagersGridScreen.kt`, `ANDROID.md`, catalog files, tests, golden. About 250 lines.
