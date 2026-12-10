# ASV-542: One iOS JSON writer for the roster and plantings, and the to-do list pairs each farm's to-dos with that farm's day (BACKLOG 13.1.9, 13.6.1)

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

**Backlog:** `docs/sprints/BACKLOG.md` 13.1.9, 13.6.1 (deleted from the backlog by the sprint-7 plan).
**Parity row:** `docs/parity/MATRIX.md` → Notes & to-dos (fixes on a ticked row); Co-op players, per-player/shared progress and Crops (profit, my plantings, fruit trees, best use) (the two writers, bytes unchanged)
**iOS reference (at `034ccf35`):** `Packages/FarmStorage/Sources/FarmStorage/CoopPlayers.swift:73-80` (`CoopRoster.encode`: `JSONEncoder` with `.sortedKeys`); `Packages/CropsFeature/Sources/CropsFeature/Planting.swift:97-101` (the plantings' one `JSONEncoder`, `.sortedKeys`): one encoder, one escaping rule. `Packages/NotesFeature/Sources/NotesFeature/TodosViewModel.swift:107-111` (`reload()`: `today` and `store.all()` read together, from the one farm the model is built for); `Packages/FarmStorage/Sources/FarmStorage/NotesTodos.swift:169-185` (`TrackerDomainIndex.ids`, read on demand: no stream, so no redundant emission).

## Scope

- **13.1.9** three hand-written writers of iOS's JSON bytes (D10, LANES rule 10):
  - `…/farm/CoopRoster.kt` keeps its own escaper, the private `StringBuilder.appendJsonString` (`:159-175`), used by `encode` (`:36-46`), beside `IosJson.quote` (`…/notes/TrackerDomainIndex.kt:89-114`, the same rules). Write `encode` with `IosJsonObject.write` (`…/notes/TodoStore.kt:290-298`) over `IosJson.quote`d values (`isHost` as `true`/`false`, `uniqueMultiplayerID` left out when null) and delete `appendJsonString`. Lines edited: `:36-46` and `:159-175` only (the decoder, `checkAdd` and `ROW_LIMIT` are untouched).
  - `…/crops/Planting.kt` `encode()` (`:63-79`) builds its object, two nested objects and its key order by hand. Build it with `IosJsonObject.write` at each level (`modifiers` and `plantedOn` as nested `write` results), so key sorting is the one helper's.
  - `IosJson` and `IosJsonObject` stay where they are (no move: they are shared helpers other sprint-7 tickets may use, LANES rule 1); their KDocs name the two new callers.
  - The stored bytes do not change: the escaper and `IosJson.quote` agree on every character (the `\u00xx` form for other controls: `String.format("%04x")` and the `HEX` table give the same lower-case digits).
- **13.6.1** `…/notes/TodosListModel.kt`:
  - `TodosListModel.state` (`:185-188`) combines `source.todos()` (`NotesSource.todos`, `:71`, a re-query after `stores` rebuilds on a farm switch, `:60-62`) with `source.today` (`:65`, straight from the farm row). On a switch the day moves first, so one emission can group farm A's to-dos by farm B's day (hidden today because a farm switch pops the tab). Replace `today` with `NotesSource.todosAndDay(): Flow<Pair<List<TodoRecord>, Int>>`: inside `stores.flatMapLatest { s -> … }`, combine `s.todos.todos()` with the day of the farm whose id is `s.farmId` (`farm.filter { it?.id == s.farmId }.map(::dayOf).distinctUntilChanged()`), so a pair is always one farm's; `state` reads it. `today` has no other reader (checked on `c3204d5b`) and goes.
  - `…/notes/TrackerDomainIndex.kt` `ids()` (`:36`, `store.progress(farmId, domain).map(::union)`) re-emits on every row change of the domain, an unchanged index included. Add `.distinctUntilChanged()` (LANES rule 3). Its readers today use `.first()` (`current()`, `:39`), so nothing redraws differently.

## Out of scope

- The co-op roster's host rules and its import lock (ASV-532, ASV-549 in `farm/PlayerRecord.kt`, `FarmStore.kt`, `CoopPlayers.kt`): this ticket edits `CoopRoster.kt`'s `encode` and escaper only. If either of those tickets edits `CoopRoster.kt` too, the orchestrator orders them (this one has no code dependency on them).
- `TodoStore.kt` (no edit), the to-do editor's `today` (read fresh per operation already).

**Files:** `…/farm/CoopRoster.kt`, `…/crops/Planting.kt`, `…/notes/TodosListModel.kt`, `…/notes/TrackerDomainIndex.kt`; tests `test/…/farm/CoopRosterTest.kt`, `test/…/crops/PlantingsStoreTest.kt`, `test/…/notes/TodosListModelTest.kt`, `test/…/notes/TrackerDomainIndexTest.kt`. About 200 lines.

## Acceptance criteria

- [x] `CoopRosterTest.encode_writesIosBytes_forEveryEscapedCharacter`: a record named `"A/B \"C\" \\ \n\r\t\b\u000C\u0001é"` with and without `uniqueMultiplayerId` encodes to the exact text (written out in the test: `{"isHost":true,"name":"A\/B \"C\" \\ \n\r\t\b\f\u0001é","uniqueMultiplayerID":"42"}` and the same without the last key); run against the old encoder before the change, the same strings pass (recorded: bytes unchanged). The existing round-trip cases (`:119-129`) pass unchanged.
- [x] `PlantingsStoreTest.encode_writesIosBytes_withAndWithoutTheOptionalKeys`: a planting with a fertilizer and a quantity, and one with neither, encode to exact texts written out in the test (keys sorted at every level, `/` as `\/`); the old `encode` gives the same strings (recorded). `testThePlantingFormatIsTheIndexAndOneJSONTextPerUUID` (`:93`, iOS's case) passes unchanged.
- [x] `grep -n "appendJsonString" app/src/main/java/com/pickledgames/stardewvalleyguide/farm/CoopRoster.kt` finds nothing.
- [x] `TodosListModelTest.aFarmSwitch_neverGroupsOneFarmsToDosByTheOtherFarmsDay`: farm A on day 9 with a to-do due day 9 ("Today"), farm B on day 20 with none; the test holds B's to-do re-query with a Room query-callback gate, switches to B, and records every `state` emission until B's list shows; no emission puts A's to-do under "Overdue". On the old `combine` the held query lets one such emission through (recorded).
- [x] `TodosListModelTest.aDayChangeReGroupsWithoutRebuildingTheSource` (existing A14 case) passes unchanged.
- [x] `TrackerDomainIndexTest.ids_doesNotReEmitAnUnchangedIndex`: collecting `ids()` of the to-do domain, a completion flag set on a listed to-do (same ids) adds no emission; adding a to-do emits once.
- [x] No golden changes.
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) Ports about 40 iOS lines: `CoopPlayers.swift:73-80`, `Planting.swift:97-101`, `TodosViewModel.swift:107-111`, `NotesTodos.swift:169-185`. No iOS test is new here: iOS's byte cases (`CropsPlanningTests.testThePlantingFormatIsTheIndexAndOneJSONTextPerUUID`, `CoopRosterTests.swift:87` `testTheRowTextIsSortedKeyJSONWithoutTheId`) are already ported and stay green. | Budget (BRIEF). |
| (Plan) Keep `IosJson` / `IosJsonObject` in place and point the two writers at them, instead of moving them to a new file. | A move of a shared helper is its own single-writer ticket (LANES rule 1); the row asks for one escaper, not a new home. |
| (Plan) No persisted name changes: every byte written stays the same, pinned by exact-text tests that also pass on the old code. | D10 / LANES rule 10. |
| (Plan) No lock or two-thread test: no read-modify-write changes here. | LANES rule 2 applies to writes; these are encoders and a read pairing. |
| (Impl) The KDoc naming the two new callers is `IosJson`'s (in `notes/TrackerDomainIndex.kt`, a Files entry); `IosJsonObject`'s KDoc (in `notes/TodoStore.kt`) is not edited. | `TodoStore.kt` is Out of scope ("no edit"); `IosJson`'s KDoc names both helpers and every caller, so one place says it. |
| (Impl) `NotesSource.todos()` is deleted with `today`: after the change its only reader (`TodosListModel.state`) reads `todosAndDay()`, and no other main or test code calls it (grep). | A second way to read the list unpaired from its day is the bug this ticket removes; same file, same scope line. |
| (Impl) The `ids()` test writes its rows and the index directly, not through the class's `add` helper. | That helper appends to `index.current()`, which already lists the new live row, so the stored index holds the id twice (a test-helper quirk, left as is: other tests use it and only read `current()`). |
| (Impl, corrected after the #316 review) The farm-switch test runs on `RoomTestDb` (A15): after `selectFarm(farmB)` it holds Room's one thread with a task on `room.db.queryExecutor`, so B's to-do list waits while the day lands. The first version's own database and its reason ("holding Room's thread would also hold the farms read that moves the day") were wrong: no Room read moves the day (`FarmStore.currentFarm` combines the cached `farms()` with `selectedFarmId()`, which arrives through the `SharedPreferences` listener). | A15; the reviewer's hold reproduces the bug on the old code and passes at this head. |
| (Impl, #316 review) A second test, `todosAndDay_neverPairsOneFarmsListWithTheOtherFarmsDay`, runs `todosAndDay()` on a one-thread dispatcher that takes the newest task first. | It kills M4 (no farm-id filter), which the Room hold cannot: the old farm's inner flow sees farm B's row before `stores` switches only when tasks run out of order. |

## Close-out

- Files: the ticket's eight Files entries and this ticket; nothing else. No golden added, changed or re-recorded (`git status` after `verifyRoborazziDebug`: only those nine files).
- Code:
  - `farm/CoopRoster.kt`: `encode` is `IosJsonObject.write` over `IosJson.quote`d values (`isHost` as `true`/`false`, `uniqueMultiplayerID` left out when null); `appendJsonString` deleted. Decoder, `checkAdd`, `ROW_LIMIT` untouched.
  - `crops/Planting.kt`: `encode()` is one `IosJsonObject.write` per level (`modifiers`, `plantedOn` nested `write` results).
  - `notes/TrackerDomainIndex.kt`: `ids()` ends in `.distinctUntilChanged()`; `IosJson`'s KDoc names every caller, the two new ones included.
  - `notes/TodosListModel.kt`: `NotesSource.todosAndDay()` (inside `stores.flatMapLatest`, the to-dos combined with `farm.filter { it?.id == s.farmId }.map(::dayOf).distinctUntilChanged()`); `TodosListModel.state` reads it; `NotesSource.today` and `NotesSource.todos()` deleted (no other reader).
- Tests added (all four new, by the ticket's names): `CoopRosterTest.encode_writesIosBytes_forEveryEscapedCharacter`, `PlantingsStoreTest.encode_writesIosBytes_withAndWithoutTheOptionalKeys`, `TodosListModelTest.aFarmSwitch_neverGroupsOneFarmsToDosByTheOtherFarmsDay`, `TrackerDomainIndexTest.ids_doesNotReEmitAnUnchangedIndex`; after the #316 review, `TodosListModelTest.todosAndDay_neverPairsOneFarmsListWithTheOtherFarmsDay`. The two byte tests also decode their literal texts (rows written by the old writer still read). iOS cases kept green unchanged: `testTheRowTextIsSortedKeyJSONWithoutTheId`, `testThePlantingFormatIsTheIndexAndOneJSONTextPerUUID`, `aDayChangeReGroupsWithoutRebuildingTheSource`.
- Old code (tests first, main code at `0dedfd54`; the four classes, 54 tests): 2 failed. Both byte tests passed (bytes unchanged). `aFarmSwitch_neverGroupsOneFarmsToDosByTheOtherFarmsDay` FAILED: "A's to-do grouped by B's day: [TodosListState(… group=OVERDUE, rows=[… title=Ship parsnips …])…]". `ids_doesNotReEmitAnUnchangedIndex` failed then on a test-helper quirk (see Decisions), so its old-code failure is M1 below.
- Mutations (applied together, one run of the four classes, 54 tests, then each file restored byte for byte):
  - M1 `ids()` without `.distinctUntilChanged()`: `ids_doesNotReEmitAnUnchangedIndex` FAILED (`[[A1], [A1], [A1, A2], …]`, the flag's re-emission).
  - M2 `CoopRoster.encode` writes the name unescaped (`"\"" + name + "\""`): `encode_writesIosBytes_forEveryEscapedCharacter` and `testTheRowTextIsSortedKeyJSONWithoutTheId` FAILED.
  - M3 `Planting.encode` writes `"fertilizerId":null` when there is none: `encode_writesIosBytes_withAndWithoutTheOptionalKeys` and `aPlantingWithNoFertilizerOrQuantityLeavesThoseKeysOut` FAILED.
  - M4 `todosAndDay` without the `filter { it?.id == s.farmId }` (day read from any current farm): survived the first version. After the #316 review, `todosAndDay_neverPairsOneFarmsListWithTheOtherFarmsDay` (newest-task-first dispatcher) kills it: FAILED "A's list paired with B's day: [([Ship parsnips], 9), ([Ship parsnips], 20), ([], 20)]".
- #316 review fixes (`TodosListModelTest` only, 12 tests, run locally): at this head both farm-switch tests pass. Mutations, each applied alone to `TodosListModel.kt` and restored byte for byte:
  - M4 (as above): `todosAndDay_neverPairsOneFarmsListWithTheOtherFarmsDay` FAILED; `aFarmSwitch_neverGroupsOneFarmsToDosByTheOtherFarmsDay` passed.
  - M5, the old pairing (`combine(stores.flatMapLatest { todos }, farm.map { dayOf(it) })`, the day read outside the stores' farm): `aFarmSwitch_neverGroupsOneFarmsToDosByTheOtherFarmsDay` FAILED ("A's to-do grouped by B's day: [TodosListState(… group=OVERDUE, … Ship parsnips …)]") and `todosAndDay_neverPairsOneFarmsListWithTheOtherFarmsDay` FAILED (same pairs as M4).
  - `IosJson`'s KDoc rewrapped (a 152-character line).
- Validate (local, this tree): `assembleDebug lintDebug performanceTest` BUILD SUCCESSFUL in 2m 12s; `testDebugUnitTest verifyRoborazziDebug` BUILD SUCCESSFUL in 7m 54s (3559 tests, 0 failures, 0 errors, 0 skipped); `check_reference_data.py`, `check_item_images.py`, `sync_ios_content.py --check`, `build_v4_id_map.py --check` all exit 0.
- Downstream notes (checked against the code at this head):
  - A new writer of iOS JSON text uses `IosJsonObject.write` (`notes/TodoStore.kt`) and `IosJson.quote` (`notes/TrackerDomainIndex.kt`); callers now: `TrackerDomainIndex`, `TodoStore`, `NotesStore`, `animals/RosterEntry`, `farm/CoopRoster`, `crops/Planting`. Both are `internal`, so any module-internal package can use them; a move to a shared file is still its own single-writer ticket.
  - `TrackerDomainIndex.ids()` / `current()` have no main-code reader at this head (`TodoStore` and `NotesStore` read `TrackerDomainIndex.union` over their own `progress` read); a future reader of `ids()` gets only changed indexes.
  - `NotesSource` no longer has `today` or `todos()`; a screen that needs the to-do list with its day reads `todosAndDay()`. The to-do editor's `today` (`todoEditor`, `todayOf`) is unchanged.
  - ASV-525 (teardown lock check): the new tests take no lock. The farm-switch test releases its hold on Room's thread in `finally` (and the hold times out after 10 s by itself); the `todosAndDay` test cancels its scope and stops its worker thread in `finally`; the `ids()` test's collector is on `room.scope(Dispatchers.IO)`, cancelled by `RoomTestDb`.
  - Left for the orchestrator (outside this ticket's Files):
    - The to-do list's note count is still read as its own flow (`TodosListModel.state`, `source.notes()`), while iOS `reload()` reads it with the to-dos (`TodosViewModel.swift:107-114`); on a switch the count can lag or lead the list by one emission.
    - `IosJsonObject`'s KDoc (`notes/TodoStore.kt`, "Shared by [TodoStore] and [NotesStore]") is stale: `CoopRoster` and `Planting` use it too.
    - `animals/RosterEntry.encode` still builds its object and key order by hand (over `IosJson.quote`), not through `IosJsonObject.write`.
