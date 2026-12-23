# ASV-662: Translate Villagers, item pages, Calendar, Map and Shops

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-660; every Sprint 8 ticket merged |

**Parity row:** `docs/parity/MATRIX.md` → 6 languages
**iOS reference (at `034ccf35`):** catalogs `VillagersFeature`, `FriendshipFeature`, `GiftsFeature`, `BirthdaysFeature`, `EventsFeature`, `ScheduleFeature`, `ItemDetailFeature`, `CalendarFeature`, `MapFeature`, `ShopsFeature`

## Scope

Migrate every visible and spoken string of these packages to `tr` / `trc` / `trn`, following ASV-660 "Rules every migration ticket follows" (English bytes unchanged; iOS key where iOS has the string; identity never translated; getters, not `const` or cached `val`; `trn` for counts). About 369 candidate literals at `d7b15b33` (upper bound; some are ids). Group name: `villagers`.

Screens and surfaces: villager grid, detail, schedule, heart events, friendship, gifts, birthdays, children; item page; calendar, day sheet, festivals, prize shop; map and its pills; shops, a shop, the cart.

- BACKLOG 9.1.5: the item page's domain button keeps the English title as identity and translates only the label.
- BACKLOG 8.3.3 (item strings). Weekday and season names follow rule 6 (iOS SVG-556 is not in `034ccf35`).

**Files** (all under `app/src/main/java/com/pickledgames/stardewvalleyguide/`; the lane owns every file of these packages, including ones Sprint 8 added; listed are those with strings at `d7b15b33`): `calendar/{CalendarModel,CalendarText,FestivalDetailModel,FestivalTables,FestivalText,FestivalsListModel,PrizeShopModel}.kt`, `itemdetail/{ItemDetailStrings,ItemDomain}.kt`, `map/{MapPlaces,MapState,MapTables}.kt`, `shops/{CartItemsModel,ShopHours,ShopStockModel,ShopsCatalog,ShopsListModel,ShopsTables,TravelingCartAlert}.kt`, `ui/calendar/{CalendarDaySheet,CalendarKindIcon,CalendarRoutes,CalendarScreen,FestivalDetailScreen,FestivalsListScreen,PrizeShopSection}.kt`, `ui/itemdetail/SellPrices.kt`, `ui/map/{MapRoutes,MapScreen}.kt`, `ui/shops/{ShopsListScreen,ShopsRoutes}.kt`, `ui/villagers/{BirthdaysCalendar,BirthdaysScreen,FriendshipScreen,GiftsListScreen,HeartEventScreen,HeartEventsScreen,ScheduleScreen,VillagerArt,VillagerDetailScreen,VillagerRelationshipCards,VillagersGridScreen}.kt`, `villagers/{BirthdayModels,FriendshipEditorModel,FriendshipListModel,FriendshipProgress,FriendshipRules,GiftModels,HeartEventProgress,HeartEventsModel,VillagerListModel,VillagerRelationshipModel,VillagerTables}.kt`, `villagers/schedule/ScheduleScreenModel.kt`. New: `app/src/main/assets/i18n/android/villagers.json`, `app/src/test/resources/i18n/{migrated,allow}/villagers.txt`, `app/src/test/java/com/pickledgames/stardewvalleyguide/l10n/VillagersL10nTest.kt`. Existing tests: compile fixes only.

Packages owned (all files, listed in `i18n/migrated`): `villagers`, `ui/villagers`, `itemdetail`, `ui/itemdetail`, `calendar`, `ui/calendar`, `map`, `ui/map`, `shops`, `ui/shops`.

## Out of scope

- Packages owned by the other migration tickets (ASV-661 to 668); layout changes (ASV-673); multi-column lists (ASV-672).

## Acceptance criteria

- [ ] `i18n/migrated/villagers.txt` lists every package above and `L10nSourceTest` passes (it fails if one string is left unwrapped or untranslated).
- [ ] `VillagersL10nTest` sweeps every screen named above in pseudo and `de`: green, and it fails when one `tr(` in a drawn string is removed (close-out shows the run).
- [ ] The same test has the `de` plural/positional case and the same-rows-as-English write case.
- [ ] Test: in `de` the item page's domain button shows the German label and opens the same route as in English.
- [ ] `git diff` shows no golden change and no changed test assertion; `verifyRoborazziDebug` green.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| This package set is one lane | Files are disjoint from every other migration ticket, so up to 5 run at once. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
