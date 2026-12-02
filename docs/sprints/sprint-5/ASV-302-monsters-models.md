# ASV-302: Port the kill goals, monster list and monster page models

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-301 |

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

- [ ] `KillGoalsModelTest`: ports `testTarget500CompleteAt500Not499`, `testClaimedHidesWhenHideCompleted`, `testSortInGameOrAlphabeticalSaved`, `testSearchMatchesGoalAndMembers`, `testRowShowsMembersRewardActions`, `testRewardChipOpensItem`, `testStepperAddRemove` (cite names); Set kills `" 12 "` → 12, `"abc"` → unchanged, `"-3"` → 0.
- [ ] `MonsterListModelTest` / `MonsterDetailModelTest`: port `ListGroupsByArea`, list badge follows floor, list sorts/searches/clears, `RowOpensMonster`, `DetailFactsAndGoalProgress`, `DropChipsOpenItem`, `ShippedConditionalDropsShowNotes` (haunted-skull), and `WithoutShowCaveFloorNoTap` (no spawn row has an action).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/monsters/{MonstersSource,KillGoalsModel,MonsterListModel,MonsterDetailModel}.kt` (new); tests under `test/…/monsters/`. About 500 lines.
