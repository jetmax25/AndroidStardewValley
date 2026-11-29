# ASV-121: Add the daily-reset registry and the "Next day" write

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Today ("Next day"). **Shared with S3:** ASV-161 registers `friendshipTalked` here.
**iOS reference (at `034ccf35`):** `Packages/FarmStorage/Sources/FarmStorage/TrackerProgress.swift:120-140` (`TrackerDailyDomains`: `register`, `all`, `resetAll`); `StardewValleyGuide/StardewValleyGuide/SwiftData/SDTrackerProgressService.swift:137-150` (`resetDaily`: clears completion flags for every player of the farm, deletes rows left empty, stamps `updatedAt`); `StardewValleyGuide/StardewValleyGuide/SwiftData/SDFarmContextService.swift:42-48` (`advanceDay`: reset first, then store the next day); `Packages/FarmStorage/Sources/FarmStorage/FarmContext.swift:81-98` (`advancedOneDay`); registrations in `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:141-151`.

## Scope

- `farm/DailyReset.kt` (new): `object DailyDomains { fun register(domain: String); val all: Set<String> }` (idempotent, thread-safe), and `FarmContext.advancedOneDay()` as an extension here (28 → day 1 of the next season, Winter 28 → Spring 1 of the next year), not in `FarmContext.kt` (S3 ASV-161 may edit that file).
- `farm/DayAdvance.kt` (new): `suspend fun FarmStore.advanceDay(farmId)`: in one transaction, for every registered domain, clear `completed` on every row of that farm (all `playerId`s), delete a row left with no slot set, stamp `updatedAt`; then write `context.advancedOneDay()` with `updateContext`. Nothing registered = only the date moves.
- `database/TrackerProgressDao.kt`: a `resetDaily(farmId, domain, now)` query/transaction used by the above. No schema change, no migration.
- This ticket registers no domain. S3 ASV-161 registers `friendshipTalked`; later sprints register `animalChores` (S6) and the Cave Guide's `minesPrep`, `skullLuck` (S7), each at app start as iOS does.

Files: `app/src/main/java/com/pickledgames/stardewvalleyguide/farm/{DailyReset,DayAdvance}.kt`, `database/TrackerProgressDao.kt`, tests `app/src/test/java/com/pickledgames/stardewvalleyguide/farm/DayAdvanceTest.kt`. Does **not** edit `farm/ProgressScope.kt`, `farm/FarmContext.kt` or `StardewDatabase.kt`.

## Out of scope

- The Today button (ASV-134). Reminders and widget refresh on a new day (S8).

## Acceptance criteria

- [ ] `DayAdvanceTest` (Robolectric + in-memory Room):
  - with `"testDaily"` registered, a completed host row and a completed farmhand row in it are both cleared; a row that also holds an int keeps the int and is not deleted; a row with only the flag is deleted;
  - a completed row in an unregistered domain (`ccStandard`) is untouched;
  - another farm's rows are untouched;
  - Spring 28 Year 1 advances to Summer 1 Year 1; Winter 28 Year 2 to Spring 1 Year 3; the other context fields are kept;
  - `register` twice keeps one entry.
- [ ] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Registry is a process-wide object, registrations made at app start. | iOS `TrackerDailyDomains` is a static set registered by the coordinator at launch. |

## Close-out

(Implementer fills.)
