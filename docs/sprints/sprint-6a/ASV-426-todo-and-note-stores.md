# ASV-426: Store to-dos and notes as iOS does, and add the to-do link

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-425 |

**Parity row:** `docs/parity/MATRIX.md` → Notes & to-dos
**iOS reference (at `034ccf35`):** `Packages/FarmStorage/Sources/FarmStorage/NotesTodos.swift` (domains `todo` :16, `note` :22; `TodoLink` :118-145, "Add to to-do" / "Added" :120-121, `add(entityId, title, dueDay:)` :142; `TodoStore` :197-349: `Payload` :202-207 `{title, linkedEntityId?, dueDay?, repeat}`; `add` :235, a blank (trimmed) title adds nothing, an `UNSOURCED` or empty link is dropped, an open to-do with the same link is returned instead of a second, else payload then index (`liveIDs − id + id`); `update` :250, a done-but-reopened repeat first clears its value; `remove` :265, index first, then text and value, the flag stays; `toggleDone` :273, on open a reopened task anchors `dueDay` first, then value = today and flag = true, on done both clear; `openTask(linkedTo:)` :292; `dueOn` :300, with an unanchored repeat due only today; `overdue` :316; `liveIDs` :346 keeps ids whose text this build cannot decode; `NotesStore` :353-444: `Payload` :358-361 `{text, created, edited}` ISO-8601 to the second; `add` :387, `update` :397 stamps `edited`, `remove` :405), the sorted-key encoder; tests `Packages/FarmStorage/Tests/FarmStorageTests/{NotesTodosStoreTests,TodoLinkTests}.swift`, `AppShellTests/NotesTodosCheckOffTests.swift`.

## Scope

- `…/notes/TodoStore.kt`, `…/notes/NotesStore.kt`: every operation above over `FarmStore` slots (`setText`, `setValue`, `setCompleted`, `slots`) and `TrackerDomainIndex` (ASV-425); `todos(farmId)` / `notes(farmId)` flows in index order. Payload JSON is iOS's bytes: sorted keys, nil keys left out, dates ISO-8601 UTC whole seconds; new ids upper-case UUIDs (LANES rule 10). Domains are shared (`ProgressScope.of` asserted in a test).
- **Lock:** every `add`, `update`, `remove`, `toggleDone` reads several rows and writes several. Each runs under one **process-wide `Mutex` per (farm, domain)** (a `companion object` map, LANES rule 2) and decides from a **fresh read inside it**: `add`'s same-link dedupe check, `update`'s reopened check and `toggleDone`'s done/open state are read there, never taken from the row the screen drew.
- `…/notes/TodoLink.kt`: `isAdded()` / `add(entityId, title, dueDay?)` and the two titles, for ASV-430 and ASV-431.

## Out of scope

- Models and screens (ASV-427, 428). Today (ASV-429). Goals (S8).

**Files:** new `…/notes/{TodoStore,NotesStore,TodoLink}.kt`; tests `test/…/notes/{TodoStoreTest,NotesStoreTest,TodoLinkTest}.kt`. About 600 lines.

## Acceptance criteria

- [x] `TodoStoreTest` / `NotesStoreTest` port every `NotesTodosStoreTests` case by name (16: `testATodoIsStoredAsJSONWithAnIndex`, `testANoteIsStoredAsJSONWithISODates`, `testBlankTitlesAndTextsAddNothing`, `testNotesAndTodosArePerFarm`, `testAddingTheSameLinkTwiceYieldsOneOpenTask`, `testADoneLinkedTaskDoesNotBlockANewOneAndNoLinkNeverDedupes`, `testAnUnsourcedLinkIsNeverStored`, `testTheBoxTapStoresTheCompletionDayAndADailyTaskReopensNextDay`, `testDueOnAndOverdue`, `testAWeeklyTaskWithNoDueDayThatWasNeverTickedIsDueToday`, `testUpdateAndRemove`, `testEditingAReopenedTaskKeepsItOpen`, `testEditsDeletesAndAddsNeverWriteAFlag`, `testAnUndecodablePayloadKeepsItsIndexEntryAcrossAddAndRemove`, `testHandWrittenOldPayloadsDecode`, `testOpenTaskLinkedToReadsOnlyAnOpenTask`), each pinning stored text where iOS does.
- [x] `TodoLinkTest` ports `testTheShippedTwoArgumentInitForwardsIdAndTitleAndIgnoresADueDay`, `testTheDuePathHandsTheDueDayToTheHost`, `testOverTheStoreTheDueDayIsSetAndTheLinkDedupesWithoutAFlag`.
- [x] Lock tests on two real threads (`Dispatchers.IO`), each failing with its lock removed (the close-out records how): `twoAddsOfOneLinkAtOnceStoreOneTodo`, `twoAddsAtOnceKeepBothInTheIndex` (to-dos and notes), `twoToggleDonesAtOnceLeaveTheTaskAsTwoSequentialTapsWould`; one case where two stores (two screens) share the lock.
- [x] `TodoStoreTest.onlyTheBoxWritesAFlag` ports `NotesTodosCheckOffTests.testAddEditDeleteAndNotesNeverFireOnCheckOffAndTheBoxTapDoes` (the completion slot is written by `toggleDone` only).
- [x] Validate command green.
- [x] Every race test in this ticket runs its writers on two real threads: each `FarmStore` it races is built with `io = Dispatchers.IO` (or over a database the test opens itself), never with `io = RoomTestDb.io`, which is one thread (`RoomTestDb.kt` about lines 48–71): a store built on it queues the second write behind the first, hiding the race (sprint-6a LANES rule 2).

## Decisions taken by agents

| Decision | Why |
|---|---|
| A lock per (farm, domain), shared by both stores' instances, rather than a Room transaction across rows. | LANES rule 2; `FarmStore` exposes single-row transactions only and its file is not this lane's. |
| The lock map lives on `TodoStore`'s companion (`lockFor(farmId, domain)`); `NotesStore` takes its lock from there. | One process-wide map for both JSON domains, keyed (farm, domain), so a note write never waits on a to-do write. |
| Reads (`todos()`, `notes()`, `all()`, `task`, `openTask`, `dueOn`, `overdue`) take no lock; each write decides from one `FarmStore.progress(...).first()` snapshot read inside the lock (index union and `liveIds` from that one read). | ASV-425 review note; iOS reads are unlocked too. |
| `today` is `suspend () -> Int`, read once per operation inside the lock; `now` is `() -> Instant`; `newId` defaults to an upper-case UUID. | iOS's `today` / `now` / `newID` closures; LANES rule 10. |
| `TodoLink` is a class with suspend `isAdded` / `add`; iOS's two inits are the constructor (`addDue`) and `TodoLink.withoutDueDay(isAdded, add)`; `TodoLink.forEntity(store, entityId)` ports `AppShellCoordinator.todoLink(entityId:)` for ASV-430/431. The titles are `ADD_TITLE` / `ADDED_TITLE` constants. | Store reads are suspend on Android; Kotlin cannot overload two lambda-only constructors by label. |
| iOS's `FlagWriteSpy` (counts `setCompleted` calls) is ported as a per-call diff of the `todo` / `note` completion flags. | Android has no check-off hook and `TrackerProgressDao.writeSlots` never writes an unchanged row, so a flag write is observable only as a flag change; a `TrackerProgressDao` subclass spy would break when ASV-405 adds DAO methods. |
| Payload decoding is strict as Swift's `try?` decode (required `title` / `repeat` strings, a known `repeat`, an optional string link, an optional whole-number `dueDay`, dates `yyyy-MM-ddTHH:mm:ss` with `Z` or `±hh:mm` and no fraction); unknown keys are ignored. | An undecodable text stays in the index (`liveIds`) and is skipped by `all()`, as on iOS. |

## Close-out

Done. Files: `…/notes/{TodoStore,NotesStore,TodoLink}.kt` (new); tests `test/…/notes/{TodoStoreTest,NotesStoreTest,TodoLinkTest}.kt` (new). No other file.

Tests (Robolectric, Room via `RoomTestDb` except the race cases):
- `TodoStoreTest` (23): the 15 `NotesTodosStoreTests` cases that cover to-dos (the mixed ones also cover notes) by name, each pinning stored text where iOS does; `onlyTheBoxWritesAFlag` (the `NotesTodosCheckOffTests` case); `aStoredTodoEscapesAsSwiftAndANewIdIsAnUpperCaseUuid` (exact text with `\/`, `\"`, `\t`; id matches `[0-9A-F]{8}-…`); `aPayloadSwiftCannotDecodeIsSkipped`; `theTodosFlowIsInIndexOrderAndDistinct`; the four race cases below. `testATodoIsStoredAsJSONWithAnIndex` asserts `ProgressScope.of` is `SHARED` for both domains.
- `NotesStoreTest` (4): `testANoteIsStoredAsJSONWithISODates` by name, `aStoredNoteEscapesAsSwiftAndReadsAnOffsetDate`, `removeDropsTheNoteAndAnEmptyIndexIsCleared`, `twoAddsAtOnceKeepBothInTheIndex`.
- `TodoLinkTest` (4): the three `TodoLinkTests` cases by name, and the two titles.

Race tests (`twoAddsOfOneLinkAtOnceStoreOneTodo`, `twoAddsAtOnceKeepBothInTheIndex` for to-dos and notes, `twoToggleDonesAtOnceLeaveTheTaskAsTwoSequentialTapsWould`, `twoStoresOnOneFarmShareTheLock`): each opens its own in-memory database (`RacingDb` in `TodoStoreTest.kt`) with a `FarmStore` on `Dispatchers.IO`, runs the two writers on a two-thread pool, and a Room query callback holds each whole-domain read (`TrackerProgressDao.observeDomain`, the snapshot every write decides from) until both writers have read or 1 s passes. How each failed with its lock removed: with `private val writes: Mutex get() = Mutex()` (a new mutex per use, i.e. no lock) in both stores, all five failed (two to-dos for one link; the stored index missing one id, to-dos and notes; the task left ticked); with a per-instance `Mutex()` instead of `lockFor`, only `twoStoresOnOneFarmShareTheLock` failed (two to-dos). Restored, all pass (each about 1 s: the first writer waits out the gate while the second waits on the lock).
