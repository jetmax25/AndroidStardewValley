#!/usr/bin/env python3
"""Copy the iOS String Catalog translations into the Android app (ASV-660, decision D9).

Sync (needs the iOS repo; it is read with `git show`, never checked out):

    python3 tools/sync_ios_strings.py sync [--ios PATH] [--commit 034ccf35]

writes `app/src/main/assets/i18n/ios/{es,pt-BR,de,fr,zh-Hans,ja}.json` plus `MANIFEST.json` (commit, sha256 per
file) from every `*.xcstrings` catalog at the commit, except `InfoPlist` and `AppShortcuts` (Siri is skipped, D5).
The output depends only on the commit: keys and tables are sorted.

A language file is `{"strings": {key: value}, "tables": {table: {key: value}}}`. A value is a string,
`{"plural": {"one", "other"}}`, or `{"value": "…%#@name@…", "subs": {name: {"arg": n, "plural": {…}}}}`.
`table` is the iOS package name (`StardewValleyGuide` and `StardewGuideWidgets` for the app targets). `tables` holds
only the keys whose translations differ between catalogs; their `strings` value is the one most tables use (ties:
the first table by name).

Check (no iOS repo needed; CI's JVM tests repeat the sha256 check):

    python3 tools/sync_ios_strings.py --check

Find the key for an English text (needs the iOS repo):

    python3 tools/sync_ios_strings.py --find "Mark done"

Android-only and reworded strings are not here: they are hand-written in `app/src/main/assets/i18n/android/`.

Standard library only.
"""

from __future__ import annotations

import argparse
import collections
import hashlib
import json
import re
import subprocess
import sys
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parent.parent
ASSETS_DIR = REPO_ROOT / "app" / "src" / "main" / "assets" / "i18n" / "ios"
MANIFEST_NAME = "MANIFEST.json"
DEFAULT_COMMIT = "034ccf35"
LANGUAGES = ("es", "pt-BR", "de", "fr", "zh-Hans", "ja")
SKIPPED_CATALOGS = ("InfoPlist.xcstrings", "AppShortcuts.xcstrings")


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


def table_of(path: str) -> str:
    """`Packages/<table>/…` or `StardewValleyGuide/<target>/…` -> the package or target name."""
    return path.split("/")[1]


def catalogs(ios_repo: Path, commit: str) -> list[tuple[str, dict]]:
    """(table, catalog) for every translated catalog at `commit`, in path order."""
    listing = git(ios_repo, "ls-tree", "-r", "--name-only", commit).decode("utf-8").splitlines()
    out = []
    for path in sorted(listing):
        name = path.rsplit("/", 1)[-1]
        if not name.endswith(".xcstrings") or name in SKIPPED_CATALOGS:
            continue
        out.append((table_of(path), json.loads(git(ios_repo, "show", f"{commit}:{path}"))))
    return out


def plural(node: dict, where: str) -> dict[str, str]:
    forms = node["variations"]["plural"]
    unknown = set(forms) - {"one", "other"}
    if unknown or "other" not in forms:
        raise SystemExit(f"{where}: unsupported plural forms {sorted(forms)}")
    return {cat: forms[cat]["stringUnit"]["value"] for cat in forms}


def convert(localization: dict, where: str):
    """One language's xcstrings localization as an asset value."""
    keys = set(localization)
    if keys == {"stringUnit"}:
        return localization["stringUnit"]["value"]
    if keys == {"variations"} and set(localization["variations"]) == {"plural"}:
        return {"plural": plural(localization, where)}
    if keys == {"stringUnit", "substitutions"}:
        return {
            "value": localization["stringUnit"]["value"],
            "subs": {
                name: {"arg": sub["argNum"], "plural": plural(sub, f"{where} {name}")}
                for name, sub in localization["substitutions"].items()
            },
        }
    raise SystemExit(f"{where}: unsupported localization shape {sorted(keys)}")


def canonical(value) -> str:
    return json.dumps(value, ensure_ascii=False, sort_keys=True)


def language_file(found: list[tuple[str, dict]], language: str) -> dict:
    by_key: dict[str, dict[str, object]] = collections.defaultdict(dict)
    for table, catalog in found:
        for key, entry in catalog["strings"].items():
            localization = entry.get("localizations", {}).get(language)
            if entry.get("shouldTranslate") is False or localization is None:
                continue
            by_key[key][table] = convert(localization, f"{table} {key!r} {language}")
    strings, tables = {}, collections.defaultdict(dict)
    for key, values in by_key.items():
        counts = collections.Counter(canonical(v) for v in values.values())
        first_table = {}
        for table in sorted(values):
            first_table.setdefault(canonical(values[table]), table)
        winner = min(counts, key=lambda c: (-counts[c], first_table[c]))
        strings[key] = json.loads(winner)
        if len(counts) > 1:
            for table, value in values.items():
                tables[table][key] = value
    return {"strings": strings, "tables": tables}


def text_of(data) -> str:
    return json.dumps(data, ensure_ascii=False, sort_keys=True, indent=1) + "\n"


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def sync(ios_repo: Path, commit: str) -> int:
    full_commit = git(ios_repo, "rev-parse", "--verify", commit + "^{commit}").decode().strip()
    found = catalogs(ios_repo, full_commit)
    if not found:
        raise SystemExit(f"no catalogs at {full_commit}")
    ASSETS_DIR.mkdir(parents=True, exist_ok=True)
    hashes = {}
    conflicting = set()
    for language in LANGUAGES:
        data = language_file(found, language)
        conflicting.update(key for values in data["tables"].values() for key in values)
        encoded = text_of(data).encode("utf-8")
        (ASSETS_DIR / f"{language}.json").write_bytes(encoded)
        hashes[f"{language}.json"] = sha256(encoded)
        print(f"{language}: {len(data['strings'])} keys")
    (ASSETS_DIR / MANIFEST_NAME).write_text(
        text_of({"iosCommit": full_commit, "files": hashes}), encoding="utf-8")
    print(f"synced {len(found)} catalogs from iOS {full_commit[:8]}; {len(conflicting)} keys differ between tables")
    return 0


def check() -> int:
    manifest_path = ASSETS_DIR / MANIFEST_NAME
    if not manifest_path.is_file():
        print(f"missing {manifest_path}; run the sync", file=sys.stderr)
        return 1
    listed = json.loads(manifest_path.read_text(encoding="utf-8"))["files"]
    problems = []
    if set(listed) != {f"{language}.json" for language in LANGUAGES}:
        problems.append(f"the manifest does not list the six languages: {sorted(listed)}")
    present = {p.name for p in ASSETS_DIR.iterdir() if p.is_file() and not p.name.startswith(".")} - {MANIFEST_NAME}
    problems += [f"not in the manifest: {name}" for name in sorted(present - set(listed))]
    for name, digest in sorted(listed.items()):
        path = ASSETS_DIR / name
        if not path.is_file():
            problems.append(f"missing: {name}")
        elif sha256(path.read_bytes()) != digest:
            problems.append(f"edited by hand: {name}")
    if problems:
        print("\n".join(problems), file=sys.stderr)
        print("re-run: python3 tools/sync_ios_strings.py sync", file=sys.stderr)
        return 1
    print(f"ok: {len(listed)} translation files match the manifest")
    return 0


def plain(text: str) -> str:
    """Positional and plain specifiers alike, so "%1$@ Farm" matches "%@ Farm"."""
    return re.sub(r"%\d+\$", "%", text)


def english_texts(key: str, localization: dict) -> list[str]:
    texts = [key]
    if "stringUnit" in localization:
        value = localization["stringUnit"]["value"]
        texts.append(value)
        for name, sub in localization.get("substitutions", {}).items():
            for cat, body in sub["variations"]["plural"].items():
                form = body["stringUnit"]["value"].replace("%arg", "%" + sub.get("formatSpecifier", "lld"))
                texts.append(re.sub(r"%(\d+\$)?#@" + re.escape(name) + "@", lambda _: form, value))
    forms = localization.get("variations", {}).get("plural", {})
    texts += [body["stringUnit"]["value"] for body in forms.values()]
    return texts


def find(ios_repo: Path, commit: str, english: str) -> int:
    wanted = plain(english)
    matches = collections.defaultdict(list)
    for table, catalog in catalogs(ios_repo, commit):
        for key, entry in catalog["strings"].items():
            localization = entry.get("localizations", {}).get("en", {})
            if any(plain(text) == wanted for text in english_texts(key, localization)):
                matches[key].append(table)
    if not matches:
        print(f"no iOS key for {english!r}: add it to app/src/main/assets/i18n/android/<group>.json", file=sys.stderr)
        return 1
    differing = set()
    for language in LANGUAGES:
        data = language_file(catalogs(ios_repo, commit), language)
        differing.update(key for values in data["tables"].values() for key in values)
    for key, tables in sorted(matches.items()):
        note = "  (translations differ between tables: use trc, or trnc for a counted string)" if key in differing else ""
        print(f"{json.dumps(key, ensure_ascii=False)}  [{', '.join(tables)}]{note}")
    return 0


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    parser.add_argument("command", nargs="?", choices=["sync"])
    parser.add_argument("--check", action="store_true", help="fail on a hand edit; needs no iOS repo")
    parser.add_argument("--find", metavar="ENGLISH", help="print the iOS key(s) and tables for an English text")
    parser.add_argument("--ios", type=Path, default=None, help="path of the iOS repo")
    parser.add_argument("--commit", default=DEFAULT_COMMIT)
    args = parser.parse_args(argv)
    if sum([args.command == "sync", args.check, args.find is not None]) != 1:
        parser.error("give one of: sync, --check, --find")
    if args.check:
        return check()
    ios_repo = args.ios or default_ios_repo()
    if args.find is not None:
        return find(ios_repo, args.commit, args.find)
    return sync(ios_repo, args.commit)


if __name__ == "__main__":
    sys.exit(main())
