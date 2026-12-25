#!/usr/bin/env python3
"""Checks the app's sprites (ASV-686; replaces check_item_images.py and tools/check_reference_data.py).

Two checks, both reported:

1. `tools/export_ios_sprites.py --check`: every exported iOS sprite is present with its listed sha256, and no
   unlisted `sv_*` file exists (D6).
2. The wiki-sprite ban (DECISIONS A6): no file under any source set's `res/` or `assets/` has the sha256 of one of the
   93 sprites added from the wiki in `46573aa` (`tools/wiki_sprites_46573aa.tsv`), whatever its name.

Run from anywhere:

    python3 scripts/check_sprites.py

Exits 0 when both pass, 1 otherwise.
"""
import hashlib
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SOURCES = ROOT / "app" / "src"
EXPORT_TOOL = ROOT / "tools" / "export_ios_sprites.py"
WIKI_SPRITES = ROOT / "tools" / "wiki_sprites_46573aa.tsv"
WIKI_SPRITE_COUNT = 93


def banned_hashes():
    """The sha256 of each wiki sprite. A list that lost rows would let a sprite back in, so the count is fixed."""
    hashes = set()
    for line in WIKI_SPRITES.read_text().splitlines():
        if line and not line.startswith("#"):
            sha = line.split("\t")[0]
            if re.fullmatch(r"[0-9a-f]{64}", sha):
                hashes.add(sha)
    if len(hashes) != WIKI_SPRITE_COUNT:
        sys.exit(f"{WIKI_SPRITES.relative_to(ROOT)} lists {len(hashes)} sha256s, not {WIKI_SPRITE_COUNT}")
    return hashes


def wiki_sprites_in_app():
    hashes = banned_hashes()
    return sorted(
        str(path.relative_to(ROOT))
        for folder in SOURCES.glob("*/*")
        if folder.name in ("res", "assets")
        for path in folder.rglob("*")
        if path.is_file() and hashlib.sha256(path.read_bytes()).hexdigest() in hashes
    )


def main():
    failed = False
    wiki_files = wiki_sprites_in_app()
    if wiki_files:
        print("wiki-sourced sprites from 46573aa are in the app (DECISIONS A6):")
        for path in wiki_files:
            print(f"  {path}")
        failed = True

    export = subprocess.run([sys.executable, str(EXPORT_TOOL), "--check"], capture_output=True, text=True)
    print(export.stdout + export.stderr, end="")
    if export.returncode != 0:
        print("export_ios_sprites.py --check failed")
        failed = True

    if not failed:
        print("sprite checks passed")
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
