package com.pickledgames.stardewvalleyguide.ui.assistant

import android.app.Application
import com.pickledgames.stardewvalleyguide.assistant.AppDestination
import com.pickledgames.stardewvalleyguide.assistant.AssistantDestinations
import com.pickledgames.stardewvalleyguide.assistant.EntityRoute
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.ui.shell.ShellLink
import com.pickledgames.stardewvalleyguide.ui.shell.ShellRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTarget
import com.pickledgames.stardewvalleyguide.ui.shell.shellLinkOf
import com.pickledgames.stardewvalleyguide.ui.shell.shellTargetOf
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

private data class Routes(val entities: List<EntityRoute>)

/** The bundle's `entity_routes.json`, as shipped. */
internal fun bundledRoutes(): List<EntityRoute> {
    val json = File("src/main/assets/knowledge/entity_routes.json").readText()
    return Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build().adapter(Routes::class.java).fromJson(json)!!.entities
}

/**
 * A port of iOS `AssistantRouteTests` at `034ccf35`: what each destination maps to and what its link puts on screen.
 * The screens themselves are driven in [AskBubbleTest].
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ShellLinksTest {
    private val guide = GuideDataTestFiles.guideData()

    private fun link(outer: String, inner: Int = 0, args: Map<String, String> = emptyMap()) =
        shellLinkOf(AppDestination(outer, inner, args))

    private fun target(link: ShellLink): ShellTarget = runBlocking { shellTargetOf(link, guide) }

    @Test
    fun eachDestinationShapeMapsToItsLink() {
        assertEquals(ShellLink.Fish("Catfish"), link("checklist", 1, mapOf("Fish" to "Catfish")))
        assertEquals(ShellLink.Crop("Melon"), link("farm", 0, mapOf("Crop" to "Melon")))
        assertEquals(ShellLink.Villager("Abigail"), link("villager", 0, mapOf("Villager" to "Abigail")))
        assertEquals(ShellLink.Villagers, link("villager"))
        assertEquals(ShellLink.Crops, link("farm"))
        assertEquals(ShellLink.CommunityCenter, link("checklist"))
        assertEquals(ShellLink.Fishing, link("checklist", 1))
        assertEquals(ShellLink.Purchases, link("purchase"))
        assertEquals(ShellLink.Item("(O)72"), link("item", 0, mapOf("Item" to "(O)72")))
        assertEquals(ShellLink.Item("(O)143"), shellLinkOf(AssistantDestinations.item("(O)143")))
        assertEquals(ShellLink.Villager("Kent"), shellLinkOf(AssistantDestinations.villager("Kent")))
    }

    @Test
    fun unknownAndOutOfRangeDestinationsOpenVillagers_neverPro() {
        for (outer in listOf("map", "", "unknown")) assertEquals(outer, ShellLink.Villagers, link(outer))
        for (outer in listOf("checklist", "farm", "villager")) {
            assertEquals(outer, ShellLink.Villagers, link(outer, 99, mapOf("Fish" to "Catfish")))
        }
        assertEquals(ShellLink.Villagers, link("item"))
        assertEquals(ShellLink.Villagers, link("item", 0, mapOf("Item" to "")))
        assertEquals(ShellLink.Villagers, link("item", 3, mapOf("Item" to "(O)72")))
    }

    @Test
    fun everyRouteKindIsKnown() {
        assertEquals(setOf("villager", "fish", "crop", "guide"), bundledRoutes().map { it.kind }.toSet())
    }

    @Test
    fun everyNamedRouteNamesARealEntry_andHasADetail() {
        val named = bundledRoutes().filter { it.kind != "guide" }
        val fish = runBlocking { guide.fish().rows }
        val crops = runBlocking { guide.crops().rows }
        for (route in named) {
            val link = shellLinkOf(route.destination)
            val tab = when (route.kind) {
                "villager" -> ShellTab.Villagers.also { assertTrue(route.slug, link is ShellLink.Villager) }
                "fish" -> ShellTab.Checklists.also { assertEquals(route.slug, ShellLink.Fish(route.displayName), link) }
                else -> ShellTab.Farm.also { assertEquals(route.slug, ShellLink.Crop(route.displayName), link) }
            }
            val target = target(link)
            assertEquals(route.slug, tab, target.tab)
            assertNotNull(route.slug, target.list)
            val page = when (link) {
                is ShellLink.Villager -> ShellRoutes.villager(tab, link.name)
                // A fish and a crop open their item page, as their list rows do.
                is ShellLink.Fish -> ShellRoutes.item(tab, fish.first { it.name == link.name }.itemId)
                is ShellLink.Crop -> ShellRoutes.item(tab, crops.first { it.name == link.name }.itemId)
                else -> error(route.slug)
            }
            assertEquals(route.slug, page, target.detail)
        }
        assertEquals(148, named.size)
    }

    @Test
    fun theSixGuideSlugsLandOnTheirScreens() {
        val expected = mapOf(
            "community_center" to ShellLink.CommunityCenter,
            "fishing" to ShellLink.Fishing,
            "farming" to ShellLink.Crops,
            "the_farm" to ShellLink.Crops,
            "friendship" to ShellLink.Villagers,
            "marriage" to ShellLink.Villagers,
        )
        val guides = bundledRoutes().filter { it.kind == "guide" }
        assertEquals(expected.keys, guides.map { it.slug }.toSet())
        for (route in guides) assertEquals(route.slug, expected.getValue(route.slug), shellLinkOf(route.destination))
    }

    @Test
    fun anItemThatIsAFishOrCropOpensAsIt_andAnUnknownOneOpensTheHub() {
        assertEquals(target(ShellLink.Fish("Catfish")), target(ShellLink.Item("(O)143")))
        val melon = runBlocking { guide.crops().rows.first { it.name == "Melon" } }
        assertEquals(target(ShellLink.Crop("Melon")), target(ShellLink.Item(melon.itemId)))
        assertEquals(
            ShellTarget(ShellTab.Explore, detail = ShellRoutes.item(ShellTab.Explore, "(O)72")),
            target(ShellLink.Item("(O)72")),
        )
        assertEquals(ShellTarget(ShellTab.Explore), target(ShellLink.Item("(O)999999")))
    }

    @Test
    fun anUnknownNameStopsAtTheList() {
        for (link in listOf(ShellLink.Villager("Nobody"), ShellLink.Fish("Nothing"), ShellLink.Crop("Nothing"))) {
            val target = target(link)
            assertNotNull(link.toString(), target.list)
            assertNull(link.toString(), target.detail)
        }
    }

    @Test
    fun purchasesIsTheProPage_andOnlyIt() {
        assertEquals(ShellTarget(ShellTab.Explore, pro = true), target(ShellLink.Purchases))
        assertTrue(listOf(ShellLink.Villagers, ShellLink.Today, ShellLink.Perfection, ShellLink.CommunityCenter).none { target(it).pro })
    }
}
