# Sprint 6b lanes

Machines (460–464), Animals (465–468), Buildings and Perfection (469–473), save import (474–480) and the switcher on S6 screens (481). A ticket starts only when every `Depends on` is merged (sprint-6a ones too); two tickets that edit one file never run at once. Up to **5** implementers at once across sprints 6a and 6b. **Every rule in [sprint 6a's LANES](../sprint-6a/LANES.md) "Rules every sprint-6 ticket follows" binds each ticket here** (one owner per file, locks with failing two-thread tests and fresh reads, one source per farm id, exact Linux goldens, every-tab routes, header-only loading, A19, cite by content, iOS bytes for persisted JSON).

## Tickets

| Ticket | Title (short) | Layer | Depends on | Lane |
|---|---|---|---|---|
| ASV-460 | Machine, animal, pet, animal-building tables | logic | — | M |
| ASV-461 | Machines owned; Machine list and page models | logic | 460 | M |
| ASV-462 | Chain calculator model | logic | 460, S6a-417, S6a-422 | M |
| ASV-463 | Machines root, list, page | ui | 461, S6a-400 | M |
| ASV-464 | Chain calculator | ui | 462, 463 | M |
| ASV-465 | Animal roster and chores (daily) | logic | 460 | A |
| ASV-466 | My animals, editor, animal page models | logic | 465, S6a-417, S6a-422 | A |
| ASV-467 | Animals root (chores), My animals | ui | 466, S6a-400 | A |
| ASV-468 | Animal page, animal editor | ui | 467, 471 | A |
| ASV-469 | Buildings tables and progress | logic | — | B |
| ASV-470 | Buildings list model, page facts, upgrade planner | logic | 469 | B |
| ASV-471 | Buildings list, upgrade page | ui | 470, S6a-400 | B |
| ASV-472 | Upgrade planner | ui | 471 | B |
| ASV-473 | Perfection Obelisks and Golden Clock | ui | 469, 471, S6a-413, S6a-414 | B |
| ASV-474 | Save header reader | logic | — | I |
| ASV-475 | Save snapshot collector | logic | 474 | I |
| ASV-476 | Import diff, farmhand diff | logic | 475 | I |
| ASV-477 | Mapping onto Android ids; current state | logic | 476 | I |
| ASV-478 | Apply in one transaction; the record | logic | 477, S6a-401, S6a-405 | I |
| ASV-479 | Import from Save screens | ui | 478, S6a-400 | I |
| ASV-480 | Co-op farmhand import | ui | 479, S6a-405 | I |
| ASV-481 | Switcher on Crops, Machines, Animals, Buildings | ui | S6a-407, S6a-424, 464, 468, 472 | C6 |

## Dependency graph

```
S6a-416 ─► S6a-417 ─┬─► 462 ─► 464 ◄─ 463 ◄─ 461 ◄─ 460        (M)
S6a-422 ────────────┤                       460 ─► 462
                    └─► 466 ─► 467 ─► 468 ◄─ 471                 (A: 460 ─► 465 ─► 466)
469 ─► 470 ─► 471 ─► 472 ; 469 + 471 + S6a-413 + S6a-414 ─► 473 (B)
474 ─► 475 ─► 476 ─► 477 ─► 478 (+S6a-401, S6a-405) ─► 479 ─► 480 (I)
S6a-407 + S6a-424 + 464 + 468 + 472 ─► 481
```

**Critical path:** the save-import lane, 474 → 475 → 476 → 477 → 478 → 479 → 480 (seven in a row; 474 has no dependency, so it starts on day one). **Start set** (with sprint 6a's start set taking its slots first): 474, 469, 460; then 475, 470, 461, 465 as slots free. 473 and 481 go last.

## Lanes (no two lanes edit one file)

| Lane | Order | Files it owns |
|---|---|---|
| M machines | 460 → 461 → 463 → 464; 460 → 462 → 464 | new `machines/**` (460 `MachineRows.kt` with the machine rows; 461 `MachinesProgress.kt`, `MachineListModel.kt`, `MachineDetailModel.kt`, `ArtisanText.kt`; 462 `ChainCalculatorModel.kt`), new `animals/AnimalRows.kt` (460: animals, pets, animal buildings), `ui/machines/**` (`MachinesRoutes.kt` 463 then 464), `machines_*`, `machine_*`, `chain_calculator_*` goldens |
| A animals | 465 → 466 → 467 → 468 | new `animals/**` except `AnimalRows.kt` (465 `AnimalsDomains.kt`, `RosterEntry.kt`, `AnimalRosterStore.kt`, `AnimalsBook.kt`, `AnimalChoresModel.kt`, one case in `test/…/farm/DailyDomainRegistrationsTest.kt`; 466 `AnimalRosterModel.kt`, `AnimalEditorModel.kt`, `AnimalDetailModel.kt`, `AnimalsText.kt`), `farm/DailyDomainRegistrations.kt` (465: `animalChores`), `ui/animals/**` (`AnimalsRoutes.kt` 467 then 468), `animals_*`, `animal_*` goldens |
| B buildings | 469 → 470 → 471 → 472; 473 | new `buildings/**` (469 `BuildingsTables.kt`, `BuildingsProgress.kt`; 470 `BuildingsCatalog.kt`, `UpgradePlanner.kt`, `BuildingsText.kt`, `BuildingsListModel.kt`, `UpgradePageModel.kt`, `UpgradePlannerModel.kt`), `ui/buildings/**` (`BuildingsRoutes.kt` 471 then 472), `buildings_*`, `upgrade_*` goldens; 473: `perfection/PerfectionTrackers.kt`, `perfection/PerfectionCalculator.kt` (after S6a-414), `ui/perfection/PerfectionScreen.kt`, `ui/perfection/PerfectionRoutes.kt` (after S6a-413), their tests (`PerfectionTrackersTest`, `PerfectionCalculatorTest`, `PerfectionScreenTest`) and the `perfection_*` goldens that change |
| I save import | 474 → 475 → 476 → 477 → 478 → 479 → 480 | new `saveimport/**` (474 `SaveXmlReader.kt`, `SaveHeader.kt`, `SaveFolderReader.kt`; 475 `SaveSnapshot.kt`, `SaveProgressValues.kt`, `SaveProgressCollector.kt`, `SaveFolderReader.kt` (adds the snapshot read, after 474); 476 `FarmImportDiff.kt`, `FarmhandImport.kt`; 477 `SaveImportMapping.kt`; 478 `SaveImportApplier.kt`, `SaveImportRecord.kt`), `farm/FarmStore.kt` (478 only: `applyImport`, every write of an apply in one `TrackerProgressDao.inTransaction`, which exists; the feature progress files are not edited: the apply writes their rows directly in their persisted formats), `ui/saveimport/**` (`SaveImportRoutes.kt` 479 then 480), `app/src/test/resources/saves/**` (474), `save_import_*` goldens |
| C6 co-op on S6 screens | 481 | the five S6 route files' bar lines: `ui/crops/CropsRoutes.kt`, `ui/machines/MachinesRoutes.kt`, `ui/animals/AnimalsRoutes.kt`, `ui/buildings/BuildingsRoutes.kt` and the root screens they draw (after every ticket above that edits them), `ui/shell/CoopScreens.kt` (only if a table row is missing) |

## Single-writer hotspots

| File | Edited by | Edit |
|---|---|---|
| `ui/shell/StardewShell.kt`, `ShellHubs.kt`, `ui/search/SearchRouting.kt`, `ui/checklists/ChecklistsNavGraph.kt` | **none** | S6a ASV-400 bound every row, search kind and route; 6b screens edit only their own route files. |
| `ui/farm/FarmNavGraph.kt` | **none** | Registers each feature's every-tab routes by calling its route file (S6a ASV-400). |
| `farm/DailyDomainRegistrations.kt` | ASV-465 only | `animalChores` (iOS `AppShellCoordinator.swift:148-149`); `animals` and `animalRoster` are not daily |
| `farm/FarmStore.kt` | ASV-478 only (after S6a-405) | `applyImport`: the import's single transaction (`TrackerProgressDao.inTransaction` already exists; the DAO is not edited) |
| `perfection/PerfectionTrackers.kt` | ASV-473 only | the real `isBuilt` |
| `perfection/PerfectionCalculator.kt`, `ui/perfection/PerfectionRoutes.kt` | ASV-473 only (after S6a-414, S6a-413) | |
| `skills/SkillsProgress.kt`, `secretnotes/SecretNotesProgress.kt`, `monsters/EradicationProgress.kt` | **none** | S6a-422's `setToggle` serves 462 and 466; the import writes rows directly (ASV-478) |
| `farm/ProgressScope.kt` | **none** | `machines`, `animals`, `animalRoster`, `animalChores`, `building`, `buildingPlan`, `saveImport` are shared and `toolUpgrade`, `renovation` per-player already (`ProgressScope.kt` table); constants live in the feature files |
| `guidedata/GuideData.kt`, `guidedata/Rows.kt` | **none** | typed with `typedTable` in the feature packages |
| `AndroidManifest.xml`, `StardewDatabase.kt`, `app/build.gradle` | **none** | the folder picker is an `ActivityResultContract`; SAX is in the platform |
| `ComponentCatalog.kt`, `ANDROID.md` | **none** | 6b's composables are feature-local |

## Persisted names (identical to iOS; never change)

| `tracker_progress.domain` | Entity id | Slot / format | Scope | iOS source | Ticket |
|---|---|---|---|---|---|
| `machines` | the machine's item id (`(BC)12`); an id holding `UNSOURCED` is never written | completed = owned | shared | `MachinesProgress.swift:10-36` | 461 |
| `animalRoster` | `index` | text = JSON array of entry UUIDs, in the order added | shared | `AnimalRoster.swift:65-173` | 465 |
| `animalRoster` | entry UUID | text = sorted-key JSON `{count, id, kind ("animal"/"pet"), name?, typeId}` | shared | same | 465 |
| `animalChores` | `<uuid>.pet`, `<uuid>.feed`, `<uuid>.collect.<itemId>` | completed; **cleared by Next day** | shared | `AnimalRoster.swift:48-61` | 465 |
| `animals` | `keptInside` | text `on` | shared | `AnimalRoster.swift:27-45` | 465 |
| `animals` | `lastCollected.<uuid>.<itemId>` | text = the day's `absoluteDay` | shared | same | 465 |
| `building` | `Buildings.json` id (`coop`, `earthObelisk`, `goldClock`) | completed (a later tier shows earlier ones built without writing them) | shared | `BuildingsProgress.swift:11, 84-120` | 469 |
| `toolUpgrade` | tool id (`pickaxe`) | int = highest level reached (1 copper … 4 iridium); absent = basic | per-player | `BuildingsProgress.swift:18, 123-144` | 469 |
| `renovation` | `Renovations.json` id | completed | per-player | `BuildingsProgress.swift:23, 147-155` | 469 |
| `buildingPlan` | `building:<id>`, `toolUpgrade:<ToolUpgrades.json id>`, `renovation:<id>` | text `on` / absent | shared | `BuildingsProgress.swift:30, 41-69, 158-166` | 469 |
| `saveImport` | the record's ids (`SaveImportRecord.swift:11-21`: the multiplayer id and the import time, ISO-8601) | text | shared | `SaveImportRecord.swift:11-21` | 478 |

An import also writes, with set writes only (never a toggle): the farm context (date, type, route, remixed, player count), `ccStandard`, `museum`, `fish`, `eventIds`, `spouse`, `friendshipHearts`, `friendshipDating`, `craftingLearned`, `crafting`, `shipped`, `secretNote`, `mastery`, `eradication` (kills only, never `claimed.*`), and `coopPlayer` rows for farmhands (ASV-480), each under its sprint-4/5/6a persisted format.

Saved list ids (written into the id record by S6a ASV-400): `artisan.machines`, `animals.chores`, `animals.roster`, `buildings`.
