# ASV-560: Type the Mines floor, guild shop, prep and rules tables

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | data | — |

**Parity row:** `docs/parity/MATRIX.md` → Cave guide
**iOS reference (at `034ccf35`):** fixtures `Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/Fixtures.swift:1-57`; `Packages/GuideData/Sources/GuideData/GDMines.swift:12-77` (`GDMineFloor`: `Band` earth / frozen / lava / bottom :13-15, `SpecialFloor` infested / slimeInfested / mushroom / quarry :17-26, `Treasure` itemID + note, ores, gems, geodes, forage, `monsterIDs`, `dangerousMonsterIDs`, `isElevatorStop`, `subTheme`, `possibleSpecialFloors`), `:80-99` (`GDGuildShopUnlock`: `Category` :81-82, price, `unlockFloor`, itemID), `:102-121` (`GDMinePrepCategory`: `Kind` :103-104, `itemIDs`, `inGameOrder`), `:124-150` (`GDMinesRules`: `OpenDate` season / day / year, `elevatorInterval`, `floorCount`, `dangerousModeSources`); decoders `Packages/GuideData/Sources/GuideData/PipelineRows.swift:772` (`MineFloorRow`), `:808` (`GuildShopUnlockRow`), `:823` (`MinePrepCategoryRow`), `:838` (`MinesRulesRow`, to :861); accessors `Packages/GuideData/Sources/GuideData/PipelineGuideDataLoader.swift:408-428`; order and drop rules `:613-622` (floors by `floor`; guild by `(unlockFloor, id)`; prep by `inGameOrder`; rules = first row; `compactMap(\.dto)` drops a row that does not decode). Tests ported: `Packages/GuideData/Tests/GuideDataTests/PipelineGuideDataLoaderTests.swift:568` `testEveryAccessorReturnsEveryJSONRow`, `:580` `testDecodedValues`, `:615` `testReferencesResolve` (class `MineTablesTests` :558).

## Scope

- `…/caveguide/MinesTables.kt` (new): `MineFloor` (with `MineBand`, `MineSpecialFloor`, `MineTreasure`), `GuildShopUnlock` (with `GuildShopCategory`), `MinePrepCategory` (with `MinePrepKind`), `MinesRules` (with `MinesOpenDate`), each typed from its asset (`MineFloors`, `GuildShopUnlocks`, `MinePrepItems`, `MinesRules`) through `GuideData.typedTable`, following `buildings/BuildingsTables.kt` (an enum's `fromRaw`, a row whose enum or required field does not parse is dropped, as iOS's `compactMap(\.dto)`), in iOS's order. `MinesTables.of(guideData)` returns the four (`rules` null when the table is missing or empty, as iOS's optional).
- `test/…/caveguide/MinesFixtures.kt` (new): iOS's hand-built fixture tables (`Fixtures.swift:1-57`: floors 1–120 with an elevator every 5th floor and a chest every 10th, the eleven guild unlocks, the rules opening Spring 5 year 1), shared by every later Mines test (ASV-563 adds the `planner(...)` helper beside its own test).
- No progress, no model: data only.

## Out of scope

- The Skull Cavern, Volcano, Forge and secret-area tables (ASV-561). The monster table is already typed (`monsters/MonstersRows.kt`); items come from `GuideData.itemGraph()`.

**Files:** new `…/caveguide/MinesTables.kt`; tests `test/…/caveguide/{MinesTablesTest,MinesFixtures}.kt` (new). About 400 lines.

## Acceptance criteria

- [x] `MinesTablesTest.everyAccessorReturnsEveryJsonRow`: floor numbers are exactly 1…120, 35 guild unlocks, 6 prep categories, one rules row; each count equals the asset's row count. *Evidence: passes; killed by the floors-unsorted, frozen-raw and slingshot-raw mutations.*
- [x] `MinesTablesTest.decodedValues`: elevator stops are every fifth floor 5…120; the first floor with Gold Ore `(O)384` is 81; floor 41 is `FROZEN`, sub-theme `Frozen Earth`, monsters `frost-jelly, frost-bat, dust-sprite`; floor 12's special floors `INFESTED, SLIME_INFESTED, QUARRY`, floor 81's `MUSHROOM`; floor 40's treasure `(W)32`, floor 10's has a note, floor 120 is `BOTTOM` with `(UNSOURCED)SkullKey`; 11 treasures; the first guild unlock floor is 0; `lava-katana` costs 25000 at floor 120, a `WEAPON`; `master-slingshot` is `SLINGSHOT`, `space-boots` `BOOTS`; prep ids in order `food, healing, bombs, staircases, weapon, other`; rules open Spring 5 year 1, elevator interval 5, 120 floors, 2 dangerous-mode sources. *Evidence: passes; killed by all nine mutations (special floors reversed, guild by descending floor, prep unsorted, open day and year swapped, among others).*
- [x] `MinesTablesTest.referencesResolve`: every floor item (ores, gems, geodes, forage, treasure), guild item and prep item names an `Items` row; every monster id names a `Monsters` row. *Evidence: passes; killed by the treasure-id-prefixed and monsters-from-geodes mutations.*
- [x] Validate command green (`.claude/sprint-config.json`). *Evidence: `assembleDebug lintDebug performanceTest` BUILD SUCCESSFUL; `testDebugUnitTest verifyRoborazziDebug` 410 classes, 4035 tests, 1 failure in the unrelated `ShowOnMapWiringTest.theItemFocusIsReadOncePerFarmId` (`ComparisonFailure at ShowOnMapWiringTest.kt:219`, under load), 5/5 when rerun alone; the four Python checks ok. CI on the PR is the green run of record.*

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 410 iOS lines: `GDMines.swift` 150, `PipelineRows.swift:772-861` 90, loader accessors and order about 30, `MineTablesTests` 79, `Fixtures.swift` 57 (its `planner` helper, :58-61, is ASV-563's). | Budget (about 500). |
| The fixtures land with the tables, not with the planner, so ASV-566 and ASV-568 use them without waiting for ASV-563. | Parallel lanes; iOS's `Fixtures` enum is shared by five test files. |
| The tables live in the feature package (`caveguide/`), not `guidedata/`. | Sprint-6 pattern (`buildings/BuildingsTables.kt`). |
| `MinesTablesTest` reads the shipped assets, as iOS reads the shipped JSON. | iOS tests run over the real tables. |
| Field names follow iOS in Kotlin case: `MineFloor.monsterIds` / `dangerousMonsterIds` (iOS `monsterIDs`), `MineTreasure.itemId`, `GuildShopUnlock.itemId`, `MinePrepCategory.itemIds`; `MinesTables` holds `floors`, `guildShop`, `prep`, `rules`. Item ids stay `String` (no `GDItemID` type on Android). | One name per concept for ASV-561, 563, 566, 568. |
| `MinesOpenDate.season` is `farm.Season`; an unknown season drops the rules row (iOS `GDSeason(rawValue:)` nil), not `Season.fromRaw`, which defaults to spring. | D1: iOS returns nil rules. |
| Rules: only the first row is read (iOS `rows.first?.dto`); a missing `MinesRules.json` (`FileNotFoundException`) or one that does not decode (`JsonDataException`, e.g. a row without its required `id`, as iOS `MinesRulesRow.id` at `PipelineRows.swift:845`) is null rules, as iOS's nil table; the floors, guild and prep files throw when missing or undecodable (the `BuildingsTables` convention). | Ticket Scope; D1; Android `GuideData` convention otherwise. |
| `MinesRulesJson.id` is required and unused, as iOS (review N3). | D1. |
| iOS's `loadErrors.isEmpty` assertion is not ported. | Android has no load-error list: a bad file throws, which fails every test. |
| `MinesFixtures` is an `object` with iOS's `copper`, `iron`, `quartz` as `COPPER`, `IRON`, `QUARTZ`, `band(floor)`, `floors`, `unlock(...)`, `guild`, `rules`; no test in this ticket reads it. | ASV-563 adds `planner(...)`; ASV-566 and 568 read it. |

## Close-out

- **Done.** `caveguide/MinesTables.kt` (new): `MineBand`, `MineSpecialFloor`, `MineTreasure`, `MineFloor`, `GuildShopCategory`, `GuildShopUnlock`, `MinePrepKind`, `MinePrepCategory`, `MinesOpenDate`, `MinesRules`, and `MinesTables.of(guideData)` (floors by `floor`; guild by `(unlockFloor, id)`; prep by `inGameOrder`; rules = first row or null). Tests: `test/…/caveguide/MinesTablesTest.kt` (7 tests: iOS `MineTablesTests`' 3, and 4 over a fixture source: a missing rules file, an unknown season, a rules row without its id, unknown enum values and the guild's id tie), `test/…/caveguide/MinesFixtures.kt` (iOS `Fixtures.swift:1-57`).
- **Evidence.** `MinesTablesTest` 7/7 after review. Validate: `assembleDebug lintDebug performanceTest` BUILD SUCCESSFUL; `testDebugUnitTest verifyRoborazziDebug` 4035 tests, 1 unrelated timing failure (`ShowOnMapWiringTest.theItemFocusIsReadOncePerFarmId`, passes 5/5 alone); `check_reference_data.py`, `check_item_images.py`, `sync_ios_content.py --check`, `build_v4_id_map.py --check` ok.
- **Mutations** (9, each killed; table in the PR body): floors unsorted; `frozen` raw renamed; special floors reversed; guild by descending floor; prep unsorted; open day and year swapped; treasure id prefixed; monsters read from geodes; `slingshot` raw renamed. Review round (5, each killed): guild by `(id, unlockFloor)`; no `FileNotFoundException` catch; the special-floor size check removed; `Season.fromRaw`; no `JsonDataException` catch.
- **For dependent tickets.** ASV-561: `CaveGuideTables` can carry `MinesTables` as is. `MinesTables.of` throws when `MineFloors.json`, `GuildShopUnlocks.json` or `MinePrepItems.json` is missing (only a missing or undecodable `MinesRules.json` is null), so an empty-source test must serve zero-row envelopes for those three (the `fixture` helper of `animals/AnimalRowsTest.kt:104-110`, copied in `MinesTablesTest`). ASV-563: `MinesRules.openDate` is `MinesOpenDate(Season, day, year)`; `rules` may be null (= open). ASV-566 / 568: `MinesFixtures.floors`, `.guild`, `.rules`; prep ids are `MinePrepKind` (`.raw` for persisted `item.<id>` keys is not this ticket's).
- **Left.** Nothing.
