package com.pickledgames.stardewvalleyguide.checklists.communitycenter

import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.sortedInGameOrder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * ASV-264: [BundleItemNames], iOS `AppShellCoordinator.baseName(ofQualityRow:)` and `bundleItemIDForName`. Ports of
 * iOS `ItemWalkTests` (`qualityRows`, `testAQualityQualifierIsStrippedOnlyFromAQualityRow`) and `GameOrderTests`
 * (`testRowsWithNoIDSortAfterNumberedOnesAToZ`, `testRowsSharingANumberSortAToZ`) at `034ccf35`.
 */
class BundleItemNamesTest {

    private val guideData = GuideDataTestFiles.guideData()

    /** A quality row's base item: literal ids, iOS `ItemWalkTests.qualityRows`. */
    private val qualityRows = mapOf(
        "Parsnip High Quality" to "(O)24", "Melon High Quality" to "(O)254", "Pumpkin High Quality" to "(O)276",
        "Corn High Quality" to "(O)270", "Wine Silver Quality" to "(O)348",
        "Ancient Fruit (Gold Quality)" to "(O)454", "Void Salmon (Gold or iridium Quality)" to "(O)795",
    )

    /** iOS `testAQualityQualifierIsStrippedOnlyFromAQualityRow`. */
    @Test
    fun aQualityQualifierIsStrippedOnlyFromAQualityRow() {
        assertEquals("Corn", BundleItemNames.baseName("Corn High Quality"))
        assertEquals("Wine", BundleItemNames.baseName("Wine Silver Quality"))
        assertEquals("Ancient Fruit", BundleItemNames.baseName("Ancient Fruit (Gold Quality)"))
        assertEquals("Void Salmon", BundleItemNames.baseName("Void Salmon (Gold or iridium Quality)"))
        assertNull(BundleItemNames.baseName("Quality Fertilizer"))
        assertNull(BundleItemNames.baseName("Parsnip"))
    }

    /** Every standard quality row of the shipped table resolves to its base item; a plain row and money keep theirs. */
    @Test
    fun everyQualityRowResolvesToItsBaseItem() = runBlocking {
        val graph = guideData.itemGraph()
        for ((name, id) in qualityRows) assertEquals(name, id, BundleItemNames.itemId(name, graph))
        val tableRows = guideData.bundles().rows.filter { it.variant == GuideData.STANDARD_BUNDLE_VARIANT }
            .flatMap { it.items }.filter { it.itemId == null && BundleItemNames.baseName(it.name) != null }
            .map { it.name }.toSet()
        assertEquals("the oracle covers the table's quality rows", qualityRows.keys, tableRows)
        assertEquals("(O)24", BundleItemNames.itemId("Parsnip", graph))
        assertNull(BundleItemNames.itemId("2,500g", graph))
    }

    /** iOS `GameOrderTests.testRowsWithNoIDSortAfterNumberedOnesAToZ`. */
    @Test
    fun rowsWithNoIdSortAfterNumberedOnesAToZ() {
        val rows = listOf("Zebra" to null, "Apple" to null, "Moss" to "(O)Moss", "Parsnip" to "(O)24")
        assertEquals(
            listOf("Parsnip", "Apple", "Moss", "Zebra"),
            rows.sortedInGameOrder(id = { it.second }, name = { it.first }).map { it.first },
        )
    }

    /** iOS `GameOrderTests.testRowsSharingANumberSortAToZ`: "Parsnip" and "Parsnip High Quality" resolve to one item. */
    @Test
    fun rowsSharingANumberSortAToZ() {
        val rows = listOf("Parsnip High Quality" to "(O)24", "Parsnip" to "(O)24")
        assertEquals(
            listOf("Parsnip", "Parsnip High Quality"),
            rows.sortedInGameOrder(id = { it.second }, name = { it.first }).map { it.first },
        )
    }
}
