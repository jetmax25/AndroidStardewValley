# ASV-008: Map every saved checklist id to its iOS id

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | data | ASV-004 |

**Parity row:** `docs/parity/MATRIX.md` → Farm model, per-farm trackers, migration (decision D10)
**iOS reference (at `034ccf35`):** `Packages/GuideData/Resources/Bundles.json`, `JojaProjects.json`, `Museum.json`, `Fish.json`, `Items.json`; `StardewValleyGuide/StardewValleyGuide/SwiftData/SDModels.swift:329-359` (`SDTrackerEntry`); `Packages/FarmStorage/Sources/FarmStorage/TrackerProgress.swift:1-4` (CC, Museum and fish keep their own services on iOS); `Packages/AppShell/Sources/AppShell/AppShellCoop.swift:56` and `Packages/AppShell/Tests/AppShellTests/AssistantTodayContextTests.swift:124`, `CommunityCenterJojaWiringTests.swift:76` (the `ccRemixed` / `joja` id formats)

## Scope

The v4 Room `Farm` row stores three checklists as comma-joined strings (`database/Converters.kt:29-36`):

| Column | v4 id format | Source |
|---|---|---|
| `communityCenterItems` | `"$name$bundleName"` (`models/CommunityCenterItem.kt:23`) | `res/raw/community_center.json` |
| `museumItems` | `"$name$collectionName"` (`models/MuseumItem.kt:19`) | `res/raw/artifacts.json`, `minerals.json`, `lost_books.json` |
| `fishes` | fish name | `res/raw/fishes.json` |

Plus the 3→4 renames in `database/ChecklistIdMigration.kt` (an old id may still be present if a v3 DB was never opened after the 3→4 migration ran — treat old ids as aliases).

### Target keys (fixed here; they become persisted names in every user's database)

Android keeps **one** tracker table for everything (ASV-006). iOS keeps CC, Museum and fish in their own services (`TrackerProgress.swift:3-4`), so for those Android defines its own domains. Each entity id is built from the iOS tables, so data stays joinable with iOS content:

| v4 column / kind | Android domain | `entityId` format | Same as iOS? |
|---|---|---|---|
| CC item in a standard bundle | `ccStandard` | `<Bundles.json bundle id>.<itemId ?? item name>`; a second occurrence of the same item in one bundle gets `#2` | Deviation: iOS matches standard rows by `(name, bundleName)`; Android uses the `ccRemixed` id shape for one format across bundles |
| CC item in a remixed bundle | `ccRemixed` | `<bundleId>.<itemId ?? name>` (e.g. `wild-medicine-bundle.(O)304`) | Same as iOS |
| Joja project | `joja` | `JojaProjects.json` id (e.g. `joja-bridge`) | Same as iOS |
| Museum item (artifact, mineral, lost book) | `museum` | `Museum.json` row id | Deviation: iOS matches Museum rows by name |
| Fish | `fish` | `Fish.json` row id (qualified id) | Deviation: iOS keeps a `fishNames` list |

**Standard vs remixed is decided by the iOS bundle's type (`variant` in `Bundles.json`), never by the old Android `Remix:` prefix.** 22 old `Remix:` bundles (94 item ids, incl. the four `Remix: gNNNN` vault bundles) are standard bundles on iOS that iOS reuses in remixed mode with one shared check state (`CommunityCenterViewModel.swift:53-57,69`); they map to `ccStandard`.

The implementer confirms each table and id field against the iOS JSON and records any change to this table under "Decisions taken by agents", before writing the map.

### Work

- `tools/build_v4_id_map.py` (stdlib): enumerates the **full** v4 id universe from the `res/raw` files (every id the app could ever have stored, including the 3→4 old names in `ChecklistIdMigration.kt`) and maps each to `(domain, entityId)` above. Matching is by name, with a committed hand-written alias table `tools/v4_id_aliases.json` for every id whose name differs from iOS (≈59 CC items, 16 bundle names, 4 lost books per the round-2 review).
- Output `app/src/main/assets/migration/v4_id_map.json`: `{v4Column: {v4Id: {domain, entityId}}}` plus an explicit `unmappable` list with a reason per entry (expected: empty; any entry needs a reason a reviewer can check).
- Comma-safe parsing helper `V4IdParser` (Kotlin), because 15 v4 ids contain a comma (Vault bundles, remixed Vault, Joja, "The Fisherman, Act I/II"):
  - Real stored strings are often **already fragmented**: the v4 converter splits on commas into a set on every load and re-joins on save, so a comma id's pieces get separated, reordered or de-duplicated (round-3 review: ~79 % of simulated saves with comma ids).
  - Rule: (1) greedy-match whole known ids; (2) for each comma id not matched whole, recover it if its **unique fragment** (a piece no other id shares — every one of the 15 has one) is among the leftover pieces; (3) any piece still left over is returned as unmapped, never dropped.
- Copy of the id universe into `app/src/test/resources/v4_ids_all.json` (a JSON array per column — some old lost-book names contain a newline, so not one id per line). Tests never read `res/raw` via the tool at test time.
- `--seed-db <out.db>` mode: writes a v4 SQLite database (today's `Farm` table, `user_version` 4, Room's `room_master_table` identity hash of v4) with 2 farms: farm 1 holds every v4 id, its comma-containing ones stored **fragmented** as the v4 converter would leave them after a reload; farm 2 holds a small distinct set. Write one seed per historic `Farm` table shape (installs that began on v1.0, v1.1 and v1.2+ have different column orders; read them from the git history of `models/Farm.kt` and `database/`), each with the real v4 table definition and Room identity hash. Used by ASV-006's tests and the sprint exit demo.

## Out of scope

- The Room schema and the migration itself (ASV-006).

## Acceptance criteria

- [ ] Test: **every** id in `v4_ids_all.json` maps to an iOS key or is in `unmappable` with a reason; the test prints the counts per domain.
- [ ] Test: `V4IdParser` round-trips a string built by joining **all** v4 ids of each column with commas (and the 15 comma-containing ids individually).
- [ ] Test: `V4IdParser` recovers all 15 comma ids from a fragmented string (pieces split, shuffled, shared pieces de-duplicated), and returns any unknown piece as unmapped.
- [ ] `--seed-db` output opens with `sqlite3`, has `user_version` 4 and 2 farms; command and row counts quoted in Close-out.
- [ ] Test: every mapped iOS key exists in the iOS tables in assets (ASV-004).
- [ ] Test: every `ccStandard` key's bundle has the standard `variant` in `Bundles.json` and every `ccRemixed` key's bundle the remixed one.
- [ ] `python3 tools/build_v4_id_map.py --check` exits 0 (committed map equals a fresh build).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out
