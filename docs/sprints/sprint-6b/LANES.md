# Sprint 6b lanes

Machines (460–464), Animals (465–468), Buildings and Perfection (469–473), save import (474–480, 482–495, 498) and the switcher on S6 screens (481). A ticket starts only when every `Depends on` is merged (sprint-6a ones too); two tickets that edit one file never run at once. Up to **5** implementers at once across sprints 6a and 6b. **Every rule in [sprint 6a's LANES](../sprint-6a/LANES.md) "Rules every sprint-6 ticket follows" binds each ticket here** (one owner per file, locks with failing two-thread tests and fresh reads, one source per farm id, exact Linux goldens, every-tab routes, header-only loading, A19, cite by content, iOS bytes for persisted JSON).

## Tickets

| Ticket | Title (short) | Layer | Depends on | Lane |
|---|---|---|---|---|
| ASV-460 | Machine, animal, pet, animal-building tables | logic | S6a-416 | M |
| ASV-461 | Machines owned; Machine list and page models | logic | 460, S6a-416 | M |
| ASV-462 | Chain calculator model | logic | 460, S6a-417, S6a-422, 496, 497 | M |
| ASV-463 | Machines root, list, page | ui | 461, S6a-400 | M |
| ASV-464 | Chain calculator | ui | 462, 463, S6a-423 | M |
| ASV-465 | Animal roster and chores (daily) | logic | 460 | A |
| ASV-466 | My animals, editor, animal page models | logic | 465, S6a-417, S6a-422, 496, 497 | A |
| ASV-467 | Animals root (chores), My animals | ui | 466, S6a-400 | A |
| ASV-468 | Animal page, animal editor | ui | 467, 471 | A |
| ASV-469 | Buildings tables and progress | logic | — | B |
| ASV-470 | Buildings list model, page facts, upgrade planner | logic | 469, 496 | B |
| ASV-471 | Buildings list, upgrade page | ui | 470, S6a-400 | B |
| ASV-472 | Upgrade planner | ui | 471 | B |
| ASV-473 | Perfection Obelisks and Golden Clock | ui | 469, 471, S6a-413, S6a-414, 496 | B |
| ASV-474 | XML reader, header, folder reader, fixtures | logic | — | I |
| ASV-490 | Picked-items rule; header and reader fixture tests | logic | 474 | I |
| ASV-475 | Snapshot types and value rules | logic | 474 | I |
| ASV-488 | Host and world collector; items rule returns the snapshot | logic | 475, 490 | I |
| ASV-489 | Fixture snapshot tests | logic | 488, 482 | I |
| ASV-482 | Farmhand sections; committed co-op save | logic | 488 | I |
| ASV-498 | Save reader against Android's name interning (added in the review of #267) | logic | 488 | I |
| ASV-476 | Diff core: categories, date/type, fish/museum/cooking | logic | 475 | I |
| ASV-483 | Community Center and friendship diffs | logic | 476 | I |
| ASV-484 | Tracker diffs; farmhand diff | logic | 483, 482 | I |
| ASV-477 | Mapping onto Android ids; empty farm | logic | 484, S6a-408 | I |
| ASV-493 | Farm's current state; agreement tests | logic | 477, S6a-405 | I |
| ASV-494 | Save-import record type | logic | — | I |
| ASV-495 | applyImport seam, guarded writes | logic | S6a-401, S6a-405 | I |
| ASV-478 | Apply in one transaction | logic | 493, 494, 495 | I |
| ASV-485 | Tracker-category writes; create farm; wiring | logic | 478, S6a-401 | I |
| ASV-479 | Preview words and help text | logic | 477 | I |
| ASV-491 | Import model, reading side | logic | 479, 493 | I |
| ASV-492 | Import model, applying side | logic | 491 | I |
| ASV-486 | Import screen, help sheet, both pickers | ui | 492, 479, 491, 485, 498, S6a-400 | I |
| ASV-480 | Co-op farmhands: known players, writes | logic | 485, 493, 484, 482, 495, S6a-405, S6a-401 | I |
| ASV-487 | Players card in the preview | ui | 480, 486, 492, 479 | I |
| ASV-481 | Switcher on Crops, Machines, Animals, Buildings | ui | S6a-407, S6a-424, 464, 468, 472, 496 | C6 |
| ASV-496 | Converge the viewed-player mechanisms; record the rule (BACKLOG 13.0.1, 13.9.1; added at the sprint-6a close) | ui | S6a-411, 412, 413, 423 (merged) | VP |
| ASV-497 | Artisan/Tiller flip under the lock, `SkillsProgress.flipToggle` (BACKLOG 13.0.2; split from 496 at the sprint-6a close) | logic | S6a-422, 423 (merged) | VP |

## Dependency graph

```
S6a-416 ─► 460 ─► 461 ─► 463 ─► 464 ◄─ 462 ◄─ 460 + S6a-417 + S6a-422      (M; 464 also needs S6a-423)
S6a-417 + S6a-422 ─► 466 ◄─ 465 ◄─ 460 ; 466 ─► 467 ─► 468 ◄─ 471           (A)
469 ─► 470 ─► 471 ─► 472 ; 469 + 471 + S6a-413 + S6a-414 ─► 473            (B)
I: 474 ─► 490 ─► 488 ─► 482 ─► 484 ─► 477 (+S6a-408) ─► 493 (+S6a-405) ─► 478 (+494, 495) ─► 485 ─► 486 ─► 487
   474 ─► 475 ─► 476 ─► 483 ─► 484            488 + 482 ─► 489            S6a-401 + S6a-405 ─► 495 ─► 478            477 ─► 479 ─► 491 (+493) ─► 492 ─► 486
   485 + 493 + 484 + 482 + S6a-405 ─► 480 ─► 487
   488 ─► 498 ─► 486                                                         (498 added in the review of #267)
S6a-407 + S6a-424 + 464 + 468 + 472 + 496 ─► 481
496 ─► 462, 466, 470, 473, 481                                                (VP, added at the sprint-6a close)
497 ─► 462, 466                                                               (VP; 496 and 497 share `HarvestCalculatorScreen.kt`, one at a time)
```

**Critical path:** the save-import lane, 474 → 490 → 488 → 482 → 484 → 477 → 493 → 478 → 485 → 486 → 487 (eleven in a row; 474 has no dependency, so it starts on day one). The branch 474 → 475 → 476 → 483 → 484 is as long, 479 → 491 → 492 runs beside 478 → 485, 480 runs after 485 and before 487, and 489, 494 and 495 sit off the path. **Start set** (with sprint 6a's start set taking its slots first): 474, 469, 494, 496 and 497 (added at the sprint-6a close; 496 gates 462, 466, 470, 473 and 481, 497 gates 462 and 466; they share one file, so one runs after the other); 495 once S6a-405 merges; then 475, 490, 470, and 460 / 461 once S6a-416 merges, 465 after 460. 473 and 481 go last.

## Lanes (no two lanes edit one file)

| Lane | Order | Files it owns |
|---|---|---|
| M machines | 460 → 461 → 463 → 464; 460 → 462 → 464 | new `machines/**` (460 `MachineRows.kt` with the machine rows; 461 `MachinesProgress.kt`, `MachineListModel.kt`, `MachineDetailModel.kt`, `ArtisanText.kt`; 462 `ChainCalculatorModel.kt`), new `animals/AnimalRows.kt` (460: animals, pets, animal buildings), `ui/machines/**` (`MachinesRoutes.kt` 463 then 464), `machines_*`, `machine_*`, `chain_calculator_*` goldens |
| A animals | 465 → 466 → 467 → 468 | new `animals/**` except `AnimalRows.kt` (465 `AnimalsDomains.kt`, `RosterEntry.kt`, `AnimalRosterStore.kt`, `AnimalsBook.kt`, `AnimalChoresModel.kt`, one case in `test/…/farm/DailyDomainRegistrationsTest.kt`; 466 `AnimalRosterModel.kt`, `AnimalEditorModel.kt`, `AnimalDetailModel.kt`, `AnimalsText.kt`), `farm/DailyDomainRegistrations.kt` (465: `animalChores`), `ui/animals/**` (`AnimalsRoutes.kt` 467 then 468), `animals_*`, `animal_*` goldens |
| B buildings | 469 → 470 → 471 → 472; 473 | new `buildings/**` (469 `BuildingsTables.kt`, `BuildingsProgress.kt`; 470 `BuildingsCatalog.kt`, `UpgradePlanner.kt`, `BuildingsText.kt`, `BuildingsListModel.kt`, `UpgradePageModel.kt`, `UpgradePlannerModel.kt`), `ui/buildings/**` (`BuildingsRoutes.kt` 471 then 472), `buildings_*`, `upgrade_*` goldens; 473: `perfection/PerfectionTrackers.kt`, `perfection/PerfectionCalculator.kt` (after S6a-414), `ui/perfection/PerfectionScreen.kt`, `ui/perfection/PerfectionRoutes.kt` (after S6a-413), their tests (`PerfectionTrackersTest`, `PerfectionCalculatorTest`, `PerfectionScreenTest`) and the `perfection_*` goldens that change |
| I save import | see the graph; per file below | new `saveimport/**`, one ticket at a time per file in this order: `SaveXmlReader.kt`, `SaveHeader.kt` 474 (`SaveXmlReader.kt` then 488 → 498); `SaveFolderReader.kt` 474 → 490 (only if it needs the hook) → 488; `SaveImportItems.kt`, `SaveImportReaderTest.kt` 490 → 488; `SaveSnapshot.kt`, `SaveProgressValues.kt` 475; `SaveProgressCollector.kt` 488 → 482; `app/src/test/resources/saves/**` 474, `saves/README.md` 474 → 482, `saves/coop16/*` 482; `FarmImportDiff.kt`, `FarmImportDiffTest.kt` 476 → 483 → 484 (483 also new `CommunityCenterImportDiff.kt`, `FriendshipImportDiff.kt`; 484 new `TrackerImportDiff.kt`, `FarmhandImport.kt`); `CoopSaveRulesTest.kt` 482 → 484; `SaveImportMapping.kt` 477; `SaveImportFarmState.kt` 493 → 480; `SaveImportRecord.kt` 494; `SaveImportApplier.kt`, `SaveImportApplierTest.kt` 478 → 485 → 480 (485 also new `SaveImportFarmCreator.kt`); `SaveImportPreview.kt` 479 → 487; `SaveImportModel.kt`, `SaveImportModelTest.kt`, `SaveImportTestBed.kt` 491 → 492 → 487; `farm/FarmStore.kt` 495 only (`applyImport`, new `test/…/farm/FarmStoreApplyImportTest.kt`: every write of an apply in one `TrackerProgressDao.inTransaction`, through the tombstone-guarded write; the feature progress files are not edited); `ui/saveimport/**` 486 (`SaveImportRoutes.kt`, `SaveImportScreen.kt`, `SaveImportHelpSheet.kt`, `SaveImportPickers.kt`) → 487 (`SaveImportScreen.kt`, `SaveImportScreenshotTest.kt`); `save_import_*` goldens |
| VP viewed player (added at the sprint-6a close) | 496 and 497 (either order, one at a time: both edit `ui/crops/HarvestCalculatorScreen.kt`); 496 before 462, 466, 470, 473 and 481; 497 before 462 and 466 | 496: `checklists/ChecklistPlayer.kt` (generalised; its callers in 24 main files untouched except `ui/checklists/ChecklistsCoop.kt`, the constructor call at `:16` and its KDoc), the test constructors (`test/…/checklists/CoopTestPlayers.kt:30`, `test/…/ui/checklists/CoopChecklistsTest.kt:125, 320`), `ui/shell/CoopViewer.kt`, the five S5 route files that build `CoopViewer` (Achievements, Equipment, Monsters, Skills, Perfection), `ui/villagers/VillagersNavGraph.kt`, `ui/villagers/ScheduleScreen.kt`, `ui/today/TodayRoute.kt` (`TodayNavigatorHolder` stays; its viewed-player field goes), `today/TodayViewModel.kt`, `ui/crops/HarvestCalculatorScreen.kt` (the private pair), the KDoc lines in `ui/shell/ShellEnvironment.kt`, `farm/CoopPlayers.kt`, `ui/shell/CoopScreens.kt`, `buildings/BuildingsProgress.kt`, `docs/parity/DECISIONS.md` (one row), and the tests `CoopChecklistsTest`, `CoopVillagersTest`, `CoopSprintFiveTest`. 497: `skills/SkillsProgress.kt` (`flipToggle`, the `setToggle` KDoc), `crops/HarvestCalculatorModel.kt`, `ui/crops/HarvestCalculatorScreen.kt` (the switches), and `SkillsProgressTest`, `HarvestCalculatorModelTest`, `HarvestCalculatorScreenTest`. No other 6b ticket edits any of them except ASV-473, which follows 496 on `ui/perfection/PerfectionRoutes.kt`, and ASV-481, which follows 496 on `ui/shell/CoopScreens.kt`. In flight at the sprint-6a close: ASV-474 (#254, open); ASV-460 (#253), ASV-469 (#255) and ASV-495 (#257) have merged. |
| C6 co-op on S6 screens | 481 | the five S6 route files' bar lines: `ui/crops/CropsRoutes.kt`, `ui/machines/MachinesRoutes.kt`, `ui/animals/AnimalsRoutes.kt`, `ui/buildings/BuildingsRoutes.kt` and the root screens they draw (after every ticket above that edits them), `ui/shell/CoopScreens.kt` (only if a table row is missing) |

## Single-writer hotspots

| File | Edited by | Edit |
|---|---|---|
| `ui/shell/StardewShell.kt`, `ShellHubs.kt`, `ui/search/SearchRouting.kt`, `ui/checklists/ChecklistsNavGraph.kt` | **none** | S6a ASV-400 bound every row, search kind and route; 6b screens edit only their own route files. |
| `ui/farm/FarmNavGraph.kt` | **none** | Registers each feature's every-tab routes by calling its route file (S6a ASV-400). |
| `farm/DailyDomainRegistrations.kt` | ASV-465 only | `animalChores` (iOS `AppShellCoordinator.swift:148-149`); `animals` and `animalRoster` are not daily |
| `farm/FarmStore.kt` | ASV-495 only (after S6a-405) | `applyImport` and its blocking `ImportWrites.rows(domain, playerId)` read (over S6a-405's `rowsOfDomainNow`, on the transaction's connection; ASV-480's roster reads): the import's single `inTransaction`; its farm-row write joins S6a-ASV-401's `FarmDao.updateContextAtomically` as a nested transaction (Room's single writer serialises it), and its tracker writes go through S6a-ASV-405's tombstone-guarded write (`TrackerProgressDao.inTransaction` already exists; the DAO is not edited) |
| `perfection/PerfectionTrackers.kt` | ASV-473 only | the real `isBuilt` |
| `perfection/PerfectionCalculator.kt` | ASV-473 only (after S6a-414, S6a-413) | |
| `ui/perfection/PerfectionRoutes.kt` | ASV-496 → ASV-473 (after S6a-413) | 496: its holder onto the viewed-player helper; 473: the Buildings route |
| `ui/shell/CoopScreens.kt` | ASV-496 (KDoc) → ASV-481 (a missing table row, if any) | VP then C6 |
| `skills/SkillsProgress.kt` | ASV-497 only (added at the sprint-6a close) | `flipToggle`, which 462 and 466 call; `setToggle` stays for absolute writes |
| `ui/crops/HarvestCalculatorScreen.kt` | ASV-496 and ASV-497, one at a time, either order | 496: the private viewed-player pair onto the helper; 497: the switches call the flip |
| `secretnotes/SecretNotesProgress.kt`, `monsters/EradicationProgress.kt` | **none** | the import writes rows directly (ASV-478) |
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
