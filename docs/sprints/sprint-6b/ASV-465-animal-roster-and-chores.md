# ASV-465: Store the animal roster and chores as iOS does, with chores cleared on Next day

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-460 |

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

- [ ] `AnimalChoresModelTest` ports every `AnimalChoresTests` case by name: `feedAppearsInWinterAndNotInSummerUnlessKeptInside`, `collectForAThreeDayProductAppearsOnlyOnDayThreeAfterTheLastCollection`, `untickingCollectTheSameDayClearsTheDayAgain`, `collectIsTheUsualProductAndADateMovedBackMakesItDue`, `aPigHasNoTruffleChoreInWinter`, `aPigKeptInsideHasNoTruffleChoreAndOutsideItHasOne`, `aDayAdvanceClearsTodaysChoresButKeepsTheRosterAndLastCollectedDays` (through `FarmStore.advanceDay` with `DailyDomainRegistrations.registerAll()`), `theCountDecrementsAsChoresAreCheckedAndMarkAllPettedChecksEveryPet`, `hideCompletedHidesDoneChoresAndSearchNarrowsButTheCountDoesNot`, `theChoresAreThoseOfTheCurrentFarm`, `myAnimalsOpensTheRosterAndCountsTheAnimals`.
- [ ] `AnimalRosterStoreTest`: `addEditRemovePersistAndSurviveANewStore`, `theRosterIsPerFarm`, `removingAnAnimalWithTickedChoresIsAnEditNotACheckOff` (remove clears the entry and its `lastCollected.*` texts, leaves chore flags), `anEntryWhoseTypeIsGoneIsNotDrawnAndItsRecordStays`; `theStoredTextIsIosBytes` pins one entry's exact JSON (`{"count":1,"id":"…","kind":"animal","name":"Hen","typeId":"white-chicken"}`) and the index text.
- [ ] Same test: `twoConcurrentAddsKeepBothInTheIndex`: two `add`s on **two threads** (`Dispatchers.IO`) both end in the index; it fails with the lock removed (close-out records how). `AnimalChoresModelTest` `twoQuickTogglesOfOneCollectEndUntickedWithNoLastCollected`: two concurrent toggles from two threads leave the flag and the `lastCollected` text consistent (both set or both clear); fails without the lock or with the drawn-state decision.
- [ ] `DailyDomainRegistrationsTest`: `animalChores` is registered; `animals` and `animalRoster` are not (ports `testTheCoordinatorRegistersTheAnimalChoresAsDaily`).
- [ ] Validate command green.
- [ ] Every race test in this ticket runs its writers on two real threads: each `FarmStore` it races is built with `io = Dispatchers.IO` (or over a database the test opens itself), never with `io = RoomTestDb.io`, which is one thread (`RoomTestDb.kt` about lines 48–71): a store built on it queues the second write behind the first, hiding the race (sprint-6a LANES rule 2).

## Decisions taken by agents

| Decision | Why |
|---|---|
| `toggle` decides from the flag read inside the lock, where iOS reads its drawn row (`AnimalChoresViewModel.swift:193-194`). | LANES rule 2; the same end state for one tap, and two quick taps cannot both tick. |
| `FarmStore.advanceDay` does not take the animals lock. | It clears flags only through `resetDailyDomains`; a tick racing a day change lands on one side of it, as on iOS. Recorded so a reviewer does not ask for it. |

## Close-out

(Implementer fills.)
