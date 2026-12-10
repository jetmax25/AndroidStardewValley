# ASV-535: Move the Quests, Secret Notes, Raccoon and Fish Ponds write locks onto process-wide maps, and drop the Books lock (BACKLOG 12.1, 14.3.4)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-525 (`test/…/testing/RoomTestDb.kt` teardown lock check and `test/…/testing/RoomTestDbTest.kt`: this ticket adds its four maps and one case) |

**Backlog:** `docs/sprints/BACKLOG.md` 12.1 (every file but `ui/villagers/FriendshipEdits.kt`, which is ASV-533), 14.3.4 (deleted from the backlog by the sprint-7 plan).
**Parity row:** `docs/parity/MATRIX.md` → Quests and special orders, Secret notes, Raccoon requests, books, fish ponds (fixes on ticked rows)
**iOS reference (at `034ccf35`):** none ported. iOS writes on the main actor, so two screens of one farm never interleave a read and its write; the process-wide lock is Android's stand-in for that (sprint-5 lesson, sprint-6a LANES rule 2).

## Scope

Each of these sources serialises its writes with a `Mutex` per instance. A screen group on another tab is a second instance with its own lock (its own per-entry source, DECISIONS A18), so two quick taps on two tabs can each read before the other writes and lose a write. On `c3204d5b`:

| Source | Lock | Write | Domains written (scope, `farm/ProgressScope.kt`) | New key |
|---|---|---|---|---|
| `…/quests/QuestsListModel.kt` `QuestsSource` | `private val writes = Mutex()` `:59` | `write` `:78-83` (`progress.first()?.forWrite()`, then a fresh `read`) | `quest` (per-player), `specialOrder`, `activeSpecialOrder` (shared) | farm id |
| `…/secretnotes/SecretNotesListModel.kt` `SecretNotesSource` | `:114` | `write` `:129-134` | `secretNote`, `secretNoteSolved` (per-player); `SecretNotesProgress.toggleSolved` reads `isFound` then toggles (`…/secretnotes/SecretNotesProgress.kt:71-74`) | farm id and player id |
| `…/extras/RaccoonModels.kt` `RaccoonSource` | `:168` | `write` `:182-190` (fresh `doneRequestIds` and `doneQuestIds`, `RaccoonListModel.toggleRequest` `:329-333` gates on them) | `raccoonRequest` (shared) | farm id |
| `…/extras/FishPondModels.kt` `FishPondSource` | `:187` | `write` `:195-200` (fresh `capacities`) | `fishPond` (shared) | farm id |

- Each of the four: replace the instance `Mutex` with a companion `lockFor(…)` map (`ConcurrentHashMap<…, Mutex>`, the `SkillsProgress.lockFor` shape, `…/skills/SkillsProgress.kt:193-196`). The write first resolves the write-time progress (`forWrite()`, DECISIONS A20), then takes `lockFor(farmId[, playerId])` and makes its fresh read inside it. Expose what the key needs as `internal val`: `farmId` on `…/quests/QuestsProgress.kt` (`:73`), `farmId` and `playerId` on `…/secretnotes/SecretNotesProgress.kt` (`:43-44`), `farmId` on `…/extras/ExtrasProgress.kt` (`:41`). A shared-domain source keys on the farm alone: two players' screens of one farm write the same rows.
- Fix the KDocs that say the lock is the instance's: `FishPondModels.kt:165-176` ("the lock guards only writes through this one instance … Two sources over the same farm would each have their own lock"), `RaccoonModels.kt:149-157`, `QuestsListModel.kt:40-45`, and the `SecretNotesSource` KDoc.
- **Books** `…/extras/BooksModels.kt` `BooksSource` (`writes` `:146`, `write` `:158-164`): its only writers (`:265`, `:392`) guard on `catalog.book(id) != null`, a static table check, and then `progress.toggleRead(id)`, one `FarmStore.toggleCompleted` (read and write in one Room transaction). The KDoc already says so (`:126-128`: "a toggle is already one transaction"). The lock is dead code (LANES rule 2): delete it and fix the KDoc, as 13.3.2 does for `FriendshipTalkedToggles` (ASV-533); a two-thread test shows the transaction alone keeps both taps.
- **14.3.4** `…/secretnotes/SecretNotesProgress.kt:37` says "The only writers are the two boxes"; the save import writes `secretNote` too (`…/saveimport/SaveImportApplier.kt:246, 267`, ASV-485). Say so, and that the import writes inside its own Room transaction without this lock (save is truth, 6b README decision 11).
- `test/…/testing/RoomTestDb.kt`: add the four new maps to the teardown lock check ASV-525 adds, in the form ASV-525 defines.

## Out of scope

- `ui/villagers/FriendshipEdits.kt` (ASV-533). `perfection/PerfectionListModels.kt`'s `toggleLock` (already process-wide, BACKLOG 12.1 note). `monsters/EradicationProgress.kt` (done by ASV-445) and the import's kill write (14.1.3, ASV-549).
- `FishPondsScreenTest` (ASV-530 owns it for 13.8.1): the race tests are model tests.

**Files:** `…/quests/QuestsListModel.kt`, `…/quests/QuestsProgress.kt`, `…/secretnotes/SecretNotesListModel.kt`, `…/secretnotes/SecretNotesProgress.kt`, `…/extras/BooksModels.kt`, `…/extras/RaccoonModels.kt`, `…/extras/FishPondModels.kt`, `…/extras/ExtrasProgress.kt`; `test/…/testing/RoomTestDb.kt` (the lock list) and `test/…/testing/RoomTestDbTest.kt` (one case); tests `test/…/quests/QuestsListModelTest.kt`, `test/…/secretnotes/SecretNotesModelsTest.kt`, `test/…/extras/{BooksModelsTest,RaccoonModelsTest,FishPondModelsTest}.kt`. No golden. About 400 lines (about 90 main and KDoc, 310 tests).

## Acceptance criteria

Each race test: two sources of one farm (two instances, as two tabs make), over a `FarmStore` built with `io = Dispatchers.IO` on a database the test opens itself, never `RoomTestDb.io` (one thread); each writer on its own real thread; a Room query callback holds each guard read until both writers have read (the gate of `HeartEventsModelRoomTest.twoTogglesOnTwoThreadsEndWhereTheyBegan`, `test/…/villagers/HeartEventsModelRoomTest.kt:176`). The close-out records each test's result with the lock put back per instance.

- [ ] `QuestsListModelTest.twoSourcesOnTwoThreads_neverLoseAQuestTick`: two sources each tick a different quest (or one ticks, one unticks the same) once; both writes land (end state as two serial taps).
- [ ] `SecretNotesModelsTest.anUnfindAndASolveOnTwoSources_neverLeaveASolvedFlagFlipped`: one source un-finds note 1 while the other toggles its Solved box; `secretNoteSolved` for note 1 is unchanged whenever the un-find's write came first (the guard read inside the lock).
- [ ] `RaccoonModelsTest.twoSourcesOnTwoThreads_neverTickPastTheNextRequest`: from request 1 ticked, one source unticks 1 while the other ticks 2; request 2 is never left ticked with 1 unticked (the row's "unticking 1 while ticking 2" rule, `RaccoonModels.kt:150-152`).
- [ ] `FishPondModelsTest.twoSourcesOnTwoThreads_neverLoseAPondStep`: two sources each step one pond's capacity +1 a hundred times; the stored value is 200 more than the start (capped as the model caps).
- [ ] `BooksModelsTest.twoReadTogglesOnTwoSources_endWhereTheyBegan`: two sources toggle one book once each on two threads with the lock deleted; the book ends unread.
- [ ] `grep -n "Mutex()" app/src/main/java/com/pickledgames/stardewvalleyguide/{quests/QuestsListModel.kt,secretnotes/SecretNotesListModel.kt,extras/BooksModels.kt,extras/RaccoonModels.kt,extras/FishPondModels.kt}` finds only the companion maps' `Mutex()` factories (none in `BooksModels.kt`).
- [ ] One new case in `RoomTestDbTest` (ASV-531's class, ASV-525's lock-check cases), `aHeldChecklistSourceLock_failsTheTest` (it releases its own lock in a `finally`, ASV-525): a test body that leaves `QuestsSource.lockFor(farm)` held fails at teardown naming it.
- [ ] Every existing test of the five model test files green and unchanged.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) Ports no iOS code (backlog follow-up). | Android-only concurrency; iOS serialises on the main actor. |
| (Plan) The Books lock is deleted, not moved. | Its guard is a static table check and the write is one Room transaction (`BooksModels.kt:126-128`, `:265`, `:392`); LANES rule 2 forbids dead lock code; same call as 13.3.2. |
| (Plan) Shared-domain sources (Quests, Raccoon, Fish Ponds) key on the farm alone; Secret Notes on farm and player. | A shared domain's rows are one set per farm whoever is viewed (`farm/ProgressScope.kt`); Quests write `specialOrder` and `activeSpecialOrder` (shared) beside `quest` (per-player), so the farm key is the one that never loses a write (coarse, not lossy). |
| (Plan) One ticket for the five files, not split. | About 400 lines, under the 500 budget; one pattern applied five times, one reviewer pass. |
| (Plan) Race tests live in the model tests, not `FishPondsScreenTest`. | ASV-530 owns `FishPondsScreenTest` (13.8.1); one owner per file per stage (LANES rule 1). |

## Close-out

(Implementer fills.)
