package com.pickledgames.stardewvalleyguide.caveguide

/**
 * Hand-built cave-area rows shaped like ASV-561's tables, so the engines' rules are pinned independently of the
 * generated content: iOS `CaveAreaFixtures` (`Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/
 * CaveAreaFixtures.swift:1-26, 31-68` at `034ccf35`). Its `planner(_:)` helper (`:27-30`) lands with ASV-572, beside
 * the planner. Shared by the Skull Cavern (ASV-572) and Volcano (ASV-575) tests.
 */
object CaveAreaFixtures {
    private val weights: Map<SkullCavernPlannerConstants.Explosive, Int> = mapOf(
        SkullCavernPlannerConstants.Explosive.CHERRY_BOMB to 1,
        SkullCavernPlannerConstants.Explosive.BOMB to 2,
        SkullCavernPlannerConstants.Explosive.MEGA_BOMB to 4,
    )

    /** AC1's constants: cherry 1 / bomb 2 / mega 4; neutral 3 and very good 2 cherry equivalents per floor. */
    val constants = SkullCavernPlannerConstants(
        isAppEstimate = true,
        explosiveWeights = weights,
        cherryEquivalentsPerFloor = mapOf(
            LuckTier.VERY_GOOD to 2, LuckTier.GOOD to 2, LuckTier.NEUTRAL to 3, LuckTier.BAD to 4, LuckTier.VERY_BAD to 4,
        ),
    )

    /** A distinct divisor per tier, so a tier read from another tier's entry gives a different answer. */
    val distinctTierConstants = SkullCavernPlannerConstants(
        isAppEstimate = true,
        explosiveWeights = weights,
        cherryEquivalentsPerFloor = mapOf(
            LuckTier.VERY_GOOD to 1, LuckTier.GOOD to 2, LuckTier.NEUTRAL to 3, LuckTier.BAD to 4, LuckTier.VERY_BAD to 6,
        ),
    )

    fun qi(id: String, cave: QiFloorTarget.Cave, floor: Int): QiFloorTarget = QiFloorTarget(
        id = id, source = QiFloorTarget.Source.QUEST, sourceId = id, cave = cave, targetFloor = floor, dangerous = false,
        timeLimitDays = null, reward = "reward",
    )

    val qiTargets: List<QiFloorTarget> = listOf(
        qi("target-25", QiFloorTarget.Cave.SKULL_CAVERN, floor = 25),
        qi("mines-120", QiFloorTarget.Cave.MINES, floor = 120),
    )

    /** Floors 10 down to 1 (iOS `.reversed()`): the dwarf shop on 5, the Forge on [forge]. */
    fun volcanoFloors(forge: Int = 10): List<VolcanoFloor> = (1..10).map { floor ->
        val features = buildList {
            if (floor == 5) add(VolcanoFeature.DWARF_SHOP)
            if (floor == forge) add(VolcanoFeature.FORGE)
        }
        VolcanoFloor(
            id = "volcano-$floor", floor = floor, features = features, monsterIds = emptyList(), resources = emptyList(),
        )
    }.reversed()

    val shop: List<VolcanoShopItem> = listOf(
        VolcanoShopItem(
            id = "warp-totem", itemId = "(O)886", kind = VolcanoShopItem.Kind.ITEM, price = 10, currencyItemId = "(O)848",
            availability = VolcanoShopItem.Availability.ALWAYS, chancePercent = null, limit = null,
        ),
    )

    /** [name] defaults to Swift's `id.capitalized` (each word's first letter upper-cased). */
    fun enchantment(id: String, targets: List<ForgeTarget>, name: String? = null): ForgeEnchantment = ForgeEnchantment(
        id = id, name = name ?: capitalized(id), appliesTo = targets, innateSet = null, effect = "effect",
        cost = listOf(ForgeEnchantment.Cost("(O)74", 1), ForgeEnchantment.Cost("(O)848", 20)),
    )

    val enchantments: List<ForgeEnchantment> = listOf(
        enchantment("swift", listOf(ForgeTarget.AXE, ForgeTarget.HOE, ForgeTarget.PICKAXE)),
        enchantment("artful", listOf(ForgeTarget.WEAPON)),
        enchantment("shaving", listOf(ForgeTarget.AXE)),
        enchantment("master", listOf(ForgeTarget.FISHING_ROD)),
        enchantment(
            "efficient",
            listOf(ForgeTarget.AXE, ForgeTarget.FISHING_ROD, ForgeTarget.HOE, ForgeTarget.PICKAXE, ForgeTarget.WATERING_CAN),
        ),
        enchantment("bug-killer", listOf(ForgeTarget.WEAPON), name = "Bug Killer"),
    )

    fun area(id: String, name: String, order: Int): CaveSecretArea =
        CaveSecretArea(id = id, name = name, unlockText = "text", unlockItemIds = emptyList(), inGameOrder = order)

    /** In-game order differs from A–Z order on purpose. */
    val areas: List<CaveSecretArea> = listOf(
        area("sewers", "The Sewers", order = 2),
        area("quarry-mine", "Quarry Mine", order = 1),
        area("volcano-dungeon", "Volcano Dungeon", order = 4),
        area("mutant-bug-lair", "Mutant Bug Lair", order = 3),
    )

    private fun capitalized(id: String): String =
        id.split(Regex("(?<=[- ])")).joinToString("") { word -> word.replaceFirstChar { it.uppercaseChar() } }
}
