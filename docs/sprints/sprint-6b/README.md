# Sprint 6b: Farm, part 2 (machines, animals, buildings, save import)

The second half of MATRIX "Farm (S6)" (split: [../sprint-6a/README.md](../sprint-6a/README.md), decision 1). Ports iOS `ArtisanFeature`, `AnimalsFeature`, `BuildingsFeature` (with Perfection's Obelisks and Golden Clock counts, deferred by ASV-318 / ASV-320), `SaveImport`, `SaveImportFeature`, `AppShell/SaveImportMapping+Pipeline.swift` and `FarmStorage/SaveImportRecord.swift` at `034ccf35`, and mounts the co-op player switcher on the sprint-6 screens.

Sprint 6b runs beside sprint 6a: a ticket starts as soon as every `Depends on` is merged, whichever sprint it is in (PROCESS "Sprints overlap"). Cross-sprint dependencies are written `S6a-4xx`. Every rule in [sprint 6a's LANES "Rules every sprint-6 ticket follows"](../sprint-6a/LANES.md) binds here too.

Status lives in each ticket; this README is updated only by the orchestrator at sprint close. Binding: `docs/parity/DECISIONS.md` (A11–A19), `docs/parity/PROCESS.md`. Lanes, shared files and persisted names: [LANES.md](LANES.md). Path shorthands and "About N lines" as in sprint 6a.

## Goal

On the new shell, the Farm hub's Machines, Animals, Buildings and Import from Save rows open their iOS screens; global search opens machine, animal and building results on their pages; Perfection counts Obelisks and the Golden Clock from the Buildings checklist and opens Buildings from those rows; a Stardew Valley 1.5 or 1.6 save picked with the system picker previews its changes and applies them to the current farm or a new one, farmhands included; the Crops, Machines, Animals and Buildings screens carry the co-op player switcher.

## Tickets

| Ticket | Title | Layer | Depends on | Status | PR |
|--------|-------|-------|------------|--------|----|
| ASV-460 | Type the machine, animal, pet and animal-building tables | logic | S6a-ASV-416 (`farmcalc/MachineRecipeRows.kt`: the Keg-recipe criterion reads it) | todo | |
| ASV-461 | Store owned machines, and port the Machine list and machine page models | logic | ASV-460, S6a-ASV-416 (`farmcalc/MachineRecipeRows.kt`: the Recipes plank and the recipe-output search) | todo | |
| ASV-462 | Port the chain calculator model | logic | ASV-460, S6a-ASV-417, S6a-ASV-422 (Artisan and Tiller as single writes, `setToggle`; merged, #226), ASV-496 (viewed-player helper), ASV-497 (`SkillsProgress.flipToggle`) | todo | |
| ASV-463 | Build the Machines root, the Machine list and the machine page | ui | ASV-461, S6a-ASV-400 (`ui/machines/MachinesRoutes.kt` placeholders, `FarmNavGraph.kt`) | todo | |
| ASV-464 | Build the chain calculator | ui | ASV-462, ASV-463 (`MachinesRoutes.kt`), S6a-ASV-423 (the harvest calculator's "See all" that `seeAllFromTheHarvestCalculatorLandsHere` taps) | todo | |
| ASV-465 | Store the animal roster and chores as iOS does, with chores cleared on Next day | logic | ASV-460 | todo | |
| ASV-466 | Port the My animals, animal editor and animal page models | logic | ASV-465, S6a-ASV-417 (best use), S6a-ASV-422 (Artisan and Tiller as single writes, `setToggle`; merged, #226), ASV-496 (viewed-player helper), ASV-497 (`SkillsProgress.flipToggle`) | todo | |
| ASV-467 | Build the Animals root (today's chores) and My animals | ui | ASV-466, S6a-ASV-400 (`ui/animals/AnimalsRoutes.kt` placeholders) | todo | |
| ASV-468 | Build the animal page and the animal editor | ui | ASV-467 (`AnimalsRoutes.kt`), ASV-471 (the building page "Lives in" opens) | todo | |
| ASV-469 | Type the buildings, tool upgrade and renovation tables, and store builds, tool levels, renovations and plans | logic | — | todo | |
| ASV-470 | Port the Buildings list model, the upgrade page facts and the upgrade planner | logic | ASV-469, ASV-496 (viewed-player helper) | todo | |
| ASV-471 | Build the Buildings list and the upgrade page | ui | ASV-470, S6a-ASV-400 (`ui/buildings/BuildingsRoutes.kt` placeholders) | todo | |
| ASV-472 | Build the upgrade planner | ui | ASV-471 (`BuildingsRoutes.kt`) | todo | |
| ASV-473 | Count Perfection's Obelisks and Golden Clock, and open Buildings from them | ui | ASV-469, ASV-471 (the Buildings list route), S6a-ASV-413 (`PerfectionRoutes.kt`), S6a-ASV-414 (`PerfectionCalculator.kt`), ASV-496 (`PerfectionRoutes.kt` order) | todo | |
| ASV-474 | Read a save's header: the XML reader, the version gate and the farm type | logic | — | todo | |
| ASV-490 | Read a picked folder or picked files as iOS does, and pin the header on the fixtures | logic | ASV-474 (`SaveFolderReader.kt`, the fixtures) | todo | |
| ASV-475 | Type a save's snapshot and port its value rules: item ids, hearts, statuses, bundle definitions | logic | ASV-474 (`SaveHeader.kt`'s types, which the snapshot embeds) | todo | |
| ASV-488 | Collect a save's progress into a snapshot: the host's sections and the world's | logic | ASV-475 (`SaveSnapshot.kt`, `SaveProgressValues.kt`), ASV-490 (`SaveImportItems.kt`; `SaveFolderReader.kt` order) | todo | |
| ASV-489 | Pin the save snapshot on the fixtures: PC, mobile, 1.5 and a ten-megabyte farm | logic | ASV-488 (the collector and `SaveFolderReader.snapshot`), ASV-482 (`skippedFarmhands`: the `Decoy` case of `testTheHostSnapshotIsUnchangedOnEveryFixture`) | todo | |
| ASV-482 | Collect each farmhand's sections, and commit a co-op test save | logic | ASV-488 (`SaveProgressCollector.kt`) | todo | |
| ASV-498 | Harden the save reader against Android's element-name interning (added in the review of #267) | logic | ASV-488 (`SaveXmlReader.kt`) | todo | |
| ASV-476 | Port the import diff's core: categories, state, date and type, and the fish, museum and cooking diffs | logic | ASV-475 | todo | |
| ASV-483 | Port the Community Center and friendship import diffs | logic | ASV-476 (`FarmImportDiff.kt`, `FarmImportDiffTest.kt`) | todo | |
| ASV-484 | Port the crafting, shipping, secret note, monster and mastery diffs, and the farmhand diff | logic | ASV-483 (`FarmImportDiff.kt`, `FarmImportDiffTest.kt`), ASV-482 (`CoopSaveRulesTest.kt`) | todo | |
| ASV-477 | Map a save onto Android's tracker ids, and build the empty farm | logic | ASV-484 (every sub-diff's mapping fields), S6a-ASV-408 (`GuideData.packGeneration`) | todo | |
| ASV-493 | Read the farm's current state for an import, and prove the mapping and the screens agree | logic | ASV-477 (`SaveImportMapping.kt`'s keys), S6a-ASV-405 (the viewed player, for `currentStateReadsTheHostWhoeverIsViewed`) | todo | |
| ASV-494 | Type the save-import record: its domain, ids and time format | logic | — | todo | |
| ASV-495 | Give the import one transaction to write in: `FarmStore.applyImport` and its guarded writes | logic | S6a-ASV-401 (`FarmDao.updateContextAtomically`, the farm row's one write path), S6a-ASV-405 (`FarmStore.kt` order; the tombstone guard in `FarmStore`'s write) | todo | |
| ASV-478 | Apply an import in one transaction | logic | ASV-493 (`currentState`, for the re-diff tests), ASV-494 (the record's ids and format), ASV-495 (`FarmStore.applyImport`, `ImportWrites`: the transaction and the guarded writes) | todo | |
| ASV-485 | Write the crafting, shipping, note, mastery and kill categories, and create a farm from a save | logic | ASV-478 (`SaveImportApplier.kt`), S6a-ASV-401 (farm create / select / delete) | todo | |
| ASV-479 | Port the import preview's words and the help text | logic | ASV-477 (the mapping's item names; the diff types under it) | todo | |
| ASV-491 | Port the Import from Save model's reading side: pick, read, preview or up to date, and the errors | logic | ASV-479 (`SaveImportPreview.kt`), ASV-493 (`currentState`, the host whoever is viewed) | todo | |
| ASV-492 | Port the Import from Save model's applying side: apply, create a farm, cancel and done | logic | ASV-491 (`SaveImportModel.kt`, `SaveImportModelTest.kt`, the test bed) | todo | |
| ASV-486 | Build the Import from Save screen, its help sheet and both pickers | ui | ASV-492 (the model, read and apply sides; ASV-479's words and ASV-491 under it), ASV-485 (applier and `createFarm` to wire in), ASV-498 (the reader hardened before the import ships), S6a-ASV-400 (`ui/saveimport/SaveImportRoutes.kt`, the hub row) | todo | |
| ASV-480 | Import co-op farmhands: the known players and the farmhand writes | logic | ASV-485 (`SaveImportApplier.kt`), ASV-493 (`SaveImportFarmState.kt`), ASV-484 (`FarmhandImport`), ASV-482 (the co-op fixture), S6a-ASV-405 (the roster service; its player count written through S6a-ASV-401's `updateContextAtomically`), ASV-495 (`ImportWrites.rows`) | todo | |
| ASV-487 | Show a co-op save's players in the import preview, each with its own switch | ui | ASV-480 (known players, farmhand writes), ASV-486 (`SaveImportScreen.kt`, `SaveImportRoutes.kt`; ASV-492 and ASV-479 under it) | todo | |
| ASV-481 | Put the player switcher on Crops, Machines, Animals and Buildings | ui | S6a-ASV-407 (switcher, badge, `CoopScreens.kt`), S6a-ASV-424 (`CropsRoutes.kt`), ASV-464 (`MachinesRoutes.kt`), ASV-468 (`AnimalsRoutes.kt`), ASV-472 (`BuildingsRoutes.kt`), ASV-496 (viewed-player helper) | todo | |
| ASV-496 | Converge the viewed-player mechanisms on `coop.viewedPlayer(farmId)` plus a write-time `viewedPlayerId(farmId)`, and record the rule (BACKLOG 13.0.1, 13.9.1; added at the sprint-6a close, review of #256) | ui | S6a-ASV-411, S6a-ASV-412, S6a-ASV-413, S6a-ASV-423 (all merged) | todo | |
| ASV-497 | Flip Artisan and Tiller under the lock (`SkillsProgress.flipToggle`; BACKLOG 13.0.2; split from ASV-496 at the sprint-6a close, review of #256 round 3) | logic | S6a-ASV-422, S6a-ASV-423 (both merged) | todo | |

39 tickets: 36 feature tickets plus ASV-496 and ASV-497, added at the sprint-6a close (review of #256), and ASV-498, split from ASV-488 in the review of #267 (lands before ASV-486). ASV-496 owns BACKLOG 13.0.1 and 13.9.1 and lands before ASV-462, 466, 470, 473 and 481; ASV-497 owns 13.0.2 and lands before ASV-462 and 466 (every BACKLOG row marked S6 is in sprint 6a). The save-import lane was split at the plan review of #204 (rounds 1 to 3); its new tickets are ASV-482–495, listed beside the ticket they follow. Every save-import ticket ports about 500 iOS lines or fewer except ASV-476 (about 575), ASV-480 (about 600) and ASV-491 (about 590), each re-budgeted with its reason in its Decisions table.

## Exit demo (run by the orchestrator, PROCESS "Sprint exit")

On the emulator (`Medium_Phone_API_35`, PROCESS emulator lock; debug build, "Try the new app"), on a fresh install (corrected at the sprint-6a close: the 6b demo does not rely on the 6a demo's database; the 6a rows are recorded in `docs/sprints/sprint-6a/demo/final-db.txt`). Restart before any untick. Step 9's read-back lists this sprint's domains; sprint 6a's `coopPlayer`, `plantings`, `todo` and `note` rows are not expected unless steps 1–7 make them.

1. **Machines** → Machine list → Keg → tick **Owned**; back: the row is ticked; **Chain calculator** → `Ancient Fruit` → a Keg row, with Keg → Cask after the single steps (Dehydrator is first, as on iOS); turn **Artisan** on → the Wine value rises by 40 % (screenshot).
2. **Animals** → **My animals** → **Add animal** → White Chicken, name `Hen` → **Add**; back on today's chores: "Pet Hen" and "Collect Egg from Hen"; tick both → "All chores done today" (Winter adds "Feed Hen"); on the Today tab tap **Next day** → back on Animals the chores are open again; the Hen page shows "Lives in: Coop", which opens the Coop's Buildings page (screenshot).
3. **Buildings** → tick **Coop** → "Big Coop" becomes relevant; Pickaxe Gold → Copper and Steel read done; Earth Obelisk → tick; **In upgrade plan** on Big Coop → **Upgrade planner** lists its gold and materials (screenshot).
4. **Perfection**: Obelisks reads "1 / 4" (not "Unavailable"); tapping it opens Buildings; Golden Clock "0 / 1"; Golden Walnuts still "Unavailable" (S7) (screenshot).
5. **Import from Save**, with the host viewed (a fresh install has only the host): push the copied test fixture to the emulator's Downloads as a folder named like the farm file, holding that farm file and a file named exactly `SaveGameInfo` (from `pc16.farm.xml` and `pc16.SaveGameInfo.xml` in `app/src/test/resources/saves/`); **Choose Save Folder** → pick it (then repeat once with the files picker on the two files) → the preview shows "Summer 17, Year 3", Wilderness, a row per changed category; turn Museum off → **Apply to “…”** → "Imported into …"; Fishing and Villagers show the save's fish and hearts, the museum is unchanged; pick it again → the preview shows only the Museum row (pc16 holds two museum pieces), its switch already on (a new pick resets every switch) → **Apply** → pick it again → "Already up to date" (screenshots).
6. Push `app/src/test/resources/saves/coop16/` (ASV-482's committed co-op save) and pick it → **Create New Farm from Save** → the new farm is current and Farm Settings lists its farmhands; the switcher on Fishing shows each farmhand's own fish (screenshot).
7. On the coop16 farm from step 6: **Crops** → choose a farmhand in the switcher on Crops' bar (ASV-481) → `Parsnip` (a crop page) → **Harvest calculator** → turn **Artisan** on → `sqlite3` reads `professionToggles` / `artisan` = `on` under that farmhand's progress id and no such row under the host's (query and output committed; screenshot).
8. Global search: `keg` → the machine page; `chicken` → the animal page; `deluxe barn` → the Buildings page, each on the searched tab.
9. Restart the app; every write above persisted; `sqlite3` lists the rows with the domains and ids in LANES "Persisted names" (query and output committed).
10. Old app screens unchanged (D11) (screenshot).

## Deferred

| Item | Where | Why |
|---|---|---|
| Golden Walnuts count and its route | S7 Ginger Island | As sprint 5. |
| Re-baselining Perfection milestones after an import (`AppShellCoordinator.swift:1464-1467`) | S8 | Milestones are S8. |
| "Open with" (share-sheet) entry into Import from Save (`AppShellCoordinator.swift:1413-1427`) | — (not ported) | D5 names the file picker only; decision 2. |
| Remixed Community Center bundles in an import ("Remixed bundles aren't imported yet") | — | iOS itself does not import them (`FarmImportDiff.swift:540-556`); the preview says so, as iOS. |
| Layout, copy, accessibility polish | S9 | Alpha fence. |

## Decisions taken by agents

| Decision | Why |
|---|---|
| 1. Sprint 6b holds Machines, Animals, Buildings (with Perfection's two counts), save import and the switcher on S6 screens (sprint 6a decision 1). | Split for size; each lane here waits only on 6a logic it reads. |
| 2. Save import ports both iOS picks (`SaveImportViews.swift:29`: `.fileImporter(allowedContentTypes: [.folder, .xml, .data], allowsMultipleSelection: true)`): a folder picker (`ACTION_OPEN_DOCUMENT_TREE`, "Choose Save Folder") and a files picker (`ACTION_OPEN_DOCUMENT` with `*/*`, multiple) for `SaveGameInfo` plus the farm file. The reader applies iOS's items rule (`SaveImportReader.swift:55-65`): one folder, or one farm file plus at most one `SaveGameInfo`, else "not a save". Files stream through `ContentResolver`. No "Open with" intent filter. The files picker's button label ("Choose files") is new copy with no iOS string (iOS has one "Choose Save Folder" button, `SaveImportViews.swift:82-86`), listed for D9's translation pass. | D1 under D5; `ACTION_OPEN_DOCUMENT` cannot return a folder, so the second button is the platform's way to pick files ("the system file picker, `.xml` save + `SaveGameInfo`"); plan review of #204 (finding 4). iOS's share-sheet entry is not named by D5 and would need a manifest change for no MATRIX row. |
| 3. Fixtures are iOS's synthetic saves (`StardewValleyGuideTests/Fixtures/Saves/*`, 7 files, under 9 KB each), copied by ASV-474 into `app/src/test/resources/saves/`; the 10 MB timing file is generated in the test, as iOS does; the co-op save is generated by ASV-482's test and also committed as `app/src/test/resources/saves/coop16/` (checked against the generator) so the exit demo can push it. | Tests never read the iOS repo. iOS has not checked these against a real save either; matching iOS's evidence is parity. |
| 4. The parser is the JDK/Android SAX parser (`javax.xml.parsers.SAXParserFactory`), one pass, local names, as `SaveXMLReader.swift:9-71`. | Same streaming shape as iOS; available on the JVM test runner and on Android with no new dependency. |
| 5. The mapping writes **Android's** entity ids (ASV-008's: fish `(O)<id>`, museum row ids, Community Center slot keys through `CommunityCenterSlots`), not iOS's diff keys. | The persisted format on Android is ASV-008's; iOS's keys (`bundle|item`, fish names) are its own store's. The diff is the same "save is truth" rule. |
| 6. The `saveImport` record (`uniqueMultiplayerId`, `lastImportedAt`) is written on every apply though nothing reads it yet. | Persisted parity (`SaveImportRecord.swift:11-21`); iOS keeps it for later use. |
| 7. An import never touches `joja` or `ccRemixed` rows: it writes the route and `remixedBundles` in the farm context only, as iOS. | `SaveImportApplier.swift:107-110`; `testARemixedSaveWritesNoRemixTrackerRows`. |
| 8. Rancher, Coopmaster and Shepherd are not applied to animal product prices; the page says "Raw prices are before the Rancher profession.", as iOS. Chores are not on Today, as iOS. | D1 (`AnimalDetailViewModels.swift:97-104`; `AppShellTodayDataSource.swift` has no chores). |
| 9. Perfection reads the raw `building` flag of the four obelisks and `goldClock` (no tier logic), as iOS `PerfectionCounts.swift:49-52`. | D1; obelisks have no tiers. |
| 10. The search-only rows in `search/providers/WorldSearchRows.kt` stay as they are; the new typed rows live in the feature packages. | The sprint-5 decision for search rows; no search file changes but routing (done in 6a ASV-400). |
| 11. The whole import is one `TrackerProgressDao.inTransaction`; its farm-row write goes through S6a-ASV-401's `FarmDao.updateContextAtomically` (sprint 6a decision 18), which joins it as a nested transaction (the seam is ASV-495, `FarmStore.applyImport`), so Room's single writer serialises the import against every other farm-row and tracker write: a Farm Settings step, a roster add and an import never overwrite each other's columns. Its writes go through the tombstone-guarded write path (S6a-ASV-405). Tracker rows are written inside the same transaction, not through `EradicationProgress`'s lock (S6a-ASV-445 makes that lock process-wide); a kill step racing an import can lose the import's value. Recorded in ASV-478, not fixed: the window is one transaction, and the next import restores it (save is truth). | Plan review of #204 (finding 3); engineering, no data the player entered is lost. |
| 12. No question for The Developer. | PROCESS "Escalation": every fork is parity (D1), D5 or engineering. |
