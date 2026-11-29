# ASV-121: Add the daily-reset registry and the "Next day" write

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Today ("Next day"). **Shared with S3:** S3 ASV-161 depends on this ticket and adds `friendshipTalked` to the registration file below.
**iOS reference (at `034ccf35`):** `Packages/FarmStorage/Sources/FarmStorage/TrackerProgress.swift:120-140` (`TrackerDailyDomains`: `register`, `all`, `resetAll`); `StardewValleyGuide/StardewValleyGuide/SwiftData/SDTrackerProgressService.swift:137-150` (`resetDaily`: clears completion flags for every player of the farm, deletes rows left empty, stamps `updatedAt`); `StardewValleyGuide/StardewValleyGuide/SwiftData/SDFarmContextService.swift:42-48` (`advanceDay`: reset first, then store the next day); `Packages/FarmStorage/Sources/FarmStorage/FarmContext.swift:81-98` (`advancedOneDay`); registrations in `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:141-151`.

## Scope

- `farm/DailyReset.kt` (new): `object DailyDomains { fun register(domain: String); val all: Set<String> }` (idempotent, thread-safe), and `FarmContext.advancedOneDay()` as an extension here (28 → day 1 of the next season, Winter 28 → Spring 1 of the next year), not in `FarmContext.kt` (S3 ASV-161 may edit that file).
- `farm/FarmStore.kt`: member `suspend fun advanceDay(farmId)` (a member, so it reaches the private `trackerDao`, `FarmStore.kt:34`); its steps live in `farm/DayAdvance.kt` (new) as internal helpers: in one transaction, for every registered domain, clear `completed` on every row of that farm (all `playerId`s), delete a row left with no slot set, stamp `updatedAt`; then write `context.advancedOneDay()` with `updateContext`. Nothing registered = only the date moves.
- `database/TrackerProgressDao.kt`: a `resetDaily(farmId, domain, now)` query/transaction used by the above. No schema change, no migration.
- `farm/DailyDomainRegistrations.kt` (new): `object DailyDomainRegistrations { val DOMAINS: List<String>; fun registerAll() }`, the **one place registrations run**, called once from `StardewApp.onCreate()` (`StardewApp.kt:25`) before anything can advance a day (iOS registers in the coordinator's init, `AppShellCoordinator.swift:141-151`). `DOMAINS` is empty in this ticket. S3 ASV-161 (which depends on this ticket) adds `TrackerDomains.FRIENDSHIP_TALKED` to `DOMAINS`, one line; later sprints add `animalChores` (S6) and `minesPrep`, `skullLuck` (S7) the same way.

Files: `app/src/main/java/com/pickledgames/stardewvalleyguide/farm/{DailyReset,DayAdvance,DailyDomainRegistrations,FarmStore}.kt`, `StardewApp.kt`, `database/TrackerProgressDao.kt`, tests `app/src/test/java/com/pickledgames/stardewvalleyguide/farm/{DayAdvanceTest,DailyDomainRegistrationsTest}.kt`. Does **not** edit `farm/ProgressScope.kt`, `farm/FarmContext.kt` or `StardewDatabase.kt`.

## Out of scope

- The Today button (ASV-134). Reminders and widget refresh on a new day (S8).

## Acceptance criteria

- [x] `DayAdvanceTest` (Robolectric + in-memory Room):
  - with `"testDaily"` registered, a completed host row and a completed farmhand row in it are both cleared; a row that also holds an int keeps the int and is not deleted; a row with only the flag is deleted;
  - a completed row in an unregistered domain (`ccStandard`) is untouched;
  - another farm's rows are untouched;
  - Spring 28 Year 1 advances to Summer 1 Year 1; Winter 28 Year 2 to Spring 1 Year 3; the other context fields are kept;
  - `register` twice keeps one entry.
- [x] `DailyDomainRegistrationsTest` (Robolectric, the real `StardewApp` with ads/billing seams as `StardewAppAdsInitTest`): after app start, `DailyDomains.all` contains every entry of `DailyDomainRegistrations.DOMAINS` (empty here; the test iterates the list, so S3's addition is covered without a test edit); `registerAll()` is called exactly once per process.
- [x] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Registry is a process-wide object, registrations made at app start. | iOS `TrackerDailyDomains` is a static set registered by the coordinator at launch. |
| `DailyDomains` holds an immutable set in an `AtomicReference` (`updateAndGet`); `all` is a snapshot. | Thread-safe and idempotent without locks; a reader never sees a set being changed. |
| `StardewApp.onCreate` calls `DailyDomainRegistrations.registerAll()` through an open `registerDailyDomains()`, right after Dagger injection and before ads. | Same seam as `initializeAds()`, so the test app counts the call; runs before any screen exists, so before anything can advance a day. |
| `updatedAt` is stamped only on rows whose flag was cleared; a completed row whose only slot was the flag is deleted before the clear (`deleteCompletedOnly`, then `clearCompleted`). | iOS `resetDaily` touches only completed entries; deleting first leaves other empty rows (there should be none) alone. |
| `coopPlayer` is skipped even if registered. | iOS `resetDaily` guards `CoopRoster.isTombstoneDomain`: the roster's flag means "removed" and must never clear. |
| `advanceDay` on a farm id that does not exist does nothing (no reset, no write). | iOS `advanceDay` guards `currentSDFarm != nil`. |
| The reset transaction and the date write are two steps (reset first, then `updateContext`), not one transaction. | Matches the Scope and iOS order (reset, then store the context); `updateContext` is the existing clamped write. |

## Close-out

- Added `farm/DailyReset.kt` (`DailyDomains`, `FarmContext.advancedOneDay()`), `farm/DayAdvance.kt` (`resetDailyDomains`), `farm/DailyDomainRegistrations.kt` (`DOMAINS` empty, `registerAll()`), `FarmStore.advanceDay(farmId)`, `TrackerProgressDao.resetDaily(farmId, domain, now)` (no schema change), and the `StardewApp.onCreate` call.
- `DayAdvanceTest`: 7 tests (registered-domain reset for host and farmhand rows, int kept, flag-only deleted, `ccStandard` and another farm untouched, Spring 28 Y1 -> Summer 1 Y1 with other fields kept, Winter 28 Y2 -> Spring 1 Y3, every season rollover, nothing registered = date only, `coopPlayer` never reset, register twice = one entry). `DailyDomainRegistrationsTest`: registration count 1 and every `DOMAINS` entry in `DailyDomains.all`.
- Validate command: `BUILD SUCCESSFUL`, 25 suites / 156 tests, 0 failures; reference data, item images, guidedata (79 files) and v4 id map checks ok.
- For S3 ASV-161: add `TrackerDomains.FRIENDSHIP_TALKED,` inside `listOf(` in `DailyDomainRegistrations.DOMAINS`; no test edit needed.
