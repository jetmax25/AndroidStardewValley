# iOS parity: pipeline

How every parity ticket moves from spec to `master`. Agreed 2026-11-29 (see `DECISIONS.md`).

## Roles

| Role | Where it runs | Does | Never does |
|---|---|---|---|
| Orchestrator | The planning Claude session Mike talks to | Writes sprint tickets, dispatches implementers and reviewers, keeps the file-claims list, **updates and merges every approved PR** (step 6), cleans up, escalates | Writes feature code; reviews its own dispatch |
| Implementer | A background subagent in its own git worktree (`isolation: worktree`), one per ticket | Implements exactly the ticket's Scope, verifies every acceptance criterion, opens a PR | Merges; edits a file outside the ticket's Scope/Files without recording it (below); changes another ticket |
| Reviewer | A fresh background `principal-reviewer` subagent (Opus), one per review round, in its own worktree | Verifies the PR against the ticket and the tree, runs the validate command, posts a verdict | Sees the implementer's reasoning; fixes code itself; pushes or merges (its agent type cannot write to branches); asks anyone whether to merge |

**Edits outside the ticket (sprint 2).** An implementer that must touch a file not in its ticket's Files line (a shared test helper, a golden another screen owns, a doc line) records it in the ticket's "Decisions taken by agents" table and in the PR body ("Files outside Scope: …, why"). The orchestrator then adds that file to the shared claims list ("Parallelism") before the next dispatch, so the other sprint's tickets wait on it. An unrecorded out-of-scope edit is a blocking review finding.

Implementers and reviewers are subagents, not sidebar sessions: the app does not let an orchestrator start sessions from an automated turn, so sessions would stall the pipeline until Mike typed something (changed from Q2 option A on 2026-11-29).

## Flow per ticket

1. **Spec.** Ticket file `docs/sprints/sprint-N/ASV-xxx-slug.md` (template: `docs/sprints/TEMPLATE.md`). Sprints may be planned while an earlier one is still running: a ticket cites code on `master` at planning time, and a ticket that builds on another sprint's unmerged work names that ticket in `Depends on` (written `S3-16x`) instead of citing its code.
2. **Dispatch.** Orchestrator starts an implementer subagent with `docs/parity/dispatch/impl-template.md` filled in. Branch `parity/ASV-xxx-slug` from `origin/master`.
3. **Implement + PR.** Implementer runs the validate command, pushes, opens a PR titled `ASV-xxx: <ticket title>` whose body has the ticket link, the acceptance-criteria checklist with evidence, and screenshots for `ui` tickets.
4. **Review.** Orchestrator starts a fresh reviewer subagent with `docs/parity/dispatch/review-template.md`. The reviewer posts one PR comment starting `VERDICT: APPROVE` or `VERDICT: REQUEST CHANGES` with numbered blocking findings. (GitHub forbids self-approval on one account, so the verdict is a comment.) **Since #257 (sprint 6b)** the reviewer returns its verdict to the orchestrator instead of posting it as a PR comment; the orchestrator logs each verdict in its ledger and the PR body (recorded at the sprint-6b close).
   **Blocking bar** (same as `review-template.md`): a finding blocks only if it is a correctness bug, data loss or a wrong persisted format, a player-visible regression on old screens (D11), a ticked box without evidence, a breach of DECISIONS.md, an edit outside the ticket's Files line that is not recorded in Decisions and the PR body, or documentation wrong enough to cause a bug. Everything else is non-blocking.
   **Delta review:** when code changes after an APPROVE (a fix, or an update that needed a non-trivial conflict resolution), or after a REQUEST CHANGES (step 5), the fresh reviewer runs in delta mode (`review-template.md`) and reviews only `git diff <reviewed-head> <new-head>`.
5. **Fix loop.** On REQUEST CHANGES the orchestrator sends the findings to the implementer subagent; it pushes fixes; a **new** reviewer subagent reviews again. That re-review is a delta review of `git diff <reviewed-head> <new-head>` (`review-template.md`, delta mode) and it **always** runs before merge, however small or prescribed the fix (sprint 4, DECISIONS A16): the orchestrator never checks a fix itself and merges. After 3 request-changes rounds the orchestrator decides on its own, never Mike: a jury of 3 fresh subagents rules on each remaining blocking finding — "fix now" (one more fix round) or "follow-up ticket" (merge, and file the follow-up). Merge decisions are never escalated (Mike, 2026-11-29). A "follow-up ticket" ruling merges through step 7.

**Merges are automatic (Mike, 2026-11-29).** No agent ever stops to ask whether to merge. An APPROVE verdict is the merge decision.

6. **Merge on approve (orchestrator).** The reviewer agent type cannot write to branches, so it never merges (sprint 2: every PR was merged by the orchestrator). As soon as a reviewer replies `VERDICT: APPROVE`, the orchestrator runs step 7 for that PR at once, with its update-then-merge script: bring the branch up to date if `master` moved, wait for CI (`gh pr checks <n> --watch`), re-run once only when the failure matches a **known flake** below (any other failure is a real failure), re-check `git merge-base --is-ancestor origin/master origin/<branch>` after `git fetch`, then `gh pr merge <n> --squash --delete-branch` and confirm `MERGED`.
7. **Update, then merge.** Updates and merges run for **one PR at a time** (a merge queue of one) **per orchestrator**; two orchestrators may merge at the same time only when their PRs claim no common file (see "Parallelism"), and each re-checks `merge-base --is-ancestor` immediately before merging. When `master` has moved, the orchestrator brings the branch up to date: for a clean or doc-only drift it runs `gh pr update-branch <n>` itself; otherwise it asks the implementer subagent to merge `origin/master` into the branch, re-run the *current* validate command, and push. CI must be green (once ASV-001 lands). If that update needed a non-trivial conflict resolution or any code change, a fresh reviewer reviews only the delta since the approved head (doc-only changes need no re-review).
   If the implementer subagent can no longer be reached, a new implementer subagent takes over the branch with the ticket, PR thread and findings as its brief.
   **Merge:** immediately before merging, check `git merge-base --is-ancestor origin/master origin/<branch>` (after `git fetch`); if false, `master` moved — update again. Then the orchestrator runs `gh pr merge <n> --squash --delete-branch`, confirms with `gh pr view <n> --json state` = `MERGED`, removes the worktree (`git worktree remove`) and deletes the local branch.

**Known CI flakes (re-run once, sprint 4).** A failed CI run is re-run once, and only once, when its log matches one of these; any other failure is real and goes back to the implementer. Each entry is a test bug with a backlog row, not an accepted state: remove it when its fix merges.

Sprint-6a close (2026-12-04, checked on `master` `4a8b4969`); sprint-6b close (2026-12-10, checked on `master` `4a4f3a81`); sprint-7b close (2026-12-22, checked on `master` `65691643`). A new entry is a row of signature in the log, cause, and backlog row.

| Test (signature in the log) | Evidence | Cause (as far as known) | Backlog |
|---|---|---|---|
| `CommunityCenterScreenTest` (no signature captured) | #227 body: one of three timing failures in a local full-suite run, passed on rerun; no CI failure in sprint 6a. 20 runs under load: none failed (ASV-530; 10 busy processes on 10 cores, load average up to 38) | Unknown; ASV-530 made `theHubsCommunityCenterRow_opensIt` wait for each node it asserts. Capture the signature at the next failure | 15.19 (was 13.8.1, closed by ASV-530) |
| `AchievementsScreenTest.theListAndAPageAboveIt_shareTheGroupsOneHolder` (`kotlinx.coroutines.test.UncaughtExceptionsBeforeTest at TestScope.kt:238`) | CI run 48594350282 (attempt 1) on #309; passed on rerun | "Database is closed" from Perfection's `NextBestStepFeed` (`perfection/NextBestStep.kt:207`), collected in a scope that outlives the test's `RoomTestDb` | 15.20 |
| `CoopPlayersTest.testAddingTheViewedPlayerHereIsReadAtOnce` (`org.junit.ComparisonFailure at CoopPlayersTest.kt:100`, the coroutine's frame) | CI run 49675722434 (attempt 1) on #373 | The shell's `viewedPlayer()` flow may not be collecting the roster yet when `addPlayer` publishes, so `viewed.value` still reads the host | 16.4.1 |
| `ShowOnMapWiringTest.theItemFocusIsReadOncePerFarmId` (`ComparisonFailure at ShowOnMapWiringTest.kt:219`) | Local full-suite runs under load only (ASV-560 close-out; 5/5 alone); no CI failure | As far as known, its fixed 1.5 s real-time `pause()` | 16.4.2 |
| `ShellActivityTest.aShellRecreatedOnAFarmlessDatabase_makesTheFirstFarm_andDrawsItsLineInItsFirstFrame` (`java.lang.AssertionError at ShellActivityTest.kt:597`) | CI run 51208456258 (attempt 1); passed on rerun | Start-up waits at most 1 s of real time (`FIRST_FARM_TIMEOUT_MS`, debug `ShellActivity.kt`) for the first farm | 16.4.3 |

Fixed by the sprint-7b close-out (part 1) and not listed: `FloorBrowserAndTreasureScreenTest.aRestoredFloorBrowserKeepsItsOpenFloorsAndScrollAndDoesNotScrollToTheFocusAgain` (`AssertionError at FloorBrowserAndTreasureScreenTest.kt:357`; `master` run 49355372565 and run 49675722434 on #373), which asserted the scroll before the restored page's rows arrived and now waits for them. Fixed in sprint 7a and off the rerun list: `FarmsListModelTest` (waits for the current row, not only the row count), `EquipmentScreenTest` (null-safe `state()`, a wait for the list and the row around each scroll), `FishPondsScreenTest` (null-safe `label()` and `capacityValue()`, a wait for the My ponds label), `MachinesScreenTest` (a wait for "Open Keg" after Back), and the search timing tests (`SearchPerformanceTest` holds thread CPU time to iOS's budgets, with a wall-time backstop), all by ASV-530 (#296). Fixed in sprint 7a (was not on the list): `AnimalsScreenTest.addAnimalComesFirstThenTheMessageThenTheSections` (`AssertionError at AnimalsScreenTest.kt:252`, the hen's row read before its write showed; CI run 48700703564 on #335), fixed by the sprint-7a close-out (part 1), which waits for both added rows; and `FarmRepositoryRefreshTest` (`ConcurrentModificationException at FarmRepositoryRefreshTest.kt:954` / `:969`, inlined `.map { }` over the live farm cache while the test's main scheduler applied a refresh on an io thread; CI runs 48648915784 on #324 and 48673114345 on #325), fixed by ASV-550 (#330). Fixed in sprint 6b (was not on the list): `SaveImportApplierTest.testAnApplyFiresNoCheckOffHooks` (`AssertionError at SaveImportApplierTest.kt:81`, a `lastImportedAt` second boundary; `master` run 48478884890 on ASV-485's merge `42d69736`), fixed by ASV-480 (#289). Fixed in sprint 6a and off the rerun list: `SkillsScreenTest` (null-safe reads and a `waitForTag` after Back, ASV-413, #245), `MasteryListScreenTest` (ASV-446, #218), `NotesScreenTest.testToDosAndNotesArePerFarm` and `VillagersFarmLineTest` (ASV-454, #250; CI runs 47319855474, 47318834324, 47328450068 and `master` 47334699356 show the old failures), `CoopChromeTest`'s 45-minute hang (ASV-453, #247). Also still on the orchestrator's rerun pattern, outside this list: the Robolectric download (`MavenArtifactFetcher`).

**Merge-base diff (sprint 5, DECISIONS A19).** Before every push, in the PR report, and in every review round, run `git diff $(git merge-base HEAD origin/master)..HEAD --stat` and confirm it lists only the ticket's files and its recorded out-of-ticket edits. Update a branch only by merging `origin/master` (or `gh pr update-branch`); never `git reset --soft` or rebuild a commit over an old base. Reviewers diff against the merge-base, never only against the previous head, and a path the ticket does not own is a blocking finding (#192 had silently reverted #181).

**Before reporting, check CI.** An implementer or fixer reports "done" or "fixes pushed" only after `gh pr checks <n>` shows the run for its head commit finished; it quotes the state (pass, or fail with the failing test and whether it is a known flake). A golden that passes on the Mac and fails on Linux CI is a real failure (sprint 4, #116: scaled sprites must draw with `FilterQuality.None` or an exact size so both render the same pixels).

## Screen rules (ui tickets)

Every `ui` dispatch carries this checklist (sprint 4 reviews; DECISIONS A12–A15):

- Writes go through `launchEdit` (`ui/design/StardewEdits.kt`); a detail page goes back after its tick only where iOS does, through `rememberToggleThenGoBack` (A12); a button that only goes back (Cancel, Done) goes through `rememberGoBackOnce` (A12, ASV-543).
- Screen-held UI state (search text, a kind, session filters) is `rememberSaveable`; loads are keyed on the farm id (A13); Back from a page keeps the list's state.
- One source per screen group, held by a nested-graph holder `ViewModel`, with the holder itself remembered (A14). A source with a lock gets a test that fails without the lock.
- Tests that open a database use `RoomTestDb` (A15; its exceptions apply); a UI test waits on what the screen shows, not on the database.
- Route tests assert `ShellNavigator.currentRoute()`; a route registered only on the Checklists tab is never pushed from a screen that can be shown on another tab (backlog 9.1.1).
- Goldens render the same on the Mac and on Linux CI (no smoothed scaling of sprites).

## Shared status files

- Each ticket's own file (its boxes, Close-out, header `Status` up to `in-review`) is the only status an implementer writes.
- Implementers never edit the sprint README, `docs/parity/MATRIX.md` or `docs/progress/LOG.md`: parallel PRs would conflict there.
- The orchestrator updates those three, and sets each merged ticket's header Status to `done`, in one sprint-close PR (reviewed like any other) when the sprint's last ticket merges. MATRIX rows are ticked only there.

## Sprint exit

- Before a sprint's first merge the orchestrator tags `master` as `asv-sprint-N-start`.
- After the last merge the orchestrator runs the sprint README's exit demo, commits its evidence under `docs/sprints/sprint-N/demo/`, and includes it in the sprint-close PR. A failing demo becomes a fix ticket in the same sprint.

## Parallelism

- At most **5** implementers at once across all orchestrators (each orchestrator states its share; sprint 2: 3, sprint 3: 2).
- Sprints overlap: a ticket starts as soon as its own `Depends on` tickets are merged, even if an earlier sprint has not closed. Cross-sprint dependencies are written `S3-16x` and coordinated between orchestrators.
- **File claims (both orchestrators).** One claims list, `/Users/michaelisasi/Library/Application Support/Claude/side-session-notes/local_b2b00134-4954-4b03-939a-a5aa8f2c2758/file-claims.md`, one line per claim: `<ticket> | <sprint> | <file path> | <UTC time>`. At **dispatch** (before the implementer starts, not at PR open) the orchestrator reads the list; if any file in the ticket's Files line is claimed by another ticket of another sprint, the ticket waits; otherwise it appends a line per file. It deletes its lines when the ticket's PR merges (or is abandoned). The single-writer hotspots and every file in a sprint's "Files both sprints edit" table are always claimed this way. Within one sprint the lanes already order shared files.
- A ticket starts only when every ticket in its `Depends on` is merged.
- Two tickets that edit the same file never run at once even if unordered (each sprint README lists its lanes). `app/build.gradle`, `gradle/libs.versions.toml`, `AndroidManifest.xml` and the Room database class are single-writer hotspots.
- One emulator at a time: take the lock `mkdir ~/.asv-emulator.lock && echo $$ > ~/.asv-emulator.lock/pid` (fail = wait); `rm -r` it when done. A lock whose pid is not running (`kill -0` fails) or older than 2 hours is stale and may be removed.

## Validate command

`ANDROID_HOME=$HOME/Library/Android/sdk JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home timeout 1200 ./gradlew assembleDebug testDebugUnitTest verifyRoborazziDebug lintDebug performanceTest` plus `python3 tools/check_reference_data.py`, `python3 scripts/check_item_images.py`, `python3 tools/sync_ios_content.py --check` and `python3 tools/build_v4_id_map.py --check` (the v4 id map and the committed migration seed databases, ASV-006). CI (`.github/workflows/android.yml`) runs the same on every PR and on pushes to `master`; `verifyRoborazziDebug` makes the unit-test run compare every screenshot with its golden in `app/src/test/screenshots/`; `lintDebug` fails on any lint error not recorded in `app/lint-baseline.xml`; `performanceTest` runs the `*PerformanceTest` timing tests alone, in one JVM, after the other tests (they are left out of `testDebugUnitTest`, ASV-109). After regenerating the lint baseline, `grep -nE '\$HOME|/Users/|worktrees' app/lint-baseline.xml` must find nothing (no machine or worktree path may be committed in it). `ANDROID_HOME` is needed because worktrees do not get the git-ignored root `local.properties`.

## Escalation

Only to Mike, and only through the orchestrator, for: a product decision not covered by `DECISIONS.md` (after a 3-agent jury splits or is under 70 % sure), anything needing Mike's accounts/keys (Play Console, signing key, AdMob/Firebase console), or an action that is destructive or outward-facing beyond merging approved PRs. Everything else is decided by agents (a 3-agent jury when unclear) and recorded in the ticket's "Decisions taken by agents" table.
