# ASV-632: Give the debug shell's one-second first-farm wait a test seam (BACKLOG 16.4.3)

| Status | Layer | Depends on |
|--------|-------|------------|
| done (#402) | infra | ASV-604 (last of the `ShellActivity.kt` chain 622 → 625 → 604), ASV-631 (`docs/parity/PROCESS.md`) |

**Parity row:** `docs/parity/MATRIX.md` → none (test health)
**iOS reference (at `034ccf35`):** none

## Scope

- `app/src/debug/java/com/pickledgames/stardewvalleyguide/ui/shell/ShellActivity.kt`: `firstFarmName` waits `FIRST_FARM_TIMEOUT_MS` (1 000 ms of real time), which a slow runner misses. Read the bound from a companion `@VisibleForTesting var` that defaults to 1 000, as `backdropPrewarm` is a seam. The app's behaviour is unchanged.
- `app/src/testDebug/java/com/pickledgames/stardewvalleyguide/ui/shell/ShellActivityTest.kt`: `aShellRecreatedOnAFarmlessDatabase_makesTheFirstFarm_andDrawsItsLineInItsFirstFrame` sets a long bound (30 000 ms) and restores it after. Any test that asserts the bound itself keeps 1 000.
- `docs/parity/PROCESS.md`: remove the 16.4.3 row.

Added by the orchestrator (test clean-up from CI and earlier reviews):

- **A. Races seen in CI.** `FarmRepositoryRefreshTest` reads its main-task count before the insert or delete it holds; `GoalPlannerModelTest` reads its gate before it counts the load.
- **B. Review notes.** `RoomTestDb` teardown (a line when it gives up waiting, a test dispatcher's `runCurrent`, each step in its own `try`); `CoopPlayersTest` latch timeout and import order; a stale `ShowOnMapWiringTest` comment; the 15.20 leaker named in ASV-631; `ProcessLockCoverageTest` skips string literals and sees `MutableMap` lock maps; the Skull Cavern race gate, failed-write cases, picker assertion and comments; `FarmStore`'s KDoc; stale "until S8" comments; a `TodayRoute` test with Pro, a goal and a viewed farmhand.
- **C. Check-off sounds.** A defaulted `sounds` parameter on `CheckSoundPlayer.create`; a sound still playing is not started again (**the one change to app behaviour**); `ShellServices` lifecycle tests; a Decisions row in ASV-604 on the sound files.

## Out of scope

- Changing the production bound or the start-up order.

**Files:** the three above; `app/src/main/…/checkoff/CheckSoundPlayer.kt`, `ui/shell/ShellServices.kt`, `farm/FarmStore.kt` (comment); tests `FarmRepositoryRefreshTest`, `GoalPlannerModelTest`, `RoomTestDb`, `RoomTestDbTest`, `CoopPlayersTest`, `ShowOnMapWiringTest`, `ProcessLockCoverageTest`, `SkullCavernProgressTest`, `SkullCavernScreenTest`, `TodayGoalsTest`, `CheckSoundPlayerTest`, `AnimalChoresModelTest`, `ShellServicesTest` (new), and comments in `VolcanoScreenTest`, `FinderAndPrepScreenTest`, `FloorBrowserAndTreasureScreenTest`, `ForgeAndSecretAreasScreenTest`, `ShopsListModelTest`, `IslandTraderScreenTest`, `IslandRootScreenTest`, `MachinesProgressTest`; tickets ASV-604 and ASV-631. About 600 lines.

## Acceptance criteria

- [x] With a temporary 2 s delay in the first-farm step, the named test passes with the seam set and fails without it (recorded, then reverted).
- [x] `ShellActivityTest` passes; the default is 1 000 ms.
- [x] Validate command green (`.claude/sprint-config.json`): CI run 51476596258 passed on `b5b06527`, the head merged as #402 (ticked at the sprint close).

## Decisions taken by agents

| Decision | Why |
|---|---|
| A seam, not a longer production wait. | The 1 s bound keeps start-up far from an ANR (ASV-346). |
| The orchestrator widened the ticket to the A–C clean-up above. | One pull request for small test fixes from CI and reviews. |
| "Still playing" is the file's length, at least 100 ms (`check.m4a` is 32 ms, `uncheck.m4a` 463 ms, by `afinfo`). The window is not extended by an ignored call. | `SoundPool` reports no playing state; 32 ms is under a device's output latency. |
| `ShellServices` takes a defaulted `launches: LaunchCounter`. | The process's counter counts once per JVM, so a test cannot see the count without its own. |
| The 16.4.3 PROCESS row is removed. | The named test no longer depends on the 1 s bound. |

## Close-out

Each new or changed test was seen to fail with the code broken (or the race restored) by a temporary edit, then reverted.

| Break | Failed |
|---|---|
| Refresh tests: counter read inside the hold, after a 1.5 s delay | both cases (`a refresh appended it…`, `a refresh removed B…`); with the fix and the same delay they pass |
| `GoalPlannerModel` `collectLatest` → `collect` | `aSupersededLoadIsDropped`; with the old gate order and a 200 ms delay the same broken model passes |
| Give-up line removed; `runCurrent` removed; wait and drain in one `try` | the three new `RoomTestDbTest` cases |
| Old comment regex, `ConcurrentHashMap` only | `theScanSeesTypedMapsAndSkipsStringsAndComments` |
| No lock in `update` | `twoKitChangesOnTwoThreadsBothLand` |
| `update`, then `clear`, split into two transactions | `aFailedLuckWriteLeavesTheOldTierAndKit` |
| Menu placed 30 px lower | `theLuckPickerListsTheFiveLabelsAndStaysInTheWindow` |
| `TodayRoute` without `player = player`, then without `isPro = …` | `theRouteShowsAndTicksTheViewedFarmhandsGoalItemsWithPro` |
| No playing window | `aSoundStillPlayingIsNotStartedAgain`, `markAllPettedSoundsOnce` |
| `create`'s ringer check always true | `theShippedPlayerIsSilentWhenMutedOrTheRingerIsNotNormal` |
| No release on destroy; collect without `repeatOnLifecycle`; a new `LaunchCounter` per activity; `session = 0` | the four `ShellServicesTest` cases |
| 2 s delay in the first-farm step, seam line removed from the test | `aShellRecreatedOnAFarmlessDatabase…`; with the seam and the delay it passes |
| Review round 1: the `changed` guard removed; the uncheck window 462 ms; the gate's query altered; 2 s delay without the seam lines | `aWriteThatChangesNothingIsSilent`, `aSoundStillPlayingIsNotStartedAgain`, `twoKitChangesOnTwoThreadsBothLand`, both re-creation cases; with the seam and the delay those two pass |

`theAppsFirstFarmBoundIsOneSecond` pins the default.

Validate command: not run in full locally (the Mac is shared); CI runs it, so that box stays unticked.
