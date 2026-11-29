# Sprint 1: Foundation

Sets up everything later parity sprints build on. Status lives in each ticket file; this README is updated only by the orchestrator at sprint close. See `docs/parity/DECISIONS.md` and `docs/parity/PROCESS.md`.

| Ticket | Title | Layer | Depends on |
|--------|-------|-------|------------|
| ASV-001 | Add CI and pin the build toolchain | infra | — |
| ASV-002 | Remove dead code and stop signing release builds with the debug key | infra | ASV-001 |
| ASV-003 | Add Jetpack Compose and port the iOS design system | ui | ASV-002 |
| ASV-004 | Bring the iOS guide data tables into the app with a loader | data | — |
| ASV-005 | Replace the wiki sprites with the iOS sprite sets | data | — |
| ASV-006 | Model farms and tracker progress like iOS and migrate saved checklists | logic | ASV-003, ASV-004 |
| ASV-007 | Build the five-tab Compose shell behind a debug switch | ui | ASV-003, ASV-005, ASV-006 |

## Lanes

| Lane | Order | Why ordered |
|---|---|---|
| A (build files) | ASV-001 → ASV-002 → ASV-003 | all edit `app/build.gradle` |
| B (data) | ASV-004 | assets, `tools/sync_ios_content.py`, new package; its check runs as a JVM test, not via the Python checkers |
| C (art) | ASV-005 | drawables, sprite tools and the only edits to `tools/check_reference_data.py` / `scripts/check_item_images.py` |
| Join | ASV-006 (after 003, 004) → ASV-007 (after 005, 006) | 006 edits build files and the database; 007 needs all |

Start: ASV-001, ASV-004, ASV-005 in parallel (3 sessions).

## Exit demo

Debug build on the emulator: old app works as before with existing farms' checks intact; "Try the new app" opens the 5-tab shell with the current farm shown.
