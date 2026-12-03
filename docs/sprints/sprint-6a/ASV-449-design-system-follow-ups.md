# ASV-449: Design-system follow-ups: the tile grid's aspect guard and keys, the icon button in the catalog, the design tests and docs

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | — |

**Backlog:** `docs/sprints/BACKLOG.md` 11.7.2, 11.8.7, 11.9.12, 11.10.1 (deleted from the backlog by the sprint-6a plan).
**Parity row:** — (design system on ticked rows)
**iOS reference (at `034ccf35`):** `Packages/CoreUI/Sources/CoreUI/Components/StardewTiles.swift:517-537` (the UIKit `.villager` tile: name, hairline, the art at its own aspect, 0.5 tall without art; the picture pinned under the name); `StardewRow.swift:1035-1037, 1182-1188` (row-tag icon in `.primary`).

## Scope

- **11.7.2** `ui/design/StardewTileGrid.kt`:
  - `StardewTileForm.VillagerComposite(…, aspect: Float = DEFAULT_ASPECT)` (about lines 99–103) takes any aspect; `Modifier.aspectRatio(form.aspect)` (about line 403) throws on 0 or a negative or non-finite value. Guard it (fall back to `DEFAULT_ASPECT`), in the constructor or at the draw.
  - A taller row's slack goes above the art (about line 402, the composite's column), unlike iOS, which pins the art under the name; put the slack below.
  - Lazy keys are by position: `item(key = "$keyPrefix-$sectionIndex-$rowIndex-$columns")` (about line 453). Key each grid row by its tiles' ids (a caller-supplied key per tile, defaulting to today's position key) so a reorder does not redraw by position.
- **11.8.7** `ui/design/StardewButton.kt` icon form (the `else` branch, about lines 94–105: icon over text, `clearAndSetSemantics { contentDescription = title }`) has no catalog entry, golden or unit test: add a `ComponentCatalog.kt` entry, a `component_button_icon_light` golden in `ComponentScreenshotTest.kt`, and a unit test (one TalkBack node named by the title, disabled alpha on the icon).
- **11.9.12** design tests that cannot fail or fail for the wrong reason:
  - `test/…/ui/design/StardewTileGridTest.kt:148` uses Kotlin's `assert(…)` (disabled on the JVM by default): use JUnit `assertTrue`.
  - `test/…/ui/design/StardewReportButtonTest.kt`: the comment at about line 39 says the font scale is linear (it is a hand-built `Density`; say what it is); the cap test (about lines 52–57) compares widths with each other only: also assert the cap width against 22 dp of text at the cap (`StardewTypography.BAR_BUTTON_MAXIMUM`); add a `PRESSED_ALPHA` test (pressed state draws at `StardewReportButtonMetric.PRESSED_ALPHA`).
  - `test/…/ui/design/ItemSpriteTest.kt:88` hard-codes `assertEquals(49, blank)`: assert each blank item has `spriteKey == null` in the table instead of a count (the S9 data catch-up changes the count).
- **11.10.1** docs:
  - `docs/design-system/ANDROID.md:79` says the 11 template images draw "in `tint` (white)"; since ASV-343 a row tag's template icon draws primary (black in Light, white in Dark). Say so.
  - `ui/design/StardewRow.kt` `rowTagTemplateColor` (about line 424): KDoc warning that it is for the row-tag path only; a UIKit-style caller wants `StardewColors.tint`.
  - `docs/sprints/sprint-5/ASV-343-template-tint-and-art-job.md` close-out says `StardewRowTagIconTest` is "new, 7 tests"; it has 6.
  - `ANDROID.md:128` (the `StardewTile` row): state the composite's aspect rule exactly (width over height, the default, and the guard above; slack below the art).

## Out of scope

- The `component_*` light/dark duplicates (11.8.8, S9). RTL in `StardewHub` (11.8.5, S9). The switcher and badge components (ASV-407, after this ticket in the catalog).

**Files:** `…/ui/design/StardewTileGrid.kt`, `…/ui/design/StardewButton.kt` (only if the test needs a tag), `…/ui/design/StardewRow.kt` (KDoc only), `app/src/debug/…/ui/design/catalog/ComponentCatalog.kt`, `app/src/testDebug/…/ui/design/catalog/ComponentScreenshotTest.kt`, `test/…/ui/design/{StardewTileGridTest,StardewReportButtonTest,ItemSpriteTest,StardewComponentsTest}.kt` (the icon-button unit test goes in `StardewComponentsTest` or a new `StardewButtonTest`), `docs/design-system/ANDROID.md`, `docs/sprints/sprint-5/ASV-343-template-tint-and-art-job.md` (one count), the `component_button_icon_light.png` golden and any villager-grid golden the slack change moves (listed in the PR). About 200 lines.

## Acceptance criteria

- [ ] `StardewTileGridTest`: a composite with aspect 0 draws (no throw) at the default aspect; a taller row puts its slack below the art; a reorder keeps each tile's node (keys by id). Each fails on the old code (recorded).
- [ ] Icon-form button unit cases (`StardewComponentsTest` or a new `StardewButtonTest`) and `component_button_icon_light.png` added.
- [ ] `StardewReportButtonTest` cap-against-22-dp and `PRESSED_ALPHA` cases; `ItemSpriteTest` no longer counts 49. Each new assertion shown to fail on a broken component (recorded).
- [ ] Goldens changed are listed in the PR (only the new icon-button golden and villager-grid goldens the slack move changes). Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) Runs before ASV-407 and ASV-410 in the catalog / `ANDROID.md` order. | LANES single-writer hotspots. |

## Close-out

(Implementer fills.)
