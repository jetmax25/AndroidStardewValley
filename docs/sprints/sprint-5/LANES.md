# Sprint 5 lanes

Monsters, Perfection, Skills, Achievements, Equipment (ASV-300–321) and the backlog tickets (ASV-330–350: sprint-4 and sprint-3 follow-ups, 2.12, the art cache race). A ticket starts only when every `Depends on` is merged; two tickets that edit one file never run at once (PROCESS "Parallelism"). Up to **5** implementers at once (sprints 3 and 4 are closed).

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
| ASV-317 | Perfection rows, stardrops, shipped | logic | — | P |
| ASV-318 | Perfection calculator + next best step | logic | 301, 305, 309, 317 | P |
| ASV-319 | Stardrops + Shipping list models | logic | 309, 317 | P |
| ASV-320 | Perfection screen | ui | 300, 318 | P |
| ASV-321 | Stardrops + Shipping lists | ui | 319, 320 | P |
| ASV-330 | Checklists-only pages on every tab (9.1.1) | ui | 300 | R |
| ASV-331 | Filter sheet session-filter signal (9.1.2) | ui | — | L |
| ASV-332 | Scroll position on Back (9.1.9) | ui | 331 | L |
| ASV-333 | First farm on a farmless database (9.1.6) | logic | — | B1 |
| ASV-334 | S4 page parity notes (9.1.3, 9.1.4, 9.1.10–12, 9.3.2) | ui | — | B2 |
| ASV-335 | Known CI flakes, legendary golden, Robolectric comments | infra | — | B3 |
| ASV-336 | Villager tests on `RoomTestDb`, heart event helper (9.2.2, 9.2.3, 10.3.2) | infra | 335 (`PROCESS.md`) | V |
| ASV-337 | Discriminating S4 tests, order and empty pins | infra | 334 | B2 |
| ASV-338 | One in-game order, season title, money pattern | logic | 334 | B2 |
| ASV-339 | S4 tidy: comments, token, warnings, row Details style, list ids | ui | 330, 337, 338 | B2 |
| ASV-340 | Search rows internal, one distance loop | logic | — | B5 |
| ASV-341 | Old screens below the action bar on API 35 (2.12) | ui | — | B6 |
| ASV-342 | Art cache check-and-insert race (known flake) | logic | — | AC |
| ASV-343 | Template tint, art job tidy (10.1.1, 10.2.3) | ui | 342 | AC |
| ASV-344 | Schedule filters saveable, mirror gone (10.1.4, 10.2.4) | ui | 331, 336 | V |
| ASV-345 | Detail header badge (10.1.5) | ui | 347 | V |
| ASV-346 | Farm line in the first frame (10.1.6) | ui | — | B7 |
| ASV-347 | Villager gifts off main, one heart-events read (10.2.1, 10.2.5) | logic | 344 | V |
| ASV-348 | One item-sprite helper (10.2.2) | ui | 339, 350 | V |
| ASV-349 | Villager tile form (10.2.6) | ui | 345 | V |
| ASV-350 | Villager dead code, test gaps, golden list (10.2.7, 10.3.1, 10.3.4, 10.4.1) | ui | 349 | V |

## Dependency graph

```
300 ─┬─► 303 ─► 304            (M: 301 ─► 302 ─► 303)
     ├─► 307 ─► 308            (S: 305 ─► 306 ─► 307)
     ├─► 311                   (A: 309 ─► 310 ─► 311)
     ├─► 315 ─► 316 ◄─ 314     (E: 312 ─┬─► 313 ─► 315 ; 312 ─► 314 ; 331 ─► 316)
     ├─► 320 ─► 321 ◄─ 319     (P: 317 ─┬─► 319 (+309) ; 301 + 305 + 309 + 317 ─► 318 ─► 320)
     └─► 330 ─► 339 ◄─ 338 ◄─ 334 ─► 337 ─► 339
331 ─► 332 ; 331 ─► 316
335 ─► 336 (PROCESS.md)
V: 336 ─► 344 (+331) ─► 347 ─► 345 ─► 349 ─► 350 ─► 348 (+339)
AC: 342 ─► 343
333, 340, 341, 346 stand alone
```

Critical path: 301/305/309/317 → 318 → 320 → 321 (Perfection waits on the Monsters and Skills progress files). Start set: **300, 301, 305, 309, 342** (342 first among the backlog tickets: it removes a known CI flake; then 312, 317, 331, 333, 334, 335 as slots free). Suggested order with 5 slots: (300, 301, 305, 309, 312) → (317, 302, 306, 310, 313) → (314, 331, 318, 319, 303) → screens as they free (307, 311, 315, 320, 304, 308, 316, 321) with the backlog tickets filling idle slots; 330 and 339 go late (both touch the nav graph or many S4 files).

## Lanes (no two lanes edit one file)

| Lane | Order | Files it owns |
|---|---|---|
| R routing | 300 → 330 | `ui/checklists/ChecklistsNavGraph.kt` (300's S5 binding; 330's per-tab registrations); creates `ui/monsters/MonstersRoutes.kt`, `ui/skills/SkillsRoutes.kt`, `ui/achievements/AchievementsRoutes.kt`, `ui/equipment/EquipmentRoutes.kt`, `ui/perfection/PerfectionRoutes.kt` (300 only: Coming soon placeholders); `ui/search/SearchRouting.kt` + `test/…/ui/search/SearchRoutingTest.kt` (300); new `test/…/ui/checklists/SprintFiveRoutesTest.kt` (300); 330 edits `ui/quests/QuestsRoutes.kt`, `ui/crafting/CraftingRoutes.kt`, `ui/secretnotes/SecretNotesRoutes.kt` and adds its own test |
| M monsters | 301 → 302 → 303 → 304 | `monsters/**` (new), `ui/monsters/**` (`MonstersRoutes.kt` 303 then 304), `monster*_` goldens |
| S skills | 305 → 306 → 307 → 308 | `skills/**` (new), `ui/skills/**` (`SkillsRoutes.kt` 307 then 308), `skills_*`, `skill_*`, `mastery_*` goldens |
| A achievements | 310 → 311 | `achievements/**` (new), `ui/achievements/**`, `achievement*_` goldens |
| E equipment | 312 → (313 ∥ 314); 315 → 316 | `equipment/**` (new; 313 and 314 different files), `ui/equipment/**` (`EquipmentRoutes.kt` 315 then 316), `equipment_*`, `compare_weapons_*` goldens |
| P perfection | 309, 317 → (318 ∥ 319) → 320 → 321 | `perfection/**` (new; 309 `PerfectionCounting.kt`, 317 rows/progress, 318 calculator, 319 list models: one file each), `ui/perfection/**` (`PerfectionRoutes.kt` 320 then 321), `perfection_*`, `stardrops_*`, `shipping_*` goldens |
| L lists | 331 → 332 | `ui/design/ListDisplayOptionsMenu.kt`, `ui/design/StardewFilterSheet.kt`, `ui/design/StardewTrackerList.kt`, `ui/design/StardewList.kt`, `ui/crafting/CraftingListScreen.kt` + `crafting/CraftingListModel.kt` (331: the workaround), their tests |
| B1 | 333 | `app/src/debug/…/ui/shell/ShellActivity.kt`, `farm/FarmStore.kt`, `app/src/testDebug/…/ui/shell/ShellActivityTest.kt`, `test/…/farm/FarmStoreTest.kt` |
| B2 | 334 → (337 ∥ 338) → 339 | 334: `ui/checklists/fishing/FishDetailScreen.kt`, `checklists/fishing/FishingModel.kt`, `ui/checklists/communitycenter/CommunityCenterScreen.kt`, `ui/secretnotes/SecretNoteDetailScreen.kt`, `checklists/communitycenter/CommunityCenterJoja.kt` and their tests/goldens; 337: `QuestDetailScreenTest`, `RaccoonScreenTest`, `FishPondsScreenTest`, `FarmTodayDataSourceTest`, shopping-list tests, `docs/sprints/sprint-4/ASV-261-fish-ponds-screens.md`; 338: `MuseumModel.kt`, `FishingModel.kt`, `villagers/CalendarSort.kt`, `CommunityCenterScreen.kt`, `ShoppingListScreen.kt` + a new shared file; 339: `ui/design/StardewRow.kt`, `StardewNamedSizes.kt`, `ListDisplayOptions.kt`, KDoc lines in `ChecklistsNavGraph.kt`, `extras/BooksModels.kt`, `extras/RaccoonModels.kt`, `today/FarmTodayDataSource.kt`, `ShoppingListScreen.kt`, `CommunityCenterScreen.kt`, `CommunityCenterStrings.kt`, `RoomTestDb.kt`, `RaccoonScreenshotTest.kt`, re-recorded row goldens |
| B3 | 335 | `test/…/ui/checklists/cooking/CookingScreenTest.kt`, `SearchKeystrokePerformanceTest.kt`, `FishingScreenshotTest.kt` + the legendary goldens, `app/build.gradle` and `gradle/libs.versions.toml` (comment lines only), `docs/parity/PROCESS.md` (known-flake rows) |
| V villagers | 336 → 344 → 347 → 345 → 349 → 350 → 348 | `ui/villagers/**` and `villagers/**` (one ticket at a time: most touch `VillagerDetailScreen.kt` or `ScheduleScreen.kt`), the nine villager tests (336), `docs/parity/DECISIONS.md` A15 line (336); `ui/design/StardewDetailHeader.kt` (345), `ui/design/StardewTileGrid.kt` (349), `ui/design/StardewButton.kt` and one constant in `ui/shell/StardewShell.kt` (350), `ComponentCatalog.kt`, `ComponentScreenshotTest.kt`, `docs/design-system/ANDROID.md` (345 → 349 → 350); 348: the item-sprite helper plus the Cooking, Community Center and Gifts screens (after 339) |
| B5 | 340 | `search/providers/**` (visibility), `search/SearchText.kt`, their tests |
| B6 | 341 | old-screen layouts/fragments for the Checklists header and Edit Farms (`fragments/EditFarmsFragment.kt`, `fragments/ChecklistsFragment.kt` or their layouts), an old-screen test |
| AC art cache | 342 → 343 | `ui/design/StardewArt.kt`, `test/…/ui/design/StardewArtCacheTest.kt`, `StardewColors.kt` if a role is added (343), goldens 343 re-records (claimed at dispatch; any screen golden a running ticket owns waits) |
| B7 | 346 | the bar title / shell farm state (`ui/design/StardewChrome.kt` bar title and the shell state it reads) |

**Routing tests are not edited by screen tickets.** `SprintFiveRoutesTest.kt` (ASV-300) asserts each row, page, search result and domain route by `ShellNavigator.currentRoute()`, never by screen text, so ASV-303…321 never edit it, nor `ChecklistsNavGraphTest.kt`, `PartBChecklistsRoutesTest.kt` or `SearchRoutingTest.kt`; each adds its own tests.

## Single-writer hotspots

| File | Edited by | Edit |
|---|---|---|
| `ui/checklists/ChecklistsNavGraph.kt` | **ASV-300**, then ASV-330, then ASV-339 (KDoc only) | 300: the five rows call their route files (`checklistsTabDestinations`), every-tab pages in `checklistDestinations`, `searchRoute` MONSTER / SKILL / ACHIEVEMENT, `domainRoute` Equipment. 330: per-tab registration of the three S4 pages (9.1.1). |
| `ui/search/SearchRouting.kt` | **ASV-300 only** | drop the dead BUNDLE / MUSEUM Coming soon branches (9.1.5); every S5 kind now resolves through `searchRoute` |
| `ui/shell/StardewShell.kt`, `ui/shell/ShellHubs.kt` | **none**, except ASV-350's removal of `ShellStrings.SCHEDULE` (one constant; `ShellHubs.kt` untouched) | The hub rows exist (`ShellHubs.kt:104-110`) and already route to `tab/Checklists/<slug>`. |
| `app/build.gradle`, `gradle/libs.versions.toml` | ASV-335 only (comment text, 8.7.4) | No new dependency. |
| `AndroidManifest.xml`, `StardewDatabase.kt` (Room) | **none** | Every S5 domain is a `tracker_progress` row through `FarmStore`. |
| `farm/ProgressScope.kt` | **none** | All ten S5 domains are already classified (`:75-95, 119`); constants live in the feature files, each test asserting the name and `ProgressScope.of` (as S4 part B). |
| `farm/FarmStore.kt` | ASV-333 only | first-farm creation |
| `guidedata/GuideData.kt`, `guidedata/Rows.kt` | **none** | S5 types its tables with `typedTable` in its own files. |
| `ui/design/ListDisplayOptions.kt` | ASV-339 only | the saved-id record (all S5 ids at once) |
| `docs/parity/PROCESS.md`, `docs/parity/DECISIONS.md` | ASV-342, ASV-335, ASV-336, one at a time in claim order | Each removes only its own known-flake row (342: `StardewArtCacheTest`, added by this plan; 335: Cooking and keystroke timing; 336: the `RoomTestDb` villager note and A15's exception). Nothing else in S5 edits them. |
| `ui/design/StardewRow.kt` | ASV-339 only | the "Details" text style; it re-records every golden that changes, S5 goldens merged before it included. |
| `ui/design/StardewTrackerList.kt` | ASV-331 → ASV-332 | S5 list screens use it unchanged; a screen ticket that finds it must change it records it and waits on the claim. |
| `ComponentCatalog.kt`, `ComponentScreenshotTest.kt`, `docs/design-system/ANDROID.md` | ASV-345 → ASV-349 → ASV-350 (lane V) | S5's feature composables are feature-local (README decisions); only the villager backlog tickets touch the catalog. |
| `ui/design/StardewArt.kt` | ASV-342 → ASV-343 | the race fix, then the tint and job tidy |
| `itemdetail/ItemStatus.kt`, `ItemDetailStrings.kt`, `itemdetail/ItemDomain.kt` | **none** | "Equipment" is already a domain (`ItemDomain.kt:30, 41`, `ItemDetailStrings.kt:76`); the item "Shipped" row stays "Not tracked yet" as on iOS. |

## Files shared with Sprint 3

Sprint 3 is closed (#153 merged as `6111042` during planning); `ui/villagers/**` is free. Its files are owned in S5 by lane V (above); claimed in `file-claims.md` at dispatch like any other.

| File | Order |
|---|---|
| `ui/villagers/**`, `villagers/**`, `test/…/ui/villagers/**` | Lane V only, serial (336 → 344 → 347 → 345 → 349 → 350 → 348); ASV-338 also edits `villagers/CalendarSort.kt` (claim order with lane V). |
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

Read only by S5: `fish`, `eventIds`, `museum`, `crafting` (ASV-309), `friendshipHearts`, `spouse` (ASV-317/318), `ccStandard` (ASV-318's "Other checklists"). No S5 domain has a daily reset.

Saved list ids (`ListDisplayOptionsStore`, device-wide): `monsters.goals`, `monsters.all` (sort and show-completed; search session-only), `skills.mastery` (+ `relevantNow`), `achievements` (sort, show-completed only), `equipment.weapons`, `equipment.rings`, `equipment.boots`, `equipment.hats`, `equipment.trinkets` (+ `relevantNow`), `perfection.stardrops`, `perfection.shipping` (+ `relevantNow`). Compare weapons saves nothing (its Type pill and picks are session state).
