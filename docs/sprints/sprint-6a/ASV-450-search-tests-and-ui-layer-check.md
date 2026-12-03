# ASV-450: Make the search tests able to fail, and fit the `ui` layer check to old-screen tickets

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | infra | — |

**Backlog:** `docs/sprints/BACKLOG.md` 11.9.8, 11.10.4 (deleted from the backlog by the sprint-6a plan).
**Parity row:** — (tests and planning config)

## Scope

- **11.9.8** `test/…/search/SearchTextTest.kt` `aSliceScoresAsTheWholeWord` (lines 150–155). The row says it "compares a value with itself"; on `83825602` it compares `term.distance("sandfisk")` with `term.distance(packed, 2, 8)` and pins `1`. Check by mutation whether it can fail: make the slice overload ignore its offset (read from 0) and run it. If it fails, record that and leave the test; if it passes, rewrite it so it does (e.g. a packed buffer whose prefix alone would score differently).
- **11.9.8** `test/…/ui/search/SearchKeystrokePerformanceTest.kt`:
  - about line 84 asserts `threads.isCurrentThreadCpuTimeSupported` only; also require (or turn on) `isThreadCpuTimeEnabled`, since a supported-but-disabled clock reads 0 or -1 and every keystroke would pass;
  - the budget check (about lines 115–122) passes on a median of 0: assert the median CPU time is above 0 before comparing it with `BUDGET_MS`;
  - add a wall-time backstop: the median wall time per keystroke under a generous limit (record the figure and why), so a test thread that measures nothing still bounds the keystroke.
- **11.10.4** `.claude/sprint-config.json` `layers.ui` ("Compose screen; Robolectric Compose test + Roborazzi screenshot committed") does not fit an old-View fix (ASV-341, ASV-451): reword so a `ui` ticket on an old View screen is checked by a Robolectric test of that screen (screenshot optional), e.g. "Compose screen: Robolectric Compose test + Roborazzi screenshot committed; old View screen: Robolectric test of the screen".

## Out of scope

- `SearchText` code (no behaviour change). The golden thresholds of 11.9.9 (S9).

**Files:** `test/…/search/SearchTextTest.kt`, `test/…/ui/search/SearchKeystrokePerformanceTest.kt`, `.claude/sprint-config.json` (`layers.ui` only). About 60 lines.

## Acceptance criteria

- [ ] `aSliceScoresAsTheWholeWord` fails under the offset-ignoring mutation (the close-out records the mutation and the failure, and whether the test changed).
- [ ] `SearchKeystrokePerformanceTest` fails when the measured CPU time is forced to 0 (a seam or a local edit, recorded) and still passes in `./gradlew performanceTest`.
- [ ] `python3 -c "import json; json.load(open('.claude/sprint-config.json'))"` succeeds; only `layers.ui` changed.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) The perf test lives in `test/…/ui/search/`, not `test/…/search/`. | Found at planning; LANES B2's path is corrected here. |

## Close-out

(Implementer fills.)
