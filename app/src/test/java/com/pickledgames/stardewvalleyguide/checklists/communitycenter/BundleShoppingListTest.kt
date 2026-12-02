package com.pickledgames.stardewvalleyguide.checklists.communitycenter

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.CcKey
import com.pickledgames.stardewvalleyguide.farm.CommunityCenterSlots
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.BundleItem
import com.pickledgames.stardewvalleyguide.guidedata.BundleReward
import com.pickledgames.stardewvalleyguide.guidedata.BundleRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-204. The ticket's criteria run on the real `guidedata/` tables and an in-memory Room through ASV-201's rooms.
 * Ports of iOS `CommunityCenterShoppingTests` (`034ccf35`) name their iOS case and run on the iOS fixture
 * ([ShopFixture]), its farm built as ASV-201 builds a standard farm's rooms; the cases that need the iOS remix bed run
 * on the real tables instead.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class BundleShoppingListTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val farmPreferences = context.getSharedPreferences("cc-shopping-test", Context.MODE_PRIVATE)
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), farmPreferences, Dispatchers.Unconfined)
    private val guideData = GuideDataTestFiles.guideData()
    private val cc = CommunityCenterRooms(store, guideData)
    private val listPreferences =
        context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE).also {
            it.edit().clear().commit()
        }

    @After
    fun close() = db.close()

    // region Real tables

    private suspend fun farm(remixed: Boolean = false, season: Season = Season.SPRING): StoredFarm {
        val id = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        store.updateContext(id, FarmContext(season = season, remixedBundles = remixed))
        return store.farms().first().single { it.id == id }
    }

    private suspend fun realList(farm: StoredFarm): ShoppingList =
        BundleShoppingListBuilder.of(guideData).build(cc.rooms(farm).first(), farm.context.season)

    private suspend fun shownBundles(farm: StoredFarm): List<CcBundle> = cc.rooms(farm).first().flatMap { it.bundles }

    private fun all(list: ShoppingList): List<ShoppingLine> = list.inSeasonLines + list.outOfSeason

    @Test
    fun aNewStandardFarmInSpringListsParsnipUnderCropsInSeason() = runBlocking {
        val list = realList(farm())
        val crops = list.inSeason.single { it.group == ShoppingSourceGroup.CROPS }
        val parsnip = crops.lines.single { it.id == "(O)24|any" }
        assertEquals("Parsnip", parsnip.name)
        assertEquals("(O)24", parsnip.itemId)
        assertTrue(parsnip.isInSeason)
        assertNull(parsnip.nextSeason)
        assertEquals(listOf("Spring Crops Bundle"), parsnip.bundles)
        assertFalse(list.outOfSeason.any { it.id == "(O)24|any" })
    }

    @Test
    fun aSummerOnlyItemIsOutOfSeasonInSpringWithNextInSummer() = runBlocking {
        val tomatoRow = guideData.bundles().rows.single { it.id == "summer-crops-bundle" }.items.single { it.name == "Tomato" }
        assertEquals(listOf("summer"), tomatoRow.seasons)
        val list = realList(farm())
        assertFalse(list.inSeasonLines.any { it.name == "Tomato" })
        val tomato = list.outOfSeason.single { it.name == "Tomato" }
        assertEquals(Season.SUMMER, tomato.nextSeason)
        assertEquals(
            "For Summer Crops Bundle\nNext in Summer\nAlso at the Traveling Cart",
            BundleShoppingList().details(tomato),
        )
        // In Summer it is in season, with no next season and no cart line.
        val summer = realList(farm(season = Season.SUMMER)).inSeasonLines.single { it.name == "Tomato" }
        assertNull(summer.nextSeason)
        assertFalse(summer.showsTravelingCart)
    }

    @Test
    fun twoQualityRequirementsOfOneItemStayTwoLines() = runBlocking {
        val farm = farm(remixed = true)
        // Pantry-4 offers the remixed Quality Crops (Parsnip at gold) beside the remixed Spring Crops (Parsnip, any).
        if (shownBundles(farm).none { it.bundleId == "remixed-quality-crops-bundle" }) {
            assertTrue(cc.choose(farm, "pantry-4", "remixed-quality-crops-bundle"))
        }
        val shown = shownBundles(farm).map { it.bundleId }
        assertTrue("remixed-spring-crops-bundle" in shown && "remixed-quality-crops-bundle" in shown)
        val parsnips = all(realList(farm)).filter { it.itemId == "(O)24" }
        assertEquals(listOf("(O)24|any", "(O)24|gold"), parsnips.map { it.id })
        assertEquals(listOf(null, "gold"), parsnips.map { it.minQuality })
        assertEquals(listOf(listOf("Spring Crops Bundle"), listOf("Quality Crops Bundle")), parsnips.map { it.bundles })
        assertEquals("Gold quality or better\nFor Quality Crops Bundle", BundleShoppingList().details(parsnips[1]))
    }

    @Test
    fun aCheckedSlotLeavesItsLinesQuantity() = runBlocking {
        val farm = farm()
        val before = all(realList(farm))
        val bundles = shownBundles(farm)
        // A line two open bundles share, whose first bundle stays open after one more check.
        val line = before.first { line ->
            line.bundles.size >= 2 && bundles.first { it.name == line.bundles[0] }.needed > 1
        }
        val bundle = bundles.first { it.name == line.bundles[0] }
        val slot = bundle.items.first { !it.isCompleted && it.name == line.name }
        cc.toggle(farm, slot)
        val after = all(realList(farm)).single { it.id == line.id }
        assertEquals(line.quantity - slot.quantity, after.quantity)
        assertEquals(line.bundles - bundle.name, after.bundles)
        assertEquals(before.size, all(realList(farm)).size)
    }

    @Test
    fun aCompletedBundleContributesNothing() = runBlocking {
        val farm = farm()
        // A bundle that lists more rows than it needs, so completing it leaves open slots that must go too.
        val bundle = shownBundles(farm).first { it.items.size > it.needed }
        assertTrue(all(realList(farm)).any { bundle.name in it.bundles })
        for (item in bundle.items.take(bundle.needed)) cc.toggle(farm, item)
        val completed = shownBundles(farm).single { it.id == bundle.id }
        assertTrue(completed.isCompleted)
        assertTrue(completed.items.any { !it.isCompleted })
        assertFalse(all(realList(farm)).any { bundle.name in it.bundles })
    }

    @Test
    fun aRemixedFarmsPlacedRemixedOnlyBundleContributesItsRows() = runBlocking {
        val farm = farm(remixed = true)
        val remixedOnly = shownBundles(farm).filter { it.items.any { item -> item.key.domain == TrackerDomains.CC_REMIXED } }
        assertTrue(remixedOnly.isNotEmpty())
        val lines = all(realList(farm))
        for (bundle in remixedOnly) {
            for (item in bundle.items) {
                assertTrue("${bundle.name}/${item.name}", lines.any { it.name == item.name && bundle.name in it.bundles })
            }
        }
        // Lines only the remixed set has come from its remixed-only bundles, and the standard farm has none of them.
        val remixedOnlyIds = lines.map { it.id }.toSet() - all(realList(farm())).map { it.id }.toSet()
        assertTrue(remixedOnlyIds.isNotEmpty())
        for (id in remixedOnlyIds) {
            val line = lines.single { it.id == id }
            assertTrue(id, remixedOnly.any { bundle -> bundle.name in line.bundles && bundle.items.any { it.name == line.name } })
        }
    }

    /** A standard quality row has no item id of its own: it opens, sorts and groups as its base item (iOS `bundleItemIDForName`). */
    @Test
    fun aQualityRowTakesItsBaseItemAndGroup() = runBlocking {
        val graph = guideData.itemGraph()
        val qualityRows = guideData.bundles().rows.filter { it.variant == GuideData.STANDARD_BUNDLE_VARIANT }
            .flatMap { it.items }.filter { it.itemId == null && it.minQuality != null }
        assertEquals(7, qualityRows.size)
        val lines = all(realList(farm()))
        for (row in qualityRows) {
            val line = lines.single { it.name == row.name }
            assertEquals("key unchanged", "${row.name}|${row.minQuality}", line.id)
            val base = BundleItemNames.baseName(row.name)
            assertNotNull(row.name, base)
            assertNotNull(row.name, line.itemId)
            assertEquals(row.name, graph.itemNamed(base!!)?.id, line.itemId)
        }
        val parsnip = lines.single { it.name == "Parsnip High Quality" }
        assertEquals("(O)24", parsnip.itemId)
        assertEquals(ShoppingSourceGroup.CROPS, parsnip.group)
        assertEquals(ShoppingSourceGroup.FISH, lines.single { it.name == "Void Salmon (Gold or iridium Quality)" }.group)
        val wine = lines.single { it.name == "Wine Silver Quality" }
        assertEquals("(O)348", wine.itemId)
        assertEquals(ShoppingSourceGroup.OTHER, wine.group)
        assertEquals("Ancient Fruit", BundleItemNames.baseName("Ancient Fruit (Gold Quality)"))
        assertNull(BundleItemNames.baseName("Parsnip"))
    }

    @Test
    fun theSpringCountsOfANewFarmMatchTheTable() = runBlocking {
        // Computed from Bundles.json alone: one line per (row id or name, min quality) over every standard row, in
        // season when the first such row's seasons hold spring or are empty.
        val firstSeasons = LinkedHashMap<String, List<String>>()
        for (row in guideData.bundles().rows.filter { it.variant == GuideData.STANDARD_BUNDLE_VARIANT }) {
            for (item in row.items) firstSeasons.putIfAbsent("${item.itemId ?: item.name}|${item.minQuality ?: "any"}", item.seasons)
        }
        val inSeason = firstSeasons.values.count { it.isEmpty() || "spring" in it }
        val list = realList(farm())
        assertEquals(inSeason, list.inSeasonLines.size)
        assertEquals(firstSeasons.size - inSeason, list.outOfSeason.size)
        assertEquals(firstSeasons.keys, all(list).map { it.id }.toSet())
    }

    /** iOS `CommunityCenterRemixCompletionTests.testACompletedRemixedAdventurersContributesNoShoppingLines`. */
    @Test
    fun testACompletedRemixedAdventurersContributesNoShoppingLines() = runBlocking {
        val adventurers = guideData.bundles().rows.single { it.id == "remixed-adventurers-bundle" }
        val builder = BundleShoppingListBuilder(listOf(adventurers)) { emptyList() }
        fun lines(checked: Int): List<String> {
            val bundle = CcBundle(
                id = "boiler-room-1.${adventurers.id}", name = adventurers.name, bundleId = adventurers.id,
                slotId = "boiler-room-1", needed = CommunityCenterSlots.neededCount(adventurers, remixedOnly = true),
                itemPickCount = adventurers.itemPickCount,
                items = adventurers.items.zip(CommunityCenterSlots.recordKeys(adventurers)).mapIndexed { index, (item, key) ->
                    ccItem(item, key, completed = index < checked, TrackerDomains.CC_REMIXED)
                },
            )
            return all(builder.build(listOf(CcRoom("Boiler Room", "", listOf(bundle))), Season.SPRING)).map { it.name }
        }
        assertEquals("open with 1 of 2: its four other items are listed", 4, lines(checked = 1).size)
        assertEquals("complete with 2 of 2: nothing left to buy", emptyList<String>(), lines(checked = 2))
    }

    /**
     * iOS `testChangingARemixedSlotChoiceChangesTheList`, on the real tables: choosing Spirit's Eve for bulletin-board-1
     * brings its rows and takes the bundle it replaced off; a remixed-only check-off (`ccRemixed`) takes its slot off;
     * Standard shows the standard set again.
     */
    @Test
    fun testChangingARemixedSlotChoiceChangesTheList() = runBlocking {
        val farm = farm(remixed = true)
        val pinned = shownBundles(farm).single { it.slotId == "bulletin-board-2" }.bundleId
        assertTrue(cc.choose(farm, "bulletin-board-2", pinned))
        val replaced = shownBundles(farm).single { it.slotId == "bulletin-board-1" }
        val spiritsEveName = guideData.bundles().rows.single { it.id == "spirits-eve-bundle" }.name
        assertFalse(all(realList(farm)).any { spiritsEveName in it.bundles })
        assertTrue(all(realList(farm)).any { replaced.name in it.bundles })

        assertTrue(cc.choose(farm, "bulletin-board-1", "spirits-eve-bundle"))
        val spiritsEve = shownBundles(farm).single { it.bundleId == "spirits-eve-bundle" }
        val after = all(realList(farm))
        for (item in spiritsEve.items) assertTrue(item.name, after.any { it.name == item.name && spiritsEve.name in it.bundles })
        // bulletin-board-2 is pinned, so the bundle Spirit's Eve replaced is shown nowhere now, and has no line.
        assertTrue(shownBundles(farm).none { it.name == replaced.name })
        assertFalse(after.any { replaced.name in it.bundles })

        val corn = spiritsEve.items.single { it.name == "Corn" }
        assertEquals(CcKey(TrackerDomains.CC_REMIXED, "spirits-eve-bundle.(O)270"), corn.key)
        cc.toggle(farm, corn)
        assertFalse(all(realList(farm)).any { it.name == "Corn" && spiritsEve.name in it.bundles })

        store.updateContext(farm.id, farm.context.copy(remixedBundles = false))
        val standardFarm = store.farms().first().single { it.id == farm.id }
        val standardNames = shownBundles(standardFarm).map { it.name }.toSet()
        assertEquals(31, standardNames.size)
        assertTrue(all(realList(standardFarm)).flatMap { it.bundles }.all { it in standardNames })
        assertFalse(all(realList(standardFarm)).any { spiritsEve.name in it.bundles })
    }

    // endregion

    // region iOS fixture (`CommunityCenterShoppingTests.ShopFixture`)

    private fun item(
        id: String?, name: String, quantity: Int = 1, seasons: List<Season>, cart: Boolean = false, quality: String? = null,
    ) = BundleItem(name, id, quantity, quality, null, seasons.map { it.raw }, emptyList(), cart)

    private fun bundle(id: String, name: String, room: String, needed: Int, items: List<BundleItem>, variant: String = "standard") =
        BundleRow(id, name, room, "", variant, needed, null, items, BundleReward("", null, 1))

    private val allSeasons = Season.entries.toList()

    /** Rooms in this order: Crafts Room, Pantry, Fish Tank, Bulletin Board, Vault. */
    private val table: List<BundleRow> = listOf(
        bundle("spring-foraging-bundle", "Spring Foraging Bundle", "Crafts Room", 2, listOf(
            item("(O)16", "Wild Horseradish", seasons = listOf(Season.SPRING)),
            item("(O)18", "Daffodil", seasons = listOf(Season.SPRING)),
            item("(O)296", "Salmonberry", seasons = listOf(Season.SPRING)),
        )),
        bundle("winter-foraging-bundle", "Winter Foraging Bundle", "Crafts Room", 1, listOf(
            item("(O)283", "Holly", seasons = listOf(Season.WINTER)),
        )),
        bundle("summer-crops-bundle", "Summer Crops Bundle", "Pantry", 2, listOf(
            item("(O)254", "Melon", seasons = listOf(Season.SUMMER)),
            item("(O)256", "Tomato", seasons = listOf(Season.SUMMER), cart = true),
        )),
        bundle("quality-crops-bundle", "Quality Crops Bundle", "Pantry", 1, listOf(
            item("(O)254", "Melon", quantity = 5, seasons = listOf(Season.SUMMER), quality = "gold"),
        )),
        bundle("artisan-bundle", "Artisan Bundle", "Pantry", 1, listOf(
            item("(O)724", "Maple Syrup", quantity = 2, seasons = allSeasons, cart = true),
        )),
        bundle("river-fish-bundle", "River Fish Bundle", "Fish Tank", 1, listOf(
            item("(O)145", "Sunfish", seasons = listOf(Season.SPRING, Season.SUMMER)),
        )),
        bundle("chefs-bundle", "Chef's Bundle", "Bulletin Board", 2, listOf(
            item("(O)724", "Maple Syrup", seasons = allSeasons, cart = true),
            item("(O)103", "Ancient Doll", seasons = allSeasons),
        )),
        bundle("dye-bundle", "Dye Bundle", "Bulletin Board", 1, listOf(
            item("(O)420", "Red Mushroom", seasons = listOf(Season.SUMMER, Season.FALL)),
            item("(O)421", "Sunflower", seasons = listOf(Season.SUMMER, Season.FALL)),
        )),
        bundle("2500-bundle", "2,500 Bundle", "Vault", 1, listOf(item(null, "2,500g", seasons = allSeasons))),
        // Remixed only, with no seasons: the 58-row case of the shipped table (Mead).
        bundle("remixed-brewers-bundle", "Brewer's Bundle", "Vault", 1, listOf(item("(O)459", "Mead", seasons = emptyList())),
            variant = "remixed"),
    )

    private val kinds: Map<String, List<String>> = mapOf(
        "(O)16" to listOf("forage"), "(O)18" to listOf("forage"), "(O)296" to listOf("forage", "grow"),
        "(O)283" to listOf("forage"), "(O)254" to listOf("grow"), "(O)256" to listOf("grow"), "(O)145" to listOf("fish"),
        "(O)103" to listOf("museum-find"), "(O)420" to listOf("forage"), "(O)421" to listOf("grow"),
    )

    /** Checked at the start: Daffodil (a slot of an open bundle) and Red Mushroom, which completes Dye. */
    private val startChecked = setOf("Spring Foraging Bundle/Daffodil", "Dye Bundle/Red Mushroom")

    private val builder = BundleShoppingListBuilder(table) { kinds[it].orEmpty() }

    private fun ccItem(item: BundleItem, entityId: String, completed: Boolean, domain: String = TrackerDomains.CC_STANDARD) =
        CcItem(item.name, item.quantity, item.itemId, item.seasons, "", item.travelingMerchant, item.alternativeGroup,
            CcKey(domain, entityId), completed)

    /**
     * The fixture farm's standard rooms in table order, its slots checked by `"<bundle>/<item>"` in [checked]; with
     * [brewers], the remixed-only Brewer's Bundle added to the Vault (iOS `rooms(_:brewers:)`).
     */
    private fun rooms(checked: Set<String> = startChecked, brewers: Boolean = true): List<CcRoom> {
        fun cc(row: BundleRow, remixed: Boolean) = CcBundle(
            id = row.id, name = row.name, bundleId = row.id, slotId = if (remixed) "vault-4" else null, needed = row.needed,
            itemPickCount = null,
            items = row.items.map {
                ccItem(it, "${row.id}.${it.itemId}", "${row.name}/${it.name}" in checked,
                    if (remixed) TrackerDomains.CC_REMIXED else TrackerDomains.CC_STANDARD)
            },
        )
        val standard = table.filter { it.variant == "standard" }
        return standard.map { it.room }.distinct().map { room ->
            val bundles = standard.filter { it.room == room }.map { cc(it, remixed = false) } +
                if (brewers && room == "Vault") listOf(cc(table.last(), remixed = true)) else emptyList()
            CcRoom(room, "", bundles)
        }
    }

    private fun names(lines: List<ShoppingLine>) = lines.map { it.name }

    // Builder

    @Test
    fun testTheSpringListOnTheFixture() {
        val list = builder.build(rooms(), Season.SPRING)
        assertEquals(listOf(ShoppingSourceGroup.FORAGE, ShoppingSourceGroup.FISH, ShoppingSourceGroup.OTHER), list.inSeason.map { it.group })
        assertEquals(
            listOf(listOf("Wild Horseradish", "Salmonberry"), listOf("Sunfish"), listOf("Maple Syrup", "Ancient Doll", "2,500g", "Mead")),
            list.inSeason.map { names(it.lines) },
        )
        assertEquals(listOf("Holly", "Melon", "Tomato", "Melon"), names(list.outOfSeason))
        assertEquals(listOf(Season.WINTER, Season.SUMMER, Season.SUMMER, Season.SUMMER), list.outOfSeason.map { it.nextSeason })
    }

    @Test
    fun testCompletedBundlesAndCompletedSlotsAreLeftOut() {
        val all = builder.build(rooms(), Season.SUMMER)
        val shown = names(all.inSeasonLines + all.outOfSeason)
        assertFalse("Dye is complete (Red Mushroom of 1)", "Sunflower" in shown)
        assertFalse("Red Mushroom" in shown)
        assertFalse("a checked slot", "Daffodil" in shown)
        val reopened = builder.build(rooms(checked = emptySet()), Season.SUMMER)
        val back = names(reopened.inSeasonLines)
        assertTrue("Sunflower" in back)
        assertTrue("Red Mushroom" in back)
        assertFalse("Daffodil is spring-only", "Daffodil" in back)
        assertTrue("Daffodil" in names(reopened.outOfSeason))
    }

    @Test
    fun testAnAllSeasonAndASeasonlessItemAreInSeasonEverySeason() {
        for (season in Season.entries) {
            val list = builder.build(rooms(), season)
            assertTrue("$season", "Maple Syrup" in names(list.inSeasonLines))
            assertTrue("a bundle item with no seasons, $season", "Mead" in names(list.inSeasonLines))
            assertFalse("$season", "Mead" in names(list.outOfSeason))
        }
    }

    @Test
    fun testASummerOnlyItemIsOutOfSeasonInSpringLabelledSummer() {
        val spring = builder.build(rooms(), Season.SPRING)
        assertFalse("Tomato" in names(spring.inSeasonLines))
        assertEquals(Season.SUMMER, spring.outOfSeason.single { it.name == "Tomato" }.nextSeason)
        val summer = builder.build(rooms(), Season.SUMMER)
        assertTrue("Tomato" in names(summer.inSeasonLines))
        assertEquals(
            listOf("Wild Horseradish spring", "Salmonberry spring", "Holly winter"),
            summer.outOfSeason.map { "${it.name} ${it.nextSeason?.raw ?: "-"}" },
        )
        val fall = builder.build(rooms(), Season.FALL)
        assertEquals(Season.WINTER, fall.outOfSeason.first { it.name == "Holly" }.nextSeason)
        assertEquals("cyclic: after fall, spring", Season.SPRING, fall.outOfSeason.first { it.name == "Sunfish" }.nextSeason)
    }

    @Test
    fun testTheNextSeasonIsTheFirstAfterTheFarmsNotTheFirstListed() {
        val odd = listOf(bundle("b", "Odd Bundle", "Pantry", 1, listOf(item("(O)1", "Spring And Fall", seasons = listOf(Season.SPRING, Season.FALL)))))
        val build = BundleShoppingListBuilder(odd) { emptyList() }
        // The room's row carries no seasons: the table's are the ones used.
        val room = listOf(CcRoom("Pantry", "", listOf(CcBundle("b", "Odd Bundle", "b", null, 1, null, listOf(
            CcItem("Spring And Fall", 1, "(O)1", emptyList(), "", false, null, CcKey(TrackerDomains.CC_STANDARD, "x"), false),
        )))))
        assertEquals(listOf(Season.FALL), build.build(room, Season.SUMMER).outOfSeason.map { it.nextSeason })
        assertEquals(listOf(Season.SPRING), build.build(room, Season.WINTER).outOfSeason.map { it.nextSeason })
        assertEquals(listOf("Spring And Fall"), names(build.build(room, Season.FALL).inSeasonLines))
    }

    @Test
    fun testQuantitiesSumAcrossBundlesAndAQualityRequirementIsItsOwnLine() {
        val list = builder.build(rooms(), Season.SUMMER)
        val syrup = list.inSeasonLines.filter { it.name == "Maple Syrup" }
        assertEquals("2 (Artisan) + 1 (Chef's)", listOf(3), syrup.map { it.quantity })
        assertEquals(listOf("Artisan Bundle", "Chef's Bundle"), syrup.first().bundles)
        val melons = list.inSeasonLines.filter { it.name == "Melon" }
        assertEquals(listOf(1, 5), melons.map { it.quantity })
        assertEquals(listOf(null, "gold"), melons.map { it.minQuality })
        assertEquals(listOf(listOf("Summer Crops Bundle"), listOf("Quality Crops Bundle")), melons.map { it.bundles })
    }

    @Test
    fun testLinesAreGroupedBySourceKind() {
        val list = builder.build(rooms(), Season.SUMMER)
        assertEquals(listOf(ShoppingSourceGroup.CROPS, ShoppingSourceGroup.FISH, ShoppingSourceGroup.OTHER), list.inSeason.map { it.group })
        assertEquals(
            listOf(listOf("Melon", "Tomato", "Melon"), listOf("Sunfish"), listOf("Maple Syrup", "Ancient Doll", "2,500g", "Mead")),
            list.inSeason.map { names(it.lines) },
        )
        val spring = builder.build(rooms(), Season.SPRING)
        assertEquals("Salmonberry: forage and grow", listOf(ShoppingSourceGroup.FORAGE, ShoppingSourceGroup.FORAGE),
            spring.inSeason.first().lines.map { it.group })
        assertEquals(listOf("Forage", "Crops", "Fish", "Other"), ShoppingSourceGroup.entries.map { it.title })
        assertNull("money opens nothing", spring.inSeasonLines.first { it.name == "2,500g" }.itemId)
    }

    @Test
    fun testTheTravelingCartBadgeIsOnlyOnOutOfSeasonMerchantLines() {
        val spring = builder.build(rooms(), Season.SPRING)
        assertEquals(listOf("Tomato"), names(spring.outOfSeason.filter { it.showsTravelingCart }))
        assertEquals(listOf("Maple Syrup"), names(spring.inSeasonLines.filter { it.travelingMerchant }))
        assertTrue(spring.inSeasonLines.none { it.showsTravelingCart })
        assertFalse("Tomato in season: no badge", builder.build(rooms(), Season.SUMMER).inSeasonLines.any { it.showsTravelingCart })
    }

    // The view model the screen draws. iOS `ShoppingBed` has no Brewer's Bundle.

    private val model = BundleShoppingList()

    private fun sections(
        season: Season = Season.SPRING, checked: Set<String> = startChecked, search: String = "", showsOutOfSeason: Boolean = false,
    ) = model.sections(builder.build(rooms(checked, brewers = false), season), search, showsOutOfSeason = showsOutOfSeason)

    @Test
    fun testAdvancingTheFarmSeasonChangesTheInSeasonSection() {
        val spring = sections().map { it.title }
        assertEquals(listOf("Forage", "Fish", "Other", "Out of season"), spring)
        val summer = sections(Season.SUMMER)
        assertEquals(listOf("Crops", "Fish", "Other", "Out of season"), summer.map { it.title })
        assertEquals(listOf("Melon", "Melon ×5", "Tomato"), summer.first().lines.map(model::title))
        assertEquals(spring, sections().map { it.title })
        assertEquals(listOf("Wild Horseradish", "Salmonberry"), sections().first().lines.map(model::title))
    }

    @Test
    fun testEachLineSaysItsQualityBundlesNextSeasonAndCart() {
        val shown = sections(showsOutOfSeason = true)
        val out = shown.last()
        assertEquals(ShoppingSectionKind.OutOfSeason(4), out.kind)
        assertEquals(
            listOf(
                "Melon | For Summer Crops Bundle\nNext in Summer",
                "Melon ×5 | Gold quality or better\nFor Quality Crops Bundle\nNext in Summer",
                "Tomato | For Summer Crops Bundle\nNext in Summer\nAlso at the Traveling Cart",
                "Holly | For Winter Foraging Bundle\nNext in Winter",
            ),
            out.lines.map { "${model.title(it)} | ${model.details(it)}" },
        )
        val other = shown.first { it.title == "Other" }
        assertEquals(
            listOf("Ancient Doll | For Chef's Bundle", "Maple Syrup ×3 | For Artisan Bundle, Chef's Bundle", "2,500g | For 2,500 Bundle"),
            other.lines.map { "${model.title(it)} | ${model.details(it)}" },
        )
    }

    @Test
    fun testTheOutOfSeasonSectionStartsCollapsed() {
        val out = sections().last()
        assertEquals(ShoppingSectionKind.OutOfSeason(4), out.kind)
        assertTrue(out.lines.isEmpty())
        assertEquals("Show 4 out-of-season items", model.outOfSeasonToggleTitle(4, showsOutOfSeason = false))
        assertEquals(4, sections(showsOutOfSeason = true).last().lines.size)
        assertEquals("Hide 4 out-of-season items", model.outOfSeasonToggleTitle(4, showsOutOfSeason = true))
        assertEquals("Show 1 out-of-season item", model.outOfSeasonToggleTitle(1, showsOutOfSeason = false))
    }

    @Test
    fun testACheckedSlotLeavesTheListOnTheNextRead() {
        assertEquals(listOf("Wild Horseradish", "Salmonberry"), sections(showsOutOfSeason = true).first().lines.map { it.name })
        val melon = startChecked + "Summer Crops Bundle/Melon"
        assertEquals("the Summer Crops Melon goes", listOf("Melon", "Tomato", "Holly"),
            sections(checked = melon, showsOutOfSeason = true).last().lines.map { it.name })
        val horseradish = melon + "Spring Foraging Bundle/Wild Horseradish"
        assertEquals("Salmonberry goes with its bundle", listOf("Fish", "Other", "Out of season"),
            sections(checked = horseradish).map { it.title })
    }

    @Test
    fun testTheNotesWhenNothingIsLeftToFill() {
        val everything = table.filter { it.variant == "standard" }.flatMap { b -> b.items.map { "${b.name}/${it.name}" } }.toSet()
        assertEquals(listOf(ShoppingSection(ShoppingSectionKind.Note, "Every open bundle is filled", emptyList())), sections(checked = everything))
        assertEquals(listOf("Nothing left to fill this season", "Out of season"),
            sections(checked = everything - "Winter Foraging Bundle/Holly").map { it.title })
    }

    @Test
    fun testSearchMatchesItemOrBundle() {
        assertEquals(listOf("Maple Syrup"), sections(search = "artisan", showsOutOfSeason = true).flatMap { it.lines }.map { it.name })
        val tomato = sections(search = "tomato", showsOutOfSeason = true)
        assertEquals("no note while searching", listOf("Out of season"), tomato.map { it.title })
        assertEquals(listOf("Tomato"), tomato.flatMap { it.lines }.map { it.name })
        assertTrue(sections(search = "zzz", showsOutOfSeason = true).isEmpty())
    }

    @Test
    fun testSortInGameAndAToZ() {
        assertEquals(listOf("Wild Horseradish", "Salmonberry"), sections().first().lines.map { it.name })
        model.apply(model.options.copy(sort = ListSort.ALPHABETICAL))
        assertEquals(listOf("Salmonberry", "Wild Horseradish"), sections().first().lines.map { it.name })
        // The sort can also be passed in.
        val list = builder.build(rooms(brewers = false), Season.SPRING)
        assertEquals(listOf("Wild Horseradish", "Salmonberry"), model.sections(list, sort = ListSort.IN_GAME).first().lines.map { it.name })
    }

    @Test
    fun testTheListIDAndPlaceholderAreTheFrozenLiterals() {
        assertEquals("communityCenter.shopping", BundleShoppingList.LIST_ID)
        assertEquals("Search items", BundleShoppingList.PLACEHOLDER)
        assertEquals("What can I fill this season", BundleShoppingList.TITLE)
        assertEquals("the shipped list is untouched", "communityCenter.items", CommunityCenterListModel.LIST_ID)
    }

    /** iOS `CommunityCenterShoppingScreenTests.testSortIsStoredUnderTheShoppingListsEntry`, its model half. */
    @Test
    fun testSortIsStoredUnderTheShoppingListsEntry() {
        val store = ListDisplayOptionsStore(listPreferences)
        val menu = model.menu(store)
        assertEquals("Sort only", listOf(ListDisplayOptionsMenu.SORT_SECTION_KEY), menu.sections.map { it.key })
        assertEquals(listOf("Wild Horseradish", "Salmonberry"), sections().first().lines.map { it.name })
        menu.update { it.copy(sort = ListSort.ALPHABETICAL) }
        assertEquals(listOf("Salmonberry", "Wild Horseradish"), sections().first().lines.map { it.name })
        assertEquals(ListSort.ALPHABETICAL, store.options("communityCenter.shopping").sort)
        assertNotNull(listPreferences.getString("communityCenter.shopping", null))
        assertNull("not the bundle list's entry", listPreferences.getString("communityCenter.items", null))
        // A new model reads the saved sort.
        assertEquals(ListSort.ALPHABETICAL, BundleShoppingList().also { it.menu(store) }.sort)
    }

    // endregion
}
