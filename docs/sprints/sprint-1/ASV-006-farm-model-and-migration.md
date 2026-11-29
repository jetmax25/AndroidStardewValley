# ASV-006: Model farms and tracker progress like iOS and migrate saved checklists

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-003, ASV-004 |

**Parity row:** `docs/parity/MATRIX.md` → Farm model, per-farm trackers, migration (decision D10)
**iOS reference (at `034ccf35`):** `Packages/FarmStorage/Sources/FarmStorage/` (`FarmContext.swift`, `TrackerProgress.swift`, `CoopPlayers.swift`, `ProgressScope.swift`), `StardewValleyGuide/StardewValleyGuide/SwiftData/SDSchemaVersions.swift`

## Scope

- Room v5 (`exportSchema = true`, schemas committed under `app/schemas/`, `room-testing` for migration tests):
  - `farms`: existing columns + iOS FarmContext fields: day, season, year, farmType, route (CC/Joja), remixedBundles, gingerIslandUnlocked, playerCount, enabledPacks.
  - `players`: per farm, iOS `PlayerRecord` shape; every farm gets a host player.
  - `tracker_progress`: (farmId, playerId nullable for shared, trackerId, itemId, state, updatedAt), with the iOS `ProgressScope` table deciding shared vs per-player per tracker.
- Migration 4→5: each v4 farm keeps its id and name; its comma-joined `communityCenterItems`, `fishes`, `museumItems` become `tracker_progress` rows keyed by the iOS qualified ids (via ASV-004's tables). Any v4 id that cannot be mapped is kept in a `legacy_unmapped` table and counted in a log line — never dropped.
- Old screens keep working: they read/write through a repository that now uses `tracker_progress` (adapter on top of the existing repositories). No old screen's behaviour changes.
- `FarmRepository` (Kotlin Flow) for the new UI: list farms, current farm, update context, progress per tracker.

## Out of scope

- Any new screen (farm settings UI is S6). Co-op UI. Content-pack merging.

## Acceptance criteria

- [ ] Room `MigrationTestHelper` test: a v4 DB with 2 farms and real ids from every checklist migrates to v5 with identical checked items (asserted per item), and an unmappable id lands in `legacy_unmapped`.
- [ ] Unit test: checking an item in an old screen's repository is visible in `FarmRepository` progress and vice versa.
- [ ] `app/schemas/.../5.json` committed.
- [ ] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out
