# ASV-662: Translate Villagers, item pages, Calendar, Map and Shops

| Status | Layer | Depends on |
|--------|-------|------------|
| done | ui | ASV-660; every Sprint 8 ticket merged |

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

- [x] `i18n/migrated/villagers.txt` lists every package above and `L10nSourceTest` passes (it fails if one string is left unwrapped or untranslated).
- [x] `VillagersL10nTest` sweeps every screen named above in pseudo and `de`: green, and it fails when one `tr(` in a drawn string is removed (close-out shows the run).
- [x] The same test has the `de` plural/positional case and the same-rows-as-English write case.
- [x] Test: in `de` the item page's domain button shows the German label and opens the same route as in English.
- [x] `git diff` shows no golden change and no changed test assertion; `verifyRoborazziDebug` green.
- [x] Validate command green (`.claude/sprint-config.json`): CI `build` passed on the final head `14da60a1` of #415 (run 51557200807). Run by CI on the pull request; not run locally.

## Decisions taken by agents

| Decision | Why |
|---|---|
| This package set is one lane | Files are disjoint from every other migration ticket, so up to 5 run at once. |
| `domainDetails` and `DOMAIN_*` stay English identity; `ItemDetailStrings.domainLabel` translates the drawn words | `ChecklistsRoutes.domainRoute` and `CropsRoutes` match them (BACKLOG 9.1.5). |
| Section keys (schedule, map, festivals, friendship, grid) are `L("…")`; titles are translated getters | Keys are stored and matched by pill rows. |
| What iOS leaves English stays English, excused only for the screens that draw it (`allow/villagers-english.txt`) | A second allow file, so the Calendar and Schedule sweeps do not excuse weekday or season words. |
| Weekday heads keep the first three letters of the translated day | iOS does the same (`CalendarText.swift:32`, `ScheduleViewModel.swift:261`). |
| Four Android-only strings are in `i18n/android/villagers.json`, state `needs_review` | No iOS key: the three day-sheet handle actions and "No villager named %@". |

## Close-out

**Commands run** (local; the full Validate command is CI's, the Mac being loaded)

| Command | Result |
|---|---|
| `testDebugUnitTest --tests '*.VillagersL10nTest'` | BUILD SUCCESSFUL, 20 tests |
| `verifyRoborazziDebug` filtered to `villagers, itemdetail, calendar, map, shops, ui.{villagers,itemdetail,calendar,map,shops,crops,design,checklists}, l10n, widgets, reminders, search` | BUILD SUCCESSFUL, no golden change |
| `assembleDebug lintDebug` | BUILD SUCCESSFUL |
| Python checks (reference data, item images, iOS strings, iOS content, v4 id map) | all pass |

**Tests added:** `l10n/VillagersL10nTest` (20). No existing test changed. Screenshots: none new; English draws as before.

**Guards broken once** (each restored after)

| Removed | Test that failed |
|---|---|
| Romance `tr` | `villagerGrid` |
| "%@ — Schedule" | `schedule` |
| Heart event "Trigger" | `heartEvents` |
| "Friendship" title | `friendshipAndEditor` |
| "Gifts" title | `gifts` |
| "Birthdays" title | `birthdays` |
| "Patio: %@" | `villagerDetail` |
| "No villager named %@" | `villagerNotFound` |
| "Lasts %@ days." | `children` |
| "Upcoming 7 days" | `calendarAndItsDaySheet` |
| "Bring this" | `festivalsAndTheirPages` |
| "Dismiss bottom sheet" | `theDaySheetsHandle_speaksGerman` |
| Map "Time" | `mapAndItsPills` |
| "Shops" title, cart alert | `shopsList` |
| "Run by %@, %@" | `aShop` |
| "Cart bundle items" | `theCartsItems` |
| `domainLabel` translation | `theDomainButton_isTranslated_andOpensTheSameRoute`, `itemPage` |
| cart alert `trn` | `germanPlurals_andPositionalArguments` |
| stored dating value made translated | `aWriteInGerman_storesWhatEnglishStores` |

**Left English, as iOS at `034ccf35`**

| What | iOS source |
|---|---|
| Villager names | `CalendarViewModel.swift:296` (`name(of:)`, the id) |
| Festival names | `CalendarViewModel.swift:186,297` |
| Shop names | `ShopsViewModels.swift:158` (`shop.name`) |
| Map place names and pin lines | `MapPinBuilder.swift:43,48` |
| Item names, item categories, weather words, shop locations | `GiftsModels.swift:120,139`, `ItemDetailViewModel.swift:98,159` |
| "Krobus" (filter title) | `CalendarText.swift` `kindTitle` |
| Weekday and season words in Shops, Birthdays, villager and item pages | `ShopHours.swift:45-47`, `ShopsRows.swift:47-49`, `BirthdaysModels.swift:29`, `ItemDetailViewModel.swift:174` |
| "AM"/"PM", "am"/"pm", "midnight"/"noon", the gold "g" | `ScheduleResolver.swift:112`, `ShopHours.swift:26`, `ItemDetailViewModel.swift:110,185`, `ShopsRows.swift:130` |
| Report contexts ("Villager: …") | `VillagerDetailViewController.swift:358`, `ScheduleFeature.swift:83` |

**Left open**

- "Add to to-do" / "Added" on the item page is `notes/TodoLink.kt:32,35`, another ticket's package.
- Corrected by ASV-674: no screen model keeps old-language text after a language change, as `ShellActivity` clears the view models when it is re-created in another language (ASV-660).
