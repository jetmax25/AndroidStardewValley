# ASV-262: Keep the unit-test JVM's JIT away from the Compose method that crashes JDK 21.0.2 on Apple silicon

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | build | — |

**Parity row:** none (build infrastructure; found while building ASV-206)
**iOS reference (at `034ccf35`):** none

**Files:** `app/build.gradle` (unit-test configuration only), this ticket, one row in `docs/sprints/sprint-4/README.md`.

## Problem

On the local Oracle JDK 21.0.2 for aarch64, once the unit-test suite is large enough, the C2 JIT compiler either crashes the test JVM (`Internal Error (assembler_aarch64.hpp:264) guarantee(chk == -1 || chk == 0) failed: Field too big for insn`, exit value 134) or miscompiles `androidx.compose.runtime.Recomposer$runRecomposeAndApplyChanges$2`, which shows up as "flaky" `VillagerDetailScreenTest`, `VillagerRelationshipCardTest` and `VillagersGridScreenshotTest` failures. Excluding that one method from JIT made the suite green. CI runs Temurin 21 on x86 and has not hit it.

## Scope

- In `app/build.gradle`, add `-XX:CompileCommand=quiet` and `-XX:CompileCommand=exclude,androidx.compose.runtime.Recomposer$runRecomposeAndApplyChanges$2::*` to the `jvmArgs` of every `Test` task (`testDebugUnitTest` and `performanceTest`), with a comment naming the JDK bug and how to remove the workaround later.

## Out of scope

- Changing the JDK used locally or in CI, the Gradle daemon's JVM args, or any test.
- Fixing the tests named above: they are correct; the JVM was wrong.

## Acceptance criteria

- [x] The failure is reproduced without the workaround (origin/master, or origin/master plus an extra test class) so the fix is shown to matter.
- [x] The exclude is applied to the unit-test JVMs (`testDebugUnitTest` and `performanceTest`) via `jvmArgs` in `app/build.gradle`, with a comment naming the JDK bug and how to remove it.
- [x] The full validate command passes locally without any `JAVA_TOOL_OPTIONS`, twice in a row.
- [ ] CI green (checked on the pull request).
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Put the flags in `tasks.withType(Test).configureEach`, not only on `testDebugUnitTest` and `performanceTest` by name | One block covers both named tasks (and `testReleaseUnitTest`, which runs the same Compose code); the existing Robolectric settings use the same pattern. |
| Name the bug as "same assert as JDK-8319700, exact upstream bug not confirmed" | JDK-8319700 is the C2 aarch64 "Field too big for insn" fix in later 21.0.x updates, but its report uses ZGC and this run uses G1; claiming it outright would be unverified. |
| Reproduce with ASV-206's two test classes added (not committed) | origin/master alone passed one run; the suite size matters, and ASV-206's branch is where the failure was first seen. |
| Do not touch `VillagerDetailScreenTest`; record its remaining failure as a follow-up | With the exclude, the JVM crash was gone (0 of 6 runs, against 2 of 6 without), but `gaveAsGiftToday_isDisabledForKent_inYearOne` still failed once in 6 runs at line 272. That looks like a timing race in the test (farm context vs first composition), not JIT; fixing a test is outside this ticket's Files line. |
| Edit the sprint README (one row) | The orchestrator's dispatch put the README row in this ticket's Files line. |

## Close-out

All runs on Oracle JDK 21.0.2+13-LTS-58 (bsd-aarch64), `JAVA_TOOL_OPTIONS` unset (`env -u JAVA_TOOL_OPTIONS`), `--rerun-tasks`. Logs in `app/build/asv262/` of the implementer's worktree.

**Reproduction, without the workaround**

| Tree | Runs of `testDebugUnitTest` | Result |
|---|---|---|
| origin/master `9bf0c9c` | 1 | 1 pass |
| origin/master + ASV-206's `FishFilters`/`FishingModel` and their two test classes (1112 tests, not committed) | 6 | 3 failed: run 3 `VillagerDetailScreenTest > gaveAsGiftToday_isDisabledForKent_inYearOne FAILED`; run 4 `Internal Error (assembler_aarch64.hpp:264) … Field too big for insn`, `finished with non-zero exit value 134`; run 5 both (Villager failure, then the JVM crash at 909 tests) |

**With the workaround** (same tree plus ASV-206 classes): 6 runs, 5 `BUILD SUCCESSFUL`, 1 failure (`VillagerDetailScreenTest.kt:272`, run 1); no JVM crash and no `hs_err_pid*.log` in any run.

**Validate command** (`.claude/sprint-config.json`, branch tree only, `--rerun-tasks` added so tests really ran twice), twice in a row:

```
validate1 exit=0
BUILD SUCCESSFUL in 3m 29s
missing 0
guidedata check ok: 79 files match MANIFEST.json
v4 id map and seed databases up to date
validate2 exit=0
BUILD SUCCESSFUL in 3m 14s
missing 0
guidedata check ok: 79 files match MANIFEST.json
v4 id map and seed databases up to date
```

**Left:** CI result (on the pull request); the remaining `gaveAsGiftToday_isDisabledForKent_inYearOne` flake (follow-up).
