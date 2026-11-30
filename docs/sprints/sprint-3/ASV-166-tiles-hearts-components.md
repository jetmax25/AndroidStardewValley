# ASV-166: Add the tile grid with a long-press menu, the heart meter and the hearts stepper

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-165, S2 ASV-127, S2 ASV-128 |

**Parity row:** component gap for Villagers, Gifts and Friendship (BACKLOG 2.10 "tiles")
**iOS reference (at `034ccf35`):** `Packages/CoreUI/Sources/CoreUI/Components/StardewTiles.swift` (`StardewTileView`, `StardewTileColumns`, `StardewTileMenuAction`), `Packages/CoreUI/Sources/CoreUI/Patterns/StardewTileTableViewController.swift`, `Packages/FriendshipFeature/Sources/FriendshipFeature/FriendshipViews.swift` (heart meter, `friendship.hearts` stepper), `Packages/VillagersFeature/Sources/VillagersFeature/VillagerRelationshipViews.swift` (hearts stepper with "not set"), `Packages/GiftsFeature/Sources/GiftsFeature/GiftTiles.swift`

**Before dispatch (orchestrator):** check Sprint 2 for an equivalent tile grid; reuse if merged.

## Scope

- `…/ui/design/StardewTileGrid.kt`: framed tiles (existing `StardewTileFrame`) in iOS's column rule (`StardewTileColumns`: columns by width), a caption, tap action, and an optional long-press menu of `StardewTileMenuAction(title, enabled, onClick)` (a dimmed entry is disabled, as iOS).
- `…/ui/design/StardewHeartMeter.kt`: the heart meter (cap 10 or 14 hearts, filled to a value; "not set" state) with the iOS content description "6 of 10 hearts" / "Hearts not set" (`FriendshipRows.swift:60-62`).
- `…/ui/design/StardewHeartsStepper.kt`: − / + stepper whose range is "not set" (−1) then 0…cap, label "Hearts: 4 of 10" / "Hearts: not set".
- `ui/design/StardewRow.kt`: the hearts variant (heart-number-heart, Heart Events rows) and the tags variant (Friendship rows' badges: "Gifted today", "×8", decay warning), iOS `StardewRowContent` variants. Sprint 2 ASV-127 also edits `StardewRow.kt` (centred form), hence the dependency.
- Goldens (light, dark) and Compose UI tests; catalog and `ANDROID.md` entries.

## Out of scope

- Any feature wiring.

## Acceptance criteria

- [x] `StardewTileGridTest`: long-press shows the menu; a disabled entry does not fire; tap fires the tile action; columns follow iOS `StardewTileColumns` (at most 3; the most at which every caption word fits; 3 for short names and 2 when a word does not fit at 360 dp, both tested; rule cited).
- [x] `StardewHeartsStepperTest`: from "not set", + gives 0; − at 0 gives "not set"; + stops at the cap.
- [x] `StardewRow` hearts and tags variants: goldens `row_hearts_light`, `row_tags_light`.
- [x] Goldens committed: `tile_grid_{light,dark}`, `tile_menu_light`, `heart_meter_{10,14}_light`, `heart_meter_dark`, `hearts_stepper_{light,dark}`.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| No paging. `StardewTileGrid` is a self-scrolling `LazyColumn`; `LazyListScope.stardewTileItems(sections, columns)` emits the planks and one item per tile row into a parent `LazyColumn`, with the count from `rememberStardewTileColumns(forms, width)` measured once at the list's width; `StardewTileStack` / `StardewTileRow` are the non-lazy forms. iOS `StardewTileSource` / `StardewTilePaging` are not ported. | A lazy list composes only the rows on screen, which is what iOS's paging (SVG-486) bought its table. Villager detail (ASV-169) puts its whole screen in one lazy list, so the tiles must be items of that list, not a nested scroller. |
| The heart meter is iOS's: the `Friendship_Icon` heart then "6/10" (or "Not set"), not a row of 10 or 14 heart glyphs. `StardewHeartMeter.stat` is the same meter as a row tag. | At `034ccf35` iOS has no drawn heart row: the Friendship row's meter is the heart tag with `heartsFigure` / `heartsSpoken` (`FriendshipRows.swift:55-62`, `FriendshipViews.swift:88`). D3 ports the iOS look; the cap shows in the figure (`12/14`). |
| All three iOS tile forms are ported (`Name`, `Villager` with up to two gifts, `Ingredient`); villager tiles draw as iOS's SwiftUI `StardewTile` (frame always shown), not UIKit's frameless composite case. | Keeps the API general for S2 ASV-132 ("Loved by", villager tiles) and Gifts. The exported sprites are portraits, not legacy composites, so the composite case has no input. |
| The long-press menu is drawn by the design system (`StardewTileMenu`, a `Popup`): entries on opaque `surfaceOnArt`, `radius.card`, `body`, 44 dp; a disabled entry at 70% (`Button.DISABLED_TEXT_ALPHA`), not clickable, and left out of the TalkBack custom actions. | iOS uses the system context menu; Android's only stock menu is Material's `DropdownMenu` (a Material `Surface`, against D3). An opaque plate keeps white text readable over the tiles; the glass `surfaceCard` would not. |
| `StardewTileMenuAction.enabled` is a `Boolean`, not iOS's `isEnabled` closure. | Compose recomposes the tile when the caller's state changes, which is what iOS's re-read on open achieves. |
| The hearts stepper is one TalkBack stop named by `spokenName` ("Hearts with Abigail") with value "4 of 10" / "not set", adjusted through `setProgress` (range −1…cap); the − / + buttons are hidden from TalkBack. Signs are white `rowTitle` on `fillButton`, 44 dp, dimmed at the range's ends. | iOS's `heartsCard` is one adjustable element with the stepper for touch only; `setProgress` is Android's adjustable. iOS tints its system stepper white (`stepperTint`). |
| The stepper's card text defaults to "Hearts: 4 of 10" (`VillagerRelationshipModel.heartsText`) and is a parameter, so the Friendship editor can pass its "6 of 10 hearts". | The two iOS screens word it differently; the ticket names the Villagers wording. |
| The words ("Hearts: …", "6 of 10 hearts", "Not set") are constants in `StardewHeartMeter` / `StardewHeartsStepper`, not `StardewComponentStrings`. | `StardewComponentStrings.kt` is not in this ticket's claimed files; the S9 languages ticket moves all of them to resources. Listed as a follow-up. |
| The `hearts` figure goes under the title and tags go one to a line from body 28 sp drawn (iOS AX1, `isAccessibilityCategory`). | Android has one font scale; 28/17 is iOS's first accessibility size. |
| `tile_menu_light` is captured with `captureScreenRoboImage` (whole 420 × 504 dp window) instead of the node capture the other goldens use. | The menu is a popup window, which a node capture does not include. |
| Review round 1: the sample sprites in the exact goldens are picked so no nearest-neighbour sample lands on a pixel edge. Drawn size d over native size s must reduce to an odd denominator on both axes. Tiles: Abigail (with gifts) and George (giftless, 144 px). Hearts rows: Abigail and Clint (96 px). Sebastian, Kent and Leah are dropped from the samples. No tolerance was added. | Skia on Linux CI and on macOS round a tie (a sample point exactly on a pixel edge) differently. Every failing sprite had a tie (96/64 = 3/2, 144/64 = 9/4), and every passing one had none. The rule is written beside the samples in `ComponentCatalog.kt`. |

## Close-out

- Code: `ui/design/StardewTileGrid.kt` (tile forms, item, menu action, section, `StardewTileColumns` + `rememberStardewTileColumns`, `StardewTile`, `StardewTileMenu`, `StardewTileRow`, `stardewTileItems`, `StardewTileGrid`, `StardewTileStack`), `StardewHeartMeter.kt`, `StardewHeartsStepper.kt`; `StardewRow.kt` gains `hearts`, `heartIcon`, `tags` and `StardewRowStat` (defaults leave every existing call unchanged).
- Tests: `StardewTileGridTest` (9) and `StardewHeartsStepperTest` (7) in `app/src/test/…/ui/design/`; columns at 360 dp: "Parsnip", "Bream", "Leek", "Sap" → 3; with "Cauliflower" → 2; the rule is cited from `StardewTiles.swift` lines 102-194.
- Goldens (10, all exact, `app/src/test/screenshots/`): `tile_grid_{light,dark}`, `tile_menu_light`, `heart_meter_{10,14}_light`, `heart_meter_dark`, `hearts_stepper_{light,dark}`, `row_hearts_light`, `row_tags_light`. No existing golden changed.
- Catalog: sections "Tile grid", "Heart meter", "Heart meter, partner", "Hearts stepper", "Row, hearts", "Row, tags". `ANDROID.md`: new "Tiles, hearts (ASV-166)" section, the INVENTORY rows updated (87 rows; 29 later).
- Validate: Gradle `BUILD SUCCESSFUL` (667 unit tests after merging origin/master at `ec3e5f9`, 0 failures; `verifyRoborazziDebug` and `lintDebug` pass), then all four Python checks pass.

