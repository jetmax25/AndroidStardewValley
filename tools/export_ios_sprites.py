#!/usr/bin/env python3
"""Export the iOS sprite sets into Android drawables (ASV-005, decision D6).

Export (needs a local clone of the iOS repo; reads it at the pinned commit with
`git show`/`git cat-file`, never checks anything out):

    python3 tools/export_ios_sprites.py [--ios-repo PATH]

For every `.imageset` in the iOS `Assets/*.xcassets` catalogs it takes the
highest-scale image and writes it to
`app/src/main/res/drawable-nodpi/sv_<normalised name>.<png|jpg|webp>` (the
extension follows the bytes: a few iOS `.png` files are really WebP), then writes
`app/src/main/assets/sprites/SPRITES.json` (iOS imageset name -> drawable,
sha256, source catalog) and copies the non-null `spriteKey` list from the iOS
`Items.json` into `app/src/test/resources/ios_sprite_keys.txt`.

Normalised name: lowercase, every run of characters outside `[a-z0-9]`
becomes one `_`, leading/trailing `_` dropped.

Collisions (several imagesets with the same normalised name): imagesets are
taken in sorted order of their path under the catalog root (catalog first). The
first gets `sv_<name>`. A later one whose bytes equal an already assigned file
of that group shares that drawable; otherwise it gets
`sv_<catalog slug>_<name>` (plus `_2`, `_3`, ... if that is taken too). The
`sprites` lookup keeps, for an imageset name that repeats, the first one in
that order. Every collision is listed under `collisions` in SPRITES.json.

Check (no iOS repo needed; CI-safe):

    python3 tools/export_ios_sprites.py --check

verifies that every drawable listed in SPRITES.json exists with the listed
sha256, that no unlisted `sv_*` file exists, and that the spriteKey list is
present. Exits 0 when everything matches, 1 otherwise.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import subprocess
import sys
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DRAWABLE_DIR = ROOT / "app" / "src" / "main" / "res" / "drawable-nodpi"
MANIFEST = ROOT / "app" / "src" / "main" / "assets" / "sprites" / "SPRITES.json"
SPRITE_KEYS = ROOT / "app" / "src" / "test" / "resources" / "ios_sprite_keys.txt"

IOS_COMMIT = "034ccf35"
CATALOG_ROOT = "StardewValleyGuide/StardewValleyGuide/Assets/"
ITEMS_JSON = "Packages/GuideData/Resources/Items.json"
PREFIX = "sv_"
SCALE_RANK = {"1x": 1, "2x": 2, "3x": 3}


def normalise(name: str) -> str:
    """Keep in sync with SpriteIndex.normalise (Kotlin)."""
    return re.sub(r"[^a-z0-9]+", "_", name.lower()).strip("_")


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def image_extension(data: bytes, where: str) -> str:
    if data.startswith(b"\x89PNG\r\n\x1a\n"):
        return "png"
    if data.startswith(b"\xff\xd8\xff"):
        return "jpg"
    if data[:4] == b"RIFF" and data[8:12] == b"WEBP":
        return "webp"
    raise SystemExit(f"unsupported image type in {where}")


def find_ios_repo(explicit: str | None) -> Path:
    candidates = []
    if explicit:
        candidates.append(Path(explicit))
    if os.environ.get("IOS_REPO"):
        candidates.append(Path(os.environ["IOS_REPO"]))
    for parent in ROOT.parents:
        candidates.append(parent / "StardewValleyGuide")
    for candidate in candidates:
        if (candidate / ".git").exists():
            return candidate
    raise SystemExit("iOS repo not found; pass --ios-repo PATH or set IOS_REPO")


class GitReader:
    def __init__(self, repo: Path, commit: str) -> None:
        self.repo = repo
        self.commit = subprocess.run(
            ["git", "-C", str(repo), "rev-parse", "--verify", f"{commit}^{{commit}}"],
            check=True, capture_output=True, text=True,
        ).stdout.strip()
        self.batch = subprocess.Popen(
            ["git", "-C", str(repo), "cat-file", "--batch"],
            stdin=subprocess.PIPE, stdout=subprocess.PIPE,
        )

    def ls(self, prefix: str) -> list[str]:
        out = subprocess.run(
            ["git", "-C", str(self.repo), "ls-tree", "-r", "-z", "--name-only", self.commit, "--", prefix],
            check=True, capture_output=True,
        ).stdout
        return [p.decode("utf-8") for p in out.split(b"\0") if p]

    def read(self, path: str) -> bytes:
        assert self.batch.stdin and self.batch.stdout
        self.batch.stdin.write(f"{self.commit}:{path}\n".encode("utf-8"))
        self.batch.stdin.flush()
        header = self.batch.stdout.readline().decode("utf-8").split()
        if len(header) != 3:
            raise SystemExit(f"cannot read {path} at {self.commit}: {' '.join(header)}")
        size = int(header[2])
        data = self.batch.stdout.read(size)
        self.batch.stdout.read(1)
        return data

    def close(self) -> None:
        if self.batch.stdin:
            self.batch.stdin.close()
        self.batch.wait()


def collect(reader: GitReader) -> list[dict]:
    files = reader.ls(CATALOG_ROOT)
    imagesets = sorted(
        {f.rsplit("/", 1)[0] for f in files if f.endswith(".imageset/Contents.json")}
    )
    entries = []
    for imageset in imagesets:
        relative = imageset[len(CATALOG_ROOT):]
        catalog = relative.split("/", 1)[0]
        name = imageset.rsplit("/", 1)[1][: -len(".imageset")]
        contents = json.loads(reader.read(f"{imageset}/Contents.json"))
        images = [i for i in contents.get("images", []) if i.get("filename")]
        if not images:
            raise SystemExit(f"imageset without an image: {imageset}")
        best = max(images, key=lambda i: SCALE_RANK.get(i.get("scale", "1x"), 1))
        data = reader.read(f"{imageset}/{best['filename']}")
        entries.append({
            "name": name,
            "catalog": catalog,
            "path": relative,
            "scale": best.get("scale", "1x"),
            "data": data,
            "sha256": sha256(data),
            "ext": image_extension(data, imageset),
        })
    return entries


def assign(entries: list[dict]) -> list[dict]:
    """Give every entry a drawable name; returns the collision groups."""
    groups: dict[str, list[dict]] = defaultdict(list)
    for entry in entries:  # already in sorted path order
        key = normalise(entry["name"])
        if not key:
            raise SystemExit(f"imageset name normalises to nothing: {entry['path']}")
        groups[key].append(entry)
    taken = {PREFIX + key for key in groups}
    collisions = []
    for key, members in groups.items():
        assigned: list[dict] = []
        for index, entry in enumerate(members):
            if index == 0:
                entry["drawable"] = PREFIX + key
            else:
                same = next((a for a in assigned if a["sha256"] == entry["sha256"]), None)
                if same is not None:
                    entry["drawable"] = same["drawable"]
                    entry["sameBytesAs"] = same["path"]
                else:
                    base = f"{PREFIX}{normalise(entry['catalog'].removesuffix('.xcassets'))}_{key}"
                    candidate, n = base, 2
                    while candidate in taken:
                        candidate, n = f"{base}_{n}", n + 1
                    taken.add(candidate)
                    entry["drawable"] = candidate
            assigned.append(entry)
        if len(members) > 1:
            collisions.append({
                "normalised": key,
                "members": [
                    {k: m[k] for k in ("name", "path", "drawable", "sameBytesAs") if k in m}
                    for m in members
                ],
            })
    return collisions


def sprite_keys(reader: GitReader) -> list[str]:
    rows = json.loads(reader.read(ITEMS_JSON))["rows"]
    return sorted({row["spriteKey"] for row in rows if row.get("spriteKey")})


def export(ios_repo: Path) -> int:
    reader = GitReader(ios_repo, IOS_COMMIT)
    try:
        entries = collect(reader)
        keys = sprite_keys(reader)
    finally:
        reader.close()
    collisions = assign(entries)

    DRAWABLE_DIR.mkdir(parents=True, exist_ok=True)
    for old in DRAWABLE_DIR.glob(PREFIX + "*"):
        old.unlink()
    drawables: dict[str, dict] = {}
    for entry in entries:
        filename = f"{entry['drawable']}.{entry['ext']}"
        if entry["drawable"] not in drawables:
            (DRAWABLE_DIR / filename).write_bytes(entry["data"])
            drawables[entry["drawable"]] = {"file": filename, "sha256": entry["sha256"]}

    sprites: dict[str, dict] = {}
    for entry in entries:
        sprites.setdefault(entry["name"], {
            "drawable": entry["drawable"],
            "sha256": entry["sha256"],
            "catalog": entry["catalog"],
            "path": entry["path"],
            "scale": entry["scale"],
        })

    manifest = {
        "generatedBy": "tools/export_ios_sprites.py",
        "iosCommit": reader.commit,
        "catalogRoot": CATALOG_ROOT,
        "imagesets": len(entries),
        "drawableCount": len(drawables),
        "sprites": dict(sorted(sprites.items())),
        "drawables": dict(sorted(drawables.items())),
        "collisions": collisions,
    }
    MANIFEST.parent.mkdir(parents=True, exist_ok=True)
    MANIFEST.write_text(json.dumps(manifest, indent=1, ensure_ascii=False) + "\n")

    SPRITE_KEYS.parent.mkdir(parents=True, exist_ok=True)
    SPRITE_KEYS.write_text(
        f"# Non-null spriteKey values from iOS {ITEMS_JSON} at {reader.commit}.\n"
        "# Written by tools/export_ios_sprites.py; do not edit.\n"
        + "".join(k + "\n" for k in keys)
    )
    print(f"imagesets {len(entries)}")
    print(f"drawables {len(drawables)}")
    print(f"collision groups {len(collisions)}")
    print(f"sprite keys {len(keys)}")
    return 0


def check() -> int:
    errors = []
    if not MANIFEST.is_file():
        print(f"missing {MANIFEST.relative_to(ROOT)}", file=sys.stderr)
        return 1
    manifest = json.loads(MANIFEST.read_text())
    drawables = manifest["drawables"]
    for drawable, info in drawables.items():
        path = DRAWABLE_DIR / info["file"]
        if not path.is_file():
            errors.append(f"missing drawable {path.relative_to(ROOT)}")
        elif sha256(path.read_bytes()) != info["sha256"]:
            errors.append(f"sha256 mismatch {path.relative_to(ROOT)}")
    listed = {info["file"] for info in drawables.values()}
    for path in sorted(DRAWABLE_DIR.glob(PREFIX + "*")):
        if path.name not in listed:
            errors.append(f"unlisted drawable {path.relative_to(ROOT)}")
    for name, sprite in manifest["sprites"].items():
        if sprite["drawable"] not in drawables:
            errors.append(f"sprite {name!r} points at unknown drawable {sprite['drawable']}")
        elif drawables[sprite["drawable"]]["sha256"] != sprite["sha256"]:
            errors.append(f"sprite {name!r} sha256 differs from its drawable")
    if not SPRITE_KEYS.is_file():
        errors.append(f"missing {SPRITE_KEYS.relative_to(ROOT)}")
    else:
        for line in SPRITE_KEYS.read_text().splitlines():
            key = line.strip()
            if key and not key.startswith("#") and key not in manifest["sprites"]:
                errors.append(f"spriteKey {key!r} has no exported imageset")
    for error in errors:
        print(error)
    print(f"checked {len(drawables)} drawables, {len(manifest['sprites'])} sprite names")
    if errors:
        print(f"errors {len(errors)}")
        return 1
    print("errors 0")
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.split("\n", 1)[0])
    parser.add_argument("--check", action="store_true", help="verify committed files against SPRITES.json")
    parser.add_argument("--ios-repo", help="path to the StardewValleyGuide clone (default: IOS_REPO or a sibling)")
    args = parser.parse_args()
    if args.check:
        return check()
    return export(find_ios_repo(args.ios_repo))


if __name__ == "__main__":
    sys.exit(main())
