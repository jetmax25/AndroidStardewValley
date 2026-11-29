# ASV-008: Map every saved checklist id to its iOS id

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | data | ASV-004 |

**Parity row:** `docs/parity/MATRIX.md` → Farm model, per-farm trackers, migration (decision D10)
**iOS reference (at `034ccf35`):** `Packages/GuideData/Resources/Bundles.json`, `BundleSlots.json`, `JojaProjects.json`, `Museum.json`, `Fish.json`, `Items.json`; `Packages/FarmStorage/Sources/FarmStorage/TrackerProgress.swift` (tracker ids and item keys iOS stores)

## Scope

The v4 Room `Farm` row stores three checklists as comma-joined strings (`database/Converters.kt:29-36`):

| Column | v4 id format | Source |
|---|---|---|
| `communityCenterItems` | `"$name$bundleName"` (`models/CommunityCenterItem.kt:23`) | `res/raw/community_center.json` |
| `museumItems` | `"$name$collectionName"` (`models/MuseumItem.kt:19`) | `res/raw/artifacts.json`, `minerals.json`, `lost_books.json` |
| `fishes` | fish name | `res/raw/fishes.json` |

Plus the 3→4 renames in `database/ChecklistIdMigration.kt` (an old id may still be present if a v3 DB was never opened after the 3→4 migration ran — treat old ids as aliases).

- `tools/build_v4_id_map.py` (stdlib): enumerates the **full** v4 id universe from the `res/raw` files (every id the app could ever have stored, including the 3→4 old names), and maps each to the iOS key that iOS's tracker store uses for the same thing (per domain: bundle slot / Joja project / museum item / fish — read the iOS tracker ids from `TrackerProgress.swift` and its callers). Matching is by name, with a committed hand-written alias table `tools/v4_id_aliases.json` for every id whose name differs from iOS (≈59 CC items, 16 bundle names, 4 lost books per the round-2 review), for `itemId: null` slots (key by bundle + slot index, as iOS does), duplicated items in one bundle (slot index), and Joja projects (`JojaProjects.json`).
- Output `app/src/main/assets/migration/v4_id_map.json`: `{domain: {v4Id: iosKey}}` plus an explicit `unmappable` list with a reason per entry (expected: empty; any entry needs a reason a reviewer can check).
- Comma-safe parsing helper `V4IdParser` (Kotlin): splits a stored string by **greedy matching against the known id universe**, not `split(",")`, because 15 v4 ids contain a comma (Vault bundles, remixed Vault, Joja, "The Fisherman, Act I/II").
- Copy of the id universe into `app/src/test/resources/v4_ids_all.txt` for tests (tests never read `res/raw` via the tool at test time).

## Out of scope

- The Room schema and the migration itself (ASV-006).

## Acceptance criteria

- [ ] Test: **every** id in `v4_ids_all.txt` maps to an iOS key or is in `unmappable` with a reason; the test prints the counts per domain.
- [ ] Test: `V4IdParser` round-trips a string built by joining **all** v4 ids of each column with commas (and the 15 comma-containing ids individually).
- [ ] Test: every mapped iOS key exists in the iOS tables in assets (ASV-004).
- [ ] `python3 tools/build_v4_id_map.py --check` exits 0 (committed map equals a fresh build).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out
