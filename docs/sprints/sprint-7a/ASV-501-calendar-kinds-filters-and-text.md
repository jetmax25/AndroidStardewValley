# ASV-501: Add the Calendar's to-do kind, kind filters and words to the engine (BACKLOG 5.8)

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | none |

**Parity row:** `docs/parity/MATRIX.md` → Calendar + festivals
**iOS reference (at `034ccf35`):** `Packages/CalendarFeature/Sources/CalendarFeature/CalendarEntry.swift:8-28` (`CalendarEntryKind` gains `todo`, last; `engineKinds`; `CalendarTodo(id, title)`); `CalendarFilters.swift:11-54` (one hidden set; extras key `filter.<kind.rawValue>`, value `"off"`, a shown kind has no key, `init(extras:)`, `encoded(into:)` keeps every other key, `apply(to:)`); `CalendarEngine.swift:54-75` (`month` / `day` / `day(for:)` / `days(after:)` take `filters`, default all on; `next(kind:)` takes none); `CalendarSchedule.swift:10-33` (today / upcoming / next over the engine and a farm: no caller in the iOS app, ported as engine tests only); `CalendarText.swift:8-89` (season and weekday names, `shortWeekday` = first three letters, `date`, `month` "Spring · Year 1", `kindTitle` incl. "To-dos", `kindNoun`, the Show / Hide choice titles). Tests: `CalendarFiltersTests.swift:7` `testEveryKindIsOnByDefault`, `:18` `testADisabledFilterRemovesThatKindFromMonth`, `:34` `testEachKindCanBeFilteredAlone`, `:48` `testTheFilterSetRoundTripsThroughItsExtrasEncoding`, `:71` `testKindRawValuesArePinned`, `:79` `testTheTodoToggleIsTheNewKeyFilterTodoAndTheShippedKeysAreUnchanged`; `CalendarScheduleTests.swift:12` `testUpcomingFollowsADayAdvance`, `:29` `testUpcomingCrossesIntoTheNextYearAfterAdvancing`, `:37` `testNextFestivalFromWinter28ThroughTheFarm`, `:46` `testFiltersApplyToTodayAndUpcomingButNotNext`; `CalendarRealDataTests.swift:16` `testTheTablesLoaded` (the one case of that file sprint 3 left out).

## Scope

- `…/calendar/CalendarEntry.kt` (edit; `enum class CalendarEntryKind` at :14-23 and its KDoc at :8-13, which today says the to-do kind is not here): add `TODO("todo")` last, `ENGINE_KINDS` (every kind but `TODO`), `data class CalendarTodo(id, title)`; rewrite the KDoc to iOS's (`CalendarEntry.swift:8-10`: the model adds to-dos, the engine never makes one). The entry case `CalendarEntry.Todo` is ASV-505's (it needs a branch in `today/FarmTodayDataSource.kt`, which ASV-534 edits this sprint).
- `…/calendar/CalendarFilters.kt` (new): `data class CalendarFilters(hidden: Set<CalendarEntryKind>)`, `KEY_PREFIX = "filter."`, `OFF_VALUE = "off"`, `fromExtras(extras)` (any value but `"off"` reads as on; other keys ignored), `key(kind)`, `isEnabled`, `withEnabled`, `extras`, `encodedInto(extras)` (a hidden kind's key set to `"off"`, a shown kind's key removed, every other key kept), `apply(day)`. Persisted under the `calendar` list's `ListDisplayOptions.extras` (LANES rule 10: iOS bytes).
- `…/calendar/CalendarEngine.kt` (edit; `month` :88, `day(season, day, year)` :92, `day(context)` :95, `days(after, count)` :104): each takes `filters: CalendarFilters = CalendarFilters()` and applies it last, as iOS `:54-75`; `next(kind, after)` (:119) takes none and returns the day with all its entries (iOS `testFiltersApplyToTodayAndUpcomingButNotNext`). Callers that pass nothing (`today/FarmTodayDataSource.kt`) are unchanged.
- `…/calendar/CalendarText.kt` (new): iOS `CalendarText` (`:8-89`) word for word: `season`, `weekday`, `shortWeekday`, `date`, `month`, `kindTitle` / `kindNoun` per kind, the Show / Hide choice titles.
- `…/guidedata/Rows.kt` (edit; `FestivalRow.endTime` KDoc at :239-240), **BACKLOG 5.8**: the KDoc says an `endTime` earlier than `startTime` (and not `"00:00"`) ends the next day, so a caller never compares the two as same-day times (iOS `FestivalText.swift:76-80`, ported in ASV-502). KDoc only.

## Out of scope

- Reading to-dos (`notes/TodoStore.kt`) and the Calendar model (ASV-504, ASV-505). Any screen. `CalendarSchedule` as a class (iOS has no app caller; its four tests run against the engine here).

**Files:** new `…/calendar/{CalendarFilters,CalendarText}.kt`; edit `…/calendar/{CalendarEntry,CalendarEngine}.kt`, `…/guidedata/Rows.kt`; tests new `test/…/calendar/{CalendarFiltersTest,CalendarTextTest}.kt`, edit `test/…/calendar/CalendarEngineTest.kt`. About 300 lines.

## Acceptance criteria

- [x] `CalendarFiltersTest`: `everyKindIsOnByDefault`, `aDisabledFilterRemovesThatKindFromMonth`, `eachKindCanBeFilteredAlone`, `theFilterSetRoundTripsThroughItsExtrasEncoding`, `kindRawValuesArePinned` (the nine raws in iOS order, `todo` last), `theTodoToggleIsTheNewKeyFilterTodoAndTheShippedKeysAreUnchanged` (`filter.todo`; the eight shipped keys byte for byte).
- [x] `CalendarEngineTest` (its fixture engine): `upcomingFollowsADayAdvance`, `upcomingCrossesIntoTheNextYearAfterAdvancing`, `nextFestivalFromWinter28ThroughTheFarm` (each advancing a `FarmContext` with `advancedOneDay()` and reading `days(after, count)` / `next`, as iOS's fake farm advances), `filtersApplyToTodayAndUpcomingButNotNext`; over the real tables: `theTablesLoaded` (villagers, festivals and recurring events non-empty; Queen of Sauce rules present).
- [x] `CalendarTextTest.theWordsAreIos`: `date` of Spring 4 Year 1 is the string iOS `CalendarText.date` builds for it (weekday Thursday), `month` = "Spring · Year 1", `shortWeekday(MONDAY)` = "Mon", `kindTitle(TODO)` = "To-dos", every kind has a title and a noun as `CalendarText.swift:47-89` lists them.
- [x] Every existing `CalendarEngineTest` and `today/` test stays green (`./gradlew testDebugUnitTest`): the engine's default shows every kind.
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 380 iOS lines: `CalendarFilters.swift` 54, `CalendarEntry.swift:8-28` 21, `CalendarEngine.swift:54-75` 22, `CalendarSchedule.swift` 33, `CalendarText.swift` 89, `CalendarFiltersTests.swift` 93, `CalendarScheduleTests.swift` 58, `CalendarRealDataTests.swift:16-22` 7. | Budget (PROCESS). |
| `CalendarSchedule` is not ported as a class; its four tests are ported by name against `CalendarEngine`. | iOS has no app caller of `CalendarSchedule` (no use in `Packages/AppShell/Sources`); the screen's model (ASV-504) reads the engine. |
| `CalendarTextTest.theWordsAreIos` is added though iOS has no test of its own for `CalendarText`. | iOS asserts the words through its model tests; pinning them here lets ASV-504 and ASV-505 rely on them. |
| The to-do kind lands here; the `CalendarEntry.Todo` case lands in ASV-505. | The filters and their pinned keys need the kind only; the case makes `today/FarmTodayDataSource.kt`'s `when (entry)` (:198-211) non-exhaustive, and ASV-534 edits that file this sprint, so the edit waits in ASV-505, which ASV-534 orders after. |
| BACKLOG 5.8 lands here. | This ticket owns the Calendar's data files; the wrap rule is what ASV-502's `FestivalText.hours` reads. |
| `CalendarFeatureLocalizationTests.swift:38` `testItsCatalogHoldsTheKeysItsCodeAsksFor`: not ported. | Localization is D9 / S9. |
| (Implementer) `CalendarText.kindKey` is ported too, though Scope does not name it. | It sits inside the cited `CalendarText.swift:8-89` (the filter sheet's stable section key, never localized); ASV-504's filter sheet reads it. Pinned in `theWordsAreIos`. |
| (Implementer) `filtersApplyToTodayAndUpcomingButNotNext` adds one check iOS's case lacks: `day(context, filters)` on Spring 13 drops the festival, `day(context)` keeps it. | iOS `CalendarSchedule.today` is `engine.day(for:filters:)`; with no `CalendarSchedule` class here, the "today" half of the case's name needs its own assertion over the engine. |
| (Implementer) `CalendarEngineTest.Fixtures` goes from `private` to `internal`. | `CalendarFiltersTest` reads the same fixture engine, as iOS's `CalendarFiltersTests` reads `Fixtures.engine()`; no copy of the fixture rows. |

## Close-out

- **Done.** `TODO` kind (last), `ENGINE_KINDS`, `CalendarTodo`; `CalendarFilters` (iOS bytes: `filter.<raw>` = `off`, a shown kind has no key, other keys kept); the engine's `month` / `day` / `day(context)` / `days(after, count)` take `filters` (default all on) and apply it last, `next` takes none; `CalendarText` word for word (incl. `kindKey`); `FestivalRow.endTime` KDoc (BACKLOG 5.8). Callers that pass no filters (`today/FarmTodayDataSource.kt`) are unchanged and their tests green.
- **Evidence.** Targeted run (`testDebugUnitTest --tests '*calendar.*' --tests '*today.*'`): `CalendarFiltersTest` 6/6, `CalendarEngineTest` 35/35 (30 before + 5 new), `CalendarTextTest` 1/1, `FarmTodayDataSourceTest` 27, `TodayViewModelTest` 41, `TodayAggregatorTest` 17 and the `ui.today` classes, 0 failures. Validate command in two runs on this tree: `assembleDebug lintDebug performanceTest` green (lint: no error outside the baseline; 5 performance classes, 0 failures) and `testDebugUnitTest verifyRoborazziDebug` green (360 classes, 3519 tests, 0 failed); the four Python checks print ok.
- **Mutations** (each run against the `calendar.*` tests, each killed): `day(context)` without `filters.apply`; `days` without filters; `month` without filters; `encodedInto` starting from an empty map; `fromExtras` reading any value as off; `kindNoun(BIRTHDAY)` capitalised; `TODO` before `NIGHT_MARKET`; `ENGINE_KINDS` including `TODO`; `shortWeekday` taking 2 letters; review round 1 (#297) added two: `next` returning only its own kind's entries (killed by `filtersApplyToTodayAndUpcomingButNotNext`, which now compares the whole day) and `fromExtras` matching `off` case-insensitively (killed by `theFilterSetRoundTripsThroughItsExtrasEncoding`'s `"OFF"` check).

### Notes for the next Calendar tickets (checked against this branch)

- **ASV-502:** season words are `CalendarText.season(Season)` ("Spring", …); `FestivalRow.endTime`'s KDoc (`guidedata/Rows.kt`) states the next-day rule: an end earlier than the start, and not `"00:00"`, ends the next day; iOS compares the `"HH:MM"` strings (`FestivalText.swift:76-80`).
- **ASV-504:** read the toggles with `CalendarFilters.fromExtras(options.extras)` and write with `filters.encodedInto(options.extras)` under list id `calendar` (other extras keys survive); toggle with `withEnabled(kind, enabled)`. Pass the filters to `engine.month(season, year, filters)` and `engine.days(after, count, filters)`; `engine.next(kind, after)` takes none. The filter sheet's words: `CalendarText.kindTitle` (section title), `kindKey` (stable section key), `showChoice` / `hideChoice`; the grid's heads `shortWeekday`; title `month(season, year)`; a day `date(day)`. `CalendarFiltersTest` reuses `CalendarEngineTest.Fixtures` (now `internal`).
- **ASV-505:** `CalendarEntryKind.TODO` and `CalendarTodo(id, title)` exist; the entry case `CalendarEntry.Todo` does not. Adding it makes `today/FarmTodayDataSource.kt`'s exhaustive `when (entry)` (:198-211) fail to compile until it gains `is CalendarEntry.Todo -> Unit`. No code outside `calendar/` names `CalendarEntryKind`. When adding to-dos to an engine day, skip `todosDue` unless `filters.isEnabled(TODO)`, and append them last (`TODO` is the last kind, so the kind order holds), as iOS `withTodos` (`CalendarViewModel.swift:170-176`); the engine never makes one.
