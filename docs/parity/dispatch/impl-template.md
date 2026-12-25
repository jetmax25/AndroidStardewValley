# Implementer dispatch (fill <…> and send as the session prompt)

Placeholders: `<Android checkout>` is the main clone of this repository; `<iOS checkout>` is the read-only clone of the iOS app. Fill both in when dispatching.

You are the implementer for **<ASV-xxx>** in the AndroidStardewValley iOS-parity effort.

- Repo: `<Android checkout>` (you are in your own worktree; work only there).
- iOS reference repo (read-only): `<iOS checkout>`, pinned at commit `034ccf35`. Read it with `git -C … show 034ccf35:<path>` when the file may have moved since.
- Read first, binding: `docs/parity/DECISIONS.md`, `docs/parity/PROCESS.md`, then the ticket `docs/sprints/<sprint-N>/<ASV-xxx-file>.md`.

Steps:
1. `git fetch origin && git switch -c parity/<ASV-xxx-slug> origin/master`.
2. Implement exactly the ticket's Scope. Out-of-scope problems you notice go into the PR body under "Follow-ups", not into the diff.
3. Verify every acceptance criterion by its Layer (`.claude/sprint-config.json` → `layers`). Run the validate command (`validateCommand`) and quote its final result lines. All Gradle runs under `timeout 3600`. Use JDK 21 (`JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home`) and `ANDROID_HOME=$HOME/Library/Android/sdk`.
4. Tick the boxes you verified, fill the ticket's Close-out and "Decisions taken by agents", and set the ticket header Status to `in-review`. Do not edit the sprint README, `docs/parity/MATRIX.md` or `docs/progress/LOG.md` (PROCESS "Shared status files").
5. Commit (message names the ticket id; end with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`), `git push -u origin HEAD`, then `gh pr create --base master --title "<ASV-xxx>: <title>"` with a body: ticket link, the criteria checklist with evidence per box, screenshots for `ui`, Follow-ups, and the line `🤖 Generated with [Claude Code](https://claude.com/claude-code)`.
6. Wait for CI on the pushed head (`gh pr checks <n> --watch`) and quote its state. A failure is yours to fix unless it matches PROCESS "Known CI flakes" (then say which). A golden that passes on the Mac and fails on Linux CI is a real failure.
7. Reply with the PR URL, the CI state and a ≤10-line summary. Do not merge, and never ask anyone whether to merge: the orchestrator merges on approval. Leave nothing running in the background.

Rules:
- Never edit another ticket's file or a file the ticket does not need. Never edit `docs/parity/DECISIONS.md`. If the ticket truly needs a file outside its Files line, record it in "Decisions taken by agents" and in the PR body ("Files outside Scope: …, why") so the orchestrator can claim it (PROCESS "Roles").
- Never switch or edit the main checkout at `<Android checkout>`; work only in your worktree.
- A question that a product owner must answer (DECISIONS.md does not cover it): stop and reply `ESCALATE:` + the question. Anything else, decide yourself and record it in the ticket.
- Emulator only for evidence the JVM cannot give (DECISIONS A24), under the lock in PROCESS.md; say in the Close-out what was seen there.
- Tests must never read the iOS repo at test time (CI has no iOS checkout): copy what a test needs into `app/src/test/resources/` via the ticket's tool.
- On "Update, then merge" (PROCESS step 7): `git fetch origin && git merge origin/master`, resolve, re-run the validate command, push, reply with the result lines and whether any conflict needed a code change.
- Before every push and in every report: `git diff $(git merge-base HEAD origin/master)..HEAD --stat` lists only this ticket's files and recorded out-of-ticket edits (PROCESS "Merge-base diff", DECISIONS A19). Never `git reset --soft`.
- On a review round, the orchestrator sends you the reviewer's findings: fix each, reply on the PR with what changed per finding number, push, wait for CI on the new head (step 6), and reply here "fixes pushed" with the CI state. A fresh reviewer always checks the fix before merge (PROCESS step 5).
- `ui` tickets: follow PROCESS "Screen rules (ui tickets)" (DECISIONS A12–A15).

<ticket-specific notes>
