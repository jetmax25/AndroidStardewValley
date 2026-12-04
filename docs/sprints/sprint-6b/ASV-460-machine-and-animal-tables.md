# ASV-460: Type the machine, animal, pet and animal-building tables

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | S6a-ASV-416 (`farmcalc/MachineRecipeRows.kt`: the Keg-recipe criterion reads it) |

**Parity row:** `docs/parity/MATRIX.md` → Machines / artisan; Animals + chores
**iOS reference (at `034ccf35`):** `Packages/GuideData/Sources/GuideData/GDMachines.swift:9-39` (`GDMachine`, `Source.Kind` crafting / shop / other); `GDAnimals.swift:9-75` (`GDAnimal`: `Housing` coop / barn, `Tool` pail / shears / none, `Product` itemID, everyNDays, condition, tool; `purchasePrice`, `daysToMature`, `obtainText`), `:77-108` (`GDPet`, `Breed`), `:110-130` (`GDAnimalBuilding`); decoders `PipelineRows.swift` `struct MachineRow` (`:260`), `AnimalRow` (`:1187`), `PetRow` (`:1221`), `AnimalBuildingRow` (`:1240`) and the drop rules each `dto` applies; order `PipelineGuideDataLoader.swift:665-666` (machines by `inGameOrder`), `:671-672` (animals by `inGameOrder`), `:676-677` (pets by `inGameOrder`), `:678-683` (animal buildings by housing family coop, barn, then `capacity`); tests `MachineDetailAndSearchTests.swift` `testTheBundledMachinesHaveRealIdsAndAKegRecipe`, `AnimalsWiringTests.swift` / `MachinesWiringTests.swift` `testTheTablesComeFromTheTypedLoader` / `testTheMachinesComeFromTheTypedLoader`.

The machine **recipes** are typed by S6a-ASV-416 (`farmcalc/MachineRecipeRows.kt`); this ticket types the four other tables both 6b feature lanes read.

## Scope

- `…/machines/MachineRows.kt` (new): `MachineRow` (id, name, source kind + text, inGameOrder; a row whose source kind is not one of the three is dropped, as the iOS `dto`), typed with `GuideData.typedTable("Machines")`, sorted by `inGameOrder`; ~~`MachineTables.of(guideData)` cached once per `GuideData` (as `SkillsTables`)~~ — corrected in review: `SkillsTables` (and `MachineRecipesTable`) have a public constructor and no registry; this ticket follows them (`MachineTables(guideData)`, `AnimalTables(guideData)`, lists kept in the instance; see Decisions).
- `…/animals/AnimalRows.kt` (new): `AnimalRow` (id, name, housing, buildingId, products with itemId / everyNDays / condition / tool, purchasePrice?, daysToMature?, obtainText, inGameOrder), `PetRow` (with breeds), `AnimalBuildingRow` (id, name, housing, capacity); iOS's drop rules (unknown housing or tool drops the row); orders as cited above; ~~`AnimalTables.of(guideData)`~~ — corrected in review: a plain constructor, `AnimalTables(guideData)`, lists kept in the instance (see Decisions).
- Constants for the item ids the features name (Keg `(BC)12`, Truffle `(O)430`) live where they are used (461, 465), not here.

## Out of scope

- The recipe table and every calculator (S6a-ASV-415–417). Progress and models (461, 465). The search providers: `search/providers/WorldSearchRows.kt` keeps its own internal rows (6b README decision 10).

**Files:** new `…/machines/MachineRows.kt`, `…/animals/AnimalRows.kt`; tests `test/…/machines/MachineRowsTest.kt`, `test/…/animals/AnimalRowsTest.kt`. About 300 lines.

## Acceptance criteria

- [x] `MachineRowsTest`: `theBundledMachinesHaveRealIdsAndAKegRecipe` (ports `testTheBundledMachinesHaveRealIdsAndAKegRecipe`: every id is qualified, `(BC)12` "Keg" is present and S6a's recipe table holds a Keg recipe); the row count equals the table's rows minus the rows iOS drops; order is `inGameOrder`; a fixture row with source kind `"vendor"` is dropped.
- [x] `AnimalRowsTest`: `theTablesComeFromTheTypedLoader` (ports the AnimalsWiringTests case: counts and first / last ids of animals, pets, animal buildings); animal buildings read Coop, Big Coop, Deluxe Coop, then Barn, Big Barn, Deluxe Barn (family, then capacity), not file order; a fixture animal with tool `"bucket"` is dropped; Pig's first product is Truffle `(O)430`.
- [x] Neither file edits `guidedata/GuideData.kt` or `guidedata/Rows.kt` (`git diff` of the merge base lists neither).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Animal rows live in `animals/AnimalRows.kt` but are written by the machines lane's first ticket. | Both lanes need typed rows first; one small logic ticket unblocks both (LANES, lane M owns this file; lane A only reads it). |
| `AnimalRow.daysToMature` is a non-null `Int` (the Scope wrote `daysToMature?`). | iOS `AnimalRow` decodes `let daysToMature: Int` and `GDAnimal.daysToMature` is `Int` (0 for the Dinosaur); every bundled row has it. |
| `AnimalRow.variants` and `AnimalBuildingRow.upgradesFromId` are carried too, beyond the Scope's field list. | They are on iOS `GDAnimal` / `GDAnimalBuilding` and their `dto`; the 6b feature tickets read the iOS types whole. |
| **Overrides the Scope's `of(guideData)` (orchestrator, after review of #253):** no per-`GuideData` registry. `MachineTables(guideData)` and `AnimalTables(guideData)` are plain constructors, as `MachineRecipesTable` and `SkillsTables`; each instance keeps its sorted lists after the first read (a failed read is not kept), as iOS's `lazy var cached…`. | The first version's `WeakHashMap<GuideData, …Tables>` never dropped a key, because each value held its `GuideData` strongly; in the unit-test JVM (512 MB) every test `GuideData` would have stayed with all it parsed. Its `synchronized` lock had no test that failed without it. The registry saved only a re-map and re-sort of 30, 14, 3 and 6 rows (`typedTable` already parses once per `GuideData`). The earlier note "same map pattern as `GiftsModel.load`" was wrong: that cache's value captures the `ItemGraph`, not the `GuideData`. With no registry there is no lock. |
| The tables are vanilla-only (KDoc on both classes). | Content packs merge only Villagers, GiftTastes and Items (Android `ContentPacks`, iOS `ContentPacks.swift`), so the kept lists cannot go stale on a pack change; product item names come from `itemGraph()` per pack generation (465/466), never from here. |
| `MachineRowsTest.theMachinesComeFromTheTypedLoader` ports `MachinesWiringTests.testTheMachinesComeFromTheTypedLoader` (30 bundled rows, `"Machines": []` reads 0). | The ticket cites it; it matches the animals port. |
| The port of `testTheTablesComeFromTheTypedLoader` contrasts the bundled tables with a `GuideData` whose three tables hold no rows (all read empty), not with an empty folder. | iOS reads an empty folder as no rows; the Android `GuideData` throws on a missing file (its convention, documented on each accessor). The test still shows the lists come from the injected loader. |
| Fixtures are inline JSON in the tests (as `AchievementsRowsTest`), not files under `app/src/test/resources/`. | They are written for these tests, not copied from iOS, so rule 11 asks for no resource file. |

## Close-out

Done. New files: `…/machines/MachineRows.kt` (`MachineRow`, `MachineSource`, `MachineSourceKind`, `MachineTables`), `…/animals/AnimalRows.kt` (`AnimalRow`, `AnimalProduct`, `AnimalHousing`, `AnimalTool`, `PetRow`, `PetBreed`, `AnimalBuildingRow`, `AnimalTables`). No edit to `guidedata/GuideData.kt` or `guidedata/Rows.kt`; `search/providers/WorldSearchRows.kt` keeps its own rows.

Tests:

- `MachineRowsTest`: 5/5 (`theBundledMachinesHaveRealIdsAndAKegRecipe`: 30 machines, every id `(BC)…` with no `UNSOURCED`, Keg `(BC)12`, a `(BC)12` recipe in `MachineRecipesTable`; count = rows − unknown kinds, `inGameOrder`; the `vendor` fixture row dropped; `theMachinesComeFromTheTypedLoader`; the instance keeps its list).
- `AnimalRowsTest`: 6/6 (`theTablesComeFromTheTypedLoader`: 14 animals white-chicken…ostrich, pets cat/dog/turtle, 6 buildings coop…deluxeBarn, empty tables read empty; buildings Coop, Big Coop, Deluxe Coop, Barn, Big Barn, Deluxe Barn while the file starts with Barn; the `bucket` tool and `pen` housing fixture rows dropped; Pig's first product `(O)430`; the instance keeps each list; a first read that throws is not kept and the next call retries).

Commands (4 GB heap, `-Dorg.gradle.jvmargs=-Xmx4g -Pkotlin.daemon.jvmargs=-Xmx4g`):

- `./gradlew testDebugUnitTest --tests '*MachineRowsTest' --tests '*AnimalRowsTest'`: BUILD SUCCESSFUL, 11 tests (`MachineRowsTest` 5, `AnimalRowsTest` 6), 0 failures; CI `build` also passed at `fc120567` (run 47367452054) with 10 before the retry test was added.
- `./gradlew lintDebug`: BUILD SUCCESSFUL (no new issue over the baseline).
- Full validate (CI `build`, which runs the validate command): pass on `b8297284` (run 47359877424, 12m23s) and, after the review fix and the merge of origin/master, on `08a0d9bf` (run 47364764754, 14m10s).
