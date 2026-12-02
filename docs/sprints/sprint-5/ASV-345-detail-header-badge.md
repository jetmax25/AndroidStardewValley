# ASV-345: Add the detail header's badge and show "Can be married" on the villager page

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-347 (`VillagerDetailScreen.kt`, lane order) |

**Backlog:** `docs/sprints/BACKLOG.md` 10.1.5 (deleted from the backlog by the sprint-5 plan).
**Parity row:** `docs/parity/MATRIX.md` → Villagers grid + detail (ticked; parity fix)
**iOS reference (at `034ccf35`):** `Packages/CoreUI/Sources/CoreUI/` `StardewDetailHeader` (`badge`), `Packages/VillagersFeature/Sources/VillagersFeature/` villager detail header (the heart after a marriage candidate's name).

## Scope

- `ui/design/StardewDetailHeader.kt`: an optional `badge` (an image after the title, with its accessibility label), as iOS.
- `ui/villagers/VillagerDetailScreen.kt`: a marriage candidate's header shows the heart badge, labelled "Can be married".
- `docs/design-system/ANDROID.md` (the header's "later" note becomes built), `app/src/debug/…/catalog/ComponentCatalog.kt` + `app/src/testDebug/…/catalog/ComponentScreenshotTest.kt` (one catalog entry and golden).

## Out of scope

- Other header variants.

## Acceptance criteria

- [ ] `StardewDetailHeaderTest`: with a badge the heart follows the title and is announced "Can be married"; without, nothing changes.
- [ ] Goldens: `component_detail_header_badge_light` (new); villager detail goldens re-recorded for candidates only (listed).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/ui/design/StardewDetailHeader.kt`, `…/ui/villagers/VillagerDetailScreen.kt`, `ANDROID.md`, catalog files, tests, goldens. About 150 lines.
