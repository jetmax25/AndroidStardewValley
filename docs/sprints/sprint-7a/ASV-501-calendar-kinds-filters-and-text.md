# ASV-501: Add the Calendar's to-do kind, kind filters and words to the engine (BACKLOG 5.8)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | none |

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

- [ ] `CalendarFiltersTest`: `everyKindIsOnByDefault`, `aDisabledFilterRemovesThatKindFromMonth`, `eachKindCanBeFilteredAlone`, `theFilterSetRoundTripsThroughItsExtrasEncoding`, `kindRawValuesArePinned` (the nine raws in iOS order, `todo` last), `theTodoToggleIsTheNewKeyFilterTodoAndTheShippedKeysAreUnchanged` (`filter.todo`; the eight shipped keys byte for byte).
- [ ] `CalendarEngineTest` (its fixture engine): `upcomingFollowsADayAdvance`, `upcomingCrossesIntoTheNextYearAfterAdvancing`, `nextFestivalFromWinter28ThroughTheFarm` (each advancing a `FarmContext` with `advancedOneDay()` and reading `days(after, count)` / `next`, as iOS's fake farm advances), `filtersApplyToTodayAndUpcomingButNotNext`; over the real tables: `theTablesLoaded` (villagers, festivals and recurring events non-empty; Queen of Sauce rules present).
- [ ] `CalendarTextTest.theWordsAreIos`: `date` of Spring 4 Year 1 is the string iOS `CalendarText.date` builds for it (weekday Thursday), `month` = "Spring · Year 1", `shortWeekday(MONDAY)` = "Mon", `kindTitle(TODO)` = "To-dos", every kind has a title and a noun as `CalendarText.swift:47-89` lists them.
- [ ] Every existing `CalendarEngineTest` and `today/` test stays green (`./gradlew testDebugUnitTest`): the engine's default shows every kind.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 380 iOS lines: `CalendarFilters.swift` 54, `CalendarEntry.swift:8-28` 21, `CalendarEngine.swift:54-75` 22, `CalendarSchedule.swift` 33, `CalendarText.swift` 89, `CalendarFiltersTests.swift` 93, `CalendarScheduleTests.swift` 58, `CalendarRealDataTests.swift:16-22` 7. | Budget (PROCESS). |
| `CalendarSchedule` is not ported as a class; its four tests are ported by name against `CalendarEngine`. | iOS has no app caller of `CalendarSchedule` (no use in `Packages/AppShell/Sources`); the screen's model (ASV-504) reads the engine. |
| `CalendarTextTest.theWordsAreIos` is added though iOS has no test of its own for `CalendarText`. | iOS asserts the words through its model tests; pinning them here lets ASV-504 and ASV-505 rely on them. |
| The to-do kind lands here; the `CalendarEntry.Todo` case lands in ASV-505. | The filters and their pinned keys need the kind only; the case makes `today/FarmTodayDataSource.kt`'s `when (entry)` (:198-211) non-exhaustive, and ASV-534 edits that file this sprint, so the edit waits in ASV-505, which ASV-534 orders after. |
| BACKLOG 5.8 lands here. | This ticket owns the Calendar's data files; the wrap rule is what ASV-502's `FestivalText.hours` reads. |
| `CalendarFeatureLocalizationTests.swift:38` `testItsCatalogHoldsTheKeysItsCodeAsksFor`: not ported. | Localization is D9 / S9. |

## Close-out

(Implementer fills.)
