# ASV-403: Build Farm Settings: Date, Farm and Content Packs

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-400, ASV-401, ASV-402 (`FarmRoutes.kt`), ASV-408 (installed packs) |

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

- [x] `FarmSettingsModelTest` ports by name: `testSeasonAndDaySaveThroughTheService`, `testStepperRangesMatchTheRules`, `testOutOfRangeValuesCannotBeSaved`, `testNoChangeSavesNothing`, `testReloadPicksUpAnotherFarm`, `testAPackSwitchWritesTheFarmsSortedListAndClearsIt`, `testReloadShowsAnotherFarmsPacks`.
- [x] `FarmSettingsScreenTest` (`RoomTestDb`): `testTheScreenShowsOneSwitchPerPackShowingTheFarmsState` (with fixture packs included through ASV-408's test flag); with fixtures hidden the "Content Packs" plank is absent; Route → Joja, then Checklists → Community Center shows the Joja list; the hub's Farm Settings subtitle follows a rename.
- [x] `FarmSettingsModelTest.twoDayStepsOnTwoThreads_landTwoDaysLater` and `aPackSwitchRacingADayStep_keepsBoth` (two real threads on `Dispatchers.IO`, released together by a latch; `RoomTestDb`): each fails when the model writes from its held context (record how).
- [x] Goldens `farm_settings_light`, `farm_settings_dark`, `farm_settings_packs_light`.
- [x] Validate command green (locally `verifyRoborazziDebug lintDebug`, which runs the whole unit suite: BUILD SUCCESSFUL; CI runs the full command).
- [x] Every race test in this ticket runs its writers on two real threads: each `FarmStore` it races is built with `io = Dispatchers.IO` (or over a database the test opens itself), never with `io = RoomTestDb.io`, which is one thread (`RoomTestDb.kt` about lines 48–71): a store built on it queues the second write behind the first, hiding the race (sprint-6a LANES rule 2).

## Decisions taken by agents

| Decision | Why |
|---|---|
| The 1…99,999 year range lives in the settings model, not `FarmContext.clamped()`. | iOS clamps only `year ≥ 1` in `FarmContext.swift:101`; the cap is the stepper's range. |
| A write goes to the current farm read fresh when the tap lands (`store.currentFarm().first()`), and is skipped when the change leaves that fresh context as it is; otherwise `updateContext(farmId) { ctx -> change.applyTo(ctx) }`. | iOS `set` writes the current farm and guards `updated != context`; `FarmDao.updateContextAtomically` writes even an unchanged context, so the no-op check needs a read, and it is a fresh one, not the drawn context (rule 13). |
| Edits are a sealed `FarmSettingsChange` (one field each); steppers send steps (`DayStep`, `YearStep`, `PlayerCountStep`), applied to `ctx`. | The ticket's "a Day step is `ctx.day + 1` clamped": a step never carries the drawn value. |
| No `StardewToggleRow` added: `StardewSwitch` (title + switch on a card) is the toggle row. The menu row is a private `SettingsMenuRow` in the screen (title, value, `StardewTileMenu` drop-down); no design file edited. | The design system has the stepper (`StardewStepperCard`) and toggle row; no menu row exists, and a new design-system component would touch hotspot files other lanes own. The drop-down marks no chosen entry (alpha polish). |
| The model's read-then-write runs on an `io` dispatcher (default `Dispatchers.IO`) from start to end. | No main-thread hop between the fresh read and the write; under the Compose test rule a hop there held the write until the test gave up. |
| The model's state starts with its first collector (`SharingStarted.Lazily`). | The write tests count writes on a database the test opens itself (a query callback) without a live collector (A15's exception). |
| iOS `testWithFixturesShownThePackIsOfferedAndAboutListsItsAttribution`: its Farm Settings half is ported here (`testWithFixturesShownThePackIsOffered`); its About half belongs to the S7 More screen (sprint-6a README: "Pack attributions in More → About … S7 More"). | The test has two halves in two screens. |
| Players stepper: `FarmSettingsState.players` is 1 until ASV-406 reads the roster; `farmRows(players)` already hides it above one. The Co-op plank goes after `packsSection` in `FarmSettingsContent`. | Seam for ASV-406. |

## Close-out

- Model: `farm/FarmSettingsModel.kt`; screen and per-entry holder (A18): `ui/farm/FarmSettingsScreen.kt`; route: `ui/farm/FarmRoutes.kt` (`farmSettings` → `FarmSettingsScreen`).
- Race tests (`FarmSettingsModelTest.twoDayStepsOnTwoThreads_landTwoDaysLater`, `aPackSwitchRacingADayStep_keepsBoth`): own database, store `io` a two-thread pool, two pool threads released by a latch, a query callback holding each `SELECT * FROM Farm` read until both writers have read. With the model's write changed to `store.updateContext(farm.id, change.applyTo(farm.context))` (the context read before the write), both failed (`FarmSettingsModelTest.kt:209` and `:220`, `AssertionError`: the second write lost the first), and both pass as committed.
- `FarmSettingsScreenTest` (RoomTestDb, the shell): the pack switch, the Content Packs plank with and without fixtures, Route → Joja then Checklists → Community Center shows the Joja rows, the hub subtitle after a rename, a Day step.
- The two race tests run on a database the test opens itself (the criterion's other option), not `RoomTestDb`: its query callback gates the reads and counts writes; the store's `io` is a two-thread pool.
- New goldens: `farm_settings_light.png`, `farm_settings_dark.png`, `farm_settings_packs_light.png`.
