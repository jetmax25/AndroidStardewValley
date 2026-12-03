# ASV-425: Port the to-do rules and the tracker-domain index

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Notes & to-dos
**iOS reference (at `034ccf35`):** `Packages/FarmStorage/Sources/FarmStorage/TodoRules.swift` (`TodoRepeat` :4-5 raw values `none`, `daily`, `weekly`, `seasonal`; `period(of:)` :32-37 → nil, 1, 7, 28; `nextDue` :43, counted from the due day, missed periods never roll forward; `state` :53, done only when the flag is set **and** a completion day exists; `isOverdue` :63; `upcomingDue` :70), `NotesTodos.swift:168-193` (`TrackerDomainIndex`: text id `index` :170 = JSON array of ids oldest first; the read is the stored index, then any live text row it lacks appended in sorted order (the union, SVG-530); an empty index writes nil); tests `Packages/FarmStorage/Tests/FarmStorageTests/{TodoRulesTests,IndexUnionTests}.swift`.

## Scope

New package `…/notes/`:

- `TodoRules.kt`: `TodoRepeat` (raw values persisted inside the to-do JSON, ASV-426: never change), `TodoState`, `period`, `nextDue`, `state`, `isOverdue`, `upcomingDue`, over day numbers (`FarmDate.absoluteDay`, `farm/FarmDate.kt`).
- `TrackerDomainIndex.kt`: for a farm and a shared domain, read the `index` text and the domain's live text rows through `FarmStore.progress(farmId, domain)` and return iOS's union order; `write(ids)` stores the JSON array (iOS bytes, LANES rule 10) or clears it when empty. A row with no text is not live. Used by ASV-426's stores; the domain-specific lock lives there.

## Out of scope

- The stores and their locks (ASV-426). Goals (`Goals.swift`, S8) beyond the index being generic.

**Files:** new `…/notes/{TodoRules,TrackerDomainIndex}.kt`; tests `test/…/notes/{TodoRulesTest,TrackerDomainIndexTest}.kt`. About 350 lines.

## Acceptance criteria

- [ ] `TodoRulesTest` ports every `TodoRulesTests` case by name (12: `testTheHelperMatchesFarmDate`, `testADailyTaskDoneOnSpring28ReopensDueSummer1AfterOneAdvance`, `testAWeeklyTaskFromSpring25ReopensDueSummer4`, `testASeasonalTaskFromWinter10Y1ReopensDueSpring10Y2`, `testANonRepeatingDoneTaskStaysDone`, `testNextDueCountsFromTheDueDayWhenDoneEarlyOrLate`, `testMissedPeriodsDoNotRollForward`, `testAFlagWithoutACompletionDayReadsOpen`, `testAnOpenTaskReadsWithItsStoredDue`, `testIsOverdueOnlyForAnOpenTaskDueBeforeToday`, `testUpcomingDueIsTheStoredDueTheNextOccurrenceOrNone`, `testPeriods`).
- [ ] `TrackerDomainIndexTest` ports `IndexUnionTests` (`testTheTodoIndexReadsAsTheUnionOfIndexAndLivePayloadRows`, `testTheNotesIndexReadsAsTheUnion`, `testTheGoalIndexReadsAsTheUnion`, `testTheInMemoryListingIsPerFarmAndSkipsRowsWithoutText`; `testAStoreThatCannotListReadsTheIndexAlone` is recorded as not applicable: `FarmStore` always lists), plus the exact text of a written index and "an empty index clears the row".
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The index reads through `FarmStore.progress` (one Room flow per domain), not a new DAO query. | No DAO edit in the Notes lane (LANES hotspots: `TrackerProgressDao.kt` is ASV-405's). |

## Close-out

(Implementer fills.)
