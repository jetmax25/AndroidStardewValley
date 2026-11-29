package com.pickledgames.stardewvalleyguide.utils

import java.util.Locale

/**
 * Turns content names into drawable resource names.
 * Resource lookup still goes through [ImageUtil], which uses the bundled placeholder
 * when a file is not in the app.
 */
object AssetNames {

    fun slug(value: String): String {
        return value.lowercase(Locale.US)
                .replace("\\W+".toRegex(), "_")
                .trim('_')
    }

    fun itemDrawable(name: String): String {
        var cleaned = name.trim()
        cleaned = QUALITY_PARENS.replace(cleaned, "")
        cleaned = QUALITY_PREFIX.replace(cleaned, "")
        cleaned = QUALITY_SUFFIX.replace(cleaned, "")
        cleaned = cleaned.trim()
        val alias = ITEM_ALIASES[cleaned.lowercase(Locale.US)]
        if (alias != null) cleaned = alias
        val slugged = slug(cleaned)
        if (slugged.isEmpty()) return "default_image"
        if (MONEY.matches(slugged)) return "item_gold"
        return "item_$slugged"
    }

    fun bundleDrawable(name: String): String {
        var cleaned = name.replace(Regex("^(Remix|Joja):\\s*"), "")
        cleaned = cleaned.lowercase(Locale.US).replace("bundle", "").trim()
        // Drawable files drop the apostrophe ("Blacksmith's" -> blacksmiths).
        cleaned = cleaned.replace("'", "")
        cleaned = BUNDLE_ALIASES[cleaned] ?: cleaned
        return "community_center_bundle_${slug(cleaned)}"
    }

    fun cropPhaseDrawable(cropName: String, oneBasedPhase: Int): String {
        return "item_${slug(cropName)}_phase_$oneBasedPhase"
    }

    fun cropRegrowthDrawable(cropName: String): String {
        // After harvest the game steps back one phase. Broccoli's wiki row has
        // no extra frame, so the pre-harvest plant is the regrowth sprite.
        if (cropName == "Broccoli") return "item_broccoli_phase_4"
        return "item_${slug(cropName)}_regrowth"
    }

    fun cropSeedDrawables(cropName: String, seeds: String?): List<String> {
        if (!seeds.isNullOrBlank()) return listOf(itemDrawable(seeds))
        return listOf("item_${slug(cropName)}_seeds", itemDrawable(cropName))
    }

    fun farmTypeDrawable(type: String): String {
        return "farm_type_${slug(type)}"
    }

    /**
     * The exported iOS sprite (`sv_*`, see tools/export_ios_sprites.py) that replaces a legacy
     * drawable name, or null when the iOS catalogs have no equivalent. [exists] says whether a
     * drawable is in the app.
     *
     * - `item_<x>_phase_<n>` -> `sv_<x>_phase_<n>`; the frame after iOS's last phase is
     *   `sv_<x>_harvest` (legacy counts the harvest-ready plant as one more phase).
     * - `item_<x>`, `villager_<x>`, `season_<x>`, `misc_<x>` -> `sv_<x>`
     * - `community_center_bundle_<x>` -> `sv_<x>_bundle`
     * - `misc_map_<x>` -> `sv_map_<x>`, `misc_location_<x>` -> `sv_<x>_location`
     * - the 93 names whose wiki-sourced files (`46573aa`) were deleted by ASV-105 go to their
     *   chosen replacement first ([WIKI_SPRITE_REPLACEMENTS]); `default_image` there means null.
     *
     * Keep in sync with `ios_sprite_drawable` in scripts/check_item_images.py (the one Python
     * copy; tools/check_reference_data.py imports it). AssetNamesTest checks both agree.
     */
    fun iosSpriteDrawable(legacy: String, exists: (String) -> Boolean): String? {
        val replacement = WIKI_SPRITE_REPLACEMENTS[legacy]
        if (replacement != null) {
            return if (replacement.startsWith("sv_") && exists(replacement)) replacement else null
        }
        val phase = CROP_PHASE.matchEntire(legacy)
        if (phase != null) {
            val crop = phase.groupValues[1]
            val number = phase.groupValues[2].toInt()
            val direct = "sv_${crop}_phase_$number"
            if (exists(direct)) return direct
            val harvest = "sv_${crop}_harvest"
            if (number > 1 && exists("sv_${crop}_phase_${number - 1}") && exists(harvest)) return harvest
            return null
        }
        for ((pattern, replacement) in LEGACY_TO_IOS) {
            val match = pattern.matchEntire(legacy) ?: continue
            val candidate = replacement.replace("\$1", match.groupValues[1])
            return if (exists(candidate)) candidate else null
        }
        return null
    }

    /**
     * Old-screen names whose wiki-sourced drawables (commit `46573aa`) were deleted (ASV-105,
     * D6; Mike's ruling 2026-11-29). Each maps to the exported iOS sprite with the closest
     * meaning, or `default_image`. Must match the replacement column of
     * tools/wiki_sprites_46573aa.tsv (AssetNamesTest checks it).
     */
    internal val WIKI_SPRITE_REPLACEMENTS: Map<String, String> = buildMap {
        // Remixed bundle cards: the iOS bundle card with the nearest theme.
        put("community_center_bundle_brewers", "sv_artisan_bundle")
        put("community_center_bundle_childrens", "sv_chefs_bundle")
        put("community_center_bundle_engineers", "sv_blacksmiths_bundle")
        put("community_center_bundle_fish_farmers", "sv_artisan_bundle")
        put("community_center_bundle_foragers", "sv_summer_foraging_bundle")
        put("community_center_bundle_forest", "sv_fall_foraging_bundle")
        put("community_center_bundle_garden", "sv_spring_crops_bundle")
        put("community_center_bundle_helpers", "default_image")
        put("community_center_bundle_home_cooks", "sv_chefs_bundle")
        put("community_center_bundle_master_fishers", "sv_specialty_fish_bundle")
        put("community_center_bundle_quality_fish", "sv_lake_fish_bundle")
        put("community_center_bundle_rare_crops", "sv_quality_crops_bundle")
        put("community_center_bundle_spirits_eve", "sv_fall_crops_bundle")
        put("community_center_bundle_sticky", "sv_construction_bundle")
        put("community_center_bundle_treasure_hunters", "sv_geologists_bundle")
        put("community_center_bundle_wild_medicine", "sv_spring_foraging_bundle")
        put("community_center_bundle_winter_star", "sv_winter_foraging_bundle")
        // Joja project cards: the Joja brand sprite.
        for (card in listOf("bridge", "bus", "greenhouse", "minecarts", "panning")) {
            put("community_center_bundle_$card", "sv_joja_cola")
        }
        // Farm maps: the generic iOS farm icon.
        for (farm in listOf("beach", "four_corners", "meadowlands")) put("farm_type_$farm", "sv_single_farm_icon")
        // Crops iOS has no art for.
        for ((crop, last) in listOf("broccoli" to 5, "powdermelon" to 6, "summer_squash" to 6, "pineapple" to 6, "taro_root" to 5)) {
            for (i in 1..last) put("item_${crop}_phase_$i", "default_image")
        }
        put("item_pineapple_regrowth", "default_image")
        put("item_summer_squash_regrowth", "default_image")
        for (crop in listOf("broccoli", "powdermelon", "summer_squash")) put("item_$crop", "default_image")
        // iOS's crop icon is drawn as a carrot.
        put("item_carrot", "sv_crop_icon")
        for (i in 1..4) put("item_carrot_phase_$i", "sv_crop_icon")
        // Growth frames of crops iOS has a harvest sprite for.
        for (i in 1..5) put("item_fiber_phase_$i", "sv_fiber")
        for (i in 1..3) put("item_tea_leaves_phase_$i", "sv_tea_leaves")
        put("item_tea_leaves_regrowth", "sv_tea_leaves")
        for (i in 1..5) put("item_unmilled_rice_phase_$i", "sv_rice")
        // Seed packets and tree seeds: the generic iOS seed packet.
        for (crop in listOf("broccoli", "carrot", "fiber", "pineapple", "powdermelon", "summer_squash")) {
            put("item_${crop}_seeds", "sv_all_seeds")
        }
        for (seed in listOf("mixed_seeds", "mixed_flower_seeds", "rice_shoot", "tea_sapling", "acorn", "maple_seed")) {
            put("item_$seed", "sv_all_seeds")
        }
        // Items iOS has nothing for.
        for (item in listOf("bone_fragment", "moss", "mystery_box", "prize_ticket")) put("item_$item", "default_image")
    }

    private val CROP_PHASE = Regex("item_(.+)_phase_(\\d+)")
    private val LEGACY_TO_IOS = listOf(
            Regex("item_(.+)") to "sv_\$1",
            Regex("villager_(.+)") to "sv_\$1",
            Regex("season_(.+)") to "sv_\$1",
            Regex("community_center_bundle_(.+)") to "sv_\$1_bundle",
            Regex("misc_map_(.+)") to "sv_map_\$1",
            Regex("misc_location_(.+)") to "sv_\$1_location",
            Regex("misc_(.+)") to "sv_\$1"
    )

    private val ITEM_ALIASES = mapOf(
            "oripment" to "orpiment",
            "dwavish helm" to "dwarvish helm",
            "triple shot expresso" to "triple shot espresso",
            "pina colada" to "pina colada",
            "piña colada" to "pina colada",
            "more wood" to "wood",
            "cranberries seeds" to "cranberry seeds",
            "rabbits foot" to "rabbit's foot",
            "farmers lunch" to "farmer's lunch",
            "large egg" to "large egg white",
            "large brown egg" to "large egg brown"
    )

    private val QUALITY_PARENS = Regex("(?i)\\s*\\([^)]*quality[^)]*\\)")
    private val QUALITY_PREFIX = Regex("(?i)^(silver or better quality|gold or iridium quality|gold quality|silver quality)\\s+")
    private val QUALITY_SUFFIX = Regex("(?i)\\s+(silver|gold|iridium) quality$")
    private val MONEY = Regex("\\d+_\\d+g|\\d+g")

    private val BUNDLE_ALIASES = mapOf(
            "g2500" to "2,500",
            "g5000" to "5,000",
            "g10000" to "10,000",
            "g25000" to "25,000"
    )
}
