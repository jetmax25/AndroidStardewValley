package com.pickledgames.stardewvalleyguide.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AssetNamesTest {

    @Test
    fun itemNamesResolveToExistingSpriteFiles() {
        assertEquals("item_orpiment", AssetNames.itemDrawable("Oripment"))
        assertEquals("item_dwarvish_helm", AssetNames.itemDrawable("Dwavish Helm"))
        assertEquals("item_triple_shot_espresso", AssetNames.itemDrawable("Triple Shot Expresso"))
        assertEquals("item_cranberry_seeds", AssetNames.itemDrawable("Cranberries Seeds"))
        assertEquals("item_wood", AssetNames.itemDrawable("More Wood"))
        assertEquals("item_wine", AssetNames.itemDrawable("Silver or better quality Wine"))
        assertEquals("item_ancient_fruit", AssetNames.itemDrawable("Gold quality Ancient Fruit"))
        assertEquals("item_void_salmon", AssetNames.itemDrawable("Void Salmon (Gold or iridium Quality)"))
        assertEquals("item_gold", AssetNames.itemDrawable("2,500g"))
        assertEquals("item_gold", AssetNames.itemDrawable("10,000g"))
    }

    @Test
    fun bundleNamesMatchRenamedSprites() {
        assertEquals("community_center_bundle_blacksmiths", AssetNames.bundleDrawable("Blacksmith's Bundle"))
        assertEquals("community_center_bundle_blacksmiths", AssetNames.bundleDrawable("Remix: Blacksmiths Bundle"))
        assertEquals("community_center_bundle_the_missing", AssetNames.bundleDrawable("The Missing Bundle"))
        assertEquals("community_center_bundle_spring_foraging", AssetNames.bundleDrawable("Remix: Spring Foraging Bundle"))
        assertEquals("item_large_egg_white", AssetNames.itemDrawable("Large Egg"))
        assertEquals("community_center_bundle_2_500", AssetNames.bundleDrawable("2,500 Bundle"))
    }

    @Test
    fun broccoliRegrowthReusesThePreHarvestPhase() {
        assertEquals("item_broccoli_phase_4", AssetNames.cropRegrowthDrawable("Broccoli"))
        assertEquals("item_blueberry_regrowth", AssetNames.cropRegrowthDrawable("Blueberry"))
    }

    @Test
    fun farmTypesSlugSpaces() {
        assertEquals("farm_type_four_corners", AssetNames.farmTypeDrawable("Four Corners"))
        assertEquals("farm_type_standard", AssetNames.farmTypeDrawable("Standard"))
    }

    private val exported: Set<String> by lazy {
        java.io.File("src/main/res/drawable-nodpi").listFiles()!!.map { it.nameWithoutExtension }.toSet()
    }

    private fun ios(legacy: String) = AssetNames.iosSpriteDrawable(legacy) { it in exported }

    @Test
    fun legacyNamesPointAtTheIosExport() {
        assertEquals("sv_parsnip", ios(AssetNames.itemDrawable("Parsnip")))
        assertEquals("sv_glacierfish_jr", ios(AssetNames.itemDrawable("Glacierfish Jr.")))
        assertEquals("sv_abigail", ios("villager_abigail"))
        assertEquals("sv_spring", ios("season_spring"))
        assertEquals("sv_blacksmiths_bundle", ios(AssetNames.bundleDrawable("Blacksmith's Bundle")))
        assertEquals("sv_2_500_bundle", ios(AssetNames.bundleDrawable("2,500 Bundle")))
        assertEquals("sv_map_angler", ios("misc_map_angler"))
        assertEquals("sv_angler_location", ios("misc_location_angler"))
        assertEquals("sv_lost_book", ios("misc_lost_book"))
        assertEquals("sv_blueberry_regrowth", ios(AssetNames.cropRegrowthDrawable("Blueberry")))
    }

    @Test
    fun theFrameAfterTheLastIosPhaseIsTheHarvestSprite() {
        // Parsnip: iOS has Phase_1..4 and Harvest; legacy numbers the harvest frame 5.
        assertEquals("sv_parsnip_phase_4", ios(AssetNames.cropPhaseDrawable("Parsnip", 4)))
        assertEquals("sv_parsnip_harvest", ios(AssetNames.cropPhaseDrawable("Parsnip", 5)))
        assertEquals(null, ios(AssetNames.cropPhaseDrawable("Parsnip", 6)))
    }

    @Test
    fun kotlinRuleMatchesThePythonCheckerOnEveryName() {
        // Written by scripts/check_item_images.py --write-rule-cases; that script fails when stale.
        val stream = javaClass.classLoader!!.getResourceAsStream("legacy_sprite_rule_cases.tsv")!!
        val cases = stream.bufferedReader().readLines()
                .filter { it.isNotBlank() && !it.startsWith("#") }
                .map { it.split('\t') }
        assertTrue("expected the full name list, got ${cases.size}", cases.size > 900)
        val mismatches = cases.filter { (name, python) ->
            (ios(name) ?: "-") != python
        }
        assertTrue("Kotlin and Python rules disagree: $mismatches", mismatches.isEmpty())
    }

    @Test
    fun spritesIosDoesNotHaveKeepTheLegacyDrawable() {
        assertEquals(null, ios(AssetNames.farmTypeDrawable("Beach")))
        assertEquals(null, ios(AssetNames.cropPhaseDrawable("Broccoli", 1)))
        assertEquals(null, ios(AssetNames.bundleDrawable("Remix: Brewer's Bundle")))
        assertEquals(null, ios("default_image"))
    }
}
