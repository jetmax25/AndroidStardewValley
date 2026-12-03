# ASV-495: Give the import one transaction to write in: `FarmStore.applyImport` and its guarded writes

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | S6a-ASV-401 (`FarmDao.updateContextAtomically`, the farm row's one write path), S6a-ASV-405 (`FarmStore.kt` order; the tombstone guard in `FarmStore`'s write) |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** `StardewValleyGuide/StardewValleyGuide/SwiftData/SaveImportApplier.swift` (class doc 24-47: all or nothing, sets never toggles; `apply(_:categories:to:…)` 72-139: one save, `context.rollback()` on a throw at 134); the staged store keeps the roster tombstone (`StardewValleyGuide/StardewValleyGuide/SwiftData/SDTrackerProgressService.swift:237, 241`, the `TrackerProgress.swift:222-229` rule S6a-ASV-405 ports into `FarmStore`'s write).

Split out of ASV-478 at the round-3 plan review of #204 (finding 3): the transaction seam and its four Android race and guard tests drive a hand-written block, so they need no applier. ASV-478 then writes every category through this seam.

## Scope

- `…/farm/FarmStore.kt` (after S6a-ASV-405): `suspend fun applyImport(farmId: Long, block: ImportWrites.() -> Unit)` runs `block` on `io` inside **one `TrackerProgressDao.inTransaction`** (`database/TrackerProgressDao.kt` about 97-99, blocking; rows through `writeSlots` about 54-78). `ImportWrites` exposes `setCompleted`, `setValue`, `setText` (each with a `playerId`, default `ProgressScope.HOST`), `updateContext { ctx -> … }` and one blocking read, `rows(domain, playerId = ProgressScope.HOST): Map<String, TrackerSlots>`, over S6a-ASV-405's non-suspend `TrackerProgressDao.rowsOfDomainNow` on the transaction's connection (so it sees the block's own earlier writes; ASV-480 reads the roster through it):
  - `updateContext` calls S6a-ASV-401's `FarmDao.updateContextAtomically` **inside** the open transaction, on the same thread, so it joins it as a nested transaction and its `ctx` is read fresh on the transaction's connection. Room has one writer connection, so while the import's transaction is open every other farm-row write (a Farm Settings step, Next day, the co-op player count) and every other tracker write (`writeSlots`) waits for it: each lands wholly before or wholly after the import. There is no separate lock (S6a-ASV-401's Decisions: a Room `@Transaction`, not a `Mutex`).
  - The three row writers go through the same guarded write as `FarmStore`'s private `write` (the `writeSlots` change lambda that keeps a `coopPlayer` tombstone, S6a-ASV-405), so an import can never clear a removed player's tombstone, as iOS's staged store keeps it.
  - A test-only seam lets a test make one write throw, and a test gate can pause the block at a named point.
  - `saveimport/` never touches the DAOs itself.
- **Every race test here builds its second writer's `FarmStore` with `io = Dispatchers.IO` (or over a database the test opens itself), never with `io = RoomTestDb.io`**: that executor is one thread (`test/…/testing/RoomTestDb.kt` about 48-71), so a second write queued on it waits behind the gated block whatever the code does, and the mutation could never show (sprint-6a LANES rule 2).

## Out of scope

- The applier and every category's writes (ASV-478, ASV-485, ASV-480). No feature progress file changes.

**Files:** `…/farm/FarmStore.kt` (`applyImport`, `ImportWrites`); new `test/…/farm/FarmStoreApplyImportTest.kt`. About 300 lines.

## Acceptance criteria

- [ ] **All or nothing:** `FarmStoreApplyImportTest.aThrowOnTheLastWriteLeavesTheFarmAsItWas`: a block writes the context, a fish row and a hearts row, then the seam throws on its last write; every row and the context read back unchanged. Recorded: with the block run outside `inTransaction` the test fails (the earlier rows stay).
- [ ] **Row race:** `anApplyAndAScreenTickOnTwoThreadsEndInASerialOrder`: the block sets fish `(O)128` caught, pauses at the gate, then sets fish `(O)129` caught. While the gate is held a `FarmStore.toggleCompleted(farmId, "fish", "(O)129")` (the screen's tick, `FishingModel.toggle`'s path) is started on `Dispatchers.IO`; the test waits up to 2 s and **asserts the toggle has not finished**, then releases the gate. Real code: the toggle runs after the commit, so `(O)128` is caught and `(O)129` is **uncaught** (the toggle flipped the import's write). Mutation that must fail, recorded: with the block run outside `inTransaction` the toggle finishes while the gate is held (the "not finished" assertion fails) and `(O)129` ends **caught** (the import's later write overwrote the tick).
- [ ] **Context race:** `aSettingsStepDuringAnImportKeepsBoth`: the block's `updateContext { it.copy(day = 17, season = SUMMER, year = 3) }` reads its `ctx`, pauses at the gate, then writes. A Farm Settings write of a column the import never writes, `FarmStore.updateContext(farmId) { it.copy(gingerIslandUnlocked = true) }`, is started on `Dispatchers.IO`; the test waits up to 2 s, then releases the gate. Real code: the step cannot finish while the transaction is open, so it runs after the commit; the end state has the import's date **and** `gingerIslandUnlocked = true`. Mutation that must fail, recorded: the block writes the context from a read taken **before** `inTransaction` opens, with the gate between that read and the transaction; the step finishes in the gap and the import's write puts `gingerIslandUnlocked` back to false.
- [ ] **Tombstone:** `anImportNeverClearsARemovedPlayersTombstone`: a `coopPlayer` row tombstoned by S6a-405's `removePlayer`, then an apply whose block calls `setCompleted(false)` and `setText` on that row through `ImportWrites`; the row stays tombstoned. Fails when `ImportWrites` writes with a plain `writeSlots` change (recorded).
- [ ] **Read inside the block:** `aReadInsideTheBlockSeesItsOwnEarlierWrite`: a block that `setText`s a `coopPlayer` row and then calls `rows("coopPlayer")` sees that row; a second test thread reading through `FarmStore` before the commit does not (it waits or sees the old state). Fails if `rows` reads through a Flow or another connection (record how).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) The seam and its four tests are their own ticket, ahead of the applier. | Plan review of #204 (round 3, finding 3): each test drives a hand-written block, so none needs the applier; ASV-478 drops to about 500 lines. |
| (Planning) The row race toggles a fish the block writes after the gate, and asserts the toggle is still waiting while the gate is held. | Round 3, finding 1: toggling the fish written before the gate ends the same way with or without the transaction. |
| (Planning) The context race steps `gingerIslandUnlocked`, a column the import never writes. | Round 3 (non-blocking): stepping the day only pinned an order; a column the import leaves alone pins "keeps both". |

## Close-out

(Implementer fills.)
