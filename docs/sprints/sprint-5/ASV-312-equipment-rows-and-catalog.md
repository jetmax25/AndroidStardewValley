# ASV-312: Type the five equipment tables, store owned flags, and port the equipment catalog

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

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

- [x] `EquipmentCatalogTest`: ports `testListIDsAndPlaceholdersAreTheFrozenOnes`, `testTheBoxStoresTheOwnedFlagUnderTheRowsOwnSlug`, `testOwnedFlagsOnFarmAAreAbsentOnFarmB`, `testTheRootSaysOwnedOverTotalPerCollection`, `testIslandOnlyWeaponIsRelevantOnlyWithGingerIslandUnlocked`, `testTrinketsAreRelevantOnlyAfterCombatMastery`, `testAnOwnedRowStaysVisibleAndUntickable` (cite names); `rowId(forItem = "(W)4") == "galaxy-sword"`; Galaxy Sword's subtitle "Sword · Level 13 · 60–80 damage" (or the table's figures).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| `EquipmentCatalog` is pure: rows, badges and boxes take an `EquipmentFarmState` (owned ids, `combat` mastery, Ginger Island) instead of reading the store, and `EquipmentProgress` exposes the flows (`ownedIds`, `hasCombatMastery`) | iOS reads the store synchronously; on Android ASV-313's source combines the flows and recomputes, so the catalog stays testable without a database |
| The shared row interface is `EquipmentTableRow` (iOS `GDEquipmentRow`); `EquipmentRow` is the list row (iOS `EquipmentRow`) | keeps iOS's list-row name for ASV-313 |
| Weapon field `kind` (JSON `type`), decoded through a `*Json` DTO with iOS's drop rules (unknown kind/stat/unit, not exactly one of `itemId` / `unresolvedName`) | iOS `PipelineRows.swift:1884-2028`; same pattern as `ExtrasTables` |
| Achievements read through a local `AchievementJson` (id, name, inGameOrder, rewardHatItemIds), sorted by `inGameOrder`; no achievement row is dropped | ticket: ASV-310's row is not a dependency; iOS sorts by `inGameOrder` (`PipelineGuideDataLoader.swift:733-734`); every bundled row decodes |
| `damageText` lives in the catalog companion (iOS `WeaponComparison.text(.damage)`) | the summary needs it; ASV-314 ports the rest of `WeaponComparison` and may point at it |
| The iOS tests' list-level asserts (`visibleRows`, "a tap on an untoggleable row writes nothing", `checkOffs`) are asserted here as `relevantNow` / `isToggleable` / the stored row; the list model's behaviour is ASV-313's | this ticket has no list model |
| Tests run on the bundled tables (62 weapons) instead of iOS's five-weapon fixture, so the root line is "0 / 62 owned" and Galaxy Sword is "Level 13" | ticket: "or the table's figures" |

## Close-out

Done. Files: `…/equipment/{EquipmentRows,EquipmentProgress,EquipmentCatalog}.kt` (new); tests `test/…/equipment/{EquipmentCatalogTest,EquipmentRowsTest}.kt` (13 cases, all green). Planned: `…/equipment/{EquipmentRows,EquipmentProgress,EquipmentCatalog}.kt` (new); tests under `test/…/equipment/`. About 500 lines.
