# ASV-445: Monsters follow-ups: no farm line on the root, the Set kills prompt above the tab strip, a process-wide kills lock, and the monster tests

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | — |

**Backlog:** `docs/sprints/BACKLOG.md` 11.2.2, 11.2.1 (first half: the tab strip; the field's focus stays S9), 11.9.1 (deleted from the backlog by the sprint-6a plan; 11.2.1's focus half stays as its own row).
**Parity row:** Monsters + eradication (fixes on a ticked row)
**iOS reference (at `034ccf35`):** `Packages/MonstersFeature/Sources/MonstersFeature/MonstersFeature.swift:78-81` (the root, `MonstersRootHostingController`, titled "Monsters" alone) and `:170` (only the lists set the two-line bar with `farmName`); `MonstersViews.swift:156-159` (`.alert("Set kills")`, a system alert, modal over the whole window, tab bar included).

## Scope

- **11.2.2** `ui/monsters/MonstersRootScreen.kt` (about lines 49–53): the root bar draws `farm = farmName` from `rememberMonstersFarmName(deps)`; iOS's root has no farm line. Draw `StardewBarTitle(MonstersStrings.TITLE)` alone and drop the root's farm-name read; the Kill goals and Monster list bars keep theirs.
- **11.2.1 (first half)** `ui/monsters/KillGoalsScreen.kt` (about lines 201–213): `SetKillsPrompt` is drawn with `Modifier.matchParentSize()` inside the screen, so its scrim leaves the shell's tab strip live and a tab switch can happen with the prompt open. Show it as a window-level modal (a Compose `Dialog`, or the design system's existing modal pattern if one fits) so the scrim covers the whole window, tab strip included; Cancel, Set and Back close it as today.
- **11.9.1** tests that cannot fail or are missing:
  - `test/…/monsters/MonsterDetailModelTest.kt` about lines 110–115 and `test/…/monsters/KillGoalsModelTest.kt` about lines 191–201 and 220–221: tighten the weak assertions the #168 review named (each new assertion shown to fail on a broken model).
  - `test/…/ui/monsters/MonsterDetailScreenTest.kt` `anUnknownId_showsTheEmptyPage_andNeverTheRoot` (about lines 193–200) waits on the bar "Monsters", which also shows while loading: wait for the source to have loaded (the holder's source non-null, as `SkillsScreenTest` does) before asserting.
  - An A14 test that `monster/{id}` pushed on the Checklists tab reads the group's source (the same holder instance as the list beneath).
  - `test/…/ui/monsters/KillGoalsScreenTest.kt`: the card's custom actions in iOS order (`MonstersViewModels.swift:88` and around); a TalkBack double-tap (the node's click action) ticks the box; Back from the reward chip's item page (`theRewardChip_opensTheItemOnTheChecklistsTab`, about line 312) returns to Kill goals with the list intact.
- **New (sprint-6 plan, LANES rule 2):** `monsters/EradicationProgress.kt` serialises `step` / `setKills` with a `Mutex` per instance (`private val lock = Mutex()`, about line 29; its KDoc says "Keep one instance per farm … the lock is the instance's"). A monster page on another tab (its own per-entry source, DECISIONS A18) makes a second instance with its own lock, so a step can be lost (LANES rule 2). (Sprint 6b's save import does not go through this lock: it writes kills inside its own transaction, 6b README decision 11.) Move the lock to a process-wide map keyed by `farmId` and `playerId` (the `SkillsProgress.lockFor` shape), read the stored kills fresh inside it, and fix the KDoc.

## Out of scope

- The field's focus on open (11.2.1 second half, S9); the U+2212 glyph (11.2.3, S9); accessibility rows 11.2.5 (S9).
- The co-op switcher and the shared farm line on the lists (ASV-413, after this).

**Files:** `…/monsters/EradicationProgress.kt`, `…/ui/monsters/MonstersRootScreen.kt`, `…/ui/monsters/KillGoalsScreen.kt`, tests `test/…/monsters/{MonsterDetailModelTest,KillGoalsModelTest}.kt`, `test/…/ui/monsters/{MonsterDetailScreenTest,KillGoalsScreenTest}.kt`, the `monsters_root_light.png` and `monsters_set_kills_light.png` goldens (`test/…/ui/monsters/MonstersScreenshotTest.kt` only if a shot must move). About 200 lines.

## Acceptance criteria

- [ ] `KillGoalsScreenTest.theMonstersRoot_drawsNoFarmLine` (the root's screen test home): the root bar has no farm line; `monsters_root_light.png` and `monsters_set_kills_light.png` re-recorded and listed in the PR; no other golden changes.
- [ ] `KillGoalsScreenTest.theSetKillsPrompt_coversTheTabStrip`: with the prompt open, a tap on another tab's label does not change `ShellNavigator.currentRoute()`; it fails on the old in-screen scrim (recorded).
- [ ] The new and tightened monster tests pass; each is shown to fail on a deliberately broken model or screen (recorded per test): the tightened `MonsterDetailModelTest` and `KillGoalsModelTest` cases (names kept); `MonsterDetailScreenTest.anUnknownId_showsTheEmptyPage_andNeverTheRoot` (waits for the loaded source); new `MonsterDetailScreenTest.onTheChecklistsTab_thePageReadsTheGroupsSource`; new `KillGoalsScreenTest.theCardsCustomActions_areInIosOrder`, `KillGoalsScreenTest.aTalkBackDoubleTap_ticksTheBox`, `KillGoalsScreenTest.backFromTheRewardItem_returnsToKillGoalsWithTheListIntact`.
- [ ] `EradicationProgressTest.twoInstancesSteppingOnTwoThreads_neverLoseAKill`: two `EradicationProgress` instances of one farm and player each step one goal +1 a hundred times on two real threads (`Dispatchers.IO`); the stored kills read 200. Run with the old per-instance lock it fails (record the count it read).
- [ ] Validate command green.
- [ ] Every race test in this ticket runs its writers on two real threads: each `FarmStore` it races is built with `io = Dispatchers.IO` (or over a database the test opens itself), never with `io = RoomTestDb.io`, which is one thread (`RoomTestDb.kt` about lines 48–71): a store built on it queues the second write behind the first, hiding the race (sprint-6a LANES rule 2).

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
