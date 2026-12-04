# ASV-496: Converge the viewed-player mechanisms on one helper, record the rule, and flip Artisan and Tiller under the lock

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | S6a-ASV-411, S6a-ASV-412, S6a-ASV-413, S6a-ASV-423 (all merged) |

**Origin:** added at the sprint-6a close (reviews of #256). It owns BACKLOG 13.0.1, 13.0.2 and 13.9.1. It lands before ASV-462, 466, 470, 473 and 481; their Depends on name it.

**Parity row:** `docs/parity/MATRIX.md` → Co-op players, per-player/shared progress

**iOS reference (at `034ccf35`):**
- `Packages/FarmStorage/Sources/FarmStorage/CoopPlayers.swift:375-408`: the viewed player, stored per farm.
- `StardewValleyGuide/StardewValleyGuide/SwiftData/SDTrackerProgressService.swift:52-62, 174-193, 233-250`: a store built with `player = .active(...)` resolves `farmhandID()` at each write.
- `Packages/AppShell/Sources/AppShell/AppShellCoop.swift:214-240` (`reloadForPlayerSwitch`).
- `Packages/FarmStorage/Sources/FarmStorage/TrackerProgress.swift:64-86` (`ProfessionToggle`).

## Problem

Sprint 6a shipped four mechanisms for a screen to know the viewed player. On `master` each one already follows the rule: it reads per farm after an activity recreation, and it looks the player up at write time. Passing tests pin this: `CoopChecklistsTest:377`, `CoopVillagersTest:336, 380`.

1. **ASV-412** `checklists/ChecklistPlayer.kt:35`: reads `coop.viewedPlayer(farmId)` (`viewedOn`, `:62`) and writes through `forWrite` (`:65`).
2. **ASV-413** `ui/shell/CoopViewer.kt`:
   - `CoopViewer.of` passes `coop::viewedPlayerId` (`:46`).
   - `HeldCoopViewer` (`:57`) follows the latest viewer through `update`, which each route calls from `rememberCoopViewer`. It reads the activity-scoped shell flow, re-handed after a recreation.
3. **ASV-411**:
   - `ui/villagers/VillagersNavGraph.kt`: `VillagersDependencies` is rebuilt per environment (`:87, :137`). `ui/villagers/ScheduleScreen.kt:76` reads `deps.viewedPlayer`.
   - `ui/today/TodayRoute.kt`: the `TodayNavigatorHolder` is fed from a `DisposableEffect` (`:80-81`). `today/TodayViewModel.kt:79, 175` reads `TodayDependencies.viewedPlayer`, the shell's flow.
4. **The harvest calculator** (`ui/crops/HarvestCalculatorScreen.kt:248-263`):
   - reads `coop.viewedPlayer(farmId)` with `distinctUntilChanged`;
   - writes through `CoopPlayers.viewedPlayerId(farmId)`.

The cost is the number of mechanisms, not a live bug:
- Four mechanisms, two of which depend on the activity-scoped `ShellEnvironment.viewedPlayer` flow being handed in again, are four places for sprint 6b's screens (ASV-462, 466, 470, 481) to copy wrongly. #244's blocking finding was exactly that: a holder keyed on the shell's flow froze.
- The comments still tell new code to re-key on the shell's `StateFlow`:
  - `ui/shell/ShellEnvironment.kt:37`
  - `farm/CoopPlayers.kt:76-77`
  - `ui/shell/CoopScreens.kt:97`
  - `ui/checklists/ChecklistsCoop.kt:9-10`
- Four villager write paths default their write player to the player captured when the source was built (`= { playerId }`):
  - `villagers/FriendshipProgress.kt:39`
  - `villagers/HeartEventProgress.kt:25`
  - `villagers/FriendshipListModel.kt:383`
  - `villagers/HeartEventsModel.kt:278`

  The screens pass the write-time lookup today, so this is latent: a new caller that leaves the default out writes for the build-time player.

Artisan and Tiller (BACKLOG 13.0.2) have a lost-tap bug:
- The calculator's switches send `on = !state.artisan` from the drawn state (`HarvestCalculatorScreen.kt:439-450` → `crops/HarvestCalculatorModel.kt:292, 295`).
- `SkillsProgress.setToggle` (`skills/SkillsProgress.kt:128-134`) writes that absolute value.
- So two quick taps both write `on`, and the second tap is lost.
- ASV-462 and 466 would copy the same pattern.

## Scope

- **The binding rule** (sprint-6a README decision 9):
  - A model reads the per-farm flow `coop.viewedPlayer(farmId)`, keyed with `distinctUntilChanged` (LANES rule 3).
  - A write looks up `CoopPlayers.viewedPlayerId(farmId)` inside the write.
  - Never `ShellEnvironment.viewedPlayer.value`.
  - Never a player captured when the source was built.
- **One helper, by generalising `ChecklistPlayer`.** Generalise `checklists/ChecklistPlayer.kt` and keep its name and package, so its 25 callers in the Checklists files stay untouched. It offers:
  - `viewedOn(farmId): Flow<String>`, which is `coop.viewedPlayer(farmId)` with `distinctUntilChanged`;
  - `forWrite(farmId): String`, which is `viewedPlayerId(farmId)`;
  - the host when there is no co-op service.

  Then move the others onto it, so that no model, holder or route reads the activity-scoped `ShellEnvironment.viewedPlayer` flow:
  - `CoopViewer` / `HeldCoopViewer`: `HeldCoopViewer` and `update` are deleted. The five S5 route holders build their source from the helper.
  - `VillagersDependencies.viewedPlayer` / `writePlayer`, and `ScheduleScreen`.
  - `TodayNavigatorHolder` and `TodayDependencies.viewedPlayer`.
  - The harvest calculator's private pair.

  The shell's flow stays only for the bar's switcher and the tab-pop watch (BACKLOG 13.1.7 may move the watch too).
- **Captured defaults.** Make the `writePlayer` parameter required (no `= { playerId }` default) at `FriendshipProgress.kt:39`, `HeartEventProgress.kt:25`, `FriendshipListModel.kt:383` and `HeartEventsModel.kt:278`. Every caller passes the helper's `forWrite`. Tests that want a fixed player say so.
- **Comments.** Rewrite the four comments above to the rule.
- **DECISIONS row (BACKLOG 13.9.1).** Add a row to `docs/parity/DECISIONS.md`: "Co-op viewed player: a model reads `coop.viewedPlayer(farmId)`; a write looks up `CoopPlayers.viewedPlayerId(farmId)` at write time; never the shell's `viewedPlayer` value, never a player captured when the source was built; one helper (`ChecklistPlayer`)". Cite #244 and this ticket.
- **Artisan and Tiller.** Add `SkillsProgress.flipToggle(toggle)`. Under `lockFor(farmId, playerId)` it:
  - reads the stored toggle;
  - writes the opposite as one raw text write (`on` or absent, as `setToggle`);
  - returns the new value.

  How it is used:
  - The `SkillsProgress` it runs on is built for the write player, looked up at write time.
  - The harvest calculator's switches call it.
  - `setToggle(on)` stays for callers that set an absolute value (save import).
  - Sprint 6b's chain calculator (ASV-462) and animal page (ASV-466) call `flipToggle`.

## Out of scope

- The switcher UI, `StardewShell.kt` and the tab-pop watch (BACKLOG 13.1.7).
- The Skills page's own profession rules (`SkillsProgress.toggle` with its branch rules).
- Sprint 6b's S6 screens: ASV-481 mounts the switcher on them and uses this helper.

**Files:**
- **Helper:** `checklists/ChecklistPlayer.kt`, generalised, with no caller edits in `ui/checklists/**`.
- **Shell:** `ui/shell/CoopViewer.kt`, and the five S5 route files that build it: `ui/achievements/AchievementsRoutes.kt`, `ui/equipment/EquipmentRoutes.kt`, `ui/monsters/MonstersRoutes.kt`, `ui/skills/SkillsRoutes.kt`, `ui/perfection/PerfectionRoutes.kt`.
- **Villagers:** `ui/villagers/VillagersNavGraph.kt`, `ui/villagers/ScheduleScreen.kt`, `villagers/FriendshipProgress.kt`, `villagers/HeartEventProgress.kt`, `villagers/FriendshipListModel.kt`, `villagers/HeartEventsModel.kt`.
- **Today:** `ui/today/TodayRoute.kt`, `today/TodayViewModel.kt`.
- **Crops:** `ui/crops/HarvestCalculatorScreen.kt`, `crops/HarvestCalculatorModel.kt`.
- **Skills:** `skills/SkillsProgress.kt`.
- **KDoc only:** `ui/shell/ShellEnvironment.kt`, `farm/CoopPlayers.kt`, `ui/shell/CoopScreens.kt`, `ui/checklists/ChecklistsCoop.kt`.
- **Docs:** `docs/parity/DECISIONS.md`, one row.

**Tests:**
- `test/…/skills/SkillsProgressTest.kt`
- `test/…/crops/HarvestCalculatorModelTest.kt`
- `test/…/ui/crops/HarvestCalculatorScreenTest.kt`
- `test/…/ui/shell/CoopSprintFiveTest.kt`, with `withTimeout` on its blocking calls (BACKLOG 13.8.6)
- `test/…/ui/checklists/CoopChecklistsTest.kt`
- `test/…/ui/villagers/CoopVillagersTest.kt`
- a Today recreation case (in `CoopVillagersTest` or a new `test/…/ui/today/CoopTodayTest.kt`)

About 500 lines.

## Acceptance criteria

- [ ] **One helper.** `grep -rn "HeldCoopViewer\|TodayNavigatorHolder" app/src/main` finds nothing. `grep -rn "environment.viewedPlayer\|\.viewedPlayer\.value\|LocalShellEnvironment.current.viewedPlayer" app/src/main` finds only the bar's switcher and the tab-pop watch. Both greps are recorded in the Close-out.
- [ ] **Recreation tests stay green, and a mutation proves they guard the new path.**
  - `CoopChecklistsTest:377` and `CoopVillagersTest:336, 380` (choose Sam, recreate, choose the host, the screen redraws the host's progress and a tick writes under `ProgressScope.HOST`) pass on the helper.
  - Today gains the same case.
  - Each case fails under one recorded mutation: the helper's read replaced by the player captured when the source was built, or by a non-re-keyed flow's first value.
- [ ] **Write-time test.** A write starts while Sam is viewed, through a source built for the host, and stores under Sam's id.
  - It fails when `forWrite` returns the player captured at source build (recorded).
  - The same holds for one villager write path once its `writePlayer` default is gone.
- [ ] **Race test for `SkillsProgress.flipToggle`.**
  - Two coroutines flip Artisan at once from a stored `on`, with a gate holding the first writer inside the lock.
  - The result is `on` again (two flips), never a lost flip.
  - It fails with the read moved outside the lock, or with `setToggle(!drawn)` (recorded).
  - It runs in `withTimeout`.
- [ ] **flipToggle's player is looked up at write time.** With Sam viewed after a calculator built for the host, a flip lands on Sam's row. It fails when the `SkillsProgress` is built once with the build-time player (recorded).
- [ ] `HarvestCalculatorScreenTest`: two quick taps on Artisan end where they began (off → on → off) on the stored row.
- [ ] The four comments say the rule: reads come from `coop.viewedPlayer(farmId)`, and writes call `viewedPlayerId(farmId)` at write time.
- [ ] DECISIONS row: reads `coop.viewedPlayer(farmId)`, writes `viewedPlayerId(farmId)` at write time (BACKLOG 13.9.1).
- [ ] No golden changes. Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Converge by generalising `ChecklistPlayer`, not by a new helper. | It already has the right read and write pair, and it has 25 callers. A new type would touch about 22 Checklists files for no behaviour change. |
| The harvest calculator's pair is the reference behaviour. | It is the only mechanism that never sees the activity-scoped flow. The others are right today only because each route hands that flow in again (README decision 9, #244). |
| `flipToggle` is new; `setToggle(on)` stays. | A flip must read the stored value under the lock (LANES rule 2). The save import writes absolute values (ASV-478). |
| Layer `ui`. | It edits route files and screens; the evidence is Compose screen tests. No golden changes, so no new shot is needed. |

## Close-out

(Implementer fills.)
