# Sprint 3 lanes

At most **2** Sprint 3 implementers at once (PROCESS "Parallelism", from the Sprint 2 plan PR #49: 5 across orchestrators, Sprint 2's share 3). A ticket starts only when every `Depends on` ticket, Sprint 2 ones included, is merged. Two tickets that edit the same file never run at once. At dispatch the orchestrator checks the shared claims list (`file-claims.md`, PROCESS "Parallelism") and appends a line per file; it deletes them when the PR merges.

## Lanes

| Lane | Order | Files it owns | Why ordered |
|---|---|---|---|
| D (data and logic) | ASV-160 → ASV-161 → ASV-162; ASV-164 after 160; ASV-163 after 160, 161, 165; ASV-175 after 161, 164, 165 | `villagers/**` (each ticket its own files: `VillagerTables.kt` and `farm/FarmWeekday.kt` 160; `FriendshipRules.kt`, `FriendshipProgress.kt` 161; `HeartEventProgress.kt`, `HeartEventsModel.kt` 162; `schedule/**` 163; list models 164; `FriendshipListModel.kt`, `FriendshipEditorModel.kt`, `VillagerRelationshipModel.kt` 175); `farm/FarmDate.kt` and one line of `farm/DailyDomainRegistrations.kt` (161); `farm/ProgressScope.kt` (161, then 162) | 161 and 162 both edit `ProgressScope.kt`, and 162 builds on 161's store |
| C (components) | ASV-165 → ASV-166 → ASV-177 | `ui/design/ListDisplayOptions.kt` (165); `ui/design/StardewTileGrid.kt`, `StardewHeartMeter.kt`, `StardewHeartsStepper.kt`, `StardewRow.kt` (166); `ui/design/StardewFilterSheet.kt` (177); `docs/design-system/ANDROID.md` (all three); `ComponentCatalog.kt`, `ComponentScreenshotTest.kt` (166, 177) | shared catalog and `ANDROID.md`, in the fixed cross-sprint order below |
| N (navigation and screens) | ASV-167 → ASV-168 → ASV-169 → ASV-170 → ASV-172 → ASV-173 → ASV-174 → ASV-176; ASV-171 once Sprint 2 ASV-131 is merged, slotted next in line | `ui/shell/StardewShell.kt`, `ShellHubs.kt`, `ShellEnvironment.kt` and shell tests (167 only; the `shell_*` goldens are Sprint 2 ASV-143's and stay unchanged); `ui/search/SearchRouting.kt` (173, one line, after S2-143); `ui/villagers/VillagersNavGraph.kt` (every N ticket); `ui/villagers/<Screen>.kt` (each its own) | every screen ticket edits `VillagersNavGraph.kt` |

A screen ticket also waits for its lane D / C and Sprint 2 dependencies (README table).

## Dispatch order (2 slots)

Sprint 2 depends on ASV-161, 162, 163 and 166, so those go first once their Sprint 2 dependencies are merged.

| Step | Slot 1 | Slot 2 |
|---|---|---|
| 1 | ASV-160 (after S2-120) | ASV-165 (after S2-127, S2-128) |
| 2 | ASV-161 (after S2-121) | ASV-166 |
| 3 | ASV-162 | ASV-163 |
| 4 | ASV-164 | ASV-177 |
| 5 | ASV-175 | ASV-167 (after S2-131, in shell claim order) |
| 6 | lane N, one at a time: 168, 169, 170, 172, 173, 174, 176, 171 | — |

Whichever slot frees first takes the next ready ticket, as long as no two running tickets share a file. If a Sprint 2 dependency is late, the slot takes the next ready ticket instead.

## Files both sprints edit, in a fixed order

Copied from the Sprint 2 plan (`docs/sprints/sprint-2/LANES.md`, "Files both sprints edit"); the two tables must match.

| File | Order |
|---|---|
| `docs/design-system/ANDROID.md` | S2-127 → S2-128 → S3-165 → S3-166 → S3-177 |
| `app/src/debug/.../ui/design/catalog/ComponentCatalog.kt`, `app/src/testDebug/.../catalog/ComponentScreenshotTest.kt` | S2-127 → S2-128 → S3-166 → S3-177 |
| `ui/design/StardewRow.kt` | S2-127 → S3-166 |
| `ui/design/StardewHub.kt` (only if S2-143 needs a hub slot) | S2-143 claims it at dispatch; S3 does not plan to edit it |
| `ui/shell/StardewShell.kt`, shell tests and `shell_*` goldens | S2-131 first (S3-167 moves the Villagers graph out of `StardewShell.kt` and keeps the `item/{id}` and `villager/{name}` routes ASV-131 adds). After it, S3-167, S2-136 and S2-143 run one at a time in claim order. |
| `farm/FarmStore.kt` | S2-121 → any S3 ticket that edits it (S3-161 plans none) |
| `farm/ProgressScope.kt` | S3 only (161, 162) |
| `farm/FarmContext.kt` | neither sprint |
| `ui/search/SearchRouting.kt` | S2-143 → S3-173 (one line: `heartEvent` → `event/{id}`) |
| `ShellActivityTest.kt` (with Sprint 4) | S3-174 and S4 ASV-200 in claim order; the second rebases and keeps the first's cases (mirrors `docs/sprints/sprint-4/LANES.md`) |
| `ui/search/SearchRoutingTest.kt` and `ui/search/SearchRouting.kt` (with Sprint 4) | S3-173 and S4 ASV-200 in claim order (whoever claims first goes first; S4 ASV-240 edits the test after ASV-200); the second rebases and keeps the first's routes (mirrors `docs/sprints/sprint-4/LANES.md` "Files both sprints edit") |

Also not edited by Sprint 3: `guidedata/GuideData.kt`, `Rows.kt`, `ItemGraph.kt` (S2-120; S3 types rows through `typedTable`), `farm/DailyReset.kt`, `DayAdvance.kt` (S2-121; S3-161 adds one line to `DailyDomainRegistrations.kt` only), `dagger/AppModule.kt` (S2-131's `GuideData` binding), the bug-lane files (`repositories/FarmRepository.kt`, `fragments/EditFarmsFragment.kt`, `farm/LegacyChecklistAdapter.kt`, `dagger/RepositoryModule.kt`), `app/build.gradle`, `AndroidManifest.xml`, the Room database class.
