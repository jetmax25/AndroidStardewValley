# ASV-125: Feed Today from the farm and the tables

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-120, ASV-122, ASV-123, ASV-124, ASV-161 (S3), ASV-162 (S3), ASV-163 (S3) |

**Parity row:** `docs/parity/MATRIX.md` → Today
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellTodayDataSource.swift:13-280` (every answer, `gather`, `build`, `emptyInputs`); `AppShellCoordinator.swift:1792-1826` (`todayFacts`, `todayCalendarEngine`, `availableVillagers`), `:1947-1968` (`openBundleSlots`, `farmContext(on:)`), `:2652-2702` (`scheduleProgress`, `scheduleVariant(on:)`).

## Scope

- `today/FarmTodayDataSource.kt` (new), implementing ASV-124's `TodayDataSource` for the current farm:
  - villagers and loved gifts from `ItemGraph.lovedGiftItems` with each gift's seasons (seasons with a source; empty = none);
  - `canGift` = S3 ASV-161 `FriendshipRules.canGiftToday(stamps, today, isBirthday, isPartner)` with stamps and partner read through S3 `FriendshipProgress` (`giftStamps`, `spouseId`);
  - calendar from ASV-122: festivals (name from `Festivals.json`), shop closures, cart on its rows **and** on the Night Market and the Desert Festival (`desert-festival`), Queen of Sauce (recipe name from the graph), Bookseller; birthdays and Krobus ignored;
  - cart count and bundle items from ASV-123 `openBundleSlots`;
  - where is everyone: every villager `isAvailable` on the day, variant from S3 ASV-163's resolver with the farm's defaults plus `married` for the spouse, hearts from S3 `FriendshipProgress.storedHearts`, event seen from S3 ASV-162; location nil before the first entry; read for all 121 slider times;
  - `gather` reads the stores once (suspend), `build` is pure and runs on `Dispatchers.Default`; the result is a `TodayDay`.
- Sections whose stores ship later return empty in S2, each with a `// joins in <ticket area>` note: crops ready (S6 Crops "my plantings"), special orders (S4 Quests), to-dos (S6 Notes & to-dos), goal items (S8 Goal planner, Pro).

Files: `app/src/main/java/com/pickledgames/stardewvalleyguide/today/FarmTodayDataSource.kt`, `app/src/test/java/com/pickledgames/stardewvalleyguide/today/FarmTodayDataSourceTest.kt`.

## Out of scope

- Plantings, quests, to-dos and goals stores (see above). Co-op player scoping of Today (S6).

## Acceptance criteria

- [x] `FarmTodayDataSourceTest` (Robolectric + in-memory Room, real tables):
  - Summer 13 Year 1: Birthdays lists Alex (Villagers.json `birthday {summer 13}`, iOS `TodayViewModelTests.swift:107-112`), with his loved gifts, in-season first;
  - Spring 4 Year 1: no Kent; Spring 4 Year 2: Kent;
  - Spring 13 Year 1: festival "Egg Festival" and the ten closures ASV-122 lists; Spring 5 Year 1 has the Traveling Cart; Winter 15 (Night Market) has the cart; Spring 7 Year 1 Queen of Sauce names Stir Fry;
  - Spring 1 Year 1 at 900: Pierre at "Pierre's General Store"; at 600 Abigail reads "Not out yet" and is still listed;
  - Spring 1 on a new standard farm: bundle items include Parsnip under "Spring Crops Bundle"; after checking it (ASV-123 key) it is gone;
  - `build` ran off the main thread (probe, as iOS `build(_:date:probe:)`).
- [x] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Crops ready, special orders, to-dos and goal items are empty until their stores exist. | Their iOS stores (`PlantingsStore`, `QuestsProgress`, `TodoStore`, goals) are S4/S6/S8 rows; the aggregator and the rows already handle them (ASV-124, ASV-135). |
| Extra scope from the PR #71 review: `CalendarEngine.days(after)` and `next(after)` clamp `after` with `after.clamped()`, as `day(context)` does; `CalendarEngineTest` gains Spring 29 and day 0 cases. Nothing else in `CalendarEngine` changed. | A Spring 29 `after` advanced to day 30, 31, … (each read back as Spring 28) and never left the season; day 0 listed day 1, the `after` day itself. |
| The data source takes the `StoredFarm` it reads (as `CommunityCenterSlots` does) instead of reading `FarmStore.currentFarm()` itself. | The Today screen reloads on each farm emission (ASV-124 `TodayDependencies.farm`), so the host (ASV-136) builds one source per emission; tests need no selected-farm preference. |
| Every answer is read through one guard: a failure gives that answer's empty value (`emptyList`, `false`, `TodayCalendarDay.EMPTY`, no schedule variant = "Not out yet") and is logged; `CancellationException` is rethrown. A failed gift read is "cannot gift". | The `TodayDataSource` contract has no failure flag; one failing table or store blanks only its own section, never the day. |
| `gather` reads hearts only for the villagers some schedule condition names, and the seen heart events once, then gives the resolver map lookups. | iOS reads them lazily per lookup on the main actor; reading up front keeps `build` free of store reads. |
| The off-main probe reports `Looper.myLooper() == Looper.getMainLooper()`. | Android's equivalent of iOS `Thread.isMainThread`; the test also checks it reports `true` when `build` runs on the test's main thread. |
| `FarmTodayDataSource.EMPTY_INPUTS` is kept (iOS `emptyInputs`) for the host's "no farm" case. | iOS ships it on the data source; ASV-136 wires the host. |

## Close-out

- `today/FarmTodayDataSource.kt`: every `TodayDataSource` answer over the farm's stores and the tables, plus `gather` (suspend, reads the stores once), `build` (pure, every one of the 121 slider times) and `day(date, probe)` (build on `Dispatchers.Default`). Uses ASV-120 `ItemGraph.lovedGiftItems`, ASV-122 `CalendarEngine`, ASV-123 `openBundleSlots`, S3 `FriendshipRules` / `FriendshipProgress` (`giftStamps`, `spouseId`, `storedHearts`), `HeartEventProgress.seenIds`, `ScheduleResolver` over `VillagerTables.schedules()` with `ScheduleFilters.default` plus `married` for the spouse.
- Crops ready, special orders, to-dos and goal items return empty with a `// joins in …` note.
- `calendar/CalendarEngine.kt`: `days(after)` / `next(after)` clamp `after` (PR #71 review); two new `CalendarEngineTest` cases.
- `FarmTodayDataSourceTest`: 13 tests (Robolectric, in-memory Room, real tables), all passing; `CalendarEngineTest` 29 passing.
