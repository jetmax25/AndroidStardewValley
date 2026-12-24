#!/usr/bin/env python3
"""Copy the iOS Guide Assistant knowledge bundle into the Android app (ASV-680).

Sync (needs the iOS repo; it is read with `git show`, never checked out):

    python3 tools/sync_ios_knowledge.py [--ios-repo PATH] [--commit SHA]

copies the three built files of `GuideKnowledgeBundle` at the pinned commit, byte for byte, into
`app/src/main/assets/knowledge/`, removes anything else there, and writes `SYNC_MANIFEST.json`
(`iosCommit` and each file's sha256). The name is not `MANIFEST.json`: iOS's own `manifest.json`
is copied into the same folder, and on a case-insensitive file system (macOS) the two are one file.

Check (no iOS repo needed; the JVM tests repeat it):

    python3 tools/sync_ios_knowledge.py --check

exits non-zero when a file was hand-edited, added or removed since the last sync.
The corpus is not built here (iOS `tools/guide_knowledge_build.py` is not ported). No network.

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
ASSETS_DIR = REPO_ROOT / "app" / "src" / "main" / "assets" / "knowledge"
MANIFEST_NAME = "SYNC_MANIFEST.json"
DEFAULT_COMMIT = "034ccf35"
IOS_BUNDLE = "Packages/GuideKnowledge/Sources/GuideKnowledge/Resources/GuideKnowledgeBundle"
FILES = ("entity_routes.json", "knowledge_chunks.json", "manifest.json")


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


def git(ios_repo: Path, *args: str) -> bytes:
    return subprocess.run(["git", "-C", str(ios_repo), *args], check=True, capture_output=True).stdout


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def asset_files() -> list[str]:
    if not ASSETS_DIR.is_dir():
        return []
    return sorted(
        p.relative_to(ASSETS_DIR).as_posix()
        for p in ASSETS_DIR.rglob("*")
        if p.is_file() and not p.name.startswith(".") and p.name != MANIFEST_NAME
    )


def sync(ios_repo: Path, commit: str) -> int:
    full_commit = git(ios_repo, "rev-parse", "--verify", commit + "^{commit}").decode().strip()
    files = {name: git(ios_repo, "show", f"{full_commit}:{IOS_BUNDLE}/{name}") for name in FILES}
    ASSETS_DIR.mkdir(parents=True, exist_ok=True)
    for stale in set(asset_files()) - set(files):
        (ASSETS_DIR / stale).unlink()
    for name, data in files.items():
        (ASSETS_DIR / name).write_bytes(data)
    manifest = {"iosCommit": full_commit, "files": {name: sha256(files[name]) for name in FILES}}
    (ASSETS_DIR / MANIFEST_NAME).write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
    print(f"synced {len(files)} files from iOS {full_commit[:8]}")
    return 0


def check() -> int:
    manifest_path = ASSETS_DIR / MANIFEST_NAME
    if not manifest_path.is_file():
        print(f"missing {manifest_path.relative_to(REPO_ROOT)}; run the sync", file=sys.stderr)
        return 1
    expected = json.loads(manifest_path.read_text(encoding="utf-8"))["files"]
    actual = asset_files()
    problems = [f"{name}: not listed in {MANIFEST_NAME}" for name in actual if name not in expected]
    for name in FILES:
        if name not in expected:
            problems.append(f"{name}: not listed in {MANIFEST_NAME}")
    for name, digest in sorted(expected.items()):
        if name not in actual:
            problems.append(f"{name}: missing")
        elif sha256((ASSETS_DIR / name).read_bytes()) != digest:
            problems.append(f"{name}: sha256 differs from {MANIFEST_NAME} (hand edit? re-run the sync)")
    for problem in problems:
        print(problem, file=sys.stderr)
    if problems:
        print(f"knowledge check failed: {len(problems)} problem(s)", file=sys.stderr)
        return 1
    print(f"knowledge check ok: {len(expected)} files match {MANIFEST_NAME}")
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--check", action="store_true", help=f"verify the assets against {MANIFEST_NAME} and exit")
    parser.add_argument("--ios-repo", type=Path, default=None,
                        help="iOS repo path (default: StardewValleyGuide beside this repo's main checkout)")
    parser.add_argument("--commit", default=DEFAULT_COMMIT, help=f"iOS commit to copy (default {DEFAULT_COMMIT})")
    args = parser.parse_args()
    return check() if args.check else sync(args.ios_repo or default_ios_repo(), args.commit)


if __name__ == "__main__":
    sys.exit(main())
