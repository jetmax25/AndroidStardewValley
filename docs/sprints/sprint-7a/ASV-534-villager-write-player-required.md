# ASV-534: Make the villager write player required, with a read-only form for readers (BACKLOG 13.3.4)

| Status | Layer | Depends on |
|--------|-------|------------|
| done | logic | ASV-533 (`villagers/FriendshipProgress.kt`, `villagers/HeartEventsModel.kt`, `villagers/HeartEventProgress.kt`, `test/…/villagers/{HeartEventsModelRoomTest,FriendshipProgressTest,FriendshipListModelTest}.kt`), ASV-525 (`test/…/testing/RoomTestDb.kt` teardown lock check, `test/…/testing/RoomTestDbTest.kt`), ASV-535 (`test/…/testing/RoomTestDb.kt` lock list and `test/…/testing/RoomTestDbTest.kt`, edited by both), ASV-536 (`test/…/perfection/PerfectionTrackersTest.kt`), ASV-546 (`test/…/ui/villagers/VillagerDetailScreenshotTest.kt`), ASV-549 (`test/…/saveimport/SaveImportMappingTest.kt`, which ASV-549 also edits), ASV-505 (`today/FarmTodayDataSource.kt`: the Calendar's `CalendarEntry.Todo` branch lands first), ASV-522 (new `map/MapPlaces.kt`, which builds `FriendshipProgress` and `HeartEventProgress` for its reads; `test/…/map/MapPlacesTest.kt`), ASV-524 (`test/…/ui/villagers/VillagerDetailScreenTest.kt`, edited by both; new `test/…/map/ShowOnMapWiringTest.kt`; through it ASV-523's `test/…/ui/map/MapScreenTest.kt`) |

**Backlog:** `docs/sprints/BACKLOG.md` 13.3.4 (deleted from the backlog by the sprint-7 plan).
**Parity row:** `docs/parity/MATRIX.md` → Villagers (friendship, heart events): fixes on ticked rows
**iOS reference (at `034ccf35`):** `StardewValleyGuide/StardewValleyGuide/SwiftData/SDTrackerProgressService.swift:174-189` (`farmhandID()`: every write resolves its player when it runs; there is no "player captured when the store was built" on iOS, which is what a defaulted `writePlayer = { playerId }` re-creates).

## Scope

The four villager write paths default their write player to the player the source was built with, so a new caller that forgets it writes for a stale player (DECISIONS A20). On `c3204d5b`:

- `…/villagers/FriendshipProgress.kt:39` (`writePlayer: suspend () -> String = { playerId }`), `…/villagers/HeartEventProgress.kt:25`, `…/villagers/FriendshipListModel.kt:383` (`forFarm`), `…/villagers/HeartEventsModel.kt:278` (`forFarm`): drop the defaults, so every writer must pass the write-time lookup. The screens already do (`…/ui/villagers/VillagersNavGraph.kt:96-97` `friendshipProgress(…) = FriendshipProgress(farmStore, farmId, playerId) { writePlayer(farmId) }`; `…/ui/villagers/FriendshipScreen.kt:112-116`, `HeartEventsScreen.kt:82-87`, `HeartEventScreen.kt:88-92` pass `writePlayer = { deps.writePlayer(farmId) }`); no screen changes.
- A read-only form for the callers that never write: `FriendshipProgress.readOnly(store, farmId, playerId)` and `HeartEventProgress.readOnly(store, farmId, playerId)` (companion factories whose write player throws `IllegalStateException("read-only …")`, so a write through one fails loudly in tests instead of landing on a captured player). The read-only callers move to it:
  - `…/ui/villagers/ScheduleScreen.kt:114, 117` (row said `:112, 115`; moved);
  - `…/today/FarmTodayDataSource.kt:86-87` (reads only: `giftStamps`, `spouseId`, `storedHearts`, `seenIds`, `:180-183, 286-304`);
  - `…/perfection/PerfectionTrackers.kt:217` (row said `:215`) and `…/perfection/PerfectionListModels.kt:130` (`spouseId()` only);
  - `…/map/MapPlaces.kt` (new in ASV-522: reads `storedHearts`, `seenIds` and `spouseId` only), which would otherwise rely on the default this ticket removes.
- Test call sites: on `c3204d5b`, `grep -rnE "FriendshipProgress\(|HeartEventProgress\(|FriendshipListModel\.forFarm\(|HeartEventsModel\.forFarm\("` over `app/src/test` finds **92 lines in 23 files** (the row counted 76 in 23 on `ad0a8318`). Each writing call site passes `writePlayer` explicitly (`{ ProgressScope.HOST }` or the test's player); each read-only one moves to `readOnly`. The 23 files, one by one, with their matching lines on `c3204d5b`:
  1. `test/…/villagers/HeartEventsModelRoomTest.kt` (15)
  2. `test/…/ui/villagers/HeartEventsScreenTest.kt` (10)
  3. `test/…/ui/villagers/CoopVillagersTest.kt` (9)
  4. `test/…/villagers/HeartEventProgressTest.kt` (9)
  5. `test/…/ui/villagers/FriendshipEditorScreenTest.kt` (7)
  6. `test/…/saveimport/SaveImportFarmStateTest.kt` (6)
  7. `test/…/villagers/FriendshipListModelTest.kt` (4)
  8. `test/…/villagers/FriendshipProgressTest.kt` (4)
  9. `test/…/saveimport/SaveImportApplierTest.kt` (3)
  10. `test/…/ui/villagers/HeartEventScreenTest.kt` (3)
  11. `test/…/ui/villagers/ScheduleScreenTest.kt` (3)
  12. `test/…/villagers/VillagerRelationshipModelTest.kt` (3)
  13. `test/…/perfection/PerfectionTrackersTest.kt` (2)
  14. `test/…/saveimport/SaveImportMappingTest.kt` (2)
  15. `test/…/ui/villagers/VillagerDetailScreenshotTest.kt` (2)
  16. `test/…/villagers/DailyResetFriendshipTest.kt` (2)
  17. `test/…/villagers/FriendshipRulesTest.kt` (2)
  18. `test/…/perfection/CoopPerfectionTest.kt` (1)
  19. `test/…/perfection/PerfectionListModelsTest.kt` (1)
  20. `test/…/ui/villagers/FriendshipScreenTest.kt` (1)
  21. `test/…/ui/villagers/VillagerDetailScreenTest.kt` (1)
  22. `test/…/ui/villagers/VillagerRelationshipCardTest.kt` (1)
  23. `test/…/villagers/FriendshipEditorModelTest.kt` (1)
  Plus the sprint-7a tests that build these classes before this ticket lands (the same grep at dispatch decides which do): `test/…/map/MapPlacesTest.kt` (ASV-522), `test/…/map/ShowOnMapWiringTest.kt` (ASV-524), `test/…/ui/map/MapScreenTest.kt` (ASV-523). A mechanical edit; no assertion changes.
- `test/…/testing/RoomTestDb.kt`: add `FriendshipProgress.giftLock` (exposed `internal` with `@VisibleForTesting`, `…/villagers/FriendshipProgress.kt:191`), ASV-533's `FriendshipProgress.lockFor` map and `FriendshipEditorEdits`' editor lock map to the teardown lock check ASV-525 adds, in the form ASV-525 defines. The editor map is keyed by farm and villager; `processLocks` has no villager list, so for it the check walks the map's own entries (the map is `internal`) and takes those whose farm id is one of the test's farms; no villager id is needed.

## Out of scope

- Any behaviour change: the screens already pass the write-time lookup (ASV-411, ASV-496).
- Other domains' defaulted players (Skills, Equipment, Monsters, Quests and the rest take a `ChecklistPlayer` or `playerAt`; no row).

**Files:** `…/villagers/FriendshipProgress.kt`, `…/villagers/HeartEventProgress.kt`, `…/villagers/FriendshipListModel.kt`, `…/villagers/HeartEventsModel.kt`, `…/ui/villagers/ScheduleScreen.kt`, `…/today/FarmTodayDataSource.kt`, `…/perfection/PerfectionTrackers.kt`, `…/perfection/PerfectionListModels.kt`; `…/map/MapPlaces.kt` (the read-only form); `test/…/testing/RoomTestDb.kt` (the lock list only), `test/…/testing/RoomTestDbTest.kt` (two cases); the 23 test files listed above, each by path: `test/…/villagers/HeartEventsModelRoomTest.kt`, `test/…/ui/villagers/HeartEventsScreenTest.kt`, `test/…/ui/villagers/CoopVillagersTest.kt`, `test/…/villagers/HeartEventProgressTest.kt`, `test/…/ui/villagers/FriendshipEditorScreenTest.kt`, `test/…/saveimport/SaveImportFarmStateTest.kt`, `test/…/villagers/FriendshipListModelTest.kt`, `test/…/villagers/FriendshipProgressTest.kt`, `test/…/saveimport/SaveImportApplierTest.kt`, `test/…/ui/villagers/HeartEventScreenTest.kt`, `test/…/ui/villagers/ScheduleScreenTest.kt`, `test/…/villagers/VillagerRelationshipModelTest.kt`, `test/…/perfection/PerfectionTrackersTest.kt`, `test/…/saveimport/SaveImportMappingTest.kt`, `test/…/ui/villagers/VillagerDetailScreenshotTest.kt`, `test/…/villagers/DailyResetFriendshipTest.kt`, `test/…/villagers/FriendshipRulesTest.kt`, `test/…/perfection/CoopPerfectionTest.kt`, `test/…/perfection/PerfectionListModelsTest.kt`, `test/…/ui/villagers/FriendshipScreenTest.kt`, `test/…/ui/villagers/VillagerDetailScreenTest.kt`, `test/…/ui/villagers/VillagerRelationshipCardTest.kt`, `test/…/villagers/FriendshipEditorModelTest.kt`; and `test/…/map/MapPlacesTest.kt`, `test/…/map/ShowOnMapWiringTest.kt`, `test/…/ui/map/MapScreenTest.kt` where they build the classes. No golden. About 185 lines (about 42 main; about 143 test lines changed, most a one-argument edit).

## Acceptance criteria

- [x] `grep -nE "writePlayer: suspend \(\) -> String = " app/src/main/java/com/pickledgames/stardewvalleyguide/villagers/` finds nothing. Close-out "Acceptance grep" (exit 1); CI-guarded by `WritePlayerSourceTest` (mutation 7). Ticked at the sprint-7a close from the Close-out above and CI: `build` passed on #336's head (run 48717227606).
- [x] `FriendshipProgressTest.aReadOnlyProgress_refusesAWrite`: `FriendshipProgress.readOnly(…).setSpouse("Abigail")` throws `IllegalStateException` and writes no row; its `spouseId()` reads as the full one does. `HeartEventProgressTest.aReadOnlyProgress_refusesAWrite`: the same for `setSeen`. Close-out "New tests", mutations 1 and 2. Ticked at the sprint-7a close from the Close-out above and CI: `build` passed on #336's head (run 48717227606).
- [x] Two new cases in `RoomTestDbTest` (ASV-531's class, ASV-525's lock-check cases), `aHeldGiftLock_failsTheTest` and `aHeldFriendshipLock_failsTheTest` (each releases its own lock in a `finally`, ASV-525): a test body that leaves `FriendshipProgress.giftLock`, then `FriendshipProgress.lockFor(farm, player)`, held fails at teardown naming the lock. Close-out "Lock check", mutations 4 to 6. Ticked at the sprint-7a close from the Close-out above and CI: `build` passed on #336's head (run 48717227606).
- [x] Every existing test in the 23 files and the sprint-7a map tests green with no assertion changed (the diff of each is call-site arguments only; the PR lists the files). Close-out "Test sweep" (26 files, call-site arguments only). Ticked at the sprint-7a close from the Close-out above and CI: `build` passed on #336's head (run 48717227606).
- [x] `./gradlew assembleDebug` compiles with the defaults removed (no main caller relied on them). Ticked at the sprint-7a close from the Close-out above and CI: `build` passed on #336's head (run 48717227606).
- [x] Validate command green (`.claude/sprint-config.json`). Ticked at the sprint-7a close from the Close-out above and CI: `build` passed on #336's head (run 48717227606). The sprint-7a exit demo's `master` `e764b9e3` is also green (run 48768010687).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) Ports no iOS code (backlog follow-up). | The row is an Android API hardening of DECISIONS A20. |
| (Plan) Read-only callers take `readOnly(…)` factories rather than a separate reader type. | The row's own suggestion ("a non-defaulted read-only constructor"); the fewest new types; a write through one fails loudly. |
| (Plan) Depends on ASV-536, ASV-546 and ASV-549 for test files only, and runs late in sprint 7a. | One owner per file per stage (LANES rule 1): ASV-536 edits `PerfectionTrackersTest` (14.3.5), ASV-546 `VillagerDetailScreenshotTest` (13.8.5 threshold), ASV-549 `SaveImportMappingTest` (14.1.8); this ticket is a mechanical sweep and is cheapest last. |
| (Plan) Must land in sprint 7a, before the Island lane (7b) edits `perfection/PerfectionTrackers.kt` for Golden Walnuts. | Feature-lane file list in the sprint-7 brief. |
| (Gate review) Depends on ASV-522 and ASV-524. | `map/MapPlaces.kt` (ASV-522) builds `FriendshipProgress` and `HeartEventProgress` and would compile only through the default this ticket removes; ASV-524 edits `VillagerDetailScreenTest`, one of the 23. Both land first and this ticket moves them to the read-only form. |
| (Plan) Over 70 test edits accepted in one ticket. | Moved out of 6b ASV-496 for its size; a mechanical one-argument edit, reviewed by grep and a green suite. About 170 lines, under budget. |
| (Implementer) `test/…/ui/villagers/FriendshipEditsTest.kt` (3 call sites) is in the Files, 24 + the 2 map tests = 26 test files; `ShowOnMapWiringTest` builds neither class (it goes through `MapPlaces`), so it is not edited. | Dispatch carry: the file landed with ASV-533 after the ticket was written. |
| (Implementer) The editor lock is `FriendshipEditorEdits.editLocks` (class `FriendshipEditorEdits` in `ui/villagers/FriendshipEdits.kt`, already `internal` by ASV-533); the check walks it by farm id and also adds it to the key-read fallback (`lockedMapEntries`), which a probe farm 0 would otherwise miss. | The ticket's "walk the map's own entries"; without the fallback line a held editor lock after a failed key read would go unnamed. |
| (Implementer) `readOnly(store, farmId, playerId = ProgressScope.HOST)`: the read player keeps the constructor's host default; only the write player has none. | The A20 hazard is a defaulted *write* player; a read for the host is the existing pattern, and a read-only form cannot write. |
| (Implementer) Test call sites: a source the test writes through passes its own player as the write player (`{ ProgressScope.HOST }`, `{ "p2" }`, `{ sam.pid() }`), the same player the removed default wrote; one only read moves to `readOnly` (13 sites). A source passed to a model (`FriendshipEditorModel`, `VillagerRelationshipModel`, `HeartEventsModel`'s `events::setSeen`) keeps a writer. | Mechanical, behaviour-preserving; reviewed per variable by a usage scan. |
| (Review) New `test/…/villagers/WritePlayerSourceTest.kt` (out of the Files): a source scan of `villagers/` that fails on a defaulted `writePlayer` and requires at least one declared, so CI catches mutation 7 (before, only the acceptance grep did). | PR #336 review, item 2; modelled on `NoRippleSourceTest`. |
| (Review) `RoomTestDbTest.aKeyReadFailure_stillNamesAHeldEditorLock`: a held editor lock on farm 7 is named through the key-read fallback. | PR #336 review, item 3. |
| (Implementer) `MapPlaces.villagerMapFocus` / `forageMapFocus` signatures unchanged; no caller edit. | ASV-524's note. |
| (Implementer) `FarmTodayDataSource`: only the two constructions at :86-87 change; ASV-505's `is CalendarEntry.Todo -> Unit` branch is untouched. | Re-checked on master `73f4f5f8`. |

## Close-out

- **Main:** `FriendshipProgress`, `HeartEventProgress`, `FriendshipListModel.forFarm` and `HeartEventsModel.forFarm` have no default write player. New `FriendshipProgress.readOnly(…)` and `HeartEventProgress.readOnly(…)`: every write throws `IllegalStateException("read-only …")` before it touches the store and before it takes `lockFor`; `logGift` resolves the player inside `giftLock`, which `withLock` releases on the throw. `ScheduleScreen`, `FarmTodayDataSource`, `PerfectionTrackers`, `PerfectionListModels` and `MapPlaces` read through it. `FriendshipProgress.giftLock` is `internal` + `@VisibleForTesting`. No screen and no behaviour change.
- **Lock check:** `RoomTestDb.processLocks` adds `FriendshipProgress.lockFor(farm, player)`, the global `FriendshipProgress.giftLock`, and the villager page's `FriendshipEditorEdits.editLockFor` entries of the test's farms. New `RoomTestDbTest.aHeldGiftLock_failsTheTest` and `aHeldFriendshipLock_failsTheTest` (each releases its locks in a `finally`).
- **New tests:** `FriendshipProgressTest.aReadOnlyProgress_refusesAWrite` (all seven writes refused, no row, both locks free, reads equal the full source), `HeartEventProgressTest.aReadOnlyProgress_refusesAWrite` (`setSeen`, `toggle`, `toggleIf`).
- **Co-op (A20):** the existing `CoopVillagersTest.aWriteReadsTheViewedPlayerAtWriteTime` covers "a write after a switch lands on the viewed player" (mutation below).
- **Test sweep:** 26 test files, call-site arguments only, no assertion changed (`grep -rnE "FriendshipProgress\(|HeartEventProgress\(|FriendshipListModel\.forFarm\(|HeartEventsModel\.forFarm\(" app/src/test`).
- **Acceptance grep:** `grep -nE "writePlayer: suspend \(\) -> String = " app/src/main/java/com/pickledgames/stardewvalleyguide/villagers/` finds nothing (exit 1).
- **Mutations** (each reverted):

| # | Mutation | Failing test |
|---|---|---|
| 1 | `FriendshipProgress.readOnly`'s write player returns `playerId` | `FriendshipProgressTest.aReadOnlyProgress_refusesAWrite` |
| 2 | `HeartEventProgress.readOnly`'s write player returns `playerId` | `HeartEventProgressTest.aReadOnlyProgress_refusesAWrite` |
| 3 | `VillagersNavGraph` `friendshipProgress` writes `{ playerId }` (captured) instead of `{ writePlayer(farmId) }` | `CoopVillagersTest.aWriteReadsTheViewedPlayerAtWriteTime` |
| 4 | `giftLock` line dropped from `processLocks` | `RoomTestDbTest.aHeldGiftLock_failsTheTest` |
| 5 | `FriendshipProgress.lockFor` line dropped from `processLocks` | `RoomTestDbTest.aHeldFriendshipLock_failsTheTest` |
| 6 | editor-map walk disabled | `RoomTestDbTest.aHeldFriendshipLock_failsTheTest` |
| 7 | `HeartEventProgress`'s `= { playerId }` default restored | `WritePlayerSourceTest.noVillagerSourceDefaultsItsWritePlayer`; the acceptance grep also finds `HeartEventProgress.kt:27` (exit 0) |
| 8 | editor map dropped from the `lockedMapEntries` fallback | `RoomTestDbTest.aKeyReadFailure_stillNamesAHeldEditorLock` |

Mutations 1-4 ran in one Gradle run (56 tests, exactly those 4 failed); 5 and 6 each alone (19 tests, 1 failed).

