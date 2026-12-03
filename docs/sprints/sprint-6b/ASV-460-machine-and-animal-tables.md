# ASV-460: Type the machine, animal, pet and animal-building tables

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | S6a-ASV-416 (`farmcalc/MachineRecipeRows.kt`: the Keg-recipe criterion reads it) |

**Parity row:** `docs/parity/MATRIX.md` → Machines / artisan; Animals + chores
**iOS reference (at `034ccf35`):** `Packages/GuideData/Sources/GuideData/GDMachines.swift:9-39` (`GDMachine`, `Source.Kind` crafting / shop / other); `GDAnimals.swift:9-75` (`GDAnimal`: `Housing` coop / barn, `Tool` pail / shears / none, `Product` itemID, everyNDays, condition, tool; `purchasePrice`, `daysToMature`, `obtainText`), `:77-108` (`GDPet`, `Breed`), `:110-130` (`GDAnimalBuilding`); decoders `PipelineRows.swift` `struct MachineRow` (`:260`), `AnimalRow` (`:1187`), `PetRow` (`:1221`), `AnimalBuildingRow` (`:1240`) and the drop rules each `dto` applies; order `PipelineGuideDataLoader.swift:665-666` (machines by `inGameOrder`), `:671-672` (animals by `inGameOrder`), `:676-677` (pets by `inGameOrder`), `:678-683` (animal buildings by housing family coop, barn, then `capacity`); tests `MachineDetailAndSearchTests.swift` `testTheBundledMachinesHaveRealIdsAndAKegRecipe`, `AnimalsWiringTests.swift` / `MachinesWiringTests.swift` `testTheTablesComeFromTheTypedLoader` / `testTheMachinesComeFromTheTypedLoader`.

The machine **recipes** are typed by S6a-ASV-416 (`farmcalc/MachineRecipeRows.kt`); this ticket types the four other tables both 6b feature lanes read.

## Scope

- `…/machines/MachineRows.kt` (new): `MachineRow` (id, name, source kind + text, inGameOrder; a row whose source kind is not one of the three is dropped, as the iOS `dto`), typed with `GuideData.typedTable("Machines")`, sorted by `inGameOrder`; `MachineTables.of(guideData)` cached once per `GuideData` (as `SkillsTables`).
- `…/animals/AnimalRows.kt` (new): `AnimalRow` (id, name, housing, buildingId, products with itemId / everyNDays / condition / tool, purchasePrice?, daysToMature?, obtainText, inGameOrder), `PetRow` (with breeds), `AnimalBuildingRow` (id, name, housing, capacity); iOS's drop rules (unknown housing or tool drops the row); orders as cited above; `AnimalTables.of(guideData)`.
- Constants for the item ids the features name (Keg `(BC)12`, Truffle `(O)430`) live where they are used (461, 465), not here.

## Out of scope

- The recipe table and every calculator (S6a-ASV-415–417). Progress and models (461, 465). The search providers: `search/providers/WorldSearchRows.kt` keeps its own internal rows (6b README decision 10).

**Files:** new `…/machines/MachineRows.kt`, `…/animals/AnimalRows.kt`; tests `test/…/machines/MachineRowsTest.kt`, `test/…/animals/AnimalRowsTest.kt`. About 300 lines.

## Acceptance criteria

- [ ] `MachineRowsTest`: `theBundledMachinesHaveRealIdsAndAKegRecipe` (ports `testTheBundledMachinesHaveRealIdsAndAKegRecipe`: every id is qualified, `(BC)12` "Keg" is present and S6a's recipe table holds a Keg recipe); the row count equals the table's rows minus the rows iOS drops; order is `inGameOrder`; a fixture row with source kind `"vendor"` is dropped.
- [ ] `AnimalRowsTest`: `theTablesComeFromTheTypedLoader` (ports the AnimalsWiringTests case: counts and first / last ids of animals, pets, animal buildings); animal buildings read Coop, Big Coop, Deluxe Coop, then Barn, Big Barn, Deluxe Barn (family, then capacity), not file order; a fixture animal with tool `"bucket"` is dropped; Pig's first product is Truffle `(O)430`.
- [ ] Neither file edits `guidedata/GuideData.kt` or `guidedata/Rows.kt` (`git diff` of the merge base lists neither).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Animal rows live in `animals/AnimalRows.kt` but are written by the machines lane's first ticket. | Both lanes need typed rows first; one small logic ticket unblocks both (LANES, lane M owns this file; lane A only reads it). |

## Close-out

(Implementer fills: commands run with their result lines, tests added, anything left.)
