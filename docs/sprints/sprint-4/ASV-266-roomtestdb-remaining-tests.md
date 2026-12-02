# ASV-266: Move the remaining unit tests onto the RoomTestDb rule

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | infra | ASV-263 (merged, PR #137) |

**Parity row:** none (test infrastructure)
**iOS reference (at `034ccf35`):** none

**Files:** `app/src/test/java/com/pickledgames/stardewvalleyguide/testing/RoomTestDb.kt`; the teardown of the tests listed in Scope; this ticket; one row in `docs/sprints/sprint-4/README.md`.

## Problem

ASV-263 added `RoomTestDb` (an outermost JUnit rule that owns the in-memory database and Room's thread, and tears down dispose → cancel scopes → drain → close) but skipped test files that open PRs edited at the time. Those, and screen tests merged since, still close the database by hand in `@After` while a Compose screen or a view model still reads it. The leaked query fails a later test with "connection pool has been closed", "Database is closed" or `UncaughtExceptionsBeforeTest`; seen: `CommunityCenterScreenTest.aRowTap_opensItsBundle`. Also, `RoomTestDb.after()` stops Room's thread only if `db.close()` returns, and its doc says the database closes "only after everything reading it stopped", which is not true for a view model built directly: its `viewModelScope` is never cancelled; the drain is what makes it safe.

## Scope

- `RoomTestDb.kt`: stop the thread in a nested `try`/`finally`, so it shuts down even when `db.close()` throws; make the class doc say what the rule stops (the screen, its own scopes), that a directly built view model keeps its scope, and that the drain makes that safe.
- Move onto `RoomTestDb` (`room.db`; `FarmStore`s that wrote on the default `Dispatchers.IO` now write on `room.io`; no test calls `db.close()`):
  - Compose: `ui/checklists/communitycenter/CommunityCenterScreenTest`, `ui/quests/QuestsListScreenTest`, `ui/quests/QuestsScreenshotTest`, and (`testDebug`) `ui/shell/ShellScreenshotTest` (Today's settled state) and `ui/shell/ShellActivityTest` (added after #147 merged; its seams rule no longer closes the database).
  - Model: `itemdetail/ItemStatusTest` (an `ItemDetailViewModel` with `stateIn(Eagerly)` built directly, never cleared).
- Every assertion and test count unchanged.

## Out of scope

- `ui/villagers/**` and `villagers/**` (Sprint 3).
- Test files that open PRs edit at the time of writing: none left (`testDebug/ui/shell/ShellActivityTest` was skipped while #147 was open and moved onto the rule after it merged). The master files those PRs edit are already on the rule (`ui/checklists/ChecklistsNavGraphTest`, `communitycenter/BundleScreenTest` in #147; `communitycenter/JojaChecklistTest` in #146). New test files in open PRs (`ShoppingListScreenTest`, `ShoppingListScreenshotTest` #146; `ui/extras/BooksScreenTest`, `BooksScreenshotTest`, `ExtrasItemGroupTest` #142; `StardewRowControlTest`, `SearchRoutingTest` #147) are checked by their own reviews.
- Tests whose database has no live collector (DAO, store, catalog and one-shot model tests that read with `first()`, e.g. `FishingModelTest`, `MuseumModelTest`, `CookingModelTest`, `CommunityCenterRoomsTest`, `TodayRouteTest`), the Rx `FarmRepository*Test`s, and `FarmTodayDataSourceTest` (closes the database mid-test on purpose), as in ASV-263.
- Production code.

## Acceptance criteria

- [x] `RoomTestDb.after()` stops Room's thread in a nested `finally` after `db.close()`; its doc says a directly built view model keeps its scope and the drain makes it safe.
- [x] Every test in Scope uses `RoomTestDb`; no non-villager test outside the skipped files builds an in-memory database with a live screen or model collector and closes it by hand (`grep -rl "Room.inMemoryDatabaseBuilder" app/src/test app/src/testDebug` lists only villager, no-collector and skipped files).
- [x] Touched classes' test counts and assertions unchanged.
- [x] The full `testDebugUnitTest` run 3 times; failures and closed-database traces counted in Close-out.
- [x] CI green (PR #149, `build` pass 7m7s).
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| `CraftingListScreenTest`'s second database left as it is | ASV-263 already moved it onto its own rule (`emptyRoom`, `emptyRoom.io`); no hand close remains in that file. |
| `ShellScreenshotTest` (`testDebug`) added, though not named by reviewers | It closed its database in a `finally` right after clearing `TodayViewModel`, while Room work the model started could still be queued; it is a Today (S2) test, and no open PR edits it. `testDebug` compiles with `test`, so it can use the rule. |
| `ItemStatusTest` keeps its `Dispatchers.Unconfined` `FarmStore` and does not clear its view model | Same rule as ASV-263 (tests on `Unconfined` keep it); the view model is built directly as in `ItemDetailScreenTest`, and the drain covers it (the doc now says so). |
| `ShellActivityTest` skipped at first, then moved onto the rule after merging `origin/master` | #147 edited it; once #147 merged the file was free (orchestrator request on review). Its outer `seams` rule no longer closes the database; `RoomTestDb` is outermost, so the database closes after the seams are restored and the activity is gone. Its `FarmStore` writes on `room.io`. |
| Evidence counted as in ASV-263 (failed tests plus closed-database traces in the JUnit XML) | Same method, so the numbers compare. |

## Close-out

Full `./gradlew testDebugUnitTest --rerun --continue` on the fix (base `17c0657`), JDK 21, Apple silicon; failures and closed-database traces (`connection pool has been closed`, `Database is closed`, `attempt to re-open an already-closed`, `UncaughtExceptionsBeforeTest`) counted from `app/build/test-results/testDebugUnitTest/*.xml` after each run.

| Run | Tests | Failed | Closed-database traces | Time |
|---|---|---|---|---|
| 1 | 1668 | 0 | 0 | 2m 37s |
| 2 | 1668 | 0 | 0 | 2m 47s |
| 3 | 1668 | 0 | 0 | 2m 26s |

- Touched classes alone (`ItemStatusTest`, `QuestsListScreenTest`, `QuestsScreenshotTest`, `CommunityCenterScreenTest`, `ShellScreenshotTest`, `CraftingListScreenTest`): 53 tests, 0 failed, 0 traces.
- No test added or removed; only the database's construction and teardown changed.
- Validate command: `BUILD SUCCESSFUL in 3m 18s`; `Reference data ok.`; `missing 0`; `guidedata check ok: 79 files match MANIFEST.json`; `v4 id map and seed databases up to date`.
- Logs: `app/build/asv266/` in the implementer's worktree (not committed).
- After merging `origin/master` (#147 merged): `ShellActivityTest` moved onto the rule; shell tests re-run: `testDebugUnitTest --tests 'com.pickledgames.stardewvalleyguide.ui.shell.*'`, 37 tests (`ShellActivityTest` 17, same as on master; `ShellScreenshotTest` 10; `ShellHubsTest` 10), 0 failed, 0 closed-database traces.
