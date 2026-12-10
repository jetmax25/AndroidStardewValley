# ASV-542: One iOS JSON writer for the roster and plantings, and the to-do list pairs each farm's to-dos with that farm's day (BACKLOG 13.1.9, 13.6.1)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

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

- [ ] `CoopRosterTest.encode_writesIosBytes_forEveryEscapedCharacter`: a record named `"A/B \"C\" \\ \n\r\t\b\u000C\u0001é"` with and without `uniqueMultiplayerId` encodes to the exact text (written out in the test: `{"isHost":true,"name":"A\/B \"C\" \\ \n\r\t\b\f\u0001é","uniqueMultiplayerID":"42"}` and the same without the last key); run against the old encoder before the change, the same strings pass (recorded: bytes unchanged). The existing round-trip cases (`:119-129`) pass unchanged.
- [ ] `PlantingsStoreTest.encode_writesIosBytes_withAndWithoutTheOptionalKeys`: a planting with a fertilizer and a quantity, and one with neither, encode to exact texts written out in the test (keys sorted at every level, `/` as `\/`); the old `encode` gives the same strings (recorded). `testThePlantingFormatIsTheIndexAndOneJSONTextPerUUID` (`:93`, iOS's case) passes unchanged.
- [ ] `grep -n "appendJsonString" app/src/main/java/com/pickledgames/stardewvalleyguide/farm/CoopRoster.kt` finds nothing.
- [ ] `TodosListModelTest.aFarmSwitch_neverGroupsOneFarmsToDosByTheOtherFarmsDay`: farm A on day 9 with a to-do due day 9 ("Today"), farm B on day 20 with none; the test holds B's to-do re-query with a Room query-callback gate, switches to B, and records every `state` emission until B's list shows; no emission puts A's to-do under "Overdue". On the old `combine` the held query lets one such emission through (recorded).
- [ ] `TodosListModelTest.aDayChangeReGroupsWithoutRebuildingTheSource` (existing A14 case) passes unchanged.
- [ ] `TrackerDomainIndexTest.ids_doesNotReEmitAnUnchangedIndex`: collecting `ids()` of the to-do domain, a completion flag set on a listed to-do (same ids) adds no emission; adding a to-do emits once.
- [ ] No golden changes.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) Ports about 40 iOS lines: `CoopPlayers.swift:73-80`, `Planting.swift:97-101`, `TodosViewModel.swift:107-111`, `NotesTodos.swift:169-185`. No iOS test is new here: iOS's byte cases (`CropsPlanningTests.testThePlantingFormatIsTheIndexAndOneJSONTextPerUUID`, `CoopRosterTests.swift:87` `testTheRowTextIsSortedKeyJSONWithoutTheId`) are already ported and stay green. | Budget (BRIEF). |
| (Plan) Keep `IosJson` / `IosJsonObject` in place and point the two writers at them, instead of moving them to a new file. | A move of a shared helper is its own single-writer ticket (LANES rule 1); the row asks for one escaper, not a new home. |
| (Plan) No persisted name changes: every byte written stays the same, pinned by exact-text tests that also pass on the old code. | D10 / LANES rule 10. |
| (Plan) No lock or two-thread test: no read-modify-write changes here. | LANES rule 2 applies to writes; these are encoders and a read pairing. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
