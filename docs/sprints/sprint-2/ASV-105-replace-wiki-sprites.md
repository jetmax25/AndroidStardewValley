# ASV-105: Replace the 93 wiki-sourced sprites before any release

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | data | — |

**Parity row:** `docs/parity/MATRIX.md` → Sprites (decision D6; Mike's ruling 2026-11-29: option B, replace now)
**iOS reference (at `034ccf35`):** `StardewValleyGuide/StardewValleyGuide/Assets/*.xcassets` (via the ASV-005 export, `app/src/main/assets/sprites/SPRITES.json`)

## Scope

Mike ruled on 2026-11-29 that no wiki-sourced sprite ships in any release (D6 to the letter). The 93 sprites from commit `46573aa` that remain for the old View screens (DECISIONS A6; listed in the ASV-005 Close-out: remixed and Joja bundle cards, 3 farm maps, growth frames for Carrot, Broccoli, Pineapple, Powdermelon, Summer Squash, Taro, Rice, Fiber, Tea) are removed now.

- For each of the 93: point the old screens' lookup (`utils/AssetNames.kt`, `utils/ImageUtil.kt`) at the closest exported iOS sprite (`sv_*`) when one fits the same meaning (for example the crop's seed or harvest sprite for a missing growth frame, the iOS bundle icon for a bundle card, a generic map for farm maps); otherwise the existing placeholder `default_image`. Record each choice in a table in the Close-out (wiki file → replacement → why).
- Delete all 93 wiki drawables. Nothing from `46573aa` may remain in `res/`.
- Update the checkers so this stays true: `scripts/check_item_images.py` / `tools/check_reference_data.py` fail if any drawable whose bytes match a `46573aa` file is present (keep a committed sha256 list of the 93 under `tools/`), and report placeholder counts as now expected for the listed names.
- Docs: `docs/parity/DECISIONS.md` row A6 becomes the ruling ("Mike, 2026-11-29: replaced now; no wiki-sourced sprite ships"); `docs/CONTENT_AUDIT.md` art note; `docs/sprints/BACKLOG.md` item 7.2 closed. (This ticket is explicitly allowed to edit DECISIONS.md for A6 only.)

## Out of scope

- New-UI screens (they use only `SpriteResolver` / `sv_*`, never these files). Any other art change.

## Acceptance criteria

- [x] `git ls-files app/src/main/res | xargs sha256sum` matches none of the 93 sha256s in the committed list (the checker does this; tried by restoring one file, then reverted — noted in Close-out).
- [x] Unit test: every old-screen name that used a wiki sprite resolves to the chosen `sv_*` or `default_image` (table-driven from the Close-out list).
- [x] Before/after emulator screenshots (under the PROCESS emulator lock) of the old Community Center remixed/Joja bundles, a farm map and one affected crop's growth stages, committed under `docs/sprints/sprint-2/demo/ASV-105/`.
- [x] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Replacement table lives in `tools/wiki_sprites_46573aa.tsv` (sha256, file, replacement, why); Kotlin keeps `AssetNames.WIKI_SPRITE_REPLACEMENTS`, Python reads the TSV; `AssetNamesTest` fails if they differ. | One reviewable list; the app cannot read `tools/` at run time, so Kotlin needs its own copy, checked against the file. |
| The replacement is applied inside `AssetNames.iosSpriteDrawable` (and its Python twin), before the pattern rules; `default_image` there means "no sprite", so `ImageUtil` falls back to the placeholder as for any missing name. | The old screens' single lookup path; no call site changes. |
| Remixed bundle cards use the iOS standard bundle card with the nearest theme; Helper's bundle uses `default_image`. | Ticket asks to keep meaning where a sprite fits; no iOS card fits prize tickets / mystery boxes. |
| Joja project cards use `sv_joja_cola`; Beach, Four Corners and Meadowlands farm maps use `sv_single_farm_icon`. | iOS has no Joja project art or per-farm maps; these are the closest same-meaning sprites (Joja brand, a farm). |
| Carrot icon and growth frames use `sv_crop_icon` (iOS's crop icon is drawn as a carrot); Broccoli, Pineapple, Powdermelon, Summer Squash and Taro Root frames use `default_image`. | No iOS art for those crops; a generic carrot drawing would mislabel the others. |
| Seed packets, tree seeds, Rice Shoot and Tea Sapling use `sv_all_seeds`; Fiber / Tea / Unmilled Rice growth frames use the crop's iOS harvest sprite. | Closest same-meaning iOS sprite. |
| The 38 names now on `default_image` are added to `known_placeholder_drawables.txt` with a comment; both checkers print how many placeholders are these expected ones. | Ticket: report placeholder counts as now expected for the listed names. |
| The emulator was used for the before/after screenshots, under the PROCESS lock. | Required by this ticket's acceptance criteria (exception to A4 like A8). |

## Close-out

- Deleted all 93 drawables added in `46573aa` (every one was still byte-identical in `res/drawable`). `tools/wiki_sprites_46573aa.tsv` keeps their sha256s.
- Checkers: `scripts/check_item_images.py` (`wiki_sprites_in_res`) and `tools/check_reference_data.py` hash every file under `app/src/main/res` and fail on a match. Tried: copied `46573aa:item_moss.png` to `res/drawable-nodpi/renamed_copy.png` → both exit 1 naming the file; removed it → exit 0.
- Tests: `AssetNamesTest.everyWikiSpriteNameResolvesToItsChosenReplacement` (93 rows from the TSV: Kotlin map equals TSV, legacy file absent, rule result = replacement or null for `default_image`, replacement exported) and `ImageUtilWikiSpritesTest` (Robolectric, `ImageUtil.getImageId` returns the replacement's resource id, or `R.drawable.default_image`, for all 93).
- Checker output: `Reference data ok. 830 image names checked, 38 use the placeholder (38 of them expected: 46573aa wiki sprite replaced by default_image).`; `placeholders 42` references / `of which 38 names are expected`; `missing 0`.
- Screenshots: `docs/sprints/sprint-2/demo/ASV-105/` (before = `master` at `72ff71f`, after = this branch).
- Docs: DECISIONS A6 now records the ruling; CONTENT_AUDIT art note added; BACKLOG 7.2 deleted (done).

### Replacements (wiki file → replacement → why)

| Wiki file (`46573aa`) | Replacement | Why |
|---|---|---|
| `community_center_bundle_brewers.png` | `sv_artisan_bundle` | Remixed bundle; brewed artisan goods (wine, ale, mead): the Artisan bundle card |
| `community_center_bundle_bridge.png` | `sv_joja_cola` | Joja project card; iOS has no Joja project art, Joja Cola is the Joja brand sprite |
| `community_center_bundle_bus.png` | `sv_joja_cola` | Joja project card; iOS has no Joja project art, Joja Cola is the Joja brand sprite |
| `community_center_bundle_childrens.png` | `sv_chefs_bundle` | Remixed bundle; treats and snacks: the Chef's bundle card |
| `community_center_bundle_engineers.png` | `sv_blacksmiths_bundle` | Remixed bundle; refined materials and ore: the Blacksmith's bundle card |
| `community_center_bundle_fish_farmers.png` | `sv_artisan_bundle` | Remixed bundle; roe and aged roe are artisan goods: the Artisan bundle card |
| `community_center_bundle_foragers.png` | `sv_summer_foraging_bundle` | Remixed bundle; seasonal forage: a foraging bundle card |
| `community_center_bundle_forest.png` | `sv_fall_foraging_bundle` | Remixed bundle; woodland forage (moss, acorn, maple seed): the Fall Foraging card |
| `community_center_bundle_garden.png` | `sv_spring_crops_bundle` | Remixed bundle; flowers and garden crops: a crops bundle card |
| `community_center_bundle_greenhouse.png` | `sv_joja_cola` | Joja project card; iOS has no Joja project art, Joja Cola is the Joja brand sprite |
| `community_center_bundle_helpers.png` | `default_image` | Remixed bundle; no iOS bundle with this meaning (prize ticket, mystery box) |
| `community_center_bundle_home_cooks.png` | `sv_chefs_bundle` | Remixed bundle; cooking: the Chef's bundle card |
| `community_center_bundle_master_fishers.png` | `sv_specialty_fish_bundle` | Remixed bundle; rare fish: the Specialty Fish bundle card |
| `community_center_bundle_minecarts.png` | `sv_joja_cola` | Joja project card; iOS has no Joja project art, Joja Cola is the Joja brand sprite |
| `community_center_bundle_panning.png` | `sv_joja_cola` | Joja project card; iOS has no Joja project art, Joja Cola is the Joja brand sprite |
| `community_center_bundle_quality_fish.png` | `sv_lake_fish_bundle` | Remixed bundle; common fish at quality: a fish bundle card |
| `community_center_bundle_rare_crops.png` | `sv_quality_crops_bundle` | Remixed bundle; high-value crops: the Quality Crops bundle card |
| `community_center_bundle_spirits_eve.png` | `sv_fall_crops_bundle` | Remixed bundle; autumn festival goods (pumpkin, corn): the Fall Crops card |
| `community_center_bundle_sticky.png` | `sv_construction_bundle` | Remixed bundle; tree sap, a building material: the Construction bundle card |
| `community_center_bundle_treasure_hunters.png` | `sv_geologists_bundle` | Remixed bundle; gems: the Geologist's bundle card |
| `community_center_bundle_wild_medicine.png` | `sv_spring_foraging_bundle` | Remixed bundle; wild herbs: the Spring Foraging bundle card |
| `community_center_bundle_winter_star.png` | `sv_winter_foraging_bundle` | Remixed bundle; winter festival: the Winter Foraging bundle card |
| `farm_type_beach.png` | `sv_single_farm_icon` | farm map; iOS has no per-farm maps, its single-farm icon is the generic farm |
| `farm_type_four_corners.png` | `sv_single_farm_icon` | farm map; iOS has no per-farm maps, its single-farm icon is the generic farm |
| `farm_type_meadowlands.png` | `sv_single_farm_icon` | farm map; iOS has no per-farm maps, its single-farm icon is the generic farm |
| `item_acorn.png` | `sv_all_seeds` | tree seed; iOS generic seed-packet sprite |
| `item_bone_fragment.png` | `default_image` | item; iOS has no sprite with this meaning |
| `item_broccoli.png` | `default_image` | crop icon; iOS has no art for this crop |
| `item_broccoli_phase_1.png` | `default_image` | growth frame; iOS has no art for this crop |
| `item_broccoli_phase_2.png` | `default_image` | growth frame; iOS has no art for this crop |
| `item_broccoli_phase_3.png` | `default_image` | growth frame; iOS has no art for this crop |
| `item_broccoli_phase_4.png` | `default_image` | growth frame; iOS has no art for this crop |
| `item_broccoli_phase_5.png` | `default_image` | growth frame; iOS has no art for this crop |
| `item_broccoli_seeds.png` | `sv_all_seeds` | seed packet; iOS generic seed-packet sprite |
| `item_carrot.png` | `sv_crop_icon` | crop icon; iOS has no Carrot sprite, its crop icon is drawn as a carrot |
| `item_carrot_phase_1.png` | `sv_crop_icon` | growth frame; iOS crop icon (a carrot), same as the Carrot icon |
| `item_carrot_phase_2.png` | `sv_crop_icon` | growth frame; iOS crop icon (a carrot), same as the Carrot icon |
| `item_carrot_phase_3.png` | `sv_crop_icon` | growth frame; iOS crop icon (a carrot), same as the Carrot icon |
| `item_carrot_phase_4.png` | `sv_crop_icon` | growth frame; iOS crop icon (a carrot), same as the Carrot icon |
| `item_carrot_seeds.png` | `sv_all_seeds` | seed packet; iOS generic seed-packet sprite |
| `item_fiber_phase_1.png` | `sv_fiber` | growth frame; the crop's iOS harvest sprite (Fiber) |
| `item_fiber_phase_2.png` | `sv_fiber` | growth frame; the crop's iOS harvest sprite (Fiber) |
| `item_fiber_phase_3.png` | `sv_fiber` | growth frame; the crop's iOS harvest sprite (Fiber) |
| `item_fiber_phase_4.png` | `sv_fiber` | growth frame; the crop's iOS harvest sprite (Fiber) |
| `item_fiber_phase_5.png` | `sv_fiber` | growth frame; the crop's iOS harvest sprite (Fiber) |
| `item_fiber_seeds.png` | `sv_all_seeds` | seed packet; iOS generic seed-packet sprite |
| `item_maple_seed.png` | `sv_all_seeds` | tree seed; iOS generic seed-packet sprite |
| `item_mixed_flower_seeds.png` | `sv_all_seeds` | seed packet; iOS generic seed-packet sprite |
| `item_mixed_seeds.png` | `sv_all_seeds` | seed packet; iOS generic seed-packet sprite |
| `item_moss.png` | `default_image` | item; iOS has no sprite with this meaning |
| `item_mystery_box.png` | `default_image` | item; iOS has no sprite with this meaning |
| `item_pineapple_phase_1.png` | `default_image` | growth frame; iOS has no art for this crop |
| `item_pineapple_phase_2.png` | `default_image` | growth frame; iOS has no art for this crop |
| `item_pineapple_phase_3.png` | `default_image` | growth frame; iOS has no art for this crop |
| `item_pineapple_phase_4.png` | `default_image` | growth frame; iOS has no art for this crop |
| `item_pineapple_phase_5.png` | `default_image` | growth frame; iOS has no art for this crop |
| `item_pineapple_phase_6.png` | `default_image` | growth frame; iOS has no art for this crop |
| `item_pineapple_regrowth.png` | `default_image` | regrowth frame; iOS has no art for this crop |
| `item_pineapple_seeds.png` | `sv_all_seeds` | seed packet; iOS generic seed-packet sprite |
| `item_powdermelon.png` | `default_image` | crop icon; iOS has no art for this crop |
| `item_powdermelon_phase_1.png` | `default_image` | growth frame; iOS has no art for this crop |
| `item_powdermelon_phase_2.png` | `default_image` | growth frame; iOS has no art for this crop |
| `item_powdermelon_phase_3.png` | `default_image` | growth frame; iOS has no art for this crop |
| `item_powdermelon_phase_4.png` | `default_image` | growth frame; iOS has no art for this crop |
| `item_powdermelon_phase_5.png` | `default_image` | growth frame; iOS has no art for this crop |
| `item_powdermelon_phase_6.png` | `default_image` | growth frame; iOS has no art for this crop |
| `item_powdermelon_seeds.png` | `sv_all_seeds` | seed packet; iOS generic seed-packet sprite |
| `item_prize_ticket.png` | `default_image` | item; iOS has no sprite with this meaning |
| `item_rice_shoot.png` | `sv_all_seeds` | seed packet; iOS generic seed-packet sprite |
| `item_summer_squash.png` | `default_image` | crop icon; iOS has no art for this crop |
| `item_summer_squash_phase_1.png` | `default_image` | growth frame; iOS has no art for this crop |
| `item_summer_squash_phase_2.png` | `default_image` | growth frame; iOS has no art for this crop |
| `item_summer_squash_phase_3.png` | `default_image` | growth frame; iOS has no art for this crop |
| `item_summer_squash_phase_4.png` | `default_image` | growth frame; iOS has no art for this crop |
| `item_summer_squash_phase_5.png` | `default_image` | growth frame; iOS has no art for this crop |
| `item_summer_squash_phase_6.png` | `default_image` | growth frame; iOS has no art for this crop |
| `item_summer_squash_regrowth.png` | `default_image` | regrowth frame; iOS has no art for this crop |
| `item_summer_squash_seeds.png` | `sv_all_seeds` | seed packet; iOS generic seed-packet sprite |
| `item_taro_root_phase_1.png` | `default_image` | growth frame; iOS has no art for this crop |
| `item_taro_root_phase_2.png` | `default_image` | growth frame; iOS has no art for this crop |
| `item_taro_root_phase_3.png` | `default_image` | growth frame; iOS has no art for this crop |
| `item_taro_root_phase_4.png` | `default_image` | growth frame; iOS has no art for this crop |
| `item_taro_root_phase_5.png` | `default_image` | growth frame; iOS has no art for this crop |
| `item_tea_leaves_phase_1.png` | `sv_tea_leaves` | growth frame; the crop's iOS harvest sprite (Tea Leaves) |
| `item_tea_leaves_phase_2.png` | `sv_tea_leaves` | growth frame; the crop's iOS harvest sprite (Tea Leaves) |
| `item_tea_leaves_phase_3.png` | `sv_tea_leaves` | growth frame; the crop's iOS harvest sprite (Tea Leaves) |
| `item_tea_leaves_regrowth.png` | `sv_tea_leaves` | growth frame; the crop's iOS harvest sprite (Tea Leaves) |
| `item_tea_sapling.png` | `sv_all_seeds` | seed packet; iOS generic seed-packet sprite |
| `item_unmilled_rice_phase_1.png` | `sv_rice` | growth frame; the crop's iOS harvest sprite (Rice) |
| `item_unmilled_rice_phase_2.png` | `sv_rice` | growth frame; the crop's iOS harvest sprite (Rice) |
| `item_unmilled_rice_phase_3.png` | `sv_rice` | growth frame; the crop's iOS harvest sprite (Rice) |
| `item_unmilled_rice_phase_4.png` | `sv_rice` | growth frame; the crop's iOS harvest sprite (Rice) |
| `item_unmilled_rice_phase_5.png` | `sv_rice` | growth frame; the crop's iOS harvest sprite (Rice) |

- Validate green locally after merging `origin/master` (`9507a80`; only conflict: DECISIONS A6, kept the ruling over #49's open-question wording). CI green on PR #55: https://github.com/jetmax25/AndroidStardewValley/actions/runs/46318224477
