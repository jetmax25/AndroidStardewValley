# ASV-312: Type the five equipment tables, store owned flags, and port the equipment catalog

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Equipment (+ compare weapons)
**iOS reference (at `034ccf35`):** `Packages/GuideData/Sources/GuideData/GDEquipment.swift:22-67` (rows and sources: text, kind, shopID, floor, floors, remixedOnly, islandOnly; island-only = every source on the island), `PipelineGuideDataLoader.swift:235-255`; `Packages/EquipmentFeature/Sources/EquipmentFeature/EquipmentRows.swift:8-24` (collections weapons, rings, boots, hats, trinkets; list id `equipment.<raw>`; placeholders "Search weapons" …), 91-92 and 169-172 (badges "Ginger Island", "After Combat Mastery"), 106-126 and 221-229 (row subtitles), 151-167 (doable now: trinkets need `mastery`/`combat`; island-only rows need Ginger Island; others ungated; relevant = doable or owned; toggleable = doable, ungated or owned), 185-189 ("N / M owned"), 202-209 (weapon sections Swords / Daggers / Clubs / Slingshots); `EquipmentProgress.swift:9-34` (`equipmentOwned`, id = row slug; reads `mastery`/`combat`); `EquipmentFeature.swift:127-134` (`rowID(forItem:)`: weapons, rings, boots, hats, trinkets); `ProgressScope.swift:48, 55`; tests `EquipmentViewModelTests.swift`.

## Scope

Under `…/equipment/` (new package):

- `EquipmentRows.kt`: `WeaponRow` (id, itemId, unresolvedName, order, `type` → kind, level, damageMin/Max, critChance, speed, defense, knockback, critPower, precision?, special, sources), `RingRow` (effect, stats), `BootsRow` (defense, immunity), `HatRow`, `TrinketRow` (reforgeStat, maxStat), `EquipmentSource`, via `typedTable` (`Weapons` 62, `Rings` 29, `Boots` 17, `Hats` 117, `Trinkets` 8).
- `EquipmentProgress.kt`: `DOMAIN = "equipmentOwned"` (per-player; test on `ProgressScope.of`), owned by row slug, toggle = check-off; reads `mastery`/`combat` (ASV-305's domain name; this ticket reads the raw domain and does not import `skills/`).
- `EquipmentCatalog.kt`: `EquipmentCollection` (raw names, list ids, placeholders, titles), entries per collection with name (item graph name else `unresolvedName`), subtitle, section, badge, doable / relevant / toggleable, owned count "N / M owned"; `rowId(forItem)`; hats' "Reward for" achievements from `Achievements.json`'s `rewardHatItemIds` (read the table untyped or via a local row; ASV-310's row is not a dependency).

## Out of scope

- Models of the root, list and page (ASV-313); comparison (ASV-314); screens. Desert, mine-depth and achievement-locked gating (iOS records it as a known limit, `EquipmentRows.swift:151-152`).

## Acceptance criteria

- [ ] `EquipmentCatalogTest`: ports `testListIDsAndPlaceholdersAreTheFrozenOnes`, `testTheBoxStoresTheOwnedFlagUnderTheRowsOwnSlug`, `testOwnedFlagsOnFarmAAreAbsentOnFarmB`, `testTheRootSaysOwnedOverTotalPerCollection`, `testIslandOnlyWeaponIsRelevantOnlyWithGingerIslandUnlocked`, `testTrinketsAreRelevantOnlyAfterCombatMastery`, `testAnOwnedRowStaysVisibleAndUntickable` (cite names); `rowId(forItem = "(W)4") == "galaxy-sword"`; Galaxy Sword's subtitle "Sword · Level 13 · 60–80 damage" (or the table's figures).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/equipment/{EquipmentRows,EquipmentProgress,EquipmentCatalog}.kt` (new); tests under `test/…/equipment/`. About 500 lines.
