# ASV-263: Close the unit tests' in-memory database only after its collectors stop

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | infra | — (ASV-179 merged: the art-cache leak) |

**Parity row:** none (test infrastructure)
**iOS reference (at `034ccf35`):** none

**Files:** new `app/src/test/java/com/pickledgames/stardewvalleyguide/testing/RoomTestDb.kt`; the teardown of the S2/S4 unit tests listed in Scope; this ticket; one row in `docs/sprints/sprint-4/README.md`.

## Problem

Several unit tests build a Room in-memory `StardewDatabase` and close it in `@After` while something still reads it: a Compose screen's collectors (the Compose rule disposes the screen only after `@After`), or a model's `stateIn` / `shareIn` scope, or a `FarmStore` write still running on `Dispatchers.IO`. The query then fails after the test is over and the failure lands on a later test: "connection pool has been closed", "Database is closed" (from `TrackerProgressDao.observeDomain`) or `kotlinx.coroutines.test.UncaughtExceptionsBeforeTest`. Seen: `FishingScreenTest.tickingPufferfish_storesItsFishRow`, `FeedbackComposerTest` failing from a leaked `CraftingDetailModelTest` flow, and `ChecklistsNavGraphTest` on CI. Sprint 3 fixed its own villager tests by hand (`VillagerDetailScreenTest`, ASV-169 / ASV-178).

## Scope

- Add one shared JUnit rule, `testing/RoomTestDb.kt`, that owns the in-memory database and a single Room thread (`setQueryExecutor` / `setTransactionExecutor`), hands out model scopes (`scope()`) and a dispatcher for `FarmStore` writes (`io`), and tears down in order: (1) it is the outermost rule, so the Compose rule has disposed the screen first; (2) cancel its scopes; (3) drain Room's thread, idling the main looper between passes, until nothing new was handed to it (at most 50 passes); (4) close the database and stop the thread in `finally`.
- Use it in the S2/S4 tests that have live collectors over the database:
  - Compose: `ui/checklists/ChecklistsNavGraphTest`, `PartBChecklistsRoutesTest`, `communitycenter/CommunityCenterScreenshotTest`, `cooking/CookingScreenTest`, `CookingScreenshotTest`, `CookingDetailScreenTest`, `fishing/FishDetailScreenTest`, `FishingScreenTest`, `FishingScreenshotTest`, `museum/MuseumScreenTest`, `ui/crafting/CraftingListScreenTest` (both of its databases), `CraftingScreenshotTest`, `ui/itemdetail/ItemDetailScreenTest`, `ItemDetailScreenshotTest`, `ui/today/TodaySectionsScreenshotTest`.
  - Models with a scope: `quests/QuestDetailModelTest`, `QuestsListModelTest`, `crafting/CraftingListModelTest`, `CraftingDetailModelTest`, `MaterialsPickerModelTest`, `extras/FishPondModelsTest`, `BooksModelsTest`, `RaccoonModelsTest`, `secretnotes/SecretNotesModelsTest` (its `SecretNotesTestBed`) and `SecretNoteDetailModelTest` (same bed).

## Out of scope

- `ui/villagers/**` and `villagers/**` (Sprint 3 fixed them).
- Test files that open PRs edit at the time of writing (listed in the PR as follow-ups): `ui/checklists/communitycenter/CommunityCenterScreenTest` (#136), `ui/checklists/museum/MuseumScreenshotTest` and `MuseumDetailScreenTest` (#122), `ui/quests/QuestsListScreenTest` and `QuestsScreenshotTest` (#135, not on master yet).
- Tests whose database has no live collector (DAO, store, catalog and one-shot model tests that read with `first()`), the Rx `FarmRepository*Test`s, and `FarmTodayDataSourceTest`, which closes the database on purpose mid-test.
- Production code.

## Acceptance criteria

- [x] `RoomTestDb` owns the executor and tears down in the order above; no touched test calls `db.close()` itself.
- [x] Every test listed in Scope uses it; model scopes come from `room.scope()`; Compose tests' `FarmStore`s that wrote on `Dispatchers.IO` write on `room.io`.
- [x] The full `testDebugUnitTest` run 3 times on master and 3 times with the fix; failures counted in Close-out.
- [x] CI green (PR #137, `build` pass 8m4s).
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| A JUnit rule (`ExternalResource`) at `order = Int.MIN_VALUE`, not a hand-written `@After` per test as in `VillagerDetailScreenTest` | The Compose rule disposes the screen only after `@After`; an outermost rule tears down after it, so no test needs the `composed` flag or a `setContent` wrapper. One file owns the order for every test. |
| No art-cache wait in the shared teardown | ASV-179 (merged) balanced `StardewArtCache`'s pending count, and the rule runs after the Compose rule is gone, so it cannot wait on Compose. |
| Compose tests' `FarmStore`s that wrote on `Dispatchers.IO` now write on `room.io` (Room's test thread); tests that already passed `Dispatchers.Unconfined` keep it | A write launched by a tap could still be running on `Dispatchers.IO` when the database closed; on Room's thread the drain waits for it. |
| Main looper idled between drain passes | A Room result posted to the main thread may hand Room more work; the loop runs until a pass hands it nothing (cap 50, as in ASV-178). |
| A task handed to Room after teardown is dropped, not thrown | Throwing `RejectedExecutionException` from a leaked collector would land on a later test, the failure this ticket removes. |
| Tests with no live collector (DAO/store/catalog tests, one-shot model tests reading with `first()`, Rx `FarmRepository*Test`s, `FarmTodayDataSourceTest`) left as they are | Nothing reads their database after the test body; `FarmTodayDataSourceTest` closes it mid-test on purpose. |
| Skipped files open PRs edit, re-checked after rebasing on `4a97ead` | Dispatch rule. #126 and #133 merged during the work, so their Cooking and Crafting screen tests were added; #136 started editing `CommunityCenterScreenTest`, so it was taken back out. |
| Evidence counts both failed tests and closed-database traces in the JUnit XML (`connection pool has been closed`, `Database is closed`, `attempt to re-open an already-closed`, `UncaughtExceptionsBeforeTest`) | Locally the carry-over rarely fails a test (1 failure in 3 master runs), but the leaked query's stack trace shows up in the XML even when no assertion fails. |

## Close-out

Full `./gradlew testDebugUnitTest --rerun --continue`, JDK 21.0.2, Apple silicon; failures and closed-database traces counted from `app/build/test-results/testDebugUnitTest/*.xml` after each run.

| Run set | Base | Runs | Failed tests per run | Closed-database traces per run |
|---|---|---|---|---|
| master | `9198353` | 3 | 0, 0, 1 (`CookingScreenTest.sortPriceHighToLow_putsTheHighestPriceFirst`, expected Fish Taco, was Fried Egg) | not counted |
| master | `4a97ead` | 3 | 0, 0, 0 | 4 (all in `CraftingDetailModelTest`), 0, 0 |
| fix | `9198353` | 6 | 0 in every run | 0 in every run (last 3 counted) |
| fix | `4a97ead` | 3 | 0, 0, 0 (1514 tests) | 0, 0, 0 |

- Touched classes alone: `testDebugUnitTest --tests` for the 25 files: 270 tests, 0 failed, 0 traces.
- Validate command: `BUILD SUCCESSFUL in 3m 3s`; `Reference data ok.`; `guidedata check ok: 79 files match MANIFEST.json`; `missing 0`; `v4 id map and seed databases up to date`.
- Locally the carry-over rarely fails a test, so the before/after evidence is mostly the leaked-query traces (4 → 0) plus the CI failures named in Problem; the master `CookingScreenTest` failure is a sort assertion, not a closed-database error, and did not recur with the fix.
- Logs: `app/build/asv263/` in the implementer's worktree (not committed).

