# ASV-590: Add the Cave Guide's three process-wide locks to the teardown lock check

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | infra | S7a-ASV-534 (`test/…/testing/RoomTestDb.kt`, `test/…/testing/RoomTestDbTest.kt`: the last sprint-7a writer of both, after S7a-ASV-525's check and S7a-ASV-535's maps), ASV-562 (`caveguide/MinesProgress.kt`: `MinesProgress.lockFor`), ASV-568 (`caveguide/MinesPrepChecklist.kt`: `MinesPrepChecklist.lockFor`), ASV-572 (`caveguide/SkullCavernProgress.kt`: `SkullCavernProgress.lockFor`) |

**Backlog:** none (found at the sprint-7b gate review: sprint 7b adds process-wide locks that S7a-ASV-525's list does not know).
**Parity row:** — (test infrastructure)
**iOS reference (at `034ccf35`):** none (test infrastructure of the Android suite).

## Scope

- Sprint 7b adds three process-wide per-farm lock maps, each a `companion object` map of `Mutex` with an `internal` `lockFor(farmId)`:
  - `MinesProgress.lockFor` (ASV-562: `stepDeepestFloor`'s read-modify-write);
  - `MinesPrepChecklist.lockFor` (ASV-568: the prep list's writes and its day-advance clear);
  - `SkullCavernProgress.lockFor` (ASV-572: the kit and luck writes).
- `test/…/testing/RoomTestDb.kt`: add the three to `processLocks(farmIds, playerIds)`, the one list S7a-ASV-525 defines, one line each, keyed by the test's farm ids as the other per-farm maps are.
- `test/…/testing/RoomTestDbTest.kt`: one held-lock case per map, in the form of S7a-ASV-535's `aHeldChecklistSourceLock_failsTheTest`.

## Out of scope

- Any change to the three lock maps themselves (their tickets own them).
- Any other sprint-7b store: the Volcano, secret-area and island toggles are one-row transactions with no lock (ASV-575, ASV-580; LANES rule 2).

**Files:** `test/…/testing/RoomTestDb.kt` (three list lines), `test/…/testing/RoomTestDbTest.kt` (three cases), `docs/sprints/BACKLOG.md` (section 15: a row per allow-list entry it adds). No main code, no golden. About 60 lines.

## Acceptance criteria

- [ ] `RoomTestDbTest.aHeldMinesProgressLock_failsTheTest`: a test body that leaves `MinesProgress.lockFor(farm)` held fails at teardown naming it, and the database is closed anyway.
- [ ] `RoomTestDbTest.aHeldMinesPrepLock_failsTheTest`: the same for `MinesPrepChecklist.lockFor(farm)`.
- [ ] `RoomTestDbTest.aHeldSkullCavernLock_failsTheTest`: the same for `SkullCavernProgress.lockFor(farm)`.
- [ ] The full suite passes with the three maps on the list. This ticket edits no test file outside **Files**: a failure is listed on S7a-ASV-525's allow-list (lock name and key) with a BACKLOG row, and only for tests of 7b tickets already merged, each named in its PR.
- [ ] Each of the three cases releases its own lock in a `finally` (S7a-ASV-525).
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Gate review) One small ticket after S7a-ASV-534 instead of three edits inside ASV-562, 568 and 572. | `RoomTestDb.kt` is a single-writer hotspot chained S7a-ASV-531 → 525 → 535 → 534. Three 7b tickets joining that chain would order the Cave lane behind sprint 7a's last co-op ticket; one ticket at the end keeps the lane free. |
| (Plan) Ports 0 iOS lines. | Android test infrastructure. |

## Close-out

(Implementer fills.)
