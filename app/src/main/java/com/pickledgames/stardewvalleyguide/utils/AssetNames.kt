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
     *
     * Keep in sync with `ios_sprite_drawable` in scripts/check_item_images.py (the one Python
     * copy; tools/check_reference_data.py imports it). AssetNamesTest checks both agree.
     */
    fun iosSpriteDrawable(legacy: String, exists: (String) -> Boolean): String? {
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
