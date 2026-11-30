# ASV-124: Port Today's day model: snapshot, sections and aggregator

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-161 (S3) |

**Parity row:** `docs/parity/MATRIX.md` → Today
**iOS reference (at `034ccf35`):** `Packages/TodayFeature/Sources/TodayFeature/TodaySnapshot.swift:8-326` (every value type, `TodaySectionKind` order, `TodaySection`, `TodaySnapshot` accessors, labels "may be in stock", "Not out yet", "Sunny-day schedule", "may visit"); `TodayAggregator.swift:6-168` (rules, `sliderTimes`, `gameTime`, `dueTodos`, `isBirthdayAndAround`, `TodayDay`); `TodayDataSource.swift:5-135` (`TodayVillager`, `TodayCalendarDay`, `TodayBundleItemSource`, `TodayDataSource`, `TodayDayInputs`); tests `Packages/TodayFeature/Tests/TodayFeatureTests/TodayAggregatorTests.swift`.

## Scope

- `today/TodaySnapshot.kt`, `today/TodayAggregator.kt`, `today/TodayDataSource.kt` (new), a 1:1 port:
  - sections in `TodaySectionKind` order: birthdays (always present), festivals, shopClosures, travelingCart, queenOfSauce, bookseller, whereIsEveryone, bundleItems, cropsReady, specialOrders, todos, goals; every section but Birthdays omitted when empty;
  - birthdays = birthday today **and** `FriendshipRules.isAvailable` (S3 ASV-161), loved gifts in season first, `canGiftToday` carried from the source;
  - bundle items: open items with a source in the day's season (none for an item with no source);
  - special orders with `daysLeft >= 1`; to-dos overdue first, then due today;
  - `gameTime` clamps to 600…2600 and snaps down to 10 minutes; `sliderTimes` is 121 steps;
  - `snapshot(inputs, date, time)` pure (any thread); `inputs(date, times)` gathers through a `TodayDataSource` interface (suspend); `snapshotForTomorrow`.
- Uses S3 ASV-161's `FarmDate` and `FriendshipRules`. If that `FarmDate` lacks `adding(days)`, add it as an extension in `today/` (do not edit `farm/FarmDate.kt`).

Files: `app/src/main/java/com/pickledgames/stardewvalleyguide/today/{TodaySnapshot,TodayAggregator,TodayDataSource}.kt`, `app/src/test/java/com/pickledgames/stardewvalleyguide/today/TodayAggregatorTest.kt` (with a fake source).

## Out of scope

- The real data source (ASV-125), the view model (ASV-126), reminders (`ReminderPlanner.swift`, S8), widgets (S8).

## Acceptance criteria

- [x] `TodayAggregatorTest` ports all 16 iOS `TodayAggregatorTests.swift` cases (lines 72-283) by name, including: Kent's Spring 4 birthday listed in Year 2 not Year 1 with Birthdays still first; Leo only with Ginger Island; Parsnip before Melon on Fall 13; game time 300→600, 2750→2600, 1347→1340, 1075→1050; a source with nothing gives only the Birthdays section; goal items last; tomorrow across a season end.
- [x] `TodayAggregator.sliderTimes.size == 121`, first 600, last 2600.
- [x] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| `TodayDataSource` methods are `suspend` and `TodayAggregator` is a plain class (no main-thread pin); the pure `TodayAggregator.snapshot(inputs, date, time)` lives on the companion. | Ticket says the source is suspend; iOS `@MainActor` has no Kotlin equivalent worth forcing here. The real source (ASV-125) picks its dispatcher. |
| iOS `String(localized:)` labels ("may be in stock", "Not out yet", "Sunny-day schedule", "may visit", the goal subtitle) are English `const val`s on the owning types. | Same pattern as `ItemDetailStrings`; translations come with the language sprint (D9). |
| `TodaySection` is a sealed interface (Bookseller a `data object`); `TodaySectionKind` entries are UPPER_SNAKE (`SHOP_CLOSURES`…) in iOS order. | Kotlin form of the Swift enum with payloads; codebase enum style. |
| The iOS goal test's `TodayText.title(.goals) == "Goal: today"` assertion is not ported. | `TodayText.swift` is the screen's copy, outside this ticket's files (view model, ASV-126). Left as a comment in the test. |
| `FarmDate.adding(days)` already exists in ASV-161's `FarmDate`; no extension added. | Ticket's fallback not needed. |
| Added one extra test, `sliderTimesAre121StepsFrom600To2600`, for the second criterion. | iOS has no test for it; the criterion asks for it. |

## Close-out

- Files: `today/TodaySnapshot.kt`, `today/TodayAggregator.kt`, `today/TodayDataSource.kt`, `test/.../today/TodayAggregatorTest.kt`.
- `TodayAggregatorTest`: 17 tests, 0 failures (the 16 iOS cases by name + slider times).
- Validate command: `BUILD SUCCESSFUL`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`.
- Uses ASV-161's `FarmDate` (`absoluteDay`, `adding`) and `FriendshipRules.isBirthday` / `isAvailable`; no date or friendship logic ported here.
