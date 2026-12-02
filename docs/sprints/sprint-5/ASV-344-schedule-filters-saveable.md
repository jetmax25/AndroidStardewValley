# ASV-344: Keep Schedule's filters across a tab switch and drop its filter mirror

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-331 (the session-filter signal), ASV-336 (`ui/villagers` lane order) |

**Backlog:** `docs/sprints/BACKLOG.md` 10.1.4, 10.2.4 (deleted from the backlog by the sprint-5 plan).
**Parity row:** `docs/parity/MATRIX.md` → Schedules (ticked; parity fix)
**iOS reference (at `034ccf35`):** `Packages/ScheduleFeature/Sources/ScheduleFeature/` (the screen keeps its season, weekday and weather while it is on the stack).

## Scope

- `ui/villagers/ScheduleScreen.kt`: season, weekday and weather are `rememberSaveable` (A13), so a tab switch or a rotation keeps them.
- Drop the `scheduleFilters` mirror (`ScheduleMetric.FILTERS_EXTRA`, `:131-132, 215`) and bump ASV-331's session-filter signal instead, so the open sheet redraws on the feature's own state.

## Out of scope

- Schedule layout at large text (10.5.2, S9).

## Acceptance criteria

- [ ] `ScheduleScreenTest`: pick Fall, Tuesday, Rain; switch to Today and back: the same filters and rows show; recreate the activity: the same; the open sheet shows a filter change at once. Each fails on the old code.
- [ ] `grep -n FILTERS_EXTRA app/src/main` finds nothing; `schedule_*` goldens unchanged.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/ui/villagers/ScheduleScreen.kt` (and `villagers/schedule/*` if the metric lives there); `test/…/ui/villagers/ScheduleScreenTest.kt`. About 150 lines.
