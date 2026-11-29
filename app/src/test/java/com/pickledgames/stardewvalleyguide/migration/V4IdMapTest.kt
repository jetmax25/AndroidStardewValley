package com.pickledgames.stardewvalleyguide.migration

import com.pickledgames.stardewvalleyguide.guidedata.BundleRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V4IdMapTest {

    private val data = GuideDataTestFiles.guideData()
    private val bundles: Map<String, BundleRow> = runBlocking { data.bundles().rows.associateBy { it.id } }

    @Test
    fun everyV4IdMapsToAnIosKeyOrIsUnmappableWithAReason() {
        val counts = sortedMapOf<String, Int>()
        val unmappable = V4IdTestFiles.unmappable
        for (column in V4IdTestFiles.COLUMNS) {
            val mapped = V4IdTestFiles.column(column)
            val skipped = unmappable.filter { it["column"] == column }.associate { it.getValue("v4Id") to it["reason"] }
            for (id in V4IdTestFiles.allIds.getValue(column)) {
                val target = mapped[id]
                if (target == null) {
                    assertTrue("$column '$id' is neither mapped nor unmappable", id in skipped)
                    assertTrue("$column '$id' unmappable without a reason", !skipped[id].isNullOrBlank())
                } else {
                    assertTrue("$column '$id' mapped and unmappable", id !in skipped)
                    counts.merge(target.getValue("domain"), 1, Int::plus)
                }
            }
            // Nothing in the map that the id universe does not hold.
            assertEquals(column, V4IdTestFiles.allIds.getValue(column).toSet(), mapped.keys + skipped.keys)
        }
        println("v4 ids mapped per domain: $counts; unmappable: ${unmappable.size}")
        assertEquals(mapOf("ccRemixed" to 108, "ccStandard" to 253, "fish" to 71, "joja" to 5, "museum" to 121), counts)
        assertEquals(emptyList<Any>(), unmappable)
    }

    @Test
    fun everyMappedKeyExistsInTheIosTables() = runBlocking {
        // `<bundleId>.<itemId ?? name>`, `#n` for the n-th row of one key in a bundle (as tools/build_v4_id_map.py).
        val ccKeys = bundles.values.flatMap { bundle ->
            val seen = mutableMapOf<String, Int>()
            bundle.items.map { item ->
                val key = item.itemId ?: item.name
                val n = seen.merge(key, 1, Int::plus)!!
                "${bundle.id}.$key" + if (n > 1) "#$n" else ""
            }
        }.toSet()
        val keys = mapOf(
            "ccStandard" to ccKeys,
            "ccRemixed" to ccKeys,
            "joja" to data.untypedTable("JojaProjects.json").rows.map { it.getValue("id") as String }.toSet(),
            "museum" to data.museum().rows.map { it.id }.toSet(),
            "fish" to data.fish().rows.map { it.id }.toSet(),
        )
        for (column in V4IdTestFiles.COLUMNS) {
            for ((id, target) in V4IdTestFiles.column(column)) {
                val domain = target.getValue("domain")
                val entityId = target.getValue("entityId")
                assertTrue("$id -> $domain/$entityId", entityId in keys.getValue(domain))
            }
        }
    }

    @Test
    fun ccDomainMatchesTheIosBundleVariant() {
        val cc = V4IdTestFiles.column("communityCenterItems")
        for ((id, target) in cc) {
            val domain = target.getValue("domain")
            if (domain == "joja") continue
            val bundle = bundles.values.single { target.getValue("entityId").startsWith(it.id + ".") }
            val expected = if (domain == "ccStandard") "standard" else "remixed"
            assertEquals("$id -> ${bundle.id}", expected, bundle.variant)
        }
    }

    /**
     * Known picks, not derived from the map's own rule: a bundle name iOS has in both variants goes to the
     * standard row from the old app's own room, and to the remixed row from its "Remixed Options" room; a
     * "Remix: " bundle iOS has only as standard goes to that standard row. Item ids are the game's.
     */
    @Test
    fun knownStandardAndRemixedPicks() {
        val cc = V4IdTestFiles.column("communityCenterItems")
        val expected = mapOf(
            // Standard side.
            "Wild HorseradishSpring Foraging Bundle" to ("ccStandard" to "spring-foraging-bundle.(O)16"),
            "ParsnipSpring Crops Bundle" to ("ccStandard" to "spring-crops-bundle.(O)24"),
            "Bat WingAdventurer's Bundle" to ("ccStandard" to "adventurers-bundle.(O)767"),
            "Copper BarRemix: Blacksmiths Bundle" to ("ccStandard" to "blacksmiths-bundle.(O)334"),
            "2,500gRemix: g2500 Bundle" to ("ccStandard" to "2500-bundle.2,500g"),
            "More WoodConstruction Bundle" to ("ccStandard" to "construction-bundle.(O)388#2"),
            "Copper BarBlacksmiths Bundle" to ("ccStandard" to "blacksmiths-bundle.(O)334"), // pre-3->4 spelling
            // Remixed side, including Remix items iOS has in no standard bundle.
            "Spring OnionRemix: Spring Foraging Bundle" to ("ccRemixed" to "remixed-spring-foraging-bundle.(O)399"),
            "HollyRemix: Winter Foraging Bundle" to ("ccRemixed" to "remixed-winter-foraging-bundle.(O)283"),
            "KaleRemix: Spring Crops Bundle" to ("ccRemixed" to "remixed-spring-crops-bundle.(O)250"),
            "Bone FragmentRemix: Adventurers Bundle" to ("ccRemixed" to "remixed-adventurers-bundle.(O)881"),
            "Gold quality ParsnipRemix: Quality Crops Bundle" to ("ccRemixed" to "remixed-quality-crops-bundle.(O)24"),
            // Joja.
            "25,000gJoja: Bridge" to ("joja" to "joja-bridge"),
        )
        for ((id, pick) in expected) {
            assertEquals(id, mapOf("domain" to pick.first, "entityId" to pick.second), cc[id])
        }
        val museum = V4IdTestFiles.column("museumItems")
        assertEquals("lostbook:5", museum.getValue("The Fisherman, Act ILost Books")["entityId"])
        assertEquals("lostbook:5", museum.getValue("The Fisherman, Act I:Lost Books")["entityId"])
        assertEquals("(O)128", V4IdTestFiles.column("fishes").getValue("Pufferfish")["entityId"])
    }
}
