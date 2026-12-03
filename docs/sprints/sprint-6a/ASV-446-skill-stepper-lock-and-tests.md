# ASV-446: Serialise the skill stepper on the progress lock, and close the skills test gaps

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

**Backlog:** `docs/sprints/BACKLOG.md` 11.3.1, 11.9.2 (deleted from the backlog by the sprint-6a plan).
**Parity row:** Skills, professions, mastery (a fix on a ticked row)
**iOS reference (at `034ccf35`):** `Packages/SkillsFeature/Sources/SkillsFeature/SkillsProgress.swift:9-35` (the level is a clamped value; iOS's stepper writes `setLevel(level ± 1)` on the main actor, where taps never overlap).

## Scope

- **11.3.1** the lost-step race:
  - `skills/SkillPageModel.kt` `step(up)` (about lines 110–124) serialises its read-then-write with a `Mutex` per page model (`private val steps = Mutex()`, about line 102). Two pages of one skill (two tabs, each its own per-entry source, DECISIONS A18) can both read 4 and both write 5.
  - Move the step into `skills/SkillsProgress.kt` as `step(skillId, up)`: under the process-wide `lockFor(farmId, playerId)` (`SkillsProgress.kt` about lines 48–58), read the stored level fresh, write `clamp(level ± 1)`, nothing past 0 or 10. `SkillPageModel.step` calls it; its own `Mutex` goes.
  - `SkillPageModel.setLevel` (public, about line 105) is used only by tests: make it `internal` (or remove it and move its tests onto `step`); record which.
  - `skills/SkillsSource.kt` KDoc (about lines 79–81, "The source adds no lock of its own … a level and a mastery claim are one …"): say the stepper's read-then-write runs under `SkillsProgress.lockFor`.
- **11.9.2** skills test gaps:
  - `test/…/ui/skills/SkillsScreenTest.kt` `anUnknownSkillId_showsTheBarAlone` (about lines 266–277): also assert the route is still the page's (`tab/Explore/skill/not-a-skill`) after the load, i.e. never the root.
  - `test/…/ui/skills/MasteryListScreenTest.kt`: a shared-source test: the Mastery list on the Checklists tab reads the group holder (`holderIn(group)` is the root's holder, as `AchievementsScreenTest.kt` about lines 298–304 does).
  - Stepper at its ends: at level 10 "up" writes nothing; at level 1 "down" stores absent (0); at 0 "down" writes nothing (`SkillsProgressTest` or `SkillPageModelTest`).

## Out of scope

- Profession choices (already under the lock, ASV-306). Card layout (11.3.2, S9). The level row's TalkBack text (11.3.3, S9).
- `SkillsProgress.setToggle` (ASV-422, after this ticket, same file).

**Files:** `…/skills/SkillsProgress.kt`, `…/skills/SkillPageModel.kt`, `…/skills/SkillsSource.kt` (KDoc), tests `test/…/skills/{SkillsProgressTest,SkillPageModelTest}.kt` (whichever exists; create `SkillPageModelTest` if none), `test/…/ui/skills/{SkillsScreenTest,MasteryListScreenTest}.kt`. About 180 lines.

## Acceptance criteria

- [x] `SkillsProgressTest.twoPagesSteppingOnTwoThreads_neverLoseAStep`: two `SkillsProgress` instances of one farm and player (two pages) start from level 0 and each step up 5 times on two real threads (`Dispatchers.IO` or a two-thread executor); the stored level is 10, over enough repetitions to be reliable. It fails with the per-model `Mutex` (the old code) and with `lockFor` replaced by a fresh `Mutex()`; the close-out records both failures.
- [x] The step reads the level inside the lock (a test that writes the level from outside between two steps sees the second step build on it).
- [x] Stepper-end cases, the unknown-id route assertion and the Mastery shared-source test pass; each shown to fail on a broken version (recorded).
- [x] `grep -n "Mutex()" app/src/main/java/com/pickledgames/stardewvalleyguide/skills/SkillPageModel.kt` finds nothing. No golden changes. Validate command green.
- [x] Every race test in this ticket runs its writers on two real threads: each `FarmStore` it races is built with `io = Dispatchers.IO` (or over a database the test opens itself), never with `io = RoomTestDb.io`, which is one thread (`RoomTestDb.kt` about lines 48–71): a store built on it queues the second write behind the first, hiding the race (sprint-6a LANES rule 2).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) The step moves into `SkillsProgress` under `lockFor`, not a lock in the source. | Sprint-5 lesson: a process-wide lock per farm and player; two sources (two tabs) share it, an instance lock does not. |
| `SkillPageModel.setLevel` is made `internal`, not removed. | Its only callers are `SkillsModelsTest` (same module, not on this ticket's Files line); `internal` keeps them compiling with no out-of-ticket edit, and no screen can call it. |
| The step's fresh read is `levels().first()` (Room's `observeDomain` query), as `writePlan` reads the toggles. | One read path for levels; the race gate holds exactly that query (filtered on the `skillLevel` bind arg), which `TrackerProgressDao.writeSlots` never runs, so the gate counts only the two pages' reads. |
| `step` returns the level now stored. | Lets the end-case tests assert the result without a second read; `SkillPageModel.step` ignores it. |
| "Writes nothing" is asserted by counting `FarmStore` clock reads (one per write). | `writeSlots` already skips an unchanged row, so the stored value alone cannot show that no write was made. |
| The unknown-id test advances the screen's clock 1 s before the route assertion. | Without it a pop delayed by an effect (break F2 below) passed: `waitForIdle` does not run a pending `delay`. |
| The race test gates for 500 ms, 5 rounds. | Under the lock the second page's read never arrives while the first is held, so each round costs one gate timeout (2.8 s in all); without the lock the two reads meet at once. |

## Close-out

**Changes.** `SkillsProgress.step(skillId, up)`: under `lockFor(farmId, playerId)`, a fresh read of the stored level, `clamp(level ± 1)`, written only when it moves (0 stored as no value through `setLevel`). `SkillPageModel.step` calls it through the source; its `Mutex` and the `Mutex`/`withLock` imports are gone; `setLevel` is `internal`. `SkillsSource` KDoc names `SkillsProgress.lockFor` for the stepper. Tests: `SkillsProgressTest` (race, read-inside-lock, three end cases), `SkillsScreenTest.anUnknownSkillId_showsTheBarAlone` (route assertion), `MasteryListScreenTest` (shared-holder test, flaky label read fixed).

**How each new test fails on a broken version** (each run on `SkillsProgressTest` or the two screen tests, then reverted):

| Break | Test | Failure |
|---|---|---|
| A: `lockFor` returns a fresh `Mutex()` | `twoPagesSteppingOnTwoThreads_neverLoseAStep` | `round 0: a step was lost expected:<10> but was:<5>` (and the existing `twoInstancesForOneFarmAndPlayerShareTheLock` fails too) |
| B: `step` under a per-instance `Mutex()` (the old per-page lock's shape) | `twoPagesSteppingOnTwoThreads_neverLoseAStep` | `round 0: a step was lost expected:<10> but was:<5>` |
| C: no clamp, no "nothing past the ends" guard, 0 stored as a value | `steppingUpAt10_writesNothing` / `steppingDownAt0_writesNothing` / `steppingDownAt1_storesNoValue` | `expected:<10> but was:<11>` / `expected:<0> but was:<-1>` / `expected null, but was:<0>` |
| D: a step builds on the level the instance last stepped to, not a fresh read | `aStepReadsTheLevelInsideTheLock` (and the race test) | `expected:<8> but was:<2>` (race: `expected:<10> but was:<6>`) |
| E: `rememberSkillsSource` stores the holder in the screen's own entry (`group ?: local` → `local`) | `theRootAndTheMasteryList_shareTheGroupsOneHolder` | `AssertionError` at `assertNotNull(rootHolder)` (also the existing `SkillsScreenTest.theRootAndASkillPage_shareTheGroupsOneHolder`) |
| F2: an unknown id's page goes Back 300 ms after the load | `anUnknownSkillId_showsTheBarAlone` | `expected:<tab/Explore/[skill/not-a-skill]> but was:<tab/Explore/[root]>` (an immediate Back, F, failed earlier, at the existing wait for the page's holder) |

**Race test threads.** The race test opens its own in-memory database (a query callback gate, `HeartEventsModelRoomTest` style), its `FarmStore` writes on `Dispatchers.IO`, and the two pages run on a two-thread `Executors.newFixedThreadPool(2)`; `RoomTestDb.io` is not used by it.

**Flaky test fix (`MasteryListScreenTest`).** `label(tag)` read the node with `onNodeWithTag(tag).fetchSemanticsNode()`, polled inside `waitUntil` in `tickingCombatMastery_claimsOne_andTheRootSaysSoAfterBack`; after Back a fresh `SkillsRootModel` (`isLoaded = false`) draws nothing until Room first emits, `fetchSemanticsNode` throws on the missing node, and compose-ui-test 1.12.1 does not catch it, so the first miss failed the test. Fixed both ways: `label` is null-safe (`onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().singleOrNull()`), and the test calls `waitForTag(SkillsRootTags.MASTERY)` after Back before polling the label.

**Grep.** `grep -n "Mutex()" app/src/main/java/com/pickledgames/stardewvalleyguide/skills/SkillPageModel.kt` finds nothing. No golden changed.

**Validate.** The validate command (Gradle with `-Dorg.gradle.jvmargs=-Xmx4g`, since the default 2 GB daemon ran out of heap in `compileDebugKotlin` twice on the loaded Mac) ended `BUILD SUCCESSFUL in 10m 36s`, then `missing 0`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`.
