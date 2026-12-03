# ASV-426: Store to-dos and notes as iOS does, and add the to-do link

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-425 |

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

- [ ] `TodoStoreTest` / `NotesStoreTest` port every `NotesTodosStoreTests` case by name (16: `testATodoIsStoredAsJSONWithAnIndex`, `testANoteIsStoredAsJSONWithISODates`, `testBlankTitlesAndTextsAddNothing`, `testNotesAndTodosArePerFarm`, `testAddingTheSameLinkTwiceYieldsOneOpenTask`, `testADoneLinkedTaskDoesNotBlockANewOneAndNoLinkNeverDedupes`, `testAnUnsourcedLinkIsNeverStored`, `testTheBoxTapStoresTheCompletionDayAndADailyTaskReopensNextDay`, `testDueOnAndOverdue`, `testAWeeklyTaskWithNoDueDayThatWasNeverTickedIsDueToday`, `testUpdateAndRemove`, `testEditingAReopenedTaskKeepsItOpen`, `testEditsDeletesAndAddsNeverWriteAFlag`, `testAnUndecodablePayloadKeepsItsIndexEntryAcrossAddAndRemove`, `testHandWrittenOldPayloadsDecode`, `testOpenTaskLinkedToReadsOnlyAnOpenTask`), each pinning stored text where iOS does.
- [ ] `TodoLinkTest` ports `testTheShippedTwoArgumentInitForwardsIdAndTitleAndIgnoresADueDay`, `testTheDuePathHandsTheDueDayToTheHost`, `testOverTheStoreTheDueDayIsSetAndTheLinkDedupesWithoutAFlag`.
- [ ] Lock tests on two real threads (`Dispatchers.IO`), each failing with its lock removed (the close-out records how): `twoAddsOfOneLinkAtOnceStoreOneTodo`, `twoAddsAtOnceKeepBothInTheIndex` (to-dos and notes), `twoToggleDonesAtOnceLeaveTheTaskAsTwoSequentialTapsWould`; one case where two stores (two screens) share the lock.
- [ ] `TodoStoreTest.onlyTheBoxWritesAFlag` ports `NotesTodosCheckOffTests.testAddEditDeleteAndNotesNeverFireOnCheckOffAndTheBoxTapDoes` (the completion slot is written by `toggleDone` only).
- [ ] Validate command green.
- [ ] Every race test in this ticket runs its writers on two real threads: each `FarmStore` it races is built with `io = Dispatchers.IO` (or over a database the test opens itself), never with `io = RoomTestDb.io`, which is one thread (`RoomTestDb.kt` about lines 48–71): a store built on it queues the second write behind the first, hiding the race (sprint-6a LANES rule 2).

## Decisions taken by agents

| Decision | Why |
|---|---|
| A lock per (farm, domain), shared by both stores' instances, rather than a Room transaction across rows. | LANES rule 2; `FarmStore` exposes single-row transactions only and its file is not this lane's. |

## Close-out

(Implementer fills.)
