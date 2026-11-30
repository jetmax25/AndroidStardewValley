# ASV-163: Port the iOS schedule resolver and schedule screen model

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-160, ASV-161, ASV-165 |

**Parity row:** `docs/parity/MATRIX.md` → Schedules
**iOS reference (at `034ccf35`):** `Packages/ScheduleFeature/Sources/ScheduleFeature/ScheduleResolver.swift`, `ScheduleViewModel.swift`; tests `Packages/ScheduleFeature/Tests/ScheduleFeatureTests/ScheduleResolverTests.swift`, `ScheduleViewModelTests.swift`, `ScheduleFiltersTests.swift`, `ScheduleTimeTests.swift`, `ScheduleContentTests.swift`

## Scope

- `…/villagers/schedule/ScheduleResolver.kt`: `ScheduleContext` (season, day of month or null, weekday, rain, flags, year) and `ScheduleResolver` 1:1 with iOS: variant order (priority desc, then id), `applies` (every non-empty condition part; hearts bounds unmet while nothing is stored, G3; `eventSeen`), `variant`, `alternatives` (same group and priority), `location(at:)`, `entry(in:at:)`. Hearts and event-seen come in as functions so the class stays pure.
- `ScheduleTime.display`: `1330` → `1:30 PM`, `2400` → `12:00 AM`, `2530` → `1:30 AM`, built from digits (no locale formatter).
- `…/villagers/schedule/ScheduleScreenModel.kt`: a port of `ScheduleFilters` and `ScheduleViewModel`'s logic: defaults from the farm (season, weekday, dry, no flags; the farm's day counts only while season and weekday are the farm's), `married` starts on when the farm's spouse is this villager and a variant names it, `flagsPresent` in enum order, flag keys/titles, `setSeason/Weekday/Rain/ShowAll/Flag`, search over location names, cards (`title`, lines `"9:00 AM — Pierre's General Store"`, `isAlternativeOfPrevious`), the no-matches empty state. Session state only: nothing saved; its sections are ASV-165's menu model in session mode. The farm's weekday comes from ASV-161's `FarmDate`.
- Tests porting the iOS schedule tests named above, case by case.

## Out of scope

- The screen (ASV-174). "Show on map" and "where is everyone now" (Sprint 7 Map, Sprint 2 Today): they reuse this resolver later.

## Acceptance criteria

- [x] `ScheduleResolverTest`, `ScheduleTimeTest`, `ScheduleScreenModelTest`: every iOS case listed above ported (names cited) and passing.
- [x] `ScheduleContentTest`: all 34 villagers in `Schedules.json` resolve a non-null variant for each of the 4 seasons × 7 weekdays × dry/rain with no flags (every villager has an empty-condition default).
- [x] Game facts from the bundled JSON: 3 asserted spot checks (villager, context, time → location name), values read from `Schedules.json` and cited in the test.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Kotlin names drop the Swift labels: `variant(villagerId, context)`, `alternatives(villagerId, context)`, `variants(villagerId)`, `location(villagerId, time, context)`, `ScheduleResolver.entry(variant, time)`. `ScheduleContext` keeps iOS's fields and defaults (`rain = false`, `flags = emptySet()`, `year = 1`). | Kotlin has no argument labels; same order and meaning, so ASV-125 calls it 1:1. |
| `ScheduleContext` uses the app's existing `farm.Season`, `farm.FarmWeekday` and ASV-160's `ScheduleFlag`; conditions stay as `Rows.kt` strings and are compared by `raw`. An unknown flag in `flags` never holds; an unknown one in `notFlags` is never set. | No new enums; `VillagerTables.schedules()` already drops unknown conditions, so this only matters for rows that skip it. |
| The resolver sorts variants itself (`VARIANT_ORDER`, priority desc then id), as iOS's `init` does, even though `VillagerTables.schedules()` already sorts. | 1:1 with iOS, and the new unsorted-input test proves it. |
| Hearts and event-seen come in as `(String) -> Int?` and `(String) -> Boolean`, defaulting to "nothing stored" / "not seen". Event ids stay the JSON's strings; the caller maps `HeartEventProgress`'s Int ids. | Keeps the resolver pure (no Flow, no store) as the ticket asks; the screen (ASV-174) and ASV-125 collect the Flows. |
| `ScheduleScreenModel` takes `spouseId: String?` (from `FriendshipProgress.spouseId()`) in place of iOS's `married: Bool`; married starts on only when `spouseId == villagerId` and a variant names `married`. | Same rule; the caller passes the stored value it already has, not a derived flag. |
| The farm's weekday is `FarmDate.of(farm).weekday`; `FarmDate.of` clamps the day to 1…28 first, so `FarmWeekday.ofDay(0)` can never throw (test `anOutOfRangeFarmDayIsClampedNotThrown`: day 0 → Monday, day 1). | iOS falls back to Monday; clamping gives the same answer and reuses ASV-161. |
| The model is a plain class with `state: StateFlow<ScheduleScreenState>` (filters, search, cards, empty state) plus getters; the search is `setSearch(text)`. No `menu.refresh()`: ASV-165's menu reads `extraSections` on every `sections` call. | Matches `HeartEventsModel`'s shape; Compose collects the flow. |
| Strings (section keys/titles, Dry/Rain, Yes/No, season and weekday names, "or (game picks)", "Search places", "No schedule") are English constants on `ScheduleScreenModel`; titles equal keys. `PILL_SECTION_KEYS` = Season, Weekday (iOS D7). | Translations are D9 (Sprint 9), as ASV-162 did. |
| iOS `testTogglingEveryFilterSavesNothing` is ported as: the menu `isSessionOnly`, and after selecting every choice its `options` still equal its `fallback`. | The model never receives a `ListDisplayOptionsStore`, so there is no store to inspect; this proves nothing reaches the menu's saved-options path. |
| Not ported: iOS `ScheduleScreenTests` and `ScheduleFeatureLocalizationTests`. | Not in the ticket's list: the screen is ASV-174, translations are D9. |

## Close-out


- `villagers/schedule/ScheduleResolver.kt` (new): `ScheduleContext` (season, day of month or null, weekday, rain, flags, year) and `ScheduleResolver` 1:1 with iOS: own variant order (`VARIANT_ORDER`, priority desc then id), `applies` (every non-empty part; hearts unmet while nothing stored, G3; `eventSeen`), `variant`, `alternatives` (same group and priority), `location(villagerId, time, context)`, `entry(variant, time)`. Hearts and event-seen are functions, so the class is pure. Public API for ASV-125.
- `villagers/schedule/ScheduleTime.kt` (new): `ScheduleTime.display` from digits (`1330` → `1:30 PM`, `2400` → `12:00 AM`, `2530` → `1:30 AM`).
- `villagers/schedule/ScheduleScreenModel.kt` (new): `ScheduleFilters` (farm defaults via `FarmDate`, D5 day rule), `ScheduleCard`, `ScheduleScreenState`, `ScheduleScreenModel` (married from the farm's spouse, `flagsPresent`, flag keys/titles, `setSeason/Weekday/Rain/ShowAll/Flag/Search`, place search, cards with `isAlternativeOfPrevious`, no-matches empty state, `resolve`), sections on ASV-165's `ListDisplayOptionsMenu.sessionOnly()` with "No / Yes" world-fact sections.
- Tests (34, all passing): `ScheduleResolverTest` (10: all 9 iOS `ScheduleResolverTests` cases + the unsorted-input order test), `ScheduleTimeTest` (2: both iOS cases), `ScheduleScreenModelTest` (17: 3 `ScheduleFiltersTests` + 10 `ScheduleViewModelTests` + 2 `ScheduleMarriedTests` + day-0 clamp guard + state-flow snapshot), `ScheduleContentTest` (5: both iOS `ScheduleContentTests` cases, 34 × 4 × 7 × 2 = 1,904 contexts, + 3 cited `Schedules.json` spot checks: Abigail Summer 3 Wed 10:30 → Museum and library; Sandy Spring 15 bus repaired 12:00 → Calico Desert; Abigail rainy Spring 4 13:00 → Harvey's Clinic).
- Validate command: `BUILD SUCCESSFUL`, reference/image/guidedata/v4 checks ok, `EXIT=0`.
- Follow-ups: none in scope. ASV-174 wires `FriendshipProgress.storedHearts` / `HeartEventProgress` (Int ids → the JSON's string ids) into the resolver's functions; translations of the English constants are D9.
