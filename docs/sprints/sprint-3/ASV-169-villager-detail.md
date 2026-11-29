# ASV-169: Build the villager detail with inline gifts and "Gave as gift today"

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-161, ASV-168, S2 ASV-127 |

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

- [ ] `VillagerDetailScreenTest`: Abigail shows "Fall 13"; Loves pill shows only loves, Amethyst among them; with the Loves pill on, search "pump" narrows to Pumpkin and Golden Pumpkin; Events reads the count from `Villagers.json` minus spouse-only events.
- [ ] Gave as gift today (Room in-memory): first tap writes `friendshipGifts/Abigail` = today's stamp; the entry is then disabled for every tile that day; for Kent in Year 1 it is disabled.
- [ ] Goldens: `villager_detail_{light,dark}`, `villager_detail_gift_menu_light`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

