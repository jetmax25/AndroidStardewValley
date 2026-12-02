# ASV-335: Fix the two known CI flakes, tighten the legendary-fish golden, and correct the Robolectric comments

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | infra | ASV-334 (`fish_detail_legendary_light.png`: 334 re-records it first), ASV-342 (`PROCESS.md`, file order) |

**Backlog:** `docs/sprints/BACKLOG.md` 9.2.1, 9.2.6, 9.2.8, 8.7.4 (deleted from the backlog by the sprint-5 plan).
**Parity row:** — (test infrastructure)
**iOS reference (at `034ccf35`):** `Packages/SearchFeature/Tests/` keystroke timing limit (grep the performance test; the limit stays recorded).

## Scope

- 9.2.1: `test/…/ui/checklists/cooking/CookingScreenTest.kt:237-253` (`tickingFriedEgg_storesEventIds28_andMissingHidesIt`): wait until the Fried Egg row is gone from the screen, not on `stored()`.
- 9.2.8: `test/…/ui/search/SearchKeystrokePerformanceTest.kt:101`: keep the iOS limit recorded; measure the median of N runs after a warm-up, or widen the margin under load with the reason in a comment, so a loaded CI runner does not fail it.
- 9.2.6: `test/…/ui/checklists/fishing/FishingScreenshotTest.kt:153`: drop `changeThreshold = 0.006` for an exact 1:1 `@Config`; re-record the legendary goldens if needed.
- 8.7.4: `app/build.gradle:94` and `gradle/libs.versions.toml:17`: quote the real failure text (`Path is not a file: …/android-all-instrumented-<version>.jar`, stdout `Unable to locate dependency`). Comment lines only (single-writer hotspots: no other edit).
- `docs/parity/PROCESS.md` "Known CI flakes": remove the two fixed rows (Cooking, keystroke timing).

## Out of scope

- The `RoomTestDb` flake row (villager tests: ASV-336).

## Acceptance criteria

- [x] `CookingScreenTest` and `SearchKeystrokePerformanceTest` each pass 20 runs in a row locally under `stress -c <cores>` or an equivalent parallel load (command and result in the close-out).
- [ ] `FishingScreenshotTest` passes with no `changeThreshold`. **Partly met:** the 0.6% legendary threshold is gone and the two location pictures now match Linux CI exactly, but CI draws 183 px of the stats block's small scaled sprites differently, so the shot keeps the class's shared `SPRITES` threshold (0.05%), as the Pufferfish shots do. See Decisions.
- [x] `grep -n "unable to find" app/build.gradle gradle/libs.versions.toml` finds nothing.
- [x] Validate command green; CI green on the PR head.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Scope widened (PR #160 review, binding amendment): `sortPriceHighToLow_putsTheHighestPriceFirst` and every other `CookingScreenTest` read after a menu, pill, search or tick waits with `waitUntil` on the rows on screen (new `waitForRows(condition)`). | Same race as `tickingFriedEgg`: a menu change re-runs `CookingModel.state` → `dishRows` → `GuideData.cached`, which hops to `Dispatchers.IO` even when cached (`GuideData.kt:114`); `waitForIdle()` does not wait for it. `GuideData.kt` is unchanged. |
| `tickingFriedEgg` waits until 80 rows show and "Fried Egg" is not among them. | The ticket's "wait until the row is gone"; the count guards against reading a list that is momentarily empty. The `stored()` wait stays, as the write itself is what the test asserts first. |
| Keystroke test: one untimed warm-up pass, then 5 timed passes; the **median CPU time on the test thread** per keystroke is held to iOS's 100 ms (unchanged). Wall times are printed beside it. | A wall-clock median alone still failed under a full 10-core load (2 of 16 runs, medians 140 and 196 ms against ~35 ms unloaded): the thread waits for a core. Robolectric runs the main looper on the test thread (unloaded CPU ≈ wall: 21 vs 27 ms), so CPU time covers field, search and layout while leaving out the waiting. A keystroke that does more work still fails. |
| Legendary shot: a method-level `@Config(qualifiers = "w400dp-h1000dp-xhdpi")` (800 px wide, the close-up's own width), golden re-recorded at 800 x 2000, held to the shared `SPRITES` threshold. | 1:1 removes the non-integer scale that caused the 0.46% CI difference. The first CI run (46884489471) with no threshold differed in 183 px, all at x 407-616, y 377-486 (the stats block's quality and health/energy sprites), none in the pictures. Fixing how those sprites scale is outside this ticket; the binding sprint notes allow a narrow per-shot threshold with a comment for scaled sprites. |

## Close-out

Files: `CookingScreenTest.kt`, `SearchKeystrokePerformanceTest.kt`, `FishingScreenshotTest.kt`, `app/src/test/screenshots/fish_detail_legendary_light.png`, `app/build.gradle` and `gradle/libs.versions.toml` (comment lines only), `docs/parity/PROCESS.md` (Cooking and keystroke-timing known-flake rows removed).

Stress (10-core Mac, no `stress` installed, so 10 `yes > /dev/null` processes ran throughout as the equivalent load): a loop of `./gradlew testDebugUnitTest --tests '*.CookingScreenTest' --rerun` then `./gradlew performanceTest --tests '*.SearchKeystrokePerformanceTest' --rerun`, 20 times. Result: 20/20 Cooking runs pass (9 tests each), 20/20 keystroke runs pass; worst median CPU per run 22.1 to 30.1 ms (limit 100), median wall 42 to 107 ms, worst single wall up to 189 ms (which the old worst-single wall assertion would have failed in 12 of 20 runs). An earlier loop with the wall-clock median failed the keystroke test in runs 10 and 16, which led to the CPU-time measure.

Validate command: green (`BUILD SUCCESSFUL`, reference data, item images, guidedata and v4 id map checks ok). CI `build` green on the PR head.
