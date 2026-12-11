package com.pickledgames.stardewvalleyguide.island

/**
 * ASV-580: small island tables with one of each case the screens treat differently, iOS `IslandFixtures`
 * (`Packages/IslandFeature/Tests/IslandFeatureTests/IslandFixtures.swift` at `034ccf35`), by value. Shared by the island
 * model and screen tests (ASV-581..588).
 *
 * - Island West's three rows: in-game order "A lion…" (needs West), "Follow…" (needs West), "Dig…" (no unlock): A–Z
 *   gives "A lion…", "Dig…", "Follow…"; Reachable first puts "Dig…" first.
 * - Counts 3 + 3 + 1 + 1 + 2 = 10 (the West unlock's cost); "big" is 96, so shrine + big = 99.
 */
object IslandFixtures {
    const val BANANA = "(O)91"
    const val MANGO = "(O)834"
    const val TARO = "(O)830"
    const val PUDDING = "(O)904"
    const val MASK = "(H)80"
    const val PHOTO = "(F)2329"
    const val COCONUT = "(O)88"
    const val GOLDEN_COCONUT = "(O)791"
    const val LEG = "(O)823"
    const val RIBS = "(O)824"
    const val BAT = "(O)827"

    val names: Map<String, String> = mapOf(
        BANANA to "Banana", MANGO to "Mango", TARO to "Taro Root", PUDDING to "Banana Pudding", MASK to "Bluebird Mask",
        PHOTO to "Volcano Photo", COCONUT to "Coconut", GOLDEN_COCONUT to "Golden Coconut",
        LEG to "Fossilized Leg", RIBS to "Fossilized Ribs", BAT to "Mummified Bat",
    )

    /**
     * iOS SVG-203. Taro Root is taken by two trades (pudding, mask) and nothing else; "photo" is the give 5 → receive 1
     * case and "mangoes" the give 1 → receive 5 one (the only one whose count needs rounding up: every bundled trade
     * receives 1).
     */
    val trades: List<IslandTrade> = listOf(
        IslandTrade("pudding", TARO, 30, PUDDING, 1, TradeReceiveKind.RECIPE, TradeAvailability.ALWAYS, emptyList(), null),
        IslandTrade("mask", TARO, 30, MASK, 1, TradeReceiveKind.ITEM, TradeAvailability.WEEKDAYS, listOf("wednesday"), null),
        IslandTrade("mangoes", BANANA, 1, MANGO, 5, TradeReceiveKind.ITEM, TradeAvailability.EVEN_DAYS, emptyList(), null),
        IslandTrade("photo", MANGO, 5, PHOTO, 1, TradeReceiveKind.ITEM, TradeAvailability.WEEKDAYS, listOf("sunday"), null),
        IslandTrade(
            "coconut", COCONUT, 10, GOLDEN_COCONUT, 1, TradeReceiveKind.ITEM, TradeAvailability.CONDITIONAL, emptyList(),
            "Stocked once Clint has cracked a Golden Coconut for you.",
        ),
    )

    /** iOS SVG-203: a two-slot collection (one slot asks for 2) and a one-slot one; table order is not in-game order. */
    val collections: List<FieldOfficeCollection> = listOf(
        FieldOfficeCollection("bat", "Bat", 2, listOf(FieldOfficeSlot(BAT, 1)), 1, "fo-bat"),
        FieldOfficeCollection(
            "large", "Large Animal", 1, listOf(FieldOfficeSlot(RIBS, 1), FieldOfficeSlot(LEG, 2)), 6, "fo-large",
        ),
    )

    /** iOS SVG-203: A–Z by clue reads 10, 2, 1; by number 1, 2, 10. */
    val scraps: List<JournalScrap> = listOf(
        JournalScrap("scrap-2", 2, "Map: a dig spot by a palm.", "scrap-2-dig"),
        JournalScrap("scrap-10", 10, "Beach rocks at low tide.", null),
        JournalScrap("scrap-1", 1, "Opening entry, no clue.", null),
    )

    val walnuts: List<IslandWalnut> = listOf(
        IslandWalnut(
            "shrine", IslandArea.ISLAND_EAST, WalnutMethod.PUZZLE, 3, 1, null,
            "Altar wants fruit.", "Set a Banana on the altar.", listOf(BANANA, MANGO),
        ),
        IslandWalnut(
            "crystals", IslandArea.ISLAND_WEST, WalnutMethod.PUZZLE, 3, 2, "west",
            "A lion plays a memory game.", "Repeat the crystal tones.", emptyList(),
        ),
        IslandWalnut(
            "cliff", IslandArea.ISLAND_WEST, WalnutMethod.BUSH, 1, 3, "west",
            "Follow the cliff edge.", "The bush waits where the path ends.", emptyList(),
        ),
        IslandWalnut(
            "dig", IslandArea.ISLAND_WEST, WalnutMethod.DIG, 1, 4, null,
            "Dig by the beach rocks.", "Dig the X by the rocks.", emptyList(),
        ),
        IslandWalnut(
            "big", IslandArea.ANYWHERE, WalnutMethod.OTHER, 96, 5, null,
            "Everything else on the island.", "All the rest.", emptyList(),
        ),
        IslandWalnut(
            "frog", IslandArea.ISLAND_EAST, WalnutMethod.MINIGAME, 2, 6, null,
            "Play the frog game.", "Win the frog game.", emptyList(),
        ),
    )

    val unlocks: List<ParrotUnlock> = listOf(
        ParrotUnlock("north", "Island North", IslandArea.ISLAND_EAST, 1, 1, emptyList()),
        ParrotUnlock("west", "Island West", IslandArea.ISLAND_SOUTH, 10, 2, listOf("north")),
        ParrotUnlock("farmhouse", "Island Farmhouse", IslandArea.ISLAND_WEST, 20, 3, listOf("west")),
    )

    /** The five fixture tables as one [IslandTables] (iOS `IslandTestBed.dependencies()`'s defaults). */
    val tables: IslandTables = IslandTables(walnuts, unlocks, trades, collections, scraps)
}
