package com.pickledgames.stardewvalleyguide.shops

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.FestivalRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import kotlinx.coroutines.runBlocking

/**
 * The bundled tables, read once for the whole test run (iOS `ShopsTables` in `ShopsTestBed.swift:8-24` at `034ccf35`),
 * and the small rows for the cases the bundled tables do not hold as needed (iOS `ShopsFixtures`, `:26-40`).
 */
object ShopsFixtures {

    /** `Shops.json`, `ShopClosures.json`, `RecurringEvents.json` and `Festivals.json` as the app reads them. */
    val bundled: ShopsTables by lazy { runBlocking { ShopsTables.load(GuideDataTestFiles.guideData()) } }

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
}
