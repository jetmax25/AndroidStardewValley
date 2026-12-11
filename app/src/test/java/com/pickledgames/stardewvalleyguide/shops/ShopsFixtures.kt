package com.pickledgames.stardewvalleyguide.shops

import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CcBundle
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CcItem
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CcRoom
import com.pickledgames.stardewvalleyguide.farm.CcKey
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.FestivalRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import kotlinx.coroutines.runBlocking

/**
 * The bundled tables, read once for the whole test run (iOS `ShopsTables` in `ShopsTestBed.swift:8-24` at `034ccf35`),
 * the small rows for the cases the bundled tables do not hold as needed (iOS `ShopsFixtures`, `:26-60`), and the test
 * bed's fixed farm (iOS `LocalFarmContext`, `:63-90`).
 */
object ShopsFixtures {

    /** `Shops.json`, `ShopClosures.json`, `RecurringEvents.json` and `Festivals.json` as the app reads them. */
    val bundled: ShopsTables by lazy { runBlocking { ShopsTables.load(GuideDataTestFiles.guideData()) } }

    /** The bundled item graph, read once (iOS `ShopsTables.loader` as `items`). */
    val items: ItemGraph by lazy { runBlocking { GuideDataTestFiles.guideData().itemGraph() } }

    /** The item graph's name for an id, null when it does not know it (iOS `items.item(id)?.name`). */
    val itemName: (String) -> String? = { items.item(it)?.name }

    /** The test bed's farm (id [FARM_ID]) on [season] [day] of year 1 (iOS `LocalFarmContext.set(day:season:remixed:)`). */
    fun farm(day: Int, season: Season, remixed: Boolean = false, id: Long = FARM_ID): StoredFarm =
        StoredFarm(id, "Test", FarmContext(day = day, season = season, remixedBundles = remixed))

    const val FARM_ID = 1L

    /** A shop open 9:00 to 17:00 that closes for festivals and on a dated day. */
    val shop = Shop(
        id = "fixture-shop", name = "Fixture Shop", ownerVillagerId = null, ownerName = "Owner", location = "Town",
        open = 900, close = 1700, note = null, stockRotates = false, stock = emptyList(),
    )

    val closure = ShopClosure(
        id = "fixture-shop", shopName = "Fixture Shop", closedWeekdays = emptyList(), closedOnFestivals = true,
        extraClosures = listOf(ShopClosure.ExtraClosure(Season.FALL, 4, "Owner's check-up")), note = null,
    )

    fun festival(id: String, season: Season, day: Int, shopsClosed: Boolean): FestivalRow = FestivalRow(
        id = id, name = "Fixture Fair", season = season.raw, days = listOf(day), startTime = "9:00", endTime = "14:00",
        location = "Town", summary = "", shopsClosed = shopsClosed, inGameOrder = 1, minigameTips = emptyList(),
        bringList = emptyList(), shopStock = emptyList(),
    )

    /** A bundle item as iOS `ShopsFixtures.item`: [seasons] empty where iOS has no availability. */
    fun item(
        name: String,
        done: Boolean = false,
        cart: Boolean = true,
        seasons: List<String> = SUMMER_ONLY,
        bundleId: String = "fixture-bundle",
    ): CcItem = CcItem(
        name = name, quantity = 1, itemId = null, seasons = seasons, guide = "", travelingMerchant = cart,
        alternativeGroup = null, key = CcKey(TrackerDomains.CC_STANDARD, "$bundleId.$name"), isCompleted = done,
    )

    val SUMMER_ONLY = listOf("summer")
    val SPRING_ONLY = listOf("spring")

    private fun bundle(id: String, name: String, needed: Int, items: List<CcItem>): CcBundle =
        CcBundle(id = id, name = name, bundleId = id, slotId = null, needed = needed, itemPickCount = null, items = items)

    /**
     * Gate G2's fake Center rooms (iOS `ShopsFixtures.rooms`), read in Spring: three flagged summer-only items (one
     * done) count 2; a flagged spring item (in season), an unflagged summer item, a flagged item with no seasons, and
     * a flagged summer item in a completed bundle count none.
     */
    val rooms: List<CcRoom> = listOf(
        CcRoom(
            name = "Pantry", reward = "",
            bundles = listOf(
                bundle(
                    "summer-crops-bundle", "Summer Crops Bundle", needed = 4,
                    items = listOf(
                        item("Melon"), item("Blueberry"), item("Hot Pepper", done = true),
                        item("Parsnip", seasons = SPRING_ONLY), item("Tomato", cart = false),
                        item("Mystery", seasons = emptyList()),
                    ).map { it.copy(key = CcKey(TrackerDomains.CC_STANDARD, "summer-crops-bundle.${it.name}")) },
                ),
                bundle(
                    "done-bundle", "Done Bundle", needed = 1,
                    items = listOf(item("Radish", done = true, bundleId = "done-bundle"), item("Poppy", bundleId = "done-bundle")),
                ),
            ),
        ),
    )
}
