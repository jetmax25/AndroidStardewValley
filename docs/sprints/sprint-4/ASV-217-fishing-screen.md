# ASV-217: Build the Fishing list with its season pills and Location, Weather and Time of day filters

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-200, ASV-206 |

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

- [ ] `FishingScreenTest`: on a Spring farm the Spring pill is on and the list shows the Spring count from `Fish.json`; "All" shows 77; the sheet's Weather "Rainy" with Location "Ocean" narrows to the table-computed count; Night excludes a fish whose only window ends at 21 (pick it from the table in the test); the Location, Weather and Time choices survive recreating the screen, the season does not; ticking Pufferfish stores `fish` / `(O)128`; a row tap opens `item/(O)128`; Today's Fishing link opens `tab/Today/fishing`.
- [ ] Goldens `fishing_list_{light,dark}`, `fishing_sheet_light` (sheet open with Weather icons).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
