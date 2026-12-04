# ASV-413: Put the switcher on the sprint-5 Checklists screens, with the shell's farm line and their own title in the first frame (BACKLOG 10.1.8, 11.1.4)

| Status | Layer | Depends on |
|--------|-------|------------|
| done | ui | ASV-407, ASV-414, ASV-445, ASV-446, ASV-447 (lane CK5 order) |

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

- [x] `CoopSprintFiveTest` (`RoomTestDb`, host + Sam): `theFiveRootsShowTheChipOnlyOnACoopFarm`; `samsFarmingLevelIsNotTheHosts`; `aKillStepAnAchievementTickAndAnOwnedWeaponWithSamViewedLandOnSamsRows`; `perfectionsStardropsFollowTheSwitchWhileFarmerLevelIsTheHighestPlayers` (ASV-414).
- [x] `aStepAfterASwitchToSam_landsOnSam` (Skills stepper): deterministic, no thread timing. With the host viewed, switch to Sam, wait until the screen shows Sam's values, then use the level stepper; the write lands on Sam's row and the host's row is unchanged (iOS: the rebuilt screen writes through the active-player store).
- [x] `aStepReadsTheViewedPlayerAtWriteTime` (Skills stepper, the model's write path, no recomposition): build the source with the host viewed, set the viewed player to Sam without letting the screen redraw, then invoke the write; it lands on Sam's row (iOS `farmhandID()` at write time, `SDTrackerProgressService.swift:174-193, 233-250`). It fails when the write uses a player id captured when the source or screen was built (record the run).
- [x] `SprintFiveFirstFrameTest` (10.1.8, 11.1.4): `theFarmLineDrawsInTheFirstFrame_<root>` for Skills, Achievements, Equipment, Perfection, **Kill goals and the monster list** (amended: see Decisions) and Stardrops / Shipping, `theMonsterPageTitleIsGreenSlimeInTheFirstFrame`, `theSkillPageTitleIsFarmingInTheFirstFrame`; each fails on the old code (record one run).
- [x] Every sprint-5 golden unchanged on a single-player farm.
- [x] Validate command green. (CI on the PR.) **Close-out:** CI `build` green on PR #245's head `35a7826a` (the full validate command on Linux).

## Decisions taken by agents

| Decision | Why |
|---|---|
| **Binding orchestrator decision (overrides README decision 9 and this ticket's Scope text):** a co-op write calls `CoopPlayers.viewedPlayerId(farmId)` at write time; it never reads `viewedPlayer.value` or the player the screen drew. The five sources take `playerAt: suspend (farmId) -> String`; the holders pass `CoopViewer.playerAt` (`coop::viewedPlayerId`). Test hosts that check co-op writes therefore build a real `CoopPlayers`. | Orchestrator ruling for ASV-413 (iOS `farmhandID()` re-reads the stored active player on each `update`). |
| With no co-op service (`ShellEnvironment.coop == null`, a host with no shell) the write-time lookup is the host. The sources' `playerAt` defaults to the host too. | The decision above forbids `viewedPlayer.value`; with no `CoopPlayers` there is no other stored player to read. Only shell-less test hosts reach it. |
| One source per viewed player: each group holder builds its source through `CoopViewer.sourcePerPlayer` (`viewedPlayer.distinctUntilChanged().flatMapLatest { channelFlow { send(build(scope, player)) } }`), keyed on the farm id inside the source (LANES rule 3). The previous source stays drawn until the new one is built. | Perfection's calculator, next-step feed and Achievements' counter are built per player; one per-player rebuild covers all five groups with no edit to their models. iOS also rebuilds the screen on a switch (`reloadForPlayerSwitch`). |
| New `ui/shell/CoopViewer.kt` (the viewer, `rememberCoopViewer`, `sourcePerPlayer`) and new test helper `test/…/ui/shell/ShellTestEnvironment.kt`. **Files outside the Files line** (both new files; nothing existing outside the line was edited). | One helper for five groups instead of five copies. New files collide with no open ticket. |
| **AC amendment (10.1.8, Monsters):** `theFarmLineDrawsInTheFirstFrame_<root>` tests the Kill goals and monster list bars in place of the Monsters root. | ASV-445 removed the Monsters root's farm line to match iOS (`MonstersFeature.swift:78-81`); the root has no farm line to test. Orchestrator instruction. |
| Screens hosted without the shell (screenshot tests, a few screen tests) now get a `ShellEnvironment` (`shellTestEnvironment` / `liveShellEnvironment`), with the farm line as the shell builds it. | The bars read `rememberShellFarmName()`, `rememberCoopChrome` and `rememberCoopViewer()` from `LocalShellEnvironment`. Goldens are unchanged because the farm line text is the same. |
| First-frame titles (11.1.4) come from the route id: `monsterTitleFromId` (`green-slime` → "Green Slime") and `skillTitleFromId` (`farming` → "Farming"; a `profession.<id>` keeps "Skills" until the tables are read). A test checks every bundled monster and skill row. | The tables load asynchronously, so a page with its own holder has no row in its first frame. Every bundled id, title-cased, is the row's name; `everyBundledMonsterAndSkill_hasItsNameAsItsFirstFrameTitle` fails if one ever differs. |
| Equipment lock (BACKLOG 12.1, equipment part): `EquipmentScreenSource.lockFor(farmId, playerId)` is a process-wide map. The box resolves the write-time player, takes that farm's and player's lock, reads the flags fresh and decides inside it. | LANES rule 2. `FarmStore.toggleCompletedIf` cannot hold the decision, because the guard also reads the mastery flag and the farm context. |
| The holders survive activity recreation (they are ViewModels), but the shell's viewed-player flow lives in the activity's scope. So each holder keeps a `HeldCoopViewer`, which every screen updates with the shell's current viewer. Reads follow the latest flow, and writes ask the latest `CoopPlayers`. | The warning from the #244 (ASV-412) review: a holder that captured the first shell's flow froze after a rotation. `aSwitchAfterTheShellIsRebuilt_followsTheNewShellsViewedPlayer` rebuilds the shell and then switches. |
| Perfection's list guard (`PerfectionSourceListTrackers.snapshot`) reads the write-time player's rows. `PerfectionSourceHolder.PLAYER_ID` is removed. | The guard must read the rows the write lands on. |

## Close-out

**Built.**
- **Viewed player.** The Monsters, Skills, Achievements, Equipment and Perfection sources read as the player their holder built them for. Each write asks `playerAt(farmId)` at write time:
  - `MonstersSource.write`, `SkillsSource.write` (its guard snapshot is the writer's), `AchievementsSource.write`;
  - `EquipmentScreenSource.toggle`, `PerfectionSource.toggleStardrop` / `toggleShipped`.
  - The holders (`MonstersRoutes`, `SkillsRoutes`, `AchievementsRoutes`, `EquipmentRoutes`, `PerfectionRoutes`) build one source per viewed player (`sourcePerPlayer`).
- **Chrome.** `rememberCoopChrome` is on the bars of the Monsters, Skills, Achievements, Equipment and Perfection roots. It shows the switcher only on a farm with more than one player.
- **10.1.8.** Every S5 screen's farm line now reads `rememberShellFarmName()`. The five `remember…FarmName` (`produceState(null)`) helpers are deleted.
- **11.1.4.** The monster and skill pages draw their own title in the first frame.
- **Owned fixes from earlier reviews:**
  1. The Monsters AC is amended (above).
  2. The `MonstersSource` KDoc names the process-wide lock.
  3. In `MonsterDetailModelTest`, the recorder is cancelled only after it has recorded farm B's line.
  4. The equipment lock is process-wide, with a two-thread test.
  5. `SkillsScreenTest`: `label`, `stateOf` / `levelValue` and `isSelected` are null-safe through `node(tag)`, and a `waitForTag` follows Back.
  6. The `SkillPageScreen` KDoc names `SkillsProgress.lockFor`.

**Tests.** All green locally: the monsters, skills, equipment, achievements and perfection packages, their `ui` packages, and `ui.shell`, with `-Proborazzi.test.verify=true`. No golden changed. Each new test was run against a mutation:

| Test | Mutation | Failure |
|---|---|---|
| `aStepReadsTheViewedPlayerAtWriteTime` | `SkillsSource.write` uses the source's `playerId` | `AssertionError` at `CoopSprintFiveTest.kt:330` ("the step missed Sam") |
| `SprintFiveFirstFrameTest`, all 8 farm-line cases | the screens' old `produceState(null) { currentFarm()… }` | the "<title>, Test Farm" node does not exist in the first frame |
| `theMonsterPageTitleIsGreenSlimeInTheFirstFrame`, `theSkillPageTitleIsFarmingInTheFirstFrame` | the old group-title fallback | the bar reads "Monsters" / "Skills" |
| `aSwitchAfterTheShellIsRebuilt_followsTheNewShellsViewedPlayer` | the holder never updated with the new shell's viewer | `ComposeTimeoutException`: the root stays on the host's level 3 |
| `EquipmentToggleRaceTest` | `lockFor` returns a new `Mutex` per call | expected `[]` but was `[dragontooth-cutlass]` |

One combined local run of all eleven packages stalled past 30 minutes with no failure. Run package by package, the same tests are all green: `SprintFiveFirstFrameTest` 11/11, `CoopSprintFiveTest` 7/7. The cause of the stall was not found. It may have been machine load, because other agents' Gradle test workers were running at the same time.
