# ASV-006: Store farms and tracker progress like iOS and migrate saved checklists

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-003, ASV-008 |

**Parity row:** `docs/parity/MATRIX.md` → Farm model, per-farm trackers, migration (decision D10)
**iOS reference (at `034ccf35`):** `Packages/FarmStorage/Sources/FarmStorage/` (`FarmContext.swift`, `TrackerProgress.swift`, `CoopPlayers.swift`, `ProgressScope.swift`), `StardewValleyGuide/StardewValleyGuide/SwiftData/SDModels.swift:329-359` (`SDTrackerEntry`, the live V4 row), `SDSchemaVersions.swift` ~627-671 (roster)

## Scope

Today: Room v4 (`database/StardewDatabase.kt`, `exportSchema = false`, no v4 schema JSON exists), one table `Farm`, current farm id in SharedPreferences `SELECTED_FARM_ID`, an existing class named `FarmRepository`.

- Room v5 with `exportSchema = true`, schemas committed under `app/schemas/`, `room-testing` added:
  - `Farm` table keeps its name and columns, adds the iOS `FarmContext` fields: day, season, year, farmType, route (CC/Joja), remixedBundles, gingerIslandUnlocked, playerCount, enabledPacks. The old comma-joined columns stay readable until cut-over (S9) but are no longer written.
  - `tracker_progress` copies the live iOS V4 row `SDTrackerEntry` (`SDModels.swift:329-359`): `farmId` (Android's farm key, iOS `farmKey`), `domain`, `entityId`, `completed` (bool), `intValue` (nullable), `textValue` (nullable), `updatedAt` (nullable), `playerId`, `uuid`. Domains and entity ids for migrated checklists are ASV-008's table.
  - Deviation (record it): `playerId` is stored as `""` (not NULL) for the host's or a shared row, because SQLite unique indexes treat NULLs as distinct and upserts would duplicate host rows. Unique index on (`farmId`, `domain`, `entityId`, `playerId`). Shared vs per-player per domain is decided in code from `ProgressScope.swift`, not stored.
  - Co-op roster follows iOS: the host is derived, never stored; farmhands are tracker rows as `CoopPlayers.swift` / `SDSchemaVersions.swift` ~627-671 describe. No separate `players` table. Shared vs per-player per tracker follows `ProgressScope.swift`.
- Migration 4→5: each v4 farm keeps its id and name; its three checklist columns are parsed with `V4IdParser` and mapped with `v4_id_map.json` (ASV-008) into `tracker_progress` rows (`completed = true`, `playerId = ""`). Any id or leftover piece not in the map goes to a `legacy_unmapped` table with farm id and column, and is logged — never dropped.
- Old screens keep working through an adapter: the existing repositories read/write `tracker_progress` for their checklists. No old screen's behaviour changes. `SELECTED_FARM_ID` stays the current-farm source.
- New `FarmStore` (Kotlin Flow) for the new UI — named to avoid the existing `FarmRepository`: list farms, current farm, update context, read/write progress per tracker with the three slots.

## Out of scope

- Any new screen (farm settings UI is S6). Co-op UI. Content-pack merging.

## Acceptance criteria

- [ ] Migration test (`MigrationTestHelper` on the ASV-008 `--seed-db` database, copied into test resources): farm 1 (every v4 id, comma ids fragmented) migrates to rows whose count and `(domain, entityId)` keys equal the ASV-008 map exactly; ids in `unmappable` land in `legacy_unmapped`.
- [ ] Test: writing the same host row twice leaves one row (unique index with `playerId = ""`).
- [ ] Two-farm test: each farm's progress stays on its own farm id.
- [ ] Unit test: checking an item in an old screen's repository is visible through `FarmStore` and vice versa.
- [ ] Unit test: int and text slots round-trip.
- [ ] `app/schemas/.../5.json` committed.
- [ ] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out
