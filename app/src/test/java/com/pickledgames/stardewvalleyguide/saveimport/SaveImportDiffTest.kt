package com.pickledgames.stardewvalleyguide.saveimport

import android.app.Application
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-485: the save-import diff end to end on the pc16 fixture (ASV-474's copy of iOS's), against the empty farm built
 * from the bundled tables ([SaveImportMappingBuilder.emptyFarm]), the diff "Create New Farm from Save" applies. Ports
 * iOS `SaveImportDiffTests` at `034ccf35` (`StardewValleyGuide/StardewValleyGuideTests/SaveImportDiffTests.swift`) by
 * name. Pure: no store. The keys are Android's (sprint-6b README decision 5), so iOS's `"Sunfish"` is `(O)145` and its
 * `"Spring Crops Bundle|Parsnip"` is the Community Center slot key; the values are the same items.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class SaveImportDiffTest {
    private val guideData = GuideDataTestFiles.guideData()

    private fun <T> blocking(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT_MS) { block() } }

    private val mapping: SaveImportMapping by lazy { blocking { SaveImportMappingBuilder.mapping(guideData) } }
    private val empty: CurrentFarmState by lazy { blocking { SaveImportMappingBuilder.emptyFarm(guideData) } }

    private fun pc16(): SaveSnapshot = SaveFixtures.snapshot("pc16.farm")

    /**
     * AC1: pc16 against an empty farm → `toComplete` is exactly the fixture's donated museum pieces, caught fish, cooked
     * dish and done bundle slots (Construction's 3 of 4 and the 2,500 slot complete their bundles; Spring Crops has 2 of
     * 4); `changed` has the date, the farm type and the route.
     */
    @Test
    fun testThePCFixtureAgainstAnEmptyFarm() {
        val diff = FarmImportDiff.make(empty, pc16(), mapping)

        assertEquals(setOf("artifact:chipped-amphora", "mineral:emerald"), diff[ImportCategory.MUSEUM].toComplete)
        assertEquals("Sunfish and Pufferfish", setOf("(O)145", "(O)128"), diff[ImportCategory.FISH].toComplete)
        assertEquals(setOf("28"), diff[ImportCategory.COOKING].toComplete)
        assertEquals(CC_DONE, diff[ImportCategory.COMMUNITY_CENTER].toComplete)
        assertEquals(
            listOf(FarmImportChange.Date(SaveFarmDate(1, SaveSeason.SPRING, 1), SaveFarmDate(17, SaveSeason.SUMMER, 3))),
            diff[ImportCategory.DATE].changed,
        )
        assertEquals(
            listOf(FarmImportChange.FarmType(SaveFarmType.STANDARD, SaveFarmType.WILDERNESS)),
            diff[ImportCategory.FARM_TYPE].changed,
        )
        assertEquals(
            "a standard save: the route changes, the remix flag does not",
            listOf(FarmImportChange.Route(fromJoja = false, toJoja = true)),
            diff[ImportCategory.COMMUNITY_CENTER].changed,
        )
        for (category in listOf(ImportCategory.MUSEUM, ImportCategory.FISH, ImportCategory.COOKING, ImportCategory.COMMUNITY_CENTER)) {
            assertTrue("$category", diff[category].toUncomplete.isEmpty())
            assertEquals("$category", emptyList<String>(), diff[category].unmapped)
        }
        assertEquals(
            listOf(
                FarmImportChange.Spouse(null, "Penny"),
                FarmImportChange.Hearts("Abigail", null, 0),
                FarmImportChange.Hearts("Alex", null, 0),
                FarmImportChange.Hearts("Haley", null, 1),
                FarmImportChange.Hearts("Penny", null, 14),
                FarmImportChange.Hearts("Sam", null, 9),
            ),
            diff[ImportCategory.FRIENDSHIP].changed,
        )
        assertEquals(setOf("Haley"), diff[ImportCategory.FRIENDSHIP].toComplete)
    }

    /**
     * SVG-415 AC1 on the fixture: the five applied categories and the two informational rows. pc16 knows Chest
     * (crafted 4) and Scarecrow (crafted 0), shipped Parsnip and Wood, saw notes 1 and 7, killed 42 Green Slime and 7
     * Bat, claimed mastery 0 and 2 (Farming and Foraging), found 12 walnuts and has achievements 0 and 5.
     */
    @Test
    fun testThePCFixturesExtendedCategoriesAgainstAnEmptyFarm() {
        val diff = FarmImportDiff.make(empty, pc16(), mapping)
        val chest = mapping.craftingRecipes.getValue("Chest")
        val scarecrow = mapping.craftingRecipes.getValue("Scarecrow")

        assertEquals(
            setOf(CraftingImportKey.learned(chest), CraftingImportKey.crafted(chest), CraftingImportKey.learned(scarecrow)),
            diff[ImportCategory.CRAFTING].toComplete,
        )
        assertEquals(setOf("parsnip", "wood"), diff[ImportCategory.SHIPPED].toComplete)
        assertEquals(setOf("note-1", "note-7"), diff[ImportCategory.SECRET_NOTES].toComplete)
        assertEquals(
            listOf(FarmImportChange.Kills("bats", 0, 7), FarmImportChange.Kills("slimes", 0, 42)),
            diff[ImportCategory.MONSTERS].changed,
        )
        assertEquals(setOf("farming", "foraging"), diff[ImportCategory.MASTERY].toComplete)
        for (category in listOf(
            ImportCategory.CRAFTING, ImportCategory.SHIPPED, ImportCategory.SECRET_NOTES, ImportCategory.MONSTERS,
            ImportCategory.MASTERY,
        )) {
            assertEquals("$category", emptyList<String>(), diff[category].unmapped)
            assertTrue("$category", diff[category].toUncomplete.isEmpty())
        }
        assertEquals(listOf(ImportInformation.Walnuts(12), ImportInformation.Achievements(2)), diff.information)
        assertEquals(
            "7 core + 5 applied rows; with the 2 informational ones the preview shows 14",
            12,
            ImportCategory.entries.count { !diff[it].isEmpty },
        )
    }

    /** AC5 on the fixture: apply with the pure helper, diff again → empty. The same through the store is the applier's. */
    @Test
    fun testThePCFixtureImportedTwiceIsEmpty() {
        val incoming = pc16()
        val first = FarmImportDiff.make(empty, incoming, mapping)
        val second = FarmImportDiff.make(empty.applying(first), incoming, mapping)
        assertTrue("$second", second.isEmpty)
    }

    private companion object {
        const val TIMEOUT_MS = 60_000L

        /**
         * pc16's done Community Center slots in `ccStandard` keys: iOS's Spring Crops Parsnip and Green Bean,
         * Construction Wood, More Wood (the second Wood slot) and Stone, and the 2,500 Bundle's 2,500g.
         */
        val CC_DONE: Set<String> =
            setOf(
                "spring-crops-bundle.(O)24", "spring-crops-bundle.(O)188", "construction-bundle.(O)388",
                "construction-bundle.(O)388#2", "construction-bundle.(O)390", "2500-bundle.2,500g",
            )
    }
}
