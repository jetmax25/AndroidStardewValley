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
| Lint baseline generated with `./gradlew updateLintBaseline` on AGP 9.5.1 (the version CI uses). It records 24 errors and 1989 warnings. `AndroidGradlePluginVersion` and `GradleDependency` are disabled in `lint {}` (review round 1). | Scope: capture today's issues so only new errors fail. The two disabled checks are network-dependent "newer version available" reminders (upgrades are out of scope), and one of them sat on a root-level file whose baseline entry was written with an absolute worktree path and so could never match elsewhere. |
| CI uses `actions/checkout@v7`, `actions/setup-java@v6` (temurin 21), `gradle/actions/setup-gradle@v6` (Gradle cache), `actions/upload-artifact@v7` (current majors per `gh api .../releases/latest`, 2026-11-29); token is `contents: read`; superseded runs are cancelled only for `pull_request` events (group keyed by ref); each push run has its own concurrency group keyed by `github.sha`, so no `master` push run is ever cancelled or left pending behind another. Reports and test results are uploaded on every run. | Review round 1: v4 majors were deprecated (Node 20); least-privilege token; merged commits must each get CI. Reports make a red run diagnosable. |
| Removed the orphaned `app/.idea/` (2019 IDE project for the deleted `app/` wrapper). | Review round 1 note; it belonged with the stray wrapper this ticket deletes. |
| Lint probe used `PackageManager.PackageInfoFlags.of(0)` (API 33 > minSdk 29, `NewApi`, severity Error). A first probe with an un-shown `Toast` was only a warning in lint 9.5.1 and did not fail, as expected for `abortOnError` (errors only). | Needed an error-severity issue to prove the gate. |

## Close-out

- Validate (JDK 21, `ANDROID_HOME` set): `./gradlew assembleDebug testDebugUnitTest lintDebug` → `Lint found no new issues (and 24 errors and 1989 warnings filtered by baseline lint-baseline.xml)`, `BUILD SUCCESSFUL in 11s`; `tools/check_reference_data.py` → `Reference data ok. 830 image names checked, 0 use the placeholder.`; `scripts/check_item_images.py` → `checked 1466 image references / placeholders 0 / missing 0`.
- Bytecode: `javap -v` on `MainActivity.class` (kotlinc) and `StardewApp_MembersInjector.class` (javac) both report `major version: 61` (Java 17).
- Lint gate probe (added then deleted `LintProbe.kt` calling an API-33 method): `lintDebug` → `LintProbe.kt:8: Error: Call requires API level 33 (current min is 29) [NewApi]`, `Lint found errors in the project; aborting build.`, `BUILD FAILED`. After deleting the file, lint is clean again.
- Removed: `app/gradlew`, `app/gradlew.bat`, `app/gradle/` (wrapper jar + properties), `app/local.properties`, `app/.idea/`.
- First CI runs (round 0) printed `Lint found 1 warning (and 24 errors and 1991 warnings filtered by baseline ...)`. Cause: the baseline's `AndroidGradlePluginVersion` entry for the root `gradle/wrapper/gradle-wrapper.properties` was recorded with an absolute path into the implementer's worktree (`$HOME/.../gradle/wrapper/...`), so it matched nowhere else (not CI, not the main checkout). The earlier note blaming a machine-dependent message was wrong. Fixed by disabling `AndroidGradlePluginVersion` and `GradleDependency` and regenerating the baseline; `grep -nE '\$HOME|/Users/|worktrees' app/lint-baseline.xml` finds nothing.
- **Regenerating the baseline:** `updateLintBaseline` writes paths relative to `app/` for module files but **absolute** paths for files outside `app/` (root `build.gradle`, `settings.gradle`, `gradle.properties`, `gradle/…`). After any regeneration, run the grep above; any hit must be removed (or its check disabled), otherwise that entry never matches on CI, and an Error-severity one would turn every PR red.
- CI: see the PR #36 checks for the run on the final head (result lines quoted in the PR thread).
