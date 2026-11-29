# ASV-001: Add CI and pin the build toolchain

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | infra | — |

**Parity row:** `docs/parity/MATRIX.md` → CI + toolchain

## Scope

- Pin the Gradle Java toolchain to 21 (`kotlin { jvmToolchain(21) }` or `java.toolchain`), keep bytecode target 17. Correct any doc/commit-facing claim of JDK 25 in-repo (README/docs only).
- Remove the committed `app/local.properties` (machine-specific; add `local.properties` anywhere to `.gitignore`).
- Delete the stray second wrapper `app/gradlew`, `app/gradlew.bat` (if present) and `app/gradle/`.
- Add `.github/workflows/android.yml`: on `pull_request` and `push` to `master`, JDK 21 (temurin), Gradle cache, run `./gradlew assembleDebug testDebugUnitTest lintDebug`, `python3 tools/check_reference_data.py`, `python3 scripts/check_item_images.py`. `app/google-services.json` is committed, so no secrets are needed; if the build needs any secret, stop and escalate.
- Enable Android lint with a committed `app/lint-baseline.xml` capturing today's issues (`lint { baseline = file("lint-baseline.xml"); abortOnError true }`) so new issues fail.
- Update `validateCommand` in `.claude/sprint-config.json` and the line in `docs/parity/PROCESS.md` to include `lintDebug`.

## Out of scope

- Fixing existing lint issues; dependency upgrades; release signing (ASV-002).

## Acceptance criteria

- [x] `./gradlew assembleDebug testDebugUnitTest lintDebug` passes locally on JDK 21 (quote result lines).
- [x] The workflow run on this PR is green (`gh pr checks`).
- [x] `app/gradlew` and `app/gradle/` no longer exist.
- [x] Adding an obvious new lint error (tried and reverted) fails `lintDebug` — noted in Close-out.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Toolchain pinned with `kotlin { jvmToolchain(21) }` in `app/build.gradle`; `compileOptions` stays at Java 17. | AGP 9 built-in Kotlin exposes the `kotlin` extension; one line pins both javac and kotlinc. Verified compiled `.class` files are major version 61 (Java 17). |
| No README/doc edit for JDK 25. | `git grep` finds no JDK 25 claim in tracked docs outside `docs/parity/` (DECISIONS A5 is the correct note); the only claim is commit message `3f7841c`, which is history and is not rewritten. |
| `.gitignore`: `/local.properties` changed to `local.properties` (matches at any depth). | Scope says ignore it anywhere; the committed `app/local.properties` pointed at a Windows SDK path. |
| Lint baseline generated with `./gradlew updateLintBaseline` on AGP 9.5.1 (the version CI uses). It records 24 errors and 1992 warnings. | Scope: capture today's issues so only new errors fail. |
| CI uses `actions/checkout@v4`, `actions/setup-java@v4` (temurin 21), `gradle/actions/setup-gradle@v4` (Gradle cache), uploads `app/build/reports` + test results as an artifact on every run, and cancels superseded runs on the same ref. | Standard, maintained actions; reports make a red lint/test run diagnosable without re-running locally. |
| Lint probe used `PackageManager.PackageInfoFlags.of(0)` (API 33 > minSdk 29, `NewApi`, severity Error). A first probe with an un-shown `Toast` was only a warning in lint 9.5.1 and did not fail, as expected for `abortOnError` (errors only). | Needed an error-severity issue to prove the gate. |

## Close-out

- Validate (JDK 21, `ANDROID_HOME` set): `./gradlew assembleDebug testDebugUnitTest lintDebug` → `Lint found no new issues (and 24 errors and 1992 warnings filtered by baseline lint-baseline.xml)`, `BUILD SUCCESSFUL in 8s`; `tools/check_reference_data.py` → `Reference data ok. 830 image names checked, 0 use the placeholder.`; `scripts/check_item_images.py` → `checked 1466 image references / placeholders 0 / missing 0`.
- Bytecode: `javap -v` on `MainActivity.class` (kotlinc) and `StardewApp_MembersInjector.class` (javac) both report `major version: 61` (Java 17).
- Lint gate probe (added then deleted `LintProbe.kt` calling an API-33 method): `lintDebug` → `LintProbe.kt:8: Error: Call requires API level 33 (current min is 29) [NewApi]`, `Lint found errors in the project; aborting build.`, `BUILD FAILED`. After deleting the file, lint is clean again.
- Removed: `app/gradlew`, `app/gradlew.bat`, `app/gradle/` (wrapper jar + properties), `app/local.properties`.
- CI: PR #36, run `46287744281`, `gh pr checks 36` → `build pass 3m9s`. Log: `Lint found 1 warning (and 24 errors and 1991 warnings filtered by baseline lint-baseline.xml)`, `BUILD SUCCESSFUL in 2m 58s`, `Reference data ok. 830 image names checked, 0 use the placeholder.`, `missing 0`. The one unbaselined warning on Linux CI (locally 0) is a warning, so it does not fail the build; it is likely one of the network/version-dependent checks (`GradleDependency`/`AndroidGradlePluginVersion`) whose message differs between machines.
