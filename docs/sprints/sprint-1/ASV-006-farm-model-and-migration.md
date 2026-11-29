# ASV-006: Store farms and tracker progress like iOS and migrate saved checklists

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-003, ASV-008 |

**Parity row:** `docs/parity/MATRIX.md` → Farm model, per-farm trackers, migration (decision D10)
**iOS reference (at `034ccf35`):** `Packages/FarmStorage/Sources/FarmStorage/` (`FarmContext.swift`, `TrackerProgress.swift`, `CoopPlayers.swift`, `ProgressScope.swift`), `StardewValleyGuide/StardewValleyGuide/SwiftData/SDSchemaVersions.swift` (V4, esp. ~194-200, ~627-671)

## Scope

Today: Room v4 (`database/StardewDatabase.kt`, `exportSchema = false`, no v4 schema JSON exists), one table `Farm`, current farm id in SharedPreferences `SELECTED_FARM_ID`, an existing class named `FarmRepository`.

- Room v5 with `exportSchema = true`, schemas committed under `app/schemas/`, `room-testing` added:
  - `Farm` table keeps its name and columns, adds the iOS `FarmContext` fields: day, season, year, farmType, route (CC/Joja), remixedBundles, gingerIslandUnlocked, playerCount, enabledPacks. The old comma-joined columns stay readable until cut-over (S9) but are no longer written.
  - `tracker_progress` copies the iOS V4 tracker shape: (farmId, trackerId, itemKey, playerScope) with **three value slots** — `completed` (bool), `intValue`, `textValue` — and `updatedAt`, exactly as `SDSchemaVersions.swift` ~194-200 / `TrackerProgress.swift`.
  - Co-op roster follows iOS: the host is derived, never stored; farmhands are tracker rows as `CoopPlayers.swift` / `SDSchemaVersions.swift` ~627-671 describe. No separate `players` table. Shared vs per-player per tracker follows `ProgressScope.swift`.
- Migration 4→5: each v4 farm keeps its id and name; its three checklist columns are parsed with `V4IdParser` and mapped with `v4_id_map.json` (ASV-008) into `tracker_progress` rows (`completed = true`). Any id not in the map goes to a `legacy_unmapped` table with farm id and column, and is logged — never dropped.
- Old screens keep working through an adapter: the existing repositories read/write `tracker_progress` for their checklists. No old screen's behaviour changes. `SELECTED_FARM_ID` stays the current-farm source.
- New `FarmStore` (Kotlin Flow) for the new UI — named to avoid the existing `FarmRepository`: list farms, current farm, update context, read/write progress per tracker with the three slots.

## Out of scope

- Any new screen (farm settings UI is S6). Co-op UI. Content-pack merging.

## Acceptance criteria

- [ ] Migration test (`MigrationTestHelper`, v4 created from raw SQL matching today's entity since no v4 schema JSON exists): a farm holding **every** v4 id (from `app/src/test/resources/v4_ids_all.txt`) in its three columns migrates to rows whose count and keys equal the ASV-008 map exactly; ids in `unmappable` land in `legacy_unmapped`.
- [ ] Two-farm test: each farm's progress stays on its own farm id.
- [ ] Unit test: checking an item in an old screen's repository is visible through `FarmStore` and vice versa.
- [ ] Unit test: int and text slots round-trip.
- [ ] `app/schemas/.../5.json` committed.
- [ ] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out
