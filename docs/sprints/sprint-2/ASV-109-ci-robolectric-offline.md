# ASV-109: Stop CI failing on Robolectric downloads

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | infra | — |

**Parity row:** none (CI reliability; BACKLOG 4.x)

## Scope

CI runs fail several times a day with `MavenArtifactFetcher` → `IOException` while Robolectric downloads its `android-all` jars at test time.

- Pre-fetch the `android-all-instrumented` jar(s) for the SDK level(s) the tests use as Gradle dependencies (a `robolectricRuntime` configuration resolved through the normal Gradle cache) and run Robolectric in offline mode (`robolectric.offline=true`, `robolectric.dependency.dir` pointing at the resolved jars) for `testDebugUnitTest` / `verifyRoborazziDebug`, locally and in CI.
- CI: make sure the Gradle cache (setup-gradle) covers the new configuration.
- Keep tests' `@Config(sdk=…)` as they are; if several SDK levels are used, fetch each.

- **Added by the orchestrator during implementation:** timing tests (`*PerformanceTest`) fail under load (`b took 134 ms` against a 100 ms limit while the full suite ran). Exclude them from `testDebugUnitTest`, run them alone in a separate `performanceTest` task (`maxParallelForks = 1`) as their own CI step after the unit tests, and add it to the validate command in `.claude/sprint-config.json` and `docs/parity/PROCESS.md`. The limits stay as they are.

## Out of scope

- Any test change beyond configuration; dependency upgrades.

## Acceptance criteria

- [x] With network disabled for the test JVM (e.g. `-Drobolectric.offline=true` and no download dir), `./gradlew testDebugUnitTest verifyRoborazziDebug` passes locally from a clean `~/.m2` Robolectric cache (show the command and result).
- [x] CI green on two consecutive runs; the CI log shows no `MavenArtifactFetcher` download.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Fetch only SDK 35 (`android-all-instrumented:15-robolectric-13954326-i7`) | Every Robolectric test has `@Config(sdk = [35])` (23 files; none without `@Config`). The version is the one Robolectric 4.16's `DefaultSdkProvider` names for 35. |
| Copy the jar into `app/build/robolectric-jars` with a `Sync` task, not point at the Gradle cache | Robolectric's offline resolver looks for `<artifactId>-<version>.jar` in one folder; the Gradle cache keeps each file in its own hash folder. |
| Set the properties on every `Test` task (`tasks.withType(Test)`) | `verifyRoborazziDebug` reuses the `testDebugUnitTest` JVM; release unit tests get the same offline behaviour. |
| Move `robolectric` 4.16 into the version catalog (same version) | The android-all version depends on it, so the two sit side by side with a comment that an upgrade must update both. |
| Add a CI step "Check Robolectric downloaded nothing" (fails if `~/.m2/repository/org/robolectric` exists or a test result mentions `MavenArtifactFetcher`) | Makes the "no download" criterion checked on every run instead of by reading logs. |
| Take the timing-test split into this ticket (orchestrator's scope addition) | Recorded as asked; same files (`app/build.gradle`, CI) plus the validate command in `.claude/sprint-config.json` and `docs/parity/PROCESS.md`. |
| Exclude `**/*PerformanceTest.class` from every `Test` task except `performanceTest` | Release unit tests would hit the same load problem; one rule covers both. |
| `performanceTest` reuses `testDebugUnitTest`'s classes, classpath and Java launcher, and `shouldRunAfter` the other test tasks | Same compiled tests and JDK; when both run in one Gradle call the timing tests start only after the suite is done. |
| `gradle.properties` unchanged | Nothing needed there: the properties are per test JVM, set in `app/build.gradle`. |

## Close-out

- `app/build.gradle`: `robolectricRuntime` configuration (non-transitive) holding the SDK 35 `android-all-instrumented` jar, `syncRobolectricJars` copies it to `app/build/robolectric-jars`, and every `Test` task depends on it and runs with `robolectric.offline=true` + `robolectric.dependency.dir=<that folder>`.
- `gradle/libs.versions.toml`: `robolectric` and `robolectricAndroidAll35` versions, `robolectric` and `robolectric-android-all-sdk35` libraries.
- `.github/workflows/android.yml`: comment that setup-gradle's `~/.gradle/caches` cache covers the new configuration; new "Check Robolectric downloaded nothing" step.
- Offline proof (local): moved `~/.m2/repository/org/robolectric` aside, then ran `./gradlew --init-script offline-proof.gradle testDebugUnitTest verifyRoborazziDebug --rerun`, where the init script points every test JVM at an unreachable repo (`robolectric.dependency.repo.url=http://127.0.0.1:9/`) and an empty `user.home`: `BUILD SUCCESSFUL`, 513 tests, 0 failures, 0 errors; the empty home stayed empty.
- Negative control: same init script but with `robolectric.offline=false` and `robolectric.dependency.dir` removed, on `FarmsAdapterTest`: `BUILD FAILED`, results show `MavenArtifactFetcher` and `ConnectException`. So without this change the test would have tried to download.
- Note: Robolectric 4.16 already treats `robolectric.dependency.dir` alone as local mode (`LegacyDependencyResolver`); `robolectric.offline=true` is set too, as the ticket asks.
- Timing tests: `./gradlew performanceTest` → `BUILD SUCCESSFUL`, `SearchPerformanceTest` 1 test, 0 failures; `testDebugUnitTest` now reports 512 tests (513 minus the timing test) and no `*PerformanceTest` result file.
- Validate command (now with `performanceTest`): `BUILD SUCCESSFUL in 1m 56s`, `missing 0`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`.
- CI (PR #77): Robolectric change green on runs 46345176251 and 46345785660 (empty commit); with the timing-test split, green on run 46346478000 attempts 1 and 2 (re-run). Every run: `> Task :app:syncRobolectricJars`, step "Check Robolectric downloaded nothing" printed `No Robolectric downloads.`, and `MavenArtifactFetcher` appears in the log only as that step's own script text; the later runs show `> Task :app:performanceTest` passing in its own step.
- Lint baseline not regenerated.
