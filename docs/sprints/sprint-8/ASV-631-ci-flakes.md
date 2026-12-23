# ASV-631: Fix three known test flakes: Achievements' database-closed error, the added-player read and the focused-map route (BACKLOG 15.20, 16.4.1, 16.4.2)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | infra | — |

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

- [ ] 15.20: the leak is reproduced by a recorded command or a temporary gate (the leaking test named in Close-out), and the same reproduction passes after the fix. If it cannot be reproduced, close-out says so, the PROCESS row stays, and the box is not ticked.
- [ ] `CoopPlayersTest` passes 20 runs in a row; with the roster publish removed from `CoopPlayers.addPlayer` the named case fails (recorded, then reverted).
- [ ] `ShowOnMapWiringTest` passes 20 runs in a row; a wrong expected route fails with both routes printed (recorded, then reverted).
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| 16.4.2 is hardened, not declared fixed. | No failure has captured its routes. |

## Close-out

(Implementer fills.)
