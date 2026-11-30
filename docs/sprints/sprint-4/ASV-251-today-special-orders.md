# ASV-251: Show the special orders under way on Today

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-248 |

**Parity row:** `docs/parity/MATRIX.md` → Quests + special orders (Today section; Today row already ticked for its other sections)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellTodayDataSource.swift:140-147` (`activeSpecialOrders(on:)`); `Packages/TodayFeature/Sources/TodayFeature/TodayAggregator.swift:70`.

## Scope

- `app/src/main/java/com/pickledgames/stardewvalleyguide/today/FarmTodayDataSource.kt`: replace the S2 placeholder `activeSpecialOrders(day) = emptyList()` (line ~197, "joins in S4 Quests") with: every `SpecialOrders.json` row (ASV-248 loader order) whose `activeSpecialOrder` value is set on the current farm → `TodaySpecialOrder(id, name, dueDay, daysLeft = SpecialOrderCountdown.daysLeft(due, day))`. The aggregator's existing rule drops expired ones.

## Out of scope

- Any Today UI change (the section is already drawn by S2 ASV-135).

## Acceptance criteria

- [x] `FarmTodayDataSourceTest` gains: with `activeSpecialOrder/a-curious-substance` = 63 and the farm on Fall 2, year 1, `activeSpecialOrders` returns one row with `daysLeft` 6; with no value, none.
- [x] Existing Today tests and `today_*` goldens unchanged and green.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The due days are read once per call (`QuestsProgress.dueDays().first()`) and joined to the table rows, rather than one store read per order (iOS `progress.dueDay(order.id)`). | Same rows in the same order; one read instead of ~30. |
| A failed table or store read gives no orders (logged), like the data source's other reads. | The class's error rule: a failing read gives that answer's empty value, never an exception. |
| `laterStoresAreEmpty` no longer asserts special orders are empty; the "no value, none" case moved to the new test. | Special orders are no longer a later store. |
| Added `anExpiredOrderIsReadButLeftOutOfTheSnapshot` beyond the criterion. | Pins the Scope's "the aggregator's existing rule drops expired ones" end to end. |

## Close-out

- `FarmTodayDataSource.activeSpecialOrders` ports iOS `AppShellTodayDataSource.activeSpecialOrders(on:)` (`034ccf35`, lines 140-147): every `SpecialOrders.json` row with a stored `activeSpecialOrder` due day → `TodaySpecialOrder(id, name, dueDay, SpecialOrderCountdown.daysLeft(due, day))`.
- Tests: `aStoredDueDayListsTheOrderWithItsDaysLeft` (Fall 2, year 1, due 63 → `daysLeft` 6, also in the snapshot; no value → none) and `anExpiredOrderIsReadButLeftOutOfTheSnapshot`.
- No Today UI or golden change; quest domains untouched.

Files: `…/today/FarmTodayDataSource.kt`; test `app/src/test/…/today/FarmTodayDataSourceTest.kt`. About 80 lines.
