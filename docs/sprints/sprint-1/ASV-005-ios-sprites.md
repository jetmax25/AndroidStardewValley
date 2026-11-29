# ASV-005: Replace the wiki sprites with the iOS sprite sets

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | data | — |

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

- [x] `python3 tools/export_ios_sprites.py --check` exits 0; a changed PNG byte (tried, reverted) fails it.
- [x] Old screens still show a real icon for every item: `scripts/check_item_images.py` reports 0 placeholders and 0 missing.
- [x] No drawable from `46573aa` remains unless still referenced and listed in Close-out with why.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Export reads the iOS repo through `git ls-tree`/`git cat-file` at `034ccf35` (repo found via `--ios-repo`, `IOS_REPO`, or a sibling `StardewValleyGuide`); `--check` needs no iOS repo. | Never checks anything out in the iOS repo; CI can run `--check`. |
| Normalised name = lowercase, each run of non-`[a-z0-9]` -> one `_`, trimmed. Sort order for collisions = path under `Assets/` (catalog first, code-point order). | Deterministic and matches Android resource rules. Result: 1218 imagesets -> 1025 drawables, 233 collision groups (224 repeated names + case/punctuation pairs), all listed under `collisions` in SPRITES.json. |
| The `sprites` lookup is keyed by exact imageset name; a name repeated with different bytes keeps the first in sort order (e.g. `CookedDishes` over `Giftable Items`). `SpriteIndex` tries the exact name, then `sv_<normalised>`. | Xcode's single namespace leaves duplicates undefined; one fixed rule. `Fish_Icon`/`fish_icon` stay distinct (`sv_tabicons_fish_icon`/`sv_fish_icon`). |
| File extension follows the bytes: 1022 PNG, 2 JPEG (`AdBanner`, `dreamlight`), 1 WebP (`Leo`, named `.png` on iOS). | aapt rejects mislabelled files; bytes stay identical to iOS. |
| Every imageset is exported, including ad/marketing art (`AC_List` 1.5 MB, Purchase catalog). | Scope says every imageset; trimming is a follow-up. |
| `SpriteResolver` fallback = existing `R.drawable.default_image`. | Same placeholder the old screens already use. |
| Legacy names map to iOS sprites by a fixed rule (`AssetNames.iosSpriteDrawable`; one Python copy in `scripts/check_item_images.py`, see the last row): `item_/villager_/season_/misc_<x>` -> `sv_<x>`, bundles -> `sv_<x>_bundle`, `misc_map_<x>` -> `sv_map_<x>`, `misc_location_<x>` -> `sv_<x>_location`, crop phase n -> `sv_<x>_phase_n`, or `sv_<x>_harvest` for the frame after iOS's last phase. | Checked against bytes over the 763 rule-mapped names at `f562338`: 569 byte-identical to the chosen sprite, 89 identical to another iOS copy of the same item, 105 the same item in different (iOS) art. The harvest rule matches every crop iOS has (legacy phase count = iOS phases + 1). |
| Also deleted the 754 legacy `res/drawable` files that the rule now shadows (never reachable by name lookup) and that no layout or `R.drawable` reference uses (22 such shadowed files are kept for those static references). | Without this the APK would carry ~3.2 MB of duplicates, and the files are dead code once lookups prefer the iOS sprite. |
| `docs/ios-asset-reuse.json` rewritten as superseded; its six fish now point at the exported `sv_*` files (same bytes). | Its old `item_*` copies are among the deleted duplicates. |
| Orchestrator ruling (review round 1): the deletion of the 754 shadowed legacy duplicates is accepted. | Recorded as ruled on PR #38. |
| Orchestrator ruling (review round 1): the 93 `46573aa` wiki sprites stay until the S9 cut-over removes the old screens. | Recorded as ruled on PR #38; their removal belongs to the cut-over ticket. |
| Old screens keep their master sizes (D11): the `drawable-nodpi` sprites are not density-scaled, so views that sized from the drawable get fixed dp sizes equal to what master rendered (`list_item_villager` 128x128dp, `list_item_villager_reaction` 50x50dp, `list_item_gift` 48x75dp, `list_item_gift_reaction` 48x50dp, all `fitCenter`), and the three season compound drawables get 48x32dp bounds via `ImageUtil.setLeftDrawable`. Every other image view fed by `ImageUtil` already had fixed dp sizes (or 0dp constraints with a fixed height). | Review round 1, blocking finding 1. |
| `SpriteResolver.warmUp(context)` parses `SPRITES.json` on an Rx IO thread; it is not yet called from `StardewApp` because no shipped screen uses `SpriteResolver` (the first caller, ASV-009, calls it at start-up). | Keeps `StardewApp`, a shared file, out of this diff. |
| The legacy-to-iOS rule has one Python copy (`scripts/check_item_images.py`; `tools/check_reference_data.py` imports it). That script keeps `app/src/test/resources/legacy_sprite_rule_cases.tsv` (917 names with the Python result) current and fails when it is stale; `AssetNamesTest` checks the Kotlin rule against every line. | Review round 1, non-blocking 3. |

## Close-out

- **Export:** `tools/export_ios_sprites.py` -> 1025 files in `app/src/main/res/drawable-nodpi/sv_*` (11.0 MB), `app/src/main/assets/sprites/SPRITES.json`, `app/src/test/resources/ios_sprite_keys.txt` (471 keys). Re-running the export gives byte-identical output.
- **AC1:** `--check` prints `checked 1025 drawables, 927 sprite names` / `errors 0`, exit 0. With one byte of `sv_parsnip.png` changed: `sha256 mismatch app/src/main/res/drawable-nodpi/sv_parsnip.png`, `errors 1`, exit 1; `scripts/check_item_images.py` then also exits 1 (it runs `--check` first). Reverted; exit 0 again.
- **AC2:** `scripts/check_item_images.py`: `checked 1466 image references` / `ios sprites 1329, legacy drawables 137` / `placeholders 0` / `missing 0`.
- **AC3:** none of the 93 drawables from `46573aa` has an iOS equivalent at `034ccf35` (searched by name across all catalogs), and all 93 are still reached by old-screen lookups, so all 93 stay. Removing them would turn them into placeholders (fails AC2). They are:

| Group | Count | Drawables |
|---|---|---|
| bundle cards | 22 | `community_center_bundle_brewers`, `community_center_bundle_bridge`, `community_center_bundle_bus`, `community_center_bundle_childrens`, `community_center_bundle_engineers`, `community_center_bundle_fish_farmers`, `community_center_bundle_foragers`, `community_center_bundle_forest`, `community_center_bundle_garden`, `community_center_bundle_greenhouse`, `community_center_bundle_helpers`, `community_center_bundle_home_cooks`, `community_center_bundle_master_fishers`, `community_center_bundle_minecarts`, `community_center_bundle_panning`, `community_center_bundle_quality_fish`, `community_center_bundle_rare_crops`, `community_center_bundle_spirits_eve`, `community_center_bundle_sticky`, `community_center_bundle_treasure_hunters`, `community_center_bundle_wild_medicine`, `community_center_bundle_winter_star` |
| farm maps | 3 | `farm_type_beach`, `farm_type_four_corners`, `farm_type_meadowlands` |
| items | 14 | `item_acorn`, `item_bone_fragment`, `item_broccoli`, `item_carrot`, `item_maple_seed`, `item_mixed_flower_seeds`, `item_mixed_seeds`, `item_moss`, `item_mystery_box`, `item_powdermelon`, `item_prize_ticket`, `item_rice_shoot`, `item_summer_squash`, `item_tea_sapling` |
| crop frames/seeds: broccoli | 6 | `item_broccoli_phase_1`, `item_broccoli_phase_2`, `item_broccoli_phase_3`, `item_broccoli_phase_4`, `item_broccoli_phase_5`, `item_broccoli_seeds` |
| crop frames/seeds: carrot | 5 | `item_carrot_phase_1`, `item_carrot_phase_2`, `item_carrot_phase_3`, `item_carrot_phase_4`, `item_carrot_seeds` |
| crop frames/seeds: fiber | 6 | `item_fiber_phase_1`, `item_fiber_phase_2`, `item_fiber_phase_3`, `item_fiber_phase_4`, `item_fiber_phase_5`, `item_fiber_seeds` |
| crop frames/seeds: pineapple | 8 | `item_pineapple_phase_1`, `item_pineapple_phase_2`, `item_pineapple_phase_3`, `item_pineapple_phase_4`, `item_pineapple_phase_5`, `item_pineapple_phase_6`, `item_pineapple_regrowth`, `item_pineapple_seeds` |
| crop frames/seeds: powdermelon | 7 | `item_powdermelon_phase_1`, `item_powdermelon_phase_2`, `item_powdermelon_phase_3`, `item_powdermelon_phase_4`, `item_powdermelon_phase_5`, `item_powdermelon_phase_6`, `item_powdermelon_seeds` |
| crop frames/seeds: summer_squash | 8 | `item_summer_squash_phase_1`, `item_summer_squash_phase_2`, `item_summer_squash_phase_3`, `item_summer_squash_phase_4`, `item_summer_squash_phase_5`, `item_summer_squash_phase_6`, `item_summer_squash_regrowth`, `item_summer_squash_seeds` |
| crop frames/seeds: taro_root | 5 | `item_taro_root_phase_1`, `item_taro_root_phase_2`, `item_taro_root_phase_3`, `item_taro_root_phase_4`, `item_taro_root_phase_5` |
| crop frames/seeds: tea_leaves | 4 | `item_tea_leaves_phase_1`, `item_tea_leaves_phase_2`, `item_tea_leaves_phase_3`, `item_tea_leaves_regrowth` |
| crop frames/seeds: unmilled_rice | 5 | `item_unmilled_rice_phase_1`, `item_unmilled_rice_phase_2`, `item_unmilled_rice_phase_3`, `item_unmilled_rice_phase_4`, `item_unmilled_rice_phase_5` |

- **AC4:** `./gradlew assembleDebug testDebugUnitTest` -> `BUILD SUCCESSFUL` (AssetNamesTest 8, SpriteIndexTest 5, ChecklistIdMigrationTest 2; 0 failures; after review round 1); `tools/check_reference_data.py` -> `Reference data ok. 830 image names checked, 0 use the placeholder.`; `scripts/check_item_images.py` -> `missing 0`.
- **APK size (debug):** before 46,731,812 bytes; after 54,850,109 bytes (+8.1 MB: +11.0 MB iOS sprites, -3.2 MB legacy duplicates). Largest adds: `sv_ac_list` 1.5 MB (AdImage), five `*_location` maps 2.5 MB, `sv_bg_fx_sparkle` 0.35 MB.
- **Review round 1 (old-screen sizes, D11):** emulator before/after screenshots of the Villagers grid, a villager page, the Gifts grid, a gift page and Birthdays are in `docs/sprints/sprint-1/demo/ASV-005/` (master `f562338` vs this branch, debug builds); sprites render at master's sizes.
- **Follow-ups (not in this diff):** delete the 93 `46573aa` sprites with the old screens at the S9 cut-over (orchestrator ruling); drop ad/marketing imagesets the Android app will never show (AdImage, parts of Purchase) from the export; re-point the 22 static `R.drawable`/`@drawable` legacy references (e.g. `item_gold`, `season_*`, `villager_dwarf`, `sign`, `splash_bg`) to `sv_*` and delete those files; `item_miner_s_treat` is unreferenced.
