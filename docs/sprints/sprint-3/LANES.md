# Sprint 3 lanes

At most **2** Sprint 3 implementers at once (Sprint 2 runs up to 3 beside us). A ticket starts only when every `Depends on` is merged. Two tickets that edit the same file never run at once.

## Lanes

| Lane | Order | Files it owns | Why ordered |
|---|---|---|---|
| D (data and logic) | ASV-160 → ASV-161 → ASV-162; ASV-163 and ASV-164 any time after ASV-160 | `guidedata/Rows.kt`, `guidedata/GuideData.kt` (160 only); `farm/ProgressScope.kt` (161, then 162); `farm/FarmDate.kt` (161); `villagers/**` (each ticket its own files) | 161 and 162 both edit `ProgressScope.kt` and 162 builds on 161's store; 163/164 only add new files under `villagers/` |
| C (components) | ASV-165 → ASV-166 | `ui/design/**` new files, `debug/java/com/pickledgames/stardewvalleyguide/ui/design/catalog/ComponentCatalog.kt` (the debug catalog), `docs/design-system/ANDROID.md` | both edit the catalog and `ANDROID.md` |
| N (navigation and screens) | ASV-167 → ASV-168 → ASV-169 → ASV-170 → ASV-172 → ASV-173 → ASV-174 → ASV-175; ASV-171 when Sprint 2's item detail is merged, slotted next in line | `ui/shell/StardewShell.kt`, `ui/shell/ShellHubs.kt` (167 only); `ui/villagers/VillagersNavGraph.kt` (every N ticket); `ui/villagers/<Screen>.kt` (each its own) | every screen ticket edits `VillagersNavGraph.kt` |

A screen ticket in lane N also waits for its lane D / C dependencies (README table).

## Suggested dispatch order (2 slots)

| Step | Slot 1 | Slot 2 |
|---|---|---|
| 1 | ASV-160 | ASV-165 |
| 2 | ASV-161 | ASV-166 |
| 3 | ASV-164 | ASV-167 |
| 4 | ASV-163 | ASV-168 |
| 5 | ASV-162 | ASV-169 |
| 6 | — | ASV-170, then 172, 173, 174, 175, 171 one by one |

Whichever slot frees first takes the next ready ticket from either lane, as long as no two running tickets share a file.

## Hotspots shared with Sprint 2

| File | Sprint 3 ticket | Rule |
|---|---|---|
| `ui/shell/StardewShell.kt`, `ui/shell/ShellHubs.kt` | ASV-167 only | Before dispatch, `gh pr list` for open Sprint 2 PRs touching `ui/shell/`; start after they merge. |
| `farm/ProgressScope.kt` | ASV-161, ASV-162 | Same check against Sprint 2 data-bug PRs (ASV-101+). |
| `app/build.gradle`, `AndroidManifest.xml`, the Room database class | none planned | Sprint 3 adds no dependency, activity or table. A ticket that finds it needs one stops and the orchestrator orders it behind Sprint 2. |
| `ui/design/**` shared components | ASV-165, ASV-166 | Before dispatch, check Sprint 2 for an equivalent (list display options, filter sheet, tile grid); reuse, and shrink the ticket. |
