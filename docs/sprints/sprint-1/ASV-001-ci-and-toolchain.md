# ASV-001: Add CI and pin the build toolchain

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | infra | — |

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

- [ ] `./gradlew assembleDebug testDebugUnitTest lintDebug` passes locally on JDK 21 (quote result lines).
- [ ] The workflow run on this PR is green (`gh pr checks`).
- [ ] `app/gradlew` and `app/gradle/` no longer exist.
- [ ] Adding an obvious new lint error (tried and reverted) fails `lintDebug` — noted in Close-out.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out
