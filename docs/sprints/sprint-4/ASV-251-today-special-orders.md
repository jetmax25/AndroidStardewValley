# ASV-251: Show the special orders under way on Today

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-248 |

**Parity row:** `docs/parity/MATRIX.md` → Quests + special orders (Today section; Today row already ticked for its other sections)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellTodayDataSource.swift:140-147` (`activeSpecialOrders(on:)`); `Packages/TodayFeature/Sources/TodayFeature/TodayAggregator.swift:70`.

## Scope

- `app/src/main/java/com/pickledgames/stardewvalleyguide/today/FarmTodayDataSource.kt`: replace the S2 placeholder `activeSpecialOrders(day) = emptyList()` (line ~197, "joins in S4 Quests") with: every `SpecialOrders.json` row (ASV-248 loader order) whose `activeSpecialOrder` value is set on the current farm → `TodaySpecialOrder(id, name, dueDay, daysLeft = SpecialOrderCountdown.daysLeft(due, day))`. The aggregator's existing rule drops expired ones.

## Out of scope

- Any Today UI change (the section is already drawn by S2 ASV-135).

## Acceptance criteria

- [ ] `FarmTodayDataSourceTest` gains: with `activeSpecialOrder/a-curious-substance` = 63 and the farm on Fall 2, year 1, `activeSpecialOrders` returns one row with `daysLeft` 6; with no value, none.
- [ ] Existing Today tests and `today_*` goldens unchanged and green.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)

Files: `…/today/FarmTodayDataSource.kt`; test `app/src/test/…/today/FarmTodayDataSourceTest.kt`. About 80 lines.
