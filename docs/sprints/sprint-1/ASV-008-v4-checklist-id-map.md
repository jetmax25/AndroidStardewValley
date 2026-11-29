# ASV-008: Map every saved checklist id to its iOS id

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | data | ASV-004 |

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

- [x] Test: **every** id in `v4_ids_all.json` maps to an iOS key or is in `unmappable` with a reason; the test prints the counts per domain.
- [x] Test: `V4IdParser` round-trips a string built by joining **all** v4 ids of each column with commas (and the 15 comma-containing ids individually).
- [x] Test: `V4IdParser` recovers all 15 comma ids from a fragmented string (pieces split, shuffled, shared pieces de-duplicated), and returns any unknown piece as unmapped.
- [x] `--seed-db` output opens with `sqlite3`, has `user_version` 4 and 2 farms; command and row counts quoted in Close-out.
- [x] Test: every mapped iOS key exists in the iOS tables in assets (ASV-004).
- [x] Test: every `ccStandard` key's bundle has the standard `variant` in `Bundles.json` and every `ccRemixed` key's bundle the remixed one.
- [x] `python3 tools/build_v4_id_map.py --check` exits 0 (committed map equals a fresh build).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Target table confirmed against the iOS JSON with no change to domains or id shapes. `ccStandard`/`ccRemixed` = `<Bundles.json id>.<itemId ?? name>`, `#n` for the n-th row of one key in a bundle (only `construction-bundle.(O)388#2`, "More Wood"); `joja` = `JojaProjects.json` id; `museum` = `Museum.json` id (`artifact:…`, `mineral:…`, `lostbook:N`); `fish` = `Fish.json` id. | Matches the ticket table; iOS `CommunityCenterRemixKeys.item` (`CommunityCenterRemix.swift`) has the same `<bundleId>.<itemId ?? name>` shape. |
| Standard vs remixed is chosen by the old app's **room**: a bundle in the old `Remixed Options` room takes the iOS `remixed` row of that name when iOS has one, else the `standard` row; any other room takes the `standard` row. Result: the 8 names iOS has in both variants (Spring/Winter Foraging, Spring/Summer/Fall/Quality Crops, Dye, Adventurer's) go to `remixed-…` from `Remix: …` and to the standard row otherwise; 22 `Remix: ` bundles (94 ids, incl. the 4 `Remix: gNNNN` Vault bundles) go to `ccStandard`, the other 25 (108 ids) to `ccRemixed`. | Jury note: the ticket's variant test alone is circular. `V4IdMapTest.knownStandardAndRemixedPicks` pins 7 standard and 5 remixed picks by the game's item ids. |
| `Remix:` items with no iOS standard counterpart need no alias: they are in a `Remix:` bundle that maps to the remixed iOS bundle, where iOS has them. Spot-check: Spring Onion → `remixed-spring-foraging-bundle.(O)399`, Holly → `remixed-winter-foraging-bundle.(O)283` (and `winter-star-bundle.(O)283`), Kale → `remixed-spring-crops-bundle.(O)250`, Carrot → `remixed-spring-crops-bundle.(UNSOURCED)Carrot`, Summer Squash → `remixed-summer-crops-bundle.(UNSOURCED)SummerSquash`. `unmappable` is empty. | Every v4 id resolves to a row of the iOS tables (`V4IdMapTest.everyMappedKeyExistsInTheIosTables`). |
| Alias table is smaller than the ticket's estimate: 11 bundle names, 20 CC items (`ccItems`, keyed by v4 id), 4 lost books, 5 Joja bundles; 0 fish. | iOS still uses several old Android names (The Missing Bundle's three items, " ???", "Goblins\n        by M. Jasper", "The Fisherman, Act I:"), and items are matched by name **inside the chosen bundle**, so only names that differ there need an alias. The tool fails on any alias it never uses. |
| 17 comma ids, not 15: the 13 gold items (4 Vault, 4 `Remix: gNNNN`, 5 Joja) plus 4 lost books: "The Fisherman, Act I/II" in today's spelling and in the pre-3→4 spelling ("…Act I:", "…Act II:"). Every one has a unique piece; the tool and `V4IdParser`'s constructor both check it, and the tests cover all 17. | The pre-3→4 Fisherman ids are the old ids most likely to still be stored (next row). |
| Why the 3→4 old ids stay in the map as aliases: old ids can remain in the stored strings, because the v4 converter re-saves sets as loaded. `ChecklistIdMigration.migrateSet` splits on "," before renaming, so a rename whose old name contains a comma ("The Fisherman, Act I:") never matches and its pieces survive the 3→4 migration; from then on the v4 converter never drops an unknown id, it saves each set exactly as it loaded it. | Replaces the ticket's stated reason (a v3 DB never opened after the migration), which cannot happen: Room runs 3→4 on first open. |
| The id universe is today's `res/raw` ids plus the old spellings built from `ChecklistIdMigration.kt`'s renames as **whole names** (item, bundle or museum name; never substring-replaced; never for `Remix:`/Joja bundles, which post-date the renames), each checked to migrate back to its current id. 366 CC + 121 museum + 71 fish ids (29 old spellings). | Checked once by hand: this set equals the union of the item+bundle / item+collection / fish ids of every shipped `res/raw` version (`dc0b496`, `ed0ee47`, `332ba51`, `c11247c`, `HEAD`, read with `git archive`). **Known gap:** releases 1.0 (`dda91ef`) and 1.0.1 (`1badfc3`) predate `ad70fe6` and saved CC ids as **bare item names** (123 names from `91e5882`'s `community_center.json`, e.g. `Parsnip`, `2,500g`); 1.0.2 changed the format without a migration, so such ids may still be stored. They are not in the universe and `V4IdParser` returns them as unmapped. They cannot be added: bare `5,000g` / `10,000g` / `25,000g` have no unique piece. No release since 1.0.2 shows them as checked, so no visible progress is lost. The tool itself stays offline (no git) so `--check` runs anywhere. |
| `V4IdParser` drops empty pieces silently and returns nothing for an empty or blank column; any other unknown piece is returned in `unmapped` (in order, once). | A new farm's set is `""`, and `"".split(",")` is `[""]`, so a real v4 string starts with an empty piece (`",Parsnip…"`). It is a converter artefact, not an id. |
| `--seed-db OUT.db` writes three files: `OUT.db` (v1.2+ shape: today's Room `CREATE`), `OUT.v1_1.db` (DB v2 `CREATE`, with `fishes`, + `ALTER … museumItems`) and `OUT.v1_0.db` (DB v1 + both `ALTER`s). Each: `user_version` 4, `room_master_table` row 42 = `556fc07e426b2b26e55fa690edc5aa01`, `android_metadata` `en_US`; farm 1 "Every id" (all ids, checked one at a time with a v4 reload after each, so the empty first piece and fragmented comma ids are as a real install stores them), farm 2 "Small farm" (4 CC, 3 museum, 2 fish). | Hash and `CREATE` copied from the KSP-generated `StardewDatabase_Impl` on master (`exportSchema=false`). App 1.0–1.0.2 shipped DB v1 (`Farm` columns as at `ad70fe6`, first shipped in 1.0.2; 1.0/1.0.1 had the same columns), 1.1 DB v2 (`22e1d63`), 1.2.0 DB v3. The v1/v2 `CREATE`s are today's Room format with those columns (inferred, not read from a Room 1.1.1 build: same backticked columns and inline `INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL`; Room validates by column name, type, nullability and primary key, not by order or text); the `ALTER`s are verbatim from `Migrations.kt`, so SQLite stores the same table text a migrated install has. |
| Seeds are not committed. | Not asked by the ticket; ASV-006 decides whether its JVM tests need them as resources (see Follow-ups in the PR). |
| Some entity ids contain a comma (`2500-bundle.2,500g` …, from items with no `itemId`). | Kept as iOS builds them; the tracker table stores one id per row, so nothing comma-joins them again. Noted for ASV-006. |

## Close-out

- Files: `tools/build_v4_id_map.py`, `tools/v4_id_aliases.json`, `app/src/main/assets/migration/v4_id_map.json`, `app/src/test/resources/v4_ids_all.json`, `app/src/main/java/com/pickledgames/stardewvalleyguide/migration/V4IdParser.kt`, tests `V4IdMapTest` (4) and `V4IdParserTest` (8) in `app/src/test/java/com/pickledgames/stardewvalleyguide/migration/`.
- `python3 tools/build_v4_id_map.py` → `ids: {'communityCenterItems': 366, 'museumItems': 121, 'fishes': 71} mapped by domain: {'ccRemixed': 108, 'ccStandard': 253, 'fish': 71, 'joja': 5, 'museum': 121} unmappable: 0`. The test prints `v4 ids mapped per domain: {ccRemixed=108, ccStandard=253, fish=71, joja=5, museum=121}; unmappable: 0`.
- `python3 tools/build_v4_id_map.py --check` → `v4 id map up to date`, exit 0 (and exit 1 with `stale: app/src/main/assets/migration/v4_id_map.json` after a hand edit, restored).
- Seed: `python3 tools/build_v4_id_map.py --seed-db <dir>/v4_seed.db`, then for each file `sqlite3 <file> "PRAGMA user_version; SELECT count(*) FROM Farm; SELECT identity_hash FROM room_master_table; SELECT id, name, length(communityCenterItems), length(museumItems), length(fishes) FROM Farm;"` → for `v4_seed.db`, `v4_seed.v1_1.db` and `v4_seed.v1_0.db` alike: `4`, `2`, `556fc07e426b2b26e55fa690edc5aa01`, `1|Every id|11469|2679|667`, `2|Small farm|112|70|19`. Column order differs as intended (`v1_0`: `name, farmType, communityCenterItems, id, fishes, museumItems`).
- Validate command: `BUILD SUCCESSFUL`, `Reference data ok. 830 image names checked, 0 use the placeholder.`, `checked 1466 image references / placeholders 0 / missing 0`.
