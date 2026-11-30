# ASV-206: Port the Fishing filters and list model: season, location, weather, time of day

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Fishing
**iOS reference (at `034ccf35`):** `Packages/FishingFeature/Sources/FishingFeature/FishFilters.swift:1-131` (`FishTimeOfDay` hours and overlap rule, pill words incl. "Midday"; `FishLocationFilter` keywords; `FishWeatherFilter` and icons `Sunny`/`Rainy`); `Fish.swift:7-105` (`bitesInSun`/`bitesInRain`, stats per quality); `FishingViewModel.swift:6-88` (season starts at the farm's and follows it only when the farm's changes, `filteredByChoice`, sort, `emptyState`, `toggleCompletion`); `FishingListViewController.swift:27-51` (`listID = "fishing"`, extras `timeOfDay`, `location`, `weather`, section keys, pill rows `[Season, Completed]`), `:139-200` (season not stored; sheet order Location, Weather, Time of day; each section's default; the no-matches way out clears search, then filters to All seasons); tests `FishingFeatureTests.swift`, `FishingDisplayOptionsTests.swift`, `FishingPills.swift`.

## Scope

- `…/checklists/fishing/FishFilters.kt` (new): `FishTimeOfDay` (`any`, `morning` 6–12, `afternoon` 12–17, `evening` 17–21, `night` 21–26; a window that only touches the range does not match), `FishLocationFilter` (`all`, `ocean`, `river`, `lake`, `other`, iOS keyword lists verbatim), `FishWeatherFilter` (`any`, `sunny` = weather ≠ rainy, `rainy` = weather ≠ sunny). Raw values are the stored extras: never change them.
- `…/checklists/fishing/FishingModel.kt` (new):
  - Rows from `Fish.json`; caught from `fish` (entity = `Fish.json` id, ASV-008; **per-player**, viewing player = host until S6).
  - `seasonFilter`: starts at the farm's season (`FarmContext.season`); `followFarmSeason(season)` moves it only when the farm's season changed since last seen; "All seasons" = null; never saved.
  - `fish(search)`: season (fish has it), time, location, weather, Hide completed, search by name; sort in-game by item id or A–Z.
  - `emptyState` (filters active = season set or any of the three off its default) and `clearFilters()` (to All seasons and every default).
  - `toggle(farm, fishId)` via `FarmStore.toggleCompleted(TrackerDomains.FISH, id)`.
  - Menu: `ListDisplayOptionsMenu.saved("fishing", …)` with sections Season (session-only, farm's season marked default), Location ("All locations" default), Weather ("Any" default, pill icons `Sunny`/`Rainy`), Time of day ("Any time" default, pill words "Any/Morning/Midday/Evening/Night"); pill rows `[Season, Completed]`; placeholder "Search fish".
  - `detail(fishId)`: header line (seasons in words), catch windows "6:00 AM - 11:00 AM", weathers, quality stats rows (only qualities with price, energy and health), locations, a legendary fish's two pictures `Map_<Name>` / `<Name>_Location` (spaces → `_`), facts Fishing Level, Behavior, Difficulty, XP, description.

Files: `…/checklists/fishing/FishFilters.kt`, `…/checklists/fishing/FishingModel.kt`, `test/…/checklists/fishing/FishFiltersTest.kt`, `test/…/checklists/fishing/FishingModelTest.kt`.

## Out of scope

- Screens (ASV-217, 218). Old Android fish screens (D11: untouched).

## Acceptance criteria

- [ ] `FishFiltersTest`: ports every `FishingFeatureTests` filter case (time overlap edges such as 6–12 vs Afternoon, landmark locations such as "East Pier on The Beach" under Ocean, weather any/sunny/rainy).
- [ ] `FishingModelTest` (Robolectric, in-memory Room, real tables): 77 fish; Spring shows the count of `Fish.json` rows with `spring` (51, computed in the test); Rainy keeps `any` and `rainy` fish (74 = 68 + 6 over all seasons); the season follows a farm season change but not a return to the list; the saved entry is `fishing` with extras `timeOfDay`, `location`, `weather` and no season; catching Pufferfish writes `fish` / `(O)128`; `detail` for each of the 5 legendary fish names both pictures and each resolves through `SpriteResolver` (not the fallback).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Fish keys stay `Fish.json` ids in `fish`, not iOS `fishNames`. | ASV-008's recorded deviation; every migrated catch uses it, and `ItemStatus` (S2) already reads it. |

## Close-out

(Implementer fills.)
