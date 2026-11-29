# ASV-005: Replace the wiki sprites with the iOS sprite sets

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | data | — |

**Parity row:** `docs/parity/MATRIX.md` → Sprites (decision D6)
**iOS reference (at `034ccf35`):** `StardewValleyGuide/StardewValleyGuide/Assets/*.xcassets` (all catalogs, incl. `TabIcons`, `Icons`, `Seasons`, `Weather`, `Villagers`, `FishLocations`, `Crop Phases`), `Packages/GuideData/Resources/Items.json` (`spriteKey`), `Packages/CoreUI/Sources/CoreUI/Foundation/StardewArt*.swift`

## Scope

- `tools/export_ios_sprites.py` (stdlib only): for every `.imageset` in the iOS catalogs at the pinned commit, take the highest-scale PNG and write it to `app/src/main/res/drawable-nodpi/sv_<normalised name>.png` (lowercase, `[a-z0-9_]`, collisions resolved deterministically: ~224 names repeat across catalogs and 10 pairs differ only by case — identical bytes share one drawable; otherwise the later catalog in sorted order gets `sv_<catalog slug>_<name>`; every collision is listed in `SPRITES.json`). Write `app/src/main/assets/sprites/SPRITES.json`: iOS imageset name → drawable name + sha256 + source catalog. `--check` mode verifies committed files against it; hook it into `scripts/check_item_images.py`.
- `SpriteResolver` (Kotlin, `com.pickledgames.stardewvalleyguide.ui.sprites`): iOS imageset name / `spriteKey` → `@DrawableRes`, with a clear fallback sprite.
- Old screens: re-point `utils/AssetNames.kt` / `ImageUtil.kt` lookups at the exported sprites where an iOS equivalent exists, then delete the wiki-sourced drawables added in `46573aa` that are no longer referenced. Update `docs/ios-asset-reuse.json`, `tools/check_reference_data.py` (it scans only `res/drawable` today) and `scripts/check_item_images.py` accordingly — this ticket is their only editor in sprint 1, and note in `docs/CONTENT_AUDIT.md` that art now follows the iOS stance (D6).
- Tests: every `spriteKey` in iOS `Items.json` that is non-null resolves to an exported drawable (the export tool copies the iOS `Items.json` `spriteKey` list into `app/src/test/resources/ios_sprite_keys.txt`; tests read that, never the iOS repo, and do not depend on ASV-004); `AssetNamesTest` updated.

## Out of scope

- The guide-data loader (ASV-004). Any new screen.

## Acceptance criteria

- [ ] `python3 tools/export_ios_sprites.py --check` exits 0; a changed PNG byte (tried, reverted) fails it.
- [ ] Old screens still show a real icon for every item: `scripts/check_item_images.py` reports 0 placeholders and 0 missing.
- [ ] No drawable from `46573aa` remains unless still referenced and listed in Close-out with why.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out
