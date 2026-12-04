package com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter

import com.pickledgames.stardewvalleyguide.checklists.communitycenter.ShoppingLine
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.ShoppingSourceGroup
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * ASV-441 (BACKLOG 11.9.11): [ShoppingListMetric.sprite], the art each shopping-list line draws (iOS
 * `ShoppingLine.sprite(_:)`), driven directly over the bundled item graph.
 */
class ShoppingListMetricTest {

    private val graph: ItemGraph by lazy { runBlocking { GuideDataTestFiles.guideData().itemGraph() } }

    private fun line(name: String, itemId: String?) = ShoppingLine(
        id = "$name|any", name = name, itemId = itemId, quantity = 1, minQuality = null,
        bundles = listOf("Some Bundle"), seasons = emptyList(), travelingMerchant = false,
        group = ShoppingSourceGroup.OTHER, isInSeason = true, nextSeason = null,
    )

    @Test
    fun aMoneyLineDrawsTheGoldArt() {
        val money = line("2,500g", itemId = null)
        assertEquals(CommunityCenterListMetric.GOLD_ART, ShoppingListMetric.sprite(money, graph))
        assertEquals("the coin needs no graph", CommunityCenterListMetric.GOLD_ART, ShoppingListMetric.sprite(money, null))
    }

    @Test
    fun anItemLineDrawsItsSpriteKey() {
        // Dinosaur Egg's `Items.json` spriteKey is "Dinosaur_Egg": neither its name nor its id.
        val egg = line("Dinosaur Egg", "(O)107")
        assertEquals("Dinosaur_Egg", ShoppingListMetric.sprite(egg, graph))
        assertNull("the blank frame while the graph loads", ShoppingListMetric.sprite(egg, null))
        assertNull("an item with no spriteKey draws the blank frame", ShoppingListMetric.sprite(line("Bee House", "(BC)10"), graph))
    }

    @Test
    fun aLineWithNoItemIdDrawsItsName_andNullWhileTheGraphLoads() {
        val unlinked = line("Any Fish", itemId = null)
        assertEquals("Any Fish", ShoppingListMetric.sprite(unlinked, graph))
        assertNull(ShoppingListMetric.sprite(unlinked, null))
    }
}
