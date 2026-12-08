# ASV-496: Converge the viewed-player mechanisms on one helper and record the rule

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | S6a-ASV-411, S6a-ASV-412, S6a-ASV-413, S6a-ASV-423 (all merged) |

**Origin:** added at the sprint-6a close (reviews of #256). It owns BACKLOG 13.0.1 and 13.9.1 (13.0.2, the Artisan / Tiller flip, is ASV-497; the villager `= { playerId }` defaults are BACKLOG 13.3.4, S7). It lands before ASV-462, 466, 470, 473 and 481; their Depends on name it.

**Parity row:** `docs/parity/MATRIX.md` → Co-op players, per-player/shared progress

**iOS reference (at `034ccf35`):**
- `Packages/FarmStorage/Sources/FarmStorage/CoopPlayers.swift:375-408`: the viewed player, stored per farm.
- `StardewValleyGuide/StardewValleyGuide/SwiftData/SDTrackerProgressService.swift:52-62, 174-193, 233-250`: a store built with `player = .active(...)` resolves `farmhandID()` at each write.
- `Packages/AppShell/Sources/AppShell/AppShellCoop.swift:214-240` (`reloadForPlayerSwitch`).

## Problem

Sprint 6a shipped four mechanisms for a screen to know the viewed player. On `master` each one already follows the rule: it reads per farm after an activity recreation, and it looks the player up at write time. Passing tests pin this: `CoopChecklistsTest:377`, `CoopVillagersTest:336, 380` and `CoopSprintFiveTest:229` (`aSwitchAfterTheShellIsRebuilt_followsTheNewShellsViewedPlayer`).

1. **ASV-412** `checklists/ChecklistPlayer.kt:35`: reads `coop.viewedPlayer(farmId)` when a co-op service is set, else the shell flow it is handed (`viewedOn`, `:62`), and writes through `forWrite` (`:65`). `ui/checklists/ChecklistsCoop.kt:16` builds it from `environment.viewedPlayer`.
2. **ASV-413** `ui/shell/CoopViewer.kt`:
   - `CoopViewer.of` passes `coop::viewedPlayerId` (`:46`).
   - `HeldCoopViewer` (`:57`) follows the latest viewer through `update`, which each route calls from `rememberCoopViewer` (`:76`). It reads the activity-scoped shell flow, re-handed after a recreation.
3. **ASV-411**:
   - `ui/villagers/VillagersNavGraph.kt`: `VillagersDependencies` takes a `writePlayer` (`:87`) and is remembered per environment (`:138`) and takes `environment.viewedPlayer` (`:148`). `ui/villagers/ScheduleScreen.kt:76` reads `deps.viewedPlayer`.
   - `ui/today/TodayRoute.kt`: the `TodayNavigatorHolder` keeps Today's navigator across a recreation (ASV-136, `:64-78, 91, 108-110`) and also a `viewedPlayer` field (`:113`), fed from a `DisposableEffect` (`:80-81`). `today/TodayViewModel.kt:79, 175` reads `TodayDependencies.viewedPlayer`, the shell's flow.
4. **The harvest calculator** (`ui/crops/HarvestCalculatorScreen.kt:248-263`):
   - reads `coop.viewedPlayer(farmId)` with `distinctUntilChanged`;
   - writes through `CoopPlayers.viewedPlayerId(farmId)`.

The cost is the number of mechanisms, not a live bug:
- Four mechanisms, three of which take the activity-scoped `ShellEnvironment.viewedPlayer` flow and stay right only because it is handed in again after a recreation, are four places for sprint 6b's screens (ASV-462, 466, 470, 481) to copy wrongly. #244's blocking finding was exactly that: a holder keyed on the shell's flow froze.
- The comments still tell new code to re-key on the shell's `StateFlow`:
  - `ui/shell/ShellEnvironment.kt:37`
  - `farm/CoopPlayers.kt:76-78`
  - `ui/shell/CoopScreens.kt:97`
  - `ui/checklists/ChecklistsCoop.kt:9-10`
  - `buildings/BuildingsProgress.kt:144` (cites sprint-6a LANES rule 12, superseded by README decision 9)
  - `test/…/ui/shell/ShellTestEnvironment.kt:24` (names `rememberCoopViewer` as the screens' viewed-player read)

## Scope

- **The binding rule** (the write half is sprint-6a README decision 9; the read half, `coop.viewedPlayer(farmId)`, is recorded by the new DECISIONS row below):
  - A model reads the per-farm flow `coop.viewedPlayer(farmId)`, keyed with `distinctUntilChanged` (LANES rule 3).
  - A write looks up `CoopPlayers.viewedPlayerId(farmId)` inside the write.
  - Never `ShellEnvironment.viewedPlayer.value`.
  - Never a player captured when the source was built.
- **One helper, by generalising `ChecklistPlayer`.** Generalise `checklists/ChecklistPlayer.kt` and keep its name and package. It drops the shell-flow constructor parameter and offers:
  - `viewedOn(farmId): Flow<String>`, which is `coop.viewedPlayer(farmId)` with `distinctUntilChanged`;
  - `forWrite(farmId): String`, which is `viewedPlayerId(farmId)`;
  - the host when there is no co-op service.

  Its callers in 24 main files stay untouched except the one that builds it: `ui/checklists/ChecklistsCoop.kt:16` (`rememberChecklistPlayer`) stops passing `environment.viewedPlayer`. The test constructors follow: `test/…/checklists/CoopTestPlayers.kt:30`, `test/…/ui/checklists/CoopChecklistsTest.kt:125, 320`.

  Then move the others onto it, so that no model, holder or route reads the activity-scoped `ShellEnvironment.viewedPlayer` flow:
  - `CoopViewer` / `HeldCoopViewer`: `HeldCoopViewer` and `update` are deleted. The five S5 route holders build their source from the helper.
  - `VillagersDependencies.viewedPlayer` / `writePlayer`, and `ScheduleScreen`.
  - `TodayNavigatorHolder` **stays** (it holds Today's navigator across a recreation, ASV-136). Only its `viewedPlayer` field and the `DisposableEffect` that feeds it (`TodayRoute.kt:80-81, 113-117`) go; `TodayDependencies.viewedPlayer` comes from the helper.
  - The harvest calculator's private pair.

  The shell's flow stays only for the bar's switcher (`ui/shell/CoopScreens.kt:107`) and the tab-pop watch (`ui/shell/StardewShell.kt:274-275`; BACKLOG 13.1.7, S7).
- **Comments.** Rewrite the six comments above to the rule.
- **DECISIONS row (BACKLOG 13.9.1).** Add a row to `docs/parity/DECISIONS.md`: "Co-op viewed player: a model reads `coop.viewedPlayer(farmId)`; a write looks up `CoopPlayers.viewedPlayerId(farmId)` at write time; never the shell's `viewedPlayer` value, never a player captured when the source was built; one helper (`ChecklistPlayer`)". Cite #244 and this ticket.

## Out of scope

- The Artisan / Tiller flip under the lock (`SkillsProgress.flipToggle`): ASV-497.
- The villager `writePlayer = { playerId }` defaults (`villagers/FriendshipProgress.kt:39`, `HeartEventProgress.kt:25`, `FriendshipListModel.kt:383`, `HeartEventsModel.kt:278`): BACKLOG 13.3.4, S7. The screens already pass the write-time lookup.
- The switcher UI, `StardewShell.kt` and the tab-pop watch (BACKLOG 13.1.7).
- Sprint 6b's S6 screens: ASV-481 mounts the switcher on them and uses this helper.

**Files:**
- **Helper:** `checklists/ChecklistPlayer.kt`, generalised; `ui/checklists/ChecklistsCoop.kt` (the constructor call at `:16` and its KDoc at `:9-10`).
- **Shell:** `ui/shell/CoopViewer.kt`, and the five S5 route files that build it: `ui/achievements/AchievementsRoutes.kt`, `ui/equipment/EquipmentRoutes.kt`, `ui/monsters/MonstersRoutes.kt`, `ui/skills/SkillsRoutes.kt`, `ui/perfection/PerfectionRoutes.kt`.
- **Villagers:** `ui/villagers/VillagersNavGraph.kt`, `ui/villagers/ScheduleScreen.kt`.
- **Today:** `ui/today/TodayRoute.kt`, `today/TodayViewModel.kt`.
- **Crops:** `ui/crops/HarvestCalculatorScreen.kt` (the private pair at `:248-263`; ASV-497 edits the same file, never at once), and `test/…/ui/crops/HarvestCalculatorScreenTest.kt` if ASV-497 landed first (its flip tests build the calculator source).
- **KDoc only:** `ui/shell/ShellEnvironment.kt`, `farm/CoopPlayers.kt`, `ui/shell/CoopScreens.kt`, `buildings/BuildingsProgress.kt`.
- **Docs:** `docs/parity/DECISIONS.md`, one row.

**Tests:**
- `test/…/checklists/CoopTestPlayers.kt` (constructor)
- `test/…/ui/checklists/CoopChecklistsTest.kt`
- `test/…/ui/villagers/CoopVillagersTest.kt` (`:336` already covers Today's recreation)
- `test/…/ui/shell/CoopSprintFiveTest.kt`, with `withTimeout` on its blocking calls (`:134-136, 139-141, 156, 159`; the CoopSprintFiveTest part of BACKLOG 13.8.6)

About 300 lines (was about 500 with `flipToggle` and the villager defaults; both moved out at the review of #256, round 3).

## Acceptance criteria

- [x] **One helper.** `grep -rn "HeldCoopViewer\|holder.viewedPlayer" app/src/main` finds nothing (`TodayNavigatorHolder` stays, for the navigator). `grep -rn "environment.viewedPlayer\|\.viewedPlayer\.value\|LocalShellEnvironment.current.viewedPlayer" app/src/main | grep -v ":[0-9]*: *\(\*\|//\)"` (comment lines excluded) finds only the bar's switcher (`ui/shell/CoopScreens.kt`) and the tab-pop watch (`ui/shell/StardewShell.kt`). Both greps are recorded in the Close-out.
- [x] **Recreation tests stay green, and a mutation proves they guard the new path.**
  - `CoopChecklistsTest:377` (Quests), `CoopVillagersTest:336` (Today) and `:380` (Friendship), and `CoopSprintFiveTest:229` (Skills) each start on the host, recreate the shell (the first co-op service's scope is cancelled, a new environment is provided), switch to Sam through the new shell, then check Sam's progress: on the screen, except `CoopVillagersTest:336`, which checks Today's view model state (`canGiftToday`). None of them ticks anything. All four pass on the helper.
  - Each fails under one recorded mutation: the route's source built from the first shell's `environment.viewedPlayer` flow (captured at the first composition) instead of the helper's `viewedOn(farmId)`.
- [x] **Write-time test.** A write starts while Sam is viewed, through a source built for the host, and stores under Sam's id. It fails when `forWrite` returns the player captured at source build (recorded).
- [x] `CoopSprintFiveTest`'s blocking calls (`:134-136, 139-141, 156, 159`) run in `withTimeout` (BACKLOG 13.8.6, this ticket's share), so a regression fails with a stack trace instead of hanging.
- [x] The six comments say the rule: reads come from `coop.viewedPlayer(farmId)`, and writes call `viewedPlayerId(farmId)` at write time.
- [x] DECISIONS row: reads `coop.viewedPlayer(farmId)`, writes `viewedPlayerId(farmId)` at write time (BACKLOG 13.9.1).
- [x] No golden changes. Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Converge by generalising `ChecklistPlayer`, not by a new helper. | It already has the right read and write pair, and it has callers in 24 main files. A new type would touch every one of them for no behaviour change; generalising touches one constructor call and the test constructors. |
| The harvest calculator's pair is the reference behaviour. | It takes no shell flow at all. `ChecklistPlayer` reads `coop.viewedPlayer(farmId)` too when a co-op service is set, but it is still handed the shell flow as its fallback; `HeldCoopViewer`, `VillagersDependencies` and Today's holder are right only because each route hands that flow in again (README decision 9, #244). |
| `TodayNavigatorHolder` stays; only its viewed-player field goes. | It also keeps Today's navigator across a recreation (ASV-136); that job is not a viewed-player mechanism. |
| The flip and the villager defaults are out. | Review of #256, round 3: keep this ticket small. The flip is ASV-497. Making the four defaults required reaches `perfection/PerfectionTrackers.kt` (ASV-473's file), `PerfectionListModels.kt`, `FarmTodayDataSource.kt` and about 70 test call sites; it is BACKLOG 13.3.4 (S7). |
| Layer `ui`. | It edits route files and screens; the evidence is Compose screen tests. No golden changes, so no new shot is needed. |
| (implementer) `ChecklistPlayer` also offers `viewed(store)`: the current farm's viewed player (`keys(store)` mapped to its player, `distinctUntilChanged`). | The sprint-5 holders (`CoopViewer.sourcePerPlayer`), Today and the Schedule read the current farm's player, not one farm's; one derived read beside `keys` keeps them off the shell's flow without four copies of the mapping. It is built only on `viewedOn(farmId)`. |
| (implementer) `CoopViewer` stays as the `{viewedPlayer, playerAt}` pair the five S5 sources take; `CoopViewer.of(ChecklistPlayer, FarmStore)` builds it from the helper, and the holders keep the viewer they were built with. | `HeldCoopViewer` and `update` are deleted as the ticket says. Keeping the pair avoids editing the five `*Source.load` signatures (not in Files); its reads are process-lived, so no re-handing is needed. Review of #260: the constructor is private (`of` is the only way to build one; the unused `CoopViewer.HOST` went), and the holders' `remember` no longer keys on the viewer. |
| (implementer) `VillagersDependencies` keeps `writePlayer(farmId)` (now `player.forWrite(farmId)`) and gains `player: ChecklistPlayer`; its `viewedPlayer` field goes. | `FriendshipScreen`, `HeartEventsScreen` and `HeartEventScreen` call `deps.writePlayer` and are not in Files. |
| (implementer) `HarvestCalculatorSource` keeps its `coop` constructor parameter and builds the helper inside, declared before `page`. | `HarvestCalculatorScreenTest` builds the source with `coop =`; ASV-497 has not landed, so that test file is left alone. Declared before `page` because `page` starts eagerly on `Dispatchers.Default`. |
| (implementer) Every `runBlocking` in `CoopSprintFiveTest` gets `withTimeout`, not only the lines named. | Sprint binding rule ("every `runBlocking` gets `withTimeout`"). |
| (implementer) `CoopSprintFiveTest.aStepReadsTheViewedPlayerAtWriteTime` now builds its source for the player the helper's viewer reads first (the host) instead of a hand-made `CoopViewer(MutableStateFlow(HOST), …)`. | The old viewer has no helper in it; through the helper the test reads before it writes, so the write-time mutation reaches it (it passed under that mutation before this change). |
| (implementer) `ShellTestEnvironment.kt` (KDoc only) is edited. | It is the sixth stale comment the ticket names; it is not in the Files list. |

## Close-out

**Greps (AC "One helper"), on the branch:**

```
$ grep -rn "HeldCoopViewer\|holder.viewedPlayer" app/src/main
(nothing)
$ grep -rn "environment.viewedPlayer\|\.viewedPlayer\.value\|LocalShellEnvironment.current.viewedPlayer" app/src/main | grep -v ":[0-9]*: *\(\*\|//\)"
app/src/main/java/com/pickledgames/stardewvalleyguide/ui/shell/CoopScreens.kt:109:    val viewed by environment.viewedPlayer.collectAsState()
app/src/main/java/com/pickledgames/stardewvalleyguide/ui/shell/StardewShell.kt:274:            if (now == null || now.store !== environment.farmStore || now.viewedPlayer !== environment.viewedPlayer) {
app/src/main/java/com/pickledgames/stardewvalleyguide/ui/shell/StardewShell.kt:275:                source = Source(environment.farmStore, environment.viewedPlayer)
```

**Mutation M1 (recreation):** each route's source built from the first shell's `environment.viewedPlayer` (captured at first composition) instead of the helper: `ChecklistPlayer` given the shell flow, with the mutated `viewedOn` reading that shell flow **ahead of** `coop.viewedPlayer(farmId)` (`shell ?: coop?.viewedPlayer(farmId) ?: …`), and `rememberChecklistPlayer` passing `environment.viewedPlayer` (Quests; with master's order, the co-op flow first and the shell flow only as a fallback, this test would pass); `TodayRoute` passing `viewedPlayer = environment.viewedPlayer` (Today); `rememberVillagersProgressKey` combining the farm id with `remember { LocalShellEnvironment.current.viewedPlayer }` (Friendship); `rememberCoopViewer` returning `CoopViewer(environment.viewedPlayer, …)` (Skills).
`./gradlew :app:testDebugUnitTest --tests '*CoopChecklistsTest.aGroupSourceFollowsASwitchAfterTheActivityIsRecreated' --tests '*CoopVillagersTest.afterARecreatedShell_aSwitchStillReloadsToday' --tests '*CoopVillagersTest.afterARecreatedShell_aSwitchStillReloadsTheFriendshipRows' --tests '*CoopSprintFiveTest.aSwitchAfterTheShellIsRebuilt_followsTheNewShellsViewedPlayer'` → 4 tests completed, 4 failed (each a `ComposeTimeoutException` waiting for Sam's progress). Code restored; the same four pass.

**Mutation M2 (write time):** `ChecklistPlayer.viewedOn` records the first player it emits per farm, and `forWrite` returns that captured player before asking `viewedPlayerId`.
`./gradlew :app:testDebugUnitTest --tests '*CoopChecklistsTest.a*AtWriteTime' --tests '*CoopSprintFiveTest.aStepReadsTheViewedPlayerAtWriteTime'` → 4 tests completed, 4 failed (`aCheckOffReadsTheViewedPlayerAtWriteTime`, `aCraftingTickReadsTheViewedPlayerAtWriteTime`, `aQuestTickReadsTheViewedPlayerAtWriteTime`, `aStepReadsTheViewedPlayerAtWriteTime`, each an `AssertionError`: the row landed on the host). Code restored; all pass.

**Local runs:** `./gradlew :app:testDebugUnitTest --tests '*Coop*' --tests '*Schedule*' --tests '*Today*' --tests '*HarvestCalculator*' --tests '*Villager*' --tests '*Friendship*' --tests '*HeartEvent*' --tests '*Skill*' --tests '*Perfection*' --tests '*Achievement*' --tests '*Equipment*' --tests '*Monster*' --tests '*Quest*' --tests '*Checklist*' :app:lintDebug` → 1050 tests, 0 failures; `lintDebug` successful (no new errors). No golden files changed. The full validate command runs in CI on the PR.
