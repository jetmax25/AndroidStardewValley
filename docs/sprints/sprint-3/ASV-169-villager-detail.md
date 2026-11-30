# ASV-169: Build the villager detail with inline gifts and "Gave as gift today"

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-161, ASV-168, S2 ASV-127 |

**Parity row:** `docs/parity/MATRIX.md` → Villagers grid + detail; Gifts (+ gave today)
**iOS reference (at `034ccf35`):** `Packages/VillagersFeature/Sources/VillagersFeature/VillagerDetailViewController.swift`, `VillagersFeature.swift` (`VillagerGifts`, `VillagerGiftReaction`); `Packages/GiftsFeature/Sources/GiftsFeature/GiftGridViewController.swift`, `GiftTiles.swift`; `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift` (`logGiftTapped` ~1571, gifts deps ~1267); tests `VillagersFeatureTests.swift`, `GiftGridGaveGiftTests.swift`, `GiftGridEmptyStateTests.swift`

## Scope

- `…/ui/villagers/VillagerDetailScreen.kt`: the Detail pattern header (portrait `<Name>`, name, birthday "Fall 13"), the **Schedule** and **Events (n)** buttons (n = heart events, minus spouse-only ones unless this villager is the farm's spouse) routing to `villager/{name}/schedule` and `villager/{name}/events`; then the search field with reaction pills (All, Loves, Likes, Neutral, Dislikes, Hates) over the villager's gifts as a tile grid under reaction planks ("Loves +80"), sorted by list `gifts.villager` (its Sort & filter sits in the gift header), in a lazy grid (no paging; ASV-164 decision).
- Each gift tile's long-press menu has **Gave as gift today**, enabled while `canGiftToday` (and the villager is available today); tapping it calls `FriendshipProgress.logGift` for today's absolute day. Tapping a tile calls `VillagersDependencies.openItem` (Sprint 2 ASV-131's item detail when merged).
- `VillagersNavGraph.kt`: `villagerDestinations`' `villager/{name}` renders this screen (so it opens from every tab).
- The whole detail is one lazy list/grid (header, buttons and planks as items, then the gift tiles): a lazy grid nested in a scrolling column throws at runtime.

## Out of scope

- Friendship and marriage cards, Children (ASV-170). Show on map: the row is drawn only when `VillagersDependencies.showOnMap` is non-null, which it is not until Sprint 7's Map (README "Deferred"). The ad check-off hook (`onCheckOff`, Sprint 8 ads).

## Acceptance criteria

- [x] `VillagerDetailScreenTest`: Abigail shows "Fall 13"; Loves pill shows only loves, Amethyst among them; with the Loves pill on, search "pump" narrows to Pumpkin and Golden Pumpkin; Events reads the count from `Villagers.json` minus spouse-only events.
- [x] Gave as gift today (Room in-memory): first tap writes `friendshipGifts/Abigail` = today's stamp; the entry is then disabled for every tile that day; for Kent in Year 1 it is disabled.
- [x] Goldens: `villager_detail_{light,dark}`, `villager_detail_gift_menu_light`.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Bar title: the villager's name over the farm line (`StardewBarTitle(name, farm = …)`), as the brief asks for every list and detail. iOS titles the detail with the name (`title = villager.name`) through `applyTheme`, not `installBarTitle`, so iOS shows no farm line there. | The orchestrator's brief; the name matches iOS. |
| A name `Villagers.json` lacks ("Mr. Qi") draws the bar and "No villager named Mr. Qi" (`StardewMessage`). | iOS pushes nothing for such a name; Android has already pushed the route, and an empty page or a Coming soon would read as a bug. |
| With no farm, "Gave as gift today" shows disabled. | There is no farm to write the stamp to; iOS always has one. |
| The gifts section (search, pills, tiles) is drawn only when the gifts table has gifts for the villager. | iOS `makeGiftGrid` returns nil for a villager the gifts model lacks. |
| The reaction pill and the search are kept with `rememberSaveable` (back from an item keeps them), never saved; each new visit opens on All. | iOS SVG-486: not saved, each visit opens on All. |
| Gift planks do not stick (`stickyHeaders = false`). | iOS's detail stacks the planks in a scroll view, not a table, so they scroll away. |
| Schedule button drawn in `VillagerDetailScreen.kt` (calendar 48 dp over "Schedule", the Stardew button's fill, radius and press dimming). | `StardewButton` takes no image and `ui/design/**` is not this ticket's; noted as a follow-up. |
| Goldens: Abigail at `w410dp-h900dp-xhdpi`, with `changeThreshold` 0.005% (64 px of 820 × 1800). | Portrait (148 × 166 from 58 × 65), gift sprites (48 px), plank heart (60 from 30) and calendar (96 from 200) are tie-free there (`everySmallSprite_isDrawnAtATieFreeSize`). The season icon (48 × 32 in a square 32 dp box) draws 64 × 43 with one tied source row, and no density avoids it without tying the 24 dp gift sprites (a pixel-level search of 160–1000 dpi over Abigail's, George's, Jodi's, Clint's, Demetrius's and Robin's loves found none). The threshold covers exactly that one drawn row. |
| `VillagersNavGraphTest` and `ShellActivityTest` (`villagerRoutes_roundTrip…`, and ASV-136's `today_villagerScheduleSection…`, which now waits for Alex's page: "Summer 13" and "Alex") assert the villager page where they asserted its Coming soon. | They tested the placeholder this ticket replaces. |

## Close-out

- `ui/villagers/VillagerDetailScreen.kt`: the page as one `LazyColumn` (header, Schedule + Events (n), the gift list header with All/Loves/Likes/Neutral/Dislikes/Hates pills and list `gifts.villager`'s Sort & filter, then reaction planks and name tiles through `stardewTileItems`). Reuses `GiftsModel`, `Villager`/`VillagerRow`, `FriendshipProgress` (`spouseId`, `canGiftToday`, `logGift`), `FriendshipRules.isAvailable`, `FarmDate.of(farm.context).absoluteDay`, `ListDisplayOptionsMenu.saved`, `StardewFilterSheet`, `StardewListHeader`, `rememberStardewTileColumns` (measured over all the villager's gifts, as iOS `GiftTiles.measure`).
- `ui/villagers/VillagersNavGraph.kt`: `villagerDestinations`' `villager/{name}` renders the page on every tab; Schedule and Events use `openVillagerSchedule` / `openVillagerEvents` on that tab, gift tiles `VillagersDependencies.openItem`.
- Tests: `VillagerDetailScreenTest` (9), `VillagerDetailNavTest` (2: Today and Explore show the real page, "Fall 13", and no Coming soon; Schedule, Events and a gift tile push on the opener's tab), `VillagerDetailScreenshotTest` (3 goldens + the tie check).
- Goldens: `app/src/test/screenshots/villager_detail_light.png`, `villager_detail_dark.png`, `villager_detail_gift_menu_light.png`.

## Follow-ups

- `StardewDetailHeader` has no name badge: iOS draws a heart after the name of a villager who can be married ("Can be married"). Needs a `badge` parameter in `ui/design/StardewDetailHeader.kt` (ANDROID.md already lists the badge as later).
- `StardewButton` takes no image: the Schedule button draws its own look in `VillagerDetailScreen.kt`. A `StardewButton(icon = …)` in `ui/design/` would let it reuse the component.
- The Schedule and Events buttons stay side by side at every text size; iOS stacks them from AX text sizes (alpha: layout polish is later work).
- "Gave as gift today" does not yet fire the ads' `onCheckOff` quiet period first (Sprint 8 ads, out of scope).

