#!/usr/bin/env python3
"""Map every checklist id the old app (Room v4) can have saved to its iOS-shaped tracker key (ASV-008, decision D10).

The v4 `Farm` row keeps three checklists as comma-joined strings (`database/Converters.kt`):

| Column                 | v4 id                               | Source (`tools/v4_raw`)                              |
|------------------------|-------------------------------------|----------------------------------------------------|
| `communityCenterItems` | item name + bundle name             | `community_center.json`                            |
| `museumItems`          | item name + collection name         | `artifacts.json`, `minerals.json`, `lost_books.json` |
| `fishes`               | fish name                           | `fishes.json`                                      |

plus the names `database/ChecklistIdMigration.kt` renamed in the 3 -> 4 migration (kept as aliases:
see the ticket's decisions table for why they can still be stored).

Known gap: apps 1.0 and 1.0.1 (before `ad70fe6`) saved Community Center ids as bare item names
(`Parsnip`, `2,500g`). They are not in this universe; `V4IdParser` returns them as unmapped.

Build (writes the map, the test copy of the id universe and the committed seed databases in
`app/src/test/resources/migration/`, which ASV-006's migration tests open):

    python3 tools/build_v4_id_map.py

Check (exit 1 when the committed files differ from a fresh build: the map and id list byte for byte, the
seed databases by content (schema, rows, user_version), since SQLite stamps its own version into the file;
CI-safe, stdlib only, no iOS repo):

    python3 tools/build_v4_id_map.py --check

Seed databases for migration tests and the sprint exit demo, anywhere:

    python3 tools/build_v4_id_map.py --seed-db build/v4_seed.db

writes `v4_seed.db` (a v4 install: today's `Farm` table) and, beside it, `v4_seed.v1_0.db` and
`v4_seed.v1_1.db` (installs that began on app 1.0-1.0.2 (DB v1) / 1.1 (DB v2), whose `Farm` columns are in another order
because `fishes` and `museumItems` were added by `ALTER TABLE`). Each has `user_version` 4, Room's
v4 identity hash and two farms: farm 1 holds every v4 id, comma ids fragmented the way the v4
converter leaves them after a reload; farm 2 a small distinct set.

Each shape also gets a DB v3 seed, `v4_seed.v3.db`, `v4_seed.v1_0.v3.db`, `v4_seed.v1_1.v3.db` (ASV-006):
`user_version` 3, the same table, farm 1 holding every id a DB v3 install can have (all but the
`Remix: ` and Joja bundles' ids, which came later), farm 2 a small set with pre-3->4 spellings. The
last released app is on DB v3, so every real upgrade runs 3 -> 4 -> 5.

Inputs: the `tools/v4_raw` files above, `ChecklistIdMigration.kt`, the iOS tables in
`app/src/main/assets/guidedata/` (`Bundles.json`, `JojaProjects.json`, `Museum.json`, `Fish.json`)
and the hand-written alias table `tools/v4_id_aliases.json` for every name that differs from iOS.
"""

from __future__ import annotations

import argparse
import json
import re
import sqlite3
import sys
import tempfile
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parent.parent
RAW = REPO_ROOT / "tools" / "v4_raw"  # the old app's game data, no longer shipped (ASV-686)
GUIDEDATA = REPO_ROOT / "app" / "src" / "main" / "assets" / "guidedata"
MIGRATION_KT = (REPO_ROOT / "app" / "src" / "main" / "java" / "com" / "pickledgames" / "stardewvalleyguide"
                / "database" / "ChecklistIdMigration.kt")
ALIASES = REPO_ROOT / "tools" / "v4_id_aliases.json"
MAP_OUT = REPO_ROOT / "app" / "src" / "main" / "assets" / "migration" / "v4_id_map.json"
IDS_OUT = REPO_ROOT / "app" / "src" / "test" / "resources" / "v4_ids_all.json"
# The committed seeds ASV-006's migration tests open (JVM tests cannot run this tool).
SEED_OUT = REPO_ROOT / "app" / "src" / "test" / "resources" / "migration" / "seed.db"

COLUMNS = ("communityCenterItems", "museumItems", "fishes")
REMIX_PREFIX = "Remix: "
REMIXED_ROOM = "Remixed Options"  # the old app's room holding the "Remix: " bundles
JOJA_ROOM = "Joja Community Development"
MUSEUM_KINDS = {"Artifacts": ("artifacts", "artifact"), "Minerals": ("minerals", "mineral"),
                "Lost Books": ("lost_books", "lostBook")}

# Room v4, from the KSP-generated StardewDatabase_Impl (exportSchema = false, so there is no schema JSON).
ROOM_IDENTITY_HASH = "556fc07e426b2b26e55fa690edc5aa01"
FARM_V4_CREATE = ("CREATE TABLE IF NOT EXISTS `Farm` (`name` TEXT NOT NULL, `farmType` TEXT NOT NULL, "
                  "`communityCenterItems` TEXT NOT NULL, `fishes` TEXT NOT NULL, `museumItems` TEXT NOT NULL, "
                  "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL)")
ROOM_MASTER_CREATE = "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)"
# The two ALTERs of database/Migrations.kt (1 -> 2, 2 -> 3).
ADD_FISHES = "ALTER TABLE Farm ADD COLUMN fishes TEXT NOT NULL DEFAULT ''"
ADD_MUSEUM = "ALTER TABLE Farm ADD COLUMN museumItems TEXT NOT NULL DEFAULT ''"
# Historic Farm shapes: the Room CREATE of the version the install began on, then the migrations' ALTERs.
# v1.0-1.0.2 shipped DB version 1 (models/Farm.kt columns as at ad70fe6, first shipped in 1.0.2), v1.1 DB version 2 (22e1d63), v1.2+ version 3/4.
SEED_SHAPES = {
    "": [FARM_V4_CREATE],
    ".v1_1": ["CREATE TABLE IF NOT EXISTS `Farm` (`name` TEXT NOT NULL, `farmType` TEXT NOT NULL, "
              "`communityCenterItems` TEXT NOT NULL, `fishes` TEXT NOT NULL, "
              "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL)", ADD_MUSEUM],
    ".v1_0": ["CREATE TABLE IF NOT EXISTS `Farm` (`name` TEXT NOT NULL, `farmType` TEXT NOT NULL, "
              "`communityCenterItems` TEXT NOT NULL, `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL)",
              ADD_FISHES, ADD_MUSEUM],
}


class MapError(Exception):
    pass


def load_json(path: Path):
    return json.loads(path.read_text(encoding="utf-8"))


def rows(table: str) -> list[dict]:
    return load_json(GUIDEDATA / f"{table}.json")["rows"]


# --- the v4 id universe -------------------------------------------------------------------------

def kotlin_string(literal: str) -> str:
    """The value of a Kotlin string literal body (only the escapes ChecklistIdMigration uses)."""
    return re.sub(r"\\(.)", lambda m: {"n": "\n", "t": "\t"}.get(m.group(1), m.group(1)), literal)


def renames() -> list[tuple[str, str]]:
    """`(old, new)` pairs of ChecklistIdMigration.replacements, in order."""
    text = MIGRATION_KT.read_text(encoding="utf-8")
    body = text[text.index("listOf(") : text.index(")\n\n")]
    pairs = re.findall(r'"((?:[^"\\]|\\.)*)"\s+to\s+"((?:[^"\\]|\\.)*)"', body)
    if not pairs:
        raise MapError("no replacements found in ChecklistIdMigration.kt")
    return [(kotlin_string(a), kotlin_string(b)) for a, b in pairs]


def migrate_id(v4_id: str, pairs) -> str:
    """ChecklistIdMigration.migrateId."""
    for old, new in pairs:
        v4_id = v4_id.replace(old, new)
    return v4_id


def old_spelling(column: str, src: dict, pairs) -> str | None:
    """The pre-3->4 id of a current id, or None when none of its names was renamed.

    Renames are whole names (an item, bundle or museum name), so each name is looked up whole, never
    substring-replaced ("????" is not " ???" + "?"). The "Remix: " and Joja bundles were added after
    the renames shipped, so no install ever held them under an old name.
    """
    old_of = {new: old for old, new in pairs}
    if column == "communityCenterItems":
        if src["room"] in (REMIXED_ROOM, JOJA_ROOM):
            return None
        old = old_of.get(src["item"], src["item"]) + old_of.get(src["bundle"], src["bundle"])
        new = src["item"] + src["bundle"]
    elif column == "museumItems":
        old = old_of.get(src["name"], src["name"]) + src["collection"]
        new = src["name"] + src["collection"]
    else:
        old = old_of.get(src["name"], src["name"])
        new = src["name"]
    if old == new:
        return None
    if migrate_id(old, pairs) != new:
        raise MapError(f"old spelling {old!r} does not migrate to {new!r}")
    return old


def current_ids() -> dict[str, list[tuple[str, dict]]]:
    """Per column, `(v4Id, source)` for every id the tools/v4_raw files produce."""
    out: dict[str, list[tuple[str, dict]]] = {c: [] for c in COLUMNS}
    cc = load_json(RAW / "community_center.json")
    for room, room_value in cc.items():
        for bundle, bundle_value in room_value["Bundles"].items():
            for item in bundle_value["Items"]:
                out["communityCenterItems"].append(
                    (item + bundle, {"room": room, "bundle": bundle, "item": item}))
    for collection, (raw, kind) in MUSEUM_KINDS.items():
        for name in load_json(RAW / f"{raw}.json"):
            out["museumItems"].append((name + collection, {"kind": kind, "name": name, "collection": collection}))
    for name in load_json(RAW / "fishes.json"):
        out["fishes"].append((name, {"name": name}))
    return out


# --- matching -----------------------------------------------------------------------------------

def cc_key(bundle: dict, item_name: str, occurrence: int) -> str | None:
    """`<bundleId>.<itemId ?? name>`, `#n` for the n-th (n >= 2) row of the same key in one bundle."""
    seen: dict[str, int] = {}
    for item in bundle["items"]:
        key = item.get("itemId") or item["name"]
        seen[key] = seen.get(key, 0) + 1
        if item["name"] == item_name:
            occurrence -= 1
            if occurrence == 0:
                n = seen[key]
                return f"{bundle['id']}.{key}" + (f"#{n}" if n > 1 else "")
    return None


def build() -> tuple[dict, dict]:
    aliases = load_json(ALIASES)
    pairs = renames()
    current = current_ids()

    bundles = rows("Bundles")
    by_name: dict[str, list[dict]] = {}
    for b in bundles:
        by_name.setdefault(b["name"], []).append(b)
    joja_ids = {r["id"] for r in rows("JojaProjects")}
    museum = {(r["kind"], r["name"]): r["id"] for r in rows("Museum")}
    fish = {r["name"]: r["id"] for r in rows("Fish")}

    result: dict[str, dict] = {c: {} for c in COLUMNS}
    unmappable: list[dict] = []
    errors: list[str] = []
    used_aliases: set[tuple[str, str]] = set()

    def alias(section: str, key: str, default: str) -> str:
        table = aliases.get(section, {})
        if key in table:
            used_aliases.add((section, key))
            return table[key]
        return default

    for column in COLUMNS:
        for v4_id, src in current[column]:
            if v4_id in aliases.get("unmappable", {}).get(column, {}):
                used_aliases.add(("unmappable/" + column, v4_id))
                unmappable.append({"column": column, "v4Id": v4_id,
                                   "reason": aliases["unmappable"][column][v4_id]})
                continue
            if column == "communityCenterItems":
                if src["room"] == JOJA_ROOM:
                    target = alias("joja", src["bundle"], "")
                    if target not in joja_ids:
                        errors.append(f"joja: {src['bundle']!r} -> {target!r} is not a JojaProjects id")
                        continue
                    result[column][v4_id] = {"domain": "joja", "entityId": target}
                    continue
                name = src["bundle"]
                if name.startswith(REMIX_PREFIX):
                    name = name[len(REMIX_PREFIX):]
                name = alias("bundles", name, name)
                candidates = by_name.get(name, [])
                want = "remixed" if src["room"] == REMIXED_ROOM else "standard"
                chosen = [b for b in candidates if b["variant"] == want]
                if not chosen and want == "remixed":
                    # A "Remix: " bundle the game keeps unchanged in remixed mode: iOS has only the standard row.
                    chosen = [b for b in candidates if b["variant"] == "standard"]
                if len(chosen) != 1:
                    errors.append(f"cc bundle {src['bundle']!r} (room {src['room']!r}) -> {name!r}: "
                                  f"{len(chosen)} iOS {want} candidates")
                    continue
                bundle = chosen[0]
                item = alias("ccItems", v4_id, src["item"])
                occurrence = 1
                m = re.fullmatch(r"(.*)#(\d+)", item)
                if m:
                    item, occurrence = m.group(1), int(m.group(2))
                key = cc_key(bundle, item, occurrence)
                if key is None:
                    errors.append(f"cc item {v4_id!r}: no {item!r} in iOS bundle {bundle['id']}")
                    continue
                domain = "ccRemixed" if bundle["variant"] == "remixed" else "ccStandard"
                result[column][v4_id] = {"domain": domain, "entityId": key}
            elif column == "museumItems":
                name = alias("museum", v4_id, src["name"])
                row = museum.get((src["kind"], name))
                if row is None:
                    errors.append(f"museum {v4_id!r}: no {src['kind']} {name!r} in Museum.json")
                    continue
                result[column][v4_id] = {"domain": "museum", "entityId": row}
            else:
                name = alias("fish", v4_id, src["name"])
                row = fish.get(name)
                if row is None:
                    errors.append(f"fish {v4_id!r}: no {name!r} in Fish.json")
                    continue
                result[column][v4_id] = {"domain": "fish", "entityId": row}

    # Old (pre 3 -> 4) spellings: same key as the id they were renamed to.
    old_ids: dict[str, list[str]] = {c: [] for c in COLUMNS}
    for column in COLUMNS:
        for v4_id, src in current[column]:
            old = old_spelling(column, src, pairs)
            if old is None:
                continue
            old_ids[column].append(old)
            if v4_id in result[column]:
                result[column][old] = result[column][v4_id]
            else:
                unmappable.append({"column": column, "v4Id": old,
                                   "reason": f"old spelling of unmappable {v4_id!r}"})

    for section in ("bundles", "ccItems", "museum", "fish", "joja"):
        for key in aliases.get(section, {}):
            if (section, key) not in used_aliases:
                errors.append(f"alias {section}/{key!r} is never used")
    for column, table in aliases.get("unmappable", {}).items():
        for key in table:
            if ("unmappable/" + column, key) not in used_aliases:
                errors.append(f"unmappable {column}/{key!r} is not a v4 id")
    if errors:
        raise MapError("\n".join(errors))

    universe = {c: sorted({i for i, _ in current[c]} | set(old_ids[c])) for c in COLUMNS}
    check_comma_ids(universe)
    id_map = {c: dict(sorted(result[c].items())) for c in COLUMNS}
    id_map["unmappable"] = sorted(unmappable, key=lambda u: (u["column"], u["v4Id"]))
    return id_map, universe


def check_comma_ids(universe: dict[str, list[str]]) -> None:
    """V4IdParser relies on: no piece of a comma id is itself an id, and each comma id has a piece no other id has."""
    errors = []
    for column, ids in universe.items():
        whole = set(ids)
        comma = [i for i in ids if "," in i]
        for i in comma:
            pieces = i.split(",")
            if any(p in whole for p in pieces):
                errors.append(f"{column}: a piece of {i!r} is itself an id")
            others = {p for j in comma if j != i for p in j.split(",")}
            if not [p for p in pieces if p not in others]:
                errors.append(f"{column}: {i!r} has no unique piece")
    if errors:
        raise MapError("\n".join(errors))


def dump(value) -> str:
    return json.dumps(value, indent=2, ensure_ascii=False) + "\n"


# --- seed databases -----------------------------------------------------------------------------

def reload(stored: str) -> str:
    """What the v4 converter leaves after one load and save: split on ',', de-duplicate in order, re-join."""
    return ",".join(dict.fromkeys(stored.split(",")))


def save_all(ids: list[str]) -> str:
    """A farm created empty and checked one id at a time, reloaded between checks, as the v4 app stores it."""
    stored = ""  # a new Farm's empty set; "".split(",") is [""], so the empty piece stays first
    for i in ids:
        pieces = list(dict.fromkeys(stored.split(",")))
        pieces.append(i)
        stored = reload(",".join(pieces))
    return stored


FARM2_IDS = {
    "communityCenterItems": ["ParsnipSpring Crops Bundle", "WoodConstruction Bundle",
                             "2,500g2,500 Bundle", "Spring OnionRemix: Spring Foraging Bundle"],
    "museumItems": ["Dwarf Scroll IArtifacts", "QuartzMinerals", "The Fisherman, Act ILost Books"],
    "fishes": ["Pufferfish", "Anchovy"],
}
# A DB v3 install (ASV-006): the last released app (1.3.x) is on DB v3, so every real upgrade runs 3 -> 4 -> 5. It
# cannot hold a "Remix: " or Joja id (those bundles came after DB v3), so its farm 2 has a pre-3->4 spelling instead.
FARM2_IDS_V3 = {
    "communityCenterItems": ["ParsnipSpring Crops Bundle", "WoodConstruction Bundle",
                             "2,500g2,500 Bundle", "Gold BarBlacksmiths Bundle"],
    "museumItems": ["Dwarf Scroll IArtifacts", "QuartzMinerals", "The Fisherman, Act I:Lost Books"],
    "fishes": ["Pufferfish", "Anchovy"],
}


def v3_universe(universe: dict[str, list[str]]) -> dict[str, list[str]]:
    """The ids a DB v3 install can hold: every id but those of the "Remix: " and Joja bundles."""
    later = {i for i, src in current_ids()["communityCenterItems"] if src["room"] in (REMIXED_ROOM, JOJA_ROOM)}
    return {c: [i for i in ids if i not in later] for c, ids in universe.items()}


def seed_paths(out: Path) -> list[tuple[Path, int, str]]:
    """`(path, user_version, shape suffix)` of every seed for `--seed-db OUT.db`: `OUT<shape>.db` (DB v4) and
    `OUT<shape>.v3.db` (DB v3) for each historic `Farm` shape."""
    return [(out.with_name(out.stem + suffix + version + out.suffix), user_version, suffix)
            for suffix in SEED_SHAPES for version, user_version in (("", 4), (".v3", 3))]


def write_seeds(out: Path, universe: dict[str, list[str]]) -> list[Path]:
    contents = {
        4: ({c: save_all(universe[c]) for c in COLUMNS}, {c: save_all(ids) for c, ids in FARM2_IDS.items()}),
        3: ({c: save_all(ids) for c, ids in v3_universe(universe).items()},
            {c: save_all(ids) for c, ids in FARM2_IDS_V3.items()}),
    }
    for farm2 in (FARM2_IDS, FARM2_IDS_V3):
        for c, ids in farm2.items():
            missing = [i for i in ids if i not in universe[c]]
            if missing:
                raise MapError(f"seed farm 2 ids not in the v4 universe: {missing}")
    written = []
    out.parent.mkdir(parents=True, exist_ok=True)
    for path, user_version, suffix in seed_paths(out):
        farm1, farm2 = contents[user_version]
        if path.exists():
            path.unlink()
        db = sqlite3.connect(path)
        db.execute("CREATE TABLE android_metadata (locale TEXT)")
        db.execute("INSERT INTO android_metadata VALUES ('en_US')")
        for sql in SEED_SHAPES[suffix]:
            db.execute(sql)
        db.execute(ROOM_MASTER_CREATE)
        # DB v3 had the same Farm table; Room does not check the stored hash when it upgrades, so v3 seeds use it too.
        db.execute("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, ?)", (ROOM_IDENTITY_HASH,))
        for farm_id, (name, farm_type, farm) in enumerate(
                [("Every id", "Standard", farm1), ("Small farm", "Riverland", farm2)], start=1):
            db.execute("INSERT INTO Farm (id, name, farmType, communityCenterItems, fishes, museumItems) "
                       "VALUES (?, ?, ?, ?, ?, ?)",
                       (farm_id, name, farm_type, farm["communityCenterItems"], farm["fishes"], farm["museumItems"]))
        db.execute(f"PRAGMA user_version = {user_version}")
        db.commit()
        db.close()
        written.append(path)
    return written


def logical_dump(path: Path) -> str:
    """A seed's content (schema, rows, user_version), independent of the SQLite version that wrote the file."""
    db = sqlite3.connect(path)
    try:
        version = db.execute("PRAGMA user_version").fetchone()[0]
        return f"user_version {version}\n" + "\n".join(db.iterdump())
    finally:
        db.close()


def stale_seeds(universe: dict[str, list[str]]) -> list[Path]:
    """Committed seeds (`SEED_OUT`) whose content differs from a fresh build, or that are missing."""
    with tempfile.TemporaryDirectory() as tmp:
        fresh = write_seeds(Path(tmp) / SEED_OUT.name, universe)
        stale = []
        for new, (committed, _, _) in zip(fresh, seed_paths(SEED_OUT)):
            if not committed.is_file() or logical_dump(committed) != logical_dump(new):
                stale.append(committed)
        return stale


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--check", action="store_true", help="fail when the committed outputs differ from a fresh build")
    parser.add_argument("--seed-db", type=Path, metavar="OUT.db", help="also write the v4 seed databases")
    args = parser.parse_args()
    try:
        id_map, universe = build()
    except MapError as e:
        print(f"build_v4_id_map: {e}", file=sys.stderr)
        return 1
    outputs = {MAP_OUT: dump(id_map), IDS_OUT: dump(universe)}
    if args.check:
        stale = [p for p, text in outputs.items() if not p.is_file() or p.read_text(encoding="utf-8") != text]
        stale += stale_seeds(universe)
        for p in stale:
            print(f"stale: {p.relative_to(REPO_ROOT)} (run python3 tools/build_v4_id_map.py)", file=sys.stderr)
        if not stale:
            print("v4 id map and seed databases up to date")
        return 1 if stale else 0
    for path, text in outputs.items():
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding="utf-8")
    for path in write_seeds(SEED_OUT, universe):
        print("seed:", path.relative_to(REPO_ROOT))
    counts: dict[str, int] = {}
    for column in COLUMNS:
        for target in id_map[column].values():
            counts[target["domain"]] = counts.get(target["domain"], 0) + 1
    print("ids:", {c: len(universe[c]) for c in COLUMNS}, "mapped by domain:", dict(sorted(counts.items())),
          "unmappable:", len(id_map["unmappable"]))
    if args.seed_db:
        for path in write_seeds(args.seed_db, universe):
            print("seed:", path)
    return 0


if __name__ == "__main__":
    sys.exit(main())
