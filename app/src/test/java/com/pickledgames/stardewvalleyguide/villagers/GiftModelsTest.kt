package com.pickledgames.stardewvalleyguide.villagers

import com.pickledgames.stardewvalleyguide.guidedata.GiftTasteRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.VillagerRow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ASV-164: the Gifts list and a villager's gifts. Each case names the iOS test it ports (`034ccf35`,
 * `Packages/GiftsFeature/Tests/GiftsFeatureTests/`). `GiftsPagingTests` is not ported: no paging on Android.
 */
class GiftModelsTest {

    /** iOS `GiftsDisplayOptionsTests.SortLoader.giftReactions`, in `GiftTastes.json`'s string order of ids. */
    private val sortReactions = listOf(
        abigail("Pumpkin", "Vegetable", Reaction.LOVE),
        abigail("Amethyst", "", Reaction.LOVE),
        abigail("Stardrop Tea", "", Reaction.LOVE),
        abigail("All Tackle", "", Reaction.LOVE),
        abigail("Carp", "Fish", Reaction.HATE),
        abigail("Algae", "Fish", Reaction.HATE),
        GiftReaction("Alex", "Carp", "Fish", Reaction.LOVE),
    )

    private val ids = mapOf(
        "Pumpkin" to "(O)276", "Amethyst" to "(O)66", "Carp" to "(O)142", "Algae" to "(O)153",
        "Stardrop Tea" to "(UNSOURCED)StardropTea", "All Tackle" to "(SVG)AllTackle",
    )

    private val sortModel = GiftsModel(sortReactions) { ids[it] }

    private val inGameGifts = listOf("Amethyst", "Pumpkin", "All Tackle", "Stardrop Tea", "Carp", "Algae")
    private val aToZGifts = listOf("All Tackle", "Amethyst", "Pumpkin", "Stardrop Tea", "Algae", "Carp")
    private val inGameItems = listOf("Carp", "Algae", "Pumpkin", "Amethyst", "All Tackle", "Stardrop Tea")
    private val aToZItems = listOf("Algae", "Carp", "Pumpkin", "All Tackle", "Amethyst", "Stardrop Tea")

    private val realModel = runBlocking { GiftsModel.load(GuideDataTestFiles.guideData()) }

    /** `GiftsFeatureTests.testReactionMapping`. */
    @Test
    fun reactionMapping() {
        assertEquals(Reaction.LOVE, Reaction.fromTaste("love"))
        assertEquals(Reaction.HATE, Reaction.fromTaste("HATE"))
        assertNull(Reaction.fromTaste("adore"))
        assertEquals(-40, Reaction.HATE.friendshipPoints)
        assertEquals(listOf(80, 45, 20, -20, -40), Reaction.entries.map { it.friendshipPoints })
        assertEquals(listOf("Love", "Like", "Neutral", "Dislike", "Hate"), Reaction.entries.map { it.displayLabel })
    }

    /** `GiftsFeatureTests.testAPlankShowsItsPointsWithOneSignBetweenLegacysHearts` (the model half). */
    @Test
    fun plankTitlesHeartsAndAssets() {
        assertEquals(
            listOf("Loves +80", "Likes +45", "Neutrals +20", "Dislikes -20", "Hates -40"),
            Reaction.entries.map { it.plankTitle },
        )
        assertEquals(listOf(3, 2, 1, 1, 2), Reaction.entries.map { it.heartCount })
        assertEquals(
            listOf("Friendship_Icon", "Friendship_Icon", "Friendship_Icon", "Hate_Icon", "Hate_Icon"),
            Reaction.entries.map { it.heartAsset },
        )
    }

    /** `GiftsFeatureTests.testGiftsAreGroupedPerVillager` and `testMakeDetailIsThatVillagersGifts...` (reactions). */
    @Test
    fun giftsAreGroupedPerVillager() {
        val model = GiftsModel(
            listOf(
                GiftReaction("Abigail", "Amethyst", "Mineral", Reaction.LOVE),
                GiftReaction("Abigail", "Wheat", "Crop", Reaction.HATE),
                GiftReaction("Alex", "Salmon Dinner", "Cooking", Reaction.LOVE),
            ),
        ) { if (it == "Amethyst") "(O)66" else null }
        val grouped = model.gifts("Abigail")
        assertEquals(listOf(Reaction.LOVE, Reaction.HATE), grouped.keys.toList())
        assertEquals(1, grouped[Reaction.LOVE]?.size)
        assertEquals(1, grouped[Reaction.HATE]?.size)
        assertEquals("Abigail.Amethyst", grouped[Reaction.LOVE]!!.single().id)
        assertEquals(emptyMap<Reaction, List<Gift>>(), model.gifts("Morris"))
        // `testTheListsTilesCarryTheOpener`: Cooking, Crop, Mineral, the planks A–Z.
        assertEquals(
            listOf("Salmon Dinner", "Wheat", "Amethyst"),
            model.itemCategories(ListSort.IN_GAME).flatMap { c -> c.items.map { it.name } },
        )
    }

    /** `GiftsDisplayOptionsTests.testTheListRunsItemsInGameWithinEachCategoryAndAToZPersists` (the model half). */
    @Test
    fun theListRunsItemsInGameWithinEachCategoryAndAToZ() {
        assertEquals(inGameItems, sortModel.itemCategories(ListSort.IN_GAME).flatMap { c -> c.items.map { it.name } })
        assertEquals(aToZItems, sortModel.itemCategories(ListSort.ALPHABETICAL).flatMap { c -> c.items.map { it.name } })
    }

    /** `GiftsDisplayOptionsTests.testThePlanksAreTheCategoriesAToZWithOtherLastUnderEitherSort`. */
    @Test
    fun thePlanksAreTheCategoriesAToZWithOtherLastUnderEitherSort() {
        val inGame = sortModel.itemCategories(ListSort.IN_GAME)
        assertEquals(listOf("Fish", "Vegetable", "Other"), inGame.map { it.title })
        assertEquals(listOf("Amethyst", "All Tackle", "Stardrop Tea"), inGame.last().items.map { it.name })
        val aToZ = sortModel.itemCategories(ListSort.ALPHABETICAL)
        assertEquals(listOf("Fish", "Vegetable", "Other"), aToZ.map { it.title })
        assertEquals(listOf("All Tackle", "Amethyst", "Stardrop Tea"), aToZ.last().items.map { it.name })
    }

    /** `GiftsDisplayOptionsTests.testGiftsStayGroupedAndRunInGameOrderWithUnnumberedLast`. */
    @Test
    fun giftsStayGroupedAndRunInGameOrderWithUnnumberedLast() {
        val grouped = sortModel.gifts("Abigail", ListSort.IN_GAME)
        assertEquals(listOf(Reaction.LOVE, Reaction.HATE), grouped.keys.toList())
        assertEquals(listOf(4, 2), grouped.values.map { it.size })
        assertEquals(inGameGifts, grouped.values.flatten().map { it.itemName })
    }

    /** `GiftsDisplayOptionsTests.testAToZStaysGroupedAndPersistsSeparatelyFromTheList` and `testThePlanksStayTheReactionsInEitherOrder`. */
    @Test
    fun aToZStaysGrouped() {
        val grouped = sortModel.gifts("Abigail", ListSort.ALPHABETICAL)
        assertEquals(listOf(Reaction.LOVE, Reaction.HATE), grouped.keys.toList())
        assertEquals(listOf("Loves +80", "Hates -40"), grouped.keys.map { it.plankTitle })
        assertEquals(listOf(4, 2), grouped.values.map { it.size })
        assertEquals(aToZGifts, grouped.values.flatten().map { it.itemName })
    }

    /** `GiftsDisplayOptionsTests.testATapAfterASortOpensTheItemDrawnThere`: A–Z's first item is Algae. */
    @Test
    fun aToZFirstItemIsAlgae() {
        val first = sortModel.itemCategories(ListSort.ALPHABETICAL).first().items.first()
        assertEquals("Algae", first.name)
        assertEquals("(O)153", ids[first.name])
    }

    /** iOS `GiftsDisplayOptionsTests.SortLoader`: Alex's Carp is the same item a second time, shown once. */
    @Test
    fun theListHasEachItemOnce() {
        assertEquals(6, sortModel.itemCategories(ListSort.IN_GAME).sumOf { it.items.size })
    }

    /**
     * `GiftsDisplayOptionsTests.testAbigailsRealLovesRunInGameOrder`: worked out on iOS from `GiftTastes.json` in
     * Python. The source has `(O)66` after `(O)611`, as strings. Abigail's loves include Amethyst.
     */
    @Test
    fun abigailsRealLovesRunInGameOrder() {
        val loves = realModel.gifts("Abigail")[Reaction.LOVE]!!.map { it.itemName }
        assertEquals(
            listOf(
                "Amethyst", "Prismatic Shard", "Pufferfish", "Chocolate Cake", "Spicy Eel", "Pumpkin",
                "Magic Rock Candy", "Golden Pumpkin", "Rabbits Foot", "Blackberry Cobbler", "Pearl",
                "Banana Pudding", "Monster Compendium", "Stardrop Tea",
            ),
            loves,
        )
        val tastes = runBlocking { GuideDataTestFiles.guideData().giftTastes().rows }
        assertTrue(tastes.any { it.villagerId == "Abigail" && it.itemName == "Amethyst" && it.taste == "love" })
        assertTrue("Amethyst" in loves)
    }

    /** The real Gifts list has each `GiftTastes.json` item name once, every one of them, under either sort. */
    @Test
    fun theRealGiftsListHasEachItemOnce() {
        val tastes = runBlocking { GuideDataTestFiles.guideData().giftTastes().rows }
        val distinct = tastes.map { it.itemName }.toSet()
        for (sort in ListSort.entries) {
            val names = realModel.itemCategories(sort).flatMap { c -> c.items.map { it.name } }
            assertEquals(distinct.size, names.size)
            assertEquals(distinct, names.toSet())
        }
        val titles = realModel.itemCategories(ListSort.IN_GAME).map { it.title }
        val planks = titles.filter { it != GiftCategory.OTHER_TITLE }
        assertEquals(planks.sorted(), planks)
        if (GiftCategory.OTHER_TITLE in titles) assertEquals(GiftCategory.OTHER_TITLE, titles.last())
    }

    /** iOS `PipelineGuideDataLoader.giftReactions`: the villager row's name, the graph's category, unknown tastes dropped. */
    @Test
    fun reactionsReadTheVillagerNameAndTheGraphCategory() = runBlocking {
        val graph = GuideDataTestFiles.guideData().itemGraph()
        val rows = listOf(
            GiftTasteRow("1", "test:Pack Fixture", "(O)66", "Amethyst", "love"),
            GiftTasteRow("2", "Nobody", "(O)66", "Amethyst", "adore"),
            GiftTasteRow("3", "Ghost", "(NOPE)1", "Mystery", "hate"),
        )
        val villagers = listOf(VillagerRow("test:Pack Fixture", "Pack Fixture", null, false, true, emptyList()))
        val reactions = GiftReaction.of(rows, villagers, graph)
        assertEquals(
            listOf(
                GiftReaction("Pack Fixture", "Amethyst", graph.item("(O)66")?.category ?: "", Reaction.LOVE),
                GiftReaction("Ghost", "Mystery", "", Reaction.HATE),
            ),
            reactions,
        )
    }

    private fun abigail(name: String, category: String, reaction: Reaction) =
        GiftReaction("Abigail", name, category, reaction)
}
