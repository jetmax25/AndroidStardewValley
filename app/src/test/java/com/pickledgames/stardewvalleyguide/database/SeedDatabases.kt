package com.pickledgames.stardewvalleyguide.database

import android.content.Context
import com.pickledgames.stardewvalleyguide.migration.TrackerKey
import com.pickledgames.stardewvalleyguide.migration.V4IdMap
import com.pickledgames.stardewvalleyguide.migration.V4IdTestFiles
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors

/**
 * The committed seed databases (`app/src/test/resources/migration/`, written by
 * `python3 tools/build_v4_id_map.py`; `--check` proves they match a fresh build) and what each must migrate to.
 */
object SeedDatabases {

    /** A seed: resource name, `user_version`, and the v4 ids of farms 1 and 2 per column. */
    data class Seed(val resource: String, val userVersion: Int, val farm1: Map<String, List<String>>, val farm2: Map<String, List<String>>)

    private val FARM2_V4 = mapOf(
            V4IdMap.COMMUNITY_CENTER to listOf("ParsnipSpring Crops Bundle", "WoodConstruction Bundle", "2,500g2,500 Bundle", "Spring OnionRemix: Spring Foraging Bundle"),
            V4IdMap.MUSEUM to listOf("Dwarf Scroll IArtifacts", "QuartzMinerals", "The Fisherman, Act ILost Books"),
            V4IdMap.FISHES to listOf("Pufferfish", "Anchovy"),
    )
    private val FARM2_V3 = mapOf(
            V4IdMap.COMMUNITY_CENTER to listOf("ParsnipSpring Crops Bundle", "WoodConstruction Bundle", "2,500g2,500 Bundle", "Gold BarBlacksmiths Bundle"),
            V4IdMap.MUSEUM to listOf("Dwarf Scroll IArtifacts", "QuartzMinerals", "The Fisherman, Act I:Lost Books"),
            V4IdMap.FISHES to listOf("Pufferfish", "Anchovy"),
    )

    /** Every v4 id but the `Remix: ` and Joja bundles' (they came after DB v3; the tool drops them by room). */
    val v3Ids: Map<String, List<String>> = V4IdTestFiles.allIds.mapValues { (_, ids) ->
        ids.filterNot { "Remix: " in it || "Joja: " in it }
    }

    /** The three historic `Farm` shapes (installs begun on app 1.2+, 1.1, 1.0-1.0.2), each at DB v4 and v3. */
    val all: List<Seed> = listOf("seed", "seed.v1_1", "seed.v1_0").flatMap { shape ->
        listOf(
                Seed("$shape.db", 4, V4IdTestFiles.allIds, FARM2_V4),
                Seed("$shape.v3.db", 3, v3Ids, FARM2_V3),
        )
    }

    /** Copies [seed] to [name] in the app's database folder, replacing any file there. */
    fun install(context: Context, seed: String, name: String): File {
        val target = context.getDatabasePath(name)
        target.parentFile?.mkdirs()
        for (suffix in listOf("", "-wal", "-shm", "-journal")) File(target.path + suffix).delete()
        val bytes = SeedDatabases::class.java.getResourceAsStream("/migration/$seed")?.use { it.readBytes() }
                ?: error("seed $seed missing; run python3 tools/build_v4_id_map.py")
        target.writeBytes(bytes)
        return target
    }

    /** Runs [block] on a background thread (Room refuses the main thread, which a Robolectric test runs on). */
    fun <T> offMain(block: () -> T): T {
        val executor = Executors.newSingleThreadExecutor()
        return try {
            executor.submit(Callable(block)).get()
        } catch (e: ExecutionException) {
            throw e.cause ?: e
        } finally {
            executor.shutdown()
        }
    }

    /** The distinct keys [ids] map to in `v4_id_map.json`. */
    fun keys(map: V4IdMap, ids: Map<String, List<String>>): Set<TrackerKey> =
            ids.flatMap { (column, list) -> list.mapNotNull { map.key(column, it) } }.toSet()
}
