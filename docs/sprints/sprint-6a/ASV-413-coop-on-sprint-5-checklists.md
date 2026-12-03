# ASV-413: Put the switcher on the sprint-5 Checklists screens, with the shell's farm line and their own title in the first frame (BACKLOG 10.1.8, 11.1.4)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-407, ASV-414, ASV-445, ASV-446, ASV-447 (lane CK5 order) |

**Parity row:** `docs/parity/MATRIX.md` → Co-op players, per-player/shared progress (and the S5 rows' "co-op player switcher S6" notes: Monsters, Skills, Achievements, Equipment, Perfection)
**Backlog:** `docs/sprints/BACKLOG.md` 10.1.8 (the sprint-5 screens' part), 11.1.4 (deleted from the backlog by the sprint-6 plan).
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellCoop.swift:39` (skills: `skillLevel`, `professionToggles`, `mastery`), `:44` (achievements: `achievement`, `crafting`), `:45` (equipment: `equipmentOwned`), `:49` (monsters: `eradication`, `mines`), `:52-55` (perfection: per-player and shared sources), `:83-87` (all five are switcher screens); `PerfectionFeature.swift:256-265` (`scoredCounts`: on a co-op farm the counts are the highest player's, ASV-414; the switcher changes whose Stardrops, Shipping and candidates show); tests `AppShellTests/CoopChromeTests.swift:76`.

**The last S6a edit of `ui/perfection/PerfectionRoutes.kt`** (6b ASV-473 follows).

## Scope

- **Viewed player** for the Monsters (`monsters/MonstersSource.kt`, `EradicationProgress.kt`), Skills (`skills/SkillsSource.kt`, after ASV-446's lock), Achievements, Equipment (`equipment/EquipmentScreenSource.kt`) and Perfection (`ui/perfection/PerfectionRoutes.kt` `PLAYER_ID = ProgressScope.HOST`, `:133`, becomes the viewed player; `PerfectionSource.load` / `PerfectionSourceListTrackers.create` take it, `:119, 125`) sources and their pushed pages. Each holder keys on `(farmId, playerId)` with `distinctUntilChanged` (LANES rule 3); as iOS (D1), **a write looks the viewed player up at write time**: the write path reads `viewedPlayer.value` when it runs (then, inside its lock, the stored value fresh, LANES rule 2), never a player id captured when the screen or source was built. iOS screens get the coordinator's store, built with `player = .active(...)` (`StardewValleyGuide/StardewValleyGuide/SwiftData/SDTrackerProgressService.swift:52-62`), and each write resolves the row's player then: `update` (`:233-250`) → `rowPlayer` → `farmhandID()` (`:174-193`); only Perfection's co-op counts, the any-player gate and save import use `.pinned` stores. On a switch the visible screen is rebuilt at once (`reloadForPlayerSwitch`, `Packages/AppShell/Sources/AppShell/AppShellCoop.swift:214-240`), so no stale control survives: on Android the sources re-key on the viewed player through `distinctUntilChanged` and redraw on the flow's next emission (Room flows emit asynchronously; harmless, because a write reads the viewed player fresh), and ASV-407 pops the other tabs (review of #204, round 2, finding 2). The Perfection overall uses ASV-414's highest-player counts whoever is viewed.
- **Chrome** on the five roots (Monsters, Skills, Achievements, Equipment, Perfection) through `rememberCoopChrome` (ASV-407).
- **10.1.8**: `AchievementsListScreen.kt`, `SkillsRootScreen.kt`, `EquipmentRoutes.kt`, `MonstersRoutes.kt`, `PerfectionRoutes.kt` (Stardrops and Shipping, `:218-222`) and any other S5 screen still starting its farm line with `produceState(null)` read `rememberShellFarmName()`.
- **11.1.4**: `MonsterDetailScreen.kt` (about `:91-93`) and `SkillPageScreen.kt` (about `:71-72`) draw their own title in the first frame (from the route argument / table row, not after the model loads), as the equipment page does.

## Out of scope

- The highest-player rule itself (ASV-414). Obelisks and Golden Clock (6b ASV-473). Monster, skills, equipment follow-ups (ASV-445–447, before this).

**Files:** `…/ui/monsters/**`, `…/monsters/MonstersSource.kt`, `…/ui/skills/**`, `…/skills/SkillsSource.kt`, `…/ui/achievements/**`, `…/achievements/AchievementsModels.kt`, `…/ui/equipment/**`, `…/equipment/EquipmentScreenSource.kt`, `…/ui/perfection/{PerfectionRoutes,PerfectionScreen,StardropsListScreen,ShippingListScreen}.kt`, `…/perfection/PerfectionSource.kt`, their tests and the goldens that change. About 700 lines: above the usual 500 because it mounts the switcher and the farm line on five route files and their screens, mechanical edits that port few iOS lines (as ASV-412; accepted at plan review).

## Acceptance criteria

- [ ] `CoopSprintFiveTest` (`RoomTestDb`, host + Sam): `theFiveRootsShowTheChipOnlyOnACoopFarm`; `samsFarmingLevelIsNotTheHosts`; `aKillStepAnAchievementTickAndAnOwnedWeaponWithSamViewedLandOnSamsRows`; `perfectionsStardropsFollowTheSwitchWhileFarmerLevelIsTheHighestPlayers` (ASV-414).
- [ ] `aStepAfterASwitchToSam_landsOnSam` (Skills stepper): deterministic, no thread timing. With the host viewed, switch to Sam, wait until the screen shows Sam's values, then use the level stepper; the write lands on Sam's row and the host's row is unchanged (iOS: the rebuilt screen writes through the active-player store).
- [ ] `aStepReadsTheViewedPlayerAtWriteTime` (Skills stepper, the model's write path, no recomposition): build the source with the host viewed, set `viewedPlayer` to Sam without letting the screen redraw, then invoke the write; it lands on Sam's row (iOS `farmhandID()` at write time, `SDTrackerProgressService.swift:174-193, 233-250`). It fails when the write uses a player id captured when the source or screen was built (record the run).
- [ ] `SprintFiveFirstFrameTest` (10.1.8, 11.1.4): `theFarmLineDrawsInTheFirstFrame_<root>` for the five roots and Stardrops / Shipping, `theMonsterPageTitleIsGreenSlimeInTheFirstFrame`, `theSkillPageTitleIsFarmingInTheFirstFrame`; each fails on the old code (record one run).
- [ ] Every sprint-5 golden unchanged on a single-player farm.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
