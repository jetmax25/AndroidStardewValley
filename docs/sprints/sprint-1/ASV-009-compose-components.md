# ASV-009: Port the iOS components and screen patterns to Compose

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-003, ASV-005 |

**Parity row:** `docs/parity/MATRIX.md` → Compose + design system (decision D3)
**iOS reference (at `034ccf35`):** `docs/design-system/INVENTORY.md`, `docs/design-system/GUIDELINES.md`, `Packages/CoreUI/Sources/CoreUI/Components/`, `Packages/CoreUI/Sources/CoreUI/Patterns/` (Hub, List, Detail, Offer), the wood tab strip source (`TabBarAppearance.swift` and the art it uses)

## Scope

- In `com.pickledgames.stardewvalleyguide.ui.design` (tokens and theme from ASV-003): wooden tab strip, hub screen + `HubRow`, list screen (search, controls row, display toggles), standard row with sprite lead, detail header, section header, check-off row, empty state, Pro badge.
- Add each to ASV-003's debug catalog and to `docs/design-system/ANDROID.md` (ported / later).
- Roborazzi screenshot per component, light and dark.

Files: only `ui/design/**`, the debug catalog, its screenshot tests and `docs/design-system/ANDROID.md` — never build files, the manifest or the database (so it can run beside ASV-006).

## Out of scope

- Feature screens; the app shell (ASV-007).

## Acceptance criteria

- [x] Screenshot goldens committed and verifying for every component listed, light and dark. (`ComponentScreenshotTest`: 20 goldens `app/src/test/screenshots/component_*_{light,dark}.png`, one pair per listed component; `verifyRoborazziDebug` green in the validate run.)
- [x] `ANDROID.md` marks each listed component ported with its Compose name. (New "Components (ASV-009)" table, one row per ticket item; the inventory table's Android column: 21 ported, 1 not ported, 45 later.)
- [x] Validate command green; CI green. (Local run after review round 2 and the merge of `origin/master`: `BUILD SUCCESSFUL`, 115 unit tests, 0 failures; the three Python checks ok. CI: see the PR checks.)

## Decisions taken by agents

| Decision | Why |
|---|---|
| "Pro badge" is ported as iOS's Pro gate (`StardewProGate`, with `StardewCard` and `StardewPromoButton`). | iOS CoreUI at `034ccf35` has no separate Pro badge component; `ProGateView` is its only Pro marker (INVENTORY "Pro gate"). |
| "Section header" is ported as both the plank (`StardewPlank`, every form) and the header/footer plate on art (`StardewHeaderFooter`). | GUIDELINES "Components": a group heading is the plank; explanatory text between sections is the `surfaceOnArt` plate. The hub's group headings need the plank. |
| The wood strip's two button fills are iOS's literal colours (black 30%, `UIColor.blue` 70%), kept in `StardewWoodTabStripMetric`, not added to `StardewColors`. | iOS `WoodTabStrip.selectedFill`/`unselectedFill` are literals outside its role table too; adding roles would change the ported 26-role table. Neither is a Material default (D3). |
| Strip titles are white (`textPrimary`), not `tabTitle`/`tabSelectedTitle`. | iOS `WoodTabStrip.titleColor = StardewColors.text`; the tab-title roles serve the iPad's system bar. |
| Component words are English constants (`StardewComponentStrings`), not string resources. | The ticket's file scope excludes `res/values`; the S9 languages ticket (D9) moves them with the iOS translations. One file to move. |
| No component draws the backdrop (`splash_bg` + blur); goldens are drawn on `surfaceScreen`. | Not in the ticket's list; ANDROID.md keeps `StardewBackground` as later. The iOS screens get the backdrop from their host, as ASV-007's shell will. |
| Only the row's sprite-lead (`.checklist`) and `.subtitled` variants are ported; the other row variants, tiles, toggle row, filter sheet, display-options persistence and the plain `.stardew` button stay "Later". | Ticket scope lists the standard row with sprite lead and the list's controls; the rest arrive with the screens that use them. |
| The promo sparkle is drawn behind the label (`drawBehind`), never as a layout child. | As a child the 1x sparkle image sized the button (seen in the first golden); iOS draws it in `.background`, which never sizes the button. |
| Reduce Motion is tested on the promo sparkle through a semantics flag (`StardewSparkleRunning`). | The flag reads the token's `shouldRun` from `rememberReduceMotion`, so the test checks the wiring under "Remove animations" on and off; pills also animate by `motion.standard.spec(reduceMotion)`. |
| Component goldens compare exactly, except `hub_row` and `row_sprite` (which draw the `Map` sprite) at a 0.02% change threshold (`ComponentScreenshotTest.MAP_SPRITE`); art is drawn aspect-fit with its frame snapped to whole pixels (`drawFitted`). | CI (Linux) drew one row of 53 pixels (0.011%) of the downscaled `Map` sprite from a different source row than macOS. Review round 1 showed a 0.1% threshold let a changed row figure (128 pixels) pass; 0.02% does not. |
| Template-intent art (the 11 iOS imagesets with `"template-rendering-intent": "template"` at `034ccf35`) is listed in `StardewArt.TEMPLATE_IMAGES` and drawn tinted `tint`. | UIKit draws those as silhouettes in the window tint (white); ASV-005's `SPRITES.json` drops the intent, so the strip's Today and Explore icons drew black (review round 1). Carrying the intent in the export is a follow-up outside this ticket's files. |
| Art bitmaps are decoded on an IO thread into `StardewArtCache`: one decode per drawable and power-of-two sample size, an `LruCache` of an eighth of the heap by bytes, downsampled to the drawn size where the caller knows it (`StardewArtImage`; planks, strip and frames decode full size); a failed decode is not cached. The state is keyed by drawable and size (`remember(id, drawn)` + `LaunchedEffect`). Template art is matched by its resolved drawable. | Review round 1: `sign` and the sparkle were decoded per instance on the main thread. Review round 2: the first cache kept the old bitmap when the name changed (a toggled box stayed unchecked), cached failures forever, never evicted, and matched template names exactly. `checkbox_redrawsItsArt_whenToggled` and `row_redrawsSpriteAndArrow_whenTheyChange` fail on the round-1 code. |
| The hub's bar title and search are pinned above the list, and its group planks are sticky headers. | iOS's hub is a plain table under a navigation bar with `hidesSearchBarWhenScrolling = false` (review round 1). |
| Strip buttons share the width equally unless a title needs more, which takes it from the others (`allocateTabWidths`); titles shrink only when all cannot fit. | iOS `WoodTabStrip`: `.fill` distribution, equal widths at high priority, each button at least its title plus 6 (review round 1). |
| Pills are TalkBack buttons with the selected state, not tabs. | iOS `StardewPill` is a button with the `.isSelected` trait (review round 1). |
| Taps draw no Material ripple (`indication = null`). | iOS rows and pills have no ink; a ripple would be a Material-default look (D3). |

## Close-out

- Components in `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/design/`: `StardewWoodTabStrip.kt`, `StardewHub.kt` (bar title, hub row, hub screen), `StardewList.kt` (search, controls row, pills, empty state, list screen), `StardewRow.kt` (row with sprite lead, checkbox, check-off row), `StardewDetailHeader.kt`, `StardewPlank.kt` (plank, header/footer), `StardewProGate.kt` (card, promo button, Pro gate), plus `StardewArt.kt` (art by iOS name through `SpriteResolver`), `StardewExternalMark.kt`, `StardewComponentStrings.kt`.
- Every iOS image used was exported by ASV-005 (`sign`, `Item-Frame`, `Arrow`, `Down`, `Check`, `Uncheck`, `BG_FX_sparkle`, the five strip icons); no drawable added. `SpriteResolver.warmUp()` is not called.
- Catalog: `ComponentCatalog.kt` adds a section per component; `DesignSystemCatalogActivityTest.showsEveryComponent` scrolls to each.
- Tests: `ComponentScreenshotTest` (20 goldens), `StardewComponentsTest` (21 behaviour tests, including Reduce Motion on and off, the strip's widths, the hub's pinned bar and sticky planks, the shared art cache, downsampling, and art redrawing when a box, sprite or arrow changes in place).
