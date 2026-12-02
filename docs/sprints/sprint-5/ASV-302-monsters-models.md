# ASV-302: Port the kill goals, monster list and monster page models

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-301 |

**Parity row:** `docs/parity/MATRIX.md` → Monsters + eradication
**iOS reference (at `034ccf35`):** `Packages/MonstersFeature/Sources/MonstersFeature/MonstersViewModels.swift:20-32` (reload on appear and farm change), 58-81 (goal row: fraction, status text), 105-107 (`monsters.goals`, "Search monsters"), 141-143 and 271-272 (sort ties), 153-160 (hide-completed hides **claimed**; search matches goal or member name; empty states), 171-186 (Set kills parsing; claimed tickable below target), 197-203, 226-228 (`monsters.all`), 244 (`showsCompletedSection: false`), 270-286 (list: one plank per area, a monster under every area it lives in, subtitle, search by name, noMatches only), 343-376 (page: facts, goal line, spawn rows, drops); `MonstersFeature.swift:16-18` (kills = edit, claimed = check-off); tests `EradicationViewModelTests.swift`, `MonsterDetailViewModelTests.swift`.

## Scope

Under `…/monsters/`:

- `MonstersSource.kt`: one source per screen group (DECISIONS A14), over `EradicationProgress` and `MonsterReach` for the current farm; follows a farm switch; a failed table load throws (as `BooksSource.load`).
- `KillGoalsModel.kt`: list id `monsters.goals`, placeholder "Search monsters", sort In-game | A–Z (saved; ties as iOS), search session-only over goal and member names; rows: name, "Monsters: a, b", fraction `min(1, k/t)`, text "120 / 1000 · Reward claimed | Reward ready at the Guild | N to go", reward ("Reward:" + item "Name ×N" when N > 1, else the text); actions −10, −1, +1, +10, Set kills (trimmed input; non-integer writes nothing; negative → 0), claimed toggle; hide-completed hides claimed goals; empty states `allDone` (shows completed) and `noMatches` (clears search).
- `MonsterListModel.kt`: list id `monsters.all`, same placeholder and sort, no Completed section; planks per area in `MonsterArea` order, a monster in each of its areas; subtitle = unique location details joined ", " plus "Not reached yet"; row opens `monster/{id}`.
- `MonsterDetailModel.kt`: "Not reached yet" line; facts "HP x · Damage y · XP z", description, goal line "Slimes: k / t kills · state"; "Where it spawns" rows "Area · Floors a–b · Dangerous" (no action: the Cave Guide link is S7, iOS's nil `showCaveFloor`, `:351`); "Drops" chips "Name 9.5%" with the condition note, each opening its item; `null` for an unknown id.

## Out of scope

- Screens (ASV-303, 304). Cave Guide floor links (S7). Perfection's Monster Slayer count (ASV-318 reads `EradicationProgress`).

## Acceptance criteria

- [x] `KillGoalsModelTest`: ports `testTarget500CompleteAt500Not499`, `testClaimedHidesWhenHideCompleted`, `testSortInGameOrAlphabeticalSaved`, `testSearchMatchesGoalAndMembers`, `testRowShowsMembersRewardActions`, `testRewardChipOpensItem`, `testStepperAddRemove` (cite names); Set kills `" 12 "` → 12, `"abc"` → unchanged, `"-3"` → 0.
- [x] `MonsterListModelTest` / `MonsterDetailModelTest`: port `ListGroupsByArea`, list badge follows floor, list sorts/searches/clears, `RowOpensMonster`, `DetailFactsAndGoalProgress`, `DropChipsOpenItem`, `ShippedConditionalDropsShowNotes` (haunted-skull), and `WithoutShowCaveFloorNoTap` (no spawn row has an action).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (a) `EradicationProgress.setKills` takes the instance's lock; `step` calls a private unlocked `write` (a `Mutex` is not re-entrant). Test `EradicationProgressTest.setKillsWaitsForAStepInFlight`: without the lock it fails "was:<1>". `EradicationProgress.kt` added to Files. | Binding amendment from the ASV-301 review (#158). |
| (b) `MonstersSource` makes one `EradicationProgress` per farm id (`currentFarm().map { id }.distinctUntilChanged()`); a day change or context edit keeps it. Test `MonstersSourceTest.oneProgressPerFarmIdAcrossADayChange`: without `distinctUntilChanged` it fails with three instances. | Binding amendment (#158): the lock is per instance. |
| (c) The ASV-301 ticket's `MonsterText.chance` Decisions row corrected (purple slime `(O)485` at `0.125`, the one shipped third decimal); `MonstersRowsTest` asserts `chance(0.125) == "0.12%"` (Foundation `.toNearestOrEven`). Edits another ticket's file. | Binding amendment (#158). |
| (d) `MonsterText` doc comment: global search keeps its own area names (`MonsterSearchProvider.AREAS`), not these. | Binding amendment (#158). |
| (e) `MonsterReachTest.observeEmitsAgainWhenTheStoreChanges`: one kept-open collector sees floor, island and floor changes in order; the list and page tests also assert through their kept-open `stateIn` state after store writes. | Binding amendment (#158). |
| Kills and claims switch farms as one pair (`combine` inside one `flatMapLatest`), not two `flatMapLatest`s. | Two separate switches showed farm B's kills with farm A's claim for one frame ("0 / 500 kills · Reward claimed"); `MonsterDetailModelTest.detailFactsAndGoalProgress` caught it. |
| Models collect the store live (no `reads` counter / `reload()` bump). | Room flows re-emit on every write, which is iOS's reload-after-write and reload-on-farm-change. |
| Sort ties compare names with `String.compareTo`, not a collator. | iOS uses tuple `<` on `String` (`:141-143`, `:271-272`), not `localizedCompare`. |
| "Set kills" trims tabs and space separators only (iOS `.whitespaces`), then accepts `[+-]?digits` in `Int` range; an unknown goal id writes nothing and returns false. | iOS `Int(text.trimmingCharacters(in: .whitespaces))`; an unknown id has no row to show the write. |
| Item names come in as a lambda (`itemNames`) on the source; `load` wires the item graph; a missing name shows the raw id. | iOS `itemName` + `name(of:)`; the fixtures port iOS `MonstersFixtures.names` without building an item graph. |
| `MonsterSpawnRow.actionName` is always null and `openSpawn` does nothing. | iOS `showCaveFloor` is nil until the Cave Guide (S7), `:351`. |

## Close-out

Files: `…/monsters/{MonstersSource,KillGoalsModel,MonsterListModel,MonsterDetailModel}.kt` (new); `…/monsters/{EradicationProgress,MonsterText}.kt` (review amendments a, d); tests `test/…/monsters/{MonstersFixtures,MonstersSourceTest,KillGoalsModelTest,MonsterListModelTest,MonsterDetailModelTest}.kt` (new) and `{EradicationProgressTest,MonsterReachTest,MonstersRowsTest}.kt` (amendments a, e, c); `docs/sprints/sprint-5/ASV-301-*.md` Decisions row (amendment c).

- `KillGoalsModelTest` (11): `theKillCountPersistsPerFarm`, `theKillCountClampsAtZeroAndSetKillsParsesTrimmedWholeNumbers` (`" 12 "` → 12, `"abc"` → unchanged, `"-3"` → 0), `target500CompleteAt500Not499`, `claimedHidesWhenHideCompleted`, `claimedIsPerFarm`, `sortInGameOrAlphabeticalSaved`, `sortTiesAsIos`, `searchMatchesGoalAndMembers`, `rowShowsMembersRewardActions`, `rewardChipOpensItem`, `stepperAddRemove`.
- `MonsterListModelTest` (5): `listGroupsByArea`, `listBadgeFollowsFloor`, `listSortsSearchesClears`, `anEmptyTableShowsNoEmptyState`, `rowOpensMonster`.
- `MonsterDetailModelTest` (6): `withoutShowCaveFloorNoTap`, `dropChipsOpenItem`, `shippedConditionalDropsShowNotes` (haunted-skull), `detailFactsAndGoalProgress`, `notReachedYetFollowsTheStoredDeepestFloor`, `volcanoFollowsGingerIslandBothWays`.
- `MonstersSourceTest` (2): `oneProgressPerFarmIdAcrossADayChange`, `aFailedTableLoadThrows`.
