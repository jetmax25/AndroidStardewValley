# ASV-446: Serialise the skill stepper on the progress lock, and close the skills test gaps

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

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

- [ ] `SkillsProgressTest.twoPagesSteppingOnTwoThreads_neverLoseAStep`: two `SkillsProgress` instances of one farm and player (two pages) start from level 0 and each step up 5 times on two real threads (`Dispatchers.IO` or a two-thread executor); the stored level is 10, over enough repetitions to be reliable. It fails with the per-model `Mutex` (the old code) and with `lockFor` replaced by a fresh `Mutex()`; the close-out records both failures.
- [ ] The step reads the level inside the lock (a test that writes the level from outside between two steps sees the second step build on it).
- [ ] Stepper-end cases, the unknown-id route assertion and the Mastery shared-source test pass; each shown to fail on a broken version (recorded).
- [ ] `grep -n "Mutex()" app/src/main/java/com/pickledgames/stardewvalleyguide/skills/SkillPageModel.kt` finds nothing. No golden changes. Validate command green.
- [ ] Every race test in this ticket runs its writers on two real threads: each `FarmStore` it races is built with `io = Dispatchers.IO` (or over a database the test opens itself), never with `io = RoomTestDb.io`, which is one thread (`RoomTestDb.kt` about lines 48–71): a store built on it queues the second write behind the first, hiding the race (sprint-6a LANES rule 2).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) The step moves into `SkillsProgress` under `lockFor`, not a lock in the source. | Sprint-5 lesson: a process-wide lock per farm and player; two sources (two tabs) share it, an instance lock does not. |

## Close-out

(Implementer fills.)
