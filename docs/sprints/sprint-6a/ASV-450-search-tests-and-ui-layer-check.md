# ASV-450: Make the search tests able to fail, and fit the `ui` layer check to old-screen tickets

| Status | Layer | Depends on |
|--------|-------|------------|
| done | infra | — |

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

- [x] `aSliceScoresAsTheWholeWord` fails under the offset-ignoring mutation (the close-out records the mutation and the failure, and whether the test changed).
- [x] `SearchKeystrokePerformanceTest` fails when the measured CPU time is forced to 0 (a seam or a local edit, recorded) and still passes in `./gradlew performanceTest`.
- [x] `python3 -c "import json; json.load(open('.claude/sprint-config.json'))"` succeeds; only `layers.ui` changed.
- [x] Validate command green. **Close-out:** CI `build` green on PR #233's head `bbbe2f34` (the full validate command on Linux).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) The perf test lives in `test/…/ui/search/`, not `test/…/search/`. | Found at planning; LANES B2's path is corrected here. |
| `aSliceScoresAsTheWholeWord` left unchanged. | It already fails under the offset-ignoring mutation (expected 1, was 4), so the ticket's "if it fails, leave the test" branch applies. |
| The CPU clock is turned on (`isThreadCpuTimeEnabled = true`) when off, then asserted on, rather than only asserted. | The ticket allows either; turning it on keeps a JVM that ships it off from failing for no regression. |
| The "above 0" check is on every keystroke's median (the smallest), not only the worst one. | A clock that reads 0 makes every median 0; checking the smallest also catches a clock that misses some keystrokes. A keystroke through the field, search and layout always costs measurable CPU (the smallest seen is several ms). |
| Wall backstop `WALL_BACKSTOP_MS = 1000` on each keystroke's median wall time. | Unloaded the worst median is about 35 ms; under a full 10-core load it reached 195 ms (ASV-335), and 215 ms on this run with other agents' builds on the Mac. 1000 ms is about five times the loaded figure and ten times the CPU budget, so a busy runner never trips it, while a keystroke that blocks or does ten times the work does. |
| Ticket doc edited (Status, boxes, Close-out). | Implementer template step 4. |

## Close-out

- **11.9.8 slice test:** mutation `for (position in 0 until length)` in `FuzzyTerm.distance(words, offset, length)` (`search/SearchText.kt`, the slice overload ignoring its offset): `SearchTextTest > aSliceScoresAsTheWholeWord FAILED`, `AssertionError: expected:<1> but was:<4>` (line 153: the slice read "xxsandfi"). Restored; test unchanged.
- **11.9.8 keystroke test:** local edit in `type()` returning `0L / 1e6` for the CPU time (as a clock measuring nothing would): `./gradlew performanceTest --tests '*SearchKeystrokePerformanceTest'` failed with `keystroke "a" measured a median 0.0 ms of CPU: the clock measures nothing`. Before this ticket the same edit passed (0 < 100). Restored.
- Real run (Mac, 4 GB heap, other builds running): `testDebugUnitTest --tests '*search.SearchTextTest' performanceTest lintDebug` BUILD SUCCESSFUL; SearchTextTest 23/23, SearchPerformanceTest 4/4, SearchKeystrokePerformanceTest 1/1 (`PERF keystroke to rows text="cc" median cpu ms=41.9 median wall ms=214.8 worst single wall ms=309.1`).
- **11.10.4:** `layers.ui` now reads "Compose screen: Robolectric Compose test + Roborazzi screenshot committed; old View screen: Robolectric test of the screen (screenshot optional)"; JSON loads; no other key changed.
- Validate command: run by CI on the PR (the full local validate was not run; the ticket's tests and `lintDebug` were).
