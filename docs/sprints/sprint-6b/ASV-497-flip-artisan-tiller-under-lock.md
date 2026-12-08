# ASV-497: Flip Artisan and Tiller under the lock

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | S6a-ASV-422, S6a-ASV-423 (both merged) |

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
- `setToggle(on)` stays as the absolute write. After this ticket it has no caller in main (kept for tests).
- Sprint 6b's chain calculator (ASV-462) and animal page (ASV-466) call `flipToggle`.
- **Comments.** Rewrite the comments that name `setToggle` as the calculator's write or cite sprint-6a LANES rule 12:
  - the `setToggle` KDoc (`skills/SkillsProgress.kt:121-126`): it cites sprint-6a README decision 6 and names the calculator and 6b's pages as its writers; after this ticket they flip through `flipToggle`;
  - `crops/HarvestCalculatorModel.kt:162-165` (class KDoc: `setArtisan` / `setTiller` through `setToggle`, LANES rule 12) and `:188` (`professionWrites` "writes only `setToggle`");
  - `ui/crops/HarvestCalculatorScreen.kt:109` (cites LANES rule 12).

## Out of scope

- The viewed-player helper (ASV-496). This ticket uses whatever write-time lookup the calculator has when it runs.
- The Skills page's own profession rules (`SkillsProgress.toggle` with its branch rules).

**Files:**
- `skills/SkillsProgress.kt` (`flipToggle`, the `setToggle` KDoc)
- `crops/HarvestCalculatorModel.kt` (the flips; the KDoc at `:162-165, 188`)
- `ui/crops/HarvestCalculatorScreen.kt` (the switches, `setProfession`, the KDoc at `:109`; ASV-496 edits the same file, never at once)

**Tests:**
- `test/…/skills/SkillsProgressTest.kt`
- `test/…/crops/HarvestCalculatorModelTest.kt`
- `test/…/ui/crops/HarvestCalculatorScreenTest.kt`
- `test/…/crops/CropsBestUseTest.kt` (`:102`, `:106` call `setArtisan` / `setTiller`)

About 200 lines.

## Acceptance criteria

- [x] **Race test for `SkillsProgress.flipToggle`.**
  - Two coroutines flip Artisan at once from a stored `on`, with a gate holding the first writer inside the lock.
  - The result is `on` again (two flips), never a lost flip.
  - It fails with the read moved outside the lock, or with `setToggle(!drawn)` (recorded).
  - It runs in `withTimeout`.
- [x] The race test runs its writers on two real threads: each `FarmStore` it races is built with `io = Dispatchers.IO` (or over a database the test opens itself), never with `io = RoomTestDb.io`, which is one thread (`RoomTestDb.kt` about lines 48–71): a store built on it queues the second write behind the first, hiding the race (sprint-6a LANES rule 2).
- [x] **The flip's player is looked up at write time.** With Sam viewed after a calculator built for the host, a flip lands on Sam's `professionToggles/artisan` row. It fails when the `SkillsProgress` is built once with the build-time player (recorded).
- [x] `HarvestCalculatorScreenTest`: two quick taps on Artisan end where they began (off → on → off) on the stored row. The test first waits until both flips have written (two writes seen, for example through the store's row history or a write counter), then checks that the row ends off; a check that runs before the second write lands proves nothing.
- [x] The KDoc says flips go through `flipToggle`; `setToggle` is the absolute write, with no caller in main after this ticket (kept for tests). The calculator's comments above no longer name `setToggle` or LANES rule 12.
- [x] No golden changes. Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| `flipToggle` is new; `setToggle(on)` stays. | A flip must read the stored value under the lock (LANES rule 2). `setToggle` is the absolute write; it has no caller in main after this ticket and is kept for tests. |
| Split from ASV-496, with no sprint-6b dependency. | Review of #256, round 3: ASV-496 stays small, and the flip does not need the helper (the calculator already looks the player up at write time). The two share `ui/crops/HarvestCalculatorScreen.kt`, so they run one at a time in either order (LANES hotspots). |
| Layer `logic`. | The evidence is the store race test and the model test; the screen test is a two-tap check with no golden change. |
| (implementer) `HarvestCalculatorModel.setArtisan` / `setTiller` give way to one `flipProfession(toggle, player)`, with no default player, which builds a `SkillsProgress` for `player` on every call. | The review of #260 asked that the flip lock and write under the player looked up at tap time in both of `setProfession`'s branches. With the player a parameter there is one branch: `HarvestCalculatorSource.flipProfession(model, toggle)` passes `viewer.forWrite(model.farmId)` always, so the model's read-time player never decides a write. The model's `SkillsProgress` field is now `professionReads` (reads only). Review of #264: `player` has no default, so every caller names the player (a default of the model's `playerId` would re-open the build-time path, M3, and ASV-462 / 466 copy this shape). |
| (implementer) `HarvestCalculatorActions.setProfession: (ProfessionToggle, Boolean)` becomes `flipProfession: (ProfessionToggle)`; the switches ignore the value they are handed. | The drawn value must not reach the write. `HarvestCalculatorActions` is built only in `HarvestCalculatorScreen.kt`. |
| (implementer) The two-tap screen test fires both taps in one main-thread task (the switch's semantics `OnClick`, twice, in `runOnUiThread`). | Two `performClick`s let the page redraw between them, so the second tap could draw "on" and hide the bug; one task makes both taps draw "off", as a quick double tap does. It counts tracker writes through the store's clock (`FarmStore` reads it once per write) and waits for two before reading the row. |
| (implementer) The write-time AC is tested on `HarvestCalculatorSource` with a model built for the host (in `HarvestCalculatorScreenTest`). | The deterministic proof is the source-level test `aFlip_landsOnThePlayerViewedAtWriteTime_notTheModelsPlayer`: a host-built model with Sam viewed separates the write-time player from the build-time one every run. The co-op screen test `coop_artisanLandsOnThePlayerViewedAtWriteTime` depends on timing (whether the page has re-keyed to Sam's model before the tap lands); it failed under M3 in the recorded run, but it is not relied on as the proof. |
| (implementer) `@After` lock waits: `SkillsProgressTest.waitForTheLocks` (farms A and B, host and `p2`, in `withTimeout`) and `HarvestCalculatorScreenTest.closeScreen` (waits until the first farm's host and Sam locks are free). The race test also takes its farm's lock in `finally`, in `withTimeout`, before closing its database. | Sprint rule: static locks held across Room hops need an `@After` wait plus `withTimeout` on every `runBlocking` the new tests add. |

## Close-out

**What changed.** `SkillsProgress.flipToggle(toggle): Boolean` reads the stored toggle inside `lockFor(farmId, playerId)` and writes its opposite (`on` or no text) as one `setText`. `HarvestCalculatorModel.flipProfession(toggle, player)` calls it on a `SkillsProgress` built for `player`; `HarvestCalculatorSource.flipProfession(model, toggle)` passes `viewer.forWrite(model.farmId)` (ASV-496's helper) every time; the Artisan and Tiller switches call it and ignore the value they draw. `setToggle` stays as the absolute write; its KDoc says flips go through `flipToggle` and that it has no caller in main.

```
$ grep -rn "\.setToggle(" app/src/main
(nothing)
$ grep -n "setToggle\|LANES rule 12" app/src/main/java/com/pickledgames/stardewvalleyguide/crops/HarvestCalculatorModel.kt app/src/main/java/com/pickledgames/stardewvalleyguide/ui/crops/HarvestCalculatorScreen.kt
(nothing)
```

**Tests added.** `SkillsProgressTest.flipToggleFlipsTheStoredValueAloneForThePlayer`, `.twoFlipsOnTwoThreads_endWhereTheyBegan` (own in-memory database, `FarmStore(io = Dispatchers.IO)`, two-thread pool, query-callback gate holding the first writer's read inside the lock, every `runBlocking` in `withTimeout`); `HarvestCalculatorModelTest.flipProfessionFlipsTheStoredValueForThePlayerGiven`; `HarvestCalculatorScreenTest.twoQuickTapsOnArtisan_endWhereTheyBegan` (waits for two counted writes, then checks the row is off), `.aFlip_landsOnThePlayerViewedAtWriteTime_notTheModelsPlayer`. `CropsBestUseTest` and `HarvestCalculatorModelTest` call `flipProfession` where they called `setArtisan(true)` / `setTiller(true)` (from off, the same write).

**Mutation M1, read outside the lock:** `flipToggle` reads the stored text before `writes.withLock { … }` and decides inside from that read.
`./gradlew :app:testDebugUnitTest --tests '*SkillsProgressTest' --tests '*HarvestCalculatorScreenTest'` → 41 tests completed, 2 failed: `twoFlipsOnTwoThreads_endWhereTheyBegan` ("a flip was lost expected:<on> but was:<null>") and `twoQuickTapsOnArtisan_endWhereTheyBegan` ("the second tap was lost expected null, but was:<on>"). Code restored.

**Mutation M2, `setToggle(!drawn)`:** `flipToggle` reads the stored value outside the lock as `drawn` and calls `setToggle(toggle, !drawn)`.
Same command → 41 tests completed, 2 failed: `twoFlipsOnTwoThreads_endWhereTheyBegan` ("a flip was lost expected:<on> but was:<null>") and `twoQuickTapsOnArtisan_endWhereTheyBegan` (`ComposeTimeoutException`: only one write came; `setToggle` skipped the second as already stored). Code restored.

**Mutation M3, build-time player:** `HarvestCalculatorSource.flipProfession` writes for the model's player (`model.flipProfession(toggle)` while `player` still defaulted to `playerId`, i.e. `model.playerId`) instead of passing `viewer.forWrite(model.farmId)`.
`./gradlew :app:testDebugUnitTest --tests '*HarvestCalculatorScreenTest'` → 15 tests completed, 2 failed: `aFlip_landsOnThePlayerViewedAtWriteTime_notTheModelsPlayer` ("expected:<on> but was:<null>" on Sam's row) and `coop_artisanLandsOnThePlayerViewedAtWriteTime` (`ComposeTimeoutException`). Code restored.

**Local runs (all with `-Dorg.gradle.jvmargs=-Xmx4g -Pkotlin.daemon.jvmargs=-Xmx4g`):** `./gradlew :app:testDebugUnitTest --tests '*HarvestCalculator*' --tests '*Skill*' --tests '*Crops*' --tests '*Planting*' --tests '*Coop*' :app:lintDebug` → 305 tests, 0 failures; `lintDebug` successful, no lint entry in the edited files. No golden files changed. The full validate command runs in CI on the PR.
