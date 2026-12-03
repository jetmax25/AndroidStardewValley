# ASV-440: Pin the shell's farmless paths, and fix the list and filter docs

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-400 (`ShellActivityTest.kt`), ASV-401 (`FarmRepositoryRefreshTest.kt`) |

**Backlog:** `docs/sprints/BACKLOG.md` 11.9.5, 11.1.9, 11.9.7 and the list / filter / test / build-comment part of 11.10.2 (deleted from the backlog by the sprint-6a plan).
**Parity row:** — (tests and docs on ticked rows)

## Scope

- **11.9.5** `app/src/testDebug/…/ui/shell/ShellActivityTest.kt`: today the only farmless case is `aFreshDatabase_getsItsFirstFarm_andCommunityCenterListsItsBundles` (about line 504, marked `@FarmlessDatabase`). Add two `@FarmlessDatabase` cases for ASV-346's paths through `ShellActivity.onCreate` (`firstFarmName(store)`, the `ensureFirstFarm` step run `NonCancellable`):
  - created with a saved state (`create(Bundle())`, e.g. `compose.activityRule.scenario.recreate()` after the first farm exists, or a fresh scenario launched with a saved-state bundle): the bar's farm line reads "Unnamed Farm" in the first frame and the database still holds one farm;
  - destroyed without being recreated while the first-farm insert runs (move the scenario to `DESTROYED` straight after launch): the insert finishes (one "Unnamed" row, `SELECTED_FARM_ID` set) and nothing throws.
- **11.1.9** docs only, no behaviour change:
  - `ui/design/StardewList.kt`, the `StardewListScrollState` KDoc paragraph "A list must draw its rows in one step" (line 448): add "and a loaded list never draws its header alone: with no rows it draws its empty-state row" (the case `restoreWhenRowsArrive`'s `if (first <= HEADER_ITEMS)` at line 471 still treats as loading).
  - `docs/sprints/sprint-5/ASV-332-scroll-position-on-back.md`, Decisions row 4 ("A list must draw its rows in one step … never jump"): narrow "never jump" to the two rule breaks it names.
  - `test/…/ui/design/ListScrollRestoreTest.kt` KDoc of `rowsArrive` (line 56, "the header and the plank"): `LateList` draws the header alone while it loads.
- **11.9.7** `test/…/ui/design/ListDisplayOptionsMenuTest.kt`: a `refresh()` test: `revision` moves by one, `options` is unchanged, the store holds no new entry, `onChange` is not called (`ListDisplayOptionsMenu.refresh()` KDoc, "Writes nothing and calls no `onChange`", lines 56–65).
- **11.10.2 (this part)**:
  - `ui/design/StardewFilterSheet.kt`: the over-long KDoc line (now line 91, 187 columns: "… `StardewFilterSheetMetric.TEST_TAG` (iOS `list_display_options_sheet`)") wrapped under 120.
  - `ui/design/StardewTrackerList.kt` KDoc (lines 17–36): add that a feature changing a session filter calls `ListDisplayOptionsMenu.refresh()` so the sheet and pills redraw.
  - `test/…/repositories/FarmRepositoryRefreshTest.kt` comment at about line 378 (ASV-333's first load): say what the test's own seeded farm stands in for now that the first load inserts through `FarmDao.insertFirstFarmIfEmpty`.
  - `app/build.gradle` comment above `performanceTestPattern` (about lines 142–146) says the timing tests "assert wall-clock limits"; `SearchKeystrokePerformanceTest` asserts median CPU time: say "CPU-time or wall-clock".

## Out of scope

- The other 11.10.2 parts: `CraftingListScreen.kt` and `QuestsRoutes.kt` KDoc (lane CK4, ASV-443), `PerfectionSource.kt` KDoc (ASV-448).
- Any change to `StardewList.kt` code, `ShellActivity.kt` or `app/build.gradle` beyond the comment text.

**Files:** `app/src/testDebug/…/ui/shell/ShellActivityTest.kt` (after ASV-400), `…/ui/design/StardewList.kt` (KDoc), `…/ui/design/StardewFilterSheet.kt` (KDoc), `…/ui/design/StardewTrackerList.kt` (KDoc), `test/…/ui/design/ListScrollRestoreTest.kt` (KDoc), `test/…/ui/design/ListDisplayOptionsMenuTest.kt`, `test/…/repositories/FarmRepositoryRefreshTest.kt` (comment), `app/build.gradle` (comment text only), `docs/sprints/sprint-5/ASV-332-scroll-position-on-back.md` (one Decisions row). About 120 lines.

## Acceptance criteria

- [x] `ShellActivityTest`: two new `@FarmlessDatabase` cases (saved-state create; destroy without recreate) pass; each is shown to fail on a broken `ShellActivity` (e.g. `firstFarmName` returning null without the insert; the insert started on a cancellable scope) and the close-out records how. ASV-400's cases unchanged.
- [x] `ListDisplayOptionsMenuTest.refresh_movesRevision_writesNothing_callsNoOnChange` passes, and fails when `refresh()` also calls `onChange` (recorded).
- [x] `git diff --stat` on `StardewList.kt`, `StardewFilterSheet.kt`, `StardewTrackerList.kt`, `app/build.gradle` shows comment lines only; no golden changes.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) Layer `logic`: tests and KDoc only; no golden and no new shot (the `ShellActivityTest` cases are Robolectric, not Roborazzi). | The `ui` layer check asks for a Roborazzi shot (`.claude/sprint-config.json`). |
| (Plan) The `app/build.gradle` comment fix is this ticket's only edit of a single-writer hotspot; no other S6a ticket edits that file. | LANES hotspots. |

## Close-out

- **11.9.5** `ShellActivityTest`, two `@FarmlessDatabase` cases (ASV-400's cases unchanged):
  - `aRecreatedShell_drawsTheFirstFarmsLineInItsFirstFrame_andKeepsOneFarm`: after the first launch made the farm, `scenario.recreate()` (`onCreate` with a saved state). An `onActivityPostCreated` callback reads `shellFarmName`'s value as `onCreate` returns (what `setContent` first draws, before the main looper runs the collection): `(saved state, "Unnamed Farm")`; then one "Unnamed" row, selected.
  - `aShellDestroyedDuringTheFirstFarmInsert_stillCommitsIt` (also `@HeldStoreWrites`): the store's write dispatcher holds the first-farm insert, so the start-up step misses its 1 s bound; the scenario moves to `DESTROYED`, the writes are released, and one "Unnamed" row lands with `SELECTED_FARM_ID` set; no released write threw.
  - Shown to fail on a broken `ShellActivity` (both at once, one run); after the review fixes `ShellActivityTest` is 21/21 twice with `--rerun`, and `lintDebug` is green: `firstFarmName` skipped (null, no insert) on a saved-state create fails the first with `expected:<[(true, Unnamed Farm)]> but was:<[(true, null)]>`; the insert run without `NonCancellable` fails the second with `expected:<[Unnamed]> but was:<[]>`.
  - Review of #221, note 1: `aShellRecreatedOnAFarmlessDatabase_makesTheFirstFarm_andDrawsItsLineInItsFirstFrame` deletes the first launch's farm and removes `SELECTED_FARM_ID`, then `recreate()`: the saved-state `onCreate` makes the first farm and its name reads at `onCreate` ("Unnamed Farm"), one farm, selected. With #182's mutation (skip `ensureFirstFarm` on a saved-state create, still read the name) it fails `expected:<[(true, Unnamed Farm)]> but was:<[(true, null)]>`; the other 20 `ShellActivityTest` cases pass under that mutation, so this case is the one that pins it.
  - Review notes 2–3: the destroyed case no longer claims to see store-thread throws (`DispatchedTask.run()` catches them), only main-thread ones (`idle()` rethrows); `@HeldStoreWrites` without `@FarmlessDatabase` fails fast in `seams.apply`.
  - Waits use `onAllNodes(...).fetchSemanticsNodes()` (`waitForText`) and a plain poll on the stored selection; no `fetchSemanticsNode()` in `waitUntil`.
- **11.9.7** `ListDisplayOptionsMenuTest.refresh_movesRevision_writesNothing_callsNoOnChange` passes; with `refresh()` also calling `onChange(state.value)` it fails `expected:<0> but was:<1>`.
- **11.1.9 / 11.10.2** comment-only edits in `StardewList.kt`, `StardewFilterSheet.kt` (the 187-column line wrapped), `StardewTrackerList.kt`, `ListScrollRestoreTest.kt`, `FarmRepositoryRefreshTest.kt`, `app/build.gradle` ("CPU-time or wall-clock") and the ASV-332 Decisions row 4. No golden changes.
- Local runs: `ShellActivityTest` 20/20, `ListDisplayOptionsMenuTest` 18/18, `ListScrollRestoreTest` 6/6, `FarmRepositoryRefreshTest` 10/10, `lintDebug`. The full validate command runs on CI.
- Rebased onto ASV-405 (#214, `be50566f`) before the PR's first push; later updates merge `origin/master` (A19). `ShellActivityTest` 20/20 again on it, and both breaks re-run against ASV-405's `ShellActivity` (`firstFarmName(store, coop)` skipped on a saved state; `NonCancellable` removed) fail with the same messages.
