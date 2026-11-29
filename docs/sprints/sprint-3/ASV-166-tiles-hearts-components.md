# ASV-166: Add the tile grid with a long-press menu, the heart meter and the hearts stepper

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-165, S2 ASV-127, S2 ASV-128 |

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

- [ ] `StardewTileGridTest`: long-press shows the menu; a disabled entry does not fire; tap fires the tile action; columns follow iOS `StardewTileColumns` (at most 3; the most at which every caption word fits; 3 for short names and 2 when a word does not fit at 360 dp, both tested; rule cited).
- [ ] `StardewHeartsStepperTest`: from "not set", + gives 0; − at 0 gives "not set"; + stops at the cap.
- [ ] `StardewRow` hearts and tags variants: goldens `row_hearts_light`, `row_tags_light`.
- [ ] Goldens committed: `tile_grid_{light,dark}`, `tile_menu_light`, `heart_meter_{10,14}_light`, `heart_meter_dark`, `hearts_stepper_{light,dark}`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

