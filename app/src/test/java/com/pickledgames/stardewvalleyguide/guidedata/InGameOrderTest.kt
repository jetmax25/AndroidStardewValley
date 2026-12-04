package com.pickledgames.stardewvalleyguide.guidedata

import com.pickledgames.stardewvalleyguide.checklists.fishing.Fish
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumCategory
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumEntry
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListRules
import com.pickledgames.stardewvalleyguide.ui.design.TrackerRow
import com.pickledgames.stardewvalleyguide.villagers.GiftReaction
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ASV-338: the one [sortedInGameOrder] gives the order each list's own copy gave, on the bundled tables. The "old"
 * comparators below are the removed copies, verbatim: `MuseumModel.sortedInGameOrder`, `FishingModel.sortedInGameOrder`
 * and the generic one `villagers/CalendarSort.kt` held (the gift lists').
 *
 * ASV-441 (BACKLOG 11.9.11): the in-game order rules pinned directly, in one file, on hand-made rows: [sortedInGameOrder]
 * (ties by name, unnumbered rows last) and the tracker lists' [TrackerListRules] (A–Z ties by in-game order, sections by
 * their lowest in-game order). The feature tests that also check order stay where they are.
 */
class InGameOrderTest {

    private val guideData = GuideDataTestFiles.guideData()
    private val graph: ItemGraph by lazy { runBlocking { guideData.itemGraph() } }

    @Test
    fun museumRows_keepTheOldOrder() {
        val rows = runBlocking { guideData.museum().rows }.mapNotNull { row ->
            val category = MuseumCategory.fromRaw(row.kind) ?: return@mapNotNull null
            MuseumEntry(
                id = row.id,
                name = row.name,
                category = category,
                itemId = graph.itemNamed(row.name)?.id,
                description = row.description,
                locations = row.locations,
                price = row.price,
                isCompleted = false,
            )
        }
        assertTrue("Museum.json rows", rows.size > 90)
        val old = rows.sortedWith(
            compareBy<MuseumEntry, Int?>(nullsLast()) { row -> row.itemId?.let(ItemGraph::gameOrder) }
                .thenBy { it.name },
        )
        val shuffled = rows.shuffled(java.util.Random(338))
        assertEquals(old.map { it.id }, shuffled.sortedInGameOrder(id = { it.itemId }, name = { it.name }).map { it.id })
        assertEquals(old.map { it.id }, rows.sortedInGameOrder(id = { it.itemId }, name = { it.name }).map { it.id })
    }

    @Test
    fun fishRows_keepTheOldOrder() {
        val fish = runBlocking { guideData.fish().rows }.map { Fish.of(it, isCompleted = false) }
        assertTrue("Fish.json rows", fish.size > 60)
        val old = fish.sortedWith(compareBy<Fish, Int?>(nullsLast()) { ItemGraph.gameOrder(it.itemId) }.thenBy { it.name })
        val shuffled = fish.shuffled(java.util.Random(338))
        assertEquals(old.map { it.id }, shuffled.sortedInGameOrder(id = { it.itemId }, name = { it.name }).map { it.id })
        assertEquals(old.map { it.id }, fish.sortedInGameOrder(id = { it.itemId }, name = { it.name }).map { it.id })
    }

    @Test
    fun villagerGiftRows_keepTheOldOrder() {
        val reactions = runBlocking {
            GiftReaction.of(guideData.giftTastes().rows, guideData.villagers().rows, graph)
        }
        assertTrue("GiftTastes.json rows", reactions.size > 500)
        val itemId: (GiftReaction) -> String? = { graph.itemNamed(it.itemName)?.id }
        for (villager in reactions.map { it.villagerName }.distinct()) {
            val rows = reactions.filter { it.villagerName == villager }
            assertEquals(
                villager,
                oldGenericOrder(rows, itemId) { it.itemName },
                rows.sortedInGameOrder(id = itemId, name = { it.itemName }),
            )
        }
    }

    // MARK: Direct cases (ASV-441)

    private data class Named(val id: String?, val name: String)

    private fun List<Named>.inGameNames(): List<String> = sortedInGameOrder(id = { it.id }, name = { it.name }).map { it.name }

    /** Two rows on one game number ("(O)24" and "(BC)24" both read 24) go A–Z; the input order never decides. */
    @Test
    fun tiesSortByName() {
        val rows = listOf(Named("(O)24", "Zeta"), Named("(BC)24", "Alpha"), Named("(O)10", "Mid"))
        assertEquals(listOf("Mid", "Alpha", "Zeta"), rows.inGameNames())
        assertEquals(listOf("Mid", "Alpha", "Zeta"), rows.reversed().inGameNames())
    }

    /** A row with no number (no id, or an id with no digits) follows every numbered row, A–Z among its kind. */
    @Test
    fun anUnnumberedRowFollowsTheNumberedOnes() {
        val rows = listOf(
            Named(null, "Aardvark"),
            Named("(O)900", "Zed"),
            Named("lostBook", "Book"),
            Named("(O)5", "Mid"),
        )
        assertEquals(listOf("Mid", "Zed", "Aardvark", "Book"), rows.inGameNames())
        assertEquals(listOf("Mid", "Zed", "Aardvark", "Book"), rows.reversed().inGameNames())
    }

    private data class Tracked(
        override val id: String,
        override val title: String,
        override val inGameOrder: Int,
        override val isCompleted: Boolean = false,
        override val sectionTitle: String? = null,
    ) : TrackerRow

    /** A–Z by title, case-insensitive; two rows on one title go by in-game order, whatever order they came in. */
    @Test
    fun aToZTiesSortByInGameOrder() {
        val rows = listOf(
            Tracked(id = "late", title = "Coop", inGameOrder = 9),
            Tracked(id = "other", title = "Barn", inGameOrder = 5),
            Tracked(id = "early", title = "coop", inGameOrder = 2),
        )
        val aToZ = TrackerListRules(ListDisplayOptions(sort = ListSort.ALPHABETICAL))
        assertEquals(listOf("other", "early", "late"), aToZ.visibleRows(rows).map { it.id })
        assertEquals(listOf("other", "early", "late"), aToZ.visibleRows(rows.reversed()).map { it.id })
    }

    /**
     * Sections go by their lowest in-game order over all their rows, hidden ones too: "Tools" leads on its hidden row
     * 1, though its first shown row (7) comes after "Buildings" (3) and "Buildings" leads A–Z.
     */
    @Test
    fun sectionsOrderByTheirLowestInGameOrder() {
        val rows = listOf(
            Tracked(id = "b", title = "Coop", inGameOrder = 3, sectionTitle = "Buildings"),
            Tracked(id = "t2", title = "Axe", inGameOrder = 7, sectionTitle = "Tools"),
            Tracked(id = "t1", title = "Hoe", inGameOrder = 1, isCompleted = true, sectionTitle = "Tools"),
        )
        val sections = TrackerListRules(ListDisplayOptions(showCompleted = false)).sections(rows)
        assertEquals(listOf("Tools", "Buildings"), sections.map { it.title })
        assertEquals(listOf(listOf("t2"), listOf("b")), sections.map { s -> s.rows.map { it.id } })
        val aToZ = TrackerListRules(ListDisplayOptions(sort = ListSort.ALPHABETICAL, showCompleted = false))
        assertEquals("the sort never moves a section", listOf("Tools", "Buildings"), aToZ.sections(rows).map { it.title })
    }

    /** The removed `villagers/CalendarSort.kt` copy, verbatim. */
    private fun <T> oldGenericOrder(rows: List<T>, id: (T) -> String?, name: (T) -> String): List<T> =
        rows.map { Triple(id(it)?.let(ItemGraph::gameOrder), name(it), it) }
            .sortedWith { one, two ->
                val a = one.first
                val b = two.first
                when {
                    a != null && b != null && a != b -> a.compareTo(b)
                    a != null && b == null -> -1
                    a == null && b != null -> 1
                    else -> one.second.compareTo(two.second)
                }
            }
            .map { it.third }
}
