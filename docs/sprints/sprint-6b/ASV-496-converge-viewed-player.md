# ASV-496: Converge the viewed-player mechanisms, and flip Artisan and Tiller under the lock

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | S6a-ASV-411, S6a-ASV-412, S6a-ASV-413, S6a-ASV-423 (all merged) |

**Origin:** added at the sprint-6a close (review of #256). It owns BACKLOG 13.0.1, 13.0.2 and 13.9.1, and lands before ASV-462, 466, 470 and 481 (their Depends on name it).
**Parity row:** `docs/parity/MATRIX.md` → Co-op players, per-player/shared progress
**iOS reference (at `034ccf35`):**
- `Packages/FarmStorage/Sources/FarmStorage/CoopPlayers.swift:375-408`: the viewed player, stored per farm.
- `Packages/FarmStorage/Sources/FarmStorage/SDTrackerProgressService.swift:52-62, 174-193, 233-250`: a store built with `player = .active(...)` resolves `farmhandID()` at each write.
- `Packages/AppShell/Sources/AppShell/AppShellCoop.swift:214-240` (`reloadForPlayerSwitch`).
- `Packages/FarmStorage/Sources/FarmStorage/TrackerProgress.swift:64-86` (`ProfessionToggle`).

## Problem

Sprint 6a shipped four ways for a screen to know the viewed player. Only one of them is right after an activity recreation and at write time.

1. **ASV-412** `checklists/ChecklistPlayer.kt:35`: reads `coop.viewedPlayer(farmId)` (`viewedOn`, `:62`); writes through `forWrite` (`:65`).
2. **ASV-413** `ui/shell/CoopViewer.kt:36` (`CoopViewer`, `playerAt` `:38`) and `:57` (`HeldCoopViewer`, `playerAt` `:68`). These are held per screen group. They can freeze or need per-screen updates after recreation (#244's blocking finding was an A14 holder keyed on the shell's `StateFlow`).
3. **ASV-411** `ui/villagers/VillagersNavGraph.kt:71` (`VillagersDependencies`, `viewedPlayer` `:80`, `writePlayer` `:87`, key combine `:104-105`) and `ui/today/TodayRoute.kt:108-113` (`TodayNavigatorHolder`, fed at `:80-81`).
4. **The harvest calculator** (`ui/crops/HarvestCalculatorScreen.kt:248-263`). This one is **the model to follow**:
   - reads `coop.viewedPlayer(farmId)` with `distinctUntilChanged`;
   - writes through `CoopPlayers.viewedPlayerId(farmId)` looked up at write time.

The comments still tell new code to re-key on the shell's `StateFlow`:
- `ui/shell/ShellEnvironment.kt:37`
- `farm/CoopPlayers.kt:76-77`
- `ui/shell/CoopScreens.kt:97`
- `ui/checklists/ChecklistsCoop.kt:9-10`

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
- **One helper.** Move mechanisms 1–3 onto one shared helper and delete the other two. The helper is the harvest calculator's pair, promoted (for example `ChecklistPlayer`, generalised, or a new `farm/ViewedPlayer.kt`): `viewedPlayer(farmId): Flow<String>` and `suspend fun writePlayer(farmId): String`.
  - The sprint-4 and sprint-5 Checklists holders (`CoopViewer` / `HeldCoopViewer`), the Villagers screens and Today each read through it.
  - The harvest calculator calls it instead of its private copy.
  - The shell's `viewedPlayer` `StateFlow` stays for the bar's switcher and the tab-pop watch only (BACKLOG 13.1.7 may move the watch too).
- **Comments.** Rewrite the four comments above to the rule.
- **Artisan and Tiller.** Add `SkillsProgress.flipToggle(toggle)` (or `toggle(professionToggle)`). Under `lockFor(farmId, playerId)` it reads the stored toggle, writes the opposite as one raw text write (`on` or absent, as `setToggle`), and returns the new value.
  - The harvest calculator's switches call it for the write player looked up at write time.
  - `setToggle(on)` stays for callers that set an absolute value (save import).
  - Sprint 6b's chain calculator (ASV-462) and animal page (ASV-466) call `flipToggle`.

## Out of scope

- The switcher UI, `StardewShell.kt` and the tab-pop watch (BACKLOG 13.1.7).
- The Skills page's own profession rules (`SkillsProgress.toggle` with its branch rules).
- Sprint 6b's S6 screens: ASV-481 mounts the switcher on them and uses this helper.

**Files:** `checklists/ChecklistPlayer.kt` (or new `farm/ViewedPlayer.kt`); `ui/shell/CoopViewer.kt`; `ui/villagers/VillagersNavGraph.kt`; `ui/today/TodayRoute.kt`; `ui/crops/HarvestCalculatorScreen.kt`; `crops/HarvestCalculatorModel.kt`; `skills/SkillsProgress.kt`; the KDoc lines in `ui/shell/ShellEnvironment.kt`, `farm/CoopPlayers.kt`, `ui/shell/CoopScreens.kt` and `ui/checklists/ChecklistsCoop.kt`; the route files whose holders change (`ui/achievements/AchievementsRoutes.kt`, `ui/equipment/EquipmentRoutes.kt`, `ui/monsters/MonstersRoutes.kt`, `ui/skills/SkillsRoutes.kt`, `ui/perfection/PerfectionRoutes.kt`: the five that build `CoopViewer` today; and the sprint-4 Checklists files that call `ChecklistPlayer`, only if the helper's name changes).

**Tests:** `test/…/skills/SkillsProgressTest.kt`, `test/…/crops/HarvestCalculatorModelTest.kt`, `test/…/ui/crops/HarvestCalculatorScreenTest.kt`, `test/…/ui/shell/CoopSprintFiveTest.kt` (with `withTimeout` on its blocking calls, BACKLOG 13.8.6), the S4 co-op tests, `test/…/ui/villagers/CoopVillagersTest.kt`, a new `test/…/farm/ViewedPlayerTest.kt` if the helper is new.

About 450 lines.

## Acceptance criteria

- [ ] One viewed-player helper. `grep -rn "HeldCoopViewer\|TodayNavigatorHolder.*viewedPlayer\|writePlayer" app/src/main` finds only the helper and its callers (recorded in the Close-out), and no model or holder reads `ShellEnvironment.viewedPlayer.value` (`grep` recorded).
- [ ] **Recreation test**, for at least one Checklists screen group, one Villagers screen and Today:
  - choose Sam;
  - recreate the activity (`ActivityScenario.recreate()` or the shell test's equivalent);
  - choose the host;
  - the screen redraws the host's progress, and a tick writes under `ProgressScope.HOST`.
  - It fails on the old holder (recorded).
- [ ] **Write-time test:** a write started while Sam is viewed, whose source was built for the host, stores under Sam's id. It fails when the write uses the player captured at source build (recorded).
- [ ] **Race test** for `SkillsProgress.flipToggle`:
  - two coroutines flip Artisan at once from a stored `on`, with a gate holding the first writer inside the lock;
  - the result is `on` again (two flips), never a lost flip;
  - it fails with the read moved outside the lock, or with `setToggle(!drawn)` (recorded);
  - it runs in `withTimeout`.
- [ ] `HarvestCalculatorScreenTest`: two quick taps on Artisan end where they began (off → on → off) on the stored row.
- [ ] The four comments say the rule (reads `coop.viewedPlayer(farmId)`, writes `viewedPlayerId(farmId)` at write time).
- [ ] No golden changes. Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The harvest calculator's pair is the pattern every screen converges on. | It is the only one of the four that re-reads per farm after recreation and resolves the player at write time, as iOS's store does (README decision 9, #244). |
| `flipToggle` is new; `setToggle(on)` stays. | A flip must read the stored value under the lock (LANES rule 2). The save import writes absolute values (ASV-478). |
| Layer `logic`. | No drawn change; the evidence is model and screen tests, not a golden. |

## Close-out

(Implementer fills.)
