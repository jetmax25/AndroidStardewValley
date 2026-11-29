#!/usr/bin/env python3
"""Sprint 1 exit demo: compare every id seeded into the v3 database with the migrated v5 database.

    python3 docs/sprints/sprint-1/demo/compare.py SEED.v3.db PULLED.v5.db

The seed's comma-joined columns are split and the pieces re-joined greedily (longest run of pieces that
is an id in `app/src/main/assets/migration/v4_id_map.json`), so ids that contain a comma are counted
once. Each seeded id must be a `tracker_progress` row (via the map) or a `legacy_unmapped` row.
Exit 0 when nothing is missing and nothing extra was written.
"""
import json
import sqlite3
import sys
from pathlib import Path

REPO = Path(__file__).resolve().parents[4]
MAP = json.loads((REPO / "app/src/main/assets/migration/v4_id_map.json").read_text())
COLUMNS = ["communityCenterItems", "museumItems", "fishes"]


def seeded_ids(column: str, stored: str) -> tuple[list[str], list[str]]:
    """(ids found in the map, pieces left over) for one comma-joined column."""
    pieces = [p for p in stored.split(",")]
    known, left, i = [], [], 0
    while i < len(pieces):
        for j in range(len(pieces), i, -1):
            candidate = ",".join(pieces[i:j])
            if candidate in MAP[column]:
                known.append(candidate)
                i = j
                break
        else:
            if pieces[i]:
                left.append(pieces[i])
            i += 1
    # Fragmented comma ids (ASV-008 rule): a comma id is recovered when one of its pieces that no other
    # comma id has is left over; its pieces, shared ones included, are then explained.
    comma_ids = {k: k.split(",") for k in MAP[column] if "," in k}
    for cid, cpieces in comma_ids.items():
        others = {p for k, ps in comma_ids.items() if k != cid for p in ps}
        if cid not in known and any(p in left and p not in others for p in cpieces):
            known.append(cid)
    explained = {p for cid in known if cid in comma_ids for p in comma_ids[cid]}
    left = sorted({p for p in left if p not in explained})
    return known, left


def main(seed: str, pulled: str) -> int:
    s = sqlite3.connect(seed)
    p = sqlite3.connect(pulled)
    ok = True
    rows = {(f, d, e) for f, d, e in p.execute("SELECT farmId, domain, entityId FROM tracker_progress WHERE completed = 1 AND playerId = ''")}
    unmapped = {(f, c, i) for f, c, i in p.execute("SELECT farmId, v4Column, v4Id FROM legacy_unmapped")}
    expected_rows, expected_unmapped = set(), set()
    for farm_id, name, *cols in s.execute(f"SELECT id, name, {', '.join(COLUMNS)} FROM Farm ORDER BY id"):
        n_ids = 0
        for column, stored in zip(COLUMNS, cols):
            known, left = seeded_ids(column, stored or "")
            n_ids += len(known) + len(left)
            for key in known:
                entry = MAP[column][key]
                expected_rows.add((farm_id, entry["domain"], entry["entityId"]))
            for piece in left:
                expected_unmapped.add((farm_id, column, piece))
        farm_rows = {r for r in expected_rows if r[0] == farm_id}
        got = {r for r in rows if r[0] == farm_id}
        print(f"farm {farm_id} ({name}): {n_ids} seeded ids -> {len(farm_rows)} distinct (domain, entityId) keys; "
              f"tracker_progress rows {len(got)}; missing {len(farm_rows - got)}; extra {len(got - farm_rows)}")
    missing = expected_rows - rows
    extra = rows - expected_rows
    print(f"legacy_unmapped rows: {len(unmapped)} (expected {len(expected_unmapped)})")
    for row in sorted(unmapped):
        print("  legacy_unmapped:", row)
    for row in sorted(missing):
        print("  MISSING:", row)
    for row in sorted(extra):
        print("  EXTRA:", row)
    if missing or extra or unmapped != expected_unmapped:
        ok = False
    print("PASS" if ok else "FAIL")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main(*sys.argv[1:3]))
