# ASV-561: Type the Skull Cavern, Qi target, Volcano, dwarf shop, Forge and secret-area tables, and load every Cave Guide table in one place

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | data | ASV-560 (`caveguide/MinesTables.kt`: `CaveGuideTables` carries `MinesTables`) |

**Parity row:** `docs/parity/MATRIX.md` → Cave guide
**iOS reference (at `034ccf35`):** fixtures `Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/CaveAreaFixtures.swift:1-26, 31-68`; `Packages/GuideData/Sources/GuideData/GDCaveAreas.swift:9-11` (`GDLuckTier` veryGood, good, neutral, bad, veryBad), `:14-56` (`GDSkullCavernRules`: unlock item, open hours, luck tiers with labels, facts), `:59-93` (`GDQiFloorTarget`: `Source` :60-61, `Cave` :64-65, `targetFloor`, `dangerous`, `timeLimitDays`, reward), `:97-113` (`GDSkullCavernPlannerConstants`: `isAppEstimate`, `Explosive` :98-99, weights, `cherryEquivalentsPerFloor` by tier), `:116-146` (`GDVolcanoFloor`: `Feature` :117-126, resources, monsters), `:149-187` (`GDVolcanoShopItem`: `Kind` :150-153, `Availability` :156-161, price, currency, limit, chance), `:190-228` (`GDForgeEnchantment`: `Target` :191-197 with `ring-combine`, cost, `innateSet`), `:231-249` (`GDCaveSecretArea`); decoders `Packages/GuideData/Sources/GuideData/PipelineRows.swift:862` (`SkullCavernRulesRow`), `:895`, `:915`, `:936`, `:952`, `:972`, `:993` (to :1004); accessors `PipelineGuideDataLoader.swift:430-463`; order `:624-637` (Qi by `(cave raw, targetFloor, id)`; Volcano floors by floor; shop and Forge by id; areas by `inGameOrder`; the two single-row tables = first row). The Cave Guide's dependencies: `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:479-511` (`caveGuideDeps`). Tests ported: `Packages/GuideData/Tests/GuideDataTests/PipelineGuideDataLoaderTests.swift:648` `testEveryAccessorReturnsEveryJSONRow`, `:666` `testDecodedValues`, `:727` `testReferencesResolve` (class `CaveAreaTablesTests` :638); `Packages/AppShell/Tests/AppShellTests/CaveGuideWiringTests.swift:27` `testTheTablesComeFromTheTypedLoader`, `:67` `testTheDefaultDependenciesCarryTheBundledTables`.

## Scope

- `…/caveguide/CaveAreaTables.kt` (new): `LuckTier` (iOS raw values `veryGood`, `good`, `neutral`, `bad`, `veryBad`; they become persisted flag ids in ASV-572), `SkullCavernRules`, `QiFloorTarget`, `SkullCavernPlannerConstants` (with `Explosive` `cherryBomb` / `bomb` / `megaBomb`), `VolcanoFloor` (with `VolcanoFeature`), `VolcanoShopItem` (kind, availability), `ForgeEnchantment` (with `ForgeTarget`, raw `ring-combine` for `RING_COMBINE`), `CaveSecretArea`, typed through `GuideData.typedTable` with iOS's drop rules and order (`buildings/BuildingsTables.kt` pattern).
- `test/…/caveguide/CaveAreaFixtures.kt` (new): iOS's hand-built cave-area rows (`CaveAreaFixtures.swift:1-26, 31-68`: the planner constants, the distinct-tier constants, Qi targets, Volcano floors, the dwarf shop, Forge rows, secret areas; its `planner` helper :27-30 is ASV-572's), shared by the Skull Cavern (ASV-572) and Volcano (ASV-575) tests.
- `…/caveguide/CaveGuideTables.kt` (new): `CaveGuideTables` (the Mines tables of ASV-560, the seven cave-area tables, the monster rows from `MonstersTables`, the item graph for names) and `CaveGuideTables.of(guideData)`, the one loader every Cave Guide model takes (iOS builds one `CaveGuideFeatureDependencies` from one loader).

## Out of scope

- Progress and planners (ASV-562 onward). The dwarf shop text (ASV-576).

**Files:** new `…/caveguide/{CaveAreaTables,CaveGuideTables}.kt`; tests `test/…/caveguide/{CaveAreaTablesTest,CaveGuideTablesTest,CaveAreaFixtures}.kt` (new). About 490 lines.

## Acceptance criteria

- [ ] `CaveAreaTablesTest.everyAccessorReturnsEveryJsonRow`: one rules row, one planner-constants row, 4 Qi targets, Volcano floors exactly 1…10, 10 shop items, 26 Forge entries, 7 secret areas; each count equals its asset's.
- [ ] `CaveAreaTablesTest.decodedValues`: the Skull Key `(UNSOURCED)SkullKey`, open hours 10:00–17:00 via bus, luck tiers in `LuckTier` order; constants an app estimate with weights cherry 1, bomb 2, mega 4 and per-floor veryGood 2, good 2, neutral 3, bad 4, veryBad 4; Qi ids in order `danger-in-the-deep, qis-challenge, qis-hungry-challenge, skull-cavern-invasion` with iOS's values (floor 25 quest no time limit; invasion Skull Cavern, dangerous, 7 days; danger-in-the-deep Mines floor 120); Volcano floor 5 features `DWARF_SHOP, PARROT_EXIT` and no monsters, floor 9 `CHEST`, floor 10 `FORGE, CALDERA`, floor 1 eight monsters and Cinder Shard `(O)848`; shop `cinderclown-shoes` 100 of `(O)848`, `warp-totem-island-recipe` a recipe until purchased, limit 1, no currency, `super-meal` chance 50; Forge `combined-rings` applies to `RING_COMBINE` for 20 `(O)848`, `efficient` to axe, fishing rod, hoe, pickaxe, watering can, `slime-slayer` innate set 2, five weapon-only entries; areas in order `quarry-mine … dangerous-skull-cavern`, `mutant-bug-lair` named `Mutant Bug Lair`, `sewers` unlocked by `(UNSOURCED)RustyKey`.
- [ ] `CaveAreaTablesTest.referencesResolve`: every Volcano resource, shop item and currency, Forge cost and area unlock item names an `Items` row; every Volcano monster a `Monsters` row; the Skull Key resolves.
- [ ] `CaveGuideTablesTest.theTablesComeFromTheTypedLoader`: over a `GuideData` built on an empty `GuideDataSource` (`guidedata/GuideData.kt:68`, constructor `source`), every table of `CaveGuideTables.of` is empty or null (the bundled ones are not: the contrast iOS asserts), so no second loader feeds the Cave Guide.
- [ ] `CaveGuideTablesTest.theDefaultDependenciesCarryTheBundledTables`: over the shipped assets every table is non-empty and equals its own typed loader's rows.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Re-budgeted: about 680 iOS lines (`GDCaveAreas.swift` 249, `PipelineRows.swift:862-1004` 143, loader about 40, `CaveAreaTablesTests` 109, two wiring cases about 70, `CaveAreaFixtures.swift` 64), because the fixtures must land before both the Skull and the Volcano lanes, and the decoders and row types are mechanical and splitting the seven tables across two tickets would make two tickets edit `CaveGuideTables.kt`. | Budget rule; one owner per file. |
| The two `CaveGuideWiringTests` cases are ported here as tests of `CaveGuideTables.of`: Android has no coordinator; the one loader the screens call is that function. The shipped tables come from `GuideDataTestFiles.guideData()` (as `BuildingsTablesTest` does). | iOS asserts the dependencies come from the injected loader. |
| `LuckTier` raw values are iOS's exact strings. | They are persisted as `luck.<tier>` (ASV-572). |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
