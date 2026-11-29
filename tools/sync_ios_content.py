#!/usr/bin/env python3
"""Copy the iOS guide data tables into the Android app (decision A1 in docs/parity/DECISIONS.md).

Sync (needs the iOS repo checked out somewhere; it is read with `git show`, never checked out):

    python3 tools/sync_ios_content.py [--ios PATH] [--commit SHA]

copies every `Packages/GuideData/Resources/*.json` table and the whole `Packs/` folder at the
given commit, byte for byte, into `app/src/main/assets/guidedata/`, removes any asset no longer
in the iOS tree, and writes `app/src/main/assets/guidedata/MANIFEST.json` (`iosCommit`,
`contentVersion`, `gameVersion`, per-file sha256), plus the per-table row counts the JVM tests
assert, in `app/src/test/resources/guidedata/row_counts.json`.

Check (no iOS repo needed; CI and the validate command run it, and the JVM tests repeat the sha256 and row-count checks):

    python3 tools/sync_ios_content.py --check

exits non-zero when an asset was hand-edited, added or removed since the last sync, or the
row counts file no longer matches the assets.
The assets are never edited by hand: re-run the sync instead.

Standard library only.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import subprocess
import sys
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parent.parent
ASSETS_DIR = REPO_ROOT / "app" / "src" / "main" / "assets" / "guidedata"
MANIFEST_NAME = "MANIFEST.json"
# Row counts per envelope file, read by the JVM tests (which never see the iOS repo).
ROW_COUNTS = REPO_ROOT / "app" / "src" / "test" / "resources" / "guidedata" / "row_counts.json"
DEFAULT_COMMIT = "034ccf35"
IOS_RESOURCES = "Packages/GuideData/Resources"


def default_ios_repo() -> Path:
    """`StardewValleyGuide` beside the main checkout (also right when run from a git worktree)."""
    try:
        common = subprocess.run(
            ["git", "-C", str(REPO_ROOT), "rev-parse", "--path-format=absolute", "--git-common-dir"],
            check=True, capture_output=True, text=True,
        ).stdout.strip()
        return Path(common).parent.parent / "StardewValleyGuide"
    except (OSError, subprocess.CalledProcessError):
        return REPO_ROOT.parent / "StardewValleyGuide"


def row_counts(files: dict[str, bytes]) -> dict[str, int]:
    """`rows` length of every envelope file (pack manifests have none)."""
    out = {}
    for rel, data in sorted(files.items()):
        parsed = json.loads(data)
        if isinstance(parsed, dict) and isinstance(parsed.get("rows"), list):
            out[rel] = len(parsed["rows"])
    return out


def row_counts_text(files: dict[str, bytes]) -> str:
    return json.dumps(row_counts(files), indent=2) + "\n"


def git(ios_repo: Path, *args: str) -> bytes:
    return subprocess.run(
        ["git", "-C", str(ios_repo), *args], check=True, capture_output=True
    ).stdout


def ios_files(ios_repo: Path, commit: str) -> list[str]:
    """Paths relative to IOS_RESOURCES: top-level *.json tables plus everything under Packs/."""
    listing = git(ios_repo, "ls-tree", "-r", "--name-only", commit, IOS_RESOURCES + "/")
    out = []
    for line in listing.decode("utf-8").splitlines():
        rel = line[len(IOS_RESOURCES) + 1:]
        if Path(rel).name.startswith("."):  # dotfiles are skipped here, by --check and by the JVM test
            continue
        if rel.startswith("Packs/") or ("/" not in rel and rel.endswith(".json")):
            out.append(rel)
    return sorted(out)


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def asset_files() -> list[str]:
    if not ASSETS_DIR.is_dir():
        return []
    return sorted(
        p.relative_to(ASSETS_DIR).as_posix()
        for p in ASSETS_DIR.rglob("*")
        if p.is_file() and not p.name.startswith(".")  # Finder's .DS_Store and other dotfiles
        and p.relative_to(ASSETS_DIR).as_posix() != MANIFEST_NAME
    )


def envelope_versions(tables: dict[str, bytes]) -> tuple[int, str]:
    """The single contentVersion and gameVersion every top-level table carries."""
    content, game = set(), set()
    for rel, data in tables.items():
        if "/" in rel:
            continue
        envelope = json.loads(data)
        content.add(envelope["contentVersion"])
        game.add(envelope["gameVersion"])
    if len(content) != 1 or len(game) != 1:
        raise SystemExit(f"tables disagree: contentVersion {sorted(content)}, gameVersion {sorted(game)}")
    return content.pop(), game.pop()


def sync(ios_repo: Path, commit: str) -> int:
    full_commit = git(ios_repo, "rev-parse", "--verify", commit + "^{commit}").decode().strip()
    files = {rel: git(ios_repo, "show", f"{full_commit}:{IOS_RESOURCES}/{rel}") for rel in ios_files(ios_repo, full_commit)}
    if not files:
        raise SystemExit(f"no tables found under {IOS_RESOURCES} at {full_commit}")
    content_version, game_version = envelope_versions(files)

    for stale in set(asset_files()) - set(files):
        (ASSETS_DIR / stale).unlink()
    for rel, data in files.items():
        dest = ASSETS_DIR / rel
        dest.parent.mkdir(parents=True, exist_ok=True)
        dest.write_bytes(data)
    for d in sorted((p for p in ASSETS_DIR.rglob("*") if p.is_dir()), reverse=True):
        if not any(d.iterdir()):
            d.rmdir()

    manifest = {
        "iosCommit": full_commit,
        "contentVersion": content_version,
        "gameVersion": game_version,
        "files": {rel: sha256(data) for rel, data in sorted(files.items())},
    }
    (ASSETS_DIR / MANIFEST_NAME).write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
    ROW_COUNTS.parent.mkdir(parents=True, exist_ok=True)
    ROW_COUNTS.write_text(row_counts_text(files), encoding="utf-8")
    print(f"synced {len(files)} files from iOS {full_commit[:8]} (content v{content_version}, game {game_version})")
    return 0


def check() -> int:
    manifest_path = ASSETS_DIR / MANIFEST_NAME
    if not manifest_path.is_file():
        print(f"missing {manifest_path.relative_to(REPO_ROOT)}; run the sync", file=sys.stderr)
        return 1
    expected = json.loads(manifest_path.read_text(encoding="utf-8"))["files"]
    actual = asset_files()
    problems = []
    for rel in sorted(set(expected) - set(actual)):
        problems.append(f"{rel}: missing")
    for rel in sorted(set(actual) - set(expected)):
        problems.append(f"{rel}: not in {MANIFEST_NAME}")
    for rel in sorted(set(expected) & set(actual)):
        if sha256((ASSETS_DIR / rel).read_bytes()) != expected[rel]:
            problems.append(f"{rel}: sha256 differs from {MANIFEST_NAME} (hand edit? re-run the sync)")
    if not problems:
        present = {rel: (ASSETS_DIR / rel).read_bytes() for rel in expected}
        if not ROW_COUNTS.is_file() or ROW_COUNTS.read_text(encoding="utf-8") != row_counts_text(present):
            problems.append(f"{ROW_COUNTS.relative_to(REPO_ROOT)}: does not match the assets (re-run the sync)")
    for p in problems:
        print(p, file=sys.stderr)
    if problems:
        print(f"guidedata check failed: {len(problems)} problem(s)", file=sys.stderr)
        return 1
    print(f"guidedata check ok: {len(expected)} files match {MANIFEST_NAME}")
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--check", action="store_true", help="verify the assets against MANIFEST.json and exit")
    parser.add_argument("--ios", type=Path, default=None,
                        help="iOS repo path (default: StardewValleyGuide beside this repo's main checkout)")
    parser.add_argument("--commit", default=DEFAULT_COMMIT, help=f"iOS commit to copy (default {DEFAULT_COMMIT})")
    args = parser.parse_args()
    return check() if args.check else sync(args.ios or default_ios_repo(), args.commit)


if __name__ == "__main__":
    sys.exit(main())
