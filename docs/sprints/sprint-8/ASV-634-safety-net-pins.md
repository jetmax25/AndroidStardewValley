# ASV-634: Add the missing safety-net tests: lock maps, the to-do link and More's loading bar (BACKLOG 16.4.4, 15.24, 15.10)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → none (test health)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift`: `addToTodoLink(for:)` (about 1360-1367) and `todoLink(entityId:)` (about 1372-1379)

`…/` = `app/src/main/java/com/pickledgames/stardewvalleyguide/`, `test/…/` = `app/src/test/java/com/pickledgames/stardewvalleyguide/`.

## Scope

- **16.4.4.** New `test/…/testing/ProcessLockCoverageTest.kt`: scan `app/src/main/java` for `ConcurrentHashMap<…, Mutex>` declarations (18 files today) and assert that for each file, a class or object declared in it appears as `X::class.java` in `RoomTestDb.processLocks` (`test/…/testing/RoomTestDb.kt`, read as text, not edited). The failure names the file. Fail too if the scan finds none.
- **15.24.** `test/…/notes/TodoLinkTest.kt`: after the switch to farm B, a change on farm A must not reach B's link: the emissions stay `[null, false, true, false]`, then adding on B gives `[null, false, true, false, true]`. `…/notes/TodoLink.kt` KDoc: cite both iOS functions above, and change "(A14)" to "(A13)" on the farm-id key (here and in the test's comment). `test/…/quests/QuestDetailModelTest.kt`: remove or replace the `assertTrue` calls that repeat the predicate just awaited (`assertTrue(model.awaitState { it.isDone }.isDone)`, `assertTrue(done.isDone)`, `…{ it.canStart }.canStart`), keeping the await.
- **15.10.** New `test/…/ui/more/MoreRouteLoadingTest.kt`: host `moreDestinations` in a `NavHost` with a `GuideData` whose `ioDispatcher` holds its tasks; assert the "More" heading shows and `MoreTags.ROOT` does not; release; the list shows.

## Out of scope

- Global (non-map) mutexes. Editing `MoreScreenTest` (ASV-605 does) or `MoreRoutes.kt`.

**Files:** new `test/…/testing/ProcessLockCoverageTest.kt`, `test/…/ui/more/MoreRouteLoadingTest.kt`; edited `…/notes/TodoLink.kt` (KDoc only), `test/…/notes/TodoLinkTest.kt`, `test/…/quests/QuestDetailModelTest.kt`. About 180 lines.

## Acceptance criteria

- [ ] `ProcessLockCoverageTest` passes, and fails naming the file when one existing `mapLock` line is removed (recorded, then reverted).
- [ ] `TodoLinkTest.currentFarm_isNullWithNoFarm_andFollowsAFarmSwitch` has the A-after-B step and fails with `flatMapLatest` replaced by `flatMapMerge` in `TodoLink.currentFarm` (recorded).
- [ ] `MoreRouteLoadingTest.theBarDrawsBeforeTheAttributionsLoad` fails when the route draws nothing until the attributions load (recorded).
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| A source scan, not reflection over every class. | Cheap, and it names the file. |

## Close-out

(Implementer fills.)
