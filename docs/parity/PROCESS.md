# iOS parity: pipeline

How every parity ticket moves from spec to `master`. Agreed 2026-11-29 (see `DECISIONS.md`).

## Roles

| Role | Where it runs | Does | Never does |
|---|---|---|---|
| Orchestrator | The planning Claude session Mike talks to | Writes sprint tickets, dispatches implementers and reviewers, merges approved PRs, cleans up, escalates | Writes feature code; reviews its own dispatch |
| Implementer | A child Claude session in its own git worktree, one per ticket | Implements exactly the ticket's Scope, verifies every acceptance criterion, opens a PR | Merges; edits files outside Scope; changes another ticket |
| Reviewer | A separate, fresh Claude session (Opus, high effort), one per review round | Verifies the PR against the ticket and the tree (`principal-reviewer` stance), runs the validate command, posts a verdict | Sees the implementer's reasoning; fixes code itself |

## Flow per ticket

1. **Spec.** Ticket file `docs/sprints/sprint-N/ASV-xxx-slug.md` (template: `docs/sprints/TEMPLATE.md`). Tickets for a sprint are written when the previous sprint has merged, so they cite real code.
2. **Dispatch.** Orchestrator starts an implementer session with `docs/parity/dispatch/impl-template.md` filled in. Branch `parity/ASV-xxx-slug` from `origin/master`.
3. **Implement + PR.** Implementer runs the validate command, pushes, opens a PR titled `ASV-xxx: <ticket title>` whose body has the ticket link, the acceptance-criteria checklist with evidence, and screenshots for `ui` tickets.
4. **Review.** Orchestrator starts a fresh reviewer session with `docs/parity/dispatch/review-template.md`. The reviewer posts one PR comment starting `VERDICT: APPROVE` or `VERDICT: REQUEST CHANGES` with numbered blocking findings. (GitHub forbids self-approval on one account, so the verdict is a comment.)
5. **Fix loop.** On REQUEST CHANGES the orchestrator sends the findings to the implementer session; it pushes fixes; a **new** reviewer session reviews again. Max 3 request-changes rounds; a 4th escalates to Mike.
6. **Merge.** On APPROVE (and green CI once ASV-001 lands): `gh pr merge <n> --squash --delete-branch`, confirm with `gh pr view <n> --json state` = `MERGED`, remove the worktree, archive both sessions, tick the ticket `done` in the sprint README.

## Parallelism

- At most **3** implementer sessions at once.
- A ticket starts only when every ticket in its `Depends on` is merged.
- Two tickets that edit the same file never run at once even if unordered (each sprint README lists its lanes). `app/build.gradle`, `gradle/libs.versions.toml`, `AndroidManifest.xml` and the Room database class are single-writer hotspots.
- One emulator at a time: take the lock `mkdir ~/.asv-emulator.lock` (fail = wait), `rmdir` when done.

## Validate command

`JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home ./gradlew assembleDebug testDebugUnitTest` plus `python3 tools/check_reference_data.py` and `python3 scripts/check_item_images.py`. ASV-001 adds lint and CI; ASV-001 updates this line when it does.

## Escalation

Only to Mike, and only through the orchestrator, for: a product decision not covered by `DECISIONS.md`, a 4th review round, anything needing Mike's accounts/keys (Play Console, signing key, AdMob/Firebase console), or an action that is destructive or outward-facing beyond merging approved PRs. Everything else is decided by agents (a 3-agent jury when unclear) and recorded in the ticket's "Decisions taken by agents" table.
