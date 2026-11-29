# Implementer dispatch (fill <…> and send as the session prompt)

You are the implementer for **<ASV-xxx>** in the AndroidStardewValley iOS-parity effort.

- Repo: `/Users/michaelisasi/Documents/GitHub/AndroidStardewValley` (you are in your own worktree; work only there).
- iOS reference repo (read-only): `/Users/michaelisasi/Documents/GitHub/StardewValleyGuide`, pinned at commit `034ccf35`. Read it with `git -C … show 034ccf35:<path>` when the file may have moved since.
- Read first, binding: `docs/parity/DECISIONS.md`, `docs/parity/PROCESS.md`, then the ticket `docs/sprints/<sprint-N>/<ASV-xxx-file>.md`.

Steps:
1. `git fetch origin && git switch -c parity/<ASV-xxx-slug> origin/master`.
2. Implement exactly the ticket's Scope. Out-of-scope problems you notice go into the PR body under "Follow-ups", not into the diff.
3. Verify every acceptance criterion by its Layer (`.claude/sprint-config.json` → `layers`). Run the validate command (`validateCommand`) and quote its final result lines. All Gradle runs under `timeout 1200`. Use JDK 21 (`JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home`).
4. Tick the boxes you verified, fill the ticket's Close-out and "Decisions taken by agents", set Status to `in-review`, and update the ticket's row in the sprint README.
5. Commit (message names the ticket id; end with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`), `git push -u origin HEAD`, then `gh pr create --base master --title "<ASV-xxx>: <title>"` with a body: ticket link, the criteria checklist with evidence per box, screenshots for `ui`, Follow-ups, and the line `🤖 Generated with [Claude Code](https://claude.com/claude-code)`.
6. Reply with the PR URL and a ≤10-line summary. Do not merge. Leave nothing running in the background.

Rules:
- Never edit another ticket's file or a file the ticket does not need. Never edit `docs/parity/DECISIONS.md`.
- A question that a product owner must answer (DECISIONS.md does not cover it): stop and reply `ESCALATE:` + the question. Anything else, decide yourself and record it in the ticket.
- Emulator only if the ticket requires it, under the lock in PROCESS.md.
- On a review round, the orchestrator sends you the reviewer's findings: fix each, reply on the PR with what changed per finding number, push, and reply here "fixes pushed".

<ticket-specific notes>
