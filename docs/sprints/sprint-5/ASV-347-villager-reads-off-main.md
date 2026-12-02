# ASV-347: Load the villager gifts off the main thread and read heart events in one query

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-344 (`ui/villagers` lane order) |

**Backlog:** `docs/sprints/BACKLOG.md` 10.2.1 and the heart-events half of 10.2.5 (deleted from the backlog by the sprint-5 plan); the friendship models' per-villager flows (10.2.5's other half) stay in BACKLOG as 10.2.8.
**Parity row:** — (performance on ticked Villagers rows)
**iOS reference (at `034ccf35`):** none needed (no behaviour change).

## Scope

- 10.2.1: `villagers/GiftModels.kt` `GiftsModel.load` maps about 16k gift rows on its caller's dispatcher, and `ui/villagers/VillagerDetailScreen.kt:128` calls it from `produceState` on the main thread on every visit: move the `withContext(Dispatchers.Default)` into `GiftsModel.load` and keep the loaded model across visits (one per `GuideData`, e.g. memoised in the loader's scope).
- 10.2.5: `villagers/HeartEventsModel.kt:239` `forFarm` opens about 70 Room observers (one per villager); read every villager's hearts and seen events with one query per screen, and let `HeartEventProgress` write through `FarmStore.toggleCompleted` instead of its own `Mutex` if that keeps the lock test meaningful (A14: if the lock stays, its test stays).

## Out of scope

- Behaviour changes: every villager test and golden stays as is.

## Acceptance criteria

- [x] `GiftsModelTest`: `load` called on `Dispatchers.Main` (Robolectric main looper) does its mapping off it (assert the thread inside the mapping seam); a second visit reuses the model.
- [x] `HeartEventsModelTest`: opening the Heart Events list registers one Room observer (count through `InvalidationTracker`), not one per villager; results unchanged.
- [x] Validate command green; no golden changes.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The Room-backed criteria live in new `test/…/villagers/HeartEventsModelRoomTest.kt` and `test/…/villagers/GiftsModelTest.kt`, not in `HeartEventsModelTest` / `GiftModelsTest`. | Those two run on plain JUnit with fakes; the new cases need Robolectric (main looper) and `RoomTestDb`, and moving 35 plain tests onto Robolectric only slows them. |
| "One Room observer" is counted per table through `InvalidationTracker`'s observed-table counts (reflection: Room 2.8.5 has no public count): one on `tracker_progress`, plus one on `Farm` for Ginger Island. A control test shows the old per-villager wiring held more observers than there are villagers with events. | The island lives on the farm row, another table; folding it into the tracker query would join two tables for no gain. Hearts, spouse and seen events, the per-villager part, are the one query. |
| Files outside the Files line: `database/TrackerProgressDao.kt` (`observeDomains`, one `IN` query, no schema change) and `farm/FarmStore.kt` (`progressByDomain`, `toggleCompletedIf`). | One query for three domains needs a DAO query and a store method; the conditional toggle reads, checks and writes in one transaction. LANES gave `FarmStore.kt` to ASV-333, merged as `6d0a2276`. |
| `HeartEventProgress.toggle` drops its `Mutex` for `FarmStore.toggleCompletedIf`; new `toggleIf(eventId, allow)`. The lock is now `@Transaction` on `TrackerProgressDao.writeSlots`, which reads, checks and writes the row in one transaction. | This is the ticket's option. `twoTogglesOnTwoThreadsEndWhereTheyBegan` holds the lock to account: a 2-thread io and a query callback that holds both row reads, as ASV-333's `twoFirstFarmInsertsAtOnce_makeOneFarm` does. With `@Transaction` removed, both toggles insert and the second breaks the unique index (review round 1 of #192: the single-thread `room.io` tests could not fail without it). `twoConcurrentTogglesEndWhereTheyBegan` covers a separate read and write. |
| `HeartEventsModel.toggle` checks the gate on the seen flag read inside the write (`toggleIf`'s `allow`), the spouse and island from a fresh `state.first()`; the old 7-argument constructor stays as the test seam, marked `@VisibleForTesting` (it reads `seenIds` afresh, then `setSeen`). | "A double tap acts on a fresh read": two taps begun before either wrote now flip the event twice; deciding from the drawn row wrote "seen" twice. Keeping the constructor leaves every villager test unchanged. |
| `GiftsModel.load` keeps one load (`Deferred`) per `GuideData` in a `WeakHashMap` under `synchronized`, started in the loader's own scope on `Dispatchers.Default` before it builds; the caller only awaits it. An `internal` overload takes the dispatcher and the mapping as seams. A failed build is started again on the next call. | `GuideData`'s own cache is private; a weak key lets a test's `GuideData` go. CI round 1 (#192, run 46974050106, cancelled at 45 min) used a `Mutex` held across `withContext`: the unlock waited on the caller's dispatcher, and a disposed screen's main looper never ran again, so the lock stayed held and every later villager page hung (two `ShellActivityTest` timeouts, then the hang). The build now runs where nothing the next page waits on depends on the caller. |
| `VillagerDetailScreen.kt` is not edited. | Its `produceState` keeps calling `GiftsModel.load`, which now moves the mapping off the main thread itself and returns the kept model on later visits. |

## Close-out

- `…/villagers/GiftModels.kt`: `GiftsModel.load` builds on `Dispatchers.Default` in the loader's scope and keeps the load per `GuideData` (`WeakHashMap<GuideData, Deferred>` under `synchronized`); `build` is the mapping seam.
- `…/villagers/HeartEventsModel.kt`: `forFarm` reads seen events, hearts and the spouse with one `FarmStore.progressByDomain` query (hearts clamped as `FriendshipProgress.storedHearts` does); a tick goes through `HeartEventProgress.toggleIf`, the gate checked on the flag read inside the write.
- `…/villagers/HeartEventProgress.kt`: `toggle` / new `toggleIf` through `FarmStore.toggleCompletedIf`; the companion `Mutex` is gone; `seenIds(slots)` helper.
- `…/farm/FarmStore.kt`: `progressByDomain`, `toggleCompletedIf`. `…/database/TrackerProgressDao.kt`: `observeDomains`.
- Tests: `GiftsModelTest` (8, each with a 60 s deadline: a failed build is started again on the next visit; mapping thread is not the main looper's when called on it; second visit reuses, one build; the default load keeps its model; another `GuideData` gets its own; two first visits at once build once; first visits from 8 threads at once build once, 10 rounds; a caller whose dispatcher never resumes does not block the next load). `HeartEventsModelRoomTest` (8: two toggles on two threads, both row reads held by a query callback, end where they began; whole list and one villager's list each hold 1 `tracker_progress` observer and 1 `Farm` observer; control: the old per-villager wiring held more than one per villager; the one read gives the same states as the per-villager reads for 4 lists × Missing/All × Relevant now on/off, with an over-cap value, a farmhand's rows and a non-numeric id; a double tap flips twice, 5 rounds; a locked event stays unseen under a double tap; two concurrent `HeartEventProgress.toggle`s end where they began, 5 rounds).
- Lock proofs (each mutation run, then reverted): `@Transaction` removed from `TrackerProgressDao.writeSlots` → `twoTogglesOnTwoThreadsEndWhereTheyBegan` fails (`SQLiteConstraintException: UNIQUE constraint failed: tracker_progress.farmId, …`); `toggleIf` as read-then-`setSeen` with no lock → `twoConcurrentTogglesEndWhereTheyBegan` fails (`expected [true, false] but was [true]`) and `aDoubleTapOnTheListFlipsTheEventTwice` fails; `forFarm`'s tick reading `seenIds()` before the write → `aDoubleTapOnTheListFlipsTheEventTwice` fails (round 0); gifts: round 1's `Mutex` version → `aCallerThatNeverResumesDoesNotBlockTheNextLoad` (timed out) and `firstVisitsFromManyThreadsAtOnceBuildTheModelOnce` (`TimeoutException`) fail; no `synchronized` → `firstVisitsFromManyThreadsAtOnceBuildTheModelOnce` fails (6 models); keeping only the finished model → that test (8 models) and `twoFirstVisitsAtOnceBuildTheModelOnce` (two instances) fail.
- Every existing villager test is unchanged and green, with no golden in the diff. Review round 1 of #192 found that `02fe7641` had reverted ASV-337 (#181): a `git reset --soft origin/master` ran after another session's fetch had moved `origin/master`, so the commit kept the old index. `8a4dc827` restored those nine paths from `81d1809b`, and `git diff <merge-base>..HEAD --stat` now lists only this ticket's files.
