# ASV-530: Fix the known CI flakes: Farms list, Equipment, Fish ponds, Community Center, Machines and the search timing test (BACKLOG 13.8.1, 14.8.1, 13.8.4)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | infra | — |

**Backlog:** `docs/sprints/BACKLOG.md` 13.8.1, 14.8.1, 13.8.4 (deleted from the backlog by the sprint-7 plan).
**Parity row:** — (backlog: tests only)
**iOS reference (at `034ccf35`):** `Packages/SearchFeature/Tests/SearchFeatureTests/SearchPerformanceTests.swift:43-47` (`timed`: `ContinuousClock().measure`, a wall clock), `:100` (`budget = 100.0`), `:112` (`testFiftyRepresentativeQueriesStayUnderBudget`), `:140` (`testEveryShapeOfQueryAtEveryCorpus`). No other iOS file: the other five are Android test bugs.

Test files only (plus PROCESS's flake table): no production file, no golden, no shared helper. It can start on day one.

## Scope

Each fix waits on what the screen shows or what the store holds, null-safely, as ASV-413 (`SkillsScreenTest`) and ASV-454 (`NotesScreenTest`, `VillagersFarmLineTest`) did: a read inside `waitUntil` never calls `fetchSemanticsNode()` on a node that may be missing (use `fetchSemanticsNodes()` / `runCatching`), and no assertion reads a row before the state it asserts has landed.

- **13.8.1 `test/…/farm/FarmsListModelTest.kt`** (unchanged since ASV-402 `0b32d2a8`). `testATypeShowsItsNameAndSavesItsStoredString` (`fun` at `:123`) waits only for one row (`rowsWhere { it.size == 1 }`, `:126`) and then asserts `"Forest Farm · Current"` (`:127`); `theFarmsAreInIOSNameOrderAndThePrimaryCannotBeDeleted` (`:229`) waits for four rows (`:236`) and then asserts the current row's title `"alpha Farm"` (`:241`). The selection reaches the model through a listener posted on the main looper (`select`, `:57`; `waitUntil` idles it, `:65-73`), so the rows can be read before `isCurrent` lands. Wait for the whole asserted state (`rowsWhere { it.size == 1 && it.single().isCurrent }`; `rowsWhere { it.size == 4 && it.any { r -> r.isCurrent } }`), and check every other `rowsWhere` of the class for the same gap (record which changed).
- **13.8.1 `test/…/ui/equipment/EquipmentScreenTest.kt`.** `state(tag)` (`:171-172`) calls `compose.onNodeWithTag(tag).fetchSemanticsNode()`, and is read inside `waitUntil` (`:223`, `:245`, `:481`, `:483`): while the lazy row is scrolled away or recomposing it throws instead of returning false. Make `state` null-safe (`onAllNodesWithTag(tag).fetchSemanticsNodes().firstOrNull()?.config?.getOrNull(…)`), and in `tickingGalaxySword_countsOnTheRoot_andItsItemsEquipmentDetailsShowItOwned` (`:211`) wait for the row's tag before `scrollTo(sword)` (`:216-217`, `scrollTo` at `:166-168`) and again after the toggle.
- **13.8.1 `test/…/ui/extras/FishPondsScreenTest.kt`.** `theCriteriaWalk_rootThenGobyAddedAndStepped_thenMyPondsListsIt` (`:176`) asserts `label(MY_PONDS_ROW)` once, at once (`:179`); `label()` (`:151-153`) calls `fetchSemanticsNode()`. `openFromTheHub` waits only for the row's tag (`:135`), not for its loaded label. Wait for the label itself (`compose.waitUntil(TIMEOUT) { label(MY_PONDS_ROW) == "My ponds, No ponds yet" }`) and make `label()` null-safe; check `capacityValue()` (`:156-158`) the same way.
- **13.8.1 `test/…/ui/checklists/communitycenter/CommunityCenterScreenTest.kt`** (no signature captured, PROCESS "Known CI flakes"). First capture one: run the class 20 times in one JVM under load (`--rerun` loop or a `repeat` script; record the command and every failure's stack). Then fix what failed, and in any case harden the reads that assert at once after a navigation or a write with no wait: `theHubsCommunityCenterRow_opensIt` (`:228`) asserts the bar, a plank and the shopping row after `waitForRows()` (`:174-176`), which waits only for any row; wait for each asserted node. Record the signature (or "20 runs, none failed", with the load) in the close-out.
- **14.8.1 `test/…/ui/machines/MachinesScreenTest.kt`.** `theRenderedPageShowsOwnedAndTheRecipes` (`:330`) calls `back()` (`:369`) and at once `onNodeWithTag(MachinePageMetric.OPEN_TAG).performScrollTo().performClick()` (`:370`). Wait for the node first (the class's own `waitFor(node)` pattern, as at `:365`), then scroll and tap.
- **13.8.4 `test/…/search/SearchPerformanceTest.kt`.** `timed` (`:92-102`) and `timedMedian` (`:108-115`) read `System.nanoTime()`; the budgets (`BUDGET_MS`, `:250`; `DERIVED_BUDGET_MS`, `:256`) are asserted at `:163`, `:186` and `:195`; it failed one of three local runs under load (#233). Measure the search's **thread CPU time** as `test/…/ui/search/SearchKeystrokePerformanceTest.kt` does since ASV-335/ASV-450 (`:88-99`: require `isCurrentThreadCpuTimeSupported`, turn `isThreadCpuTimeEnabled` on and assert it, read `currentThreadCpuTime`), assert each measured CPU time is above 0 before comparing it with the budget (a disabled clock must not pass), and keep a generous wall-time backstop (record the figure and why, as ASV-450 did). The budgets stay iOS's figures (100 ms, `SearchPerformanceTests.swift:100`); only the clock changes, because a loaded machine's wall time measures the machine, not the search. The `PERF` lines keep printing wall time beside CPU time.
- **`docs/parity/PROCESS.md` "Known CI flakes":** remove the five rows this ticket fixes (Farms list, Equipment, Fish ponds, Community Center, Machines) and the trailing "search timing tests (`SearchPerformanceTest`, BACKLOG 13.8.4)" clause, adding them to the "Fixed in sprint 7a" sentence with this ticket's PR. If the Community Center capture finds nothing, its row stays, with "20 runs under load: none failed (ASV-530)".

## Out of scope

- Teardown lock checks (ASV-525) and test timeouts (ASV-531). Golden thresholds (ASV-546). Any production code.

**Files:** `test/…/farm/FarmsListModelTest.kt`, `test/…/ui/equipment/EquipmentScreenTest.kt`, `test/…/ui/extras/FishPondsScreenTest.kt`, `test/…/ui/checklists/communitycenter/CommunityCenterScreenTest.kt`, `test/…/ui/machines/MachinesScreenTest.kt`, `test/…/search/SearchPerformanceTest.kt`, `docs/parity/PROCESS.md` ("Known CI flakes" only). About 120 lines (tests only).

## Acceptance criteria

- [ ] `FarmsListModelTest.testATypeShowsItsNameAndSavesItsStoredString` and `FarmsListModelTest.theFarmsAreInIOSNameOrderAndThePrimaryCannotBeDeleted` wait for the current row before asserting it; shown to fail before the change with a delayed selection listener (a `Thread.sleep` in a local copy of `select`, recorded) and to pass after it; the class passes 20 runs in a row (command recorded).
- [ ] `EquipmentScreenTest.tickingGalaxySword_countsOnTheRoot_andItsItemsEquipmentDetailsShowItOwned` uses a null-safe `state()`; the class passes 20 runs in a row under load (command and load recorded).
- [ ] `FishPondsScreenTest.theCriteriaWalk_rootThenGobyAddedAndStepped_thenMyPondsListsIt` waits for the My ponds label; the class passes 20 runs in a row under load.
- [ ] `CommunityCenterScreenTest`: the capture run (20 runs) and its result are recorded; `CommunityCenterScreenTest.theHubsCommunityCenterRow_opensIt` waits for each node it asserts.
- [ ] `MachinesScreenTest.theRenderedPageShowsOwnedAndTheRecipes` waits for `MachinePageMetric.OPEN_TAG` after `back()`; the class passes 20 cold runs in a row.
- [ ] `SearchPerformanceTest.fiftyRepresentativeQueriesStayUnderBudget` and `SearchPerformanceTest.everyShapeOfQueryAtEveryCorpus` hold thread CPU time to the budgets; each fails when the measured CPU time is forced to 0 (a local edit, recorded) and when the search is slowed past 100 ms of CPU (a local busy loop, recorded); `./gradlew performanceTest` green three runs in a row under load.
- [ ] `docs/parity/PROCESS.md` "Known CI flakes" lists only flakes still open.
- [ ] No production file and no golden changed (`git diff $(git merge-base HEAD origin/master)..HEAD --stat`).
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) 13.8.4 joins the flake ticket; it changes the clock, not iOS's budgets. | It is on the orchestrator's rerun pattern (PROCESS "Known CI flakes", last sentence); ASV-335 already took CPU time for the keystroke test. iOS's wall clock (`SearchPerformanceTests.swift:43-47`) measures a dedicated simulator; a shared CI runner's wall time does not measure the search. |
| (Plan) No dependency: test files only, none another sprint-7 ticket edits before it. | The brief: 13.8.1 starts on day one. ASV-531 edits other test files (`FarmSettingsScreenTest`, `CoopChromeTest`, `ItemDetailScreenTest`, `CoopChecklistsTest`) and `RoomTestDb`, not these. |
| (Plan) Ports about 0 iOS lines (tests of Android's own timing and waits). | Budget rule: a follow-up, not a port. |

## Close-out

(Implementer fills.)
