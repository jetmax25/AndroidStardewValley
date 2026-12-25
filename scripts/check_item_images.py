#!/usr/bin/env python3
"""List guide entries whose image does not resolve to a drawable.

Mirrors the resource names the app builds in:

- ImageUtil.getImageId (missing name -> R.drawable.default_image)
- AssetNames for crops, fish, gifts, museum items, bundle items, and bundles
- LostBook (misc_lost_book, shared by every book)
- Villager (villager_<name>, also used for gift-reaction portraits)
- MuseumItemCollection, FarmType, Season
- LegendaryFishingLocation map and location sprites for the original five
  legends. Later legends show location text and do not load a map sprite.

Every legacy name is first mapped to the exported iOS sprite (sv_*, in
res/drawable-nodpi) the way ImageUtil does (AssetNames.iosSpriteDrawable);
only names with no iOS equivalent fall back to the legacy res/drawable file.
The script also runs `tools/export_ios_sprites.py --check` first.

Names listed in app/src/test/resources/known_placeholder_drawables.txt are
the intentional default_image fallbacks. They are not missing. A name that
is neither a file nor on that list is missing.

The 93 wiki-sourced drawables added in 46573aa were deleted (ASV-105, D6).
tools/wiki_sprites_46573aa.tsv lists their sha256 and the iOS sprite or
default_image each old name now uses. The script fails if any file under
app/src/main/res has one of those sha256s.

Run from anywhere:

    python3 scripts/check_item_images.py

Exits 0 when nothing is missing, 1 otherwise. It also keeps
app/src/test/resources/legacy_sprite_rule_cases.tsv (every legacy name and the
iOS sprite this rule picks) current; AssetNamesTest checks the Kotlin rule
against it. `--write-rule-cases` rewrites that file.
"""

from __future__ import annotations

import hashlib
import json
import re
import subprocess
import sys
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DRAWABLE = ROOT / "app" / "src" / "main" / "res" / "drawable"
NODPI = ROOT / "app" / "src" / "main" / "res" / "drawable-nodpi"
EXPORT_TOOL = ROOT / "tools" / "export_ios_sprites.py"
RULE_CASES = ROOT / "app" / "src" / "test" / "resources" / "legacy_sprite_rule_cases.tsv"
RAW = ROOT / "app" / "src" / "main" / "res" / "raw"
ALLOWLIST = ROOT / "app" / "src" / "test" / "resources" / "known_placeholder_drawables.txt"
RES = ROOT / "app" / "src" / "main" / "res"
WIKI_SPRITES = ROOT / "tools" / "wiki_sprites_46573aa.tsv"

RESOURCE_NAME = re.compile(r"^[a-z_][a-z0-9_]*$")


QUALITY_PARENS = re.compile(r"(?i)\s*\([^)]*quality[^)]*\)")
QUALITY_PREFIX = re.compile(
    r"(?i)^(silver or better quality|gold or iridium quality|gold quality|silver quality)\s+"
)
QUALITY_SUFFIX = re.compile(r"(?i)\s+(silver|gold|iridium) quality$")
MONEY = re.compile(r"\d+_\d+g|\d+g")
ITEM_ALIASES = {
    "oripment": "orpiment",
    "dwavish helm": "dwarvish helm",
    "triple shot expresso": "triple shot espresso",
    "pina colada": "pina colada",
    "piña colada": "pina colada",
    "more wood": "wood",
    "cranberries seeds": "cranberry seeds",
    "rabbits foot": "rabbit's foot",
    "farmers lunch": "farmer's lunch",
    "large egg": "large egg white",
    "large brown egg": "large egg brown",
}
BUNDLE_ALIASES = {
    "g2500": "2,500",
    "g5000": "5,000",
    "g10000": "10,000",
    "g25000": "25,000",
}


CROP_PHASE = re.compile(r"item_(.+)_phase_(\d+)")
LEGACY_TO_IOS = (
    (re.compile(r"item_(.+)"), "sv_{}"),
    (re.compile(r"villager_(.+)"), "sv_{}"),
    (re.compile(r"season_(.+)"), "sv_{}"),
    (re.compile(r"community_center_bundle_(.+)"), "sv_{}_bundle"),
    (re.compile(r"misc_map_(.+)"), "sv_map_{}"),
    (re.compile(r"misc_location_(.+)"), "sv_{}_location"),
    (re.compile(r"misc_(.+)"), "sv_{}"),
)


def load_wiki_sprites() -> list[tuple[str, str, str]]:
    """(sha256, file, replacement) for each wiki-sourced drawable deleted by ASV-105."""
    rows = []
    for line in WIKI_SPRITES.read_text().splitlines():
        if line and not line.startswith("#"):
            sha, name, replacement = line.split("\t")[:3]
            rows.append((sha, name, replacement))
    return rows


# Legacy name -> chosen replacement (sv_* or default_image). Mirrors AssetNames.WIKI_SPRITE_REPLACEMENTS.
WIKI_SPRITE_REPLACEMENTS = {Path(name).stem: replacement for _, name, replacement in load_wiki_sprites()}


def wiki_sprites_in_res() -> list[str]:
    """Files under app/src/main/res whose bytes match one of the 46573aa wiki sprites."""
    hashes = {sha for sha, _, _ in load_wiki_sprites()}
    return sorted(
        str(path.relative_to(ROOT))
        for path in RES.rglob("*")
        if path.is_file() and hashlib.sha256(path.read_bytes()).hexdigest() in hashes
    )


def ios_sprite_drawable(legacy: str, exists) -> str | None:
    """Keep in sync with AssetNames.iosSpriteDrawable."""
    replacement = WIKI_SPRITE_REPLACEMENTS.get(legacy)
    if replacement is not None:
        return replacement if replacement.startswith("sv_") and exists(replacement) else None
    phase = CROP_PHASE.fullmatch(legacy)
    if phase:
        crop, number = phase.group(1), int(phase.group(2))
        direct = f"sv_{crop}_phase_{number}"
        if exists(direct):
            return direct
        harvest = f"sv_{crop}_harvest"
        if number > 1 and exists(f"sv_{crop}_phase_{number - 1}") and exists(harvest):
            return harvest
        return None
    for pattern, template in LEGACY_TO_IOS:
        match = pattern.fullmatch(legacy)
        if match:
            candidate = template.format(match.group(1))
            return candidate if exists(candidate) else None
    return None


def load_allowlist() -> set[str]:
    names: set[str] = set()
    for line in ALLOWLIST.read_text().splitlines():
        line = line.split("#", 1)[0].strip()
        if line:
            names.add(line)
    return names


def slug(value: str) -> str:
    """Keep in sync with AssetNames.slug."""
    return re.sub(r"\W+", "_", value.lower()).strip("_")


def item_drawable(name: str) -> str:
    """Keep in sync with AssetNames.itemDrawable."""
    cleaned = QUALITY_SUFFIX.sub(
        "", QUALITY_PREFIX.sub("", QUALITY_PARENS.sub("", name.strip()))
    ).strip()
    cleaned = ITEM_ALIASES.get(cleaned.lower(), cleaned)
    slugged = slug(cleaned)
    if not slugged:
        return "default_image"
    if MONEY.fullmatch(slugged):
        return "item_gold"
    return f"item_{slugged}"


def bundle_resource(name: str) -> str:
    """Keep in sync with AssetNames.bundleDrawable."""
    cleaned = re.sub(r"^(Remix|Joja):\s*", "", name)
    cleaned = cleaned.lower().replace("bundle", "").strip().replace("'", "")
    cleaned = BUNDLE_ALIASES.get(cleaned, cleaned)
    return f"community_center_bundle_{slug(cleaned)}"


def check_normalizer() -> None:
    expected = {
        "Wine Silver Quality": "item_wine",
        "Ancient Fruit (Gold Quality)": "item_ancient_fruit",
        "Void Salmon (Gold or iridium Quality)": "item_void_salmon",
        "Silver or better quality Wine": "item_wine",
        "Gold quality Ancient Fruit": "item_ancient_fruit",
        "Parsnip High Quality": "item_parsnip_high_quality",
        "2,500g": "item_gold",
        "10,000g": "item_gold",
        "25,000g": "item_gold",
        "Gold Bar": "item_gold_bar",
        "Wild Horseradish": "item_wild_horseradish",
        "Quality Fertilizer": "item_quality_fertilizer",
        "Piña Colada": "item_pina_colada",
    }
    for name, resource in expected.items():
        actual = item_drawable(name)
        if actual != resource:
            raise SystemExit(f"normalizer mismatch for {name!r}: {actual} != {resource}")
    if bundle_resource("Blacksmith's Bundle") != "community_center_bundle_blacksmiths":
        raise SystemExit("bundle normalizer mismatch")
    if bundle_resource("Remix: Blacksmiths Bundle") != "community_center_bundle_blacksmiths":
        raise SystemExit("remix bundle normalizer mismatch")
    if bundle_resource("2,500 Bundle") != "community_center_bundle_2_500":
        raise SystemExit("vault bundle normalizer mismatch")
    if bundle_resource("The Missing Bundle") != "community_center_bundle_the_missing":
        raise SystemExit("missing bundle normalizer mismatch")


def main() -> int:
    check_normalizer()
    if not DRAWABLE.is_dir():
        print(f"drawable directory not found: {DRAWABLE}", file=sys.stderr)
        return 1

    wiki_files = wiki_sprites_in_res()
    if wiki_files:
        print("wiki-sourced sprites from 46573aa are in res/ (D6, ASV-105):")
        for path in wiki_files:
            print(path)
        return 1

    export_check = subprocess.run(
        [sys.executable, str(EXPORT_TOOL), "--check"], capture_output=True, text=True
    )
    if export_check.returncode != 0:
        print(export_check.stdout + export_check.stderr, end="")
        print("export_ios_sprites.py --check failed")
        return 1

    legacy = {path.stem for path in DRAWABLE.iterdir() if path.is_file()}
    ios = {path.stem for path in NODPI.iterdir() if path.is_file()} if NODPI.is_dir() else set()
    missing: list[tuple[str, str, str, str]] = []
    checked: Counter[str] = Counter()
    sources: Counter[str] = Counter()
    referenced: set[str] = set()

    def resolves(resource: str) -> str | None:
        """Which drawable ImageUtil.findImageId lands on, or None."""
        if not RESOURCE_NAME.match(resource):
            return None
        sprite = ios_sprite_drawable(resource, ios.__contains__)
        if sprite:
            return sprite
        return resource if resource in legacy else None

    def expect(kind: str, entry: str, resource: str, note: str) -> None:
        checked[kind] += 1
        referenced.add(resource)
        found = resolves(resource)
        if found is None:
            missing.append((kind, entry, resource, note))
        else:
            sources["ios" if found.startswith("sv_") else "legacy"] += 1

    crops = json.loads((RAW / "crops.json").read_text())
    for name, data in crops.items():
        expect("crop", name, item_drawable(name), "ImageUtil falls back to default_image")
        seeds = data.get("Seeds")
        if seeds:
            expect(
                "crop-seed",
                f"{name} / {seeds}",
                item_drawable(seeds),
                "getSeedImageId falls back to the crop icon",
            )
        else:
            seed_resource = f"item_{slug(name)}_seeds"
            expect(
                "crop-seed",
                name,
                seed_resource,
                "getSeedImageId falls back to the crop icon",
            )
        stages = data.get("Stages") or []
        nonzero = sum(1 for stage in stages if stage)
        # CropRepository shows a planting frame plus one frame per growth stage.
        # Mixed seeds have an empty stage list and no growth art.
        phase_count = (1 + nonzero) if nonzero else 0
        for index in range(phase_count):
            expect(
                "crop-stage",
                f"{name} phase {index + 1}",
                f"item_{slug(name)}_phase_{index + 1}",
                "ImageUtil falls back to default_image",
            )
        if int(data.get("Regrowth Days") or 0) > 0:
            regrowth = (
                "item_broccoli_phase_4"
                if name == "Broccoli"
                else f"item_{slug(name)}_regrowth"
            )
            expect(
                "crop-regrowth",
                name,
                regrowth,
                "ImageUtil falls back to default_image",
            )

    for name in json.loads((RAW / "fishes.json").read_text()):
        expect("fish", name, item_drawable(name), "ImageUtil falls back to default_image")

    for filename, kind in (("minerals.json", "mineral"), ("artifacts.json", "artifact")):
        for name in json.loads((RAW / filename).read_text()):
            expect(kind, name, item_drawable(name), "ImageUtil falls back to default_image")

    for name in json.loads((RAW / "lost_books.json").read_text()):
        expect("lost-book", name, "misc_lost_book", "ImageUtil falls back to default_image")

    villagers = json.loads((RAW / "villagers.json").read_text())
    seen_villagers = set()
    for name in villagers:
        seen_villagers.add(name)
        # Villager lowercases the name and does not replace punctuation.
        expect(
            "villager",
            name,
            f"villager_{name.lower()}",
            "ImageUtil falls back to default_image",
        )

    gifts = json.loads((RAW / "gift_reactions.json").read_text())
    seen_gifts = set()
    for gift in gifts:
        name = gift["giftName"]
        if name not in seen_gifts:
            seen_gifts.add(name)
            expect("gift", name, item_drawable(name), "ImageUtil falls back to default_image")
        for villager_name in gift["reactions"]:
            if villager_name in seen_villagers:
                continue
            seen_villagers.add(villager_name)
            expect(
                "villager",
                villager_name,
                f"villager_{villager_name.lower()}",
                "gift reaction portrait falls back to default_image",
            )

    community_center = json.loads((RAW / "community_center.json").read_text())
    for room in community_center.values():
        for bundle_name, bundle in room.get("Bundles", {}).items():
            expect(
                "bundle",
                bundle_name,
                bundle_resource(bundle_name),
                "ImageUtil falls back to default_image",
            )
            for item_name in bundle.get("Items", {}):
                expect(
                    "cc-item",
                    f"{item_name} [{bundle_name}]",
                    item_drawable(item_name),
                    "ImageUtil falls back to default_image",
                )

    for farm in (
        "Standard",
        "Riverland",
        "Forest",
        "Hilltop",
        "Wilderness",
        "Four Corners",
        "Beach",
        "Meadowlands",
    ):
        expect("farm", farm, f"farm_type_{slug(farm)}", "ImageUtil falls back to default_image")
    for season in ("Fall", "Winter", "Spring", "Summer"):
        expect("season", season, f"season_{season.lower()}", "ImageUtil falls back to default_image")

    # The old fish location page drew map sprites for the five legendary fish only.
    for fish_name in ("Angler", "Crimsonfish", "Glacierfish", "Legend", "Mutant Carp"):
        map_slug = slug(fish_name)
        expect(
            "legendary-map",
            fish_name,
            f"misc_map_{map_slug}",
            "getMapImageId falls back to default_image",
        )
        expect(
            "legendary-location",
            fish_name,
            f"misc_location_{map_slug}",
            "getLocationImageId falls back to default_image",
        )

    for name, resource in (
        ("Minerals", "item_diamond"),
        ("Artifacts", "misc_artifact"),
        ("Lost Books", "misc_lost_book"),
    ):
        expect("museum-collection", name, resource, "hardcoded collection drawable")

    # Every referenced name and every legacy file, with this script's rule result. AssetNamesTest
    # checks the Kotlin rule gives the same answer for every line.
    cases = "".join(
        f"{name}\t{ios_sprite_drawable(name, ios.__contains__) or '-'}\n"
        for name in sorted(referenced | legacy)
    )
    header = "# legacy name<TAB>iOS sprite or -. Written by scripts/check_item_images.py --write-rule-cases.\n"
    if "--write-rule-cases" in sys.argv[1:]:
        RULE_CASES.write_text(header + cases)
    elif not RULE_CASES.is_file() or RULE_CASES.read_text() != header + cases:
        print(f"{RULE_CASES.relative_to(ROOT)} is stale; run scripts/check_item_images.py --write-rule-cases")
        return 1

    allowlist = load_allowlist()
    unexpected = [row for row in missing if row[2] not in allowlist]
    placeholders = [row for row in missing if row[2] in allowlist]
    stale = sorted(name for name in allowlist if resolves(name) is not None)

    print(f"checked {sum(checked.values())} image references")
    print(f"ios sprites {sources['ios']}, legacy drawables {sources['legacy']}")
    wiki_placeholders = sorted(
        {row[2] for row in placeholders if WIKI_SPRITE_REPLACEMENTS.get(row[2]) == "default_image"}
    )
    print(f"placeholders {len(placeholders)}")
    print(
        f"of which {len(wiki_placeholders)} names are expected: their 46573aa wiki sprite was "
        "replaced by default_image (tools/wiki_sprites_46573aa.tsv)"
    )
    if stale:
        print("placeholder list includes files that now exist:")
        for name in stale:
            print(name)
        return 1
    if unexpected:
        print(f"missing {len(unexpected)}")
        for kind, entry, resource, note in unexpected:
            print(f"{kind}\t{entry}\t{resource}\t{note}")
        return 1

    print("missing 0")
    return 0


if __name__ == "__main__":
    sys.exit(main())
