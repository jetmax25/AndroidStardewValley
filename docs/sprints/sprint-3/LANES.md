# Sprint 3 lanes

At most **2** Sprint 3 implementers at once (PROCESS "Parallelism": 5 across orchestrators; Sprint 2's share is 3). A ticket starts only when every `Depends on` ticket, Sprint 2 ones included, is merged. Two tickets that edit the same file never run at once.

## Lanes

| Lane | Order | Files it owns | Why ordered |
|---|---|---|---|
| D (data and logic) | ASV-160 → ASV-161 → ASV-162; ASV-164 after 160; ASV-163 after 160, 161, 165; ASV-175 after 161, 165 | `villagers/**` (each ticket its own files: `VillagerTables.kt` 160; `FriendshipRules.kt`, `FriendshipProgress.kt` 161; `HeartEventProgress.kt`, `HeartEventsModel.kt` 162; `schedule/**` 163; list models 164; `FriendshipListModel.kt`, `FriendshipEditorModel.kt` 175); `farm/FarmDate.kt` (161); `farm/ProgressScope.kt` (161, then 162) | 161 and 162 both edit `ProgressScope.kt`, and 162 builds on 161's store |
| C (components) | ASV-165 → ASV-166 → ASV-177 | `ui/design/ListDisplayOptions.kt` (165); `ui/design/StardewTileGrid.kt`, `StardewHeartMeter.kt`, `StardewHeartsStepper.kt`, `StardewRow.kt` (166); `ui/design/StardewFilterSheet.kt` (177); `app/src/debug/…/ui/design/catalog/ComponentCatalog.kt` and `docs/design-system/ANDROID.md` (all three) | all three edit the catalog and `ANDROID.md` |
| N (navigation and screens) | ASV-167 → ASV-168 → ASV-169 → ASV-170 → ASV-172 → ASV-173 → ASV-174 → ASV-176; ASV-171 once Sprint 2 ASV-131 is merged, slotted next in line | `ui/shell/StardewShell.kt`, `ShellHubs.kt`, `ShellEnvironment.kt` (167 only); `ui/villagers/VillagersNavGraph.kt` (every N ticket); `ui/villagers/<Screen>.kt` (each its own) | every screen ticket edits `VillagersNavGraph.kt` |

A screen ticket also waits for its lane D / C and Sprint 2 dependencies (README table).

## Dispatch order (2 slots)

Sprint 2 depends on ASV-161, 162, 163 and 166, so lane D and ASV-166 go first.

| Step | Slot 1 | Slot 2 |
|---|---|---|
| 1 | ASV-160 (when S2 ASV-120 is merged) | ASV-165 |
| 2 | ASV-161 | ASV-166 (when S2 ASV-127 is merged) |
| 3 | ASV-162 | ASV-163 |
| 4 | ASV-164 | ASV-177 |
| 5 | ASV-175 | ASV-167 (when no Sprint 2 shell PR is open) |
| 6 | lane N, one at a time: 168, 169, 170, 172, 173, 174, 176, 171 | — |

Whichever slot frees first takes the next ready ticket, as long as no two running tickets share a file. If a Sprint 2 dependency is late, the slot takes the next ready ticket instead.

## Hotspots shared with Sprint 2 (its plan: PR #49, `docs/sprints/sprint-2/LANES.md` "Shared with S3")

| File | Sprint 3 ticket | Rule |
|---|---|---|
| `ui/shell/StardewShell.kt`, `ShellEnvironment.kt` | ASV-167 only | Sprint 2 edits them in ASV-131, 136, 143. Never two shell PRs open at once: start ASV-167 only when `gh pr list` shows no open Sprint 2 shell PR. |
| `ui/shell/ShellHubs.kt` | ASV-167 only | Sprint 2 never edits it. |
| `farm/ProgressScope.kt` | ASV-161, ASV-162 | Sprint 2 adds no constants there. |
| `farm/FarmContext.kt`, `farm/DailyReset.kt`, `farm/DayAdvance.kt` | none | Sprint 2 ASV-121's; ASV-161 only calls `DailyDomains.register`. |
| `guidedata/GuideData.kt`, `guidedata/Rows.kt`, `guidedata/ItemGraph.kt` | none | Sprint 2 ASV-120's; Sprint 3 types its rows in its own files through `typedTable`. |
| `ui/design/StardewRow.kt` | ASV-166 | Sprint 2 ASV-127 edits it first (ASV-166 depends on it). |
| `repositories/FarmRepository.kt`, `fragments/EditFarmsFragment.kt`, `farm/LegacyChecklistAdapter.kt`, `dagger/RepositoryModule.kt` | none | Sprint 2 bug lane ASV-101…104. |
| `app/build.gradle`, `AndroidManifest.xml`, the Room database class | none | Sprint 3 adds no dependency, activity or table. A ticket that finds it needs one stops and the orchestrator orders it behind Sprint 2. |
