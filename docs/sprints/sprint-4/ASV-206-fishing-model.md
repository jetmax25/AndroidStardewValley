# ASV-206: Port the Fishing filters and list model: season, location, weather, time of day

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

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

- [x] `FishFiltersTest`: ports every `FishingFeatureTests` filter case (time overlap edges such as 6–12 vs Afternoon, landmark locations such as "East Pier on The Beach" under Ocean, weather any/sunny/rainy).
- [x] `FishingModelTest` (Robolectric, in-memory Room, real tables): 77 fish; Spring shows the count of `Fish.json` rows with `spring` (51, computed in the test); Rainy keeps `any` and `rainy` fish (74 = 68 + 6 over all seasons); the season follows a farm season change but not a return to the list; the saved entry is `fishing` with extras `timeOfDay`, `location`, `weather` and no season; catching Pufferfish writes `fish` / `(O)128`; `detail` for each of the 5 legendary fish names both pictures and each resolves through `SpriteResolver` (not the fallback).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Fish keys stay `Fish.json` ids in `fish`, not iOS `fishNames`. | ASV-008's recorded deviation; every migrated catch uses it, and `ItemStatus` (S2) already reads it. |
| `…/` is `app/src/main/java/com/pickledgames/stardewvalleyguide/`, so the package is `checklists.fishing` (non-UI), beside `ui/checklists/fishing/` (routes, screens). | LANES.md lane F claims both `checklists/fishing/**` and `ui/checklists/fishing/**`; non-UI models live outside `ui/` as `villagers/` does. |
| The model is not farm-bound: `caught(farmId)`, `state(farmId)` and `toggle(farmId, fishId)` take the farm; the season enters as `farmSeason` at construction and through `followFarmSeason(season)`. | The ticket's signatures (`toggle(farm, fishId)`, `followFarmSeason(season)`); the screen owns which farm is current. |
| `detail(fishId)` names the legendary pictures (`FishPicture.asset`) and the stats rows as data; the screen resolves the art. A picture with no sprite is dropped by the screen (iOS: "a name with no asset is a blank"). | Keeps the model free of `Context`; the test proves all 10 names resolve through `SpriteResolver`. |
| In-game sort is a local `sortedInGameOrder` over `ItemGraph.gameOrder` (ascending number, unnumbered fish last, A–Z). | No shared Kotlin port of iOS `sortedInGameOrder(id:name:)` exists on master; adding one to `guidedata/` would be a file outside the Files line. |
| No custom sort or High/Low: Fishing's sort is the standard In-game / A–Z. | iOS `FishingListViewController` passes no `customSorts`; ASV-208 is not needed. |
| `FishingListState.emptyState` follows iOS `reloadRows`: the choices' own state when they leave nothing, `NoMatches` when the search alone does. The "clear search first" step stays the screen's (ASV-217); `clearFilters()` is the second step. | iOS `perform(_:)`: the search field is the screen's. |

## Close-out

- `FishFilters.kt`: `FishTimeOfDay`, `FishLocationFilter` (iOS keyword lists verbatim), `FishWeatherFilter`, with `fromRaw` (unknown stored value → default).
- `FishingModel.kt`: `Fish`, `FishFilterChoices`, `FishingListState`, `FishDetail` (+ `FishStatRow`, `FishPicture`) and `FishingModel` (season follow, menu `fishing` with Season/Location/Weather/Time of day, `PILL_SECTIONS`, `fish`, `emptyState`, `clearFilters`, `toggle`, `detail`).
- `FishFiltersTest` (18 cases) ports iOS `FishingDisplayOptionsTests`' filter cases: `testEachPresetCoversItsStatedHours`, `testHoursPastMidnightAreNight`, `testAnyTimeShowsEverything`, `testAlbacoreAndHalibutMatchThroughTheirSecondWindow`, `testTheGapBetweenTwoWindowsHidesThem`, `testOceanListsPierAndSaltwaterFish`, `testRiverListsLandmarkAndFreshwaterFish`, `testLakeListsFreshwaterCrabPotCatches`, `testOtherNoLongerHoldsWaterTypeFish`, `testEveryFishIsUnderAtLeastOneLocation`, `testAnyWeatherShowsEveryFish`, `testSunnyHidesOnlyTheRainFish`, `testRainyHidesOnlyTheSunFish`, `testTheRealListCountsMatchTheData`.
- `FishingModelTest` (33 cases, Robolectric, in-memory Room) ports the model cases of `FishingFeatureTests` (season follow ×3, toggle, detail windows), `FishingDisplayOptionsTests` (sort ×3, hide completed, current ×2, menu layout/defaults/count, weather icons, saved entry, saved afternoon, unknown stored value, empty states, clear filters, search) and `FishingContentTests` (every season, year-round fish, winter 61, default 77). Screen-only iOS cases (window layout, cells, pill widths) are ASV-217/218's.
- Not ported: the detail's toggle button title ("Mark Caught"), which is ASV-218's screen.
- Validate (local, JDK 21.0.2 aarch64): `testDebugUnitTest verifyRoborazziDebug` 956 tests, 0 failed; `assembleDebug lintDebug` and `performanceTest` successful (`SearchKeystrokePerformanceTest`, the known timing flake, passed on its one re-run); the four Python checks ok. The local JVM's C1 compiler crashes ("Field too big for insn") or miscompiles while OSR-compiling Compose's `Recomposer$runRecomposeAndApplyChanges$2` lambda once the suite grows, which showed as a `VillagerDetailScreenTest` Kent failure or a test-JVM abort; the green unit run used `JAVA_TOOL_OPTIONS=-XX:CompileCommand=exclude,androidx.compose.runtime.Recomposer$runRecomposeAndApplyChanges$2::*` (environment only, nothing committed). CI (Temurin 21, x86) is the reference run.
