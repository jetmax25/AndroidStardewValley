# ASV-624: Write the widget snapshot and refresh it with the farm and Pro

| Status | Layer | Depends on |
|--------|-------|------------|
| done (#399) | logic | ASV-620 (receiver stubs), ASV-622 (`day/FarmDayHook`, `FarmDayFollow`), ASV-600 (Pro entitlement `StateFlow<Boolean>`) |

**Parity row:** `docs/parity/MATRIX.md` → Widgets (Glance)
**iOS reference (at `034ccf35`):** `Packages/WidgetSupport/Sources/WidgetSupport/{WidgetSnapshot,WidgetSnapshotStore,WidgetTimelineLogic}.swift`, `Sources/WidgetSnapshotWriter/WidgetSnapshotWriter.swift`, `Packages/AppShell/Sources/AppShell/AppShellWidgets.swift` (whole), `AppShellRoute.swift:24-37` (URL → route); tests `Packages/WidgetSupport/Tests/WidgetSupportTests/WidgetSupportTests.swift`, `Packages/AppShell/Tests/AppShellTests/WidgetSnapshotWiringTests.swift`.

Paths: `…/` = `app/src/main/java/com/pickledgames/stardewvalleyguide/`; `test/…/` = `app/src/test/java/com/pickledgames/stardewvalleyguide/`.

## Scope

All in `…/widgets/`:
- `WidgetSnapshot`: `schemaVersion` (1), `dateLabel` ("Spring 4, Year 2"), `absoluteDay` (optional), `birthdays [name, lovedGift?]`, `locator {time, timeLabel, villagers [name, location]}`, `perfectionPercent?`, `isPro`. Same JSON keys as iOS (Moshi, already a dependency).
- `WidgetSnapshotStore(file)`: `noBackupFilesDir/widget-snapshot.json`; atomic replace (`AtomicFile`); `read` gives null for no file, bad JSON or another schema version. A process-wide `StateFlow` of the last written snapshot, which ASV-625's widgets collect.
- `WidgetKind` (`BIRTHDAYS` free; `LOCATOR`, `PERFECTION` Pro), `WidgetEntryContent` (NeedsApp, ProPlaceholder, Birthdays, Locator, Perfection) and `WidgetTimelineLogic.entry(kind, snapshot)`: null → NeedsApp; Birthdays never reads Pro; the Pro two → placeholder unless `isPro`.
- `WidgetDeepLink`: scheme `stardewguide`; hosts `paywall`, `today`, `perfection`. Placeholder → paywall; Perfection (and its NeedsApp) → perfection; everything else → today. `parse(uri)`: other scheme → null; unknown host → today; case-insensitive.
- `WidgetSnapshotWriter.make(input)` (pure): villagers kept by `FriendshipRules.isAvailable`; birthdays = `isBirthday` on the day, name order, with loved gift; locator = the **4** available villagers that have a location row, most stored hearts first (null = 0), ties by name.
- `WidgetRefresher`: a vanilla `GuideData(AssetGuideDataSource(assets))` (no content packs applied), the current farm, the viewed player; `loadTodayDay` for the farm's day, snapshot at the `today.sliderTime` value (`todayPreferences`, `TodayViewModel.SLIDER_TIME_KEY`, default 900, `TodayAggregator.gameTime`); loved gift = in season first (the birthday row's first gift, else the villager's); hearts `FriendshipProgress.readOnly(…).storedHearts`; percent = `PerfectionCalculator(store, guideData, PerfectionData.load(guideData), playerId).summary(farm).first().overallTrackedWholePercent`; time label `TodayViewModel.timeText`; `isPro` from ASV-600. Off the main thread; writes the file, then `updateAll` for the three widgets. A failure is logged, never thrown. Writes no farm or progress data.
- Refresh triggers: subscribe in `day/FarmDayFollow.kt` to every hook reason, only when at least one of the three widgets is placed (`GlanceAppWidgetManager.getGlanceIds`); each receiver's `onUpdate` (a widget added) refreshes too (`WIDGET_ADDED`, with `goAsync`, off the main thread).

**Files:** new `…/widgets/{WidgetSnapshot,WidgetSnapshotStore,WidgetTimelineLogic,WidgetDeepLink,WidgetSnapshotWriter,WidgetRefresher}.kt`; edited `…/widgets/WidgetReceivers.kt`, `…/day/FarmDayFollow.kt`; tests `test/…/widgets/{WidgetSnapshotStoreTest,WidgetSnapshotWriterTest,WidgetTimelineLogicTest,WidgetRefreshTest}.kt`. About 750 lines.

## Out of scope

- The widgets' looks and tap handling (ASV-625). Perfection milestones and review prompt (the pass iOS shares them with). Siri (`absoluteDay`'s reader, D5). Content packs in widgets (iOS keeps them vanilla).

## Acceptance criteria

- [x] `WidgetSnapshotStoreTest`: `theSnapshotRoundTripsThroughJson`, `theStoreWritesAndReadsTheDeclaredFile` (`widget-snapshot.json`; iOS's app-group id assertion not applicable), `anotherSchemaVersionReadsAsNoSnapshot`, `aFileWithoutTheAbsoluteDayStillReads`.
- [x] `WidgetSnapshotWriterTest` ports: `spring4Year2HasKentsBirthdayWithHisLovedGift` (day 115), `spring4Year1HasNoKentBirthday`, `theFarmDayNotTheRealDateDecides`, `leoNeedsGingerIsland`, `theLocatorShowsTheFourAvailableVillagersWithTheMostHeartsTiesByName` (Emily, Abigail, Haley, Sam), `aFreshFarmShowsTheFirstFourAvailableVillagersAlphabetically`, `theLocatorCarriesTheSliderTimeAndTodaysPlaces`, `proAndPerfectionAreCarried`.
- [x] `WidgetTimelineLogicTest` ports the six `WidgetTimelineLogicTests` cases and `stardewguideUrlsMapToRoutes` (parse).
- [x] `WidgetRefreshTest` (Room, `RoomTestDb`) ports: each hook reason rewrites once; a Pro change rewrites `isPro` both ways; Kent Year 2 not Year 1 via a day advance; the locator uses the slider time and hearts and equals Today's rows; fresh farm → first four alphabetically at 9:00 AM; the percent equals the Perfection screen's source; no progress written; work off the main thread. iOS `testWithoutAnAppGroupContainerNothingIsWritten` becomes "no widget placed: nothing read or written". Fails if a farm or Pro change does not reach the snapshot.
- [x] Not ported, recorded: the two background-task cases (no UIKit background task), `testIncomingURLsSplitIntoRoutesAndSaveFiles` (saves arrive by the file picker, D5), `testAnUnanchoredRepeatReadsDueOncePerPeriod` (already `FarmTodayDataSource.isUnanchoredDue`'s tests), localization cases (D9).
- [x] Validate command green (`.claude/sprint-config.json`): CI run 51459816350 passed on `9c071992`, the head merged as #399 (ticked at the sprint close).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Keep iOS's snapshot file although Android widgets could read Room. | One writer and pure, ported logic; drawing a widget never parses the tables (BACKLOG 16.2.5). |
| File under `noBackupFilesDir`. | Derived data; a restored device rebuilds it. |
| Skip the refresh when no widget is placed. | Saves the table and Perfection work; `onUpdate` fills a new widget. |
| **Overrides Scope (orchestrator ruling):** the snapshot stores facts, not only rendered text, and a widget renders at display time. Beside iOS's keys it stores `season`, `day`, `year` (the game time is already `locator.time`), `villagerId`, `lovedGiftId` and `locationId`. `WidgetText.render` is the one pure render function; `WidgetTimelineLogic.entry` applies it. | Sprint 9's translation (ASV-668) relies on it. Game content names stay English (D9), so they are stored as they are. |
| "Is a widget placed" asks `AppWidgetManager.getAppWidgetIds` for the three receivers, not `GlanceAppWidgetManager.getGlanceIds`. | Glance records a new widget in the background, so it could answer "none" for the widget just added. |
| A receiver's `onUpdate` sends itself an explicit broadcast and refreshes inside that one's `goAsync`, calling the refresher directly, never the hook. It holds the broadcast at most 8 s; the refresh then carries on. | Glance's `onUpdate` takes the only `goAsync` (a second call returns null, and taking it first would crash Glance). A process started for a receiver has no hook subscribers. |
| `WidgetRefresher` builds its own `CoopPlayers`, never the activity's. | It lives as long as the process; the activity's holds `lifecycleScope` (DECISIONS A22). |
| Villagers, gifts and schedules are read before Today's source; if they cannot be read, the last snapshot stays. | Today's source turns a failed read into an empty section, which would overwrite a good snapshot with an empty one. |
| A failed Perfection read writes `perfectionPercent` null; no farm writes nothing. | The rest of the snapshot is still right. |
| The day is read through `FarmTodayDataSource.gather` and `build` (what `loadTodayDay` does). | The gathered schedule variants give each place's `locationId`. |
| Outside the Files line: `test/…/testing/RoomTestDb.kt` lists `WidgetRefresher.lock` in `processLocks`. | Orchestrator instruction: a new process-wide lock is checked at teardown. |

**Note for ASV-668 (translation):** the rendered `dateLabel`, `locator.timeLabel` and "Not out yet" (`locator.villagers[].location`) are still stored beside the facts (`WidgetSnapshot.kt`), for iOS key parity. A widget never shows the stored words: `WidgetTimelineLogic.entry` draws `WidgetText.render`'s, made from the facts. Translate `render`, not the stored strings.

## Close-out

Local (targeted, after merging `origin/master` with ASV-622):

- `testDebugUnitTest` for `widgets`, `day`, `reminders`, `today`, `ui.today`, `ui.shell.ShellActivityTest`, `ShellFarmDayTest`, `RoomTestDbTest`, `ProcessLockCoverageTest`, `NewAppSurfacesGateTest`: BUILD SUCCESSFUL.
- `assembleDebug lintDebug`: BUILD SUCCESSFUL. The four Python checks pass.
- The full validate command was not run locally (the Mac is shared and overloaded); CI runs it on the PR.

Tests added: `WidgetSnapshotStoreTest` (5), `WidgetSnapshotWriterTest` (9), `WidgetTimelineLogicTest` (8), `WidgetRefreshTest` (18, including the three receivers with no activity started).

Proven to fail by breaking the code once, then restored:

| Broken | Failed |
|---|---|
| Schema version check removed | `anotherSchemaVersionReadsAsNoSnapshot` |
| Availability filter removed | `spring4Year1HasNoKentBirthday`, `leoNeedsGingerIsland`, `theFarmsDayDecidesTheBirthdaysKentInYear2NotYear1` |
| Hearts sorted ascending | `theLocatorShowsTheFourAvailableVillagersWithTheMostHeartsTiesByName` |
| Pro check removed | `proWidgetsShowThePlaceholderWithoutPro` |
| Unknown host no longer Today | `stardewguideUrlsMapToRoutes` |
| `onUpdate` sends no refresh | `eachReceiversUpdateRefreshesTheSnapshotWithNoActivity`, `aWidgetAddedReadsTheAppsOwnStore` |
| Placed check removed | `withNoWidgetPlacedNothingIsReadOrWritten` |
| Percent not computed | `thePerfectionFigureIsTheScreens` |
| Slider time ignored | `theLocatorUsesTodaysSliderTimeAndTheMostHeartsAndEqualsTodaysRows` |
| Tables not read first | `aFailedReadKeepsTheLastSnapshotAndDoesNotThrow` |
| `FarmDayFollow` not subscribing the widgets | `aFarmChangeAndAProChangeReachTheSnapshot` |
| Refresh left on the caller's thread | `aRefreshWritesNoProgressAndRunsOffTheMainThread` |
| Process lock removed | `anOlderReadNeverLandsAfterANewerOne` |
| Host read instead of the viewed player | `theViewedPlayersRowsAreReadNotTheHosts` |
| First farm read instead of the current one | `theCurrentFarmIsReadNotTheFirst` |
| First listed gift, season ignored | `aLovedGiftInSeasonComesFirst` |
| Birthdays not sorted by name | `birthdaysAreInNameOrder` |
| `pending?.finish()` removed | `theReceiverHoldsItsBroadcastUntilTheRefreshEnds` (and `eachReceiversUpdateRefreshesTheSnapshotWithNoActivity`) |

Not ported: the two background-task cases, `testIncomingURLsSplitIntoRoutesAndSaveFiles`, `testAnUnanchoredRepeatReadsDueOncePerPeriod` and the localization cases (reasons in the criterion above).

Left: placed widgets were not seen on a device; ASV-625 draws them and the exit demo shows them.
