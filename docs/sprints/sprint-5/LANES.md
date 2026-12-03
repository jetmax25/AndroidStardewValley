# Sprint 5 lanes

Monsters, Perfection, Skills, Achievements, Equipment (ASV-300–321, ASV-353) and the backlog tickets (ASV-330–352: sprint-4 and sprint-3 follow-ups, 2.12, the art cache race). A ticket starts only when every `Depends on` is merged; two tickets that edit one file never run at once (PROCESS "Parallelism"). Up to **5** implementers at once (sprints 3 and 4 are closed).

Paths: `…/` = `app/src/main/java/com/pickledgames/stardewvalleyguide/`; tests `test/…/` = `app/src/test/java/com/pickledgames/stardewvalleyguide/`; goldens under `app/src/test/screenshots/`. iOS citations are `StardewValleyGuide` at `034ccf35`.

## Tickets

| Ticket | Title (short) | Layer | Depends on | Lane |
|---|---|---|---|---|
| ASV-300 | Bind S5 rows, every-tab pages, search kinds, Equipment details | ui | — | R |
| ASV-301 | Monster rows, kills and claimed | logic | — | M |
| ASV-302 | Kill goals, monster list, monster page models | logic | 301 | M |
| ASV-303 | Monsters root + Kill goals | ui | 300, 302 | M |
| ASV-304 | Monster list + monster page | ui | 303 | M |
| ASV-305 | Skills rows, levels, professions, mastery | logic | — | S |
| ASV-306 | Skills root, skill page, Mastery models | logic | 305 | S |
| ASV-307 | Skills root + skill page | ui | 300, 306 | S |
| ASV-308 | Mastery list | ui | 307 | S |
| ASV-309 | Shared counts (fish, dishes, museum, crafted) | logic | — | P |
| ASV-310 | Achievement rows, counter, list + page models | logic | 309 | A |
| ASV-311 | Achievements list + page | ui | 300, 310 | A |
| ASV-312 | Equipment rows, owned flags, catalog | logic | — | E |
| ASV-313 | Equipment root, list, page models | logic | 312 | E |
| ASV-314 | Weapon comparison + Compare model | logic | 312 | E |
| ASV-315 | Equipment root, lists, page | ui | 300, 313 | E |
| ASV-316 | Compare weapons | ui | 314, 315, 331 | E |
| ASV-317 | Perfection rows, stardrops, shipped, doable-now gates | logic | — | P |
| ASV-318 | Perfection calculator (counts, summary, overall, other checklists) | logic | 301, 305, 309, 317 | P |
| ASV-319 | Stardrops + Shipping list models | logic | 309, 317 | P |
| ASV-353 | Perfection next best step | logic | 318 | P |
| ASV-320 | Perfection screen + screen group and holder | ui | 300, 353 | P |
| ASV-321 | Stardrops + Shipping lists in the group | ui | 319, 320 | P |
| ASV-330 | Checklists-only pages on every tab (9.1.1) | ui | 300, 331 | R |
| ASV-331 | Filter sheet session-filter signal (9.1.2) | ui | — | L |
| ASV-332 | Scroll position on Back (9.1.9, 10.1.3) | ui | 331 | L |
| ASV-333 | First farm on a farmless database (9.1.6, 10.1.7) | logic | 300 | B1 |
| ASV-334 | S4 page parity notes (9.1.3, 9.1.4, 9.1.10–12, 9.3.2) | ui | — | B2 |
| ASV-335 | Known CI flakes, legendary golden, Robolectric comments | infra | 334, 342 | B3 |
| ASV-336 | Villager tests on `RoomTestDb`, heart event helper (9.2.2, 9.2.3, 10.3.2) | ui | 335 | V |
| ASV-337 | Discriminating S4 tests, order and empty pins | ui | 334 | B2 |
| ASV-338 | One in-game order, season title, money pattern | logic | 334 | B2 |
| ASV-339 | S4 tidy: comments, token, warnings, row Details style, list ids | ui | 330, 337, 338 | B2 |
| ASV-340 | Search rows internal, one distance loop | logic | — | B5 |
| ASV-341 | Old screens below the action bar on API 35 (2.12) | ui | — | B6 |
| ASV-342 | Art cache check-and-insert race (known flake) | logic | — | AC |
| ASV-343 | Template icon colour per place, art job tidy (10.1.1, 10.2.3) | ui | 342, 348 | AC |
| ASV-344 | Schedule filters saveable, mirror gone (10.1.4, 10.2.4) | ui | 331, 336 | V |
| ASV-345 | Detail header badge (10.1.5) | ui | 347 | V |
| ASV-346 | Shell farm name for pushed screens; Today first (10.1.6) | ui | 333 | B1 |
| ASV-347 | Villager gifts off main, one heart-events read (10.2.1, 10.2.5 first half) | logic | 344 | V |
| ASV-348 | One item-sprite helper (10.2.2) | ui | 339, 351 | V |
| ASV-349 | Villager tile form (10.2.6) | ui | 345 | V |
| ASV-350 | Villager dead code, test gaps, golden list (10.2.7, 10.3.1, 10.3.4, 10.4.1) | ui | 349 | V |
| ASV-351 | Bar Report button; villager, schedule, event pages (10.1.2) | ui | 350 | V |
| ASV-352 | Report button on fish, museum, dish, bundle pages (10.1.2) | ui | 335, 339, 348, 351 | B2 |

## Dependency graph

```
300 ─┬─► 303 ─► 304            (M: 301 ─► 302 ─► 303)
     ├─► 307 ─► 308            (S: 305 ─► 306 ─► 307)
     ├─► 311                   (A: 309 ─► 310 ─► 311)
     ├─► 315 ─► 316 ◄─ 314     (E: 312 ─┬─► 313 ─► 315 ; 312 ─► 314 ; 331 ─► 316)
     ├─► 320 ─► 321 ◄─ 319     (P: 317 ─► 319 (+309) ; 301 + 305 + 309 + 317 ─► 318 ─► 353 ─► 320)
     ├─► 330 (+331) ─► 339 ◄─ 338 ◄─ 334 ─► 337 ─► 339
     └─► 333 ─► 346
331 ─► 332 ; 331 ─► 316
342 ─► 335 (+334) ─► 336
V: 336 ─► 344 (+331) ─► 347 ─► 345 ─► 349 ─► 350 ─► 351 ─► 348 (+339) ─► 343 (+342)
351 + 348 + 335 + 339 ─► 352
340, 341 stand alone
```

Critical path: 301/305/309/317 → 318 → 353 → 320 → 321 (Perfection waits on the Monsters and Skills progress files), and lane V (eight tickets in a row). Start set: **300, 301, 305, 309, 342** (342 removes a known CI flake), then 312, 317, 331, 334, 340, 341 as slots free. Suggested order with 5 slots: (300, 301, 305, 309, 342) → (312, 317, 302, 306, 310) → (313, 314, 318, 319, 331) → (334, 335, 333, 303, 307) → screens as they free, lane V from 336 as soon as 335 merges, the other backlog tickets filling idle slots; 330, 339 and 352 go late.

## Lanes (no two lanes edit one file)

| Lane | Order | Files it owns |
|---|---|---|
| R routing | 300 → 330 | `ui/checklists/ChecklistsNavGraph.kt` (300's S5 binding; 330's per-tab registrations); creates `ui/monsters/MonstersRoutes.kt`, `ui/skills/SkillsRoutes.kt`, `ui/achievements/AchievementsRoutes.kt`, `ui/equipment/EquipmentRoutes.kt`, `ui/perfection/PerfectionRoutes.kt` (300 only: Coming soon placeholders); `ui/search/SearchRouting.kt` + `test/…/ui/search/SearchRoutingTest.kt`, `test/…/ui/checklists/ChecklistsNavGraphTest.kt`, `app/src/testDebug/…/ui/shell/ShellActivityTest.kt` (300: the cases S5 changes, see "Routing tests"); new `test/…/ui/checklists/SprintFiveRoutesTest.kt` (300); 330 edits `ui/quests/QuestsRoutes.kt`, `ui/crafting/CraftingRoutes.kt`, `ui/secretnotes/SecretNotesRoutes.kt`, `ui/checklists/museum/MuseumRoutes.kt`, the openers `ui/quests/QuestsListScreen.kt`, `ui/secretnotes/SecretNotesListScreen.kt`, `ui/crafting/CraftingListScreen.kt` (after 331) and adds its own test |
| M monsters | 301 → 302 → 303 → 304 | `monsters/**` (new), `ui/monsters/**` (`MonstersRoutes.kt` 303 then 304), `monster*_` goldens |
| S skills | 305 → 306 → 307 → 308 | `skills/**` (new), `ui/skills/**` (`SkillsRoutes.kt` 307 then 308), `skills_*`, `skill_*`, `mastery_*` goldens |
| A achievements | 310 → 311 | `achievements/**` (new), `ui/achievements/**`, `achievement*_` goldens |
| E equipment | 312 → (313 ∥ 314); 315 → 316 | `equipment/**` (new; 313 and 314 different files), `ui/equipment/**` (`EquipmentRoutes.kt` 315 then 316), `equipment_*`, `compare_weapons_*` goldens |
| P perfection | 309, 317 → (318 ∥ 319); 318 → 353 → 320 → 321 | `perfection/**` (new; one file each: 309 `PerfectionCounting.kt`, 317 rows and trackers, 318 calculator and `PerfectionSource`, 319 list models, 353 `NextBestStep.kt`), `ui/perfection/**` (320 creates the group and `PerfectionSourceHolder` in `PerfectionRoutes.kt`; 321 adds the two lists to it), `perfection_*`, `stardrops_*`, `shipping_*` goldens |
| L lists | 331 → 332 | `ui/design/ListDisplayOptionsMenu.kt`, `ui/design/StardewFilterSheet.kt`, `ui/design/StardewTrackerList.kt`, `ui/design/StardewList.kt`, `ui/crafting/CraftingListScreen.kt` + `crafting/CraftingListModel.kt` (331: the workaround; 330 edits the screen's `:79` after it), their tests |
| B1 shell farm | 333 → 346 | 333: `farm/FarmStore.kt`, `database/FarmDao.kt` (a transactional insert-if-empty, no schema change), `repositories/FarmRepository.kt` (its first load uses it), `app/src/debug/…/ui/shell/ShellActivity.kt`, `test/…/farm/FarmStoreTest.kt`, `ShellActivityTest.kt` (one added case, after 300); 346: `ui/shell/ShellEnvironment.kt`, new `ui/shell/ShellFarmName.kt`, `ShellActivity.kt`, `ui/today/TodayScreen.kt` / `TodayRoute.kt` (no other screen: BACKLOG 10.1.8) |
| B2 | 334 → (337 ∥ 338) → 339 → 352 | 334: `ui/checklists/fishing/FishDetailScreen.kt`, `checklists/fishing/FishingModel.kt`, `ui/checklists/communitycenter/CommunityCenterScreen.kt`, `ui/secretnotes/SecretNoteDetailScreen.kt`, `checklists/communitycenter/CommunityCenterJoja.kt`, their tests, the `fish_detail_*` goldens (before 335); 337: `QuestDetailScreenTest`, `RaccoonScreenTest`, `FishPondsScreenTest`, `FarmTodayDataSourceTest`, shopping-list tests, `docs/sprints/sprint-4/ASV-261-fish-ponds-screens.md`; 338: `MuseumModel.kt`, `FishingModel.kt`, `villagers/CalendarSort.kt`, `CommunityCenterScreen.kt`, `ShoppingListScreen.kt` + a new shared file; 339: `ui/design/StardewRow.kt`, `StardewNamedSizes.kt`, `ListDisplayOptions.kt`, KDoc lines in `ChecklistsNavGraph.kt`, `extras/BooksModels.kt`, `extras/RaccoonModels.kt`, `today/FarmTodayDataSource.kt`, `ShoppingListScreen.kt`, `CommunityCenterScreen.kt`, `CommunityCenterStrings.kt`, `RoomTestDb.kt`, `RaccoonScreenshotTest.kt`, re-recorded row goldens; 352: `FishDetailScreen.kt`, `ui/checklists/museum/MuseumDetailScreen.kt`, `ui/checklists/cooking/CookingDetailScreen.kt`, `ui/checklists/communitycenter/BundleScreen.kt`, their tests and goldens |
| B3 | 335 (after 334, 342) | `test/…/ui/checklists/cooking/CookingScreenTest.kt`, `SearchKeystrokePerformanceTest.kt`, `FishingScreenshotTest.kt` + `fish_detail_legendary_light.png` (after 334's re-record), `app/build.gradle` and `gradle/libs.versions.toml` (comment lines only), `docs/parity/PROCESS.md` (known-flake rows) |
| V villagers | 336 → 344 → 347 → 345 → 349 → 350 → 351 → 348 | `ui/villagers/**` and `villagers/**` (one ticket at a time: most touch `VillagerDetailScreen.kt` or `ScheduleScreen.kt`), the nine villager tests (336), `docs/parity/DECISIONS.md` A12 and A15 lines and PROCESS's `RoomTestDb` row (336); `ui/design/StardewDetailHeader.kt` (345), `ui/design/StardewTileGrid.kt` (349), `ui/design/StardewButton.kt` and one constant in `ui/shell/StardewShell.kt` (350), the Report button in `ui/design/` (`StardewHub.kt`'s `StardewBarTitle` or a new `StardewReportButton.kt`) and the villager, schedule and event pages (351), `ComponentCatalog.kt`, `ComponentScreenshotTest.kt`, `docs/design-system/ANDROID.md` (345 → 349 → 350 → 351); 348: the item-sprite helper plus the Cooking, Community Center and Gifts screens (after 339) |
| B5 | 340 | `search/providers/**` (visibility), `search/SearchText.kt`, their tests |
| B6 | 341 | old-screen layouts/fragments for the Checklists header and Edit Farms (`activities/MainActivity.kt`, `fragments/EditFarmsFragment.kt`, `fragments/ChecklistsFragment.kt`, `fragments/FriendshipsFragment.kt` or their layouts), an old-screen test |
| AC art cache | 342 → 343 (after lane V's 348) | `ui/design/StardewArt.kt`, `test/…/ui/design/StardewArtCacheTest.kt`, `docs/parity/PROCESS.md` (342's own row); 343: the row-tag icon path in `ui/design/StardewRow.kt` and the `friendship*` goldens (after lane V) |

**Routing tests.** `SprintFiveRoutesTest.kt` (ASV-300) asserts each row, page, search result and domain route by `ShellNavigator.currentRoute()`, never by screen text, so ASV-303…321 never edit it. ASV-300 also moves the three existing cases S5 would break off the features it ships: `ChecklistsNavGraphTest.kt:224-225` ("Equipment details" now has a route: asserted as `equipment/item/(O)24`), `SearchRoutingTest.kt:76-85` (the "a monster still opens Coming soon" case moves to SHOP "Shops", still Coming soon after S5, and is renamed), `ShellActivityTest.kt:152-157` (the hub-row Coming soon case uses the Farm hub's "Notes & To-dos", still Coming soon after S5). After ASV-300 no screen ticket edits `ChecklistsNavGraphTest.kt`, `PartBChecklistsRoutesTest.kt`, `SearchRoutingTest.kt`, and `ShellActivityTest.kt` only through ASV-333 (one added case, after 300).

## Single-writer hotspots

| File | Edited by | Edit |
|---|---|---|
| `ui/checklists/ChecklistsNavGraph.kt` | **ASV-300**, then ASV-330, then ASV-339 (KDoc only) | 300: the five rows call their route files (`checklistsTabDestinations`), every-tab pages in `checklistDestinations`, `searchRoute` MONSTER / SKILL / ACHIEVEMENT, `domainRoute` Equipment. 330: per-tab registration of the three S4 pages (9.1.1). |
| `ui/search/SearchRouting.kt` | **ASV-300 only** | `comingSoonFeature` returns null for BUNDLE, MUSEUM (9.1.5), MONSTER, SKILL and ACHIEVEMENT (all routed by `searchRoute` now) |
| `app/src/testDebug/…/ui/shell/ShellActivityTest.kt` | ASV-300 → ASV-333 | 300: the hub-row Coming soon case moves to "Notes & To-dos"; 333: one added farmless case |
| `ui/shell/StardewShell.kt`, `ui/shell/ShellHubs.kt` | **none**, except ASV-350's removal of `ShellStrings.SCHEDULE` (one constant; `ShellHubs.kt` untouched) | The hub rows exist (`ShellHubs.kt:104-110`) and already route to `tab/Checklists/<slug>`. |
| `app/src/debug/…/ui/shell/ShellActivity.kt` | ASV-333 → ASV-346 | 333: first farm before the first read; 346: the shell's farm name into `ShellEnvironment` |
| `app/build.gradle`, `gradle/libs.versions.toml` | ASV-335 only (comment text, 8.7.4) | No new dependency. |
| `AndroidManifest.xml`, `StardewDatabase.kt` (Room database class) | **none** | Every S5 domain is a `tracker_progress` row through `FarmStore`. ASV-333 adds one `@Transaction` method to `FarmDao.kt` (no schema, no migration). |
| `farm/ProgressScope.kt` | **none** | All nine S5 domains are already classified (`:75-95, 119`); constants live in the feature files, each test asserting the name and `ProgressScope.of` (as S4 part B). |
| `farm/FarmStore.kt`, `database/FarmDao.kt`, `repositories/FarmRepository.kt` | ASV-333 only | first-farm creation |
| `guidedata/GuideData.kt`, `guidedata/Rows.kt` | **none** | S5 types its tables with `typedTable` in its own files. |
| `ui/design/ListDisplayOptions.kt` | ASV-339 only | the saved-id record (all S5 ids at once) |
| `docs/parity/PROCESS.md`, `docs/parity/DECISIONS.md` | ASV-342 → ASV-335 → ASV-336 | Each removes only its own known-flake row (342: `StardewArtCacheTest`, added by this plan; 335: Cooking and keystroke timing; 336: the `RoomTestDb` row, A15's villager exception and A12's caller list). Nothing else in S5 edits them. |
| `ui/design/StardewRow.kt` | ASV-339 → ASV-343 (ordered through 339 → 348 → 343) | 339: the "Details" text style (re-records every golden that changes, S5 goldens merged before it included); 343: the row tag's icon colour (`:410-430`, `friendship*` goldens). |
| `ui/design/StardewTrackerList.kt` | ASV-331 → ASV-332 | S5 list screens use it unchanged; a screen ticket that finds it must change it records it and waits on the claim. |
| `ui/crafting/CraftingListScreen.kt` | ASV-331 → ASV-330 | 331: `:132, :205`; 330: `:79` |
| `fish_detail_legendary_light.png` (and every `fish_detail_*` golden) | ASV-334 → ASV-335 → ASV-352 | 334 re-records for the bar; 335 drops the threshold; 352 adds the Report button |
| `ComponentCatalog.kt`, `ComponentScreenshotTest.kt`, `docs/design-system/ANDROID.md` | ASV-345 → ASV-349 → ASV-350 → ASV-351 (lane V) | S5's feature composables are feature-local (README decisions); only the villager backlog tickets touch the catalog. |
| `ui/design/StardewArt.kt` | ASV-342 → ASV-343 | the race fix, then the per-place colour and job tidy |
| `friendship*` goldens | lane V (344…348) → ASV-343 | 343 re-records only after lane V |
| `itemdetail/ItemStatus.kt`, `ItemDetailStrings.kt`, `itemdetail/ItemDomain.kt` | **none** | "Equipment" is already a domain (`ItemDomain.kt:30, 41`, `ItemDetailStrings.kt:76`); the item "Shipped" row stays "Not tracked yet" as on iOS. ASV-351 reuses `REPORT_INCORRECT_INFO` (`ItemDetailStrings.kt:53`) without editing the file. |

## Files shared with Sprint 3

Sprint 3 is closed (#153 merged as `6111042` during planning); `ui/villagers/**` is free. Its files are owned in S5 by lane V (above); claimed in `file-claims.md` at dispatch like any other.

| File | Order |
|---|---|
| `ui/villagers/**`, `villagers/**`, `test/…/ui/villagers/**` | Lane V only, serial (336 → 344 → 347 → 345 → 349 → 350 → 351 → 348); ASV-338 also edits `villagers/CalendarSort.kt` (claim order with lane V). |
| `ui/design/StardewList.kt`, `StardewTrackerList.kt` | ASV-331 → ASV-332 (332's scroll fix covers the villager lists, BACKLOG 10.1.3). |
| `docs/sprints/BACKLOG.md`, `docs/parity/MATRIX.md`, `docs/progress/LOG.md` | Orchestrator only (PROCESS); this plan merged `6111042` into its branch. |

## Persisted names (identical to iOS; never change)

| `tracker_progress.domain` | Entity id | Slot | Scope | iOS source | Ticket |
|---|---|---|---|---|---|
| `eradication` | `EradicationGoals.json` id (`slimes`) | int = kills (absent = 0) | per-player | `MonstersProgress.swift:10-50`, `ProgressScope.swift:49` | 301 |
| `eradication` | `claimed.<goal id>` | completed | per-player | same | 301 |
| `mines` (read only) | `deepestFloor` | int | shared | `MonstersProgress.swift:63-65`, `ProgressScope.swift:80` | 301 |
| `skillLevel` | `Skills.json` id (`farming`) | int 1…10, absent = 0 | per-player | `TrackerProgress.swift:28-35`, `ProgressScope.swift:62` | 305 |
| `professionToggles` | `Professions.json` id (`tiller`) | text `on` / absent | per-player | `TrackerProgress.swift:64-84`, `ProgressScope.swift:56` | 305 |
| `mastery` | skill id (`combat`) | completed | per-player | `TrackerProgress.swift:37-41`, `ProgressScope.swift:55` | 305 (Equipment reads `combat`) |
| `achievement` | `Achievements.json` id (`greenhorn`) | completed (hand-ticked only) | per-player | `AchievementsProgress.swift:9`, `ProgressScope.swift:44` | 310 |
| `equipmentOwned` | row slug (`galaxy-sword`, `party-hat-red`), never an item id | completed | per-player | `EquipmentProgress.swift:9`, `ProgressScope.swift:48` | 312 |
| `stardrop` | `Stardrops.json` id (`krobus`) | completed (hand-ticked) | per-player | `PerfectionTrackers.swift:11`, `ProgressScope.swift:64` | 317 |
| `shipped` | `ShippingCollection.json` id (`brown-egg`) | completed | per-player | `PerfectionTrackers.swift:19`, `ProgressScope.swift:61` | 317 |

Read only by S5: `fish`, `eventIds`, `museum`, `crafting` (ASV-309), `friendshipHearts`, `spouse` (ASV-317/318), `ccStandard`, or `ccRemixed` on a remixed farm (ASV-318's "Other checklists"; as built, sprint-5 close: the remixed count is an open product question, BACKLOG 11.0.1). No S5 domain has a daily reset.

Saved list ids (`ListDisplayOptionsStore`, device-wide): `monsters.goals`, `monsters.all` (sort and show-completed; search session-only), `skills.mastery` (+ `relevantNow`), `achievements` (sort, show-completed only), `equipment.weapons`, `equipment.rings`, `equipment.boots`, `equipment.hats`, `equipment.trinkets` (+ `relevantNow`), `perfection.stardrops`, `perfection.shipping` (+ `relevantNow`). Compare weapons saves nothing (its Type pill and picks are session state).
