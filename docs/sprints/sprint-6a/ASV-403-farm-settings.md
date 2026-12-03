# ASV-403: Build Farm Settings: Date, Farm and Content Packs

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-400, ASV-401, ASV-402 (`FarmRoutes.kt`), ASV-408 (installed packs) |

**Parity row:** `docs/parity/MATRIX.md` → Farms list, farm settings (date, type, route, remixed, island, players, packs); Content packs toggle
**iOS reference (at `034ccf35`):** `Packages/FarmCreationFeature/Sources/FarmCreationFeature/FarmSettingsViewModel.swift:14-16` (day 1…28, year 1…99,999, players 1…8), `:47-50` (`farmRows`: the Players stepper only while the roster has at most one player), `:52-61` (`isPackOn`, `setPack`: the farm's list deduplicated and sorted), `:63-69` (`set`: saves at once, a no-op change saves nothing), `:74-79` (`reload` on appear); `FarmSettingsView.swift:15` ("Content Packs"), `:51-60` (plank "Date": "Day N" stepper, "Season" menu, "Year N" stepper), `:63-69, 110-133` (plank "Farm": "Farm Type" and "Route" menus — "Community Center" / "Joja" —, "Remixed Bundles", "Ginger Island Unlocked", "Players N"), `:72-87` (one switch per installed pack, only when there are packs); `AppShellCoordinator.swift:2012-2018` (title "Farm Settings", no backdrop), `:243-251` (the hub row's subtitle is the current farm's display name); tests `FarmCreationFeatureTests.swift`.

## Scope

- New `…/farm/FarmSettingsModel.kt`: reads the current farm's `FarmContext` (keyed on the farm id, LANES rule 3: a write's own context change does not rebuild the model); `set(change)` and `setPack(id, on)` write through ASV-401's atomic `FarmStore.updateContext(farmId) { ctx -> … }` with `launchEdit` (A13): each applies **its one field** to the fresh `ctx` the lambda is handed (a Day step is `ctx.day + 1` clamped, a pack switch edits `ctx.enabledPacks`, sorted and deduplicated), never to the context the screen drew, so two quick taps, or a tap racing the co-op player count (ASV-405), keep every value (review of #204, finding 3); clamps to the iOS ranges; a no-op change writes nothing; `farmRows` hides Players when `players > 1` (until ASV-406 the roster is the host alone: always shown). Installed packs come from ASV-408's `GuideData.installedPacks()` (fixtures hidden).
- New `…/ui/farm/FarmSettingsScreen.kt`: bar "Farm Settings" + farm line; planks "Date", "Farm", "Content Packs" (absent with no visible pack) as above, built from the design system's stepper, menu-row and toggle-row components (`StardewToggleRow` lands here if still missing: record it). The route change takes effect on the Community Center screen (ASV-264's Joja branch reads the route).
- `…/ui/farm/FarmRoutes.kt`: `farmSettings` renders it (after ASV-402).

## Out of scope

- The Co-op plank (ASV-406). Applying packs to the tables (ASV-409). Next day (Today's).

**Files:** `…/ui/farm/FarmRoutes.kt`, new `…/ui/farm/FarmSettingsScreen.kt`, new `…/farm/FarmSettingsModel.kt`; tests new `test/…/farm/FarmSettingsModelTest.kt`, `test/…/ui/farm/{FarmSettingsScreenTest,FarmSettingsScreenshotTest}.kt`; goldens `farm_settings_{light,dark}`, `farm_settings_packs_light`. About 450 lines.

## Acceptance criteria

- [ ] `FarmSettingsModelTest` ports by name: `testSeasonAndDaySaveThroughTheService`, `testStepperRangesMatchTheRules`, `testOutOfRangeValuesCannotBeSaved`, `testNoChangeSavesNothing`, `testReloadPicksUpAnotherFarm`, `testAPackSwitchWritesTheFarmsSortedListAndClearsIt`, `testReloadShowsAnotherFarmsPacks`.
- [ ] `FarmSettingsScreenTest` (`RoomTestDb`): `testTheScreenShowsOneSwitchPerPackShowingTheFarmsState` (with fixture packs included through ASV-408's test flag); with fixtures hidden the "Content Packs" plank is absent; Route → Joja, then Checklists → Community Center shows the Joja list; the hub's Farm Settings subtitle follows a rename.
- [ ] `FarmSettingsModelTest.twoDayStepsOnTwoThreads_landTwoDaysLater` and `aPackSwitchRacingADayStep_keepsBoth` (two real threads on `Dispatchers.IO`, released together by a latch; `RoomTestDb`): each fails when the model writes from its held context (record how).
- [ ] Goldens `farm_settings_light`, `farm_settings_dark`, `farm_settings_packs_light`.
- [ ] Validate command green.
- [ ] Every race test in this ticket runs its writers on two real threads: each `FarmStore` it races is built with `io = Dispatchers.IO` (or over a database the test opens itself), never with `io = RoomTestDb.io`, which is one thread (`RoomTestDb.kt` about lines 48–71): a store built on it queues the second write behind the first, hiding the race (sprint-6a LANES rule 2).

## Decisions taken by agents

| Decision | Why |
|---|---|
| The 1…99,999 year range lives in the settings model, not `FarmContext.clamped()`. | iOS clamps only `year ≥ 1` in `FarmContext.swift:101`; the cap is the stepper's range. |

## Close-out

(Implementer fills.)
