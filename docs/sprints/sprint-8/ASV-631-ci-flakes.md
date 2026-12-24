# ASV-631: Fix three known test flakes: Achievements' database-closed error, the added-player read and the focused-map route (BACKLOG 15.20, 16.4.1, 16.4.2)

| Status | Layer | Depends on |
|--------|-------|------------|
| done (#389) | infra | — |

**Parity row:** `docs/parity/MATRIX.md` → none (test health)
**iOS reference (at `034ccf35`):** none

`…/` = `app/src/main/java/com/pickledgames/stardewvalleyguide/`, `test/…/` = `app/src/test/java/com/pickledgames/stardewvalleyguide/`.

## Scope

- **15.20.** `AchievementsScreenTest.theListAndAPageAboveIt_shareTheGroupsOneHolder` failed once with `UncaughtExceptionsBeforeTest`: "Database is closed" from `NextBestStepFeed` (`…/perfection/NextBestStep.kt:207`, `store.progressByDomain`), collected by a `PerfectionSource` scope that outlived its test's `RoomTestDb`. That exception type means an **earlier** test in the same JVM may be the leaker. Find it first: check every test that builds a `PerfectionSource` or hosts Perfection (`PerfectionRoutes.kt` builds it in a holder's scope), and every `FarmStore` there built without `room.io` (its queries run on `Dispatchers.IO`, which teardown does not drain). Fix the leaking test (scope from `room.scope()`, `room.io`, or destroy the activity before the database closes). Product code is not changed; if only product code can fix it, stop and report.
- **16.4.1.** `CoopPlayersTest.testAddingTheViewedPlayerHereIsReadAtOnce` (`test/…/farm/CoopPlayersTest.kt`): warm `coop.viewedPlayer()` deterministically before the add (for example add and view another farmhand, await that emission, view the host again, then store the absent id), keeping the immediate `assertEquals` with no wait after `addPlayer`.
- **16.4.2.** `ShowOnMapWiringTest.assertOnFocusedMap` (`test/…/map/ShowOnMapWiringTest.kt`) reads the route as soon as a map scroll exists. Wait until `route()` equals the expected route, and on timeout fail with both routes in the message. The route must still match exactly. The cause is not proven.
- `docs/parity/PROCESS.md` "Known CI flakes": remove the 15.20 and 16.4.1 rows; keep the 16.4.2 row, noting the new message.

## Out of scope

- 16.4.3 (ASV-632). Any product behaviour.

**Files:** edited `test/…/ui/achievements/AchievementsScreenTest.kt` (or the leaking test file, named in the PR), `test/…/farm/CoopPlayersTest.kt`, `test/…/map/ShowOnMapWiringTest.kt`, `docs/parity/PROCESS.md`. About 80 lines.

## Acceptance criteria

- [x] 15.20: the leak is reproduced by a recorded command or a temporary gate (the leaking test named in Close-out), and the same reproduction passes after the fix. If it cannot be reproduced, close-out says so, the PROCESS row stays, and the box is not ticked.
- [x] `CoopPlayersTest` passes 20 runs in a row; with the roster publish removed from `CoopPlayers.addPlayer` the named case fails (recorded, then reverted).
- [x] `ShowOnMapWiringTest` passes 20 runs in a row; a wrong expected route fails with both routes printed (recorded, then reverted).
- [x] Validate command green (`.claude/sprint-config.json`): CI run 51410597195 passed on `45d2f461`, the head merged as #389 (ticked at the sprint close).

## Decisions taken by agents

| Decision | Why |
|---|---|
| 16.4.2: the cause was captured (20 repeats, 5 failed), so the test now also waits for the page's own focus (`ForageFocusHolder`) before the last tap. The PROCESS row stays, rewritten. | The new timeout message showed the old farm's pin: the old "Show on map" button stays drawn until the page re-reads, so waiting for the route alone cannot help. |
| `test/…/testing/RoomTestDb.kt` (outside the Files line): teardown waits, up to 5 s without failing, for the cancelled scopes before closing the database. | 15.20's crash is a coroutine on `Dispatchers.IO` that passed its last cancellation check before teardown cancelled it. Any `room.scope()` Perfection source that ends before its next-step feed subscribes can be that leaker, so the fix is in the rule, not in one test. |
| `CoopPlayersTest`'s case holds Room's thread across the add, with a service whose writes run on the calling thread. | Warm-up alone let Room's re-query deliver the player, and the case passed with the publish removed. |
| 16.4.1's PROCESS row is removed along with 15.20's. | Both are fixed and proven. |

## Close-out

Commands ran with `--tests` filters on `testDebugUnitTest`. Gates and repeat suites were temporary and are not committed.

**15.20 leaker.** A `PerfectionSource` in a `room.scope()` whose test ends before `NextBestStepFeed` has subscribed (the source shares `nextBestStep` eagerly, and `PerfectionListModelsTest`, `PerfectionSourceListTrackersTest`, `PerfectionSourceTest` and `NextBestStepTest` build such sources). Which one ran before the CI failure was not known here.
- Added later (ASV-632, from a later review round; not re-run there): `PerfectionListModelsTest` is the 15.20 leaker.
- Gate: a latch in `NextBestStepFeed.state` just before `progressByDomain`; a three-test class (`runTest {}`; a source on `room.scope()` that ends while the latch is held; release after teardown, then `runTest {}`).
- Before: failed 2 of 2 with `UncaughtExceptionsBeforeTest`, suppressed `IllegalStateException: Database is closed` at `FarmStore.progressByDomain` / `NextBestStep.kt`. After: passed 2 of 2.
- A second leak: `PerfectionScreenTest.aPageRedrawn_afterItsGroupEntryIsDestroyed_neverReadsThatEntryAgain` never cleared its stand-in ViewModel store, so its holder's feed was still active after the database closed. With a latch on `Festivals.json` it logged the same `Database is closed` (caught by the holder, so no crash). The test now clears the store.

**16.4.1.** 20 repeats of the class in one JVM: 340 of 340. With `publish(farmId)` removed from `CoopPlayers.addPlayer`: `Dana, not a stale host expected:<[player-added-here]> but was:<[]>`.

**16.4.2.** With one expected route made wrong: `timed out waiting for the route: expected <…pin=location:wrong…>, was <…pin=location:trailer…>`.
- 20 repeats before the focus wait: `theItemFocusIsReadOncePerFarmId` failed 5 of 20 (`expected <…forage:backwoods:common-mushroom…>, was <…forage:secret-woods:common-mushroom…>`).
- Gate: 4 s sleep in `ForageFocusHolder` for farm 2. Without the focus wait it failed with that message; with it, passed.
- 20 repeats after: 100 of 100.

**Validate command:** not run locally (the Mac is loaded); CI runs it.
