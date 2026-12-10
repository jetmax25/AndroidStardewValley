# ASV-534: Make the villager write player required, with a read-only form for readers (BACKLOG 13.3.4)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-533 (`villagers/FriendshipProgress.kt`, `villagers/HeartEventsModel.kt`, `villagers/HeartEventProgress.kt`, `test/…/villagers/{HeartEventsModelRoomTest,FriendshipProgressTest,FriendshipListModelTest}.kt`), ASV-531 (`test/…/testing/RoomTestDb.kt` teardown lock check), ASV-535 (`test/…/testing/RoomTestDb.kt` lock list, edited by both), ASV-536 (`test/…/perfection/PerfectionTrackersTest.kt`), ASV-546 (`test/…/ui/villagers/VillagerDetailScreenshotTest.kt`), ASV-549 (`test/…/saveimport/SaveImportMappingTest.kt`, which ASV-549 also edits), ASV-505 (`today/FarmTodayDataSource.kt`: the Calendar's `CalendarEntry.Todo` branch lands first) |

**Backlog:** `docs/sprints/BACKLOG.md` 13.3.4 (deleted from the backlog by the sprint-7 plan).
**Parity row:** `docs/parity/MATRIX.md` → Villagers (friendship, heart events): fixes on ticked rows
**iOS reference (at `034ccf35`):** `StardewValleyGuide/StardewValleyGuide/SwiftData/SDTrackerProgressService.swift:174-189` (`farmhandID()`: every write resolves its player when it runs; there is no "player captured when the store was built" on iOS, which is what a defaulted `writePlayer = { playerId }` re-creates).

## Scope

The four villager write paths default their write player to the player the source was built with, so a new caller that forgets it writes for a stale player (DECISIONS A20). On `c3204d5b`:

- `…/villagers/FriendshipProgress.kt:39` (`writePlayer: suspend () -> String = { playerId }`), `…/villagers/HeartEventProgress.kt:25`, `…/villagers/FriendshipListModel.kt:383` (`forFarm`), `…/villagers/HeartEventsModel.kt:278` (`forFarm`): drop the defaults, so every writer must pass the write-time lookup. The screens already do (`…/ui/villagers/VillagersNavGraph.kt:96-97` `friendshipProgress(…) = FriendshipProgress(farmStore, farmId, playerId) { writePlayer(farmId) }`; `…/ui/villagers/FriendshipScreen.kt:112-116`, `HeartEventsScreen.kt:82-87`, `HeartEventScreen.kt:88-92` pass `writePlayer = { deps.writePlayer(farmId) }`); no screen changes.
- A read-only form for the callers that never write: `FriendshipProgress.readOnly(store, farmId, playerId)` and `HeartEventProgress.readOnly(store, farmId, playerId)` (companion factories whose write player throws `IllegalStateException("read-only …")`, so a write through one fails loudly in tests instead of landing on a captured player). The read-only callers move to it:
  - `…/ui/villagers/ScheduleScreen.kt:114, 117` (row said `:112, 115`; moved);
  - `…/today/FarmTodayDataSource.kt:86-87` (reads only: `giftStamps`, `spouseId`, `storedHearts`, `seenIds`, `:180-183, 286-304`);
  - `…/perfection/PerfectionTrackers.kt:217` (row said `:215`) and `…/perfection/PerfectionListModels.kt:130` (`spouseId()` only).
- Test call sites: on `c3204d5b`, `grep -rnE "FriendshipProgress\(|HeartEventProgress\(|FriendshipListModel\.forFarm\(|HeartEventsModel\.forFarm\("` over `app/src/test` finds **92 lines in 23 files** (the row counted 76 in 23 on `ad0a8318`). Each writing call site passes `writePlayer` explicitly (`{ ProgressScope.HOST }` or the test's player); each read-only one moves to `readOnly`. Files and counts: `villagers/HeartEventsModelRoomTest` 15, `ui/villagers/HeartEventsScreenTest` 10, `ui/villagers/CoopVillagersTest` 9, `villagers/HeartEventProgressTest` 9, `ui/villagers/FriendshipEditorScreenTest` 7, `saveimport/SaveImportFarmStateTest` 6, `villagers/FriendshipListModelTest` 4, `villagers/FriendshipProgressTest` 4, `saveimport/SaveImportApplierTest` 3, `ui/villagers/HeartEventScreenTest` 3, `ui/villagers/ScheduleScreenTest` 3, `villagers/VillagerRelationshipModelTest` 3, `perfection/PerfectionTrackersTest` 2, `saveimport/SaveImportMappingTest` 2, `ui/villagers/VillagerDetailScreenshotTest` 2, `villagers/DailyResetFriendshipTest` 2, `villagers/FriendshipRulesTest` 2, and one each in `perfection/CoopPerfectionTest`, `perfection/PerfectionListModelsTest`, `ui/villagers/FriendshipScreenTest`, `ui/villagers/VillagerDetailScreenTest`, `ui/villagers/VillagerRelationshipCardTest`, `villagers/FriendshipEditorModelTest`. A mechanical edit; no assertion changes.
- `test/…/testing/RoomTestDb.kt`: add `FriendshipProgress.giftLock` (exposed `internal` with `@VisibleForTesting`, `…/villagers/FriendshipProgress.kt:191`), ASV-533's `FriendshipProgress.lockFor` map and `FriendshipEditorEdits`' editor lock map to the teardown lock check ASV-531 adds, in the form ASV-531 defines.

## Out of scope

- Any behaviour change: the screens already pass the write-time lookup (ASV-411, ASV-496).
- Other domains' defaulted players (Skills, Equipment, Monsters, Quests and the rest take a `ChecklistPlayer` or `playerAt`; no row).

**Files:** `…/villagers/FriendshipProgress.kt`, `…/villagers/HeartEventProgress.kt`, `…/villagers/FriendshipListModel.kt`, `…/villagers/HeartEventsModel.kt`, `…/ui/villagers/ScheduleScreen.kt`, `…/today/FarmTodayDataSource.kt`, `…/perfection/PerfectionTrackers.kt`, `…/perfection/PerfectionListModels.kt`; `test/…/testing/RoomTestDb.kt` (the lock list only) and the teardown-check test class ASV-531 adds (two cases); the 23 test files listed above. No golden. About 170 lines (about 40 main; about 130 test lines changed, most a one-argument edit).

## Acceptance criteria

- [ ] `grep -nE "writePlayer: suspend \(\) -> String = " app/src/main/java/com/pickledgames/stardewvalleyguide/villagers/` finds nothing.
- [ ] `FriendshipProgressTest.aReadOnlyProgress_refusesAWrite`: `FriendshipProgress.readOnly(…).setSpouse("Abigail")` throws `IllegalStateException` and writes no row; its `spouseId()` reads as the full one does. `HeartEventProgressTest.aReadOnlyProgress_refusesAWrite`: the same for `setSeen`.
- [ ] Two new cases in the test class ASV-531 adds for its teardown check (named there; recorded here at close-out), `aHeldGiftLock_failsTheTest` and `aHeldFriendshipLock_failsTheTest`: a test body that leaves `FriendshipProgress.giftLock`, then `FriendshipProgress.lockFor(farm, player)`, held fails at teardown naming the lock.
- [ ] Every existing test in the 23 files green with no assertion changed (the diff of each is call-site arguments only; the PR lists the files).
- [ ] `./gradlew assembleDebug` compiles with the defaults removed (no main caller relied on them).
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) Ports no iOS code (backlog follow-up). | The row is an Android API hardening of DECISIONS A20. |
| (Plan) Read-only callers take `readOnly(…)` factories rather than a separate reader type. | The row's own suggestion ("a non-defaulted read-only constructor"); the fewest new types; a write through one fails loudly. |
| (Plan) Depends on ASV-536, ASV-546 and ASV-549 for test files only, and runs late in sprint 7a. | One owner per file per stage (LANES rule 1): ASV-536 edits `PerfectionTrackersTest` (14.3.5), ASV-546 `VillagerDetailScreenshotTest` (13.8.5 threshold), ASV-549 `SaveImportMappingTest` (14.1.8); this ticket is a mechanical sweep and is cheapest last. |
| (Plan) Must land in sprint 7a, before the Island lane (7b) edits `perfection/PerfectionTrackers.kt` for Golden Walnuts. | Feature-lane file list in the sprint-7 brief. |
| (Plan) Over 70 test edits accepted in one ticket. | Moved out of 6b ASV-496 for its size; a mechanical one-argument edit, reviewed by grep and a green suite. About 170 lines, under budget. |

## Close-out

(Implementer fills.)
