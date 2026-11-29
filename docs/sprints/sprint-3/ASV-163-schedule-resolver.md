# ASV-163: Port the iOS schedule resolver and schedule screen model

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-160, ASV-161, ASV-165 |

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

- [ ] `ScheduleResolverTest`, `ScheduleTimeTest`, `ScheduleScreenModelTest`: every iOS case listed above ported (names cited) and passing.
- [ ] `ScheduleContentTest`: all 34 villagers in `Schedules.json` resolve a non-null variant for each of the 4 seasons × 7 weekdays × dry/rain with no flags (every villager has an empty-condition default).
- [ ] Game facts from the bundled JSON: 3 asserted spot checks (villager, context, time → location name), values read from `Schedules.json` and cited in the test.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

