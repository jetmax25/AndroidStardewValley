# ASV-217: Build the Fishing list with its season pills and Location, Weather and Time of day filters

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-200, ASV-206 |

**Parity row:** `docs/parity/MATRIX.md` → Fishing
**iOS reference (at `034ccf35`):** `Packages/FishingFeature/Sources/FishingFeature/FishingListViewController.swift:1-260` (`Patterns/List`; pill rows Season ("All | Spring | …") and Missing | All; Location, Weather (with `Sunny` / `Rainy` icons), Time of day and Sort in the sheet, each with its default marked; rows = box, sprite, name, no seasons line; box toggles, row opens the item screen with "Fishing details", or the fish detail with no item; the season follows the farm's on appear; no-matches clears search, then filters to All seasons).

## Scope

- `…/ui/checklists/fishing/FishingScreen.kt` (new): bar "Fishing" with the farm line; `StardewListScreen` placeholder "Search fish", ASV-206's menu in the header and `StardewFilterSheet`; rows (checkbox, sprite by item id, name); box toggles `fish`; row opens `openItem(itemId)`; calls `followFarmSeason` whenever the farm's season emits.
- `…/ui/checklists/fishing/FishingRoutes.kt`: `tab/Checklists/fishing` renders it; `fishingDestinations(tab)` (every tab) also registers `tab/<key>/fishing` on every other tab, so a link pushes the list on its own tab.
- `…/ui/today/TodayRoute.kt:140`: Today's `openFishing` link pushes `tab/Today/fishing` (`ShellNavigator.push`) instead of Coming soon "Fishing" (iOS pushes Fishing on the Today stack).

Files: `…/ui/today/TodayRoute.kt`, `…/ui/checklists/fishing/FishingScreen.kt`, `…/ui/checklists/fishing/FishingStrings.kt`, `…/ui/checklists/fishing/FishingRoutes.kt`, `test/…/ui/checklists/fishing/FishingScreenTest.kt`, `test/…/ui/checklists/fishing/FishingScreenshotTest.kt`, goldens `fishing_list_*`.

## Out of scope

- The fish detail (ASV-218). Old Android fish screens (D11).

## Acceptance criteria

- [x] `FishingScreenTest`: on a Spring farm the Spring pill is on and the list shows the Spring count from `Fish.json`; "All" shows 77; the sheet's Weather "Rainy" with Location "Ocean" narrows to the table-computed count; Night excludes a fish whose only window ends at 21 (pick it from the table in the test); the Location, Weather and Time choices survive recreating the screen, the season does not; ticking Pufferfish stores `fish` / `(O)128`; a row tap opens `item/(O)128`; Today's Fishing link opens `tab/Today/fishing`.
- [x] Goldens `fishing_list_{light,dark}`, `fishing_sheet_light` (sheet open with Weather icons).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| `FishingStrings` moves out of `FishingRoutes.kt` into `FishingStrings.kt` (both on the Files line); the placeholder reuses `FishingModel.PLACEHOLDER`. | The ticket lists `FishingStrings.kt`; one source for the words. |
| Route clash: `fishingDestinations` registers `tab/<key>/fishing` only through `FishingRoutes.perTabList(tab)`, null on Checklists, where the hub row owns the same route; `FishingRoutes.list(tab)` is the link target on any tab. Pinned by `theListRoute_isRegisteredPerTab_exceptOnChecklists_whereTheHubRowOwnsIt` and `theListOpens_onEveryTab`. | Navigation 2.10.2 keeps the last of two registrations of one route silently (review notes). |
| The season choice and the farm season the model last followed live in the screen's `rememberSaveable` state; the model is rebuilt from them, then `followFarmSeason` runs on each farm season emitted. Back from a pushed screen keeps the choice; a list opened fresh starts at the farm's season. | Museum review lesson; iOS `viewWillAppear` → `followFarmSeason` only moves the choice when the farm's season changed. |
| Box writes use `launchEdit`; the catches reload only when the farm's id changes; the list never calls `FishingModel.detail` (ASV-218 must pass `caught`). | Review lessons from PR #113. |
| A row's sprite: the item's `spriteKey` when the graph has the item (null, the blank frame, when it has none), else the fish's name. A row opens `openItem(itemId)` when the graph has the item, else `fish/{id}` on its tab. Every `Fish.json` fish has an item today, so the fallback is defensive; a test pins that. | iOS `deps.sprite(itemID, name)` and `didSelectRowAt`. |
| Criterion "Night excludes a fish whose only window ends at 21": no `Fish.json` fish has a window ending at exactly 21, so the test picks from the table a Spring fish whose only window ends by 21 (the Night preset's start) and asserts Night drops it and keeps an all-day fish. The 21 boundary itself is unit-tested in ASV-206's `FishFiltersTest`. | Literal reading has no fish to pick; the intent (a day-only fish is not a night fish) is kept. |
| "Nothing matches" from the filters alone cannot be reached with `Fish.json` (every season/location/weather combination has a fish), so the screen test covers the search step; the filter-clearing step is `FishingModel.clearFilters` (ASV-206). | Table check in the test session. |
| Out-of-ticket edit: `ui/design/StardewList.kt` `StardewPill` draws its icon in a square the words' height (`Modifier.size`) instead of `Modifier.height` alone, which left the icon 0 wide so no Sunny/Rainy art drew. No other golden uses a pill icon. | The `fishing_sheet_light` criterion needs the Weather icons. |
| Today: `TodayRouteStrings.FISHING` is removed (its only use was the Coming soon link). | Dead constant after the link pushes `tab/Today/fishing`. |

## Close-out

- `FishingScreenTest` (13 tests, all pass): hub row opens `tab/Checklists/fishing`, bar "Fishing, Test Farm", Spring pill on and the 51 Spring fish from `Fish.json`; All shows 77; Rainy + Ocean narrows to the table-computed Spring count; Night drops a day-only Spring fish (window ends by 21) and keeps an all-day one; Location, Weather, Time survive recreating the screen and Season returns to Spring; ticking Pufferfish stores `fish` / `(O)128`; Pufferfish's row opens `tab/Checklists/item/(O)128`; Today's Fishing link opens `tab/Today/fishing` on the Today tab; route-clash pin and the list opening on all five tabs; season survives Back from the item screen; an unsourced fish opens its item; a search's no-matches row clears only the search.
- Goldens `fishing_list_light`, `fishing_list_dark`, `fishing_sheet_light` recorded (Sardine caught; sheet with Sunny/Rainy art).
- Validate command: `BUILD SUCCESSFUL in 3m 58s` (1208 unit tests, 0 failures, 0 errors; verifyRoborazziDebug, lintDebug, performanceTest ran); reference data ok; image names ok (missing 0); `guidedata check ok: 79 files match MANIFEST.json`; `v4 id map and seed databases up to date`. Earlier runs under load average ~27 hit the known villager-test teardown flake (PR #115) and the known JIT crash (exit 134, re-run with the documented `JAVA_TOOL_OPTIONS`).
- The fish detail `fish/{id}` still shows Coming soon until ASV-218.
