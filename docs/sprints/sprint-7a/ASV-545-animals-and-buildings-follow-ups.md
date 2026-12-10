# ASV-545: Animals and buildings follow-ups: stale KDocs, the A12 caller list, the upgrade planner's screen rules and the animals screen checks (BACKLOG 14.3.2, 14.3.3, 14.3.5, 14.3.6, 14.3.8, 14.9.1)

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

**Backlog:** `docs/sprints/BACKLOG.md` 14.3.2, 14.3.3 (all but `test/…/ui/crops/HarvestCalculatorScreenTest.kt:363`, which ASV-539 fixes with that file), 14.3.5 (its `ui/buildings/BuildingsRoutes.kt:42` part only; the Perfection parts are ASV-536's), 14.3.6, 14.3.8, 14.9.1 (each deleted from the backlog by the sprint-7 plan once both owning tickets are planned).
**Parity row:** `docs/parity/MATRIX.md` → Animals + chores; Buildings, tools, renovations (fixes on ticked rows).
**iOS reference (at `034ccf35`):** none ported. The KDoc fixes name iOS's root-only `coopScoped` (`Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:798`, `coopScoped(.buildings, …)`, already cited at `ui/buildings/BuildingsRoutes.kt:45`); the tests pin Android's own screen rules (LANES rules 3, 5, 6; DECISIONS A12, A14).

## Scope

- **14.3.2** `…/buildings/BuildingsListModel.kt:62`: the `scope` parameter's KDoc says "The screen's own scope (A14)"; the list's model is built on the group holder's `viewModelScope` (`ui/buildings/BuildingsRoutes.kt:126`, `BuildingsListModel(reads, displayOptions, viewModelScope)`). Say so: the holder's scope, so the list's state outlives a push over it (A14).
- **14.3.5 (this part)** `…/ui/buildings/BuildingsRoutes.kt:36-46` (file KDoc): line `:42` lists Perfection among the pushes of the upgrade **page**; Perfection pushes the Buildings **list** (`ui/perfection/PerfectionScreen.kt:100`, `OBELISKS, GOLDEN_CLOCK -> BuildingsRoutes.buildings(ShellTab.Checklists)`). Move "Perfection" to the list's sentence (the list pushed on the Checklists tab by Perfection's Obelisks and Golden Clock rows, ASV-473).
- **14.3.3** stale KDocs after ASV-481 and ASV-468:
  - `…/ui/animals/AnimalPageScreen.kt:75` and `:129` ("No co-op item until ASV-481"): none, by design: iOS mounts the switcher on roots only (`coopScoped` on the Animals root, as `AnimalChoresScreen.kt:84` says); the pages carry none.
  - `…/ui/animals/AnimalRosterScreen.kt:73` ("no co-op item (ASV-481): the roster is shared (A20)"): the reason is iOS's root-only `coopScoped` (My animals is a pushed page), not only A20.
  - `…/animals/AnimalEditorModel.kt:13` ("leaves the form ([onDone])") and `…/animals/AnimalDetailModel.kt:111` ("leaves the page ([onRemoved])"): the models no longer leave; the screens go back through `rememberToggleThenGoBack` (`ui/animals/AnimalEditorScreen.kt:108`, `ui/animals/AnimalPageScreen.kt:158`), and `onDone` / `onRemoved` (`AnimalEditorModel.kt:58`, `AnimalDetailModel.kt:142`) are kept for tests only: say so in both KDocs.
  - `test/…/ui/animals/AnimalsScreenTest.kt:328-331` (KDoc of `theRootIsTitledAnimalsAndPushesTheRosterTheEntryAndTheForm`: "both Coming soon until ASV-468"): the form and the entry are built; say the test asserts their routes.
- **14.9.1** `docs/parity/DECISIONS.md` A12 (`:48`): its caller list ("since sprint 6a the farm editor's Submit … and the to-do editor's Delete … also use it") lacks the animal editor's Save (`ui/animals/AnimalEditorScreen.kt:108`, ASV-466/468) and the entry page's "Remove animal" (`ui/animals/AnimalPageScreen.kt:158`, ASV-468): add both, with "caller list updated at the sprint-7a plan (ASV-545)".
- **14.3.6** upgrade planner tests, `test/…/ui/buildings/UpgradePlannerScreenTest.kt`:
  - the per-visit model scope: `UpgradePlannerScreen` builds its `UpgradePlannerModel` on the screen's `rememberCoroutineScope()` (`ui/buildings/UpgradePlannerScreen.kt:70-71`; KDoc `:60-61`, "The planner model is this visit's, on the screen's scope"), never on the holder's `viewModelScope`. Pin it: after the planner is opened and popped, the group holder's `viewModelScope` job has the same number of children as before it opened (only the holder's own source).
  - a screen-level LANES rule-6 test: the real screen (not `UpgradePlanner` with a hand-set state, as `whileItLoadsOnlyTheBarDraws`, `:414`, does) opened while `room.io` is blocked (a gate on Room's thread) draws the bar alone, never the empty text; after the gate opens, the content.
  - a material opened off the Farm tab: the planner opened on the Checklists tab (`openThePlanner(tab)`, `:172`) opens a material's item page on that tab (`tab/Checklists/item/<id>`, `ShellNavigator.currentRoute()`), as the Farm-tab case does (`:282-290`).
- **14.3.8** `test/…/ui/animals/AnimalsScreenTest.kt` hardening:
  - a tap test for the chores' "Nothing matches" state: a search that matches no chore shows the shared empty row, and its tap clears the search (`ui/animals/AnimalChoresScreen.kt:161-163`, `NoMatches` → `search = ""`), the rows coming back;
  - 44 dp checks (the `minimum` / `height` pattern of `AnimalPageScreenTest.kt:294`, `:375`) on the chores' "My animals" row, a chore row, a My animals entry row, and the rows of the chores' "Sort & filter" sheet (`AnimalChoresScreen.kt:229`);
  - `waitFor(entryRow(hen))` then `label(entryRow(hen))` (`:488-489`) waits for the node, not its label: wait until the label reads `"Henrietta, White Chicken · Coop"`.

## Out of scope

- `test/…/ui/crops/HarvestCalculatorScreenTest.kt:363` (ASV-539). Perfection's Buildings tests and KDoc (ASV-536). Any change to how the animals or buildings screens behave.

**Files:** `…/buildings/BuildingsListModel.kt` (KDoc), `…/ui/buildings/BuildingsRoutes.kt` (KDoc), `…/ui/animals/AnimalPageScreen.kt` (KDoc), `…/ui/animals/AnimalRosterScreen.kt` (KDoc), `…/animals/AnimalEditorModel.kt` (KDoc), `…/animals/AnimalDetailModel.kt` (KDoc), `docs/parity/DECISIONS.md` (A12 only); tests `test/…/ui/buildings/UpgradePlannerScreenTest.kt`, `test/…/ui/animals/AnimalsScreenTest.kt`. About 220 lines (KDoc about 20, tests about 200). No golden.

## Acceptance criteria

- [x] `UpgradePlannerScreenTest.thePlannersModelLivesOnTheVisitsScope_notTheHolders`: the holder's `viewModelScope` job children count is the same before the planner opens and after it is popped; it fails when the model is built on `viewModelScope` (a local edit, recorded).
- [x] `UpgradePlannerScreenTest.theRealScreenWhileRoomIsBlocked_drawsOnlyTheBar`: with Room's thread held by a gate, the bar shows and neither the content nor the empty text; after the gate opens, the planner's content.
- [x] `UpgradePlannerScreenTest.aMaterialOnTheChecklistsTab_opensItsItemOnThatTab`: route `tab/Checklists/item/<material id>`, asserted with `ShellNavigator.currentRoute()`.
- [x] `AnimalsScreenTest.theChoresNothingMatchesRow_clearsTheSearchOnTap`, `AnimalsScreenTest.theRowsAndTheChoresSheet_areAtLeast44DpTall`, and `theRenderedRosterComposesItsPartsAndItsRowsAct` waiting for the entry row's label itself; each new case shown to fail on a broken screen (an empty row whose tap does nothing; a row clipped to 40 dp; recorded).
- [x] The KDoc fixes are in (`BuildingsListModel.kt:62`, `BuildingsRoutes.kt` file KDoc, `AnimalPageScreen.kt` ×2, `AnimalRosterScreen.kt`, `AnimalEditorModel.kt`, `AnimalDetailModel.kt`, the `AnimalsScreenTest` KDoc) and DECISIONS A12 names the two animal callers.
- [x] No golden changes.
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) 14.3.3's `HarvestCalculatorScreenTest.kt:363` KDoc goes with ASV-539, which edits that test file for 13.5.5. | One owner per file per stage (LANES rule 1). |
| (Plan) 14.3.5 is split: `BuildingsRoutes.kt`'s KDoc here, the Perfection KDoc and tests with ASV-536. | `ui/buildings/` is this ticket's; the `perfection/` files are ASV-536's (and the Island lane's in sprint 7b). |
| (Plan) The 44 dp rows are the chores' "My animals" row, a chore row, an entry row and the sheet's rows. | The #275 review named "three rows and the chores sheet"; these are the three row kinds the chores and My animals screens draw. |
| (Plan) Ports 0 iOS lines; logic layer (no golden). | Follow-up tests and comments. |
| The label wait is fixed where Scope cites it (`aChoreIsACompletionAndKeptInsideIsNot`, Henrietta's row, which `:488-489` is in) **and** in `theRenderedRosterComposesItsPartsAndItsRowsAct` (Daisy's row, the same `waitFor` then `label` pattern), which the acceptance box names. | The box and Scope name different tests for one defect; fixing both satisfies each literally. A `waitForLabel` helper is added to `AnimalsScreenTest` (as `UpgradePlannerScreenTest` has). |
| The 44 dp test collects every row under 44 dp and fails once, naming them all; the sheet's rows are its pills (every clickable node under `StardewFilterSheetMetric.TEST_TAG`), and the test fails if the sheet draws none. | One mutation run then shows each of the four row kinds failing (below), and an empty sheet cannot pass vacuously. |
| The planner's scope test (renamed `thePlannersModelNeverRunsOnTheHoldersScope` in review, from the box's `thePlannersModelLivesOnTheVisitsScope_notTheHolders`) counts the holder's `viewModelScope` job's children while the planner is open as well as after it is popped. | The ticket asks for "after popped"; the count while open is the same claim (a model on the holder's scope adds a child at once) and fails first with a clearer message. |
| Room's thread is held with `room.db.queryExecutor.execute { gate.await(…) }`, as `ChainCalculatorScreenTest.aPresetRoute_drawsNothingUnderTheFieldUntilTheFarmIsRead` does; the wait for the catalog pumps the main looper. | Not a lock test (the ticket adds no read-modify-write), so the "two real threads, never `RoomTestDb.io`" rule does not apply; the gate blocks the one Room thread the screen's progress read needs. |
| The A12 caller list says "since sprint 6b" for the two animal callers. | ASV-466 and ASV-468 are sprint-6b tickets (`docs/sprints/sprint-6b/README.md`). |

## Close-out

- Files (all in the ticket's Files line; nothing outside it): KDoc in `buildings/BuildingsListModel.kt`, `ui/buildings/BuildingsRoutes.kt`, `ui/animals/AnimalPageScreen.kt` (×2), `ui/animals/AnimalRosterScreen.kt`, `animals/AnimalEditorModel.kt`, `animals/AnimalDetailModel.kt`; `docs/parity/DECISIONS.md` (A12 only); tests `UpgradePlannerScreenTest` (+3), `AnimalsScreenTest` (+2, the roster KDoc, two label waits); this ticket. No golden added, changed or re-recorded.
- Tests: every `runBlocking` under `withTimeout`; each wait holds the condition the next line asserts (labels through `waitForLabel`; the NoMatches tap waits for the chore, the cleared search and the empty row gone together); routes through `ShellNavigator.currentRoute()`. No new test writes under a lock: the planner tests only read (their setup `plan(…)` runs and releases `BuildingsProgress.lockFor` before the screen opens); the animals tests write only through the existing `edit { }`, which waits for `AnimalRosterStore.lockFor` first.
- Mutations (`mutate.py` in the session scratchpad applied all at once; the five new tests run, all five failed, each with its own message; the files restored byte for byte, `git status` showing only the ticket's files):
  - M1, `UpgradePlannerModel(source.reads, holder.viewModelScope, …)`: `thePlannersModelNeverRunsOnTheHoldersScope` (then named `thePlannersModelLivesOnTheVisitsScope_notTheHolders`) FAILED ("the planner put a coroutine on the holder's scope expected:<1> but was:<2>").
  - M2, `UpgradePlanner` draws its content once `state != null` (no `isLoaded`): `theRealScreenWhileRoomIsBlocked_drawsOnlyTheBar` FAILED ("the content drew before the farm was read").
  - M3, the planner route built with `deps(ShellTab.Farm)`: `aMaterialOnTheChecklistsTab_opensItsItemOnThatTab` FAILED (expected `tab/Checklists/item/(O)388`, was `tab/Farm/item/(O)388`).
  - M4, the chores' `NoMatches` tap does nothing (`Unit` for `search = ""`): `theChoresNothingMatchesRow_clearsTheSearchOnTap` FAILED (timeout at the post-tap wait, `AnimalsScreenTest.kt:655`).
  - M5, `Modifier.height(40.dp)` on "My animals", a chore row, an entry row and `StardewPill` (for its `defaultMinSize`): `theRowsAndTheChoresSheet_areAtLeast44DpTall` FAILED naming all of them ("My animals, the chore row, the entry row, the sheet's "In-game order", "A–Z", "Show completed", "Hide completed"").
- Limit (review N1 of #304): the scope test proves only that the planner model never runs on the holder's `viewModelScope`; a model on a scope that is never cancelled (neither the holder's nor the visit's) would pass it. Hence the rename.
- Review fixes (#304): the models' `onDone` / `onRemoved` / `remove()` KDoc; "Mark all petted" joins the 44 dp test; the Room gate times out after 3 × `TIMEOUT`; A12 says "updated in sprint 7a"; KDoc and import tidying.
  - M6 (review N2), "Mark all petted" at `Modifier.height(36.dp)`: `theRowsAndTheChoresSheet_areAtLeast44DpTall` FAILED ("rows under 44 dp expected:<[]> but was:<[Mark all petted]>"); the file restored byte for byte.
- Notes for ASV-525 (the teardown lock check), verified against the code at this head:
  - `UpgradePlannerScreenTest`: the three new tests take no lock while a screen is up. `@After waitForTheLocks` still polls `BuildingsProgress.lockFor(farmId, ProgressScope.HOST)` only; the existing tests that tick on the upgrade page (`planningOnThePageShowsHereAfterBack`) are the ones that can leave that lock briefly held. `theRealScreenWhileRoomIsBlocked_drawsOnlyTheBar` releases its Room gate in a `finally` (and the gate times out by itself after 10 s), so the drain never waits on it.
  - `AnimalsScreenTest`: the two new tests write only through `add(…)` → `edit { }` (waits for `AnimalRosterStore.lockFor(farmId)` first, then runs on the test thread to completion). `@After waitForTheLock` polls `AnimalRosterStore.lockFor(farmId)`, which the roster's writes and the chores' toggles and "Mark all petted" also take (`AnimalChoresModel.kt:146`, `:168`); neither new test taps a chore, so a check over every process-wide map should find nothing new from them. The Artisan flip (`SkillsProgress.lockFor`) is `AnimalPageScreenTest`'s, not this class's.
- Validate: `assembleDebug lintDebug performanceTest`, then `testDebugUnitTest verifyRoborazziDebug`, then the four Python checks, each green locally (see the PR body); then CI.
