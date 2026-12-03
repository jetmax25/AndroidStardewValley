# ASV-345: Add the detail header's badge and show "Can be married" on the villager page

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-347 (`VillagerDetailScreen.kt`, lane order) |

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

- [x] `StardewDetailHeaderTest`: with a badge the heart follows the title and is announced "Can be married"; without, nothing changes.
- [x] Goldens: `component_detail_header_badge_light` (new); villager detail goldens re-recorded for candidates only (listed).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The badge is a `StardewDetailBadge(image, label)` value (iOS `StardewDetailHeader.Badge`), drawn at the line icon's scaled size, `StardewSpace.xs` after the name, with `Role.Image` and the label as its content description. | iOS `DetailMetric.lineIcon` / `iconSpacing` (`StardewDetailHeader.swift:42, 229-233`); a semantics label on the image so TalkBack reads it as VoiceOver does. |
| With no badge the header keeps its exact old tree (the name is not wrapped in a row). | "Without, nothing changes": `component_detail_header_{light,dark}` and every other header golden stay byte-identical. |
| With a badge the name takes `weight(1f, fill = false)` in its row, so a long name wraps and the heart stays whole. | iOS gives the badge required hugging and compression resistance (`StardewDetailHeader.swift:184-185`). |
| Reading order is name, badge, line, from the natural tree order. | iOS `accessibilityElements` (`StardewDetailHeader.swift:162-165`). |
| The heart is `StardewHeartMeter.HEART_ICON` (`Friendship_Icon`), the label `VillagerDetailStrings.CAN_BE_MARRIED`. | iOS `VillagerDetailViewController.swift:86`; reuses the app's one heart constant. |
| The badge's row is as tall as the taller of the name and the heart, so the plate's text can sit a pixel or two lower or higher with a badge; the header test asserts the name and line keep their leading edge and size (at the catalog's 420 dp width, where the name does not wrap), not their exact y. | iOS's centred `nameRow` does the same; at Robolectric's default narrow width "Abigail" plus the heart wraps the name, which is the intended long-name behaviour. |
| The catalog's badge entry has no line icon ("Fall 13" text only). | First CI run: the scaled `Fall` season sprite drew one pixel row differently on Linux (44 px, 0.015%); the shot is of the badge, so it stays exact rather than taking a threshold. The heart itself matched. |
| Two villager cases added to `VillagerDetailScreenTest` (Abigail has the badge; Pierre has none). | Covers the screen half of Scope at the screen; lane V owns the file. |

## Close-out

Files: `…/ui/design/StardewDetailHeader.kt` (`StardewDetailBadge`, `badge` parameter), `…/ui/villagers/VillagerDetailScreen.kt` (heart for `canMarry`, `CAN_BE_MARRIED`), `docs/design-system/ANDROID.md` (header row and inventory row: badge built), `app/src/debug/…/catalog/ComponentCatalog.kt` (`DetailHeaderBadgeSection`), `app/src/testDebug/…/catalog/ComponentScreenshotTest.kt` (`detailHeaderBadge_light`), new `test/…/ui/design/StardewDetailHeaderTest.kt` (3 cases), `test/…/ui/villagers/VillagerDetailScreenTest.kt` (2 cases).

Goldens: new `component_detail_header_badge_light.png` (exact, no threshold). Re-recorded: `villager_detail_light.png`, `villager_detail_dark.png` (Abigail, a candidate: the heart after her name). Unchanged: `villager_detail_marriage_{light,dark}` (scrolled past the header), `villager_detail_gift_menu_light`, `component_detail_header_{light,dark}` and every other header golden (no badge).
