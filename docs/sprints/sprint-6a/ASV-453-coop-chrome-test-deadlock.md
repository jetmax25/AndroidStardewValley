# ASV-453: Stop CoopChromeTest deadlocking on the co-op lock

| Status | Layer | Depends on |
|--------|-------|------------|
| done | logic | — |

**Origin:** an orchestrator-created sprint-6a follow-up to ASV-407, added mid-sprint. CI runs hung for 45 minutes on this test; an investigation reproduced the hang 2 times in 3 full local runs.
**Parity row:** — (test only)
**iOS reference:** — (the iOS `CoopChromeTests` port is unchanged in what it asserts)

## Problem

- `test/…/ui/shell/CoopChromeTest.kt`, `testRosterEditsAndSwitchesNeverFireACheckOffOrAMilestone` (ASV-407), can deadlock:
  1. `choose(id)` taps the switcher row; the screen runs `launchEdit { switchPlayer }` on Main (the Robolectric test thread) inside `NonCancellable`.
  2. `CoopPlayers.setViewedPlayer` takes `CoopPlayers.lockFor(farmId)`, sets the preference, then `publish(farmId)` reads Room and resumes on Main before it unlocks.
  3. The test's `waitUntil { viewedId() == HOST }` becomes true as soon as the preference is set, while the lock is still held.
  4. The next `runBlocking { coop.removePlayer(...) }` blocks Main waiting for the lock; the lock holder needs Main to finish. Deadlock, with no timeout, so CI hangs until its job limit.
- The other tests that call `choose()` and then block on the store or the co-op lock have the same window.

## Scope

- `test/…/ui/shell/CoopChromeTest.kt` only:
  - `choose()` returns only once `CoopPlayers.lockFor(home)` is unlocked (`compose.waitUntil`, which lets Main run).
  - Every `runBlocking` call into the store or the co-op players goes through `timed { }` (`runBlocking { withTimeout(TIMEOUT) { … } }`): `addBen`, `viewedId`, the add/rename/remove calls, and the store reads and writes.
  - An `@After` waits until the co-op lock is free (as `TodayTodosTest`'s to-do lock wait), so a stranded switch cannot hang the next test.

## Out of scope

- `CoopPlayers` (`farm/CoopPlayers.kt`) and the switcher's production code: the lock held across `publish` is correct; only the test blocked the thread the holder needs.
- Other test classes that block the main thread on a lock.

**Files:** `test/…/ui/shell/CoopChromeTest.kt`, this ticket.

## Acceptance criteria

- [x] `CoopChromeTest` passes 10 times in a row with `--rerun`.
- [x] With the `choose()` lock wait removed, the test fails with a timeout instead of hanging (recorded in the Close-out; the wait is restored).
- [x] `ui.shell.*` tests and `lintDebug` green locally (4 GB heap).
- [x] CI green on the PR head. (Ticked when CI is green.) **Close-out:** CI `build` green on PR #247's head `85a5f2b1` (the full validate command on Linux).

## Decisions taken by agents

| Decision | Why |
|---|---|
| One `timed { }` helper wraps every blocking store or co-op call in the file, not only the four named calls. | Any blocking call made while a switch holds the lock (or a store write waits on Main) has the same hang; a timeout turns a hung CI job into a failing test with a stack trace. |
| The fix is test-only; `setViewedPlayer` still publishes under the lock. | The lock orders the preference write and its publish against roster writes; releasing it early would let a removal publish between them. The deadlock exists only because the test blocks Main. |
| `choose(id, viewing)` waits until the lock is free **and** the farm views `viewing` (the progress id `id` resolves to: the host's is `ProgressScope.HOST`), not on the lock alone as first briefed. | The lock alone has a second window: after the click the lock can still be free, before the switch coroutine has taken it (seen in a verification run, below). The viewed id alone has step 3's window. Both together hold only after the switch is done: the preference is set on Main under the lock, so it cannot change while the check runs on Main. |

## Close-out

Files: `test/…/ui/shell/CoopChromeTest.kt` (`timed { }` helper for every blocking store or co-op call; `choose(id, viewing)` returns once the switch is done; `@After` waits for the co-op lock), this ticket.

Verification (local Mac, 4 GB heap):

- First fix as briefed (`choose()` waits on the lock only): run 1 and 2 green, run 3 failed: `TimeoutCancellationException` after 30 s in `removePlayer` (`CoopPlayers.rosterWrite`) from `testRosterEditsAndSwitchesNeverFireACheckOffOrAMilestone` — the lock check passed before the switch took the lock. The timeout turned the hang into a failure, as intended; the wait was then tightened (Decisions).
- Final fix: `CoopChromeTest` with `--rerun` 10 times in a row: 10/10 green (5 tests each).
- With the `choose()` wait removed: runs 1–5 green, run 6 failed in 35.9 s with `TimeoutCancellationException: Timed out waiting for 30000 ms` at `CoopPlayers.rosterWrite` ← `CoopChromeTest` `removePlayer` call — a timeout, not a hang. The wait was restored.
- `ui.shell.*` tests (`--rerun`): 69 tests, 0 failures. `lintDebug`: green (no new errors over the baseline).
