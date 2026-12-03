# ASV-445: Monsters follow-ups: no farm line on the root, the Set kills prompt above the tab strip, a process-wide kills lock, and the monster tests

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | — |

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

- [x] `KillGoalsScreenTest.theMonstersRoot_drawsNoFarmLine` (the root's screen test home): the root bar has no farm line; `monsters_root_light.png` and `monsters_set_kills_light.png` re-recorded and listed in the PR; no other golden changes.
- [x] `KillGoalsScreenTest.theSetKillsPrompt_coversTheTabStrip`: with the prompt open, a tap on another tab's label does not change `ShellNavigator.currentRoute()`; it fails on the old in-screen scrim (recorded).
- [x] The new and tightened monster tests pass; each is shown to fail on a deliberately broken model or screen (recorded per test): the tightened `MonsterDetailModelTest` and `KillGoalsModelTest` cases (names kept); `MonsterDetailScreenTest.anUnknownId_showsTheEmptyPage_andNeverTheRoot` (waits for the loaded source); new `MonsterDetailScreenTest.onTheChecklistsTab_thePageReadsTheGroupsSource`; new `KillGoalsScreenTest.theCardsCustomActions_areInIosOrder`, `KillGoalsScreenTest.aTalkBackDoubleTap_ticksTheBox`, `KillGoalsScreenTest.backFromTheRewardItem_returnsToKillGoalsWithTheListIntact`.
- [x] `EradicationProgressTest.twoInstancesSteppingOnTwoThreads_neverLoseAKill`: two `EradicationProgress` instances of one farm and player each step one goal +1 a hundred times on two real threads (`Dispatchers.IO`); the stored kills read 200. Run with the old per-instance lock it fails (record the count it read).
- [x] Validate command green.
- [x] Every race test in this ticket runs its writers on two real threads: each `FarmStore` it races is built with `io = Dispatchers.IO` (or over a database the test opens itself), never with `io = RoomTestDb.io`, which is one thread (`RoomTestDb.kt` about lines 48–71): a store built on it queues the second write behind the first, hiding the race (sprint-6a LANES rule 2).

## Decisions taken by agents

| Decision | Why |
|---|---|
| The Set kills prompt is a plain Compose `Dialog` (`usePlatformDefaultWidth = false`, `decorFitsSystemWindows = false`, window dim 0) holding the same scrim and card, filling the window. A `BackHandler` stays on the screen beside the dialog's own back dismissal. | The design system has no window-level modal; Material's `AlertDialog` with a text field never let Robolectric go idle (ASV-303). The screen's card and scrim are kept, so the golden is unchanged in look. The activity `BackHandler` keeps Back closing the prompt whichever window receives it. |
| `theSetKillsPrompt_coversTheTabStrip` taps the topmost window at the Explore tab label's screen position (a touch sent to the scrim's root at the label's offset), and checks the scrim's bounds hold that point. | Compose's test `performClick` on the tab label is injected into the shell's window directly, past any dialog, so it would switch tabs whatever covers the strip. Touching the top window at the label's place is what a finger does. |
| `MonstersScreenshotTest.kt` edited: the root shot no longer waits for a farm line, and the Set kills shot uses `captureScreenRoboImage`. | The root has no farm line to wait for, and the prompt is now its own window (as `FishingScreenshotTest`'s sheet). The ticket allows the file "only if a shot must move". |
| `EradicationProgressTest.kt` edited (not on the Files line). | The criterion names `EradicationProgressTest.twoInstancesSteppingOnTwoThreads_neverLoseAKill`; the file is the lock's test home. |
| `MonsterDetailModelTest.detailFactsAndGoalProgress` runs the Green Slime model's state on its own single thread. | A collector resumed from Room's unconfined chain is queued and sees only the last of two quick states; on its own thread each state resumes the recorder at once, so a one-frame mixed line is caught. |
| `KillGoalsScreenTest.spoken` reads the card with `onAllNodes(...).fetchSemanticsNodes()`. | It is called inside `waitUntil` (`waitForCard`); `fetchSemanticsNode()` there is banned by the dispatch. |

## Close-out

Done. `monsters/EradicationProgress.kt`: the lock is `lockFor(farmId, playerId)`, a companion `ConcurrentHashMap` of `Mutex` (the `SkillsProgress.lockFor` shape); `step` reads the stored count fresh inside it (`currentKills`, a store read); KDoc fixed. `ui/monsters/MonstersRootScreen.kt`: `StardewBarTitle(MonstersStrings.TITLE)` alone, the farm-name read dropped. `ui/monsters/KillGoalsScreen.kt`: `SetKillsPrompt` is a full-window `Dialog`; Cancel, Set, a scrim tap and Back close it as before.

Each test was run against a deliberately broken tree (all breaks at once, then the tree restored from a backup and re-run green):

| Test | Break | Failure |
|---|---|---|
| `EradicationProgressTest.twoInstancesSteppingOnTwoThreads_neverLoseAKill` | `private val lock: Mutex = Mutex()` (the old per-instance lock) | `expected:<200> but was:<116>` |
| `KillGoalsScreenTest.theSetKillsPrompt_coversTheTabStrip` | `KillGoalsScreen.kt` from `origin/master` (the in-screen scrim) | `expected:<tab/[Checklists/monsters/goals]> but was:<tab/[Explore/root]>` |
| `KillGoalsScreenTest.theMonstersRoot_drawsNoFarmLine` | `MonstersRootScreen.kt` from `origin/master` | the bar never read "Monsters" alone (`ComposeTimeoutException`) |
| `KillGoalsScreenTest.theCardsCustomActions_areInIosOrder` | "Mark done" appended after the row's actions | `expected:<[Mark done, Subtract 10, …]> but was:<[Subtract 10, …, Open Slime Charmer Ring, Mark done]>` |
| `KillGoalsScreenTest.aTalkBackDoubleTap_ticksTheBox` | the card's `onClick { true }` (no toggle) | `ComposeTimeoutException` waiting for "Reward claimed" |
| `KillGoalsScreenTest.backFromTheRewardItem_returnsToKillGoalsWithTheListIntact` | the search in `remember`, not `rememberSaveable` | `expected:<[slime]> but was:<[]>` |
| `MonsterDetailScreenTest.anUnknownId_showsTheEmptyPage_andNeverTheRoot` | an unknown id draws the page's `monsters.detail` tag once the source has loaded | `AssertionError` on `hasTag(SCREEN)` (the old wait on the bar asserted before the load) |
| `MonsterDetailScreenTest.onTheChecklistsTab_thePageReadsTheGroupsSource` | the page's `rememberMonstersSource` given deps with no `backStackEntry` (always its own source) | `the page built its own source expected null, but was:<…MonstersSourceHolder@…>` |
| `MonsterDetailModelTest.detailFactsAndGoalProgress` (tightened) | the model emits one state with the previous farm's claims before each claims change | `a line mixed farm B's kills with farm A's claim: [… 500 / 500 kills · Reward claimed, … 0 / 500 kills · Reward claimed, … 0 / 500 kills · 500 to go]` |
| `KillGoalsModelTest.sortTiesAsIos` (tightened: `c` listed before `a`) | in-game sort by `inGameOrder` alone | `expected:<[a, c, b]> but was:<[c, a, b]>` |
| `KillGoalsModelTest.searchMatchesGoalAndMembers` (tightened: a fresh model is checked while the search is "zzz") | one search flow shared by every model | `the search was saved (it is session state) expected:<[]> but was:<[zzz]>` |

- Race test: its own in-memory database, `FarmStore(io = Dispatchers.IO)`, two writers on `Dispatchers.IO`, the `HeartEventsModelRoomTest` query-callback gate on `TrackerProgressDao.find`'s read. With the shared lock it passes (the first reader's gate wait times out after 1 s while the second writer waits on the lock).
- `./gradlew testDebugUnitTest --tests '*monsters*'` on the final tree: `EradicationProgressTest` 8/8, `KillGoalsModelTest` 11/11, `MonsterDetailModelTest` 6/6, `KillGoalsScreenTest` 16/16, `MonsterDetailScreenTest` 6/6, `MonstersScreenshotTest` 7/7, the other monsters suites green.
- Goldens re-recorded: `monsters_root_light.png` (no farm line) and `monsters_set_kills_light.png` (the dialog, `captureScreenRoboImage`); no other golden changed.
- Validate command (`assembleDebug testDebugUnitTest verifyRoborazziDebug lintDebug performanceTest`, 4 GB heap, + the four checks): `BUILD SUCCESSFUL in 8m 33s`; `checked 1466 image references … missing 0`; `guidedata check ok: 79 files match MANIFEST.json`; `v4 id map and seed databases up to date`; exit 0. (A first run stopped at `Gradle build daemon has been stopped: stop command received`, an outside daemon stop; the re-run is the result above.)
- Left: 11.2.1's focus half (S9). ASV-413 next edits the Monsters bars and `MonstersRoutes.kt`.
