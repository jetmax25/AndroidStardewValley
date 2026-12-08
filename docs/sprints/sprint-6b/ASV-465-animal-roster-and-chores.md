# ASV-465: Store the animal roster and chores as iOS does, with chores cleared on Next day

| Status | Layer | Depends on |
|--------|-------|------------|
| in review | logic | ASV-460 |

**Parity row:** `docs/parity/MATRIX.md` → Animals + chores
**iOS reference (at `034ccf35`):** `Packages/AnimalsFeature/Sources/AnimalsFeature/AnimalRoster.swift:10, 17, 23` (domains `animalRoster`, `animalChores`, `animals`), `:29-33` (`keptInside`, `on`, `lastCollected.` prefix), `:48-61` (`AnimalChore` ids `<uuid>.pet`, `<uuid>.feed`, `<uuid>.collect.<itemId>`), `:65-93` (`RosterEntry`: `id`, `kind` `animal`/`pet`, `typeId`, `name?` trimmed, empty → nil, `count` 1 when named else ≥ 1; sorted-key JSON), `:102-173` (`AnimalRosterStore`: `index` text = JSON array of ids in the order added; `add` writes the entry then the index = live ids − id + id; `update` writes only an existing entry; `remove` rewrites the index, clears the entry text and that entry's `lastCollected.*` texts; an empty index clears the `index` text); `AnimalChoresViewModel.swift:47-248` (list id `animals.chores` `:49`, placeholder "Search chores", "My animals", "Mark all petted", "Animals kept inside", empty "No animals yet. Add them under My animals."; "N chores left today" / "All chores done today" counts every open chore whatever the search; Pet always; Feed when the season is Winter or kept inside `:171-173`; Collect is `products[0]` only, never for an `UNSOURCED` id nor Truffle `(O)430` while Feed shows `:168`; due when never collected, `today − last ≥ everyNDays`, or `today − last < 0` `:177-181`; titles "Pet X", "Feed X", "Collect <item> from X"; sections per building, Pets last; `toggle` `:192-206` writes today's last-collected on tick and clears it on untick only when it holds today; `markAllPetted` `:209-215`; `setKeptInside` `:218`); `AnimalsText.swift:71-129` (`AnimalsBook`: display name, section order, in-game and A–Z sorts, an entry whose type is gone is not drawn and keeps its record); `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:148-149` (`TrackerDailyDomains.register(.animalChores)`); tests `AnimalChoresTests.swift` (11 cases), `AnimalRosterTests.swift:30` `testAddEditRemovePersistAndSurviveANewViewModel`, `:57` `testTheRosterIsPerFarm`, `:72` `testRemovingAnAnimalWithTickedChoresIsAnEditNotACheckOff`, `:145` `testAnEntryWhoseTypeIsGoneIsNotDrawnAndItsRecordStays`; `AnimalsWiringTests.swift:18` `testTheCoordinatorRegistersTheAnimalChoresAsDaily`, `:73` `testAChoreIsACheckOffAndTheRosterKeptInsideAndArtisanAreNot`.

## Scope

- `…/animals/AnimalsDomains.kt` (new): the three domain strings, the keys and the chore-id builder (tests assert every string and `ProgressScope.of(...) == SHARED`).
- `…/animals/RosterEntry.kt` (new): the entry with iOS's normalisation; encode as sorted-key JSON with nil keys left out (LANES rule 10); new ids are upper-case UUIDs.
- `…/animals/AnimalRosterStore.kt` (new): add / update / remove / entries as iOS, every write under one **process-wide per-farm lock** (`companion object` map of `Mutex` by `farmId`; the domains are shared, so no player key), each deciding from a fresh `FarmStore.slots` read inside the lock (LANES rule 2). An unreadable entry is skipped and dropped from the index on the next write.
- `…/animals/AnimalsBook.kt` (new): resolve entries against ASV-460's tables; sections; sorts.
- `…/animals/AnimalChoresModel.kt` (new): the chores list as above (list id `animals.chores`), the count, `toggle(choreId)`, `markAllPetted`, `setKeptInside`. `toggle` and `markAllPetted` run under the **same per-farm animals lock** and decide tick-or-untick from the flag read inside it, never from the row the screen drew; `today` is `FarmDate.of(context).absoluteDay`.
- `farm/DailyDomainRegistrations.kt`: add `animalChores` to `DOMAINS` (one line); `animals` and `animalRoster` are not daily.

## Out of scope

- The roster / editor / page models (ASV-466) and every screen (ASV-467, 468). Chores on Today (iOS has none; 6b README decision 8). Rain (iOS does not model it).

**Files:** new `…/animals/{AnimalsDomains,RosterEntry,AnimalRosterStore,AnimalsBook,AnimalChoresModel}.kt`, `farm/DailyDomainRegistrations.kt`; tests `test/…/animals/{AnimalRosterStoreTest,AnimalChoresModelTest,AnimalsBookTest}.kt`, `test/…/farm/DailyDomainRegistrationsTest.kt` (one case). About 600 lines.

## Acceptance criteria

- [x] `AnimalChoresModelTest` ports every `AnimalChoresTests` case by name: `feedAppearsInWinterAndNotInSummerUnlessKeptInside`, `collectForAThreeDayProductAppearsOnlyOnDayThreeAfterTheLastCollection`, `untickingCollectTheSameDayClearsTheDayAgain`, `collectIsTheUsualProductAndADateMovedBackMakesItDue`, `aPigHasNoTruffleChoreInWinter`, `aPigKeptInsideHasNoTruffleChoreAndOutsideItHasOne`, `aDayAdvanceClearsTodaysChoresButKeepsTheRosterAndLastCollectedDays` (through `FarmStore.advanceDay` with `DailyDomainRegistrations.registerAll()`), `theCountDecrementsAsChoresAreCheckedAndMarkAllPettedChecksEveryPet`, `hideCompletedHidesDoneChoresAndSearchNarrowsButTheCountDoesNot`, `theChoresAreThoseOfTheCurrentFarm`, `myAnimalsOpensTheRosterAndCountsTheAnimals`.
- [x] `AnimalRosterStoreTest`: `addEditRemovePersistAndSurviveANewStore`, `theRosterIsPerFarm`, `removingAnAnimalWithTickedChoresIsAnEditNotACheckOff` (remove clears the entry and its `lastCollected.*` texts, leaves chore flags), `anEntryWhoseTypeIsGoneIsNotDrawnAndItsRecordStays`; `theStoredTextIsIosBytes` pins one entry's exact JSON (`{"count":1,"id":"…","kind":"animal","name":"Hen","typeId":"white-chicken"}`) and the index text.
- [x] Same test: `twoConcurrentAddsKeepBothInTheIndex`: two `add`s on **two threads** (`Dispatchers.IO`) both end in the index; it fails with the lock removed (close-out records how). `AnimalChoresModelTest` `twoQuickTogglesOfOneCollectEndUntickedWithNoLastCollected`: two concurrent toggles from two threads leave the flag and the `lastCollected` text consistent (both set or both clear); fails without the lock or with the drawn-state decision.
- [x] `DailyDomainRegistrationsTest`: `animalChores` is registered; `animals` and `animalRoster` are not (ports `testTheCoordinatorRegistersTheAnimalChoresAsDaily`).
- [x] Validate command green.
- [x] Every race test in this ticket runs its writers on two real threads: each `FarmStore` it races is built with `io = Dispatchers.IO` (or over a database the test opens itself), never with `io = RoomTestDb.io`, which is one thread (`RoomTestDb.kt` about lines 48–71): a store built on it queues the second write behind the first, hiding the race (sprint-6a LANES rule 2).

## Decisions taken by agents

| Decision | Why |
|---|---|
| `toggle` decides from the flag read inside the lock, where iOS reads its drawn row (`AnimalChoresViewModel.swift:193-194`). | LANES rule 2; the same end state for one tap, and two quick taps cannot both tick. |
| `FarmStore.advanceDay` does not take the animals lock. | It clears flags only through `resetDailyDomains`. A toggle that reads day D, then a Next day on another tab, then the toggle's write leaves the chore ticked on D+1 with last-collected D (the reset ran between its read and its write). Negligible: it needs a sub-second race between two tabs, the next Next day clears the flag, and a Collect due again shows as usual. Not fixed; recorded so a reviewer does not ask for it. |
| iOS `AnimalsWiringTests.testAChoreIsACheckOffAndTheRosterKeptInsideAndArtisanAreNot` (`AnimalsWiringTests.swift:73`) is not ported here. | It drives the screens' wiring: ASV-466 ports its Artisan half, ASV-467 its chores and kept-inside half. |
| An `UNSOURCED` product's Collect rule is tested on the pure `AnimalChoresModel.chores` with a test-only animal (`anUnsourcedProductHasNoCollectChore`). | The bundled tables hold no `UNSOURCED` product. |
| `AnimalRosterStore.remove(farmId, id)` clears every `lastCollected.<id>.*` text it reads fresh, where iOS `remove(_:products:)` clears the ids the caller passes (`AnimalRoster.swift:149-155`). | Same end state for every entry whose type the content has (its only stored key is `products[0]`); also clears an entry whose type is gone, where iOS leaves the text orphaned under a UUID never reused. The caller (ASV-466) needs no table lookup. |
| `toggle` also refuses a chore id that is not one of today's chores (recomputed from the fresh rows inside the lock), as iOS's `guard let row = rows.first … ?? allRowsUnfiltered().first …` (`:193`). Returns the new flag, or null when nothing was written. | iOS parity without trusting the drawn rows (LANES rule 2). |
| `RosterEntry.decode` keeps stored values as they are (no trim or count clamp); `RosterEntry(…)` (a companion `invoke`) normalises. | Swift's synthesised `init(from:)` bypasses the custom `init` (`AnimalRoster.swift:80-87`). |
| "N chores left today" and "N animals" are written in `AnimalChoresText` (`AnimalChoresModel.kt`) with the singular forms of the iOS catalog ("1 chore left today", "1 animal"). | `AnimalsText.kt` is ASV-466's file; it may move `animalCount` there. |

## Close-out

- Files: new `animals/{AnimalsDomains,RosterEntry,AnimalRosterStore,AnimalsBook,AnimalChoresModel}.kt`; `farm/DailyDomainRegistrations.kt` (one line plus its import); tests `animals/{AnimalRosterStoreTest,AnimalChoresModelTest,AnimalsBookTest}.kt`, one case in `farm/DailyDomainRegistrationsTest.kt`. No file outside the Files line.
- `./gradlew :app:testDebugUnitTest --tests '*animals*' --tests '*DailyDomainRegistrationsTest'`: 36 tests, 0 failures (35 at the first push; review fixes added `anUnsourcedProductHasNoCollectChore`). `lintDebug` green; the four python checks green.
- Lock check: with `AnimalRosterStore.lockFor` changed to return a new `Mutex()` per call, `twoConcurrentAddsKeepBothInTheIndex` fails (the index holds one of the two ids) and `twoQuickTogglesOfOneCollectEndUntickedWithNoLastCollected` fails ("two quick toggles end unticked": both writers read the flag unticked behind the query-callback gate and both tick). A decision from the drawn row is the same as no lock here (both models drew it unticked). Restored; both pass.
- Both race tests open their own in-memory database with a query callback (gated on `observeDomain` with the raced domain in the bind args) and build every raced `FarmStore` with `io = Dispatchers.IO` on a two-thread pool; never `RoomTestDb.io`.
