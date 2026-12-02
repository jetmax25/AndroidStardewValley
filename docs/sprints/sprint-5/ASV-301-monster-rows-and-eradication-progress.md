# ASV-301: Type the monster and kill-goal tables, and store kills and claimed rewards

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Monsters + eradication
**iOS reference (at `034ccf35`):** `Packages/GuideData/Sources/GuideData/GDMonsters.swift:9-117` (row types), `PipelineRows.swift:676-765` (decoding: a row with an unknown area, condition or season is dropped), `PipelineGuideDataLoader.swift:607-611` (both tables sorted by `inGameOrder`); `Packages/MonstersFeature/Sources/MonstersFeature/MonstersProgress.swift:10-92` (domain, kills, claimed, reach), `MonsterText.swift:11-53` (area titles, floor and chance text); `Packages/FarmStorage/Sources/FarmStorage/ProgressScope.swift:49, 80`; tests `MonstersFeatureTests/EradicationViewModelTests.swift` (domain and progress cases), `MonsterDetailViewModelTests.swift` (reach cases).

## Scope

Under `…/monsters/` (new package):

- `MonstersRows.kt`: `MonsterRow` (id, name, inGameOrder, hp, damage, xp, description, eradicationGroupId, locations {area, floorMin, floorMax, dangerousOnly}, drops {itemId, chancePercent, condition, conditionNote, season, exclusiveGroup}) and `EradicationGoalRow` (id, name, inGameOrder, memberMonsterIds, killTarget, reward {itemId, quantity, text}), typed with `GuideData.typedTable("Monsters", …)` / `("EradicationGoals", …)`; unknown area / condition / season drops the row (iOS `PipelineRows.swift:676-736`); both sorted by `inGameOrder`. `MonsterArea` in iOS order: The Mines, Skull Cavern, Volcano Dungeon, Quarry Mine, Mutant Bug Lair, Elsewhere (`MonsterText.swift:11-20`).
- `EradicationProgress.kt`: `DOMAIN = "eradication"` (per-player, test asserts `ProgressScope.of`); kills = int slot under the goal id (absent = 0), `setKills` clamps at 0 and saturates on overflow, `step(delta)`; claimed = completed slot under `claimed.<goalId>` (`MonstersProgress.swift:13-50`), toggled through `FarmStore.toggleCompleted` (a check-off), kills through `FarmStore.setValue` (an edit). One `Mutex` per source guards a read-then-write step, with a test that fails without it (two concurrent `+1` steps must give 2; DECISIONS A14).
- `MonsterReach.kt`: Mines reached when `floorMin` (default 1) ≤ `mines`/`deepestFloor` (shared int, read only); Volcano when `FarmContext.gingerIslandUnlocked`; every other area always; "Not reached yet" only when a monster has locations and none is reached (`MonstersProgress.swift:59-92`). Dangerous mode is not read (iOS `:59-62`).
- `MonsterText.kt`: area titles; floor text "Floors 31–39", "Floor 5", "· Dangerous"; drop chance "9.5%" (`MonsterText.swift:22-53`).

## Out of scope

- List, goals and page models (ASV-302); screens. The `mines` writer (S7 Cave Guide). Save-import kill writes (S6). Co-op player switch (S6): the host player.
- `search/providers/WorldSearchRows.kt`'s search-only `MonsterRow` stays (renamed internal by ASV-340); this ticket's row lives in `monsters/` under its own name if the names clash (`MonsterTableRow`).

## Acceptance criteria

- [ ] `MonstersRowsTest` (bundled tables): 52 monsters, 12 goals, in `inGameOrder`; locations by area 48 / 15 / 13 / 8 / 3 / 2 (mines, skullCavern, other, volcano, quarryMine, bugLair); a row with area `monsoon` is dropped; `magma-sprites`' reward is text "Marlon's Phone Number".
- [ ] `EradicationProgressTest`: ports `testDomainAndIDs`, `testKillCountPersistsPerFarm`, `testClampsAtZero`, `testClaimedIsPerFarm` (cite the iOS names); concurrent steps test fails with the `Mutex` removed (record how it was checked).
- [ ] `MonsterReachTest`: ports the "not reached follows deepest floor", "volcano follows Ginger Island", "reachable area never badged" cases.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/monsters/{MonstersRows,EradicationProgress,MonsterReach,MonsterText}.kt` (new); tests `test/…/monsters/{MonstersRowsTest,EradicationProgressTest,MonsterReachTest}.kt`. About 400 lines.
