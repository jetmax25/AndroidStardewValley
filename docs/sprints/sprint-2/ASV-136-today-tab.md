# ASV-136: Put Today in the shell's Today tab

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-121, ASV-125, ASV-131, ASV-135 |

**Parity row:** `docs/parity/MATRIX.md` → Today
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:627-680` (`makeTodayScreen`: rows push on the Today tab; open villager, crops, fishing, item, festival, schedule, to-do; `loadDay` built off the main thread; slider defaults); `:661-700` (`forageCheckOff`).

## Scope

- **S2 shell edit 2 of 3:** `ui/shell/StardewShell.kt`: the Today tab root becomes `TodayScreen` (replacing the placeholder) bound to `TodayViewModel` with `FarmTodayDataSource` (ASV-125) as `loadDay`, `FarmStore.advanceDay` (ASV-121) as Next day, ASV-123 forage boxes; item rows open `item/{id}` (ASV-131) on the Today tab; villager rows open `villager/{name}` (ASV-131) and schedule rows `villager/{name}/schedule` (ASV-131 adds it as Coming soon "Schedule" on every tab; S3 fills it); Crops, Fishing, festival and to-do rows open the named Coming soon route ("Crops", "Fishing", "Calendar", "Notes & To-dos") until their sprints bind them.
- `ui/today/TodayRoute.kt`: the binding composable (view model factory from `ShellEnvironment`).
- Update the shell's Today goldens.

Files: `ui/shell/StardewShell.kt`, `ui/today/TodayRoute.kt`, `app/src/testDebug/.../ui/shell/{ShellActivityTest,ShellScreenshotTest}.kt`, goldens `shell_today_{light,dark}`.

## Out of scope

- The S3 villager/schedule bindings (S3 ASV-167 replaces the Coming soon routes). Co-op player switcher on Today (S6).

## Acceptance criteria

- [x] `ShellActivityTest`: launching on a Summer 13 Year 1 farm shows "Alex" under "Birthdays today"; tapping "Next day" shows "Summer 14, Year 1 · Sunday" and stores Summer 14 in the farm; a daily domain registered in the test is cleared; tapping a loved gift opens its item detail on the Today tab and back returns to Today.
- [x] Goldens `shell_today_{light,dark}` re-recorded; the other `shell_*` goldens unchanged.
- [x] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| 1. `loadDay` is `loadTodayDay(store, guideData, date)`: it reads `FarmStore.currentFarm().first()` inside the load and builds a `FarmTodayDataSource` for that farm; no farm gives an empty day (`FarmTodayDataSource.EMPTY_INPUTS`). | Binding review note 1: never races the view model's own farm collector; one data source per load, none per farm emission. iOS `loadTodayDay(on:)`. |
| 2. Next day is `withContext(NonCancellable) { store.advanceDay(id) }`. `TodayRouteTest` cancels the caller from the store's clock (between clearing the dailies and writing the date) and checks both landed; a control test shows the same cancellation stops a bare `advanceDay` half-way. | Binding note 2: the dailies are never cleared without the date written. |
| 3. Real `TodayDependencies` in `ui/today/TodayRoute.kt` (`todayDependencies`). `TodaySprite` is `todayItemSprite(graph)`: an item id maps to its `Items.json` `spriteKey` (null, the blank frame, when it has none or the graph is not read yet), a row with no id to its name; `SpriteResolver` resolves either, as iOS `ItemSpriteLookup.sprite(id:name:)`. The graph is read once with `produceState`. To-do and goal boxes write nothing until S6 / S8 add their stores. | Binding note 3; 1:1 with iOS. |
| 4. `StardewShell` gets a `todayRoot` slot (default `TodayRoute(navigator)`); the Today tab root draws it instead of the placeholder. `farmName` now feeds only Farm Settings. | Binding note 4 (S2 shell edit 2 of 3). The slot lets the shell golden draw a settled state. |
| 5. Villager rows open `ShellNavigator.openVillager(Today, name)`, schedule rows `openVillagerSchedule(Today, name)`; nothing added to `sharedTabDestinations`. The `sharedTabDestinations` KDoc's "Navigation keeps only the first destination" is corrected: in Navigation 2.10.2 the **last** registration of a route wins. Crops, Fishing, a festival and a to-do open the named Coming soon "Crops", "Fishing", "Calendar", "Notes & To-dos" (`TodayRouteStrings`). | Binding note 5; S3's `villagerDestinations` owns the villager routes. |
| 6. `ShellActivity.onCreate` calls `StardewBackdropBlur.prewarm` with the window's size (`WindowManager.currentWindowMetrics` on API 30+, display metrics on 29) and the system dark mode, inside `runCatching`, through a test seam `backdropPrewarm`. The window size, not the area above the tab strip, is used, as `prewarm`'s KDoc asks; a half-pixel sigma step off only means the first backdrop is made when drawn. | Binding note 6. `ShellActivityTest`'s seam throws after recording, so every test also proves a failing prewarm is harmless. |
| 7. `FarmTodayDataSource`: a failed hearts read gives `hearts = { null }`, a failed events-seen read `eventSeen = { false }`; only a failed schedules table drops the resolver. A failed item graph blanks only the Queen of Sauce recipe (`TodayQueenOfSauce(null, …)`); festivals and closures stay. Tests: `failedHeartsAndEventsSeenReadsStillResolveTheSchedules`, `aFailedItemGraphBlanksOnlyTheQueenOfSauceRecipe`. | Binding note 7. |
| 8. Forage boxes are batched: `TodayDependencies.forageCheckOffs(farm, ids)` (new, defaulting to `forageCheckOff` per id) is what the view model's in-season load calls; the host reads `CommunityCenterSlots.standardRecords` once per reload and picks with the new `CommunityCenterSlots.forageRecordIn` (the rule `forageRecord` now also uses). Touches `TodayViewModel.kt` and `CommunityCenterSlots.kt` minimally. | Binding note 8: cheap; one rule for the pick. |
| 9. `ShellActivityTest` drives the real view model: Alex under Birthdays, Next day (date row, stored Summer 14, daily domain cleared), a loved gift → item detail and back, a birthday row → `Villagers, Alex`, a "Where is everyone" row → `Schedule, Pierre`, a bundle item row → item detail, Crops → Coming soon, each on the Today tab and back to Today. The shell's Today goldens draw `TodayContent` + `TodaySections` from the real view model's settled state (in-memory Sunny farm, Summer 13 Year 1, real dependencies). | Binding note 9: live view models can stall Robolectric screenshot classes. |
| 10. `TodayRouteTest.everyVillagerNameResolvesToAFaceSprite`: every `Villagers.json` name, through `todayItemSprite`, resolves to an exported drawable (`SpriteResolver.find != null`). | Binding note 10. |
| 11. The slider's time lives in its own preferences file `today` (`TODAY_PREFERENCES`, persisted). | iOS keeps it in the app's defaults; a dedicated file keeps it out of the old app's `StardewApp.PREFS`. |
| 12. The view model lives in the Today root's back stack entry and outlives an activity re-creation; its `open` callbacks read the navigator from a `TodayNavigatorHolder` view model in the same entry, updated on every composition, so they never call a dead `NavController`. | A rotation would otherwise leave Today's rows navigating a destroyed controller. |

## Close-out

- `ui/today/TodayRoute.kt` (new): `TodayRoute`, `todayDependencies`, `loadTodayDay`, `todayItemSprite`/`rememberTodaySprite`, `todayPreferences`, `TodayRouteStrings`.
- `ui/shell/StardewShell.kt`: Today root is `todayRoot` (default `TodayRoute`); "last registration wins" KDoc fix. `ShellActivity.kt` (debug): backdrop prewarm under `runCatching`.
- `today/FarmTodayDataSource.kt`: degraded hearts / events-seen / item-graph reads. `today/TodayViewModel.kt`: `forageCheckOffs` batch. `farm/CommunityCenterSlots.kt`: `forageRecordIn`.
- Tests: `ShellActivityTest` (+4), `TodayRouteTest` (new, 7), `FarmTodayDataSourceTest` (+2). Goldens `shell_today_{light,dark}` re-recorded; `recordRoborazziDebug` on `ShellScreenshotTest` changed no other `shell_*` file.
- Validate command green locally (`BUILD SUCCESSFUL in 1m 53s`; all four checkers ok, `v4 id map and seed databases up to date`). A first run died on a HotSpot C2 compiler SIGSEGV (`Node::uncast`) in the test JVM, not in app code; the rerun passed.
- CI green on PR #91 (`build` pass, 4m37s, run 46379186312).
