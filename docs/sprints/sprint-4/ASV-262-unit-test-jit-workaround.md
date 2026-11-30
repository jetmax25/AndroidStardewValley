# ASV-262: Keep the unit-test JVM's JIT away from the Compose method that crashes JDK 21.0.2 on Apple silicon

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | infra | — |

**Parity row:** none (build infrastructure; found while building ASV-206)
**iOS reference (at `034ccf35`):** none

**Files:** `app/build.gradle` (unit-test configuration only), this ticket, one row in `docs/sprints/sprint-4/README.md`.

## Problem

On the local Oracle JDK 21.0.2 for aarch64, once the unit-test suite is large enough, a C1 compile (tier 3, OSR) of `androidx.compose.runtime.Recomposer$runRecomposeAndApplyChanges$2` crashes the test JVM (`Internal Error (assembler_aarch64.hpp:264) guarantee(chk == -1 || chk == 0) failed: Field too big for insn`, exit value 134). The assert text matches OpenJDK JDK-8319700, but that fix (a ZGC one) is already in 21.0.2 (backport afc506e) and this crash runs under G1; no upstream bug or fixed version is known. Excluding that one method from JIT stops the crash. CI runs Temurin 21 on x86 and has not hit it.

## Scope

- In `app/build.gradle`, add `-XX:CompileCommand=quiet` and `-XX:CompileCommand=exclude,androidx.compose.runtime.Recomposer$runRecomposeAndApplyChanges$2::*` to the `jvmArgs` of every `Test` task (`testDebugUnitTest` and `performanceTest`), with a comment naming the JDK bug and how to remove the workaround later.

## Out of scope

- Changing the JDK used locally or in CI, the Gradle daemon's JVM args, or any test.
- The `VillagerDetailScreenTest` flake (`gaveAsGiftToday_isDisabledForKent_inYearOne`): a test timing race, not this JVM crash; it is covered by S3 ticket ASV-178 (PR #115).

## Acceptance criteria

- [x] The failure is reproduced without the workaround (origin/master, or origin/master plus an extra test class) so the fix is shown to matter.
- [x] The exclude is applied to the unit-test JVMs (`testDebugUnitTest` and `performanceTest`) via `jvmArgs` in `app/build.gradle`, with a comment naming the JDK bug and how to remove it.
- [x] The full validate command passes locally without any `JAVA_TOOL_OPTIONS`, twice in a row.
- [x] CI green (PR #117, `build` pass 5m16s).
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Put the flags in `tasks.withType(Test).configureEach`, not only on `testDebugUnitTest` and `performanceTest` by name | One block covers both named tasks (and `testReleaseUnitTest`, which runs the same Compose code); the existing Robolectric settings use the same pattern. |
| Describe the crash as "assert text matches JDK-8319700; no upstream bug or fixed version known" | The crash is a C1 compile (tier 3, OSR). JDK-8319700 is a ZGC fix already in 21.0.2 (backport afc506e), and this run uses G1, so it is not that bug. The removal rule is therefore empirical: 6 or more large-suite runs on a different JDK. |
| Reproduce with ASV-206's two test classes added (not committed) | origin/master alone passed one run; the suite size matters, and ASV-206's branch is where the failure was first seen. |
| Do not touch `VillagerDetailScreenTest` | With the exclude, the JVM crash was gone (0 of 6 runs, against 2 of 6 without), but `gaveAsGiftToday_isDisabledForKent_inYearOne` still failed once in 6 runs at line 272 while the method was excluded, so that failure is not this JIT bug. It is a test timing race covered by S3 ticket ASV-178 (PR #115). |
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

**Left:** nothing in this ticket; the `gaveAsGiftToday_isDisabledForKent_inYearOne` flake belongs to ASV-178 (PR #115).
