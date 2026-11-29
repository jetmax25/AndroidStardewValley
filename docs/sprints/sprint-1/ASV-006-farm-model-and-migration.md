# ASV-006: Store farms and tracker progress like iOS and migrate saved checklists

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-003, ASV-008 |

**Parity row:** `docs/parity/MATRIX.md` → Farm model, per-farm trackers, migration (decision D10)
**iOS reference (at `034ccf35`):** `Packages/FarmStorage/Sources/FarmStorage/` (`FarmContext.swift`, `TrackerProgress.swift`, `CoopPlayers.swift`, `ProgressScope.swift`), `StardewValleyGuide/StardewValleyGuide/SwiftData/SDModels.swift:329-359` (`SDTrackerEntry`, the live V4 row), `SDSchemaVersions.swift` ~627-671 (roster)

## Scope

Today: Room v4 (`database/StardewDatabase.kt`, `exportSchema = false`, no v4 schema JSON exists), one table `Farm`, current farm id in SharedPreferences `SELECTED_FARM_ID`, an existing class named `FarmRepository`.

- Room v5 with `exportSchema = true`, schemas committed under `app/schemas/`, `room-testing` added:
  - `Farm` table keeps its name and columns, adds the iOS `FarmContext` fields it lacks (`farmType` already exists): day, season, year, route (CC/Joja), remixedBundles, gingerIslandUnlocked, playerCount, enabledPacks. The old comma-joined columns stay readable until cut-over (S9) but are no longer written.
  - `tracker_progress` copies the live iOS V4 row `SDTrackerEntry` (`SDModels.swift:329-359`): `farmId` (Android's farm key, iOS `farmKey`), `domain`, `entityId`, `completed` (bool), `intValue` (nullable), `textValue` (nullable), `updatedAt` (nullable), `playerId`, `uuid`. Domains and entity ids for migrated checklists are ASV-008's table.
  - Deviation (record it): `playerId` is stored as `""` (not NULL) for the host's or a shared row, because SQLite unique indexes treat NULLs as distinct and upserts would duplicate host rows. Unique index on (`farmId`, `domain`, `entityId`, `playerId`). Shared vs per-player per domain is decided in code from `ProgressScope.swift`, not stored.
  - Co-op roster follows iOS: the host is derived, never stored; farmhands are tracker rows as `CoopPlayers.swift` / `SDSchemaVersions.swift` ~627-671 describe. No separate `players` table. Shared vs per-player per tracker follows `ProgressScope.swift`.
- Migration 4→5: each v4 farm keeps its id and name; its three checklist columns are parsed with `V4IdParser` and mapped with `v4_id_map.json` (ASV-008) into `tracker_progress` rows (`completed = true`, `playerId = ""`). Any id or leftover piece not in the map goes to a `legacy_unmapped` table with farm id and column, and is logged — never dropped.
- Migrated rows use `playerId = ""` (host); the host is derived, as on iOS. Remixed mode, the Joja route and slot choices are not inferred in this ticket (a later sprint's farm-settings work decides how they're shown).
- Old screens keep working through an adapter: the existing repositories read/write `tracker_progress` for their checklists. No old screen's behaviour changes, with one scoped exception: an old `Remix:` bundle that iOS treats as a standard bundle shares check state with its standard copy (ASV-008), so checking one shows as checked in both; nothing becomes unchecked (D10 holds). `SELECTED_FARM_ID` stays the current-farm source.
- New `FarmStore` (Kotlin Flow) for the new UI — named to avoid the existing `FarmRepository`: list farms, current farm, update context, read/write progress per tracker with the three slots.

## Out of scope

- Any new screen (farm settings UI is S6). Co-op UI. Content-pack merging.

## Acceptance criteria

- [x] Migration test (`MigrationTestHelper` on the ASV-008 `--seed-db` database, copied into test resources): farm 1 (every v4 id, comma ids fragmented) migrates, for **each** of the three historic seed shapes, to rows whose distinct `(domain, entityId)` keys equal the ASV-008 map exactly; ids in `unmappable` land in `legacy_unmapped`.
- [x] Test: writing the same host row twice leaves one row (unique index with `playerId = ""`).
- [x] Two-farm test: each farm's progress stays on its own farm id.
- [x] Unit test: checking an item in an old screen's repository is visible through `FarmStore` and vice versa.
- [x] Unit test: int and text slots round-trip.
- [x] `app/schemas/.../5.json` committed.
- [x] Validate command green; CI green. (Validate: Close-out. CI: PR #43, `build` pass, run 46302054016.)

## Stated for the review (plan jury and ASV-008 review)

**`Farm` columns (DB v5).** Kept as they were: `name`, `farmType`, `communityCenterItems`, `fishes`, `museumItems`, `id`. The three comma-joined columns are read by nothing after the migration and never written again (`FarmDao.insertFarm` inserts `''`; the old screens' update writes only `name` and `farmType`). Added, with the defaults of iOS `FarmContext.newFarmDefault` (the same defaults fill existing rows in 4 -> 5):

| Column | Type | Default | iOS |
|---|---|---|---|
| `day` | INTEGER NOT NULL | `1` | `day` (clamped 1…28) |
| `season` | TEXT NOT NULL | `'spring'` | `GDSeason` raw value |
| `year` | INTEGER NOT NULL | `1` | `year` (≥ 1) |
| `route` | TEXT NOT NULL | `'communityCenter'` | `FarmRoute` raw value (`communityCenter` / `joja`) |
| `remixedBundles` | INTEGER NOT NULL | `0` | `remixedBundles` |
| `gingerIslandUnlocked` | INTEGER NOT NULL | `0` | `gingerIslandUnlocked` |
| `playerCount` | INTEGER NOT NULL | `1` | `playerCount` (clamped 1…8) |
| `enabledPacks` | TEXT NOT NULL | `'[]'` | `[String]`, stored as a JSON array (never comma-joined) |

`farmType` stays the old column and Android `FarmType` names (`Standard`, `Four Corners` …).

**Where `uuid` comes from.** `tracker_progress.uuid` is `java.util.UUID.randomUUID().toString()`, made when a row is first inserted: per row by the 4 -> 5 migration, or by `TrackerProgressDao.writeSlots` for a new row. An update keeps the row's uuid; a row whose three slots end empty is deleted (iOS `SDTrackerEntry.uuid` / `isEmpty`). Farms get no uuid in this ticket (not in the Scope's column list; the host id is `playerId = ""`).

**How the `Migration` gets the asset map.** `Migration4To5(idMap: () -> V4IdMap)` takes a function, called once inside `migrate`. `StardewDatabase.build(context)` passes `{ V4IdMap.fromAssets(appContext) }` (reads `assets/migration/v4_id_map.json` with the application context Room is built with), so the asset is read only when an upgrade runs. Tests pass the same function or a map loaded in the test.

**Merged copies (accepted behaviour).** "Nothing becomes unchecked" holds at the migration. After it, the 94 old `Remix:` item ids of the 22 bundles iOS treats as standard share one row with their standard copy (ASV-008): checking either copy in the old screens shows both checked, and **unchecking either copy clears both**. Accepted: it is the iOS behaviour (one check state per item) and it never loses a check the player did not undo. Tested in `LegacyChecklistAdapterTest.mergedRemixCopiesShareOneCheckState`.

**`remixedBundles` is not set from the migrated rows.** The old app showed every bundle at once, with the `Remix:` bundles as an extra "Remixed Options" room, so a checked remixed-only item does not show that the save uses remixed bundles (players checked both rooms), and turning remixed on would hide standard bundles in the new UI. The Scope also says remixed mode is not inferred here; S6 farm settings decides how it is shown. The rows are kept either way (`ccRemixed` and `ccStandard`), so nothing is lost when the player turns it on.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Old screens' adapter `farm.LegacyChecklistAdapter`, used only by `FarmRepository`. Read: a completed host row shows as every v4 id with its key except a pre-3->4 spelling whose renamed id has the same key (`V4IdMap.displayIds`); a `legacy_unmapped` row shows as its id. Write: `stage` (caller's thread) finds what changed since the last stage and checks/unchecks every id of that key in the farm's own sets; `persist` (io thread) writes the key-level difference between the last persisted and the latest staged state, in one transaction. | Sibling ids are changed on the thread that owns the sets (no set is mutated from the io thread while a list binds it). Writing the latest staged state keeps the old "last write wins" behaviour when Rx jobs run out of order. Only keys an old screen changed are written, so a row the new UI wrote is never cleared by a stale old screen (tested). Pre-3->4 spellings are hidden so the Museum's `getCompletedItemsCount` never counts one book twice. |
| Ids with no key (bare v1.0/1.0.1 Community Center names, unknown ids, `unmappable`) checked in an old screen are stored in `legacy_unmapped` and read back from it; unchecking deletes the row. | "Never dropped" must also hold after the migration; `CommunityCenterFragment` still filters on bare names (`contains(item.name)`), so they keep working. |
| Old screens see a `FarmStore` write the next time `FarmRepository` loads farms from the database (process start), not live. | `FarmRepository` already caches farms for the process; re-reading under the old screens could clobber a check not yet persisted. The new UI is debug-only until the cut-over (D11). |
| DB v3 seeds hold every v4 id except the `Remix:` and Joja bundles' (322 keys); farm 2 uses pre-3->4 spellings. | Those bundles (`c11247c`) and the 3 -> 4 migration (`bbee0d9`) are newer than the last release (v1.3.4, DB v3), so no real v3 install holds them. Running 3 -> 4 on a `Remix: Adventurers Bundle` id would rename it to an id the map lacks; no released install can have one. |
| v3 seeds use the v4 identity hash in `room_master_table`. | DB v3 had the same `Farm` table, and Room does not check the stored hash when it upgrades (`RoomOpenHelper.onUpgrade` migrates, validates the tables, then writes the new hash). |
| Seeds are committed as `app/src/test/resources/migration/seed{,.v1_1,.v1_0}{,.v3}.db`, written by a plain `python3 tools/build_v4_id_map.py` run; `--check` rebuilds them in a temp folder and compares content (schema, rows, `user_version`), not bytes. | JVM tests cannot run Python. SQLite writes its own library version into the file header, so a byte compare would fail between the Mac and CI. |
| Room schemas are added to **debug** assets (`sourceSets.debug.assets`), not `test`. | `MigrationTestHelper` reads schemas from the app's assets; under Robolectric a `test` assets folder is not merged (tried: "Cannot find the schema file"). Release builds are unchanged; the debug APK gains one ~10 KB JSON. |
| `tracker_progress` has an autoincrement `id` primary key besides the unique index; `updatedAt` is epoch milliseconds, null for migrated rows. | Room needs a primary key (iOS rows have none); iOS treats rows from before `updatedAt` existed as null / oldest. |
| Slot writes read the row and then insert / update / delete it inside one `@Transaction` (`TrackerProgressDao.writeSlots`), not `INSERT … ON CONFLICT DO UPDATE`. | minSdk 29 ships SQLite 3.22, which has no UPSERT (3.24+). |
| `ProgressScope` ports the iOS table and adds Android's own domains: `ccStandard`, `museum` shared; `fish` per-player (iOS keeps fish caught in the per-player `SDFarm.fishNames` column). A shared domain always uses the host row. Co-op roster: domain `coopPlayer` constant only; no roster code (co-op UI is out of scope). | Scope: "shared vs per-player per domain is decided in code from `ProgressScope.swift`". |
| `FarmDao` is now an abstract class: the old screens' `updateFarm` writes only `name` and `farmType`; `deleteFarm` also deletes the farm's `tracker_progress` and `legacy_unmapped` rows in one transaction (no foreign key). | The edit dialog builds a new `Farm` with default context values, which must not reset the context; iOS deletes a farm's tracker entries explicitly too. |

## Close-out

- Files: `database/` `StardewDatabase.kt` (v5, `exportSchema = true`), `Migration4To5.kt`, `Migrations.kt`, `TrackerProgressEntry.kt` (`tracker_progress`, `legacy_unmapped`), `TrackerProgressDao.kt`, `FarmDao.kt`, `Converters.kt`; `models/Farm.kt`; `migration/V4IdMap.kt`; `farm/` `FarmContext.kt`, `ProgressScope.kt`, `LegacyChecklistAdapter.kt`, `FarmStore.kt`; `repositories/FarmRepository.kt`; dagger modules; `app/schemas/com.pickledgames.stardewvalleyguide.database.StardewDatabase/5.json`; `tools/build_v4_id_map.py` (v3 seeds, committed seeds, `--check` covers them); `app/src/test/resources/migration/*.db` (6 seeds); `app/build.gradle` (`room.schemaLocation`, `room-testing`, `kotlinx-coroutines-test`); CI, `sprint-config.json` and `PROCESS.md` run `python3 tools/build_v4_id_map.py --check`.
- Tests: `database/Migration4To5Test` (3), `farm/FarmStoreTest` (6), `farm/LegacyChecklistAdapterTest` (4).
- Migration evidence (`Migration4To5Test.everySeedMigratesToExactlyTheMapsKeys` output, every seed through `MigrationTestHelper.runMigrationsAndValidate(…, 5, …)`):
  - `seed.db`, `seed.v1_1.db`, `seed.v1_0.db`: `user_version 4 -> 5, farm 1 435 keys (map: 435), farm 2 9 keys, legacy_unmapped 0`
  - `seed.v3.db`, `seed.v1_1.v3.db`, `seed.v1_0.v3.db`: `user_version 3 -> 5, farm 1 322 keys (map: 435), farm 2 9 keys, legacy_unmapped 0`
  - Same test: one row per key, `completed = 1`, `playerId = ''`, distinct uuids, farm ids/names kept, old columns unchanged (after 3 -> 4's renames), context = iOS defaults. `emptyAndBlankColumnsWriteNothingAndBareNamesAreKept`: `''`, `'   '` and `','` columns write no row anywhere; bare `Parsnip`, `Wood` land in `legacy_unmapped`. `theAppsOwnBuilderUpgradesAV3Install`: `StardewDatabase.build` (asset map from the context) upgrades `seed.v3.db` to v5.
- Box 2: `FarmStoreTest.writingTheSameHostRowTwiceLeavesOneRow`. Box 3: `FarmStoreTest.eachFarmsProgressStaysOnItsOwnFarm`, `LegacyChecklistAdapterTest.renamingADeletingAndAddingFarmsKeepProgressOnItsFarm`. Box 4: `LegacyChecklistAdapterTest.checkingAnItemInAnOldScreenIsSeenByFarmStoreAndBack`. Box 5: `FarmStoreTest.intAndTextSlotsRoundTripAndClearIndependently`. Old repositories: `LegacyChecklistAdapterTest.everyV4IdAndUnmappableIdsAreReadAndWrittenThroughTheOldRepository` checks and unchecks each of the 558 v4 ids, every `unmappable` entry (none today) and 5 ids with no key (bare `Parsnip`, `2,500g`, unknown ids) one at a time, with a restart between, then all at once.
- `python3 tools/build_v4_id_map.py --check` → `v4 id map and seed databases up to date`, exit 0; after `UPDATE Farm SET name='x'` in `seed.v3.db` → `stale: app/src/test/resources/migration/seed.v3.db`, exit 1 (restored).
- Validate command: `BUILD SUCCESSFUL` (73 unit tests, 0 failed; lint baseline unchanged), `Reference data ok. 830 image names checked, 0 use the placeholder.`, `placeholders 0 / missing 0`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`.
