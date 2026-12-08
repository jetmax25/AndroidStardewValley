# ASV-497: Flip Artisan and Tiller under the lock

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | S6a-ASV-422, S6a-ASV-423 (both merged) |

**Origin:** split out of ASV-496 at the sprint-6a close (review of #256, round 3). It owns BACKLOG 13.0.2. It has no sprint-6b dependency. It lands before ASV-462 and 466; their Depends on name it.

**Parity row:** `docs/parity/MATRIX.md` → Crops (profit, my plantings, fruit trees, best use)

**iOS reference (at `034ccf35`):**
- `Packages/FarmStorage/Sources/FarmStorage/TrackerProgress.swift:64-86` (`ProfessionToggle`).
- `StardewValleyGuide/StardewValleyGuide/SwiftData/SDTrackerProgressService.swift:174-193, 233-250`: a write resolves `farmhandID()` when it runs.

## Problem

Artisan and Tiller have a lost-tap bug:
- The calculator's switches send `on = !state.artisan` from the drawn state (`ui/crops/HarvestCalculatorScreen.kt:438-449` → `setProfession` `:256-264` → `crops/HarvestCalculatorModel.kt:292, 295`).
- `SkillsProgress.setToggle` (`skills/SkillsProgress.kt:128-134`) writes that absolute value.
- So two quick taps both write `on`, and the second tap is lost.
- ASV-462 and 466 would copy the same pattern.

## Scope

- **`SkillsProgress.flipToggle(toggle)`.** Under `lockFor(farmId, playerId)` it:
  - reads the stored toggle;
  - writes the opposite as one raw text write (`on` or absent, as `setToggle`);
  - returns the new value.
- **The harvest calculator's write.** Its switches call a flip, not `setProfession(toggle, !drawn)`:
  - the `SkillsProgress` it runs on is built for the write player, looked up at write time (`CoopPlayers.viewedPlayerId(farmId)`, today the calculator's `setProfession` lookup at `:257`; after ASV-496, the helper's `forWrite`);
  - `HarvestCalculatorModel.setArtisan` / `setTiller` become flips (or give way to one `flipProfession(toggle)`).
- `setToggle(on)` stays for callers that set an absolute value (save import, ASV-478).
- Sprint 6b's chain calculator (ASV-462) and animal page (ASV-466) call `flipToggle`.
- **Comment.** Rewrite the `setToggle` KDoc (`skills/SkillsProgress.kt:121-126`): it cites sprint-6a README decision 6 and names the calculator and 6b's pages as its writers; after this ticket they flip through `flipToggle`, and `setToggle` is for absolute writes.

## Out of scope

- The viewed-player helper (ASV-496). This ticket uses whatever write-time lookup the calculator has when it runs.
- The Skills page's own profession rules (`SkillsProgress.toggle` with its branch rules).

**Files:**
- `skills/SkillsProgress.kt` (`flipToggle`, the `setToggle` KDoc)
- `crops/HarvestCalculatorModel.kt`
- `ui/crops/HarvestCalculatorScreen.kt` (the switches and `setProfession`; ASV-496 edits the same file, never at once)

**Tests:**
- `test/…/skills/SkillsProgressTest.kt`
- `test/…/crops/HarvestCalculatorModelTest.kt`
- `test/…/ui/crops/HarvestCalculatorScreenTest.kt`

About 200 lines.

## Acceptance criteria

- [ ] **Race test for `SkillsProgress.flipToggle`.**
  - Two coroutines flip Artisan at once from a stored `on`, with a gate holding the first writer inside the lock.
  - The result is `on` again (two flips), never a lost flip.
  - It fails with the read moved outside the lock, or with `setToggle(!drawn)` (recorded).
  - It runs in `withTimeout`.
- [ ] The race test runs its writers on two real threads: each `FarmStore` it races is built with `io = Dispatchers.IO` (or over a database the test opens itself), never with `io = RoomTestDb.io`, which is one thread (`RoomTestDb.kt` about lines 48–71): a store built on it queues the second write behind the first, hiding the race (sprint-6a LANES rule 2).
- [ ] **The flip's player is looked up at write time.** With Sam viewed after a calculator built for the host, a flip lands on Sam's `professionToggles/artisan` row. It fails when the `SkillsProgress` is built once with the build-time player (recorded).
- [ ] `HarvestCalculatorScreenTest`: two quick taps on Artisan end where they began (off → on → off) on the stored row.
- [ ] The `setToggle` KDoc names its absolute-value callers and points flips at `flipToggle`.
- [ ] No golden changes. Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| `flipToggle` is new; `setToggle(on)` stays. | A flip must read the stored value under the lock (LANES rule 2). The save import writes absolute values (ASV-478). |
| Split from ASV-496, with no sprint-6b dependency. | Review of #256, round 3: ASV-496 stays small, and the flip does not need the helper (the calculator already looks the player up at write time). The two share `ui/crops/HarvestCalculatorScreen.kt`, so they run one at a time in either order (LANES hotspots). |
| Layer `logic`. | The evidence is the store race test and the model test; the screen test is a two-tap check with no golden change. |

## Close-out

(Implementer fills.)
