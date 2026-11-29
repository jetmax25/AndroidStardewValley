# Sprint 1: Foundation

Sets up everything later parity sprints build on. Status lives in each ticket file; this README is updated only by the orchestrator at sprint close. See `docs/parity/DECISIONS.md` and `docs/parity/PROCESS.md`.

| Ticket | Title | Layer | Depends on | Status | PR |
|--------|-------|-------|------------|--------|----|
| ASV-001 | Add CI and pin the build toolchain | infra | — | done | #36 |
| ASV-002 | Remove dead code and stop signing release builds with the debug key | infra | ASV-001 | done | #40 |
| ASV-003 | Add Jetpack Compose and port the iOS design tokens | ui | ASV-002 | done | #41 |
| ASV-004 | Bring the iOS guide data tables into the app with a loader | data | — | done | #37 |
| ASV-005 | Replace the wiki sprites with the iOS sprite sets | data | — | done | #38 |
| ASV-008 | Map every saved checklist id to its iOS id | data | ASV-004 | done | #39 |
| ASV-009 | Port the iOS components and screen patterns to Compose | ui | ASV-003, ASV-005 | done | #42 |
| ASV-006 | Store farms and tracker progress like iOS and migrate saved checklists | logic | ASV-003, ASV-008 | done | #43 |
| ASV-007 | Build the five-tab Compose shell behind a debug switch | ui | ASV-005, ASV-006, ASV-009 | done | #45 |

## Lanes

| Lane | Order | Why ordered |
|---|---|---|
| A (build files) | ASV-001 → ASV-002 → ASV-003 → ASV-009 / ASV-006 | 001–003 and 006 edit `app/build.gradle`; 009 and 006 may run together (009 touches only `ui/design`, the catalog and `ANDROID.md`; 006 touches the database, repositories and build files) |
| B (data) | ASV-004 → ASV-008 | assets, sync tool, `guidedata` package; then the id map. Neither edits the Python checkers or `app/build.gradle` |
| C (art) | ASV-005 | drawables, sprite tools and the only edits to `tools/check_reference_data.py` / `scripts/check_item_images.py` |
| Join | ASV-009 after 003 and 005 (uses the exported art); ASV-007 after 005, 006, 009 | needs all |

Start: ASV-001, ASV-004, ASV-005 in parallel.

## Exit demo (run by the orchestrator, PROCESS "Sprint exit")

Scripted upgrade on the emulator, evidence in `docs/sprints/sprint-1/demo/`:
Both APKs are **debug** builds (`run-as` needs a debuggable app; same `applicationId` suffix `.debug`, so the second installs over the first).

1. Install the debug APK built from tag `asv-sprint-1-start` (master before ASV-001).
2. Push the seeded v4 database from `tools/build_v4_id_map.py --seed-db` (ASV-008: 2 farms; farm 1 holds every v4 id, comma ids fragmented) into the app's databases folder with `adb shell run-as`.
3. Launch once on the old APK; dump each farm's checked ids.
4. Install the sprint-end debug APK over it (no uninstall); launch; copy the database out with `adb exec-out run-as <pkg> cat databases/<db>` and query it with `sqlite3` on the Mac (the emulator image has no `sqlite3`).
5. Compare against the seeded set: every seeded id is present as a row (or in `legacy_unmapped` with a listed reason). Old Checklists screens show the same checks (screenshots). "Try the new app" opens the 5-tab shell showing the current farm (screenshot).
